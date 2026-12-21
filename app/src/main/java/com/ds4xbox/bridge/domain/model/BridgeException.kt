package com.ds4xbox.bridge.domain.model

sealed class BridgeException(message: String) : Exception(message) {

    class ShizukuNotReady(val availability: ShizukuAvailability) : BridgeException(
        when (availability) {
            ShizukuAvailability.NOT_INSTALLED -> "O Shizuku não está instalado."
            ShizukuAvailability.NOT_RUNNING -> "O Shizuku não está em execução. Inicie-o via Depuração sem fio ou ADB."
            ShizukuAvailability.UNSUPPORTED -> "Versão do Shizuku não suportada. Atualize o app Shizuku."
            ShizukuAvailability.PERMISSION_NEEDED -> "Conceda a permissão do Shizuku a este app."
            ShizukuAvailability.PERMISSION_DENIED -> "Permissão negada. Conceda-a dentro do app Shizuku."
            ShizukuAvailability.READY -> "Shizuku pronto."
        }
    )

    class ServiceUnavailable(detail: String?) : BridgeException(
        detail?.takeIf { it.isNotBlank() } ?: "O serviço privilegiado não respondeu a tempo."
    )

    class NativeStartFailed : BridgeException("O motor nativo não conseguiu iniciar.")

    class InvalidResponse : BridgeException("Resposta inválida do serviço nativo.")
}
