package com.pakat.app.ui

import androidx.compose.runtime.Composable
import com.pakat.app.role.SmsRoleUiState

/**
 * M0 root switch:
 *  - no telephony feature  → unsupported-device screen
 *  - role HELD             → diagnostics screen (provider access allowed from here on)
 *  - anything else         → role gate screen (explainer only — no provider access)
 */
@Composable
fun AppRoot(
    state: SmsRoleUiState,
    telephonySupported: Boolean,
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
) {
    when {
        !telephonySupported -> UnsupportedDeviceScreen()
        state == SmsRoleUiState.HELD -> DiagnosticsScreen()
        else -> RoleGateScreen(
            state = state,
            onRequestRole = onRequestRole,
            onLater = onLater,
        )
    }
}
