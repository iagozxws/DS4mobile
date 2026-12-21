package com.ds4xbox.bridge.di

import android.content.Context
import com.ds4xbox.bridge.data.repository.BridgeRepositoryImpl
import com.ds4xbox.bridge.data.settings.SettingsRepositoryImpl
import com.ds4xbox.bridge.data.shizuku.ShizukuController
import com.ds4xbox.bridge.domain.repository.BridgeRepository
import com.ds4xbox.bridge.domain.repository.SettingsRepository
import com.ds4xbox.bridge.domain.usecase.ApplySettingsUseCase
import com.ds4xbox.bridge.domain.usecase.ObserveDashboardUseCase
import com.ds4xbox.bridge.domain.usecase.ObserveGamepadUseCase
import com.ds4xbox.bridge.domain.usecase.ProbeEnvironmentUseCase
import com.ds4xbox.bridge.domain.usecase.StartBridgeUseCase
import com.ds4xbox.bridge.domain.usecase.StopBridgeUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    /** Escopo que sobrevive a Activity e Service (usado para polling e limpeza). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val shizukuController = ShizukuController(appContext, appScope)
    val settingsRepository: SettingsRepository = SettingsRepositoryImpl(appContext)
    val bridgeRepository: BridgeRepository = BridgeRepositoryImpl(shizukuController, appScope)

    val startBridge = StartBridgeUseCase(bridgeRepository, settingsRepository)
    val stopBridge = StopBridgeUseCase(bridgeRepository)
    val applySettings = ApplySettingsUseCase(bridgeRepository)
    val probeEnvironment = ProbeEnvironmentUseCase(bridgeRepository)
    val observeDashboard = ObserveDashboardUseCase(bridgeRepository)
    val observeGamepad = ObserveGamepadUseCase(bridgeRepository)
}
