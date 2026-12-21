#include "translator.h"

#include <sys/ioctl.h>

#include <algorithm>
#include <cmath>
#include <cstring>
#include <utility>

namespace ds4x {
namespace {

void radialDeadzone(float& x, float& y, float dz) {
    const float mag = std::sqrt(x * x + y * y);
    if (mag <= dz || mag <= 0.0f) {
        x = 0.0f;
        y = 0.0f;
        return;
    }
    float scaled = (mag - dz) / (1.0f - dz);  // reescala: a saída começa em 0 ao sair da zona morta
    if (scaled > 1.0f) scaled = 1.0f;
    const float k = scaled / mag;
    x *= k;
    y *= k;
}

int16_t toS16(float n) {
    float v = n * 32767.0f;
    v = std::clamp(v, -32768.0f, 32767.0f);
    return static_cast<int16_t>(std::lrintf(v));
}

int8_t clampHat(int32_t v) { return static_cast<int8_t>(std::clamp<int32_t>(v, -1, 1)); }

uint8_t swapIndex(uint8_t i, uint32_t flags) {
    if ((flags & kFlagSwapAB) && (i == XB_A || i == XB_B)) return i == XB_A ? XB_B : XB_A;
    if ((flags & kFlagSwapXY) && (i == XB_X || i == XB_Y)) return i == XB_X ? XB_Y : XB_X;
    if ((flags & kFlagSwapShoulders) && (i == XB_LB || i == XB_RB)) return i == XB_LB ? XB_RB : XB_LB;
    return i;
}

}  // namespace

void Translator::begin(const Ds4Info& info) {
    prof_ = &profileDef(info.profile);
    for (int i = 0; i < AX_COUNT; ++i) {
        min_[i] = info.absMin[i];
        max_[i] = info.absMax[i] > info.absMin[i] ? info.absMax[i] : info.absMin[i] + 255;
        const bool trigger = (i == AX_LT || i == AX_RT);
        raw_[i] = trigger ? min_[i] : (min_[i] + max_[i]) / 2;
    }
    hatX_ = hatY_ = 0;
    dsButtons_ = 0;
    cur_ = XboxState{};
    last_ = XboxState{};
    forceEmit_ = true;
}

void Translator::resync(int ds4Fd) {
    input_absinfo ai{};
    for (int i = 0; i < AX_COUNT; ++i) {
        if (ioctl(ds4Fd, EVIOCGABS(prof_->axisCode[i]), &ai) == 0) raw_[i] = ai.value;
    }
    if (ioctl(ds4Fd, EVIOCGABS(ABS_HAT0X), &ai) == 0) hatX_ = ai.value;
    if (ioctl(ds4Fd, EVIOCGABS(ABS_HAT0Y), &ai) == 0) hatY_ = ai.value;

    uint8_t keys[KEY_MAX / 8 + 1];
    std::memset(keys, 0, sizeof(keys));
    if (ioctl(ds4Fd, EVIOCGKEY(sizeof(keys)), keys) >= 0) {
        dsButtons_ = 0;
        for (size_t i = 0; i < prof_->buttonCount; ++i) {
            if (testBit(prof_->buttons[i].code, keys)) {
                dsButtons_ |= static_cast<uint16_t>(1u << prof_->buttons[i].xb);
            }
        }
    }
    forceEmit_ = true;
}

void Translator::onEvent(const input_event& ev) {
    if (ev.type == EV_ABS) {
        if (ev.code == ABS_HAT0X) { hatX_ = ev.value; return; }
        if (ev.code == ABS_HAT0Y) { hatY_ = ev.value; return; }
        for (int i = 0; i < AX_COUNT; ++i) {
            if (prof_->axisCode[i] == ev.code) {
                raw_[i] = ev.value;
                return;
            }
        }
    } else if (ev.type == EV_KEY) {
        for (size_t i = 0; i < prof_->buttonCount; ++i) {
            if (prof_->buttons[i].code == ev.code) {
                const uint16_t bit = static_cast<uint16_t>(1u << prof_->buttons[i].xb);
                if (ev.value != 0) dsButtons_ |= bit; else dsButtons_ &= static_cast<uint16_t>(~bit);
                return;
            }
        }
    }
}

float Translator::normAxis(int axis) const {
    const float mn = static_cast<float>(min_[axis]);
    const float half = (static_cast<float>(max_[axis]) - mn) * 0.5f;
    if (half <= 0.0f) return 0.0f;
    const float n = (static_cast<float>(raw_[axis]) - (mn + half)) / half;
    return std::clamp(n, -1.0f, 1.0f);
}

uint8_t Translator::triggerValue(int axis) const {
    const float mn = static_cast<float>(min_[axis]);
    const float span = static_cast<float>(max_[axis]) - mn;
    if (span <= 0.0f) return 0;
    const float t = std::clamp((static_cast<float>(raw_[axis]) - mn) / span, 0.0f, 1.0f);
    return static_cast<uint8_t>(std::lrintf(t * 255.0f));
}

size_t Translator::flush(const Config& cfg, input_event* out, size_t cap) {
    if (cap < kMaxOutputEvents) return 0;

    const float dzL = std::clamp(cfg.deadzoneLeft, 0.0f, 0.95f);
    const float dzR = std::clamp(cfg.deadzoneRight, 0.0f, 0.95f);

    float lx = normAxis(AX_LX), ly = normAxis(AX_LY);
    float rx = normAxis(AX_RX), ry = normAxis(AX_RY);
    radialDeadzone(lx, ly, dzL);
    radialDeadzone(rx, ry, dzR);
    if (cfg.flags & kFlagSwapSticks) {
        std::swap(lx, rx);
        std::swap(ly, ry);
    }

    XboxState s{};
    s.axis[0] = toS16(lx);
    s.axis[1] = toS16(ly);
    s.axis[2] = toS16(rx);
    s.axis[3] = toS16(ry);
    s.lt = triggerValue(AX_LT);
    s.rt = triggerValue(AX_RT);
    if (cfg.flags & kFlagSwapShoulders) std::swap(s.lt, s.rt);
    s.hatX = clampHat(hatX_);
    s.hatY = clampHat(hatY_);

    uint16_t mask = 0;
    for (uint8_t i = 0; i < XB_COUNT; ++i) {
        if ((dsButtons_ >> i) & 1u) mask |= static_cast<uint16_t>(1u << swapIndex(i, cfg.flags));
    }
    s.buttons = mask;

    size_t n = 0;
    auto push = [&](uint16_t type, uint16_t code, int32_t value) {
        std::memset(&out[n], 0, sizeof(input_event));
        out[n].type = type;
        out[n].code = code;
        out[n].value = value;
        ++n;
    };

    const bool f = forceEmit_;
    if (f || s.axis[0] != last_.axis[0]) push(EV_ABS, ABS_X, s.axis[0]);
    if (f || s.axis[1] != last_.axis[1]) push(EV_ABS, ABS_Y, s.axis[1]);
    if (f || s.axis[2] != last_.axis[2]) push(EV_ABS, ABS_RX, s.axis[2]);
    if (f || s.axis[3] != last_.axis[3]) push(EV_ABS, ABS_RY, s.axis[3]);
    if (f || s.lt != last_.lt) push(EV_ABS, ABS_Z, s.lt);
    if (f || s.rt != last_.rt) push(EV_ABS, ABS_RZ, s.rt);
    if (f || s.hatX != last_.hatX) push(EV_ABS, ABS_HAT0X, s.hatX);
    if (f || s.hatY != last_.hatY) push(EV_ABS, ABS_HAT0Y, s.hatY);

    const uint16_t diff = f ? static_cast<uint16_t>((1u << XB_COUNT) - 1u)
                            : static_cast<uint16_t>(s.buttons ^ last_.buttons);
    for (uint8_t i = 0; i < XB_COUNT; ++i) {
        if ((diff >> i) & 1u) push(EV_KEY, kXboxButtonCodes[i], (s.buttons >> i) & 1);
    }
    if (n > 0) push(EV_SYN, SYN_REPORT, 0);

    last_ = s;
    cur_ = s;
    forceEmit_ = false;
    return n;
}

}  // namespace ds4x
