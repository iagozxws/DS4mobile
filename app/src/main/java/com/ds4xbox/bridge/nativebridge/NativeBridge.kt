package com.ds4xbox.bridge.nativebridge

/** Ponte JNI. Só deve ser usada dentro do UserService (processo shell do Shizuku). */
object NativeBridge {
    @Volatile
    var isLoaded: Boolean = false
        private set

    /**
     * Tenta System.loadLibrary primeiro; se falhar (processo shell sem library path do app),
     * carrega pelo caminho absoluto. O System.load é chamado daqui para que o JNI_OnLoad
     * encontre esta classe via FindClass.
     */
    @Synchronized
    fun ensureLoaded(nativeLibDir: String?) {
        if (isLoaded) return
        try {
            System.loadLibrary("ds4bridge")
        } catch (first: UnsatisfiedLinkError) {
            if (nativeLibDir.isNullOrEmpty()) throw first
            System.load("$nativeLibDir/libds4bridge.so")
        }
        isLoaded = true
    }

    @JvmStatic external fun nativeStart(): Boolean
    @JvmStatic external fun nativeStop()
    @JvmStatic external fun nativeIsRunning(): Boolean
    @JvmStatic external fun nativeSetConfig(deadzoneLeft: Float, deadzoneRight: Float, flags: Int, profile: Int)
    @JvmStatic external fun nativeReadState(out: IntArray): Boolean
    @JvmStatic external fun nativeGetStatus(): String
    @JvmStatic external fun nativeProbe(): String
}
