package com.pakat.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pakat.app.provider.ProviderAccessAudit
import org.junit.AfterClass
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/**
 * Companion to [PreRoleGateTest]: with the Default SMS role held, the
 * diagnostics screen is reachable and the provider probe really does touch
 * the Telephony Provider (the audit counter moves) — so the zero count in
 * the pre-role test is a property of the gate, not of a dead counter.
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

        @JvmStatic
        @AfterClass
        fun releaseRole() {
            RoleShell.revokeSmsRole()
        }
    }

    @Before
    fun resetAudit() {
        ProviderAccessAudit.resetForTest()
        composeRule.waitForIdle()
    }

    @Test
    fun diagnosticsReachable_andProbeTouchesProvider() {
        composeRule.onNodeWithText("M0 diagnostics", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("Query provider", substring = true)
            .performClick()
        composeRule.waitForIdle()
        assertTrue(
            "Probe did not record any provider operation",
            ProviderAccessAudit.totalCalls > 0,
        )
    }
}
