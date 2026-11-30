package com.pakat.core.domain.model

/**
 * How a rule matches (spec 02 §4.4 — a limited, safe allowlist).
 * REGEX_LIMITED patterns are length-capped at parse time and applied
 * to length-capped input; uncontrolled regex is forbidden.
 */
enum class RuleMatchType {
    /** Normalized body contains the pattern as a substring. */
    EXACT,

    /** Sender starts with the pattern (e.g. bulk-sender families). */
    SENDER_PREFIX,

    /** Normalized body contains the pattern as a whole token. */
    TOKEN,

    /** Any URL extracted from the body has this registrable domain (or a subdomain of it). */
    DOMAIN,

    /** Sender matches the pattern shape: digits with `*` as a wildcard run. */
    SENDER_PATTERN,

    /** Limited regex over the normalized body. */
    REGEX_LIMITED,
}

/**
 * One declarative rule (spec 02 §4.4). [weight] is the risk
 * contribution 0..1 when the rule fires at full strength.
 * [weak] rules are §4.2 signals: their combined contribution is
 * capped by the engine and they can never alone yield Scam/Phishing.
 * [threat] rules are the signed high-confidence threat entries (e.g.
 * a confirmed phishing domain) — only they may raise Critical risk.
 */
data class Rule(
    val id: String,
    val category: MessageCategory,
    val matchType: RuleMatchType,
    val pattern: String,
    val weight: Double,
    val reasonCode: String,
    val priority: Int = 0,
    val weak: Boolean = false,
    val threat: Boolean = false,
    val validFromMillis: Long? = null,
    val validUntilMillis: Long? = null,
) {
    fun isValidAt(epochMillis: Long): Boolean =
        (validFromMillis == null || epochMillis >= validFromMillis) &&
            (validUntilMillis == null || epochMillis <= validUntilMillis)
}

/**
 * A versioned, declarative rule pack — the unit the AI Core updater
 * ships (spec 02 §10). Contains data only: no code, no scripts.
 */
data class RulePack(
    val packId: String,
    val version: Int,
    val rules: List<Rule>,
    /**
     * The versioned transactional-sender list for the OTP Guard's
     * known-sender criterion (§4.3): sender ids whose messages may be
     * protected when they ALSO match a transactional template. Ships
     * empty in the baseline — entries arrive with signed pack updates,
     * never invented locally.
     */
    val transactionalSenders: Set<String> = emptySet(),
)
