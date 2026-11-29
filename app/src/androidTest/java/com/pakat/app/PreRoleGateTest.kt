package com.pakat.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pakat.core.telephony.provider.ProviderAccessAudit
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.BeforeClass
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

/**
 * M0 checklist criterion 4 (spec 04 — M0 item 4): before the Default SMS role
 * is granted, the app must perform **zero** Telephony Provider operations.
 *
 * The proof is runtime, not a code-reading claim: [ProviderAccessAudit] counts
 * every provider content-resolver operation, and this test drives the real
 * activity in the role-not-held state and asserts the counter never moves.
 */
@RunWith(AndroidJUnit4::class)
class PreRoleGateTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    companion object {
        /** Revoked before the activity launches — see PostRoleDiagnosticsTest. */
        @JvmStatic
        @BeforeClass
        fun ensureRoleNotHeld() {
            RoleShell.revokeSmsRole()
        }
    }

    @Before
    fun resetAudit() {
        ProviderAccessAudit.resetForTest()
        composeRule.waitForIdle()
    }

    @Test
    fun gateShown_diagnosticsAbsent_zeroProviderAccess() {
        composeRule.onNodeWithText("PAKAT needs the Default SMS role", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("M0 diagnostics", substring = true)
            .assertDoesNotExist()
        assertEquals(
            "Provider operations happened before the role was granted",
            0,
            ProviderAccessAudit.totalCalls,
        )
    }

    @Test
    fun laterKeepsGate_andStillZeroProviderAccess() {
        composeRule.onNodeWithText("Later", substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PAKAT needs the Default SMS role", substring = true)
            .assertIsDisplayed()
        composeRule.onNodeWithText("M0 diagnostics", substring = true)
            .assertDoesNotExist()
        assertEquals(0, ProviderAccessAudit.totalCalls)
    }
}
