package com.pakat.core.domain.aicore

import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict

/**
 * The automatic-quarantine decision (M3c, spec 02 §8.3/§8.4).
 * Pure and total: EVERY mandatory safety gate must pass — a single
 * veto keeps the message in the inbox. The gates are ordered so
 * the hard exemptions (protection, MMS, fail-open) are structural,
 * not score-dependent: no risk value, reputation, or personal
 * delta can argue past them.
 */
object AutoQuarantinePolicy {

    fun shouldQuarantine(
        protectiveActive: Boolean,
        transportType: String,
        modelPathUsed: Boolean,
        verdict: MessageVerdict,
        tQuarantine: Double,
        senderTrusted: Boolean,
        userMarkedNotSpam: Boolean,
    ): Boolean {
        // Mode + eligibility, evaluated at decision time (§1.1).
        if (!protectiveActive) return false
        // MMS exemption (§8.3.7): MMS is never auto-quarantined in v1.
        if (transportType != "SMS") return false
        // Fail-open (§8.3.6): without the ML path there is no
        // calibrated P_final, and rules alone never quarantine.
        if (!modelPathUsed) return false
        // Banking/OTP hard exemption (§8.3.1).
        if (verdict.protectedTransactional) return false
        // Conservative transactional handling (§8.3.3).
        if (verdict.category == MessageCategory.BANKING_OTP ||
            verdict.category == MessageCategory.SERVICE
        ) {
            return false
        }
        // Trusted contacts (§8.3.5): warnings yes, quarantine no.
        if (senderTrusted) return false
        // The user's own judgement outranks the model.
        if (userMarkedNotSpam) return false
        // Thresholds act only on P_final (§8.5).
        return verdict.risk >= tQuarantine
    }
}
