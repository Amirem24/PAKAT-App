package com.pakat.core.domain.repository

/**
 * Local reactions (§7.3) and their one outward-facing setting. Reads
 * fail soft; the Tapback-SMS setting defaults OFF and a local reaction
 * is sent as an SMS only while it is explicitly on.
 */
interface ReactionRepository {

    /** The current reaction emoji on a message, or null. */
    suspend fun reaction(providerId: Long, transport: String): String?

    /** Reactions for many messages of one transport: providerId → emoji. */
    suspend fun reactionsFor(
        providerIds: List<Long>,
        transport: String,
    ): Map<Long, String>

    /** Sets (or clears, with null) the reaction on a message. */
    suspend fun setReaction(providerId: Long, transport: String, emoji: String?): Boolean

    suspend fun tapbackSmsEnabled(): Boolean

    suspend fun setTapbackSmsEnabled(enabled: Boolean): Boolean
}
