package com.ds4xbox.bridge.shizuku

import com.ds4xbox.bridge.IBridgeService
import com.ds4xbox.bridge.nativebridge.NativeBridge
import kotlin.system.exitProcess

/**
 * Instanciado pelo Shizuku via reflexão em um processo separado (app_process) com privilégio
 * de shell. Precisa de construtor público sem argumentos.
 */
class BridgeUserService : IBridgeService.Stub() {

    override fun destroy() {
        if (NativeBridge.isLoaded) {
            try {
                NativeBridge.nativeStop()
            } catch (_: Throwable) {
            }
        }
        exitProcess(0)
    }

    override fun initialize(nativeLibDir: String?): String {
        return try {
            NativeBridge.ensureLoaded(nativeLibDir)
            ""
        } catch (t: Throwable) {
            "Falha ao carregar libds4bridge.so: ${t.message ?: t.javaClass.simpleName}"
        }
    }

    override fun start(): Boolean = NativeBridge.isLoaded && NativeBridge.nativeStart()

    override fun stop() {
        if (NativeBridge.isLoaded) NativeBridge.nativeStop()
    }

    override fun isRunning(): Boolean = NativeBridge.isLoaded && NativeBridge.nativeIsRunning()

    override fun setConfig(deadzoneLeft: Float, deadzoneRight: Float, flags: Int, profile: Int) {
        if (NativeBridge.isLoaded) NativeBridge.nativeSetConfig(deadzoneLeft, deadzoneRight, flags, profile)
    }

    override fun readState(): IntArray {
        val out = IntArray(10)
        if (!NativeBridge.isLoaded) return out
        val tmp = IntArray(9)
        val running = NativeBridge.nativeReadState(tmp)
        System.arraycopy(tmp, 0, out, 0, 9)
        out[9] = if (running) 1 else 0
        return out
    }

    override fun getStatus(): String =
        if (NativeBridge.isLoaded) NativeBridge.nativeGetStatus() else "{\"state\":0}"

    override fun probe(): String =
        if (NativeBridge.isLoaded) NativeBridge.nativeProbe() else "{}"
}
