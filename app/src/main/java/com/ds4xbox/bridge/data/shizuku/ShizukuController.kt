package com.ds4xbox.bridge.data.shizuku

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.IBinder
import com.ds4xbox.bridge.BuildConfig
import com.ds4xbox.bridge.IBridgeService
import com.ds4xbox.bridge.domain.model.BridgeException
import com.ds4xbox.bridge.domain.model.ShizukuAvailability
import com.ds4xbox.bridge.domain.model.ShizukuState
import com.ds4xbox.bridge.shizuku.BridgeUserService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

/** Gerencia permissão, ciclo de vida do binder do Shizuku e o bind do UserService. */
class ShizukuController(context: Context, private val scope: CoroutineScope) {

    private val appContext = context.applicationContext

    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private val _service = MutableStateFlow<IBridgeService?>(null)
    val service: StateFlow<IBridgeService?> = _service.asStateFlow()

    @Volatile private var autoBind = false
    @Volatile private var rebindBlocked = false
    private var bindRequested = false  // protegido por synchronized(this)
    private var rebindJob: Job? = null

    private val userServiceArgs = Shizuku.UserServiceArgs(
        ComponentName(appContext.packageName, BridgeUserService::class.java.name)
    )
        .processNameSuffix("bridge")
        .tag("ds4bridge")
        .daemon(false)
        .version(BuildConfig.VERSION_CODE)

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refresh()
        if (autoBind) bindInternal(force = false)
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        synchronized(this) { bindRequested = false }
        setService(null)
    }

    private val permissionResultListener =
        Shizuku.OnRequestPermissionResultListener { _, _ ->
            refresh()
            if (autoBind) bindInternal(force = false)
        }

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            if (binder == null || !binder.pingBinder()) {
                synchronized(this@ShizukuController) { bindRequested = false }
                setError("Binder do serviço inválido.")
                return
            }
            val svc = IBridgeService.Stub.asInterface(binder)
            scope.launch(Dispatchers.IO) {
                val error = try {
                    svc.initialize(appContext.applicationInfo.nativeLibraryDir)
                } catch (e: Exception) {
                    e.message ?: e.javaClass.simpleName
                }
                if (error.isNullOrEmpty()) {
                    setError(null)
                    setService(svc)
                } else {
                    rebindBlocked = true  // erro permanente: não ficar em loop
                    setError(error)
                    unbind(remove = true)
                }
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            synchronized(this@ShizukuController) { bindRequested = false }
            setService(null)
            scheduleRebind()
        }

        override fun onBindingDied(name: ComponentName?) {
            onServiceDisconnected(name)
        }
    }

    fun start() {
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        Shizuku.addRequestPermissionResultListener(permissionResultListener)
        refresh()
    }

    fun setAutoBind(enabled: Boolean) {
        autoBind = enabled
        if (!enabled) rebindJob?.cancel()
    }

    fun refresh() {
        var uid = -1
        var version = -1
        val availability = try {
            if (!Shizuku.pingBinder()) {
                if (isShizukuInstalled()) ShizukuAvailability.NOT_RUNNING else ShizukuAvailability.NOT_INSTALLED
            } else if (Shizuku.isPreV11()) {
                ShizukuAvailability.UNSUPPORTED
            } else {
                uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
                version = runCatching { Shizuku.getVersion() }.getOrDefault(-1)
                when {
                    Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuAvailability.READY
                    Shizuku.shouldShowRequestPermissionRationale() -> ShizukuAvailability.PERMISSION_DENIED
                    else -> ShizukuAvailability.PERMISSION_NEEDED
                }
            }
        } catch (_: Throwable) {
            ShizukuAvailability.NOT_RUNNING
        }
        val connected = _service.value != null
        _state.update {
            it.copy(
                availability = availability,
                privilegeUid = uid,
                serverVersion = version,
                serviceConnected = connected
            )
        }
    }

    fun requestPermission() {
        refresh()
        when (_state.value.availability) {
            ShizukuAvailability.PERMISSION_NEEDED ->
                try { Shizuku.requestPermission(REQUEST_CODE) } catch (_: Throwable) { }
            ShizukuAvailability.PERMISSION_DENIED -> openShizukuApp()
            else -> Unit
        }
    }

    fun openShizukuApp(): Boolean {
        val intent = appContext.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE) ?: return false
        return try {
            appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Pedido explícito de bind (reseta o bloqueio de erros permanentes anteriores). */
    fun ensureBound() {
        rebindBlocked = false
        bindInternal(force = false)
    }

    fun unbind(remove: Boolean) {
        rebindJob?.cancel()
        synchronized(this) { bindRequested = false }
        setService(null)
        try {
            Shizuku.unbindUserService(userServiceArgs, connection, remove)
        } catch (_: Throwable) {
        }
    }

    suspend fun awaitService(timeoutMs: Long): IBridgeService? =
        withTimeoutOrNull(timeoutMs) { _service.filterNotNull().first() }

    suspend fun <T> call(block: (IBridgeService) -> T): Result<T> = withContext(Dispatchers.IO) {
        val svc = _service.value
            ?: return@withContext Result.failure<T>(BridgeException.ServiceUnavailable(null))
        try {
            Result.success(block(svc))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun bindInternal(force: Boolean) {
        synchronized(this) {
            if (_service.value != null) return
            if (bindRequested && !force) return
            if (!canUseShizuku()) return
            bindRequested = true
        }
        try {
            Shizuku.bindUserService(userServiceArgs, connection)
        } catch (t: Throwable) {
            synchronized(this) { bindRequested = false }
            setError("Falha ao vincular ao Shizuku: ${t.message ?: t.javaClass.simpleName}")
        }
    }

    private fun scheduleRebind() {
        if (!autoBind || rebindBlocked) return
        rebindJob?.cancel()
        rebindJob = scope.launch {
            while (isActive && autoBind && !rebindBlocked && _service.value == null) {
                delay(1500)
                bindInternal(force = true)
                delay(3000)  // tempo para o serviço reconectar antes de tentar de novo
            }
        }
    }

    private fun canUseShizuku(): Boolean = try {
        Shizuku.pingBinder() && !Shizuku.isPreV11() &&
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    private fun isShizukuInstalled(): Boolean = try {
        appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    private fun setService(svc: IBridgeService?) {
        _service.value = svc
        refresh()
    }

    private fun setError(message: String?) {
        _state.update { it.copy(serviceError = message) }
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val REQUEST_CODE = 4242
    }
}
