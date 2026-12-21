#include "ds4_profile.h"

namespace ds4x {
namespace {

// Kernel com hid-sony (keymap moderno do DS4).
// Square=WEST, Cross=SOUTH, Circle=EAST, Triangle=NORTH.
// Os códigos BTN_NORTH/BTN_WEST são numericamente BTN_X/BTN_Y; a saída Xbox
// usa BTN_X (0x133) para o botão X e BTN_Y (0x134) para o Y (ver common.h).
constexpr ButtonMapEntry kSonyButtons[] = {
    {BTN_SOUTH, XB_A},      // Cross
    {BTN_EAST, XB_B},       // Circle
    {BTN_WEST, XB_X},       // Square
    {BTN_NORTH, XB_Y},      // Triangle
    {BTN_TL, XB_LB},        // L1
    {BTN_TR, XB_RB},        // R1
    {BTN_SELECT, XB_BACK},  // Share
    {BTN_START, XB_START},  // Options
    {BTN_MODE, XB_GUIDE},   // PS
    {BTN_THUMBL, XB_LS},    // L3
    {BTN_THUMBR, XB_RS},    // R3
};

// Kernel com hid-generic: botões na ordem dos usages do descritor HID do DS4,
// a partir de BTN_GAMEPAD (BTN_A, B, C, X, Y, Z, TL, TR, TL2, TR2, SELECT, START, MODE...).
// L2/R2 digitais (0x136/0x137) são ignorados: os gatilhos vêm dos eixos analógicos.
constexpr ButtonMapEntry kGenericButtons[] = {
    {BTN_A, XB_X},          // usage 1: Square
    {BTN_B, XB_A},          // usage 2: Cross
    {BTN_C, XB_B},          // usage 3: Circle
    {BTN_X, XB_Y},          // usage 4: Triangle
    {BTN_Y, XB_LB},         // usage 5: L1
    {BTN_Z, XB_RB},         // usage 6: R1
    {BTN_TL2, XB_BACK},     // usage 9: Share
    {BTN_TR2, XB_START},    // usage 10: Options
    {BTN_SELECT, XB_LS},    // usage 11: L3
    {BTN_START, XB_RS},     // usage 12: R3
    {BTN_MODE, XB_GUIDE},   // usage 13: PS
};

constexpr ProfileDef kSony = {
    "hid-sony",
    {ABS_X, ABS_Y, ABS_RX, ABS_RY, ABS_Z, ABS_RZ},
    kSonyButtons, sizeof(kSonyButtons) / sizeof(kSonyButtons[0])};

constexpr ProfileDef kGeneric = {
    "hid-generic",
    {ABS_X, ABS_Y, ABS_Z, ABS_RZ, ABS_RX, ABS_RY},
    kGenericButtons, sizeof(kGenericButtons) / sizeof(kGenericButtons[0])};

}  // namespace

const ProfileDef& profileDef(Ds4Profile profile) {
    return profile == Ds4Profile::HidGeneric ? kGeneric : kSony;
}

Ds4Profile detectProfile(const uint8_t* keyBits) {
    return testBit(BTN_C, keyBits) ? Ds4Profile::HidGeneric : Ds4Profile::HidSony;
}

}  // namespace ds4x
