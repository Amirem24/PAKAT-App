package com.pakat.core.domain.model

/**
 * Message State Model — UI Override v2 §4.2, formalised over the
 * shipped baseline (M2b folders/archive/trash, M3a verdicts, M3c
 * Protective auto-quarantine). This file is the single place that
 * maps the spec's vocabulary onto the baseline's facts; the lists
 * already behaved this way, the model names it and the matrix
 * tests pin it. The mapping doc lives at
 * docs/design/message-state-model.md.
 *
 * Spec categories (§4.2) vs the baseline's verdict categories
 * (spec 02 §8.1): Transactions covers BANKING_OTP + SERVICE, Junk
 * covers SCAM + PHISHING.
 */
enum class SpecCategory {
    PERSONAL,
    TRANSACTIONS,
    PROMOTIONS,
    JUNK,
    UNKNOWN,
}

/** Maps a baseline verdict category onto the §4.2 category set. */
fun MessageCategory.toSpecCategory(): SpecCategory = when (this) {
    MessageCategory.PERSONAL -> SpecCategory.PERSONAL
    MessageCategory.BANKING_OTP, MessageCategory.SERVICE -> SpecCategory.TRANSACTIONS
    MessageCategory.PROMOTION -> SpecCategory.PROMOTIONS
    MessageCategory.SCAM, MessageCategory.PHISHING -> SpecCategory.JUNK
    MessageCategory.UNKNOWN -> SpecCategory.UNKNOWN
}

/** Where a message effectively lives (§4.2 `location`). */
enum class MessageLocation {
    INBOX,
    QUARANTINE,
    BLOCKED,
    ARCHIVE,
    TRASH,
}

/** The user's standing rule for a sender (§4.2 `sender rule`). */
enum class SenderRule {
    ALLOW,
    BLOCK,
    NONE,
}

/**
 * The baseline facts the location decision reads. The Protective
 * auto-quarantine *decision* itself is made upstream by
 * AutoQuarantinePolicy (M3c, §8.3 gates); this model only places
 * the message once every fact is known.
 */
data class MessageStateFacts(
    val senderRule: SenderRule = SenderRule.NONE,
    /** The user quarantined this message by hand (any mode). */
    val manuallyQuarantined: Boolean = false,
    /** AutoQuarantinePolicy decided quarantine (Protective only). */
    val autoQuarantined: Boolean = false,
    /** The message's thread is archived (thread-level, M2b). */
    val threadArchived: Boolean = false,
    /** The message sits in a Trash snapshot (§7.4). */
    val inTrash: Boolean = false,
)

object MessageStateModel {

    /**
     * Effective location, in the precedence the baseline implements
     * (§4.2 orders block > allow > override > mode > default; the
     * baseline notes in the mapping doc record where its facts
     * refine that order):
     *
     * 1. Trash beats everything — a snapshotted message is gone
     *    from every list until restored or purged.
     * 2. A block rule beats everything else — blocked senders are
     *    never visible in lists.
     * 3. A manual quarantine is a deliberate per-message act and
     *    holds in every mode; an allow rule does NOT undo it (the
     *    user acted on this message, later and specifically).
     * 4. Auto-quarantine (the mode table's Protective row) applies
     *    only when no allow rule stands — a trusted sender is
     *    exempt, exactly as the M3c policy's §8.3.5 veto requires.
     * 5. Archive is thread-level and orthogonal: it hides the
     *    thread from the main list without changing the messages'
     *    own state.
     * 6. Default: the inbox.
     */
    fun effectiveLocation(facts: MessageStateFacts): MessageLocation = when {
        facts.inTrash -> MessageLocation.TRASH
        facts.senderRule == SenderRule.BLOCK -> MessageLocation.BLOCKED
        facts.manuallyQuarantined -> MessageLocation.QUARANTINE
        facts.autoQuarantined && facts.senderRule != SenderRule.ALLOW ->
            MessageLocation.QUARANTINE
        facts.threadArchived -> MessageLocation.ARCHIVE
        else -> MessageLocation.INBOX
    }

    /** "All" (the Inbox list) shows exactly location = inbox (§4.2). */
    fun showsInAll(location: MessageLocation): Boolean =
        location == MessageLocation.INBOX

    /** Category sub-lists draw from the inbox only (§4.2 matrix). */
    fun showsInCategoryList(location: MessageLocation): Boolean =
        location == MessageLocation.INBOX

    /** The Quarantine list shows the pending-review location. */
    fun showsInQuarantine(location: MessageLocation): Boolean =
        location == MessageLocation.QUARANTINE

    /** Search covers inbox + quarantine; never blocked or trash (§4.2). */
    fun showsInSearch(location: MessageLocation): Boolean =
        location == MessageLocation.INBOX || location == MessageLocation.QUARANTINE

    /** Inbox badge = unread messages with location = inbox (§4.2). */
    fun inboxBadge(unreadInInbox: Int): Int = unreadInInbox.coerceAtLeast(0)

    /** Quarantine badge = pending items, regardless of read state (§4.2). */
    fun quarantineBadge(pendingQuarantine: Int): Int =
        pendingQuarantine.coerceAtLeast(0)
}
