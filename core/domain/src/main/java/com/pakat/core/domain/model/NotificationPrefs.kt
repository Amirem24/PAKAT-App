package com.pakat.core.domain.model

/**
 * What a notification reveals on the lock screen (spec 01 §11):
 * FULL shows sender + body, SENDER_ONLY shows who but not what,
 * HIDDEN shows only that a message arrived.
 */
enum class LockScreenPrivacy { FULL, SENDER_ONLY, HIDDEN }
