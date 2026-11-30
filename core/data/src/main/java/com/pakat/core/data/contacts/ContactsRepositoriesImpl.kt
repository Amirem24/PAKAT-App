package com.pakat.core.data.contacts

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.pakat.core.data.db.ContactProfileEntity
import com.pakat.core.data.db.DbSession
import com.pakat.core.domain.model.AddressMatch
import com.pakat.core.domain.model.ContactNotifyPreference
import com.pakat.core.domain.model.ContactProfile
import com.pakat.core.domain.model.DeviceContact
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.core.domain.repository.DeviceContactsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Read-only Android Contacts access (§10). Only queries are issued —
 * there is no insert/update/delete anywhere in this class, by design
 * (M2c exit criterion). Without READ_CONTACTS the list is empty.
 */
class DeviceContactsRepositoryImpl(
    private val context: Context,
) : DeviceContactsRepository {

    override fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS,
        ) == PackageManager.PERMISSION_GRANTED

    override suspend fun listContacts(): List<DeviceContact> =
        withContext(Dispatchers.IO) {
            if (!hasPermission()) return@withContext emptyList()
            val byLookup = linkedMapOf<String, Pair<String, MutableList<String>>>()
            runCatching {
                context.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ),
                    null,
                    null,
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC",
                )?.use { cursor ->
                    while (cursor.moveToNext()) {
                        val lookup = cursor.getString(0) ?: continue
                        val name = cursor.getString(1) ?: ""
                        val number = cursor.getString(2) ?: continue
                        val entry = byLookup.getOrPut(lookup) { name to mutableListOf() }
                        if (number !in entry.second) entry.second += number
                    }
                }
            }
            byLookup.map { (lookup, nameAndNumbers) ->
                DeviceContact(
                    lookupKey = lookup,
                    displayName = nameAndNumbers.first,
                    numbers = nameAndNumbers.second,
                )
            }
        }
}

/** §10 profile layer over [DbSession]; reads fail soft, writes report. */
class ContactProfileRepositoryImpl(
    private val session: DbSession,
) : ContactProfileRepository {

    override suspend fun profiles(): List<ContactProfile> {
        val database = session.awaitDatabase() ?: return emptyList()
        return runCatching {
            database.contactProfileDao().getAll().map { it.toDomain() }
        }.getOrDefault(emptyList())
    }

    override suspend fun profileFor(address: String): ContactProfile? =
        profiles().firstOrNull { AddressMatch.matches(it.address, address) }

    override suspend fun save(profile: ContactProfile): Boolean {
        val database = session.awaitDatabase() ?: return false
        return runCatching {
            database.contactProfileDao().upsert(profile.toEntity())
            true
        }.getOrDefault(false)
    }

    override suspend fun delete(address: String): Boolean {
        val database = session.awaitDatabase() ?: return false
        val stored = profiles().firstOrNull { AddressMatch.matches(it.address, address) }
            ?: return false
        return runCatching {
            database.contactProfileDao().delete(stored.address)
            true
        }.getOrDefault(false)
    }

    private fun ContactProfileEntity.toDomain() = ContactProfile(
        address = address,
        alias = alias,
        favorite = favorite,
        category = category,
        trusted = trusted,
        notifyPreference = runCatching {
            ContactNotifyPreference.valueOf(notifyPreference)
        }.getOrDefault(ContactNotifyPreference.DEFAULT),
    )

    private fun ContactProfile.toEntity() = ContactProfileEntity(
        address = address,
        alias = alias?.takeIf { it.isNotBlank() },
        favorite = favorite,
        category = category?.takeIf { it.isNotBlank() },
        trusted = trusted,
        notifyPreference = notifyPreference.name,
    )
}
