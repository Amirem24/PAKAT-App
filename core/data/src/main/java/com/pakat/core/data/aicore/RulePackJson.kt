package com.pakat.core.data.aicore

import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.Rule
import com.pakat.core.domain.model.RuleMatchType
import com.pakat.core.domain.model.RulePack
import org.json.JSONObject

/**
 * Parser for the declarative rule pack (spec 02 §4.4/§10): strict,
 * limited, and all-or-nothing — any violation rejects the whole pack,
 * never a partial application (a half-loaded rule set could silently
 * change verdicts). Limits: input ≤ 512 KB, ≤ 500 rules, patterns
 * ≤ 200 chars (regex ≤ 120), weights within 0..1, unique rule ids,
 * categories and match types from the allowlists.
 */
object RulePackJson {

    sealed interface Result {
        data class Ok(val pack: RulePack) : Result
        data class Rejected(val reason: String) : Result
    }

    private const val MAX_INPUT_CHARS = 512 * 1024
    private const val MAX_RULES = 500
    private const val MAX_PATTERN_CHARS = 200
    private const val MAX_REGEX_CHARS = 120
    private const val MAX_SENDERS = 200

    fun parse(json: String): Result {
        if (json.length > MAX_INPUT_CHARS) return Result.Rejected("pack too large")
        val root = runCatching { JSONObject(json) }.getOrNull()
            ?: return Result.Rejected("not a JSON object")
        val packId = root.optString("packId").takeIf { it.isNotBlank() }
            ?: return Result.Rejected("missing packId")
        val version = root.optInt("version", -1)
        if (version < 1) return Result.Rejected("missing or invalid version")
        val rulesArray = root.optJSONArray("rules")
            ?: return Result.Rejected("missing rules array")
        if (rulesArray.length() > MAX_RULES) return Result.Rejected("too many rules")

        val seenIds = mutableSetOf<String>()
        val rules = mutableListOf<Rule>()
        for (i in 0 until rulesArray.length()) {
            val obj = rulesArray.optJSONObject(i)
                ?: return Result.Rejected("rule $i is not an object")
            val rule = parseRule(obj)
                ?: return Result.Rejected("rule $i invalid")
            if (!seenIds.add(rule.id)) return Result.Rejected("duplicate rule id ${rule.id}")
            rules += rule
        }
        val senders = mutableSetOf<String>()
        val sendersArray = root.optJSONArray("transactionalSenders")
        if (sendersArray != null) {
            if (sendersArray.length() > MAX_SENDERS) {
                return Result.Rejected("too many transactional senders")
            }
            for (i in 0 until sendersArray.length()) {
                val sender = sendersArray.optString(i).takeIf { it.isNotBlank() }
                    ?: return Result.Rejected("transactional sender $i invalid")
                senders += sender
            }
        }
        return Result.Ok(
            RulePack(
                packId = packId,
                version = version,
                rules = rules,
                transactionalSenders = senders,
            ),
        )
    }

    private fun parseRule(obj: JSONObject): Rule? {
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
        val category = runCatching {
            MessageCategory.valueOf(obj.optString("category"))
        }.getOrNull() ?: return null
        val matchType = runCatching {
            RuleMatchType.valueOf(obj.optString("matchType"))
        }.getOrNull() ?: return null
        val pattern = obj.optString("pattern").takeIf { it.isNotBlank() } ?: return null
        if (pattern.length > MAX_PATTERN_CHARS) return null
        if (matchType == RuleMatchType.REGEX_LIMITED && pattern.length > MAX_REGEX_CHARS) {
            return null
        }
        if (!obj.has("weight")) return null
        val weight = obj.optDouble("weight", Double.NaN)
        if (weight.isNaN() || weight < 0.0 || weight > 1.0) return null
        val reasonCode = obj.optString("reasonCode").takeIf { it.isNotBlank() } ?: return null
        return Rule(
            id = id,
            category = category,
            matchType = matchType,
            pattern = pattern,
            weight = weight,
            reasonCode = reasonCode,
            priority = obj.optInt("priority", 0),
            weak = obj.optBoolean("weak", false),
            threat = obj.optBoolean("threat", false),
            validFromMillis = if (obj.has("validFromMillis")) {
                obj.optLong("validFromMillis")
            } else {
                null
            },
            validUntilMillis = if (obj.has("validUntilMillis")) {
                obj.optLong("validUntilMillis")
            } else {
                null
            },
        )
    }
}
