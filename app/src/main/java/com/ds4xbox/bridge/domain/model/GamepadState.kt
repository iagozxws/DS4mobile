package com.ds4xbox.bridge.domain.model

/** Ordem dos bits idêntica a XboxButton em common.h (C++). */
enum class XboxButton(val bit: Int, val label: String) {
    A(0, "A"), B(1, "B"), X(2, "X"), Y(3, "Y"),
    LB(4, "LB"), RB(5, "RB"),
    BACK(6, "Back"), START(7, "Start"), GUIDE(8, "Guide"),
    LS(9, "LS"), RS(10, "RS")
}

/**
 * Estado já traduzido para Xbox 360. Sticks em -32768..32767 (evdev: Y negativo = para cima),
 * gatilhos em 0..255, hat em -1..1 (hatY -1 = cima).
 */
data class GamepadState(
    val active: Boolean = false,
    val leftX: Int = 0,
    val leftY: Int = 0,
    val rightX: Int = 0,
    val rightY: Int = 0,
    val leftTrigger: Int = 0,
    val rightTrigger: Int = 0,
    val hatX: Int = 0,
    val hatY: Int = 0,
    val buttons: Int = 0
) {
    fun isPressed(button: XboxButton): Boolean = (buttons shr button.bit) and 1 == 1

    val dpadUp: Boolean get() = hatY < 0
    val dpadDown: Boolean get() = hatY > 0
    val dpadLeft: Boolean get() = hatX < 0
    val dpadRight: Boolean get() = hatX > 0

    companion object {
        val Inactive = GamepadState()

        fun fromRaw(raw: IntArray?): GamepadState {
            if (raw == null || raw.size < 10) return Inactive
            return GamepadState(
                active = raw[9] == 1,
                leftX = raw[0], leftY = raw[1], rightX = raw[2], rightY = raw[3],
                leftTrigger = raw[4], rightTrigger = raw[5],
                hatX = raw[6], hatY = raw[7],
                buttons = raw[8]
            )
        }
    }
}
