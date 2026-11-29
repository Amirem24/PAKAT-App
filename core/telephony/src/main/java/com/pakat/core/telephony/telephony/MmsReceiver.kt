package com.pakat.core.telephony.telephony

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log

/**
 * WAP_PUSH_DELIVER receiver — part of the Default SMS app contract
 * (spec 01 §5.2, full MMS pipeline in §6.3).
 *
 * M0 stub: the receiver is exported with the correct protected permission and MIME
 * type so the role contract is valid from the first install. The actual MMS receive
 * pipeline (PDU handling, carrier download, parts, APN errors) lands in M2a —
 * isolating that OEM/operator-sensitive work is the whole point of M2a (spec 04).
 */
class MmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.WAP_PUSH_DELIVER_ACTION) return
        // Masked log only — never log MMS content (spec 01 §15).
        Log.i(TAG, "WAP_PUSH_DELIVER received (type=${intent.type}) — M0 stub; full handling lands in M2a")
    }

    private companion object {
        const val TAG = "PAKAT.MmsReceiver"
    }
}
