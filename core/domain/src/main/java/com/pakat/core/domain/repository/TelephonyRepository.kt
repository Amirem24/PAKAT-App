package com.pakat.core.domain.repository

import com.pakat.core.domain.model.IncomingSms
import com.pakat.core.domain.model.InsertOutcome
import com.pakat.core.domain.model.ProviderMessage
import com.pakat.core.domain.model.ProviderStats
import com.pakat.core.domain.model.SimInfo

/**
 * The single owner of all Telephony Provider access (spec 01 §4.3:
 * "`TelephonyRepository` مسئول تمام دسترسی‌های provider باشد"). UI never
 * touches ContentResolver directly.
 *
 * The Provider stays the source of truth for live messages; this repository
 * writes/reads Provider rows only — Room metadata lives behind its own
 * repositories in :core:data.
 */
interface TelephonyRepository {

    /**
     * Inserts a received SMS into the Provider, after the conservative,
     * Room-independent duplicate check over recent Provider rows
     * (spec 01 §6.1.3). Never throws for Provider failures: the receive path
     * is fail-open and reports them as [InsertOutcome.FAILED].
     */
    suspend fun insertReceivedSms(sms: IncomingSms): InsertOutcome

    /** [insertReceivedSms] with the new row's Provider id attached. */
    suspend fun insertReceivedSmsDetailed(
        sms: IncomingSms,
    ): com.pakat.core.domain.model.InsertResult

    /** Capability/count snapshot; failures are reported inside the result. */
    suspend fun providerStats(): ProviderStats

    /**
     * The most recent inbox messages, newest first — the reconciliation scan
     * source (spec 01 §6.1: Provider scan at startup and after DB recovery).
     * Bounded by [limit]; Provider ids are returned exactly as read, never
     * synthesized (§4.4 rules).
     */
    suspend fun listRecentMessages(limit: Int): List<ProviderMessage>

    /**
     * All SMS rows (inbox + sent) with their thread ids, newest first —
     * the search indexer's scan source (spec 01 §8). Bounded by [limit];
     * empty on any Provider failure; never throws.
     */
    suspend fun listSmsForSearchIndex(
        limit: Int,
    ): List<com.pakat.core.domain.model.IndexableMessage>

    /**
     * SMS + MMS rows for the analysis pipeline (spec 02 §3), newest
     * first, bounded by [limit]. MMS bodies are subject + text parts
     * (labels/warnings only for MMS in v1, §8.3.7). Empty on any
     * Provider failure; never throws.
     */
    suspend fun listMessagesForAnalysis(
        limit: Int,
    ): List<com.pakat.core.domain.model.AnalysisCandidate>

    /**
     * One SMS row by Provider id, for Personal Profile feedback
     * learning (spec 02 §6.2): the learner needs the sender + body
     * of the exact message the user judged. SMS only (MMS never
     * enters ML, §5.3); null when the row is gone or unreadable.
     */
    suspend fun messageForFeedback(
        providerId: Long,
    ): com.pakat.core.domain.model.AnalysisCandidate?

    /**
     * Marks every unread inbox row from [sender] as read+seen in the Provider
     * (notification "mark as read" action, spec 01 §11.2). Returns the number
     * of rows updated.
     */
    suspend fun markConversationRead(sender: String): Int

    /**
     * Active SIM subscriptions (telephony state, not Provider content — no
     * role needed beyond READ_PHONE_STATE). Empty when telephony is absent
     * or permission is denied; never throws (spec 01 §6.5 foundation).
     */
    suspend fun activeSubscriptions(): List<SimInfo>

    /**
     * All Provider conversations (Threads rows with canonical recipient
     * addresses resolved), newest first — the inbox list source
     * (spec 01 §7.1). Empty on any Provider failure; never throws.
     */
    suspend fun listConversations(): List<com.pakat.core.domain.model.ConversationSummary>

    /**
     * Issue #108: the newest [limit] conversations only — the bounded
     * page the Inbox loads first and grows on scroll. Ordering matches
     * [listConversations] (newest first).
     */
    suspend fun listConversations(limit: Int): List<com.pakat.core.domain.model.ConversationSummary>

    /**
     * Issue #108: one conversation's summary by thread id, or null.
     * Lets the data layer keep pinned threads visible even when they
     * fall outside the loaded page.
     */
    suspend fun conversationSummary(
        threadId: Long,
    ): com.pakat.core.domain.model.ConversationSummary?

    /**
     * The messages of one thread (SMS + MMS rows from the unified
     * mms-sms conversations view), oldest first, bounded by [limit].
     * Empty on any Provider failure; never throws.
     */
    suspend fun listThreadMessages(
        threadId: Long,
        limit: Int,
    ): List<com.pakat.core.domain.model.ThreadMessage>

    /**
     * Records a successfully sent SMS in the Provider's sent box — the
     * platform does not do this for the default SMS app, so without it
     * the conversation would never show the user's own messages.
     * Returns whether the row was written.
     */
    suspend fun insertSentSms(address: String, body: String, subscriptionId: Int?): Boolean

    /**
     * Every message of a thread in snapshot form (§7.4): content, time,
     * read state, direction, SIM — the full capture a Trash snapshot
     * stores before any deletion. Empty on Provider failure.
     */
    suspend fun listThreadForSnapshot(
        threadId: Long,
    ): List<com.pakat.core.domain.model.SnapshotMessage>

    /** Deletes all SMS and MMS rows of a thread. True when nothing threw. */
    suspend fun deleteThread(threadId: Long): Boolean

    /**
     * Re-inserts a snapshot SMS into the Provider (Trash restore, §7.4):
     * original address/body/date/read state/direction preserved; the
     * Provider assigns the (possibly new) thread id from the address.
     */
    suspend fun insertRestoredSms(
        message: com.pakat.core.domain.model.SnapshotMessage,
    ): Boolean

    /** Whether an SMS with this address + exact timestamp + body already exists. */
    suspend fun messageExists(address: String, body: String, timestampMillis: Long): Boolean
}
