package com.pakat.core.data.db

import com.pakat.core.domain.DbHealth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Observable DB health state machine (spec 01 §4.1.1, spec 04 M1 exit
 * criteria): every unhealthy state must be simulatable and observable, and
 * normal Room access is allowed only in [DbHealth.HEALTHY].
 *
 * The failure mapping is deliberately conservative: anything not positively
 * identified lands in [DbHealth.UNAVAILABLE] (fail-closed), never in HEALTHY.
 */
class DbHealthMonitor {

    private val _health = MutableStateFlow(DbHealth.UNAVAILABLE)
    val health: StateFlow<DbHealth> = _health.asStateFlow()

    fun onOpenSucceeded() {
        _health.value = DbHealth.HEALTHY
    }

    fun onOpenFailed(error: Throwable) {
        _health.value = when {
            error is DbKeyException.KeyLost -> DbHealth.KEY_UNAVAILABLE
            error is DbKeyException.WrapCorrupted -> DbHealth.INTEGRITY_FAILED
            error is DbKeyException.KeystoreUnavailable -> DbHealth.UNAVAILABLE
            isMigrationFailure(error) -> DbHealth.MIGRATION_FAILED
            isIntegrityFailure(error) -> DbHealth.INTEGRITY_FAILED
            else -> DbHealth.UNAVAILABLE
        }
    }

    /** Test/simulation hook: the M1 failure matrix drives states through here. */
    fun forceState(state: DbHealth) {
        _health.value = state
    }

    private fun isMigrationFailure(error: Throwable): Boolean {
        val chain = generateSequence(error) { it.cause }.toList()
        return chain.any {
            it.javaClass.name.contains("Migration") ||
                (it.message?.contains("Migration didn't properly handle") == true)
        }
    }

    private fun isIntegrityFailure(error: Throwable): Boolean {
        val chain = generateSequence(error) { it.cause }.toList()
        return chain.any {
            it.javaClass.simpleName.contains("Corrupt") ||
                (it.message?.contains("file is not a database") == true) ||
                (it.message?.contains("integrity") == true)
        }
    }
}
