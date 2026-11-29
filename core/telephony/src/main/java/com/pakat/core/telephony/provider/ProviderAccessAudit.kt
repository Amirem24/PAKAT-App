package com.pakat.core.telephony.provider

import java.util.concurrent.atomic.AtomicInteger

/**
 * Counts every Telephony Provider content-resolver operation the app performs
 * (queries and writes against `Telephony.Sms` URIs).
 *
 * This exists for the M0 exit proof (spec 04 — M0 item 4 / checklist criterion 4):
 * before the Default SMS role is granted, the count must stay at zero — the role
 * gate is not just a UI claim, it is observable at runtime. The instrumented
 * tests in `androidTest` assert exactly that, and the same counter can be read
 * from any future diagnostics surface.
 *
 * Recording is a single atomic increment on paths that already do IPC, so the
 * cost is negligible; the audit ships in all build types on purpose — a silent
 * removal would defeat the proof.
 */
object ProviderAccessAudit {

    private val count = AtomicInteger(0)

    /** Total provider operations recorded since process start / last reset. */
    val totalCalls: Int
        get() = count.get()

    /** Called at the entry of every provider content-resolver operation. */
    fun record(site: String) {
        count.incrementAndGet()
    }

    /** Test-only: the zero-access proof starts from a known-zero counter. */
    fun resetForTest() {
        count.set(0)
    }
}
