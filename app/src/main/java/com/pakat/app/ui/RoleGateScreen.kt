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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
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
import com.pakat.core.designsystem.theme.pakatTokens

/**
 * Pre-role explainer screen (spec 01 §5.1, spec 04 M0 item 2).
 *
 * Invariant: while this screen is visible, PAKAT performs NO query against the
 * SMS/MMS provider — no inbox, no preview, no read-only fallback (spec 01 §5.1).
 * The M0 exit checklist proves this with an instrumentation/spy check.
 *
 * Also shown with [SmsRoleUiState.REVOKED] after the role is lost; in that state
 * every provider operation is paused (spec 01 §5.1).
 *
 * UI v2 (V2-9e): the explainer is a 3-page pager — welcome, what PAKAT
 * does, you stay in control — with the consent actions (request role /
 * later) in a persistent footer, so the consent order and the exact
 * copy are unchanged. The [F-2] guided-setup page 4 is NOT included:
 * it waits on the owner's decision.
 */
@Composable
fun RoleGateScreen(
    state: SmsRoleUiState,
    onRequestRole: () -> Unit,
    onLater: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState(pageCount = { 3 })
    Column(
        modifier = modifier
            .fillMaxSize()
            .pakatCanvas(PakatGradientLevel.Aurora)
            .padding(WindowInsets.safeDrawing.asPaddingValues())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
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

        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().weight(1f),
        ) { page ->
            when (page) {
                0 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = stringResource(R.string.m0_gate_title),
                        style = MaterialTheme.typography.headlineMedium,
                    )
                    Text(
                        text = stringResource(R.string.m0_gate_intro),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                1 -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_what_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    PakatSurfaceCard {
                        BulletRow(text = stringResource(R.string.m0_gate_bullet_role))
                        BulletRow(text = stringResource(R.string.m0_gate_bullet_privacy))
                    }
                }
                else -> Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(
                        text = stringResource(R.string.onboarding_control_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    PakatSurfaceCard {
                        BulletRow(text = stringResource(R.string.m0_gate_bullet_change))
                    }
                    Text(
                        text = stringResource(R.string.m0_gate_footer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            val tokens = MaterialTheme.pakatTokens
            repeat(3) { index ->
                val selected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .height(8.dp)
                        .then(if (selected) Modifier.size(width = 20.dp, height = 8.dp) else Modifier.size(8.dp))
                        .clip(CircleShape)
                        .background(
                            if (selected) tokens.brandPrimary else tokens.surfaceSubtle,
                        ),
                )
            }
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
