package com.mjolnir.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mjolnir.musicplayer.ui.App

/**
 * Android host for the shared [App] composable. Opens on the Equalizer surface;
 * the library/navigation graph is layered on as the app grows.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { App() }
    }
}
