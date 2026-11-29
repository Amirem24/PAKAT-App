package com.pakat.core.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import java.security.SecureRandom
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Owns the SQLCipher passphrase (spec 01 §4.1.1):
 *
 * - a random 256-bit DB key, generated once with a CSPRNG;
 * - wrapped with an AES-256 Keystore key (`AES/GCM/NoPadding`); the Keystore
 *   key material never leaves the Keystore;
 * - the wrapped blob (GCM IV ‖ ciphertext) lives in app-private **CE,
 *   no-backup** storage ([Context.getNoBackupFilesDir]);
 * - the raw key exists only in memory while the DB is open; it is never
 *   written to preferences, files, logs or backups in plaintext.
 *
 * The wrapping key deliberately does **not** require per-use user
 * authentication: background SMS processing must be able to open the DB
 * (spec 01 §4.1.1).
 */
class DatabaseKeyManager(context: Context) {

    private val appContext = context.applicationContext

    private val wrappedKeyFile: File
        get() = File(appContext.noBackupFilesDir, WRAPPED_KEY_FILE)

    /**
     * Returns the raw DB key, creating and wrapping it on first use.
     *
     * Serialized process-wide: multiple manager instances exist (the app
     * session, diagnostics, tests), and two racing first-obtains would both
     * try to generate the same Keystore alias — keystore2 rejects that with
     * `InvalidKeyException: Keystore operation failed`. Under the lock the
     * first caller creates, later callers read the blob it wrote.
     */
    fun obtainKey(): ByteArray = synchronized(OBTAIN_LOCK) {
        val file = wrappedKeyFile
        if (file.exists()) unwrap(file.readBytes()) else createAndWrap()
    }

    private fun createAndWrap(): ByteArray {
        val raw = ByteArray(KEY_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey(create = true))
        val wrapped = cipher.iv + cipher.doFinal(raw)
        wrappedKeyFile.writeBytes(wrapped)
        return raw
    }

    private fun unwrap(blob: ByteArray): ByteArray {
        if (blob.size <= GCM_IV_BYTES) throw DbKeyException.WrapCorrupted()
        val iv = blob.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = blob.copyOfRange(GCM_IV_BYTES, blob.size)
        val key = keystoreKey(create = false)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        try {
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            return cipher.doFinal(ciphertext)
        } catch (e: AEADBadTagException) {
            throw DbKeyException.WrapCorrupted(e)
        }
    }

    private fun keystoreKey(create: Boolean): SecretKey {
        val keyStore = try {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        } catch (e: Exception) {
            throw DbKeyException.KeystoreUnavailable(e)
        }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            // A wrapped key without its Keystore entry is unrecoverable
            // (spec 01 §4.1.1 policy item 5) — never silently re-key.
            if (!create) throw DbKeyException.KeyLost()
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
            return generator.generateKey()
        }
        return try {
            keyStore.getKey(KEY_ALIAS, null) as? SecretKey
                ?: throw DbKeyException.KeyLost()
        } catch (e: UnrecoverableKeyException) {
            throw DbKeyException.KeyLost(e)
        } catch (e: Exception) {
            throw DbKeyException.KeystoreUnavailable(e)
        }
    }

    companion object {
        private val OBTAIN_LOCK = Any()

        const val WRAPPED_KEY_FILE = "pakat-db-key.v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"

        /** Public so the failure-matrix test can simulate real key loss. */
        const val KEY_ALIAS = "pakat.db.wrap.v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val KEY_BYTES = 32
        private const val GCM_IV_BYTES = 12
        private const val GCM_TAG_BITS = 128
    }
}
