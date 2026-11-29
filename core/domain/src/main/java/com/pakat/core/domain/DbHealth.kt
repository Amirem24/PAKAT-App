package com.pakat.core.domain

/**
 * Health states of the encrypted local database (spec 01 §4.1.1, spec 04 M1).
 *
 * Normal Room/SQLCipher query/write is allowed **only** in [HEALTHY] — the state
 * entered after the Keystore unwrap succeeded, SQLCipher opened, the integrity
 * check passed and the Room schema/migration was validated. Every other state is
 * fail-closed for the DB layer and for all destructive operations, while SMS
 * receive keeps working Provider-first with the effective verdict `Unknown`
 * (spec 01 §4.1.1 policy, spec 04 M1 scope item 6).
 */
enum class DbHealth {
    /** Spec name: `DB_HEALTHY`. */
    HEALTHY,

    /** Spec name: `DB_UNAVAILABLE` — DB file/Keystore temporarily unreachable. */
    UNAVAILABLE,

    /** Spec name: `KEY_UNAVAILABLE` — key loss or Keystore invalidation. */
    KEY_UNAVAILABLE,

    /** Spec name: `DB_INTEGRITY_FAILED` — ciphertext/integrity check failed. */
    INTEGRITY_FAILED,

    /** A Room migration could not complete safely. */
    MIGRATION_FAILED,
}
