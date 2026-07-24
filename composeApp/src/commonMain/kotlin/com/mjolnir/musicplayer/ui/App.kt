package com.mjolnir.musicplayer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mjolnir.musicplayer.platform.rememberAudioEqualizer
import com.mjolnir.musicplayer.ui.equalizer.EqualizerScreen
import com.mjolnir.musicplayer.ui.equalizer.EqualizerViewModel
import com.mjolnir.musicplayer.ui.theme.MjolnirTheme

/**
 * Shared application root. The same composable is hosted by the Android activity
 * and the desktop window — it opens on the Equalizer surface (the showcase),
 * with the library/navigation graph layered on as the app grows.
 */
@Composable
fun App() {
    MjolnirTheme {
        val equalizer = rememberAudioEqualizer()
        val viewModel = remember(equalizer) { EqualizerViewModel(equalizer) }
        EqualizerScreen(viewModel = viewModel)
    }
}
