package com.ds4xbox.bridge.util

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object PowerManagement {
    fun isIgnoringBatteryOptimizations(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true

    @SuppressLint("BatteryLife")
    fun requestIgnoreBatteryOptimizations(context: Context): Boolean = startFirstAvailable(
        context,
        Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}")),
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
    )
}

object HyperOsHelper {

    /** Xiaomi, Redmi ou POCO (MIUI/HyperOS). */
    val isXiaomiFamily: Boolean
        get() = Build.MANUFACTURER.equals("xiaomi", ignoreCase = true) ||
            Build.BRAND.equals("redmi", ignoreCase = true) ||
            Build.BRAND.equals("poco", ignoreCase = true) ||
            Build.BRAND.equals("xiaomi", ignoreCase = true)

    /** Tela "Início automático" do Security Center. */
    fun openAutostart(context: Context): Boolean = startFirstAvailable(
        context,
        Intent().setComponent(
            ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")
        ),
        appDetailsIntent(context)
    )

    /** Tela "Economia de bateria" do app (Sem restrições). */
    fun openBatterySaverConfig(context: Context): Boolean = startFirstAvailable(
        context,
        Intent().setComponent(
            ComponentName("com.miui.powerkeeper", "com.miui.powerkeeper.ui.HiddenAppsConfigActivity")
        ).putExtra("package_name", context.packageName)
            .putExtra("package_label", "DS4toXbox Bridge"),
        appDetailsIntent(context)
    )

    /** Opções do desenvolvedor (onde ficam a Depuração USB e a "Depuração USB (Configurações de segurança)"). */
    fun openDeveloperOptions(context: Context): Boolean = startFirstAvailable(
        context,
        Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS),
        Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
    )

    fun openAppDetails(context: Context): Boolean = startFirstAvailable(context, appDetailsIntent(context))

    private fun appDetailsIntent(context: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}"))
}

/** Tenta cada Intent em ordem; ignora as que o aparelho não resolve. */
private fun startFirstAvailable(context: Context, vararg intents: Intent): Boolean {
    for (intent in intents) {
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: ActivityNotFoundException) {
        } catch (_: SecurityException) {
        }
    }
    return false
}
