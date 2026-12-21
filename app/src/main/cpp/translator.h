#pragma once

#include "common.h"
#include "ds4_profile.h"

namespace ds4x {

class Translator {
public:
    struct Config {
        float deadzoneLeft;
        float deadzoneRight;
        uint32_t flags;
    };

    // Máximo de eventos que flush() pode produzir (8 eixos + 11 botões + SYN).
    static constexpr size_t kMaxOutputEvents = 24;

    void begin(const Ds4Info& info);       // prepara perfil, faixas e estado neutro
    void resync(int ds4Fd);                // relê o estado completo (após SYN_DROPPED / início)
    void onEvent(const input_event& ev);   // alimenta com um evento bruto do DS4

    // Chamado a cada SYN_REPORT: calcula o estado Xbox e grava em `out` apenas as diferenças
    // (mais o SYN_REPORT final). Retorna a quantidade de eventos produzidos.
    size_t flush(const Config& cfg, input_event* out, size_t cap);

    const XboxState& state() const { return cur_; }

private:
    float normAxis(int axis) const;
    uint8_t triggerValue(int axis) const;

    const ProfileDef* prof_ = &profileDef(Ds4Profile::HidSony);
    int32_t min_[AX_COUNT] = {0, 0, 0, 0, 0, 0};
    int32_t max_[AX_COUNT] = {255, 255, 255, 255, 255, 255};
    int32_t raw_[AX_COUNT] = {127, 127, 127, 127, 0, 0};
    int32_t hatX_ = 0, hatY_ = 0;
    uint16_t dsButtons_ = 0;  // botões lógicos Xbox pressionados (antes das inversões)
    bool forceEmit_ = true;
    XboxState cur_{};
    XboxState last_{};
};

}  // namespace ds4x
