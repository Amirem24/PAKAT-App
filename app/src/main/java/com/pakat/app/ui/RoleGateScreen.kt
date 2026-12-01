package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.app.role.SmsRoleUiState
import com.pakat.core.designsystem.components.PakatPrimaryButton
import com.pakat.core.designsystem.components.PakatSecondaryButton
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas

/**
 * Pre-role explainer screen (spec 01 §5.1, spec 04 M0 item 2).
 *
 * Invariant: while this screen is visible, PAKAT performs NO query against the
 * SMS/MMS provider — no inbox, no preview, no read-only fallback (spec 01 §5.1).
 * The M0 exit checklist proves this with an instrumentation/spy check.
 *
 * Also shown with [SmsRoleUiState.REVOKED] after the role is lost; in that state
 * every provider operation is paused (spec 01 §5.1).
 */
@Composable
fun RoleGateScreen(
    state: SmsRoleUiState,
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(WindowInsets.safeDrawing.asPaddingValues())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = stringResource(R.string.m0_gate_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(R.string.m0_gate_intro),
            style = MaterialTheme.typography.bodyMedium,
        )

        if (state == SmsRoleUiState.REVOKED) {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = stringResource(R.string.m0_gate_revoked_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.m0_gate_revoked_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (state == SmsRoleUiState.DENIED) {
            HintText(text = stringResource(R.string.m0_gate_denied_hint))
        }
        if (state == SmsRoleUiState.LATER) {
            HintText(text = stringResource(R.string.m0_gate_later_hint))
        }

        PakatSurfaceCard {
            BulletRow(text = stringResource(R.string.m0_gate_bullet_role))
            BulletRow(text = stringResource(R.string.m0_gate_bullet_privacy))
            BulletRow(text = stringResource(R.string.m0_gate_bullet_change))
        }

        PakatPrimaryButton(
            text = stringResource(R.string.m0_gate_cta),
            onClick = onRequestRole,
            modifier = Modifier.fillMaxWidth(),
        )
        PakatSecondaryButton(
            text = stringResource(R.string.m0_gate_later),
            onClick = onLater,
            modifier = Modifier.fillMaxWidth(),
        )

        Text(
            text = stringResource(R.string.m0_gate_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HintText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun BulletRow(text: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.padding(vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Filled.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
