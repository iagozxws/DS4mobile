package com.ds4xbox.bridge.presentation.settings

import android.os.Build
import com.ds4xbox.bridge.domain.model.ProbeResult

/** Relatório em texto simples para colar numa conversa de suporte. */
fun ProbeResult.toReport(): String = buildString {
    appendLine("DS4toXbox Bridge - relatorio do ambiente")
    appendLine("Aparelho: ${Build.MANUFACTURER} ${Build.MODEL}")
    appendLine("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT}) | ${Build.DISPLAY}")
    appendLine("uid do processo privilegiado: $uid")
    appendLine("Veredito: $verdict")
    uinputNodes.forEach {
        appendLine("uinput ${it.path}: existe=${it.exists} leitura/escrita=${it.readWrite}")
    }
    appendLine("/dev/input legivel: $inputDirReadable | nos negados: $openDenied")
    if (devices.isEmpty()) appendLine("Nenhum no Sony encontrado")
    devices.forEach {
        appendLine(
            "${it.path} | ${it.name} | ${it.vendorId}:${it.productId} | ${it.bus} | " +
                "${it.result} | perfil=${it.profile} | vibracao=${it.rumble}"
        )
    }
}
