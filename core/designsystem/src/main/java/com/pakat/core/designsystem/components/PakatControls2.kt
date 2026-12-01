package com.pakat.core.designsystem.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pakat.core.designsystem.LocalPakatHaptics
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.theme.LocalPakatReducedMotion
import com.pakat.core.designsystem.theme.PakatMotion
import com.pakat.core.designsystem.theme.PakatShapeTokens
import com.pakat.core.designsystem.theme.PakatSquircleShapes
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.designsystem.theme.squircle

/**
 * Segmented control — UI Override v2 §3.8: surfaceSubtle track
 * (radius 14, 36dp visual inside a 44dp hit row), surface /
 * surfaceRaised indicator (radius 11, e2 in light) sliding with
 * M.spring.standard, H.tick on change. RTL mirrors segment order and
 * indicator travel (§10.3).
 */
@Composable
fun PakatSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<ImageVector?> = emptyList(),
) {
    require(options.size in 2..5) { "segmented control takes 2–5 options" }
    val tokens = MaterialTheme.pakatTokens
    val haptics = LocalPakatHaptics.current
    val reduced = LocalPakatReducedMotion.current
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val segmentWidth = maxWidth / options.size
        val indicatorIndex = if (isRtl) options.size - 1 - selectedIndex else selectedIndex
        val indicatorOffset by animateDpAsState(
            targetValue = segmentWidth * indicatorIndex,
            animationSpec = PakatMotion.springStandard(reduced),
            label = "pakatSegmentedIndicator",
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(squircle(PakatShapeTokens.segmentedTrack))
                    .background(tokens.surfaceSubtle),
            ) {
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(segmentWidth)
                        .height(36.dp)
                        .padding(3.dp)
                        .shadow(
                            elevation = if (tokens.isDark) 0.dp else 2.dp,
                            shape = squircle(PakatShapeTokens.segmentedIndicator),
                        )
                        .clip(squircle(PakatShapeTokens.segmentedIndicator))
                        .background(if (tokens.isDark) tokens.surfaceRaised else tokens.surface),
                )
            }
            Row(modifier = Modifier.fillMaxWidth().selectableGroup()) {
                options.forEachIndexed { index, label ->
                    val selected = index == selectedIndex
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .selectable(
                                selected = selected,
                                role = Role.RadioButton,
                            ) {
                                if (!selected) haptics.tick()
                                onSelected(index)
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        val icon = icons.getOrNull(index)
                        if (icon != null) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) tokens.textPrimary else tokens.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) tokens.textPrimary else tokens.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Slider — §3.9: 4dp track (brand active / border.subtle rest), 24dp
 * thumb (surface, 1dp ring, e2 light; scale 1.15 pressed with
 * M.spring.snappy), step dots in border.strong, value bubble above
 * the thumb while dragging, H.tick per step crossing. RTL anchors
 * value 0 at the leading edge (§10.3) — the Material slider's own
 * mirroring plus start-aligned track drawing provide it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PakatSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
    valueLabel: (Float) -> String = { it.toInt().toString() },
) {
    val tokens = MaterialTheme.pakatTokens
    val haptics = LocalPakatHaptics.current
    val reduced = LocalPakatReducedMotion.current
    val interactionSource = remember { MutableInteractionSource() }
    val isDragged by interactionSource.collectIsDraggedAsState()
    val isPressed by interactionSource.collectIsPressedAsState()
    val thumbScale by animateFloatAsState(
        targetValue = if (isPressed || isDragged) 1.15f else 1f,
        animationSpec = PakatMotion.springSnappy(reduced),
        label = "pakatSliderThumb",
    )
    var lastStep by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(value) {
        if (steps > 0) {
            val step = ((value - valueRange.start) /
                (valueRange.endInclusive - valueRange.start) * steps).toInt()
            if (lastStep != null && step != lastStep) haptics.tick()
            lastStep = step
        }
    }
    Slider(
        value = value,
        onValueChange = onValueChange,
        valueRange = valueRange,
        steps = steps,
        enabled = enabled,
        interactionSource = interactionSource,
        modifier = modifier,
        thumb = {
            Box(contentAlignment = Alignment.TopCenter) {
                if (isDragged) {
                    Box(
                        modifier = Modifier
                            .offset(y = (-34).dp)
                            .clip(CircleShape)
                            .background(tokens.surfaceRaised)
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = BidiUtils.isolateLtr(valueLabel(value)),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textPrimary,
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = thumbScale
                            scaleY = thumbScale
                        }
                        .shadow(
                            elevation = if (tokens.isDark) 0.dp else 2.dp,
                            shape = CircleShape,
                        )
                        .clip(CircleShape)
                        .background(tokens.surface)
                        .border(1.dp, tokens.borderSubtle, CircleShape),
                )
            }
        },
        track = { sliderState ->
            val fraction = if (valueRange.endInclusive == valueRange.start) {
                0f
            } else {
                ((sliderState.value - valueRange.start) /
                    (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(tokens.borderSubtle),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.brandPrimary)
                        .align(Alignment.CenterStart),
                )
                if (steps > 0) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isRtlTrack = LocalLayoutDirection.current == LayoutDirection.Rtl
                        for (i in 1 until steps + 1) {
                            val f = i.toFloat() / (steps + 1)
                            val x = maxWidth * if (isRtlTrack) 1f - f else f
                            Box(
                                modifier = Modifier
                                    .offset(x = x - 1.dp)
                                    .size(2.dp)
                                    .clip(CircleShape)
                                    .background(tokens.borderStrong),
                            )
                        }
                    }
                }
            }
        },
    )
}

/** Sheet detents — §3.11. (Platform sheet anchors approximate 45% / 60% / full.) */
enum class PakatSheetDetent { Half, Standard, Full }

/**
 * Bottom sheet — §3.11: surfaceRaised fill, squircle top corners 24,
 * grab handle (32 × 4, text.disabled, 12dp from top), centered
 * Title.Small 16dp below the handle, content padded 20dp and centred
 * at the 640dp Tier width. Choice sheets open at Half, form sheets
 * at Full.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PakatSheet(
    onDismissRequest: () -> Unit,
    title: String,
    modifier: Modifier = Modifier,
    detent: PakatSheetDetent = PakatSheetDetent.Half,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = MaterialTheme.pakatTokens
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = detent != PakatSheetDetent.Half,
    )
    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        shape = PakatSquircleShapes.sheetTop,
        containerColor = tokens.surfaceRaised,
        dragHandle = null,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(tokens.textDisabled),
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = tokens.textPrimary,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(16.dp))
                content()
            }
        }
    }
}

/**
 * Select sheet — §3.5: a select control never opens a dropdown; it
 * opens this sheet, the current option carrying a 20dp check-circle
 * in brand.primaryText.
 */
@Composable
fun PakatSelectSheet(
    title: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val tokens = MaterialTheme.pakatTokens
    PakatSheet(onDismissRequest = onDismissRequest, title = title) {
        options.forEachIndexed { index, option ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .selectable(selected = index == selectedIndex, role = Role.RadioButton) {
                        onSelect(index)
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = option,
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.textPrimary,
                    modifier = Modifier.weight(1f),
                )
                if (index == selectedIndex) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = tokens.brandPrimaryText,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

/**
 * In-flow large title — §3.10 (Title.Large). Screens place it at the
 * top of the scrolling content; the compact bar below crossfades in
 * once the scroll offset passes 96dp.
 */
@Composable
fun PakatLargeTitle(
    title: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineLarge,
        color = MaterialTheme.pakatTokens.textPrimary,
        modifier = modifier.padding(top = 24.dp, bottom = 16.dp),
    )
}

/**
 * Collapse fraction for the §3.10 large-title header: 0 at the list
 * top, 1 once scrolled past [collapseRangePx] (96dp by spec §7.3 —
 * the title translates at 0.5× scroll and fades across that range).
 */
@Composable
fun LazyListState.headerCollapseFraction(collapseRangePx: Float): Float =
    if (firstVisibleItemIndex > 0) {
        1f
    } else {
        (firstVisibleItemScrollOffset / collapseRangePx).coerceIn(0f, 1f)
    }

/**
 * Compact bar — §3.10: 56dp, centered Row.Title, optional 44dp back
 * icon button (icon only, never a label) and trailing action. Its
 * container crossfades from transparent to solid canvas with
 * [collapseFraction]; the title follows the same crossfade.
 */
@Composable
fun PakatCompactBar(
    title: String,
    collapseFraction: Float,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    trailingAction: @Composable (() -> Unit)? = null,
) {
    val tokens = MaterialTheme.pakatTokens
    val density = LocalDensity.current
    val fraction = collapseFraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .background(tokens.canvas.copy(alpha = fraction)),
        contentAlignment = Alignment.Center,
    ) {
        if (onBack != null) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(44.dp)
                    .alpha(fraction),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = null,
                    tint = tokens.textPrimary,
                )
            }
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = tokens.textPrimary,
            modifier = Modifier.alpha(fraction),
        )
        if (trailingAction != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .alpha(fraction),
            ) { trailingAction() }
        }
        // density read keeps the helper honest for future inset work.
        check(density.density > 0f)
    }
}
