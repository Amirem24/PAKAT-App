package com.pakat.app

import android.os.ParcelFileDescriptor
import androidx.test.platform.app.InstrumentationRegistry

/**
 * Role management from inside instrumentation, via the shell commands the
 * Android documentation prescribes for role testing
 * (`adb shell cmd role add-role-holder / remove-role-holder`).
 */
internal object RoleShell {

    private const val SMS_ROLE = "android.app.role.SMS"
    private const val PACKAGE = "com.pakat.app"

    fun grantSmsRole() = shell("cmd role add-role-holder $SMS_ROLE $PACKAGE")

    fun revokeSmsRole() = shell("cmd role remove-role-holder $SMS_ROLE $PACKAGE")

    private fun shell(command: String) {
        val descriptor: ParcelFileDescriptor = InstrumentationRegistry.getInstrumentation()
            .uiAutomation
            .executeShellCommand(command)
        // Drain the stream so the shell command can complete.
        ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.readBytes() }
    }
}
