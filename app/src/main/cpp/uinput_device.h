#pragma once

#include <linux/uinput.h>

#include <string>

#include "common.h"

namespace ds4x {

// Recebe os pedidos de vibração vindos do sistema/jogo via controle virtual.
class RumbleSink {
public:
    virtual ~RumbleSink() = default;
    virtual void onRumblePlay(uint16_t strong, uint16_t weak, uint16_t lengthMs) = 0;
    virtual void onRumbleStop() = 0;
};

class UinputDevice {
public:
    UinputDevice() = default;
    ~UinputDevice() { destroy(); }
    UinputDevice(const UinputDevice&) = delete;
    UinputDevice& operator=(const UinputDevice&) = delete;

    // Cria o gamepad virtual Xbox 360 (BUS_USB 045e:028e). Em falha preenche `error` (ASCII).
    bool create(std::string& error);
    void destroy();

    bool isCreated() const { return fd_ >= 0; }
    int fd() const { return fd_; }

    // Um único write() para todo o lote de eventos.
    bool emit(const input_event* ev, size_t count);

    // Lê e responde aos pedidos de force-feedback (upload/erase/play/stop/gain).
    void serviceFf(RumbleSink& sink);

private:
    static constexpr int kMaxEffects = 16;

    void handleEvent(const input_event& ev, RumbleSink& sink);

    int fd_ = -1;
    ff_effect effects_[kMaxEffects] = {};
    bool used_[kMaxEffects] = {};
    uint32_t gain_ = 0xFFFF;
    int activeId_ = -1;
};

}  // namespace ds4x
