package com.pakat.core.domain.repository

/**
 * SIM choices and labels (spec 01 §6.5), backed by the encrypted DB.
 *
 * All reads are fail-soft: when the DB is not HEALTHY they return null/empty
 * (a preference must never block the fail-open receive path, and senders
 * re-resolve against live telephony state anyway). Writes return whether
 * they were persisted.
 */
interface SimPreferencesRepository {

    /** The SIM stored for this conversation (ThreadMetadata), or null. */
    suspend fun conversationSim(threadId: Long): Int?

    /** Remember (or clear, with null) the SIM for this conversation. */
    suspend fun setConversationSim(threadId: Long, subscriptionId: Int?): Boolean

    /** The app-wide default send SIM chosen by the user, or null. */
    suspend fun appDefaultSim(): Int?

    suspend fun setAppDefaultSim(subscriptionId: Int?): Boolean

    /** The user's custom label for a subscription, or null. */
    suspend fun simLabel(subscriptionId: Int): String?

    /** Set (or clear, with null/blank) a subscription's custom label. */
    suspend fun setSimLabel(subscriptionId: Int, label: String?): Boolean
}
