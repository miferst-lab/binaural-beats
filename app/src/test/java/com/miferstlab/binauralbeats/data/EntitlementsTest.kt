package com.miferstlab.binauralbeats.data

import com.miferstlab.binauralbeats.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EntitlementsTest {
    private val day = Entitlements.DAY_MS
    private val sevenDays = 7L * day
    private val thirtyDays = 30L * day

    @Test
    fun trialLengthComesFromBuildConfig() {
        assertEquals(BuildConfig.TRIAL_DAYS, Entitlements.TRIAL_DAYS)
        assertEquals(BuildConfig.TRIAL_DAYS * day, Entitlements.TRIAL_DURATION_MS)
        assertEquals(Entitlements.TRIAL_DAYS, PlaybackState().trialDaysRemaining)
    }

    @Test
    fun defaultDurationMatchesConfiguredDays() {
        val start = 1_700_000_000_000L
        val n = Entitlements.TRIAL_DAYS.toLong()
        assertEquals(Entitlements.TRIAL_DAYS, Entitlements.trialRemainingDays(start, start))
        assertTrue(Entitlements.hasAccess(false, start, start + n * day - 1))
        assertFalse(Entitlements.hasAccess(false, start, start + n * day))
    }

    @Test
    fun trialActiveWithinSevenDays() {
        val start = 1_000_000L
        assertTrue(Entitlements.isTrialActive(start, start + day, sevenDays))
        assertTrue(Entitlements.isTrialActive(start, start + 6 * day, sevenDays))
        assertFalse(Entitlements.isTrialActive(start, start + 7 * day, sevenDays))
        assertFalse(Entitlements.isTrialActive(start, start + 8 * day, sevenDays))
    }

    @Test
    fun remainingDaysCeil() {
        val start = 1_000_000L
        assertEquals(7, Entitlements.trialRemainingDays(start, start, sevenDays))
        assertEquals(7, Entitlements.trialRemainingDays(start, start + 1, sevenDays))
        assertEquals(1, Entitlements.trialRemainingDays(start, start + 6 * day + 1, sevenDays))
        assertEquals(0, Entitlements.trialRemainingDays(start, start + 7 * day, sevenDays))
    }

    @Test
    fun fullAccessForSevenDaysThenBlockedUntilPurchase() {
        val start = 1_700_000_000_000L
        assertTrue(Entitlements.hasAccess(false, start, start, sevenDays))
        assertTrue(Entitlements.hasAccess(false, start, start + 7 * day - 1, sevenDays))
        assertFalse(Entitlements.hasAccess(false, start, start + 7 * day, sevenDays))
        assertFalse(Entitlements.hasAccess(false, start, start + 30 * day, sevenDays))
        assertTrue(Entitlements.hasAccess(true, start, start + 30 * day, sevenDays))
        // No trial start recorded yet (first launch) = full trial.
        assertTrue(Entitlements.hasAccess(false, 0L, start, sevenDays))
    }

    @Test
    fun thirtyDayTrialCountsFromExistingStoredStart() {
        // Install that started (and stored trial_start_ms) 10 days ago under a 7-day build:
        // already expired there, but with 30 days it gets 20 more days from the same start.
        val start = 1_700_000_000_000L
        val now = start + 10 * day
        assertFalse(Entitlements.hasAccess(false, start, now, sevenDays))
        assertTrue(Entitlements.hasAccess(false, start, now, thirtyDays))
        assertEquals(20, Entitlements.trialRemainingDays(start, now, thirtyDays))
        assertTrue(Entitlements.hasAccess(false, start, start + 30 * day - 1, thirtyDays))
        assertFalse(Entitlements.hasAccess(false, start, start + 30 * day, thirtyDays))
        assertEquals(30, Entitlements.trialRemainingDays(0L, now, thirtyDays))
    }
}
