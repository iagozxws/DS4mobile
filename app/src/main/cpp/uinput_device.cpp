#include "uinput_device.h"

#include <fcntl.h>
#include <sys/ioctl.h>
#include <unistd.h>

#include <cerrno>
#include <cstdio>
#include <cstring>

namespace ds4x {

bool UinputDevice::create(std::string& error) {
    destroy();

    static const char* kPaths[] = {"/dev/uinput", "/dev/input/uinput", "/dev/misc/uinput"};
    int firstErr = 0;
    for (const char* p : kPaths) {
        int fd = open(p, O_RDWR | O_NONBLOCK | O_CLOEXEC);
        if (fd >= 0) {
            fd_ = fd;
            break;
        }
        if (firstErr == 0 && errno != ENOENT) firstErr = errno;
    }
    if (fd_ < 0) {
        char buf[200];
        std::snprintf(buf, sizeof(buf), "Nao foi possivel abrir /dev/uinput (uid=%d): %s",
                      static_cast<int>(getuid()), std::strerror(firstErr ? firstErr : ENOENT));
        error = buf;
        return false;
    }

    std::string failure;
    auto check = [&](int rc, const char* what) -> bool {
        if (rc >= 0) return true;
        char buf[160];
        std::snprintf(buf, sizeof(buf), "uinput: %s falhou (%s)", what, std::strerror(errno));
        failure = buf;
        return false;
    };
    auto setupAbs = [&](uint16_t code, int32_t mn, int32_t mx, int32_t fuzz, int32_t flat) -> bool {
        if (!check(ioctl(fd_, UI_SET_ABSBIT, code), "UI_SET_ABSBIT")) return false;
        uinput_abs_setup s;
        std::memset(&s, 0, sizeof(s));
        s.code = code;
        s.absinfo.minimum = mn;
        s.absinfo.maximum = mx;
        s.absinfo.fuzz = fuzz;
        s.absinfo.flat = flat;
        return check(ioctl(fd_, UI_ABS_SETUP, &s), "UI_ABS_SETUP");
    };

    bool ok = check(ioctl(fd_, UI_SET_EVBIT, EV_KEY), "UI_SET_EVBIT(EV_KEY)") &&
              check(ioctl(fd_, UI_SET_EVBIT, EV_ABS), "UI_SET_EVBIT(EV_ABS)") &&
              check(ioctl(fd_, UI_SET_EVBIT, EV_SYN), "UI_SET_EVBIT(EV_SYN)") &&
              check(ioctl(fd_, UI_SET_EVBIT, EV_FF), "UI_SET_EVBIT(EV_FF)");

    for (uint16_t code : kXboxButtonCodes) {
        ok = ok && check(ioctl(fd_, UI_SET_KEYBIT, code), "UI_SET_KEYBIT");
    }

    // Mesmas faixas do driver xpad: sticks 16 bits, gatilhos 0..255, D-Pad como hat.
    ok = ok && setupAbs(ABS_X, -32768, 32767, 16, 128) && setupAbs(ABS_Y, -32768, 32767, 16, 128) &&
         setupAbs(ABS_RX, -32768, 32767, 16, 128) && setupAbs(ABS_RY, -32768, 32767, 16, 128) &&
         setupAbs(ABS_Z, 0, 255, 0, 0) && setupAbs(ABS_RZ, 0, 255, 0, 0) &&
         setupAbs(ABS_HAT0X, -1, 1, 0, 0) && setupAbs(ABS_HAT0Y, -1, 1, 0, 0);

    ok = ok && check(ioctl(fd_, UI_SET_FFBIT, FF_RUMBLE), "UI_SET_FFBIT(FF_RUMBLE)") &&
         check(ioctl(fd_, UI_SET_FFBIT, FF_GAIN), "UI_SET_FFBIT(FF_GAIN)");

    if (ok) {
        uinput_setup us;
        std::memset(&us, 0, sizeof(us));
        us.id.bustype = BUS_USB;
        us.id.vendor = kXboxVendor;
        us.id.product = kXboxProduct;
        us.id.version = kXboxVersion;
        std::snprintf(us.name, UINPUT_MAX_NAME_SIZE, "%s", "Microsoft X-Box 360 pad");
        us.ff_effects_max = kMaxEffects;
        ok = check(ioctl(fd_, UI_DEV_SETUP, &us), "UI_DEV_SETUP") &&
             check(ioctl(fd_, UI_DEV_CREATE), "UI_DEV_CREATE");
    }

    if (!ok) {
        error = failure;
        close(fd_);
        fd_ = -1;
        return false;
    }

    std::memset(effects_, 0, sizeof(effects_));
    std::memset(used_, 0, sizeof(used_));
    gain_ = 0xFFFF;
    activeId_ = -1;
    LOGI("Controle virtual Xbox 360 criado (fd=%d)", fd_);
    return true;
}

void UinputDevice::destroy() {
    if (fd_ >= 0) {
        ioctl(fd_, UI_DEV_DESTROY);
        close(fd_);
        fd_ = -1;
        LOGI("Controle virtual destruido");
    }
}

bool UinputDevice::emit(const input_event* ev, size_t count) {
    if (fd_ < 0 || count == 0) return false;
    const size_t bytes = count * sizeof(input_event);
    ssize_t w;
    do {
        w = write(fd_, ev, bytes);
    } while (w < 0 && errno == EINTR);
    return w == static_cast<ssize_t>(bytes);
}

void UinputDevice::serviceFf(RumbleSink& sink) {
    input_event evs[16];
    for (;;) {
        ssize_t r = read(fd_, evs, sizeof(evs));
        if (r < 0) {
            if (errno == EINTR) continue;
            return;  // EAGAIN: nada pendente
        }
        if (r == 0) return;
        const size_t n = static_cast<size_t>(r) / sizeof(input_event);
        for (size_t i = 0; i < n; ++i) handleEvent(evs[i], sink);
        if (n < 16) return;
    }
}

void UinputDevice::handleEvent(const input_event& ev, RumbleSink& sink) {
    if (ev.type == EV_UINPUT) {
        if (ev.code == UI_FF_UPLOAD) {
            uinput_ff_upload up;
            std::memset(&up, 0, sizeof(up));
            up.request_id = ev.value;
            if (ioctl(fd_, UI_BEGIN_FF_UPLOAD, &up) < 0) return;
            const int id = up.effect.id;
            if (up.effect.type == FF_RUMBLE && id >= 0 && id < kMaxEffects) {
                effects_[id] = up.effect;
                used_[id] = true;
                up.retval = 0;
            } else {
                up.retval = -EINVAL;
            }
            ioctl(fd_, UI_END_FF_UPLOAD, &up);
        } else if (ev.code == UI_FF_ERASE) {
            uinput_ff_erase er;
            std::memset(&er, 0, sizeof(er));
            er.request_id = ev.value;
            if (ioctl(fd_, UI_BEGIN_FF_ERASE, &er) < 0) return;
            const int id = static_cast<int>(er.effect_id);
            if (id >= 0 && id < kMaxEffects) {
                used_[id] = false;
                if (id == activeId_) {
                    activeId_ = -1;
                    sink.onRumbleStop();
                }
            }
            er.retval = 0;
            ioctl(fd_, UI_END_FF_ERASE, &er);
        }
        return;
    }

    if (ev.type != EV_FF) return;

    if (ev.code == FF_GAIN) {
        gain_ = static_cast<uint32_t>(ev.value < 0 ? 0 : (ev.value > 0xFFFF ? 0xFFFF : ev.value));
        return;
    }

    const int id = ev.code;
    if (id < 0 || id >= kMaxEffects || !used_[id]) return;

    if (ev.value > 0) {
        const ff_effect& e = effects_[id];
        const uint32_t strong = (static_cast<uint32_t>(e.u.rumble.strong_magnitude) * gain_) / 0xFFFFu;
        const uint32_t weak = (static_cast<uint32_t>(e.u.rumble.weak_magnitude) * gain_) / 0xFFFFu;
        activeId_ = id;
        sink.onRumblePlay(static_cast<uint16_t>(strong), static_cast<uint16_t>(weak), e.replay.length);
    } else if (id == activeId_) {
        activeId_ = -1;
        sink.onRumbleStop();
    }
}

}  // namespace ds4x
