package com.mjolnir.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mjolnir.musicplayer.ui.equalizer.EqualizerScreen
import com.mjolnir.musicplayer.ui.equalizer.EqualizerViewModel
import com.mjolnir.musicplayer.ui.theme.MjolnirTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity host. This scaffold opens directly on the Equalizer surface —
 * the showcase component — with the full library/navigation graph layered in as
 * the app grows.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MjolnirTheme {
                val eqViewModel: EqualizerViewModel = viewModel()
                EqualizerScreen(viewModel = eqViewModel)
            }
        }
    }
}
