package com.miferstlab.binauralbeats.data

import kotlin.math.log10
import kotlin.math.pow

/**
 * Perceptual (decibel) volume curve — pure Kotlin, JVM-testable.
 *
 * The UI slider stores a *position* s in 0..1 (shown as s·100 %). The audio layer turns it into a linear
 * amplitude gain:
 *
 *     s ≤ 0          → 0 (silence)
 *     s ≥ KNEE       → MAX_GAIN · 10^(RANGE_DB · (s − 1) / 20)      (RANGE_DB = 50 dB)
 *     0 < s < KNEE   → the value at KNEE scaled linearly by s / KNEE (smooth fade into silence)
 *
 * Equal slider steps are equal loudness steps (1 % of slider = 0.5 dB), so the quiet end is no longer
 * squeezed into the first 1–3 %: the old linear gains 1 %…2 % now span about 26 %…38 % of the slider.
 * MAX_GAIN (≈ −3 dB) adds headroom, so the loudest setting is a bit quieter than before.
 */
object VolumeCurve {
    const val RANGE_DB = 50f
    const val MAX_GAIN = 0.7f
    const val KNEE = 0.05f

    /** Default ambient slider position (≈ −16 dB, about a third of the old 0.35 linear default). */
    const val DEFAULT_AMBIENT_POSITION = 0.68f

    fun gainForSlider(position: Float): Float {
        if (position.isNaN() || position <= 0f) return 0f
        val s = position.coerceAtMost(1f)
        val atLeastKnee = maxOf(s, KNEE)
        val db = RANGE_DB * (atLeastKnee - 1f)
        val g = MAX_GAIN * 10f.pow(db / 20f)
        return if (s < KNEE) g * (s / KNEE) else g
    }

    /**
     * Ambient volume stored by ≤ 1.7.x was a linear gain; ≥ 1.8.0 stores the slider position.
     * Keeps the user's current loudness when upgrading (old gains above [MAX_GAIN] clamp to the top).
     */
    fun migratedPosition(storedPosition: Float?, legacyLinearGain: Float?): Float = when {
        storedPosition != null -> storedPosition.coerceIn(0f, 1f)
        legacyLinearGain != null -> sliderForGain(legacyLinearGain.coerceIn(0f, 1f))
        else -> DEFAULT_AMBIENT_POSITION
    }

    /** Inverse of [gainForSlider]; gains above [MAX_GAIN] clamp to 1. Used to migrate old linear values. */
    fun sliderForGain(gain: Float): Float {
        if (gain.isNaN() || gain <= 0f) return 0f
        if (gain >= MAX_GAIN) return 1f
        val kneeGain = gainForSlider(KNEE)
        if (gain < kneeGain) return (gain / kneeGain) * KNEE
        return (1f + 20f * log10(gain / MAX_GAIN) / RANGE_DB).coerceIn(KNEE, 1f)
    }
}
