package com.pakat.core.domain

import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.Rule
import com.pakat.core.domain.model.RuleEngine
import com.pakat.core.domain.model.RuleMatchType
import com.pakat.core.domain.model.RulePack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleEngineTest {

    private val now = 1_700_000_000_000L

    private fun pack(vararg rules: Rule) = RulePack("test", 1, rules.toList())

    private fun rule(
        id: String,
        category: MessageCategory,
        type: RuleMatchType,
        pattern: String,
        weight: Double,
        weak: Boolean = false,
        threat: Boolean = false,
        validUntil: Long? = null,
    ) = Rule(
        id = id,
        category = category,
        matchType = type,
        pattern = pattern,
        weight = weight,
        reasonCode = "RC_$id",
        weak = weak,
        threat = threat,
        validUntilMillis = validUntil,
    )

    @Test
    fun optOutMarkerLabelsPromotionWithoutRisk() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "optout", MessageCategory.PROMOTION,
                    RuleMatchType.REGEX_LIMITED, "لغو\\s*11", 0.35, weak = true,
                ),
            ),
            sender = "30001234",
            body = "فروش ویژه امروز! برای لغو ۱۱ ارسال کنید",
            nowMillis = now,
        )
        assertEquals(MessageCategory.PROMOTION, verdict.category)
        assertEquals(0.0, verdict.risk, 0.001)
        assertFalse(verdict.hasWarning)
    }

    @Test
    fun optOutVariantsMatch() {
        val p = pack(
            rule(
                "optout", MessageCategory.PROMOTION,
                RuleMatchType.REGEX_LIMITED, "لغو\\s*11", 0.35, weak = true,
            ),
        )
        for (body in listOf("لغو11", "لغو ۱۱", "لغو 11")) {
            val v = RuleEngine.evaluate(p, "30001", body, now)
            assertEquals("body=$body", MessageCategory.PROMOTION, v.category)
        }
    }

    @Test
    fun weakOnlyScamEvidenceNeverDecisive() {
        // §4.2: prize word + short URL + bulk sender — all weak.
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "prize", MessageCategory.SCAM,
                    RuleMatchType.TOKEN, "جایزه", 0.4, weak = true,
                ),
                rule(
                    "short", MessageCategory.PHISHING,
                    RuleMatchType.DOMAIN, "bit.ly", 0.4, weak = true,
                ),
                rule(
                    "bulk", MessageCategory.PROMOTION,
                    RuleMatchType.SENDER_PREFIX, "5000", 0.2, weak = true,
                ),
            ),
            sender = "500012345",
            body = "شما برنده جایزه شدید bit.ly/xyz",
            nowMillis = now,
        )
        assertEquals(MessageCategory.UNKNOWN, verdict.category)
        assertTrue("weak cap holds: risk=${verdict.risk}", verdict.risk <= 0.45)
        assertFalse(verdict.hasWarning)
        assertEquals(3, verdict.evidence.size)
    }

    @Test
    fun strongRuleMakesPhishingDecisive() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "lookalike", MessageCategory.PHISHING,
                    RuleMatchType.DOMAIN, "bank-mellat.xyz", 0.8,
                ),
                rule(
                    "prize", MessageCategory.SCAM,
                    RuleMatchType.TOKEN, "جایزه", 0.25, weak = true,
                ),
            ),
            sender = "989121112233",
            body = "برای دریافت جایزه وارد شوید http://bank-mellat.xyz/login",
            nowMillis = now,
        )
        assertEquals(MessageCategory.PHISHING, verdict.category)
        assertEquals(0.8, verdict.risk, 0.001)
        assertTrue(verdict.hasWarning)
    }

    @Test
    fun threatRuleRaisesCritical() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "feed-domain", MessageCategory.PHISHING,
                    RuleMatchType.DOMAIN, "evil.example.com", 0.5, threat = true,
                ),
            ),
            sender = "989121112233",
            body = "see evil.example.com now",
            nowMillis = now,
        )
        assertEquals(MessageCategory.PHISHING, verdict.category)
        assertTrue(verdict.risk >= 0.95)
    }

    @Test
    fun subdomainMatchesDomainRule() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "d", MessageCategory.PHISHING,
                    RuleMatchType.DOMAIN, "bit.ly", 0.3, weak = true,
                ),
            ),
            sender = "1",
            body = "go to https://sub.bit.ly/abc",
            nowMillis = now,
        )
        // bit.ly's registrable domain is bit.ly itself; the subdomain
        // host reduces to it.
        assertEquals(1, verdict.evidence.size)
    }

    @Test
    fun expiredRuleDoesNotFire() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "old", MessageCategory.SCAM, RuleMatchType.TOKEN,
                    "جایزه", 0.9, validUntil = now - 1,
                ),
            ),
            sender = "1",
            body = "جایزه",
            nowMillis = now,
        )
        assertEquals(MessageCategory.UNKNOWN, verdict.category)
        assertTrue(verdict.evidence.isEmpty())
    }

    @Test
    fun senderPatternWildcard() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "bulk98", MessageCategory.PROMOTION,
                    RuleMatchType.SENDER_PATTERN, "989000*", 0.4, weak = true,
                ),
            ),
            sender = "989000123456",
            body = "ad",
            nowMillis = now,
        )
        assertEquals(MessageCategory.PROMOTION, verdict.category)
    }

    @Test
    fun reputationAmplifiesOnlyExistingEvidence() {
        val p = pack(
            rule(
                "short", MessageCategory.PHISHING,
                RuleMatchType.DOMAIN, "bit.ly", 0.4, weak = true,
            ),
        )
        val noEvidence = RuleEngine.evaluate(p, "1", "hello", now, senderRisk = 1.0)
        assertEquals(0.0, noEvidence.risk, 0.001)

        val withEvidence = RuleEngine.evaluate(
            p, "1", "bit.ly/x", now, senderRisk = 1.0,
        )
        assertTrue(withEvidence.risk > 0.4)
        assertTrue(
            withEvidence.reasonCodes.contains("SENDER_REPUTATION_HIGH_RISK"),
        )
    }

    @Test
    fun plainMessageIsUnknown() {
        val verdict = RuleEngine.evaluate(
            pack(
                rule(
                    "prize", MessageCategory.SCAM,
                    RuleMatchType.TOKEN, "جایزه", 0.25, weak = true,
                ),
            ),
            sender = "989121112233",
            body = "سلام، فردا ساعت ۵ می‌بینمت",
            nowMillis = now,
        )
        assertEquals(MessageCategory.UNKNOWN, verdict.category)
        assertEquals(0.0, verdict.risk, 0.001)
    }

    @Test
    fun extractDomainsHandlesIranianSecondLevel() {
        val domains = RuleEngine.extractDomains("visit https://shop.example.co.ir/x")
        assertTrue(domains.contains("example.co.ir"))
    }
}
