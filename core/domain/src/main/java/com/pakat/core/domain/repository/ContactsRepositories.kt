package com.pakat.core.domain.repository

import com.pakat.core.domain.model.ContactProfile
import com.pakat.core.domain.model.DeviceContact

/**
 * Read-only access to Android Contacts (spec 01 §10). There is
 * deliberately no write surface: PAKAT never creates, edits or deletes
 * Android Contacts data (M2c exit criterion). Returns an empty list
 * when the READ_CONTACTS permission is not granted.
 */
interface DeviceContactsRepository {
    suspend fun listContacts(): List<DeviceContact>
    fun hasPermission(): Boolean
}

/** PAKAT's profile layer over addresses (§10), in the encrypted DB. */
interface ContactProfileRepository {
    suspend fun profiles(): List<ContactProfile>
    suspend fun profileFor(address: String): ContactProfile?
    suspend fun save(profile: ContactProfile): Boolean
    suspend fun delete(address: String): Boolean
}
