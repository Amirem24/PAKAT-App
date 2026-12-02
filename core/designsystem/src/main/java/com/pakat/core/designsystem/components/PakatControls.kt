package com.pakat.core.designsystem.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pakat.core.designsystem.LocalPakatHaptics
import com.pakat.core.designsystem.theme.LocalPakatReducedMotion
import com.pakat.core.designsystem.theme.PakatMotion
import com.pakat.core.designsystem.theme.PakatShapeTokens
import com.pakat.core.designsystem.theme.PakatSquircleShapes
import com.pakat.core.designsystem.theme.pakatPressScale
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.theme.squircle

/** Button variants — UI Override v2 §3.2. */
enum class PakatButtonVariant { Filled, Tinted, Text, Neutral, Danger }

/** Button sizes — §3.2: Large 52dp, Standard 44dp, Small 32dp. */
enum class PakatButtonSize { Large, Standard, Small }

/**
 * The v2 button (§3.2). One Filled button per screen; Danger is only
 * ever a destructive confirmation. Press feedback is the §3.1 scale
 * 0.97 on the shared PakatIndication state layer. Small buttons keep
 * a 48dp hit target around their 32dp visual height.
 */
@Composable
fun PakatButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: PakatButtonVariant = PakatButtonVariant.Filled,
    size: PakatButtonSize = PakatButtonSize.Standard,
    enabled: Boolean = true,
    icon: ImageVector? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    val colors = when (variant) {
        PakatButtonVariant.Filled -> ButtonDefaults.buttonColors(
            containerColor = tokens.brandPrimary,
            contentColor = tokens.brandOnPrimary,
        )
        PakatButtonVariant.Tinted -> ButtonDefaults.buttonColors(
            containerColor = tokens.brandPrimarySoft,
            contentColor = tokens.brandPrimaryText,
        )
        PakatButtonVariant.Neutral -> ButtonDefaults.buttonColors(
            containerColor = tokens.surfaceSubtle,
            contentColor = tokens.textPrimary,
        )
        PakatButtonVariant.Danger -> ButtonDefaults.buttonColors(
            containerColor = tokens.dangerFill,
            contentColor = tokens.brandOnPrimary,
        )
        PakatButtonVariant.Text -> ButtonDefaults.textButtonColors(
            contentColor = tokens.brandPrimaryText,
        )
    }
    val visualHeight = when (size) {
        PakatButtonSize.Large -> 52.dp
        PakatButtonSize.Standard -> 44.dp
        PakatButtonSize.Small -> 32.dp
    }
    val interactionSource = remember { MutableInteractionSource() }
    val buttonModifier = Modifier
        .height(visualHeight)
        .pakatPressScale(interactionSource, pressedScale = 0.97f)
    val content: @Composable () -> Unit = {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
    val core: @Composable () -> Unit = {
        if (variant == PakatButtonVariant.Text) {
            TextButton(
                onClick = onClick,
                enabled = enabled,
                shape = PakatSquircleShapes.button,
                colors = colors,
                interactionSource = interactionSource,
                modifier = buttonModifier,
                content = { Row(verticalAlignment = Alignment.CenterVertically) { content() } },
            )
        } else {
            Button(
                onClick = onClick,
                enabled = enabled,
                shape = PakatSquircleShapes.button,
                colors = colors,
                interactionSource = interactionSource,
                modifier = buttonModifier,
                contentPadding = if (size == PakatButtonSize.Small) {
                    PaddingValues(horizontal = 24.dp)
                } else {
                    ButtonDefaults.ContentPadding
                },
                content = { Row(verticalAlignment = Alignment.CenterVertically) { content() } },
            )
        }
    }
    if (size == PakatButtonSize.Small) {
        Box(
            modifier = modifier.heightIn(min = 48.dp),
            contentAlignment = Alignment.Center,
        ) { core() }
    } else {
        Box(modifier = modifier) { core() }
    }
}

/**
 * The v2 switch (§3.6): 48 × 28dp track (expands +4dp per side while
 * pressed), 22dp thumb at a 3dp inset travelling with M.spring.snappy,
 * track colour crossfading over 150ms, H.light on toggle. The hit
 * area is 48 × 48dp; the row that hosts it carries the label.
 */
@Composable
fun PakatSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val tokens = MaterialTheme.pakatTokens
    val haptics = LocalPakatHaptics.current
    val reduced = LocalPakatReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val trackWidth by animateDpAsState(
        targetValue = if (isPressed && enabled) 56.dp else 48.dp,
        animationSpec = PakatMotion.springSnappy(reduced),
        label = "pakatSwitchTrack",
    )
    val trackColor by animateColorAsState(
        targetValue = if (checked) tokens.brandPrimary else tokens.surfaceSubtle,
        animationSpec = tween(durationMillis = 150, easing = PakatMotion.easing),
        label = "pakatSwitchTrackColor",
    )
    // The thumb is placed at the track's logical start, but
    // Modifier.offset is physical: in RTL the travel must be signed
    // negatively or the thumb slides out of the (clipped) track.
    // Found by the V2-10 RTL audit.
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val thumbOffset by animateDpAsState(
        targetValue = (if (checked) trackWidth - 25.dp else 3.dp) * if (isRtl) -1 else 1,
        animationSpec = PakatMotion.springSnappy(reduced),
        label = "pakatSwitchThumb",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (isPressed && enabled) 1.05f else 1f,
        animationSpec = PakatMotion.springSnappy(reduced),
        label = "pakatSwitchThumbScale",
    )
    val effectiveTrack = when {
        !enabled && checked -> tokens.brandPrimary.copy(alpha = 0.4f)
        !enabled -> tokens.borderSubtle
        else -> trackColor
    }
    val effectiveThumb = if (enabled) tokens.surface else tokens.surface.copy(alpha = 0.6f)
    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = interactionSource,
                indication = null,
            ) {
                haptics.light()
                onCheckedChange(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .height(28.dp)
                .clip(CircleShape)
                .background(effectiveTrack),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .offset(x = thumbOffset)
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .clip(CircleShape)
                    .background(effectiveThumb),
            )
        }
    }
}

/** Icon tile — §3.3: 36dp (radius 10, glyph 20) or 44dp hero (radius 14, glyph 24). */
@Composable
fun PakatIconTile(
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    large: Boolean = false,
) {
    Box(
        modifier = modifier
            .size(if (large) 44.dp else 36.dp)
            .clip(squircle(if (large) PakatShapeTokens.iconTileLarge else PakatShapeTokens.iconTile))
            .background(containerColor),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(if (large) 24.dp else 20.dp),
        )
    }
}

/**
 * Avatar — §3.3: 40dp circle; monogram initials in Chip typography,
 * brand.primaryText on brand.primarySoft. (Photo avatars arrive with
 * a photo source; none exists in the app yet.)
 */
@Composable
fun PakatAvatar(
    label: String,
    modifier: Modifier = Modifier,
) {
    val tokens = MaterialTheme.pakatTokens
    val initials = label.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .let { words ->
            when {
                words.isEmpty() -> "?"
                words.size == 1 -> words[0].take(1)
                else -> words[0].take(1) + words[1].take(1)
            }
        }
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(tokens.brandPrimarySoft),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.labelMedium,
            color = tokens.brandPrimaryText,
        )
    }
}

/**
 * Text field — §3.5: minimum 52dp, radius 16, `surfaceSubtle` fill,
 * no outline at rest; focus draws a 2dp brand outline, errors a 2dp
 * danger outline with the helper in danger text. The label sits
 * above the field in Chip typography; the helper below in Body.Small.
 */
@Composable
fun PakatTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    helperText: String? = null,
    errorText: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    Column(modifier = modifier) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = tokens.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 5,
            isError = errorText != null,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
            shape = PakatSquircleShapes.input,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = tokens.surfaceSubtle,
                unfocusedContainerColor = tokens.surfaceSubtle,
                disabledContainerColor = tokens.surfaceSubtle,
                errorContainerColor = tokens.surfaceSubtle,
                focusedBorderColor = tokens.brandPrimary,
                unfocusedBorderColor = Color.Transparent,
                errorBorderColor = tokens.dangerText,
                cursorColor = tokens.brandPrimary,
                selectionColors = TextSelectionColors(
                    handleColor = tokens.brandPrimary,
                    backgroundColor = tokens.brandPrimary.copy(alpha = 0.3f),
                ),
            ),
            modifier = Modifier.heightIn(min = 52.dp),
        )
        val supporting = errorText ?: helperText
        if (supporting != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = supporting,
                style = MaterialTheme.typography.bodySmall,
                color = if (errorText != null) tokens.dangerText else tokens.textSecondary,
            )
        }
    }
}

/**
 * Generic chip — §3.7: 32dp visual pill inside a 48dp hit target.
 * Unselected = surfaceSubtle; selected (context) = brand soft with a
 * leading check; removable adds a trailing close affordance. H.tick
 * fires on select only (§7.6).
 */
@Composable
fun PakatChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    onRemove: (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    val haptics = LocalPakatHaptics.current
    val interactionSource = remember { MutableInteractionSource() }
    val container by animateColorAsState(
        targetValue = if (selected) tokens.brandPrimarySoft else tokens.surfaceSubtle,
        animationSpec = tween(durationMillis = 150, easing = PakatMotion.easing),
        label = "pakatChipContainer",
    )
    val content = if (selected) tokens.brandPrimaryText else tokens.textPrimary
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .pakatPressScale(interactionSource, pressedScale = 0.96f),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(32.dp)
                .clip(CircleShape)
                .background(container)
                .toggleable(
                    value = selected,
                    role = Role.Checkbox,
                    interactionSource = interactionSource,
                    indication = null,
                ) {
                    if (!selected) haptics.tick()
                    onClick()
                }
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected && leadingIcon == null) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
            } else if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = content,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = content,
            )
            if (onRemove != null) {
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
