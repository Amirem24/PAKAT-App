package com.pakat.core.domain.model

/**
 * The fast rule engine (spec 02 §4): matches a [RulePack] against one
 * message and aggregates the evidence into a [MessageVerdict].
 *
 * Aggregation rules (§4.2 + §8):
 * - Per category, strong (non-weak) weights sum directly; weak
 *   weights are capped at [WEAK_CAP] in total, so weak signals alone
 *   can never cross the warning threshold.
 * - SCAM/PHISHING are *decisive* categories: they are only assigned
 *   when at least one non-weak rule (or a threat rule) fired for
 *   them. Weak-only scam/phishing evidence is retained on the
 *   verdict but the category stays UNKNOWN.
 * - A fired threat rule raises the risk to at least
 *   [THREAT_RISK_FLOOR] — the only path to Critical in M3a.
 * - Verdict risk is the score of the risk-bearing categories
 *   (SCAM/PHISHING) only; PROMOTION/SERVICE scores label the message
 *   without inflating its risk.
 * - Sender reputation ([senderRisk], §7) only amplifies existing
 *   content evidence — it is never a verdict on its own (§8.3).
 */
object RuleEngine {

    const val WEAK_CAP = 0.45
    const val THREAT_RISK_FLOOR = 0.95
    const val CATEGORY_MIN_SCORE = 0.3
    private const val MAX_BODY_CHARS = 4000
    private const val REPUTATION_AMPLIFY = 0.3

    private val URL_REGEX = Regex(
        "(?i)(?:https?://|www\\.)[^\\s<>\"'\\]]+",
    )
    private val BARE_DOMAIN_REGEX = Regex(
        "(?i)\\b[a-z0-9-]+(?:\\.[a-z0-9-]+)*\\." +
            "(?:com|ir|net|org|io|me|ly|gy|gd|xyz|top|click|link|info|biz|online|site|shop|store)\\b",
    )

    fun evaluate(
        pack: RulePack,
        sender: String,
        body: String,
        nowMillis: Long,
        senderRisk: Double = 0.0,
    ): MessageVerdict {
        val normalizedBody = SearchNormalizer.normalize(body.take(MAX_BODY_CHARS))
        val domains = extractDomains(body)
        val tokens = normalizedBody.split(Regex("[^\\p{L}\\p{N}]+"))
            .filter { it.isNotEmpty() }
            .toSet()
        val senderTrimmed = sender.trim()

        val evidence = mutableListOf<RuleEvidence>()
        for (rule in pack.rules) {
            if (!rule.isValidAt(nowMillis)) continue
            val matched = when (rule.matchType) {
                RuleMatchType.EXACT ->
                    normalizedBody.contains(SearchNormalizer.normalize(rule.pattern))

                RuleMatchType.TOKEN ->
                    SearchNormalizer.normalize(rule.pattern) in tokens

                RuleMatchType.SENDER_PREFIX ->
                    senderTrimmed.startsWith(rule.pattern)

                RuleMatchType.SENDER_PATTERN ->
                    senderPatternMatches(rule.pattern, senderTrimmed)

                RuleMatchType.DOMAIN ->
                    domains.any { it == rule.pattern || it.endsWith(".${rule.pattern}") }

                RuleMatchType.REGEX_LIMITED -> runCatching {
                    Regex(rule.pattern).containsMatchIn(normalizedBody)
                }.getOrDefault(false)
            }
            if (matched) {
                evidence += RuleEvidence(
                    ruleId = rule.id,
                    reasonCode = rule.reasonCode,
                    category = rule.category,
                    strength = rule.weight,
                    weak = rule.weak,
                    threat = rule.threat,
                )
            }
        }
        if (evidence.isEmpty()) return MessageVerdict.UNKNOWN

        // Per-category scores with the weak cap.
        val scores = mutableMapOf<MessageCategory, Double>()
        val hasStrong = mutableMapOf<MessageCategory, Boolean>()
        for ((category, items) in evidence.groupBy { it.category }) {
            val strong = items.filter { !it.weak }.sumOf { it.strength }
            val weak = items.filter { it.weak }.sumOf { it.strength }
            scores[category] = minOf(1.0, strong + minOf(weak, WEAK_CAP))
            hasStrong[category] = items.any { !it.weak || it.threat }
        }

        var category = scores.entries
            .filter { it.value >= CATEGORY_MIN_SCORE }
            .maxByOrNull { it.value }
            ?.key ?: MessageCategory.UNKNOWN
        // §4.2: weak-only evidence never yields a decisive category.
        if ((category == MessageCategory.SCAM || category == MessageCategory.PHISHING) &&
            hasStrong[category] != true
        ) {
            category = MessageCategory.UNKNOWN
        }

        var risk = maxOf(
            scores[MessageCategory.SCAM] ?: 0.0,
            scores[MessageCategory.PHISHING] ?: 0.0,
        )
        val threatFired = evidence.any { it.threat }
        if (threatFired) {
            risk = maxOf(risk, THREAT_RISK_FLOOR)
            // The threat rule's category wins when it is decisive.
            val threatCategory = evidence.first { it.threat }.category
            if (threatCategory == MessageCategory.SCAM ||
                threatCategory == MessageCategory.PHISHING
            ) {
                category = threatCategory
            }
        }

        // Reputation amplifies existing risk evidence only (§8.3).
        val finalEvidence = evidence.toMutableList()
        if (senderRisk > 0.0 && risk > 0.0) {
            val boost = senderRisk * REPUTATION_AMPLIFY
            risk = minOf(1.0, risk + boost)
            finalEvidence += RuleEvidence(
                ruleId = "sender-reputation",
                reasonCode = "SENDER_REPUTATION_HIGH_RISK",
                category = if (category == MessageCategory.PHISHING) {
                    MessageCategory.PHISHING
                } else {
                    MessageCategory.SCAM
                },
                strength = boost,
            )
        }

        return MessageVerdict(
            category = category,
            risk = risk,
            evidence = finalEvidence,
        )
    }

    /**
     * Domains of every URL-ish token in the raw body: each full host
     * AND its registrable domain, so a rule can name either a whole
     * host (evil.example.com) or a registrable domain (bit.ly).
     */
    fun extractDomains(body: String): Set<String> {
        val hosts = mutableSetOf<String>()
        fun addHost(host: String) {
            if (host.isBlank()) return
            hosts += host
            registrableDomain(host)?.let { hosts += it }
        }
        for (match in URL_REGEX.findAll(body)) {
            val host = match.value
                .substringAfter("://", match.value)
                .removePrefix("www.")
                .substringBefore('/')
                .substringBefore('?')
                .substringBefore(':')
                .lowercase()
            addHost(host)
        }
        for (match in BARE_DOMAIN_REGEX.findAll(body)) {
            addHost(match.value.lowercase())
        }
        return hosts
    }

    private fun registrableDomain(host: String): String? {
        val labels = host.split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return null
        // Handle common Iranian second-level domains (co.ir, ac.ir…).
        val take = if (labels.size >= 3 &&
            labels.last() == "ir" &&
            labels[labels.size - 2] in setOf("co", "ac", "gov", "org", "net", "id", "sch")
        ) {
            3
        } else {
            2
        }
        return labels.takeLast(take).joinToString(".")
    }

    private fun senderPatternMatches(pattern: String, sender: String): Boolean {
        val regex = StringBuilder("^")
        for (ch in pattern) {
            if (ch == '*') regex.append(".*") else regex.append(Regex.escape(ch.toString()))
        }
        regex.append('$')
        return runCatching { Regex(regex.toString()).matches(sender) }.getOrDefault(false)
    }
}
