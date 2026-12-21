package com.ds4xbox.bridge.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.Ds4ProfileMode
import com.ds4xbox.bridge.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.bridgeDataStore: DataStore<Preferences> by preferencesDataStore(name = "bridge_settings")

class SettingsRepositoryImpl(context: Context) : SettingsRepository {

    private val store = context.applicationContext.bridgeDataStore

    override val settings: Flow<BridgeSettings> = store.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { it.toSettings() }
        .distinctUntilChanged()

    override suspend fun update(transform: (BridgeSettings) -> BridgeSettings) {
        store.edit { prefs -> prefs.write(transform(prefs.toSettings())) }
    }

    override suspend fun reset() = update { BridgeSettings() }

    private fun Preferences.toSettings(): BridgeSettings {
        val d = BridgeSettings()
        return BridgeSettings(
            deadzoneLeft = (this[DZ_LEFT] ?: d.deadzoneLeft).coerceIn(0f, BridgeSettings.MAX_DEADZONE),
            deadzoneRight = (this[DZ_RIGHT] ?: d.deadzoneRight).coerceIn(0f, BridgeSettings.MAX_DEADZONE),
            swapAB = this[SWAP_AB] ?: d.swapAB,
            swapXY = this[SWAP_XY] ?: d.swapXY,
            swapSticks = this[SWAP_STICKS] ?: d.swapSticks,
            swapShoulders = this[SWAP_SHOULDERS] ?: d.swapShoulders,
            profile = Ds4ProfileMode.fromCode(this[PROFILE] ?: d.profile.code)
        )
    }

    private fun MutablePreferences.write(s: BridgeSettings) {
        this[DZ_LEFT] = s.deadzoneLeft.coerceIn(0f, BridgeSettings.MAX_DEADZONE)
        this[DZ_RIGHT] = s.deadzoneRight.coerceIn(0f, BridgeSettings.MAX_DEADZONE)
        this[SWAP_AB] = s.swapAB
        this[SWAP_XY] = s.swapXY
        this[SWAP_STICKS] = s.swapSticks
        this[SWAP_SHOULDERS] = s.swapShoulders
        this[PROFILE] = s.profile.code
    }

    private companion object {
        val DZ_LEFT = floatPreferencesKey("deadzone_left")
        val DZ_RIGHT = floatPreferencesKey("deadzone_right")
        val SWAP_AB = booleanPreferencesKey("swap_ab")
        val SWAP_XY = booleanPreferencesKey("swap_xy")
        val SWAP_STICKS = booleanPreferencesKey("swap_sticks")
        val SWAP_SHOULDERS = booleanPreferencesKey("swap_shoulders")
        val PROFILE = intPreferencesKey("ds4_profile")
    }
}
