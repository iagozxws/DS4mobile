package com.ds4xbox.bridge.data.repository

import com.ds4xbox.bridge.data.NativeJson
import com.ds4xbox.bridge.data.shizuku.ShizukuController
import com.ds4xbox.bridge.domain.model.BridgeException
import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.GamepadState
import com.ds4xbox.bridge.domain.model.NativeStatus
import com.ds4xbox.bridge.domain.model.ProbeResult
import com.ds4xbox.bridge.domain.model.ShizukuState
import com.ds4xbox.bridge.domain.repository.BridgeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class BridgeRepositoryImpl(
    private val controller: ShizukuController,
    scope: CoroutineScope
) : BridgeRepository {

    private val _serviceActive = MutableStateFlow(false)
    override val serviceActive: StateFlow<Boolean> = _serviceActive.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    override val shizukuState: StateFlow<ShizukuState> = controller.state

    override val serviceConnected: StateFlow<Boolean> =
        controller.service.map { it != null }.stateIn(scope, SharingStarted.Eagerly, false)

    override val nativeStatus: StateFlow<NativeStatus?> = flow<NativeStatus?> {
        while (true) {
            val json = controller.call { it.getStatus() }.getOrNull()
            emit(json?.let { NativeJson.parseStatus(it) })
            delay(STATUS_POLL_MS)
        }
    }
        .flowOn(Dispatchers.IO)
        .stateIn(scope, SharingStarted.WhileSubscribed(1500), null)

    override fun observeGamepad(): Flow<GamepadState> = flow {
        while (true) {
            val raw = controller.call { it.readState() }.getOrNull()
            emit(GamepadState.fromRaw(raw))
            delay(GAMEPAD_POLL_MS)
        }
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.IO)

    override fun refreshShizuku() = controller.refresh()

    override fun requestShizukuPermission() = controller.requestPermission()

    override fun openShizukuApp(): Boolean = controller.openShizukuApp()

    override fun setServiceActive(active: Boolean) {
        _serviceActive.value = active
        controller.setAutoBind(active)
        if (active) _lastError.value = null
    }

    override fun reportError(message: String?) {
        _lastError.value = message
    }

    override suspend fun startBridge(settings: BridgeSettings): Result<Unit> {
        val shizuku = controller.state.value
        if (!shizuku.isReady) return fail(BridgeException.ShizukuNotReady(shizuku.availability))

        controller.ensureBound()
        controller.awaitService(SERVICE_TIMEOUT_MS)
            ?: return fail(BridgeException.ServiceUnavailable(controller.state.value.serviceError))

        val result = controller.call { svc ->
            svc.setConfig(settings.deadzoneLeft, settings.deadzoneRight, settings.nativeFlags, settings.profile.code)
            if (!svc.start()) throw BridgeException.NativeStartFailed()
        }
        result.exceptionOrNull()?.let { _lastError.value = it.message }
        return result
    }

    override suspend fun stopBridge(): Result<Unit> {
        controller.setAutoBind(false)
        controller.call { it.stop() }
        controller.unbind(remove = true)  // destrói o processo shell (destroy() -> exit)
        return Result.success(Unit)
    }

    override suspend fun applySettings(settings: BridgeSettings): Result<Unit> =
        controller.call {
            it.setConfig(settings.deadzoneLeft, settings.deadzoneRight, settings.nativeFlags, settings.profile.code)
        }

    override suspend fun probeEnvironment(): Result<ProbeResult> {
        val shizuku = controller.state.value
        if (!shizuku.isReady) return Result.failure(BridgeException.ShizukuNotReady(shizuku.availability))

        controller.ensureBound()
        controller.awaitService(SERVICE_TIMEOUT_MS)
            ?: return Result.failure(BridgeException.ServiceUnavailable(controller.state.value.serviceError))

        val json = controller.call { it.probe() }
        // Se a ponte não está ativa, não deixa o processo shell pendurado após o diagnóstico.
        if (!_serviceActive.value) controller.unbind(remove = true)

        return json.mapCatching { NativeJson.parseProbe(it) ?: throw BridgeException.InvalidResponse() }
    }

    private fun fail(e: BridgeException): Result<Unit> {
        _lastError.value = e.message
        return Result.failure(e)
    }

    private companion object {
        const val STATUS_POLL_MS = 500L
        const val GAMEPAD_POLL_MS = 16L
        const val SERVICE_TIMEOUT_MS = 10_000L
    }
}
