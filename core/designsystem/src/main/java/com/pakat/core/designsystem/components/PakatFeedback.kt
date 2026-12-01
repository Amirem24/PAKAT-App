package com.pakat.core.designsystem.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.theme.PakatSquircleShapes
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.theme.squircle

/**
 * Dialog — UI Override v2 §3.12: radius 28, surfaceRaised, Title.Small
 * + Body, actions as Text buttons 8dp apart; a destructive
 * confirmation replaces the confirm Text button with a Danger filled
 * button (§2.3).
 */
@Composable
fun PakatDialog(
    title: String,
    body: String,
    confirmText: String,
    onConfirm: () -> Unit,
    dismissText: String,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val tokens = MaterialTheme.pakatTokens
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = PakatSquircleShapes.dialog,
        containerColor = tokens.surfaceRaised,
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = tokens.textPrimary,
            )
        },
        text = {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        },
        confirmButton = {
            if (destructive) {
                PakatButton(
                    text = confirmText,
                    onClick = onConfirm,
                    variant = PakatButtonVariant.Danger,
                    size = PakatButtonSize.Small,
                )
            } else {
                PakatButton(
                    text = confirmText,
                    onClick = onConfirm,
                    variant = PakatButtonVariant.Text,
                    size = PakatButtonSize.Small,
                )
            }
        },
        dismissButton = {
            Row {
                PakatButton(
                    text = dismissText,
                    onClick = onDismiss,
                    variant = PakatButtonVariant.Text,
                    size = PakatButtonSize.Small,
                )
                Spacer(Modifier.width(8.dp))
            }
        },
    )
}

/**
 * Snackbar visual — §3.12: radius 14, `text.primary` fill with
 * `canvas` text (the tokens invert per theme), Body.Small, underlined
 * canvas action, polite live region. Durations (4s / 8s with undo)
 * are the host state's job.
 */
@Composable
fun PakatSnackbar(snackbarData: SnackbarData) {
    val tokens = MaterialTheme.pakatTokens
    Row(
        modifier = Modifier
            .clip(PakatSquircleShapes.snackbar)
            .background(tokens.textPrimary)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = snackbarData.visuals.message,
            style = MaterialTheme.typography.bodySmall,
            color = tokens.canvas,
            modifier = Modifier.weight(1f),
        )
        val action = snackbarData.visuals.actionLabel
        if (action != null) {
            Spacer(Modifier.width(12.dp))
            androidx.compose.foundation.clickableTextShim()
            Text(
                text = action,
                style = MaterialTheme.typography.bodySmall.copy(
                    textDecoration = TextDecoration.Underline,
                ),
                color = tokens.canvas,
                modifier = Modifier
                    .clip(squircle(8.dp))
                    .androidx.compose.foundation.clickable {
                        snackbarData.performAction()
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp),
            )
        }
    }
}

/** Inline error banner — §3.12: surfaceSubtle, danger alert icon, optional Tinted retry. */
@Composable
fun PakatInlineBanner(
    text: String,
    modifier: Modifier = Modifier,
    retryText: String? = null,
    onRetry: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(squircle(16.dp))
            .background(tokens.surfaceSubtle)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = tokens.dangerText,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textPrimary,
            modifier = Modifier.weight(1f),
        )
        if (retryText != null && onRetry != null) {
            Spacer(Modifier.width(8.dp))
            PakatButton(
                text = retryText,
                onClick = onRetry,
                variant = PakatButtonVariant.Tinted,
                size = PakatButtonSize.Small,
            )
        }
    }
}

/**
 * Empty state — §3.12: 44dp icon tile, Title.Medium, Body
 * description, optional Tinted CTA; no artwork anywhere in v2.
 */
@Composable
fun PakatEmptyState(
    icon: ImageVector,
    iconContainerColor: androidx.compose.ui.graphics.Color,
    iconContentColor: androidx.compose.ui.graphics.Color,
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    Column(
        modifier = modifier.padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        PakatIconTile(
            icon = icon,
            containerColor = iconContainerColor,
            contentColor = iconContentColor,
            large = true,
        )
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = tokens.textPrimary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = tokens.textSecondary,
            textAlign = TextAlign.Center,
        )
        if (actionText != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            PakatButton(
                text = actionText,
                onClick = onAction,
                variant = PakatButtonVariant.Tinted,
                size = PakatButtonSize.Standard,
            )
        }
    }
}

/** Count badge — §3.14: 20dp minimum pill, brand fill, Caption digits in an LTR isolate. */
@Composable
fun PakatCountBadge(
    count: Int,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.pakatTokens
    Box(
        modifier = modifier
            .heightIn(min = 20.dp)
            .clip(CircleShape)
            .background(tokens.brandPrimary)
            .padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = BidiUtils.isolateLtr(count.toString()),
            style = MaterialTheme.typography.labelSmall,
            color = tokens.brandOnPrimary,
        )
    }
}

/** Unread dot — §3.14: 8dp brand circle. */
@Composable
fun PakatUnreadDot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(MaterialTheme.pakatTokens.brandPrimary),
    )
}

/** Progress ring — §3.14: 16dp, 2dp stroke, brand. The one sanctioned loop (§7.4). */
@Composable
fun PakatProgressRing(modifier: Modifier = Modifier) {
    CircularProgressIndicator(
        modifier = modifier.size(16.dp),
        color = MaterialTheme.pakatTokens.brandPrimary,
        strokeWidth = 2.dp,
    )
}

/** Linear progress — §3.14: 4dp, brand fill on border.subtle. Null fraction = indeterminate. */
@Composable
fun PakatLinearProgress(
    fraction: Float?,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.pakatTokens
    if (fraction == null) {
        LinearProgressIndicator(
            modifier = modifier.fillMaxWidth().height(4.dp),
            color = tokens.brandPrimary,
            trackColor = tokens.borderSubtle,
        )
    } else {
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = modifier.fillMaxWidth().height(4.dp),
            color = tokens.brandPrimary,
            trackColor = tokens.borderSubtle,
        )
    }
}

/** Skeleton block — §3.14: surfaceSubtle, radius 12, alpha pulsing 0.6 → 1.0 over 800ms. */
@Composable
fun PakatSkeletonBlock(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "pakatSkeleton")
    val pulse by transition.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pakatSkeletonPulse",
    )
    Box(
        modifier = modifier
            .alpha(pulse)
            .clip(squircle(12.dp))
            .background(MaterialTheme.pakatTokens.surfaceSubtle),
    )
}

/** One skeleton list row (avatar + two lines) — §3.14; callers cap lists at 8 rows. */
@Composable
fun PakatSkeletonRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PakatSkeletonBlock(modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            PakatSkeletonBlock(modifier = Modifier.fillMaxWidth(0.55f).height(14.dp))
            Spacer(Modifier.height(8.dp))
            PakatSkeletonBlock(modifier = Modifier.fillMaxWidth(0.85f).height(12.dp))
        }
    }
}
