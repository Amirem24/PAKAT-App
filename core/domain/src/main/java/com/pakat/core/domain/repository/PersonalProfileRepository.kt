package com.pakat.core.domain.repository

/** Snapshot of the Personal AI Profile for the settings surface. */
data class PersonalProfileStats(
    val spamExamples: Int,
    val hamExamples: Int,
    val activeFeatures: Int,
    /** True when the stored profile predates the current feature
     *  schema (or falls outside the package's compatibility
     *  window): it is preserved but neither applied nor trained
     *  (spec 02 §6.4). */
    val frozen: Boolean,
)

/**
 * The Personal AI Profile store (spec 02 §6): learns only from
 * explicit user feedback, persists only FTRL accumulators (never
 * message text), and exports/imports as JSON through the storage
 * access framework.
 */
interface PersonalProfileRepository {

    /** The bounded personal offset for one SMS (0 when frozen,
     *  untrained, or on any failure — personalisation is fail-open). */
    suspend fun deltaFor(sender: String, body: String, dMax: Double): Double

    /** One feedback example. Callers exclude protected messages. */
    suspend fun recordFeedback(sender: String, body: String, isSpam: Boolean)

    suspend fun stats(): PersonalProfileStats

    /** The exportable profile JSON, or null when nothing is stored. */
    suspend fun exportJson(): String?

    /** Replaces the profile from an export; false on any mismatch. */
    suspend fun importJson(json: String): Boolean

    /** Deletes the learned profile entirely (§6.5 reset). */
    suspend fun reset()
}
