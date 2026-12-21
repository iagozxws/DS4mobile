package com.ds4xbox.bridge.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.Ds4ProfileMode
import com.ds4xbox.bridge.domain.model.ProbeResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProbeUiState {
    data object Idle : ProbeUiState
    data object Running : ProbeUiState
    data class Done(val result: ProbeResult) : ProbeUiState
    data class Failed(val message: String) : ProbeUiState
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<BridgeSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BridgeSettings())

    private val _probe = MutableStateFlow<ProbeUiState>(ProbeUiState.Idle)
    val probe: StateFlow<ProbeUiState> = _probe.asStateFlow()

    fun setDeadzoneLeft(value: Float) = update { it.copy(deadzoneLeft = value) }
    fun setDeadzoneRight(value: Float) = update { it.copy(deadzoneRight = value) }
    fun setSwapAB(value: Boolean) = update { it.copy(swapAB = value) }
    fun setSwapXY(value: Boolean) = update { it.copy(swapXY = value) }
    fun setSwapSticks(value: Boolean) = update { it.copy(swapSticks = value) }
    fun setSwapShoulders(value: Boolean) = update { it.copy(swapShoulders = value) }
    fun setProfile(value: Ds4ProfileMode) = update { it.copy(profile = value) }

    fun resetDefaults() {
        viewModelScope.launch { container.settingsRepository.reset() }
    }

    fun runProbe() {
        if (_probe.value is ProbeUiState.Running) return
        _probe.value = ProbeUiState.Running
        viewModelScope.launch {
            _probe.value = container.probeEnvironment().fold(
                onSuccess = { ProbeUiState.Done(it) },
                onFailure = { ProbeUiState.Failed(it.message ?: "Falha desconhecida no diagnóstico.") }
            )
        }
    }

    private fun update(transform: (BridgeSettings) -> BridgeSettings) {
        viewModelScope.launch { container.settingsRepository.update(transform) }
    }
}
