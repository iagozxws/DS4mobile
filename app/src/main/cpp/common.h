#pragma once

#include <android/log.h>
#include <linux/input.h>
#include <linux/input-event-codes.h>

#include <cstddef>
#include <cstdint>
#include <ctime>
#include <string>

#define DS4_LOG_TAG "DS4Bridge"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, DS4_LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, DS4_LOG_TAG, __VA_ARGS__)
#define LOGW(...) __android_log_print(ANDROID_LOG_WARN, DS4_LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, DS4_LOG_TAG, __VA_ARGS__)

#ifndef INPUT_PROP_ACCELEROMETER
#define INPUT_PROP_ACCELEROMETER 0x06
#endif
#ifndef INPUT_PROP_MAX
#define INPUT_PROP_MAX 0x1f
#endif

namespace ds4x {

// DualShock 4
inline constexpr uint16_t kSonyVendor = 0x054c;
inline constexpr uint16_t kDs4ProductV1 = 0x05c4;
inline constexpr uint16_t kDs4ProductV2 = 0x09cc;

// Assinatura do controle virtual (Xbox 360 Controller)
inline constexpr uint16_t kXboxVendor = 0x045e;
inline constexpr uint16_t kXboxProduct = 0x028e;
inline constexpr uint16_t kXboxVersion = 0x0114;

enum LogicalAxis : uint8_t { AX_LX = 0, AX_LY, AX_RX, AX_RY, AX_LT, AX_RT, AX_COUNT };

enum XboxButton : uint8_t {
    XB_A = 0, XB_B, XB_X, XB_Y, XB_LB, XB_RB,
    XB_BACK, XB_START, XB_GUIDE, XB_LS, XB_RS,
    XB_COUNT
};
inline constexpr uint8_t kXbNone = 0xFF;

// Códigos evdev emitidos pelo controle virtual (mesmos do driver xpad do Linux).
// Atenção: BTN_X == BTN_NORTH (0x133) e BTN_Y == BTN_WEST (0x134) por herança histórica.
inline constexpr uint16_t kXboxButtonCodes[XB_COUNT] = {
    BTN_A, BTN_B, BTN_X, BTN_Y, BTN_TL, BTN_TR,
    BTN_SELECT, BTN_START, BTN_MODE, BTN_THUMBL, BTN_THUMBR
};

enum class Ds4Profile : int32_t { Auto = 0, HidSony = 1, HidGeneric = 2 };

// Flags de configuração ("inverter botões")
inline constexpr uint32_t kFlagSwapAB = 1u << 0;        // A <-> B
inline constexpr uint32_t kFlagSwapXY = 1u << 1;        // X <-> Y
inline constexpr uint32_t kFlagSwapSticks = 1u << 2;    // analógico esquerdo <-> direito
inline constexpr uint32_t kFlagSwapShoulders = 1u << 3; // LB <-> RB e LT <-> RT

struct Ds4Info {
    std::string path, name, uniq, phys;
    uint16_t bustype = 0, vendor = 0, product = 0;
    Ds4Profile profile = Ds4Profile::HidSony;
    bool writable = false;   // nó aberto em O_RDWR (necessário para vibração)
    bool canRumble = false;
    int32_t absMin[AX_COUNT] = {0, 0, 0, 0, 0, 0};
    int32_t absMax[AX_COUNT] = {255, 255, 255, 255, 255, 255};
};

struct XboxState {
    int16_t axis[4] = {0, 0, 0, 0};  // LX, LY, RX, RY
    uint8_t lt = 0, rt = 0;
    int8_t hatX = 0, hatY = 0;
    uint16_t buttons = 0;            // bit i = XboxButton i
};

inline bool testBit(unsigned bit, const uint8_t* arr) {
    return (arr[bit >> 3] >> (bit & 7)) & 1;
}

inline int64_t nowMonotonicUs() {
    timespec ts{};
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1000000 + ts.tv_nsec / 1000;
}

// Escapa para JSON; bytes fora do ASCII viram '?' (evita UTF-8 inválido no NewStringUTF).
inline std::string jsonEscape(const std::string& in) {
    std::string out;
    out.reserve(in.size() + 8);
    for (unsigned char c : in) {
        switch (c) {
            case '"': out += "\\\""; break;
            case '\\': out += "\\\\"; break;
            case '\n': out += "\\n"; break;
            default: out += (c < 0x20 || c >= 0x80) ? '?' : static_cast<char>(c);
        }
    }
    return out;
}

}  // namespace ds4x
