package com.ds4xbox.bridge.domain.usecase

import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.DashboardState
import com.ds4xbox.bridge.domain.model.GamepadState
import com.ds4xbox.bridge.domain.model.ProbeResult
import com.ds4xbox.bridge.domain.repository.BridgeRepository
import com.ds4xbox.bridge.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first

class StartBridgeUseCase(
    private val bridge: BridgeRepository,
    private val settings: SettingsRepository
) {
    suspend operator fun invoke(): Result<Unit> = bridge.startBridge(settings.settings.first())
}

class StopBridgeUseCase(private val bridge: BridgeRepository) {
    suspend operator fun invoke(): Result<Unit> = bridge.stopBridge()
}

class ApplySettingsUseCase(private val bridge: BridgeRepository) {
    suspend operator fun invoke(settings: BridgeSettings): Result<Unit> = bridge.applySettings(settings)
}

class ProbeEnvironmentUseCase(private val bridge: BridgeRepository) {
    suspend operator fun invoke(): Result<ProbeResult> = bridge.probeEnvironment()
}

class ObserveDashboardUseCase(private val bridge: BridgeRepository) {
    operator fun invoke(): Flow<DashboardState> = combine(
        bridge.shizukuState,
        bridge.nativeStatus,
        bridge.serviceActive,
        bridge.lastError
    ) { shizuku, native, active, error ->
        DashboardState(shizuku = shizuku, native = native, bridgeActive = active, lastError = error)
    }
}

class ObserveGamepadUseCase(private val bridge: BridgeRepository) {
    operator fun invoke(): Flow<GamepadState> = bridge.observeGamepad()
}
