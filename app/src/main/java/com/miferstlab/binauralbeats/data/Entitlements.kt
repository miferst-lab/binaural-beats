package com.miferstlab.binauralbeats.data

import com.miferstlab.binauralbeats.BuildConfig

/**
 * Business model: [TRIAL_DAYS]-day free trial (7 in production; build-time
 * `-Pbinaural.trialDays=N`, e.g. 30 for the closed-test build) of the full app from first install, then purchase required.
 * There is no free tier and no per-track tier.
 *
 * During trial: full app access (all modes, all ambients, unlimited listening).
 * After trial without Premium: playback blocked until purchase.
 * Subscribed ([PRODUCT_ID_PREMIUM]): unlimited while the subscription is active.
 *
 * Interaction with the Play free-trial offer: the in-app 7 days (from install) are for users who
 * never subscribed. The Play 7-day trial is only offered once the in-app trial has ended; while the
 * in-app trial is still running, a user who subscribes early gets the plain base plan (no extra
 * trial), so nobody gets 14 free days by accident.
 *
 * The old 30-minute per-session listen clock is retired.
 */
object Entitlements {
    /** In-app trial length in days, from BuildConfig (gradle property `binaural.trialDays`, default 7). */
    const val TRIAL_DAYS: Int = BuildConfig.TRIAL_DAYS

    const val DAY_MS: Long = 24L * 60L * 60L * 1000L

    /**
     * Trial length from first install (wall-clock based, with rollback clamp).
     * Always measured from the stored start date, so an existing install that already has
     * [KEY_TRIAL_START] simply gets TRIAL_DAYS from that original start.
     */
    const val TRIAL_DURATION_MS: Long = TRIAL_DAYS * DAY_MS

    /**
     * Google Play Billing product id for premium unlock.
     * Subscription with two base plans (monthly, yearly), each with a 7-day free-trial offer.
     * See [com.miferstlab.binauralbeats.billing.BillingManager].
     */
    const val PRODUCT_ID_PREMIUM: String = "binaural_premium"

    /** Base plan ids inside the [PRODUCT_ID_PREMIUM] subscription (P1M / P1Y). */
    const val BASE_PLAN_MONTHLY: String = "monthly"
    const val BASE_PLAN_YEARLY: String = "yearly"

    /** SharedPreferences shared by the ViewModel and the playback service. */
    const val PREFS_NAME: String = "binaural"
    const val KEY_PREMIUM: String = "is_premium"
    const val KEY_TRIAL_START: String = "trial_start_ms"
    const val KEY_FURTHEST_NOW: String = "trial_furthest_now_ms"

    /** The single gate: playback is allowed with Premium or during the in-app trial ([TRIAL_DAYS] days). */
    fun hasAccess(
        isPremium: Boolean,
        trialStartMs: Long,
        nowMs: Long,
        trialDurationMs: Long = TRIAL_DURATION_MS
    ): Boolean = isPremium || isTrialActive(trialStartMs, nowMs, trialDurationMs)

    fun trialRemainingMs(trialStartMs: Long, nowMs: Long, trialDurationMs: Long = TRIAL_DURATION_MS): Long {
        if (trialStartMs <= 0L) return trialDurationMs
        val end = trialStartMs + trialDurationMs
        return (end - nowMs).coerceAtLeast(0L)
    }

    fun isTrialActive(trialStartMs: Long, nowMs: Long, trialDurationMs: Long = TRIAL_DURATION_MS): Boolean =
        trialRemainingMs(trialStartMs, nowMs, trialDurationMs) > 0L

    /** Whole days remaining (ceil), for UI. 0 when expired. */
    fun trialRemainingDays(trialStartMs: Long, nowMs: Long, trialDurationMs: Long = TRIAL_DURATION_MS): Int {
        val rem = trialRemainingMs(trialStartMs, nowMs, trialDurationMs)
        if (rem <= 0L) return 0
        return ((rem + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1)
    }
}
