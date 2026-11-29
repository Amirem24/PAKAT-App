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
}
