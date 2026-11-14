package com.miferstlab.binauralbeats.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.log10

class VolumeCurveTest {

    private fun db(g: Float) = 20f * log10(g)

    @Test
    fun zeroAndNegativeAreSilent() {
        assertEquals(0f, VolumeCurve.gainForSlider(0f), 0f)
        assertEquals(0f, VolumeCurve.gainForSlider(-0.2f), 0f)
        assertEquals(0f, VolumeCurve.gainForSlider(Float.NaN), 0f)
    }

    @Test
    fun topIsMaxGainWithHeadroom() {
        assertEquals(VolumeCurve.MAX_GAIN, VolumeCurve.gainForSlider(1f), 1e-6f)
        assertEquals(VolumeCurve.MAX_GAIN, VolumeCurve.gainForSlider(1.5f), 1e-6f)
        assertTrue(VolumeCurve.MAX_GAIN < 1f)
    }

    @Test
    fun strictlyIncreasing() {
        var prev = 0f
        for (i in 1..1000) {
            val g = VolumeCurve.gainForSlider(i / 1000f)
            assertTrue("not increasing at $i", g > prev)
            prev = g
        }
    }

    @Test
    fun equalSliderStepsAreEqualDecibelStepsAboveKnee() {
        val step = db(VolumeCurve.gainForSlider(0.51f)) - db(VolumeCurve.gainForSlider(0.50f))
        assertEquals(VolumeCurve.RANGE_DB / 100f, step, 1e-3f)
        val step2 = db(VolumeCurve.gainForSlider(0.11f)) - db(VolumeCurve.gainForSlider(0.10f))
        assertEquals(step, step2, 1e-3f)
    }

    @Test
    fun oldOneToTwoPercentGainSpansMoreThanTenPercentOfSlider() {
        val s1 = VolumeCurve.sliderForGain(0.01f)
        val s2 = VolumeCurve.sliderForGain(0.02f)
        assertTrue("span ${s2 - s1}", s2 - s1 >= 0.10f)
        assertTrue(s1 in 0.2f..0.3f)
        // and 1 % of slider at the bottom is far quieter than the old 1 % linear gain
        assertTrue(VolumeCurve.gainForSlider(0.01f) < 0.001f)
        assertTrue(VolumeCurve.gainForSlider(0.05f) < 0.003f)
    }

    @Test
    fun inverseRoundTrips() {
        for (i in 0..100) {
            val s = i / 100f
            assertEquals("s=$s", s, VolumeCurve.sliderForGain(VolumeCurve.gainForSlider(s)), 1e-4f)
        }
        assertEquals(1f, VolumeCurve.sliderForGain(0.95f), 0f)
        assertEquals(0f, VolumeCurve.sliderForGain(0f), 0f)
    }

    @Test
    fun migrationKeepsLegacyLoudness() {
        val pos = VolumeCurve.migratedPosition(null, 0.35f)
        assertEquals(0.35f, VolumeCurve.gainForSlider(pos), 1e-4f)
        val quiet = VolumeCurve.migratedPosition(null, 0.02f)
        assertEquals(0.02f, VolumeCurve.gainForSlider(quiet), 1e-5f)
        assertEquals(1f, VolumeCurve.migratedPosition(null, 1f), 0f)
        assertEquals(0f, VolumeCurve.migratedPosition(null, 0f), 0f)
    }

    @Test
    fun migrationPrefersNewValueAndHasDefault() {
        assertEquals(0.4f, VolumeCurve.migratedPosition(0.4f, 0.9f), 0f)
        assertEquals(VolumeCurve.DEFAULT_AMBIENT_POSITION, VolumeCurve.migratedPosition(null, null), 0f)
    }

    @Test
    fun defaultsAreQuieterThanOldLinearDefaults() {
        val oldDefaults = mapOf(
            BinauralMode.RELAX to 0.35f, BinauralMode.FOCUS to 0.35f, BinauralMode.READING to 0.32f,
            BinauralMode.ENERGY to 0.38f, BinauralMode.SLEEP to 0.22f,
            BinauralMode.MEDITATION to 0.30f, BinauralMode.CUSTOM to 0.30f
        )
        for ((mode, old) in oldDefaults) {
            val g = VolumeCurve.gainForSlider(mode.defaultVolume)
            assertTrue("$mode", g < old * 0.6f && g > old * 0.2f)
        }
        assertTrue(VolumeCurve.gainForSlider(BinauralMode.SLEEP.defaultVolume) <
            VolumeCurve.gainForSlider(BinauralMode.RELAX.defaultVolume))
    }
}
