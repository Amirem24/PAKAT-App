package com.pakat.core.domain.repository

import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.SenderReputationStats

/**
 * Sender reputation storage (spec 02 §7). Recording is fail-soft and
 * verdict-based; reading returns the damped risk estimate the rule
 * engine consumes as amplification evidence.
 */
interface SenderReputationRepository {

    suspend fun recordVerdict(
        address: String,
        verdict: MessageVerdict,
        atMillis: Long,
    )

    suspend fun statsFor(address: String): SenderReputationStats?

    suspend fun riskFor(address: String, nowMillis: Long): Double
}
