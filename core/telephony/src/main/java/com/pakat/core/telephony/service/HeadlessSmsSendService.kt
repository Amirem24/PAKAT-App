package com.pakat.core.telephony.service

import android.app.Service
import android.content.Intent
import android.os.IBinder
import android.util.Log

/**
 * RESPOND_VIA_MESSAGE service — required by the Default SMS app contract
 * (spec 01 §5.2; used for quick replies from system surfaces).
 *
 * M0 stub: the component exists with the correct protected permission so the role
 * contract is valid. The real quick-reply send path lands with the notification
 * milestone (M2c, spec 01 §11).
 */
class HeadlessSmsSendService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.i(TAG, "RESPOND_VIA_MESSAGE received — M0 stub (full handling in M2c)")
        return START_NOT_STICKY
    }

    private companion object {
        const val TAG = "PAKAT.HeadlessSmsSendService"
    }
}
