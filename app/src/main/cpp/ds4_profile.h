#pragma once

#include "common.h"

namespace ds4x {

struct ButtonMapEntry {
    uint16_t code;  // código evdev emitido pelo DS4
    uint8_t xb;     // botão lógico do Xbox
};

struct ProfileDef {
    const char* name;
    uint16_t axisCode[AX_COUNT];  // código ABS_* do DS4 para cada eixo lógico
    const ButtonMapEntry* buttons;
    size_t buttonCount;
};

// Auto é tratado como HidSony.
const ProfileDef& profileDef(Ds4Profile profile);

// Heurística: o driver hid-generic expõe BTN_C (0x132); o hid-sony moderno não.
Ds4Profile detectProfile(const uint8_t* keyBits);

}  // namespace ds4x
