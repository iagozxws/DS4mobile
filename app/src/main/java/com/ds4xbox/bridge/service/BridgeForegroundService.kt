package com.ds4xbox.bridge.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.ds4xbox.bridge.DS4BridgeApp
import com.ds4xbox.bridge.R
import com.ds4xbox.bridge.di.AppContainer
import com.ds4xbox.bridge.domain.model.EngineState
import com.ds4xbox.bridge.domain.model.NativeStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class BridgeForegroundService : LifecycleService() {

    private val container: AppContainer
        get() = (application as DS4BridgeApp).container

    private var sessionJob: Job? = null
    private lateinit var notificationManager: NotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Ponte DS4 → Xbox", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Mantém a ponte do controle ativa em segundo plano."
                setShowBadge(false)
            }
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) {
            stopSession()
        } else {
            startSession()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent): IBinder? {
        super.onBind(intent)
        return null
    }

    override fun onDestroy() {
        val bridge = container.bridgeRepository
        if (bridge.serviceActive.value) {  // morte inesperada do serviço: limpa o processo shell
            bridge.setServiceActive(false)
            container.appScope.launch { container.stopBridge() }
        }
        super.onDestroy()
    }

    private fun startSession() {
        try {
            ServiceCompat.startForeground(
                this, NOTIFICATION_ID, buildNotification("Iniciando a ponte…"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } catch (e: Exception) {
            container.bridgeRepository.reportError("Não foi possível iniciar o serviço em primeiro plano: ${e.message}")
            stopSelf()
            return
        }
        if (sessionJob?.isActive == true) return

        val bridge = container.bridgeRepository
        sessionJob = lifecycleScope.launch {
            bridge.setServiceActive(true)

            val first = container.startBridge()
            if (first.isFailure) {
                val msg = first.exceptionOrNull()?.message ?: "Falha ao iniciar a ponte."
                bridge.reportError(msg)
                notify("Erro: $msg")
                delay(2500)
                shutdown()
                return@launch
            }

            coroutineScope {
                // Configurações alteradas na UI valem em tempo real.
                launch {
                    container.settingsRepository.settings.distinctUntilChanged()
                        .collect { container.applySettings(it) }
                }
                // Notificação reflete o estado do motor (sem atualizar a cada pacote de latência).
                launch {
                    bridge.nativeStatus.map { notificationText(it) }.distinctUntilChanged()
                        .collect { notify(it) }
                }
                // Se o serviço shell cair e voltar (ex.: Shizuku reiniciou), reinicia a ponte.
                launch {
                    var wasConnected = true
                    bridge.serviceConnected.collect { connected ->
                        if (connected && !wasConnected) container.startBridge()
                        wasConnected = connected
                    }
                }
            }
        }
    }

    private fun stopSession() {
        sessionJob?.cancel()
        sessionJob = null
        shutdown()
    }

    private fun shutdown() {
        container.bridgeRepository.setServiceActive(false)
        container.appScope.launch { container.stopBridge() }
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun notificationText(status: NativeStatus?): String = when {
        status == null -> "Aguardando o serviço do Shizuku…"
        status.engine == EngineState.ERROR -> "Erro: ${status.error.ifBlank { "falha no motor nativo" }}"
        status.engine == EngineState.WAITING_FOR_DS4 -> "Aguardando o DualShock 4…"
        status.engine == EngineState.RUNNING ->
            "${status.ds4Name.ifBlank { "DualShock 4" }} → Xbox 360 virtual"
        else -> "Iniciando a ponte…"
    }

    private fun notify(text: String) {
        notificationManager.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun buildNotification(text: String): Notification {
        val openApp = packageManager.getLaunchIntentForPackage(packageName)?.let {
            PendingIntent.getActivity(this, 0, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        }
        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, BridgeForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_gamepad)
            .setContentTitle("DS4toXbox Bridge")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openApp)
            .addAction(0, "Parar", stopIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .build()
    }

    companion object {
        const val ACTION_START = "com.ds4xbox.bridge.action.START"
        const val ACTION_STOP = "com.ds4xbox.bridge.action.STOP"
        private const val CHANNEL_ID = "bridge_channel"
        private const val NOTIFICATION_ID = 1001

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, BridgeForegroundService::class.java).setAction(ACTION_START)
            )
        }

        fun stop(context: Context) {
            val intent = Intent(context, BridgeForegroundService::class.java).setAction(ACTION_STOP)
            try {
                context.startService(intent)
            } catch (_: IllegalStateException) {
                context.stopService(intent)
            }
        }
    }
}
