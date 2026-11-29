package com.pakat.app

import android.app.Application
import com.pakat.app.work.ReconciliationCoordinator
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Application entry point and Hilt root (ADR-0005, spec 04 M1 item 1).
 *
 * Startup hands over to [ReconciliationCoordinator]: the encrypted DB is
 * opened eagerly (its failure only degrades metadata features), while all
 * Provider-touching reconciliation stays gated on the Default SMS role
 * (spec 01 §5.1).
 */
@HiltAndroidApp
class PakatApplication : Application() {

    @Inject lateinit var reconciliationCoordinator: ReconciliationCoordinator

    override fun onCreate() {
        super.onCreate()
        reconciliationCoordinator.onAppStart()
    }
}
