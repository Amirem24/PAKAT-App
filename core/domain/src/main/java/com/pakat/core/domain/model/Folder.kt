package com.pakat.core.domain.model

/**
 * The three inbox layouts of spec 01 §7.1. Switching layouts must never
 * corrupt conversation state — the mode is a pure view preference,
 * persisted as an AppSettings value.
 */
enum class InboxMode {
    CLASSIC,
    CATEGORIZED,
    COMBINED,
    ;

    companion object {
        fun fromStored(value: String?): InboxMode =
            entries.firstOrNull { it.name == value } ?: CLASSIC
    }
}

/** Quick filters of the Combined layout (§7.1). */
enum class CombinedFilter {
    ALL,
    UNREAD,
    PINNED,
    ;

    companion object {
        fun apply(filter: CombinedFilter, conversations: List<Conversation>): List<Conversation> =
            when (filter) {
                ALL -> conversations
                UNREAD -> conversations.filter { it.summary.hasUnread }
                PINNED -> conversations.filter { it.pinned }
            }
    }
}

/** The accessible categories of the Categorized layout (§7.1). */
enum class ConversationCategory {
    PERSONAL,
    BANKING_OTP,
    SERVICE,
    PROMOTIONS,
    SPAM_QUARANTINE,
}

/**
 * Pre-AI categorization for the Categorized layout. §7.1 says the
 * categories are "built from AI labels and user rules"; the AI engine is
 * M3a, so until it lands this deterministic rules layer decides, and the
 * M3a labels will take precedence over it (the reconciler/AI pipeline
 * will feed a per-thread category into the same call sites).
 *
 * Rules, in order:
 * 1. A conversation with quarantined messages is SPAM_QUARANTINE.
 * 2. A conversation with a person (a full phone number) is PERSONAL —
 *    what a person writes never re-files their conversation.
 * 3. Service senders (alphanumeric IDs and short codes) split by the
 *    latest snippet: banking/OTP keywords → BANKING_OTP, promotion
 *    keywords → PROMOTIONS, otherwise SERVICE.
 */
object ConversationCategorizer {

    private val BANKING_KEYWORDS = listOf(
        "رمز یکبار مصرف", "رمز پویا", "کد تایید", "کد تأیید", "بانک",
        "موجودی", "برداشت", "واریز", "تراکنش", "کارت بانکی",
        "otp", "verification code", "one-time",
    )

    private val PROMO_KEYWORDS = listOf(
        "تخفیف", "جشنواره", "آفر", "پیشنهاد شگفت", "خرید کنید", "فروش ویژه",
        "off", "sale", "discount", "%",
    )

    fun categorize(
        conversation: Conversation,
        hasQuarantinedMessages: Boolean,
    ): ConversationCategory {
        if (hasQuarantinedMessages) return ConversationCategory.SPAM_QUARANTINE
        val addresses = conversation.summary.addresses
        if (addresses.isNotEmpty() && addresses.all { isPersonNumber(it) }) {
            return ConversationCategory.PERSONAL
        }
        val snippet = conversation.summary.snippet.lowercase()
        if (BANKING_KEYWORDS.any { snippet.contains(it) }) {
            return ConversationCategory.BANKING_OTP
        }
        if (PROMO_KEYWORDS.any { snippet.contains(it) }) {
            return ConversationCategory.PROMOTIONS
        }
        return ConversationCategory.SERVICE
    }

    /**
     * A full phone number (≥10 digits after stripping) is a person —
     * except the known Iranian bulk-sender prefixes (989000*, 983000*,
     * 985000*), which are service sender IDs, not people. The same
     * prefixes are data in the AI rule pack (BULK_SENDER_PATTERN).
     */
    private fun isPersonNumber(address: String): Boolean {
        if (address.any { it.isLetter() }) return false
        val digits = address.filter { it.isDigit() }
        if (digits.length < 10) return false
        return BULK_PREFIXES.none { digits.startsWith(it) }
    }

    private val BULK_PREFIXES = listOf("989000", "983000", "985000")
}

/** A smart-folder rule (§4.4 Folder): membership is computed, not stored. */
sealed interface SmartRule {
    /** Any of the conversation's addresses contains [text] (case-insensitive). */
    data class SenderContains(val text: String) : SmartRule

    /** The conversation's latest snippet contains [text] (case-insensitive). */
    data class SnippetContains(val text: String) : SmartRule
}

/**
 * A user folder (§4.4 Folder / FolderMembership). A custom folder
 * ([smartRule] == null) holds explicit memberships; a smart folder's
 * membership is whatever [SmartFolderMatcher] computes.
 */
data class Folder(
    val id: Long,
    val name: String,
    val smartRule: SmartRule? = null,
)

object SmartFolderMatcher {

    fun matches(folder: Folder, conversation: Conversation): Boolean =
        when (val rule = folder.smartRule) {
            null -> false
            is SmartRule.SenderContains ->
                conversation.summary.addresses.any {
                    it.contains(rule.text, ignoreCase = true)
                }

            is SmartRule.SnippetContains ->
                conversation.summary.snippet.contains(rule.text, ignoreCase = true)
        }
}
