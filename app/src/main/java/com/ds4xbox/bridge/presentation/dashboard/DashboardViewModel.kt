package com.ds4xbox.bridge.presentation.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.domain.model.DashboardState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(private val container: AppContainer) : ViewModel() {

    val state: StateFlow<DashboardState> = container.observeDashboard()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    fun refreshShizuku() = container.bridgeRepository.refreshShizuku()

    fun requestShizukuPermission() = container.bridgeRepository.requestShizukuPermission()

    fun openShizuku(): Boolean = container.bridgeRepository.openShizukuApp()

    fun dismissError() = container.bridgeRepository.reportError(null)
}
