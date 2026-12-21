package com.ds4xbox.bridge.presentation.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ds4xbox.bridge.domain.model.BridgeSettings
import com.ds4xbox.bridge.domain.model.Ds4ProfileMode
import com.ds4xbox.bridge.domain.model.ProbeResult
import com.ds4xbox.bridge.domain.model.ProbeVerdict
import com.ds4xbox.bridge.presentation.common.BackgroundTools
import com.ds4xbox.bridge.presentation.common.InfoLine
import com.ds4xbox.bridge.presentation.common.Level
import com.ds4xbox.bridge.presentation.common.SectionCard
import com.ds4xbox.bridge.presentation.common.StatusCard
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val probe by viewModel.probe.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionCard("Zona morta dos analógicos") {
            DeadzoneSlider("Esquerdo", settings.deadzoneLeft, viewModel::setDeadzoneLeft)
            DeadzoneSlider("Direito", settings.deadzoneRight, viewModel::setDeadzoneRight)
            Text(
                "Valores aplicados em tempo real à ponte em execução. O círculo tracejado no Testador mostra o tamanho da zona morta.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SectionCard("Inverter botões") {
            ToggleRow("Trocar A ↔ B", "Útil para jogos com layout estilo Nintendo.", settings.swapAB, viewModel::setSwapAB)
            ToggleRow("Trocar X ↔ Y", null, settings.swapXY, viewModel::setSwapXY)
            ToggleRow("Trocar analógicos", "Esquerdo ↔ direito.", settings.swapSticks, viewModel::setSwapSticks)
            ToggleRow("Trocar ombros e gatilhos", "LB ↔ RB e LT ↔ RT.", settings.swapShoulders, viewModel::setSwapShoulders)
        }

        SectionCard("Perfil de mapeamento do DS4") {
            ProfileOption("Automático (recomendado)", "Detecta o driver do kernel sozinho.", Ds4ProfileMode.AUTO, settings.profile, viewModel::setProfile)
            ProfileOption("hid-sony", "Sticks X/Y/RX/RY, gatilhos Z/RZ.", Ds4ProfileMode.HID_SONY, settings.profile, viewModel::setProfile)
            ProfileOption("hid-generic", "Sticks X/Y/Z/RZ, gatilhos RX/RY.", Ds4ProfileMode.HID_GENERIC, settings.profile, viewModel::setProfile)
            Text(
                "Mudanças de perfil valem na próxima conexão do controle (pare e inicie a ponte). Só altere se botões ou eixos estiverem trocados.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        DiagnosticCard(probe, onRun = viewModel::runProbe)

        SectionCard("Segundo plano (HyperOS)") {
            BackgroundTools()
        }

        OutlinedButton(onClick = onOpenGuide, modifier = Modifier.fillMaxWidth()) {
            Text("Guia de configuração (Shizuku e HyperOS)")
        }
        TextButton(onClick = viewModel::resetDefaults, modifier = Modifier.fillMaxWidth()) {
            Text("Restaurar padrões")
        }
    }
}

@Composable
private fun DeadzoneSlider(label: String, stored: Float, onCommit: (Float) -> Unit) {
    var drag by remember(stored) { mutableFloatStateOf(stored) }
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text("${(drag * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
        }
        Slider(
            value = drag,
            onValueChange = { drag = it },
            onValueChangeFinished = { onCommit(drag) },
            valueRange = 0f..BridgeSettings.MAX_DEADZONE
        )
    }
}

@Composable
private fun ToggleRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ProfileOption(
    title: String,
    subtitle: String,
    mode: Ds4ProfileMode,
    selected: Ds4ProfileMode,
    onSelect: (Ds4ProfileMode) -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .selectable(selected = mode == selected, onClick = { onSelect(mode) }, role = Role.RadioButton),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = mode == selected, onClick = null)
        Column(Modifier.padding(start = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DiagnosticCard(state: ProbeUiState, onRun: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    SectionCard("Diagnóstico do ambiente") {
        Text(
            "Verifica, com o mesmo privilégio que a ponte usa, se é possível abrir /dev/uinput e se o DS4 é visível.",
            style = MaterialTheme.typography.bodyMedium
        )
        Button(
            onClick = onRun,
            enabled = state !is ProbeUiState.Running,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (state is ProbeUiState.Running) "Testando…" else "Testar ambiente")
        }

        when (state) {
            is ProbeUiState.Failed -> StatusCard("Resultado", Level.ERROR, state.message)
            is ProbeUiState.Done -> {
                val (level, text) = verdictOf(state.result)
                StatusCard("Resultado", level, text) {
                    InfoLine("uid do processo", state.result.uid.toString())
                    state.result.uinputNodes.forEach {
                        InfoLine(it.path, if (it.readWrite) "acessível" else if (it.exists) "sem permissão" else "não existe")
                    }
                    InfoLine("Nós /dev/input negados", state.result.openDenied.toString())
                    state.result.devices.forEach {
                        InfoLine(it.path, "${it.name} (${it.result})")
                    }
                    OutlinedButton(
                        onClick = { clipboard.setText(AnnotatedString(state.result.toReport())) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Copiar relatório") }
                }
            }
            else -> Unit
        }
    }
}

private fun verdictOf(result: ProbeResult): Pair<Level, String> = when (result.verdict) {
    ProbeVerdict.READY -> Level.OK to "Ambiente OK: /dev/uinput acessível e DualShock 4 encontrado."
    ProbeVerdict.DS4_NOT_FOUND ->
        Level.WARN to "/dev/uinput está acessível, mas nenhum DualShock 4 foi encontrado. Conecte o controle e teste de novo."
    ProbeVerdict.NO_INPUT_ACCESS ->
        Level.ERROR to "O processo privilegiado não consegue abrir os nós de /dev/input."
    ProbeVerdict.NO_UINPUT_ACCESS ->
        Level.ERROR to "O uid ${result.uid} não consegue abrir /dev/uinput, então não dá para criar o Xbox virtual. Copie o relatório e leve para análise."
}
