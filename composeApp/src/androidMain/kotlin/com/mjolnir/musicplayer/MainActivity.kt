package com.mjolnir.musicplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.weight
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.mjolnir.musicplayer.playback.PlayerBar
import com.mjolnir.musicplayer.playback.PlayerController
import com.mjolnir.musicplayer.ui.equalizer.EqualizerScreen
import com.mjolnir.musicplayer.ui.equalizer.EqualizerViewModel
import com.mjolnir.musicplayer.ui.theme.MjolnirTheme

/**
 * Android host. Wires a real [PlayerController] (ExoPlayer + native DSP bound
 * to that player's actual audio session) so picking a song and dragging the
 * EQ produces an audible result — this replaces the earlier standalone demo,
 * whose EQ was bound to an invalid, separately "generated" session that
 * nothing was ever playing through.
 */
class MainActivity : ComponentActivity() {

    private var controller: PlayerController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val playerController = PlayerController(this)
        controller = playerController

        setContent {
            MjolnirTheme {
                Column(Modifier.fillMaxSize()) {
                    PlayerBar(playerController, modifier = Modifier.fillMaxWidth())
                    val eqViewModel = remember { EqualizerViewModel(playerController.equalizer) }
                    EqualizerScreen(eqViewModel, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    override fun onDestroy() {
        controller?.release()
        controller = null
        super.onDestroy()
    }
}
