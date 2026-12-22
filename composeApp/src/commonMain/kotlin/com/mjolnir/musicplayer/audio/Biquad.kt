package com.mjolnir.musicplayer.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A single biquad IIR filter (RBJ "Audio EQ Cookbook" coefficients), the DSP
 * building block of the equalizer. Keeps its own per-instance delay
 * state, so one biquad handles one channel of one band.
 */
class Biquad {
    private var b0 = 1.0; private var b1 = 0.0; private var b2 = 0.0
    private var a1 = 0.0; private var a2 = 0.0
    private var z1 = 0.0; private var z2 = 0.0   // transposed direct-form II state

    /** Peaking EQ centered at [freq] with [gainDb] and quality [q]. */
    fun setPeaking(sampleRate: Int, freq: Double, gainDb: Double, q: Double) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * q)

        val b0n = 1 + alpha * a
        val b1n = -2 * cosW
        val b2n = 1 - alpha * a
        val a0 = 1 + alpha / a
        val a1n = -2 * cosW
        val a2n = 1 - alpha / a
        normalize(b0n, b1n, b2n, a0, a1n, a2n)
    }

    /** Low-shelf, used for the dedicated bass-boost stage. */
    fun setLowShelf(sampleRate: Int, freq: Double, gainDb: Double, q: Double = 0.707) {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freq / sampleRate
        val cosW = cos(w0)
        val alpha = sin(w0) / (2.0 * q)
        val twoSqrtAalpha = 2.0 * sqrt(a) * alpha

        val b0n = a * ((a + 1) - (a - 1) * cosW + twoSqrtAalpha)
        val b1n = 2 * a * ((a - 1) - (a + 1) * cosW)
        val b2n = a * ((a + 1) - (a - 1) * cosW - twoSqrtAalpha)
        val a0 = (a + 1) + (a - 1) * cosW + twoSqrtAalpha
        val a1n = -2 * ((a - 1) + (a + 1) * cosW)
        val a2n = (a + 1) + (a - 1) * cosW - twoSqrtAalpha
        normalize(b0n, b1n, b2n, a0, a1n, a2n)
    }

    private fun normalize(b0n: Double, b1n: Double, b2n: Double, a0: Double, a1n: Double, a2n: Double) {
        b0 = b0n / a0; b1 = b1n / a0; b2 = b2n / a0
        a1 = a1n / a0; a2 = a2n / a0
    }

    /** Process one sample (transposed direct form II). */
    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }

    /** Level change this filter causes at [freq], in dB. */
    fun gainDbAt(freq: Double, sampleRate: Int): Double {
        val w = 2.0 * PI * freq / sampleRate
        fun power(c0: Double, c1: Double, c2: Double): Double {
            val re = c0 + c1 * cos(w) + c2 * cos(2 * w)
            val im = c1 * sin(w) + c2 * sin(2 * w)
            return re * re + im * im
        }
        return 10.0 * log10(power(b0, b1, b2) / power(1.0, a1, a2))
    }

    fun reset() { z1 = 0.0; z2 = 0.0 }
}
