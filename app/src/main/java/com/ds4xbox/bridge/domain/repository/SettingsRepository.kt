package com.ds4xbox.bridge.domain.repository

import com.ds4xbox.bridge.domain.model.BridgeSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<BridgeSettings>
    suspend fun update(transform: (BridgeSettings) -> BridgeSettings)
    suspend fun reset()
}
