package com.ds4xbox.bridge.presentation.tester

import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ds4xbox.bridge.domain.model.GamepadState
import com.ds4xbox.bridge.domain.model.XboxButton
import com.ds4xbox.bridge.presentation.common.Level
import com.ds4xbox.bridge.presentation.common.StatusCard
import com.ds4xbox.bridge.presentation.common.StatusDot
import com.ds4xbox.bridge.presentation.theme.StatusColors
import com.ds4xbox.bridge.presentation.theme.XboxColors
import kotlin.math.hypot

@Composable
fun TesterScreen(viewModel: TesterViewModel, modifier: Modifier = Modifier) {
    val pad by viewModel.gamepad.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val bridgeActive by viewModel.bridgeActive.collectAsStateWithLifecycle()

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        StatusBanner(pad.active, bridgeActive)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TriggerBar("LT", pad.leftTrigger, Modifier.weight(1f))
            TriggerBar("RT", pad.rightTrigger, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ButtonChip("LB", pad.isPressed(XboxButton.LB), Modifier.weight(1f))
            ButtonChip("RB", pad.isPressed(XboxButton.RB), Modifier.weight(1f))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StickPad(
                "Analógico esquerdo", pad.leftX, pad.leftY,
                pad.isPressed(XboxButton.LS), settings.deadzoneLeft, Modifier.weight(1f)
            )
            StickPad(
                "Analógico direito", pad.rightX, pad.rightY,
                pad.isPressed(XboxButton.RS), settings.deadzoneRight, Modifier.weight(1f)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DpadView(pad.dpadUp, pad.dpadDown, pad.dpadLeft, pad.dpadRight, Modifier.weight(1f).padding(8.dp))
            FaceButtons(pad, Modifier.weight(1f).padding(8.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ButtonChip("Back", pad.isPressed(XboxButton.BACK), Modifier.weight(1f))
            ButtonChip("Guide", pad.isPressed(XboxButton.GUIDE), Modifier.weight(1f))
            ButtonChip("Start", pad.isPressed(XboxButton.START), Modifier.weight(1f))
        }

        RawValuesCard(pad)
        SystemControllersCard(bridgeActive)
    }
}

@Composable
private fun StatusBanner(active: Boolean, bridgeActive: Boolean) {
    val (level, title, text) = when {
        active -> Triple(Level.OK, "Lendo como Xbox 360", "Valores já traduzidos pelo motor nativo, exatamente como são enviados ao controle virtual.")
        bridgeActive -> Triple(Level.WARN, "Aguardando o controle", "A ponte está ativa. Conecte o DS4 e mova um analógico.")
        else -> Triple(Level.IDLE, "Ponte parada", "Inicie a ponte na aba “Ponte” para ver os eventos traduzidos.")
    }
    StatusCard("Estado", level, title) {
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun TriggerBar(label: String, value: Int, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text("$value", style = MaterialTheme.typography.labelLarge, fontFamily = FontFamily.Monospace)
        }
        LinearProgressIndicator(
            progress = { value / 255f },
            modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)),
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun ButtonChip(label: String, pressed: Boolean, modifier: Modifier = Modifier) {
    val bg = if (pressed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (pressed) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = fg, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun StickPad(
    label: String,
    x: Int,
    y: Int,
    pressed: Boolean,
    deadzone: Float,
    modifier: Modifier = Modifier
) {
    val outline = MaterialTheme.colorScheme.outline
    val track = MaterialTheme.colorScheme.surfaceVariant
    val knobColor = if (pressed) StatusColors.warn else MaterialTheme.colorScheme.primary

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).padding(4.dp)) {
            val radius = size.minDimension / 2f
            val c = center
            drawCircle(track, radius, c)
            drawCircle(outline, radius, c, style = Stroke(2.dp.toPx()))
            if (deadzone > 0f) {
                drawCircle(
                    outline.copy(alpha = 0.7f), radius * deadzone, c,
                    style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f)))
                )
            }
            drawLine(outline.copy(alpha = 0.35f), Offset(c.x - radius, c.y), Offset(c.x + radius, c.y), 1.dp.toPx())
            drawLine(outline.copy(alpha = 0.35f), Offset(c.x, c.y - radius), Offset(c.x, c.y + radius), 1.dp.toPx())

            var nx = x / 32768f
            var ny = y / 32768f
            val mag = hypot(nx, ny)
            if (mag > 1f) {
                nx /= mag
                ny /= mag
            }
            val knob = radius * 0.22f
            val pos = Offset(c.x + nx * (radius - knob), c.y + ny * (radius - knob))
            drawCircle(knobColor, knob, pos)
            if (pressed) drawCircle(Color.White, knob, pos, style = Stroke(2.dp.toPx()))
        }
        Text("X %6d   Y %6d".format(x, y), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun DpadView(up: Boolean, down: Boolean, left: Boolean, right: Boolean, modifier: Modifier = Modifier) {
    Column(modifier.aspectRatio(1f)) {
        Row(Modifier.weight(1f)) {
            Spacer(Modifier.weight(1f))
            DpadCell(up)
            Spacer(Modifier.weight(1f))
        }
        Row(Modifier.weight(1f)) {
            DpadCell(left)
            DpadCell(false, isCenter = true)
            DpadCell(right)
        }
        Row(Modifier.weight(1f)) {
            Spacer(Modifier.weight(1f))
            DpadCell(down)
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun RowScope.DpadCell(active: Boolean, isCenter: Boolean = false) {
    val color = when {
        active -> MaterialTheme.colorScheme.primary
        isCenter -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    Box(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(2.dp)
            .background(color, RoundedCornerShape(6.dp))
    )
}

@Composable
private fun FaceButtons(pad: GamepadState, modifier: Modifier = Modifier) {
    Box(modifier.aspectRatio(1f)) {
        FaceButton("Y", pad.isPressed(XboxButton.Y), XboxColors.y, Modifier.align(Alignment.TopCenter))
        FaceButton("A", pad.isPressed(XboxButton.A), XboxColors.a, Modifier.align(Alignment.BottomCenter))
        FaceButton("X", pad.isPressed(XboxButton.X), XboxColors.x, Modifier.align(Alignment.CenterStart))
        FaceButton("B", pad.isPressed(XboxButton.B), XboxColors.b, Modifier.align(Alignment.CenterEnd))
    }
}

@Composable
private fun FaceButton(label: String, pressed: Boolean, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(if (pressed) color else color.copy(alpha = 0.2f))
            .border(2.dp, color, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(label, fontWeight = FontWeight.Bold, color = if (pressed) Color.Black else color)
    }
}

@Composable
private fun RawValuesCard(pad: GamepadState) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Valores brutos (saída Xbox)", style = MaterialTheme.typography.labelLarge)
            val mono = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
            Text("LX %6d   LY %6d".format(pad.leftX, pad.leftY), style = mono)
            Text("RX %6d   RY %6d".format(pad.rightX, pad.rightY), style = mono)
            Text("LT %3d      RT %3d".format(pad.leftTrigger, pad.rightTrigger), style = mono)
            Text("HAT %2d,%2d   BTN 0x%03X".format(pad.hatX, pad.hatY, pad.buttons), style = mono)
        }
    }
}

private data class SystemPad(val id: Int, val name: String, val vendor: Int, val product: Int) {
    val isXbox360: Boolean get() = vendor == 0x045e && product == 0x028e
    val isDualShock4: Boolean get() = vendor == 0x054c
}

private fun queryPads(manager: InputManager): List<SystemPad> {
    return manager.inputDeviceIds.toList().mapNotNull { id: Int ->
        val d = manager.getInputDevice(id) ?: return@mapNotNull null
        val gamepad = (d.sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val joystick = (d.sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        if (gamepad || joystick) SystemPad(id, d.name, d.vendorId, d.productId) else null
    }
}

/** Confirma, do ponto de vista do próprio Android, quais controles existem no sistema. */
@Composable
private fun SystemControllersCard(bridgeActive: Boolean) {
    val context = LocalContext.current
    var pads by remember { mutableStateOf(emptyList<SystemPad>()) }

    DisposableEffect(context) {
        val manager = context.getSystemService(InputManager::class.java)
        val refresh = { pads = queryPads(manager) }
        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) = refresh()
            override fun onInputDeviceRemoved(deviceId: Int) = refresh()
            override fun onInputDeviceChanged(deviceId: Int) = refresh()
        }
        refresh()
        manager.registerInputDeviceListener(listener, Handler(Looper.getMainLooper()))
        onDispose { manager.unregisterInputDeviceListener(listener) }
    }

    val xboxSeen = pads.any { it.isXbox360 }
    val level = when {
        xboxSeen -> Level.OK
        bridgeActive -> Level.WARN
        else -> Level.IDLE
    }
    val headline = when {
        xboxSeen -> "Android reconhece um Xbox 360"
        bridgeActive -> "Xbox 360 virtual ainda não apareceu"
        else -> "Nenhum Xbox 360 no sistema"
    }
    StatusCard("Controles que o Android enxerga", level, headline) {
        if (pads.isEmpty()) {
            Text("Nenhum gamepad ou joystick listado pelo sistema.", style = MaterialTheme.typography.bodyMedium)
        }
        pads.forEach { p ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(if (p.isXbox360) Level.OK else Level.IDLE)
                Column(Modifier.weight(1f)) {
                    Text(p.name, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "%04x:%04x".format(p.vendor, p.product) +
                            if (p.isXbox360) " · virtual" else if (p.isDualShock4) " · original" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }
    }
}
