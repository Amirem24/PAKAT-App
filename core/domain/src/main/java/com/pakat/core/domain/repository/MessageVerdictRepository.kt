package com.pakat.core.domain.repository

import com.pakat.core.domain.model.MessageVerdict

/**
 * The thread screen's narrow view of the analysis store (issue
 * #111): stored verdicts + quarantine flags for a set of messages,
 * and the two user-feedback writes. The implementation delegates to
 * the AI Core analysis repository in :core:data; depending on this
 * interface keeps the conversation feature testable without the
 * full analysis pipeline.
 */
interface MessageVerdictRepository {

    /**
     * Verdicts keyed `"TRANSPORT:providerId"`, the quarantined key
     * set, and the automatically-quarantined subset of it.
     */
    suspend fun verdictsFor(
        keys: List<Pair<Long, String>>,
    ): Triple<Map<String, MessageVerdict>, Set<String>, Set<String>>

    /** Manual per-message quarantine / release. */
    suspend fun setQuarantined(
        providerId: Long,
        transportType: String,
        quarantined: Boolean,
        threadId: Long? = null,
    )

    /** The user's "not spam" feedback for one message. */
    suspend fun recordNotSpam(providerId: Long, transportType: String)
}
