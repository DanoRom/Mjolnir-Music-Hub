package com.mjolnir.musicplayer.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.mjolnir.musicplayer.audio.AudioEqualizer
import com.mjolnir.musicplayer.audio.BiquadEqualizer

actual fun platformName(): String {
    val os = System.getProperty("os.name")?.lowercase().orEmpty()
    return when {
        os.contains("win") -> "Windows"
        os.contains("mac") -> "macOS"
        os.contains("nux") || os.contains("nix") -> "Linux"
        else -> "Desktop"
    }
}

/** Desktop uses the in-house software biquad DSP — no OS audio-effect exists. */
@Composable
actual fun rememberAudioEqualizer(): AudioEqualizer = remember { BiquadEqualizer() }
