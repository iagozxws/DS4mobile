package com.ds4xbox.bridge.domain.model

enum class ShizukuAvailability {
    NOT_INSTALLED,
    NOT_RUNNING,
    UNSUPPORTED,
    PERMISSION_NEEDED,
    /** Usuário marcou "negar e não perguntar de novo": só concedendo dentro do app Shizuku. */
    PERMISSION_DENIED,
    READY
}

data class ShizukuState(
    val availability: ShizukuAvailability = ShizukuAvailability.NOT_RUNNING,
    val privilegeUid: Int = -1,
    val serverVersion: Int = -1,
    val serviceConnected: Boolean = false,
    val serviceError: String? = null
) {
    val isReady: Boolean get() = availability == ShizukuAvailability.READY

    val privilegeLabel: String
        get() = when (privilegeUid) {
            0 -> "root"
            2000 -> "shell (ADB)"
            -1 -> "—"
            else -> "uid $privilegeUid"
        }
}
