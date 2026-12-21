package com.ds4xbox.bridge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.presentation.dashboard.DashboardViewModel
import com.ds4xbox.bridge.presentation.settings.SettingsViewModel
import com.ds4xbox.bridge.presentation.tester.TesterViewModel

class AppViewModelFactory(private val container: AppContainer) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(DashboardViewModel::class.java) -> DashboardViewModel(container) as T
        modelClass.isAssignableFrom(TesterViewModel::class.java) -> TesterViewModel(container) as T
        modelClass.isAssignableFrom(SettingsViewModel::class.java) -> SettingsViewModel(container) as T
        else -> throw IllegalArgumentException("ViewModel desconhecido: ${modelClass.name}")
    }
}
