package com.ds4xbox.bridge

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ds4xbox.bridge.presentation.navigation.MainApp
import com.ds4xbox.bridge.presentation.theme.DS4BridgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as DS4BridgeApp).container
        setContent {
            DS4BridgeTheme {
                MainApp(container)
            }
        }
    }
}
