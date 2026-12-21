package com.ds4xbox.bridge.presentation.tester

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.GamepadState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class TesterViewModel(container: AppContainer) : ViewModel() {

    /** Consulta o motor nativo (~60 Hz) somente enquanto a tela está visível. */
    val gamepad: StateFlow<GamepadState> = container.observeGamepad()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(2_000), GamepadState.Inactive)

    val settings: StateFlow<BridgeSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BridgeSettings())

    val bridgeActive: StateFlow<Boolean> = container.bridgeRepository.serviceActive
}
