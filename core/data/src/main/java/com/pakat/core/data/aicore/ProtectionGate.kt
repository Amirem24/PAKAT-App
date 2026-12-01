package com.pakat.core.data.aicore

import com.pakat.core.domain.model.ProtectionMode

/**
 * The single source of truth for Protective availability (M3c,
 * spec 02 §1.1): Protective is *active* only when the user chose
 * it AND the active AI Core pack is eligible. Both the Settings
 * surface and the analysis pipeline consult this gate, and the
 * pipeline consults it at decision time — so installing an
 * ineligible pack or rolling back reverts behaviour to Advisory
 * immediately, without touching the user's stored choice.
 *
 * Eligibility of the bundled baseline: when no pack is installed,
 * the app's bundled artefacts ARE the active core. They are
 * byte-identical to AI Core release ai-v1.1.0, whose §5.4 gate
 * passed (98.87%, CI low 98.10%) and which the app's own
 * GateReproductionTest re-verifies in CI — so the baseline is
 * eligible. An installed pack's eligibility comes only from the
 * signature-verified index (see AiCoreInstaller marker).
 */
class ProtectionGate(
    private val settings: AiCoreSettingsRepository,
    private val installer: AiCoreInstaller,
) {

    fun activePackEligible(): Boolean =
        if (installer.installedVersionCode() == 0) {
            BASELINE_ELIGIBLE
        } else {
            installer.activePackEligible()
        }

    suspend fun mode(): ProtectionMode = settings.protectionMode()

    suspend fun setMode(mode: ProtectionMode) =
        settings.setProtectionMode(mode)

    /** Effective behaviour right now — the pipeline's gate. */
    suspend fun protectiveActive(): Boolean =
        mode() == ProtectionMode.PROTECTIVE && activePackEligible()

    companion object {
        const val BASELINE_ELIGIBLE = true
    }
}
