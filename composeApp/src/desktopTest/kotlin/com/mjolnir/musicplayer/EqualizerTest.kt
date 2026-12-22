package com.mjolnir.musicplayer

import com.mjolnir.musicplayer.audio.BiquadEqualizer
import com.mjolnir.musicplayer.audio.EqPresets
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EqualizerTest {

    /** Level change in dB of a sine at [hz], once the filters have settled. */
    private fun gainAt(eq: BiquadEqualizer, hz: Double, level: Double = 0.05): Double {
        eq.configure(48_000, 2)
        var sumIn = 0.0
        var sumOut = 0.0
        val frame = DoubleArray(2)
        for (n in 0 until 96_000) {
            val x = level * sin(2 * PI * hz * n / 48_000)
            frame[0] = x; frame[1] = x
            eq.processFrame(frame)
            assertEquals(frame[0], frame[1])
            if (n >= 48_000) { sumIn += x * x; sumOut += frame[0] * frame[0] }
        }
        return 20 * log10(sqrt(sumOut / sumIn))
    }

    @Test fun everyBandChangesItsOwnFrequency() {
        for ((band, hz) in EqPresets.REFERENCE_BANDS_HZ.withIndex()) for (gain in listOf(9f, -9f)) {
            val eq = BiquadEqualizer()
            eq.setBandGainDb(band, gain)
            assertEquals(gain.toDouble(), gainAt(eq, hz.toDouble()), 0.2, "band $hz Hz")
        }
    }

    @Test fun bassBoostLiftsBassOnly() {
        val eq = BiquadEqualizer()
        eq.setBassBoost(1000)
        assertTrue(gainAt(eq, 40.0) > 10)
        assertEquals(0.0, gainAt(eq, 4000.0), 0.2)
    }

    @Test fun theCurveOnScreenMatchesTheSound() {
        val gains = listOf(6f, 5f, 3f, 1f, -2f, -2f, 1f, 4f, 5f, 5f)
        val eq = BiquadEqualizer()
        gains.forEachIndexed { i, gain -> eq.setBandGainDb(i, gain) }
        eq.setBassBoost(500)
        eq.setPreampDb(-6f)
        for (hz in listOf(40.0, 100.0, 700.0, 3000.0, 9000.0)) {
            assertEquals(BiquadEqualizer.responseDb(hz, gains, 500, -6f), gainAt(eq, hz), 0.2, "$hz Hz")
        }
    }

    @Test fun spectrumPeaksWhereTheToneIs() {
        fun loudest(hz: Double): Int {
            val eq = BiquadEqualizer()
            gainAt(eq, hz, level = 0.5)
            val bars = eq.spectrum.bars(30)
            return bars.indices.maxBy { bars[it] }
        }
        assertTrue(loudest(100.0) in 3..6, "${loudest(100.0)}")
        assertTrue(loudest(1000.0) in 14..17, "${loudest(1000.0)}")
        assertTrue(loudest(8000.0) in 25..28, "${loudest(8000.0)}")
    }

    @Test fun flatOrDisabledIsBitExact() {
        val eq = BiquadEqualizer()
        eq.configure(44_100, 2)
        val frame = doubleArrayOf(0.123456789, -0.987654321)
        eq.processFrame(frame)
        assertContentEquals(doubleArrayOf(0.123456789, -0.987654321), frame)
        eq.setBandGainDb(3, 12f)
        eq.setEnabled(false)
        eq.beginBlock()
        eq.processFrame(frame)
        assertContentEquals(doubleArrayOf(0.123456789, -0.987654321), frame)
    }

    @Test fun loudMusicWithEverythingBoostedNeverClips() {
        val eq = BiquadEqualizer()
        repeat(eq.bandCount) { eq.setBandGainDb(it, 15f) }
        eq.setBassBoost(1000)
        eq.configure(44_100, 2)
        val frame = DoubleArray(2)
        for (n in 0 until 44_100) {
            frame[0] = sin(2 * PI * 60 * n / 44_100); frame[1] = sin(2 * PI * 3000 * n / 44_100)
            eq.processFrame(frame)
            assertTrue(abs(frame[0]) <= 1.0 && abs(frame[1]) <= 1.0)
        }
    }
}
