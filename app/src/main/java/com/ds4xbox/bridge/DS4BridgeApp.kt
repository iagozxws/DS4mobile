package com.ds4xbox.bridge

import android.app.Application
import com.ds4xbox.bridge.di.AppContainer

class DS4BridgeApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.shizukuController.start()
    }
}
