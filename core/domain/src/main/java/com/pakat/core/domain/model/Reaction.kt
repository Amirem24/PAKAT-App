package com.pakat.core.domain.model

/**
 * A local native reaction (§7.3): an emoji annotation on one Provider
 * message, stored in Room against the message's composite identity
 * (providerId + transport). Local reactions are the core feature and
 * are NEVER sent anywhere unless the user explicitly enables the
 * Tapback-SMS setting ([TapbackFormat]).
 */
data class MessageReaction(
    val providerId: Long,
    val transport: String,
    val emoji: String,
    val updatedAtMillis: Long,
)

/** The six Tapback verbs and their emoji (§7.3's known text formats). */
enum class TapbackVerb(val emoji: String, val label: String) {
    LOVED("❤️", "Loved"),
    LIKED("👍", "Liked"),
    LAUGHED("😂", "Laughed at"),
    DISLIKED("👎", "Disliked"),
    EMPHASIZED("‼️", "Emphasized"),
    QUESTIONED("❓", "Questioned"),
    ;

    companion object {
        fun forEmoji(emoji: String): TapbackVerb? = entries.firstOrNull { it.emoji == emoji }
    }
}

/**
 * The Tapback-compatible SMS text format: `Loved "original body"`.
 * These formats are NOT an SMS standard — §7.3 requires no
 * universal-compatibility claim, and an incoming text is parsed as a
 * reaction only when it matches this exact shape.
 */
object TapbackFormat {

    private val PATTERN = Regex("""^(Loved|Liked|Laughed at|Disliked|Emphasized|Questioned) "(.+)"$""")

    fun format(verb: TapbackVerb, originalBody: String): String =
        """${verb.label} "$originalBody""""

    /** The (verb, quoted original body) of a Tapback text, or null. */
    fun parse(text: String): Pair<TapbackVerb, String>? {
        val match = PATTERN.matchEntire(text.trim()) ?: return null
        val verb = TapbackVerb.entries.firstOrNull { it.label == match.groupValues[1] }
            ?: return null
        return verb to match.groupValues[2]
    }
}
