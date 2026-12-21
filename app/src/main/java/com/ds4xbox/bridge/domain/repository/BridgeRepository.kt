package com.ds4xbox.bridge.domain.repository

import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.GamepadState
import com.ds4xbox.bridge.domain.model.NativeStatus
import com.ds4xbox.bridge.domain.model.ProbeResult
import com.ds4xbox.bridge.domain.model.ShizukuState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

interface BridgeRepository {
    val shizukuState: StateFlow<ShizukuState>

    /** Status do motor nativo (null = serviço privilegiado indisponível). */
    val nativeStatus: StateFlow<NativeStatus?>

    /** Verdadeiro enquanto a Foreground Service está ativa. */
    val serviceActive: StateFlow<Boolean>

    /** Verdadeiro enquanto o UserService do Shizuku está conectado. */
    val serviceConnected: StateFlow<Boolean>

    val lastError: StateFlow<String?>

    /** Estado Xbox traduzido, ~60 Hz. Coletar apenas quando visível. */
    fun observeGamepad(): Flow<GamepadState>

    fun refreshShizuku()
    fun requestShizukuPermission()
    fun openShizukuApp(): Boolean

    fun setServiceActive(active: Boolean)
    fun reportError(message: String?)

    suspend fun startBridge(settings: BridgeSettings): Result<Unit>
    suspend fun stopBridge(): Result<Unit>
    suspend fun applySettings(settings: BridgeSettings): Result<Unit>
    suspend fun probeEnvironment(): Result<ProbeResult>
}
