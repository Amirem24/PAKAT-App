package com.pakat.core.domain.model

/** A device contact as read (never written) from Android Contacts (§10). */
data class DeviceContact(
    val lookupKey: String,
    val displayName: String,
    val numbers: List<String>,
)

/** How a contact's notifications behave (consumed by the §11 controls). */
enum class ContactNotifyPreference { DEFAULT, SILENT, PRIORITY }

/**
 * PAKAT's own profile layer over one address (§10): alias, favorite,
 * category, trusted state and notification preference. Stored in the
 * encrypted DB, keyed by the address as the user picked it; matching
 * against conversation addresses goes through [AddressMatch].
 * Android Contacts data itself is never modified.
 */
data class ContactProfile(
    val address: String,
    val alias: String? = null,
    val favorite: Boolean = false,
    val category: String? = null,
    val trusted: Boolean = false,
    val notifyPreference: ContactNotifyPreference = ContactNotifyPreference.DEFAULT,
)
