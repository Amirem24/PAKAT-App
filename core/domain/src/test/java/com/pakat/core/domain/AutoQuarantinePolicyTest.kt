package com.pakat.core.domain

import com.pakat.core.domain.aicore.AutoQuarantinePolicy
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.WarningFlag
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The §8.3 safety-gate matrix for automatic quarantine (M3c).
 * Every gate must veto on its own; only the all-clear case fires.
 * Includes the Protective-mode OTP battery (doc 04 §M3c exit):
 * protected transactional messages are never auto-quarantined,
 * however high the score.
 */
class AutoQuarantinePolicyTest {

    private fun verdict(
        category: MessageCategory = MessageCategory.PHISHING,
        risk: Double = 0.97,
        protected: Boolean = false,
        flags: Set<WarningFlag> = emptySet(),
    ) = MessageVerdict(
        category = category,
        risk = risk,
        protectedTransactional = protected,
        warningFlags = flags,
    )

    private fun decide(
        protectiveActive: Boolean = true,
        transportType: String = "SMS",
        modelPathUsed: Boolean = true,
        v: MessageVerdict = verdict(),
        tQuarantine: Double = 0.93,
        senderTrusted: Boolean = false,
        userMarkedNotSpam: Boolean = false,
    ) = AutoQuarantinePolicy.shouldQuarantine(
        protectiveActive,
        transportType,
        modelPathUsed,
        v,
        tQuarantine,
        senderTrusted,
        userMarkedNotSpam,
    )

    @Test
    fun `all gates clear quarantines`() {
        assertTrue(decide())
        assertTrue(decide(v = verdict(category = MessageCategory.SCAM)))
        assertTrue(decide(v = verdict(category = MessageCategory.PROMOTION)))
    }

    @Test
    fun `advisory mode never quarantines`() {
        assertFalse(decide(protectiveActive = false))
    }

    @Test
    fun `mms never quarantines`() {
        assertFalse(decide(transportType = "MMS"))
    }

    @Test
    fun `rule only path never quarantines`() {
        assertFalse(decide(modelPathUsed = false))
    }

    @Test
    fun `protected banking messages never quarantine at any score`() {
        // The OTP battery in Protective: protected + max risk +
        // every suspicious-action flag — still inbox.
        for (flag in WarningFlag.entries) {
            assertFalse(
                "protected with $flag must stay in inbox",
                decide(
                    v = verdict(
                        category = MessageCategory.BANKING_OTP,
                        risk = 0.99,
                        protected = true,
                        flags = setOf(flag),
                    ),
                ),
            )
        }
        assertFalse(
            decide(
                v = verdict(
                    category = MessageCategory.BANKING_OTP,
                    risk = 0.99,
                    protected = true,
                    flags = WarningFlag.entries.toSet(),
                ),
            ),
        )
    }

    @Test
    fun `service and banking categories are conservative`() {
        assertFalse(decide(v = verdict(category = MessageCategory.SERVICE)))
        assertFalse(decide(v = verdict(category = MessageCategory.BANKING_OTP)))
    }

    @Test
    fun `trusted sender is exempt`() {
        assertFalse(decide(senderTrusted = true))
    }

    @Test
    fun `user not-spam judgement wins`() {
        assertFalse(decide(userMarkedNotSpam = true))
    }

    @Test
    fun `below the quarantine threshold stays`() {
        assertFalse(decide(v = verdict(risk = 0.92)))
        assertTrue(decide(v = verdict(risk = 0.93)))
    }
}
