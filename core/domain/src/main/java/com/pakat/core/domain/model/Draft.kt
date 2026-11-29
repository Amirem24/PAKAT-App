package com.pakat.core.domain.model

/**
 * A composer draft (spec 01 §4.4 / §9): auto-saved text, recipients, the
 * chosen SIM and attachment references, surviving process death.
 * [threadId] is null for a draft started from a new conversation.
 * Attachment references are stored as URI strings; a draft whose
 * attachment is no longer accessible must be flagged to the user, never
 * sent silently without it (§9).
 */
data class Draft(
    val id: Long = 0,
    val threadId: Long? = null,
    val recipients: List<String> = emptyList(),
    val body: String = "",
    val simSubscriptionId: Int? = null,
    val attachmentUris: List<String> = emptyList(),
    val updatedAtMillis: Long = 0,
)
