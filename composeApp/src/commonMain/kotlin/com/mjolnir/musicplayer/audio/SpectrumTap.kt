package com.mjolnir.musicplayer.audio

import kotlin.concurrent.Volatile
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin

/**
 * Keeps the last few milliseconds of what is being played, so the interface can
 * draw a spectrum. The audio thread only stores samples; the maths happens in
 * [bars], on whichever thread draws. A torn read is harmless here.
 */
class SpectrumTap {
    private val ring = FloatArray(SIZE)
    @Volatile private var at = 0
    @Volatile private var sampleRate = 44_100

    internal fun configure(sampleRate: Int) {
        this.sampleRate = sampleRate
        ring.fill(0f)
    }

    internal fun add(frame: DoubleArray) {
        var sum = 0.0
        for (x in frame) sum += x
        val i = at
        ring[i] = (sum / frame.size).toFloat()
        at = (i + 1) and (SIZE - 1)
    }

    /** Levels of [count] bands from low to high, each 0..1. */
    fun bars(count: Int): FloatArray {
        val re = FloatArray(SIZE)
        val im = FloatArray(SIZE)
        val start = at
        for (i in 0 until SIZE) re[i] = ring[(start + i) and (SIZE - 1)] * WINDOW[i]
        fft(re, im)
        val binHz = sampleRate.toDouble() / SIZE
        val top = minOf(16_000.0, sampleRate * 0.45)
        return FloatArray(count) { band ->
            val from = (LOWEST * (top / LOWEST).pow(band.toDouble() / count) / binHz).toInt().coerceIn(1, SIZE / 2 - 1)
            val to = (LOWEST * (top / LOWEST).pow((band + 1.0) / count) / binHz).toInt().coerceIn(from, SIZE / 2 - 1)
            var peak = 0f
            for (i in from..to) peak = maxOf(peak, re[i] * re[i] + im[i] * im[i])
            // A full-scale sine reaches SIZE / 4 with this window.
            val db = 10 * log10(peak / ((SIZE / 4f) * (SIZE / 4f)) + 1e-9f)
            ((db + 60f) / 60f).coerceIn(0f, 1f)
        }
    }

    private fun fft(re: FloatArray, im: FloatArray) {
        var j = 0
        for (i in 1 until SIZE) {
            var bit = SIZE shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val t = re[i]; re[i] = re[j]; re[j] = t
            }
        }
        var length = 2
        while (length <= SIZE) {
            val half = length / 2
            val step = SIZE / length
            for (block in 0 until SIZE step length) for (k in 0 until half) {
                val c = COS[k * step]
                val s = -SIN[k * step]
                val a = block + k
                val b = a + half
                val tr = re[b] * c - im[b] * s
                val ti = re[b] * s + im[b] * c
                re[b] = re[a] - tr; im[b] = im[a] - ti
                re[a] += tr; im[a] += ti
            }
            length *= 2
        }
    }

    private companion object {
        const val SIZE = 2048 // a power of two
        const val LOWEST = 40.0
        val WINDOW = FloatArray(SIZE) { (0.5 - 0.5 * cos(2 * PI * it / SIZE)).toFloat() }
        val COS = FloatArray(SIZE / 2) { cos(2 * PI * it / SIZE).toFloat() }
        val SIN = FloatArray(SIZE / 2) { sin(2 * PI * it / SIZE).toFloat() }
    }
}
