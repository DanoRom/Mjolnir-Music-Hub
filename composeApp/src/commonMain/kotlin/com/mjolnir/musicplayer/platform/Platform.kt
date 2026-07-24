package com.mjolnir.musicplayer.platform

import androidx.compose.runtime.Composable
import com.mjolnir.musicplayer.audio.AudioEqualizer

/** Short host name shown in the UI header ("Android" / "Windows" / …). */
expect fun platformName(): String

/**
 * Provides the platform's DSP equalizer, remembered for the composition.
 *  - Android → native audiofx effects bound to the ExoPlayer session.
 *  - Desktop → software biquad filter bank on the JVM audio stream.
 */
@Composable
expect fun rememberAudioEqualizer(): AudioEqualizer
