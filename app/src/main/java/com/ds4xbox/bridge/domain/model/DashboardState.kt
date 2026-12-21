package com.ds4xbox.bridge.domain.model

data class DashboardState(
    val shizuku: ShizukuState = ShizukuState(),
    val native: NativeStatus? = null,
    /** Foreground Service ativa (usuário pediu para a ponte rodar). */
    val bridgeActive: Boolean = false,
    val lastError: String? = null
) {
    val ds4Detected: Boolean get() = native?.ds4Connected == true
    val virtualXboxActive: Boolean get() = native?.virtualCreated == true
    val engineRunning: Boolean get() = native?.engine == EngineState.RUNNING

    /** Erro mais relevante para exibir ao usuário (nativo > repositório > Shizuku). */
    val displayError: String?
        get() = native?.error?.takeIf { it.isNotBlank() } ?: lastError ?: shizuku.serviceError
}
