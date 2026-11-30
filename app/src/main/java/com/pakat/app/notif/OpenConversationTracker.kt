package com.pakat.app.notif

import com.pakat.core.domain.model.AddressMatch

/**
 * Which conversation is on screen right now (§11 suppression): while a
 * thread is open, its incoming messages post no notification — the user
 * is looking at them. Process-lifetime, set by the conversation screen.
 */
object OpenConversationTracker {

    @Volatile
    private var openAddresses: Set<String> = emptySet()

    fun setOpen(addresses: Collection<String>) {
        openAddresses = addresses.toSet()
    }

    fun clear() {
        openAddresses = emptySet()
    }

    fun isOpenFor(sender: String): Boolean =
        openAddresses.any { AddressMatch.matches(it, sender) }
}
