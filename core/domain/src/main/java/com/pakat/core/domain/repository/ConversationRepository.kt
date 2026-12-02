package com.pakat.core.domain.repository

import com.pakat.core.domain.model.Conversation

/**
 * Conversations as the UI consumes them: Provider threads merged with
 * the PAKAT-local ThreadMetadata overlay (spec 01 §7.1). Reads are
 * fail-soft — an unhealthy DB yields conversations with default
 * overlays, never an error.
 */
interface ConversationRepository {

    suspend fun listConversations(): List<Conversation>

    /**
     * Issue #108: the newest [limit] conversations, enriched — plus
     * every pinned conversation, even one older than the page, so a
     * pin never disappears from the top of the Inbox.
     */
    suspend fun listConversations(limit: Int): List<Conversation>

    /**
     * Whether the conversation this address belongs to is muted — the
     * notification gate for §7.1 mute. Address matching is tolerant of
     * format differences (+98… vs 09…); unknown addresses are unmuted.
     */
    suspend fun isMutedForAddress(address: String): Boolean

    /**
     * Number of messages currently flagged quarantined — the counter the
     * Classic inbox shows next to its quarantine entry (§7.1). 0 when
     * the DB is unhealthy (the entry simply hides).
     */
    suspend fun quarantinedMessageCount(): Int
}
