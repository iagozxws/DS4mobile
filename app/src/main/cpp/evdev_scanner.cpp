#include "evdev_scanner.h"

#include <dirent.h>
#include <fcntl.h>
#include <sys/ioctl.h>
#include <unistd.h>

#include <cerrno>
#include <cstdio>
#include <cstring>

#include "ds4_profile.h"

namespace ds4x {
namespace {

constexpr const char* kInputDir = "/dev/input";

bool isEventNode(const char* name) { return std::strncmp(name, "event", 5) == 0; }

int openNode(const std::string& path, bool& writable, int& err) {
    int fd = open(path.c_str(), O_RDWR | O_CLOEXEC | O_NONBLOCK);
    writable = true;
    if (fd < 0) {
        fd = open(path.c_str(), O_RDONLY | O_CLOEXEC | O_NONBLOCK);
        writable = false;
    }
    err = fd < 0 ? errno : 0;
    return fd;
}

const char* busName(uint16_t bus) {
    switch (bus) {
        case BUS_BLUETOOTH: return "bluetooth";
        case BUS_USB: return "usb";
        default: return "other";
    }
}

Match inspectNode(int fd, bool writable, Ds4Info& info) {
    input_id id{};
    if (ioctl(fd, EVIOCGID, &id) < 0) return Match::Error;
    if (id.vendor != kSonyVendor ||
        (id.product != kDs4ProductV1 && id.product != kDs4ProductV2)) {
        return Match::NotDs4;
    }

    info.bustype = id.bustype;
    info.vendor = id.vendor;
    info.product = id.product;
    info.writable = writable;

    char buf[256];
    std::memset(buf, 0, sizeof(buf));
    if (ioctl(fd, EVIOCGNAME(sizeof(buf) - 1), buf) >= 0) info.name = buf;
    std::memset(buf, 0, sizeof(buf));
    if (ioctl(fd, EVIOCGUNIQ(sizeof(buf) - 1), buf) >= 0) info.uniq = buf;
    std::memset(buf, 0, sizeof(buf));
    if (ioctl(fd, EVIOCGPHYS(sizeof(buf) - 1), buf) >= 0) info.phys = buf;

    uint8_t props[INPUT_PROP_MAX / 8 + 1];
    std::memset(props, 0, sizeof(props));
    if (ioctl(fd, EVIOCGPROP(sizeof(props)), props) >= 0 &&
        testBit(INPUT_PROP_ACCELEROMETER, props)) {
        return Match::MotionSensor;
    }

    uint8_t evBits[EV_MAX / 8 + 1];
    std::memset(evBits, 0, sizeof(evBits));
    if (ioctl(fd, EVIOCGBIT(0, sizeof(evBits)), evBits) < 0) return Match::Error;
    if (!testBit(EV_KEY, evBits) || !testBit(EV_ABS, evBits)) return Match::MissingCaps;

    uint8_t keyBits[KEY_MAX / 8 + 1];
    uint8_t absBits[ABS_MAX / 8 + 1];
    std::memset(keyBits, 0, sizeof(keyBits));
    std::memset(absBits, 0, sizeof(absBits));
    ioctl(fd, EVIOCGBIT(EV_KEY, sizeof(keyBits)), keyBits);
    ioctl(fd, EVIOCGBIT(EV_ABS, sizeof(absBits)), absBits);

    if (testBit(BTN_TOUCH, keyBits) || testBit(ABS_MT_POSITION_X, absBits)) {
        return Match::Touchpad;
    }

    info.profile = detectProfile(keyBits);
    const ProfileDef& pd = profileDef(info.profile);
    for (int i = 0; i < AX_COUNT; ++i) {
        if (!testBit(pd.axisCode[i], absBits)) return Match::MissingCaps;
    }
    if (!testBit(ABS_HAT0X, absBits) || !testBit(ABS_HAT0Y, absBits)) return Match::MissingCaps;
    if (!testBit(BTN_SOUTH, keyBits)) return Match::MissingCaps;

    if (writable && testBit(EV_FF, evBits)) {
        uint8_t ffBits[FF_MAX / 8 + 1];
        std::memset(ffBits, 0, sizeof(ffBits));
        if (ioctl(fd, EVIOCGBIT(EV_FF, sizeof(ffBits)), ffBits) >= 0) {
            info.canRumble = testBit(FF_RUMBLE, ffBits);
        }
    }
    return Match::Ok;
}

}  // namespace

const char* Ds4Scanner::matchName(Match m) {
    switch (m) {
        case Match::Ok: return "gamepad";
        case Match::NotDs4: return "not_ds4";
        case Match::Touchpad: return "touchpad";
        case Match::MotionSensor: return "motion_sensor";
        case Match::MissingCaps: return "missing_caps";
        default: return "error";
    }
}

void Ds4Scanner::loadRanges(int fd, Ds4Info& info) {
    const ProfileDef& pd = profileDef(info.profile);
    for (int i = 0; i < AX_COUNT; ++i) {
        input_absinfo ai{};
        if (ioctl(fd, EVIOCGABS(pd.axisCode[i]), &ai) == 0 && ai.maximum > ai.minimum) {
            info.absMin[i] = ai.minimum;
            info.absMax[i] = ai.maximum;
        } else {
            info.absMin[i] = 0;
            info.absMax[i] = 255;
        }
    }
}

bool Ds4Scanner::scan(Ds4Info& info, int& fdOut) {
    DIR* dir = opendir(kInputDir);
    if (!dir) {
        LOGE("opendir(%s) falhou: %s", kInputDir, std::strerror(errno));
        return false;
    }
    bool found = false;
    while (dirent* e = readdir(dir)) {
        if (!isEventNode(e->d_name)) continue;
        const std::string path = std::string(kInputDir) + "/" + e->d_name;
        bool writable = false;
        int err = 0;
        int fd = openNode(path, writable, err);
        if (fd < 0) continue;

        Ds4Info candidate;
        candidate.path = path;
        if (inspectNode(fd, writable, candidate) == Match::Ok) {
            Ds4Scanner::loadRanges(fd, candidate);
            info = candidate;
            fdOut = fd;
            found = true;
            break;
        }
        close(fd);
    }
    closedir(dir);
    return found;
}

std::string Ds4Scanner::probeJson() {
    std::string json = "{";
    char num[64];

    std::snprintf(num, sizeof(num), "\"uid\":%d,", static_cast<int>(getuid()));
    json += num;

    // Acesso ao /dev/uinput
    static const char* kUinputPaths[] = {"/dev/uinput", "/dev/input/uinput", "/dev/misc/uinput"};
    json += "\"uinput\":[";
    for (size_t i = 0; i < 3; ++i) {
        if (i) json += ",";
        const bool exists = access(kUinputPaths[i], F_OK) == 0;
        const bool rw = access(kUinputPaths[i], R_OK | W_OK) == 0;
        json += std::string("{\"path\":\"") + kUinputPaths[i] + "\",\"exists\":" +
                (exists ? "true" : "false") + ",\"rw\":" + (rw ? "true" : "false") + "}";
    }
    json += "],";

    // Varredura de nós
    int denied = 0;
    bool dirOk = false;
    std::string devices;
    if (DIR* dir = opendir(kInputDir)) {
        dirOk = true;
        while (dirent* e = readdir(dir)) {
            if (!isEventNode(e->d_name)) continue;
            const std::string path = std::string(kInputDir) + "/" + e->d_name;
            bool writable = false;
            int err = 0;
            int fd = openNode(path, writable, err);
            if (fd < 0) {
                if (err == EACCES || err == EPERM) ++denied;
                continue;
            }
            Ds4Info info;
            info.path = path;
            const Match m = inspectNode(fd, writable, info);
            close(fd);
            if (m == Match::NotDs4 || m == Match::Error) continue;

            if (!devices.empty()) devices += ",";
            std::snprintf(num, sizeof(num), "%04x", info.vendor);
            std::string vid = num;
            std::snprintf(num, sizeof(num), "%04x", info.product);
            std::string pid = num;
            devices += "{\"path\":\"" + jsonEscape(path) + "\",\"name\":\"" + jsonEscape(info.name) +
                       "\",\"uniq\":\"" + jsonEscape(info.uniq) + "\",\"bus\":\"" + busName(info.bustype) +
                       "\",\"vendor\":\"" + vid + "\",\"product\":\"" + pid + "\",\"result\":\"" +
                       matchName(m) + "\",\"profile\":\"" + profileDef(info.profile).name +
                       "\",\"rumble\":" + (info.canRumble ? "true" : "false") + "}";
        }
        closedir(dir);
    }
    json += std::string("\"inputDirReadable\":") + (dirOk ? "true" : "false") + ",";
    std::snprintf(num, sizeof(num), "\"openDenied\":%d,", denied);
    json += num;
    json += "\"devices\":[" + devices + "]}";
    return json;
}

}  // namespace ds4x
