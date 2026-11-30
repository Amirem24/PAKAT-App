package com.pakat.core.domain.model

/** One Provider message as the analysis pipeline consumes it (spec 02 §3). */
data class AnalysisCandidate(
    val providerId: Long,
    /** [com.pakat.core.domain.model] transport: "SMS" or "MMS". */
    val transportType: String,
    val threadId: Long,
    val address: String,
    val body: String,
    val timestampMillis: Long,
)
