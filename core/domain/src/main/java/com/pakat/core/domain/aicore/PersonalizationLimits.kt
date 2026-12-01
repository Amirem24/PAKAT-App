package com.pakat.core.domain.aicore

/**
 * Personalization limits shipped in the signed AI Core package
 * (spec 02 §6.3/§8.2): the personal offset bound and the profile /
 * feature schema compatibility window. The profile itself is
 * local-only and survives package updates inside this window.
 */
data class PersonalizationLimits(
    val dMax: Double,
    val profileSchemaVersion: Int,
    val featureSchemaVersion: Int,
    val compatibleFeatureSchemaMin: Int,
    val compatibleFeatureSchemaMax: Int,
) {
    fun profileCompatibleWith(schemaVersion: Int): Boolean =
        schemaVersion in compatibleFeatureSchemaMin..compatibleFeatureSchemaMax

    companion object {
        /** §8.2's initial bound, used when no package is installed. */
        val DEFAULT = PersonalizationLimits(
            dMax = 0.15,
            profileSchemaVersion = 1,
            featureSchemaVersion = 1,
            compatibleFeatureSchemaMin = 1,
            compatibleFeatureSchemaMax = 1,
        )
    }
}
