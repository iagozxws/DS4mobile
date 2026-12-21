package com.ds4xbox.bridge.domain.model

data class UinputNode(val path: String, val exists: Boolean, val readWrite: Boolean)

data class ProbeDevice(
    val path: String,
    val name: String,
    val address: String,
    val bus: String,
    val vendorId: String,
    val productId: String,
    /** "gamepad", "touchpad", "motion_sensor", "missing_caps" */
    val result: String,
    val profile: String,
    val rumble: Boolean
) {
    val isGamepad: Boolean get() = result == "gamepad"
}

enum class ProbeVerdict { READY, NO_UINPUT_ACCESS, NO_INPUT_ACCESS, DS4_NOT_FOUND }

data class ProbeResult(
    val uid: Int,
    val uinputNodes: List<UinputNode>,
    val inputDirReadable: Boolean,
    val openDenied: Int,
    val devices: List<ProbeDevice>
) {
    val uinputAccessible: Boolean get() = uinputNodes.any { it.readWrite }
    val gamepads: List<ProbeDevice> get() = devices.filter { it.isGamepad }

    val verdict: ProbeVerdict
        get() = when {
            !uinputAccessible -> ProbeVerdict.NO_UINPUT_ACCESS
            !inputDirReadable || (devices.isEmpty() && openDenied > 0) -> ProbeVerdict.NO_INPUT_ACCESS
            gamepads.isEmpty() -> ProbeVerdict.DS4_NOT_FOUND
            else -> ProbeVerdict.READY
        }
}
