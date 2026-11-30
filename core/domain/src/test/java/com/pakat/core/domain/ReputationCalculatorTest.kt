package com.pakat.core.domain

import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.ReputationCalculator
import com.pakat.core.domain.model.ReputationFlag
import com.pakat.core.domain.model.SenderReputationStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReputationCalculatorTest {

    private val now = 1_700_000_000_000L
    private val minute = 60_000L

    @Test
    fun protectedVerdictsNeverCountAsRisky() {
        val verdict = MessageVerdict(
            category = MessageCategory.BANKING_OTP,
            risk = 0.9,
            protectedTransactional = true,
        )
        assertFalse(ReputationCalculator.isRisky(verdict))
    }

    @Test
    fun scamAndHighRiskCountAsRisky() {
        assertTrue(
            ReputationCalculator.isRisky(
                MessageVerdict(category = MessageCategory.SCAM, risk = 0.3),
            ),
        )
        assertTrue(
            ReputationCalculator.isRisky(
                MessageVerdict(category = MessageCategory.UNKNOWN, risk = 0.8),
            ),
        )
        assertFalse(
            ReputationCalculator.isRisky(
                MessageVerdict(category = MessageCategory.PROMOTION, risk = 0.2),
            ),
        )
    }

    @Test
    fun tooLittleHistoryMeansZeroRisk() {
        val stats = SenderReputationStats(
            addressKey = "x",
            totalAnalyzed = 2,
            riskyCount = 2,
            recentRiskyAtMillis = listOf(now, now),
        )
        assertEquals(0.0, ReputationCalculator.senderRisk(stats, now), 0.001)
    }

    @Test
    fun burstWindowFlagsAndFloorsRisk() {
        val ring = (0 until 5).map { now - it * minute }
        val stats = SenderReputationStats(
            addressKey = "x",
            totalAnalyzed = 5,
            riskyCount = 5,
            recentRiskyAtMillis = ring,
        )
        assertTrue(ReputationFlag.BURST in ReputationCalculator.flags(stats, now))
        assertTrue(ReputationCalculator.senderRisk(stats, now) >= 0.6)
    }

    @Test
    fun oldRiskyTimestampsDoNotBurst() {
        val ring = (0 until 6).map { now - (it + 20) * minute }
        val stats = SenderReputationStats(
            addressKey = "x",
            totalAnalyzed = 30,
            riskyCount = 6,
            recentRiskyAtMillis = ring,
        )
        assertFalse(ReputationFlag.BURST in ReputationCalculator.flags(stats, now))
    }

    @Test
    fun sustainedWindowFlags() {
        val ring = (0 until 10).map { now - it * 60 * minute }
        val stats = SenderReputationStats(
            addressKey = "x",
            totalAnalyzed = 40,
            riskyCount = 10,
            recentRiskyAtMillis = ring,
        )
        assertTrue(ReputationFlag.SUSTAINED in ReputationCalculator.flags(stats, now))
    }

    @Test
    fun mostlyCleanSenderStaysLowRisk() {
        val stats = SenderReputationStats(
            addressKey = "x",
            totalAnalyzed = 100,
            riskyCount = 2,
            recentRiskyAtMillis = listOf(now - 3_600_000, now - 7_200_000),
        )
        assertTrue(ReputationCalculator.senderRisk(stats, now) < 0.1)
    }

    @Test
    fun addressKeyNormalizes() {
        assertEquals(
            "9123456789",
            ReputationCalculator.addressKey("+98 912 345 6789"),
        )
        assertEquals(
            "bankmellat",
            ReputationCalculator.addressKey(" BankMellat "),
        )
        assertEquals("30001234", ReputationCalculator.addressKey("30001234"))
    }
}
