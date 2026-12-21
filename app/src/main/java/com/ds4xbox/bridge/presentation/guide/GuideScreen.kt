package com.ds4xbox.bridge.presentation.guide

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ds4xbox.bridge.data.shizuku.ShizukuController
import com.ds4xbox.bridge.util.HyperOsHelper
import com.ds4xbox.bridge.util.PowerManagement

@Composable
fun GuideScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "Siga na ordem. Os passos 1 a 3 são feitos uma vez; o passo 3 precisa ser repetido após reiniciar o celular.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Step(
            1, "Ativar as Opções do desenvolvedor",
            "Vá em Configurações > Sobre o telefone e toque 7 vezes em “Versão do OS” (ou “Versão do HyperOS”). Depois abra Configurações > Configurações adicionais > Opções do desenvolvedor."
        ) {
            OutlinedButton(onClick = { HyperOsHelper.openDeveloperOptions(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Abrir Opções do desenvolvedor")
            }
        }

        Step(
            2, "Depuração USB e Configurações de segurança",
            "Nas Opções do desenvolvedor, ative “Depuração USB” e também “Depuração USB (Configurações de segurança)”. Na Xiaomi essa segunda opção é a que permite ao Shizuku funcionar corretamente. Em muitos aparelhos o sistema exige um chip SIM e a Conta Mi logada para liberá-la.\n\nSe o Shizuku continuar caindo depois disso, teste também desativar a otimização do sistema (MIUI/HyperOS) nas mesmas opções. Isso pode pedir reinicialização."
        )

        Step(
            3, "Instalar e iniciar o Shizuku",
            "Instale o app Shizuku, conecte-se a uma rede Wi-Fi e, dentro do Shizuku, escolha “Iniciar via Depuração sem fio”: ative a Depuração sem fio, pareie com o código de pareamento e inicie o serviço. Alternativa pelo computador: execute no ADB o script de início indicado na tela do Shizuku.\n\nSem root, o Shizuku para quando o celular reinicia; basta repetir este passo."
        ) {
            OutlinedButton(onClick = { openUrl(context, "https://shizuku.rikka.app/download/") }, modifier = Modifier.fillMaxWidth()) {
                Text("Baixar Shizuku")
            }
            OutlinedButton(
                onClick = {
                    val launch = context.packageManager.getLaunchIntentForPackage(ShizukuController.SHIZUKU_PACKAGE)
                    if (launch != null) context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Abrir Shizuku") }
        }

        Step(
            4, "Autorizar o DS4toXbox Bridge",
            "Volte à aba “Ponte” e toque em “Conceder permissão” no cartão do Shizuku. Se a permissão aparecer como negada, autorize o app dentro do Shizuku, em “Aplicativos autorizados”."
        )

        Step(
            5, "Evitar que o HyperOS encerre a ponte",
            "Defina a economia de bateria do app como “Sem restrições”, ative o início automático e, na tela de apps recentes, trave o DS4toXbox Bridge (toque no ícone do app e escolha o cadeado)."
        ) {
            OutlinedButton(onClick = { PowerManagement.requestIgnoreBatteryOptimizations(context) }, modifier = Modifier.fillMaxWidth()) {
                Text("Remover restrição de bateria")
            }
            if (HyperOsHelper.isXiaomiFamily) {
                OutlinedButton(onClick = { HyperOsHelper.openBatterySaverConfig(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Economia de bateria do app")
                }
                OutlinedButton(onClick = { HyperOsHelper.openAutostart(context) }, modifier = Modifier.fillMaxWidth()) {
                    Text("Início automático")
                }
            }
        }

        Step(
            6, "Parear o DualShock 4",
            "Com o controle desligado, segure os botões PS + Share até a luz piscar rápido e pareie em Configurações > Bluetooth (“Wireless Controller”). Por cabo USB também funciona."
        )

        Step(
            7, "Iniciar a ponte",
            "Na aba “Ponte”, toque em “Iniciar ponte”. Quando o DS4 for detectado, o Xbox 360 virtual é criado e o controle original deixa de enviar comandos direto ao sistema. Use a aba “Testador” para conferir."
        )
    }
}

@Composable
private fun Step(
    number: Int,
    title: String,
    body: String,
    actions: @Composable () -> Unit = {}
) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    Modifier.size(28.dp).background(MaterialTheme.colorScheme.primary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "$number",
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            }
            Text(body, style = MaterialTheme.typography.bodyMedium)
            actions()
        }
    }
}

private fun openUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
    }
}
