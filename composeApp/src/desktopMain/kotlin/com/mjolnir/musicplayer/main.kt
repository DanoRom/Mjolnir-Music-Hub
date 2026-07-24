package com.mjolnir.musicplayer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.mjolnir.musicplayer.ui.App

/**
 * Desktop (Windows / macOS / Linux) entry point. Hosts the same shared [App]
 * composable the Android activity does — one UI, two platforms.
 */
fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Mjölnir",
        state = rememberWindowState(size = DpSize(460.dp, 860.dp)),
    ) {
        App()
    }
}
