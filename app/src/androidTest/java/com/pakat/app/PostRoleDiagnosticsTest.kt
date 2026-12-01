package com.pakat.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pakat.core.telephony.provider.ProviderAccessAudit
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/**
 * Companion to [PreRoleGateTest]: with the Default SMS role held, the
 * diagnostics screen is reachable (since the UI pass it sits in the
 * conversation list's More menu) and the provider probe really
 * does touch the Telephony Provider (the audit counter moves) — so the
 * zero count in the pre-role test is a property of the gate, not of a
 * dead counter.
 */
@RunWith(AndroidJUnit4::class)
class PostRoleDiagnosticsTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    companion object {
        /**
         * Granted before the compose rule launches the activity: changing the
         * SMS role holder restarts the holder's process (new role permissions),
         * which kills an already-running activity and crashes the test run —
         * seen on the first CI run of this suite.
         */
        @JvmStatic
        @BeforeClass
        fun grantRole() {
            RoleShell.grantSmsRole()
        }

        // No @AfterClass revoke on purpose: revoking the role strips the
        // role-granted permissions, and Android kills the holder's process on
        // permission revocation — with the activity still alive in that
        // process, UTP reports the whole run as "Process crashed" even though
        // the test itself passed (CI runs 1-3). The CI emulator is ephemeral
        // (force-avd-creation), so leaving the role granted costs nothing.
    }

    @Before
    fun resetAudit() {
        ProviderAccessAudit.resetForTest()
        composeRule.waitForIdle()
    }

    @Test
    fun diagnosticsReachable_andProbeTouchesProvider() {
        // Home: the conversation list; diagnostics sits in the
        // header's More menu (UI pass, override §6.1 header).
        composeRule.onNodeWithContentDescription("More")
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Diagnostics", substring = true)
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("M0 diagnostics", substring = true)
            .assertIsDisplayed()
        // The conversation list already touched the Provider on the way
        // here; reset so the assertion below measures the probe itself.
        ProviderAccessAudit.resetForTest()
        composeRule.onNodeWithText("Query provider", substring = true)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Probe did not record any provider operation",
            ProviderAccessAudit.totalCalls > 0,
        )
    }
}
