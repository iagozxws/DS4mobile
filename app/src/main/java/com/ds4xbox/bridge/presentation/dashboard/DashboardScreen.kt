package com.ds4xbox.bridge.presentation.dashboard

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ds4xbox.bridge.domain.model.DashboardState
import com.ds4xbox.bridge.domain.model.EngineState
import com.ds4xbox.bridge.domain.model.NativeStatus
import com.ds4xbox.bridge.domain.model.ShizukuAvailability
import com.ds4xbox.bridge.domain.model.ShizukuState
import com.ds4xbox.bridge.presentation.common.BackgroundTools
import com.ds4xbox.bridge.presentation.common.InfoLine
import com.ds4xbox.bridge.presentation.common.Level
import com.ds4xbox.bridge.presentation.common.StatusCard
import com.ds4xbox.bridge.service.BridgeForegroundService
import com.ds4xbox.bridge.util.HyperOsHelper
import com.ds4xbox.bridge.util.PowerManagement

private const val SHIZUKU_DOWNLOAD_URL = "https://shizuku.rikka.app/download/"

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val state by viewModel.state.collectAsStateWithLifecycle()
    var ignoringBattery by remember { mutableStateOf(PowerManagement.isIgnoringBatteryOptimizations(context)) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshShizuku()
        ignoringBattery = PowerManagement.isIgnoringBatteryOptimizations(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        BridgeForegroundService.start(context)
    }

    fun startBridge() {
        val needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        if (needsNotificationPermission) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            BridgeForegroundService.start(context)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BridgeButton(
            state = state,
            onStart = { startBridge() },
            onStop = { BridgeForegroundService.stop(context) }
        )

        state.displayError?.let { message ->
            StatusCard("Atenção", Level.ERROR, message) {
                TextButton(onClick = viewModel::dismissError) { Text("Dispensar") }
            }
        }

        ShizukuCard(
            state = state.shizuku,
            onRequest = viewModel::requestShizukuPermission,
            onOpen = { viewModel.openShizuku() },
            onDownload = { openUrl(context, SHIZUKU_DOWNLOAD_URL) },
            onGuide = onOpenGuide
        )
        NativeServiceCard(state)
        Ds4Card(state)
        VirtualXboxCard(state)

        if (HyperOsHelper.isXiaomiFamily || !ignoringBattery) {
            StatusCard(
                title = "Segundo plano",
                level = if (ignoringBattery) Level.OK else Level.WARN,
                headline = if (ignoringBattery) "Sem restrição de bateria" else "Otimização de bateria ativa"
            ) {
                Text(
                    if (HyperOsHelper.isXiaomiFamily) {
                        "No HyperOS, deixe a economia de bateria do app em “Sem restrições” e ative o início automático. Sem isso o sistema pode encerrar a ponte com a tela desligada."
                    } else {
                        "Sem isenção de bateria, o sistema pode encerrar a ponte em segundo plano."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
                BackgroundTools()
            }
        }

        OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
            Text("Guia de configuração (Shizuku e HyperOS)")
        }
    }
}

@Composable
private fun BridgeButton(state: DashboardState, onStart: () -> Unit, onStop: () -> Unit) {
    val active = state.bridgeActive
    val enabled = active || state.shizuku.isReady
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(
            onClick = if (active) onStop else onStart,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = if (active) {
                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            } else {
                ButtonDefaults.buttonColors()
            }
        ) {
            Text(if (active) "Parar ponte" else "Iniciar ponte", style = MaterialTheme.typography.titleMedium)
        }
        if (!enabled) {
            Text(
                "Conceda a permissão do Shizuku para poder iniciar.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ShizukuCard(
    state: ShizukuState,
    onRequest: () -> Unit,
    onOpen: () -> Unit,
    onDownload: () -> Unit,
    onGuide: () -> Unit
) {
    val (level, headline) = when (state.availability) {
        ShizukuAvailability.READY -> Level.OK to "Permissão concedida"
        ShizukuAvailability.PERMISSION_NEEDED -> Level.WARN to "Permissão pendente"
        ShizukuAvailability.PERMISSION_DENIED -> Level.ERROR to "Permissão negada"
        ShizukuAvailability.NOT_RUNNING -> Level.ERROR to "Shizuku não está em execução"
        ShizukuAvailability.NOT_INSTALLED -> Level.ERROR to "Shizuku não instalado"
        ShizukuAvailability.UNSUPPORTED -> Level.ERROR to "Versão do Shizuku não suportada"
    }
    StatusCard("Permissão Shizuku", level, headline) {
        when (state.availability) {
            ShizukuAvailability.READY -> {
                InfoLine("Privilégio", state.privilegeLabel)
                InfoLine("Versão da API", state.serverVersion.toString())
            }
            ShizukuAvailability.PERMISSION_NEEDED ->
                Button(onClick = onRequest, modifier = Modifier.fillMaxWidth()) { Text("Conceder permissão") }
            ShizukuAvailability.PERMISSION_DENIED -> {
                Text(
                    "Abra o Shizuku, toque em “Aplicativos autorizados” e autorize o DS4toXbox Bridge.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("Abrir Shizuku") }
            }
            ShizukuAvailability.NOT_RUNNING -> {
                Text(
                    "Abra o Shizuku e inicie-o por Depuração sem fio (ou via ADB).",
                    style = MaterialTheme.typography.bodyMedium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("Abrir Shizuku") }
                    OutlinedButton(onClick = onGuide, modifier = Modifier.weight(1f)) { Text("Ver guia") }
                }
            }
            ShizukuAvailability.NOT_INSTALLED -> {
                Text("Instale o app Shizuku para conceder acesso privilegiado sem root.", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onDownload, modifier = Modifier.weight(1f)) { Text("Baixar Shizuku") }
                    OutlinedButton(onClick = onGuide, modifier = Modifier.weight(1f)) { Text("Ver guia") }
                }
            }
            ShizukuAvailability.UNSUPPORTED ->
                Text("Atualize o app Shizuku para a versão mais recente.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun NativeServiceCard(state: DashboardState) {
    val native = state.native
    val (level, headline) = when {
        native == null && !state.bridgeActive -> Level.IDLE to "Parado"
        native == null -> Level.WARN to "Conectando ao serviço privilegiado…"
        native.engine == EngineState.ERROR -> Level.ERROR to "Erro no motor nativo"
        native.engine == EngineState.WAITING_FOR_DS4 -> Level.WARN to "Em execução, aguardando o DS4"
        native.engine == EngineState.RUNNING -> Level.OK to "Em execução"
        else -> Level.IDLE to "Parado"
    }
    StatusCard("Serviço nativo", level, headline) {
        InfoLine("Serviço Shizuku", if (state.shizuku.serviceConnected) "Conectado" else "Desconectado")
        if (native != null && native.engine == EngineState.RUNNING) {
            InfoLine("Latência interna (último)", formatMs(native.latencyLastUs))
            InfoLine("Latência interna (máx.)", formatMs(native.latencyMaxUs))
            InfoLine("Eventos enviados", native.events.toString())
        }
    }
}

@Composable
private fun Ds4Card(state: DashboardState) {
    val native: NativeStatus? = state.native
    if (native != null && native.ds4Connected) {
        StatusCard("Controle DualShock 4", Level.OK, native.ds4Name.ifBlank { "DualShock 4" }) {
            InfoLine("Conexão", busLabel(native.ds4Bus))
            if (native.ds4Address.isNotBlank()) {
                InfoLine(if (native.ds4Bus == "bluetooth") "MAC" else "ID", native.ds4Address)
            }
            InfoLine("Caminho", native.ds4Path)
            InfoLine("Perfil de mapeamento", native.profile)
            InfoLine("Vibração", if (native.rumbleSupported) "Suportada" else "Indisponível")
        }
    } else {
        StatusCard(
            "Controle DualShock 4",
            if (state.bridgeActive) Level.WARN else Level.IDLE,
            if (state.bridgeActive) "Não detectado" else "Inicie a ponte para detectar"
        ) {
            Text(
                "Pareie por Bluetooth (segure PS + Share até a luz piscar) ou conecte por USB.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun VirtualXboxCard(state: DashboardState) {
    val native = state.native
    val created = native?.virtualCreated == true
    StatusCard(
        "Controle virtual Xbox",
        if (created) Level.OK else Level.IDLE,
        if (created) "Xbox 360 virtual ativo" else "Inativo"
    ) {
        if (created && native != null) {
            InfoLine("Identidade", "Microsoft X-Box 360 pad (045E:028E)")
            InfoLine("Vibração em uso", if (native.rumbleActive) "Sim" else "Não")
        } else {
            Text(
                "O controle virtual é criado assim que o DS4 é detectado e destruído ao parar a ponte.",
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

private fun busLabel(bus: String): String = when (bus) {
    "bluetooth" -> "Bluetooth"
    "usb" -> "USB"
    else -> "Outro"
}

private fun formatMs(us: Long): String = "%.2f ms".format(us / 1000.0)

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}
