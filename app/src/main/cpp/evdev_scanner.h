#pragma once

#include <string>

#include "common.h"

namespace ds4x {

enum class Match { Ok, NotDs4, Touchpad, MotionSensor, MissingCaps, Error };

class Ds4Scanner {
public:
    // Procura o gamepad DS4 em /dev/input/event*. Em caso de sucesso devolve o fd aberto
    // (não bloqueante) e preenche info. Ignora os nós de touchpad e sensores de movimento.
    static bool scan(Ds4Info& info, int& fd);

    // (Re)lê as faixas min/max dos eixos conforme info.profile.
    static void loadRanges(int fd, Ds4Info& info);

    // JSON de diagnóstico: uid, acesso a /dev/uinput e nós Sony encontrados.
    static std::string probeJson();

    static const char* matchName(Match m);
};

}  // namespace ds4x
