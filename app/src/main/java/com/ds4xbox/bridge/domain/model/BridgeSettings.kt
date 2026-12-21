package com.ds4xbox.bridge.domain.model

enum class Ds4ProfileMode(val code: Int) {
    AUTO(0), HID_SONY(1), HID_GENERIC(2);

    companion object {
        fun fromCode(code: Int): Ds4ProfileMode = entries.firstOrNull { it.code == code } ?: AUTO
    }
}

data class BridgeSettings(
    val deadzoneLeft: Float = 0.10f,
    val deadzoneRight: Float = 0.10f,
    val swapAB: Boolean = false,
    val swapXY: Boolean = false,
    val swapSticks: Boolean = false,
    val swapShoulders: Boolean = false,
    val profile: Ds4ProfileMode = Ds4ProfileMode.AUTO
) {
    /** Bits idênticos a kFlag* em common.h (C++). */
    val nativeFlags: Int
        get() = (if (swapAB) FLAG_SWAP_AB else 0) or
                (if (swapXY) FLAG_SWAP_XY else 0) or
                (if (swapSticks) FLAG_SWAP_STICKS else 0) or
                (if (swapShoulders) FLAG_SWAP_SHOULDERS else 0)

    companion object {
        private const val FLAG_SWAP_AB = 1
        private const val FLAG_SWAP_XY = 2
        private const val FLAG_SWAP_STICKS = 4
        private const val FLAG_SWAP_SHOULDERS = 8
        const val MAX_DEADZONE = 0.50f
    }
}
