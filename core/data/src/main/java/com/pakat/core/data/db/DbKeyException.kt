package com.pakat.core.data.db

/**
 * Typed key failures (spec 01 §4.1.1): key problems must be distinguishable —
 * none of them may ever be read as "empty DB", and none may trigger an
 * automatic reset, a plaintext fallback, or deletion of the old ciphertext.
 */
sealed class DbKeyException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {

    /** The Keystore entry is gone or invalidated while a wrapped key exists. */
    class KeyLost(cause: Throwable? = null) :
        DbKeyException("Keystore key lost or invalidated", cause)

    /** The wrapped-key blob itself fails authentication/decryption. */
    class WrapCorrupted(cause: Throwable? = null) :
        DbKeyException("Wrapped DB key failed integrity/decryption", cause)

    /** Keystore temporarily unreachable (e.g. before first unlock). */
    class KeystoreUnavailable(cause: Throwable? = null) :
        DbKeyException("Keystore temporarily unavailable", cause)
}
