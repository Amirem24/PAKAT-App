package com.pakat.app.ui

import androidx.compose.runtime.Composable
import com.pakat.app.role.SmsRoleUiState
import com.pakat.core.domain.repository.TelephonyRepository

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
    telephonyRepository: TelephonyRepository,
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
) {
    when {
        !telephonySupported -> UnsupportedDeviceScreen()
        state == SmsRoleUiState.HELD -> DiagnosticsScreen(telephonyRepository = telephonyRepository)
        else -> RoleGateScreen(
            state = state,
            onRequestRole = onRequestRole,
            onLater = onLater,
        )
    }
}
