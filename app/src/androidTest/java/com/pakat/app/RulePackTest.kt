package com.pakat.app

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.pakat.core.data.aicore.RulePackJson
import com.pakat.core.domain.model.RuleMatchType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * M3a step 1: the bundled baseline rule pack parses under the strict
 * parser, and malformed packs are rejected whole (never partially).
 */
@RunWith(AndroidJUnit4::class)
class RulePackTest {

    private fun baselineJson(): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        return context.assets.open("rulepack_baseline.json")
            .bufferedReader()
            .use { it.readText() }
    }

    @Test
    fun baselinePackParses() {
        val result = RulePackJson.parse(baselineJson())
        assertTrue("baseline must parse: $result", result is RulePackJson.Result.Ok)
        val pack = (result as RulePackJson.Result.Ok).pack
        assertEquals("baseline-fa", pack.packId)
        assertTrue("starter rules present", pack.rules.size >= 5)
        assertTrue(
            "sender-prefix rules present",
            pack.rules.any { it.matchType == RuleMatchType.SENDER_PREFIX },
        )
        assertTrue(
            "domain rules present",
            pack.rules.any { it.matchType == RuleMatchType.DOMAIN },
        )
    }

    @Test
    fun duplicateRuleIdRejectsWholePack() {
        val tampered = baselineJson().replace(
            "\"bulk-sender-5000\"",
            "\"bulk-sender-3000\"",
        )
        assertTrue(RulePackJson.parse(tampered) is RulePackJson.Result.Rejected)
    }

    @Test
    fun outOfRangeWeightRejectsWholePack() {
        val tampered = baselineJson().replace("\"weight\": 0.35", "\"weight\": 1.7")
        assertTrue(RulePackJson.parse(tampered) is RulePackJson.Result.Rejected)
    }

    @Test
    fun garbageIsRejected() {
        assertTrue(RulePackJson.parse("not json") is RulePackJson.Result.Rejected)
        assertTrue(RulePackJson.parse("{}") is RulePackJson.Result.Rejected)
    }
}
