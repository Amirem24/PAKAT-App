package com.pakat.core.domain.model

/** Message categories (spec 02 §8.1). */
enum class MessageCategory {
    PERSONAL,
    BANKING_OTP,
    SERVICE,
    PROMOTION,
    SCAM,
    PHISHING,
    UNKNOWN,
}

/**
 * One piece of rule evidence (spec 02 §8.1 `R_rule[]`): which rule
 * fired, how strongly, and the user-facing reason code it maps to.
 * [weak] marks §4.2 weak signals — capped by the engine and never
 * decisive on their own.
 */
data class RuleEvidence(
    val ruleId: String,
    val reasonCode: String,
    val category: MessageCategory,
    val strength: Double,
    val weak: Boolean = false,
    val threat: Boolean = false,
)

/** Security warning flags (spec 02 §4.3) — independent of the category. */
enum class WarningFlag {
    SUSPICIOUS_USSD_ACTION,
    SUSPICIOUS_CALL_REQUEST,
    OTP_SHARING_REQUEST,
    SENDER_ID_CONTENT_MISMATCH,
}

/**
 * The analysis verdict for one message (spec 02 §8). [risk] is the
 * rule-evidence aggregation — pre-calibration in M3a (no ML exists
 * yet; §8.5 thresholds are experiment starting points). In Advisory
 * mode a verdict can only label and warn: it never moves a message
 * out of the Inbox by itself.
 *
 * [protectedTransactional] is the §4.3 Banking/OTP gate output: when
 * true the message is exempt from any automatic quarantine in every
 * mode, and no score, reputation or personal offset may override it.
 */
data class MessageVerdict(
    val category: MessageCategory = MessageCategory.UNKNOWN,
    val risk: Double = 0.0,
    val evidence: List<RuleEvidence> = emptyList(),
    val protectedTransactional: Boolean = false,
    val warningFlags: Set<WarningFlag> = emptySet(),
    /**
     * The warning threshold that applies to [risk] (§8.5: thresholds
     * act on P_final and ship in the AI Core package). Verdicts from
     * the calibrated path carry the package's T_warning; anything
     * else uses the M3a default.
     */
    val warningThreshold: Double = WARNING_RISK_THRESHOLD,
) {
    /** UI-facing reason codes: evidence first, then warning flags (§8.6). */
    val reasonCodes: List<String>
        get() = (evidence.map { it.reasonCode } + warningFlags.map { it.name }).distinct()

    val hasWarning: Boolean
        get() = warningFlags.isNotEmpty() || risk >= warningThreshold

    companion object {
        /** Fail-open default (§8.3.6): no analysis → Unknown, Inbox. */
        val UNKNOWN = MessageVerdict()

        /** Advisory warning prominence threshold on the aggregated risk. */
        const val WARNING_RISK_THRESHOLD = 0.5
    }
}
