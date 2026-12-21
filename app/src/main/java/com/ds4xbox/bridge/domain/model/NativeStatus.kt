package com.ds4xbox.bridge.domain.model

enum class EngineState { STOPPED, WAITING_FOR_DS4, RUNNING, ERROR }

/** Espelho do JSON produzido por BridgeEngine::statusJson() (C++). */
data class NativeStatus(
    val engine: EngineState,
    val ds4Connected: Boolean,
    val ds4Name: String,
    val ds4Path: String,
    /** MAC (Bluetooth) ou identificador do DS4; vazio em USB. */
    val ds4Address: String,
    val ds4Bus: String,
    val profile: String,
    val virtualCreated: Boolean,
    val rumbleSupported: Boolean,
    val rumbleActive: Boolean,
    val error: String,
    val latencyLastUs: Long,
    val latencyMaxUs: Long,
    val events: Long
)
