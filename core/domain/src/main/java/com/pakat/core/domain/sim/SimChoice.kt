package com.pakat.core.domain.sim

/**
 * The send-SIM decision of spec 01 §6.5, as a pure function.
 *
 * Precedence: the conversation's stored SIM → the app default SIM → the
 * device default SMS SIM → the single active SIM. The one hard rule: a
 * stored conversation SIM that is no longer active yields
 * [SimChoice.StoredSimGone] — the app must ask the user, and must NEVER
 * silently send from a different SIM.
 */
sealed interface SimChoice {

    data class Chosen(val subscriptionId: Int, val source: Source) : SimChoice

    /** The conversation's stored SIM was removed/deactivated: ask, don't switch. */
    data class StoredSimGone(val storedSubscriptionId: Int) : SimChoice

    /** No usable SIM at all (or several active and nothing to prefer). */
    data object NoSimAvailable : SimChoice

    enum class Source { CONVERSATION, APP_DEFAULT, DEVICE_DEFAULT, SINGLE_ACTIVE }
}

object SimChoiceResolver {

    fun resolve(
        conversationSim: Int?,
        appDefaultSim: Int?,
        deviceDefaultSmsSim: Int?,
        activeSubscriptionIds: List<Int>,
    ): SimChoice {
        val active = activeSubscriptionIds.toSet()
        if (conversationSim != null) {
            return if (conversationSim in active) {
                SimChoice.Chosen(conversationSim, SimChoice.Source.CONVERSATION)
            } else {
                SimChoice.StoredSimGone(conversationSim)
            }
        }
        if (appDefaultSim != null && appDefaultSim in active) {
            return SimChoice.Chosen(appDefaultSim, SimChoice.Source.APP_DEFAULT)
        }
        if (deviceDefaultSmsSim != null && deviceDefaultSmsSim in active) {
            return SimChoice.Chosen(deviceDefaultSmsSim, SimChoice.Source.DEVICE_DEFAULT)
        }
        if (active.size == 1) {
            return SimChoice.Chosen(active.first(), SimChoice.Source.SINGLE_ACTIVE)
        }
        return SimChoice.NoSimAvailable
    }
}

/**
 * Display naming of spec 01 §6.5: a custom label replaces "SIM 1/2"
 * everywhere; the carrier name is never shown.
 */
object SimDisplayName {

    fun of(slotIndex: Int, customLabel: String?): String =
        customLabel?.takeIf { it.isNotBlank() } ?: "SIM ${slotIndex + 1}"
}
