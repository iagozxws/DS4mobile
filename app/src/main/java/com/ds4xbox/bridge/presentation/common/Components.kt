package com.ds4xbox.bridge.presentation.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ds4xbox.bridge.presentation.theme.StatusColors
import com.ds4xbox.bridge.util.HyperOsHelper
import com.ds4xbox.bridge.util.PowerManagement

enum class Level { OK, WARN, ERROR, IDLE }

fun Level.color(): Color = when (this) {
    Level.OK -> StatusColors.ok
    Level.WARN -> StatusColors.warn
    Level.ERROR -> StatusColors.error
    Level.IDLE -> StatusColors.idle
}

@Composable
fun StatusDot(level: Level, modifier: Modifier = Modifier) {
    Box(modifier.size(10.dp).background(level.color(), CircleShape))
}

@Composable
fun StatusCard(
    title: String,
    level: Level,
    headline: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusDot(level)
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(headline, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun SectionCard(title: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
        )
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
fun InfoLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f).padding(start = 12.dp)
        )
    }
}

/** Atalhos de bateria / início automático / opções do desenvolvedor. */
@Composable
fun BackgroundTools(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = { PowerManagement.requestIgnoreBatteryOptimizations(context) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Remover restrição de bateria") }

        if (HyperOsHelper.isXiaomiFamily) {
            OutlinedButton(
                onClick = { HyperOsHelper.openBatterySaverConfig(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Economia de bateria do app (Sem restrições)") }
            OutlinedButton(
                onClick = { HyperOsHelper.openAutostart(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Início automático") }
        }

        OutlinedButton(
            onClick = { HyperOsHelper.openDeveloperOptions(context) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Opções do desenvolvedor") }
    }
}
