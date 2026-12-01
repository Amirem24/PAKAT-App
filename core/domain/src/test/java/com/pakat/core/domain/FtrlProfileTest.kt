package com.pakat.core.domain

import com.pakat.core.domain.aicore.FeatureExtractor
import com.pakat.core.domain.aicore.FtrlProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * M3b step 6: the Personal AI Profile learner (spec 02 §6.3) —
 * FTRL-Proximal over the shared feature space, bounded delta.
 */
class FtrlProfileTest {

    private fun features(body: String, sender: String = "5000123") =
        FeatureExtractor.extract(body, sender)

    @Test
    fun untrainedProfileHasNoDelta() {
        val profile = FtrlProfile()
        val f = features("برنده جایزه نقدی شدید همین حالا کلیک کنید")
        assertEquals(0.5, profile.probability(f), 1e-9)
        assertEquals(0.0, profile.delta(f, dMax = 0.15), 1e-9)
    }

    @Test
    fun spamFeedbackRaisesProbabilityForSimilarText() {
        val profile = FtrlProfile()
        val spam = "برنده جایزه نقدی شدید برای دریافت روی لینک کلیک کنید"
        repeat(6) { profile.learn(features(spam), isSpam = true) }
        val p = profile.probability(features(spam))
        assertTrue("spammy text should score high, was $p", p > 0.7)
        val delta = profile.delta(features(spam), dMax = 0.15)
        assertTrue("delta should be positive, was $delta", delta > 0.05)
    }

    @Test
    fun hamFeedbackLowersProbability() {
        val profile = FtrlProfile()
        val ham = "سلام مامان فردا ساعت پنج میرسم خونه نگران نباش"
        repeat(6) { profile.learn(features(ham), isSpam = false) }
        val p = profile.probability(features(ham))
        assertTrue("personal text should score low, was $p", p < 0.3)
        assertTrue(profile.delta(features(ham), 0.15) < -0.05)
    }

    @Test
    fun deltaIsBoundedByDMax() {
        val profile = FtrlProfile()
        val spam = "جایزه جایزه جایزه کلیک کنید برنده شوید همین الان"
        repeat(30) { profile.learn(features(spam), isSpam = true) }
        val delta = profile.delta(features(spam), dMax = 0.15)
        assertTrue("delta $delta must stay within ±0.15", delta <= 0.15)
    }

    @Test
    fun deltaStaysZeroBelowMinimumExamples() {
        val profile = FtrlProfile()
        val spam = "برنده جایزه شدید کلیک کنید"
        repeat(FtrlProfile.MIN_EXAMPLES - 1) {
            profile.learn(features(spam), isSpam = true)
        }
        assertEquals(0.0, profile.delta(features(spam), 0.15), 1e-9)
        profile.learn(features(spam), isSpam = true)
        assertTrue(profile.delta(features(spam), 0.15) > 0.0)
    }

    @Test
    fun stateOnlyContainsTouchedFeatures() {
        val profile = FtrlProfile()
        val f = features("یک پیام ساده")
        profile.learn(f, isSpam = true)
        assertTrue(profile.accumulators.keys.all { it in f.keys })
        assertEquals(1, profile.spamExamples)
        assertEquals(0, profile.hamExamples)
    }
}
