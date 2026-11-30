package com.pakat.core.data.aicore

import android.content.Context
import android.util.Log
import com.pakat.core.domain.model.RulePack

/**
 * Source of the active rule pack (spec 02 §9.1/§10). M3a step 1: the
 * baseline pack bundled in assets. Step 7 swaps the source to a
 * signature-verified updated pack when one is staged, falling back to
 * the baseline. A pack that fails to parse degrades to an EMPTY pack —
 * analysis then yields Unknown verdicts (fail-open), never a crash.
 */
class RulePackRepository(
    private val context: Context,
) {

    @Volatile
    private var cached: RulePack? = null

    fun activePack(): RulePack {
        cached?.let { return it }
        val loaded = loadBaseline()
        cached = loaded
        return loaded
    }

    private fun loadBaseline(): RulePack {
        val parsed = runCatching {
            val json = context.assets.open(BASELINE_ASSET)
                .bufferedReader()
                .use { it.readText() }
            RulePackJson.parse(json)
        }.getOrNull()
        return when (parsed) {
            is RulePackJson.Result.Ok -> parsed.pack
            else -> {
                Log.w(TAG, "baseline rule pack unavailable; analysis degrades to Unknown")
                RulePack(packId = "empty", version = 0, rules = emptyList())
            }
        }
    }

    private companion object {
        const val TAG = "PAKAT.RulePack"
        const val BASELINE_ASSET = "rulepack_baseline.json"
    }
}
