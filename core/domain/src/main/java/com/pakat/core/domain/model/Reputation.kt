package com.pakat.core.domain.model

/**
 * Sender reputation (spec 02 §7): aggregates of the verdicts a sender
 * has accumulated. Counting is verdict-based and INDEPENDENT of
 * quarantine — in Advisory mode nothing is auto-quarantined, yet the
 * counts still move (§7.2). Protected transactional verdicts never
 * count as risky: a bank sending many OTPs must not build risk.
 */
data class SenderReputationStats(
    val addressKey: String,
    val totalAnalyzed: Int = 0,
    val riskyCount: Int = 0,
    val promoCount: Int = 0,
    val protectedCount: Int = 0,
    /** Timestamps of the most recent risky verdicts (ring, newest last). */
    val recentRiskyAtMillis: List<Long> = emptyList(),
)

enum class ReputationFlag {
    /** Many risky verdicts in a short window. */
    BURST,

    /** Many risky verdicts sustained over a day. */
    SUSTAINED,
}

object ReputationCalculator {

    const val BURST_WINDOW_MS = 10 * 60_000L
    const val BURST_MIN = 5
    const val SUSTAINED_WINDOW_MS = 24 * 60 * 60_000L
    const val SUSTAINED_MIN = 10
    const val RISK_THRESHOLD = 0.5
    const val MIN_SAMPLES = 3
    const val MAX_RING = 50

    /** Whether a verdict counts towards the sender's risky tally. */
    fun isRisky(verdict: MessageVerdict): Boolean {
        if (verdict.protectedTransactional) return false
        return verdict.category == MessageCategory.SCAM ||
            verdict.category == MessageCategory.PHISHING ||
            verdict.risk >= RISK_THRESHOLD
    }

    fun flags(stats: SenderReputationStats, nowMillis: Long): Set<ReputationFlag> {
        val result = mutableSetOf<ReputationFlag>()
        val inBurst = stats.recentRiskyAtMillis.count {
            nowMillis - it in 0..BURST_WINDOW_MS
        }
        if (inBurst >= BURST_MIN) result += ReputationFlag.BURST
        val inSustained = stats.recentRiskyAtMillis.count {
            nowMillis - it in 0..SUSTAINED_WINDOW_MS
        }
        if (inSustained >= SUSTAINED_MIN) result += ReputationFlag.SUSTAINED
        return result
    }

    /**
     * Sender risk 0..1 with sample-size damping: with too little
     * history the estimate stays 0 (insufficient data is fail-soft,
     * §8.3.6). Burst/sustained patterns raise a floor. This is a
     * pre-calibration estimate; reputation only ever AMPLIFIES
     * content evidence in the engine, never decides alone (§8.3).
     */
    fun senderRisk(stats: SenderReputationStats, nowMillis: Long): Double {
        if (stats.totalAnalyzed < MIN_SAMPLES) return 0.0
        val ratio = stats.riskyCount.toDouble() / stats.totalAnalyzed
        val damping = minOf(1.0, stats.totalAnalyzed / 20.0)
        var risk = ratio * damping
        val active = flags(stats, nowMillis)
        if (ReputationFlag.BURST in active) risk = maxOf(risk, 0.6)
        if (ReputationFlag.SUSTAINED in active) risk = maxOf(risk, 0.5)
        return minOf(1.0, risk)
    }

    /** Canonical key for a sender address (numeric tails / lowercase id). */
    fun addressKey(address: String): String {
        val trimmed = address.trim()
        val digits = trimmed.filter { it.isDigit() }
        val letters = trimmed.any { it.isLetter() }
        return if (!letters && digits.isNotEmpty()) {
            if (digits.length > 10) digits.takeLast(10) else digits
        } else {
            trimmed.lowercase()
        }
    }
}
