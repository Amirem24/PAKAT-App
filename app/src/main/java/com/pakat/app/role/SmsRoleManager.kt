package com.pakat.app.role

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.getSystemService

/**
 * Thin wrapper around [RoleManager] for the Default SMS role (spec 01 §5.1).
 *
 * This class never touches the Telephony Provider. Provider access is only allowed
 * after the role is held (spec 01 §5.1: no query before the role is granted).
 */
class SmsRoleManager(context: Context) {

    private val roleManager: RoleManager? = context.getSystemService()

    /** Whether this device offers the SMS role at all. */
    val isSmsRoleAvailable: Boolean
        get() = roleManager?.isRoleAvailable(RoleManager.ROLE_SMS) == true

    /** Whether PAKAT currently holds the Default SMS role. */
    val isSmsRoleHeld: Boolean
        get() = roleManager?.isRoleHeld(RoleManager.ROLE_SMS) == true

    /**
     * Intent that opens the system role picker, or null when the role is unavailable
     * on this device.
     */
    fun createRequestRoleIntent(): Intent? =
        roleManager?.createRequestRoleIntent(RoleManager.ROLE_SMS)

    companion object {
        /** Spec 01 §5.3: runtime check for telephony capability before anything else. */
        fun isTelephonySupported(context: Context): Boolean =
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    }
}
