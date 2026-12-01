package com.pakat.core.designsystem.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.pakat.core.designsystem.LocalPakatHaptics
import com.pakat.core.designsystem.rememberPakatHaptics

/**
 * PAKAT theme — UI Override v2 §2.
 * All design tokens live here and in Color.kt; screens consume
 * MaterialTheme roles plus the v2 token set below ([PakatTokens]) and
 * never hard-code hex values. Dynamic Color is never called (§2.1).
 */

/** One message category as a Fill / Text / Tint triplet (§2.2). */
data class PakatCategory(
    val fill: Color,
    val text: Color,
    val tint: Color,
)

/** Semantic message-category tokens (§2.2), theme-aware. */
data class PakatCategoryColors(
    val personal: PakatCategory,
    val transactions: PakatCategory,
    val promotions: PakatCategory,
    val junk: PakatCategory,
    val unknown: PakatCategory,
)

/** A filter-state's tile background + content (icon/label) colors (§2.3). */
data class PakatStateColors(
    val tile: Color,
    val content: Color,
)

/** Filter-state semantics (§2.3) — icon + label, never color alone. */
data class PakatFilterStates(
    val active: PakatStateColors,
    val advisory: PakatStateColors,
    val protective: PakatStateColors,
    val disabled: PakatStateColors,
    val updating: PakatStateColors,
    val error: PakatStateColors,
)

/**
 * Rule semantics (§2.3): rule types do NOT reuse category colors.
 * Allow = primarySoft tile + primaryText icon; Block = surfaceSubtle
 * tile + text.primary icon (neutral). Red is destructive/error only.
 */
data class PakatRuleColors(
    val allowTile: Color,
    val allowIcon: Color,
    val blockTile: Color,
    val blockIcon: Color,
)

/** The full v2 token set for one theme (§2.1–§2.3). */
data class PakatTokens(
    val isDark: Boolean,
    val brandPrimary: Color,
    val brandPrimaryPressed: Color,
    val brandPrimarySoft: Color,
    val brandPrimaryText: Color,
    val brandOnPrimary: Color,
    val canvas: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val surfaceSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textDisabled: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val dangerFill: Color,
    val dangerText: Color,
    val scrim: Color,
    val categories: PakatCategoryColors,
    val filterStates: PakatFilterStates,
    val rules: PakatRuleColors,
)

val LightCategoryColors = PakatCategoryColors(
    personal = PakatCategory(
        CategoryPersonalFillLight, CategoryPersonalTextLight, CategoryPersonalTintLight,
    ),
    transactions = PakatCategory(
        CategoryTransactionsFillLight, CategoryTransactionsTextLight, CategoryTransactionsTintLight,
    ),
    promotions = PakatCategory(
        CategoryPromotionsFillLight, CategoryPromotionsTextLight, CategoryPromotionsTintLight,
    ),
    junk = PakatCategory(CategoryJunkFillLight, CategoryJunkTextLight, CategoryJunkTintLight),
    unknown = PakatCategory(
        CategoryUnknownFillLight, CategoryUnknownTextLight, CategoryUnknownTintLight,
    ),
)

val DarkCategoryColors = PakatCategoryColors(
    personal = PakatCategory(
        CategoryPersonalFillDark, CategoryPersonalTextDark,
        CategoryPersonalFillDark.copy(alpha = CategoryTintDarkAlpha),
    ),
    transactions = PakatCategory(
        CategoryTransactionsFillDark, CategoryTransactionsTextDark,
        CategoryTransactionsFillDark.copy(alpha = CategoryTintDarkAlpha),
    ),
    promotions = PakatCategory(
        CategoryPromotionsFillDark, CategoryPromotionsTextDark,
        CategoryPromotionsFillDark.copy(alpha = CategoryTintDarkAlpha),
    ),
    junk = PakatCategory(
        CategoryJunkFillDark, CategoryJunkTextDark,
        CategoryJunkFillDark.copy(alpha = CategoryTintDarkAlpha),
    ),
    unknown = PakatCategory(
        CategoryUnknownFillDark, CategoryUnknownTextDark,
        CategoryUnknownFillDark.copy(alpha = CategoryTintDarkAlpha),
    ),
)

val LightTokens = PakatTokens(
    isDark = false,
    brandPrimary = BrandPrimary,
    brandPrimaryPressed = BrandPrimaryPressed,
    brandPrimarySoft = BrandPrimarySoftLight,
    brandPrimaryText = BrandPrimaryTextLight,
    brandOnPrimary = BrandOnPrimary,
    canvas = CanvasLight,
    surface = SurfaceLight,
    surfaceRaised = SurfaceRaisedLight,
    surfaceSubtle = SurfaceSubtleLight,
    textPrimary = TextPrimaryLight,
    textSecondary = TextSecondaryLight,
    textDisabled = TextDisabledLight,
    borderSubtle = BorderSubtleLight,
    borderStrong = BorderStrongLight,
    dangerFill = DangerFill,
    dangerText = DangerTextLight,
    scrim = ScrimLight,
    categories = LightCategoryColors,
    filterStates = PakatFilterStates(
        active = PakatStateColors(BrandPrimarySoftLight, BrandPrimaryTextLight),
        advisory = PakatStateColors(BrandPrimarySoftLight, BrandPrimaryTextLight),
        protective = PakatStateColors(BrandPrimary, BrandOnPrimary),
        disabled = PakatStateColors(SurfaceSubtleLight, TextSecondaryLight),
        updating = PakatStateColors(BrandPrimarySoftLight, BrandPrimaryTextLight),
        error = PakatStateColors(CategoryJunkTintLight, DangerTextLight),
    ),
    rules = PakatRuleColors(
        allowTile = BrandPrimarySoftLight,
        allowIcon = BrandPrimaryTextLight,
        blockTile = SurfaceSubtleLight,
        blockIcon = TextPrimaryLight,
    ),
)

val DarkTokens = PakatTokens(
    isDark = true,
    brandPrimary = BrandPrimary,
    brandPrimaryPressed = BrandPrimaryPressed,
    brandPrimarySoft = BrandPrimarySoftDark,
    brandPrimaryText = BrandPrimaryTextDark,
    brandOnPrimary = BrandOnPrimary,
    canvas = CanvasDark,
    surface = SurfaceDark,
    surfaceRaised = SurfaceRaisedDark,
    surfaceSubtle = SurfaceSubtleDark,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    textDisabled = TextDisabledDark,
    borderSubtle = BorderSubtleDark,
    borderStrong = BorderStrongDark,
    dangerFill = DangerFill,
    dangerText = DangerTextDark,
    scrim = ScrimDark,
    categories = DarkCategoryColors,
    filterStates = PakatFilterStates(
        active = PakatStateColors(BrandPrimarySoftDark, BrandPrimaryTextDark),
        advisory = PakatStateColors(BrandPrimarySoftDark, BrandPrimaryTextDark),
        protective = PakatStateColors(BrandPrimary, BrandOnPrimary),
        disabled = PakatStateColors(SurfaceSubtleDark, TextSecondaryDark),
        updating = PakatStateColors(BrandPrimarySoftDark, BrandPrimaryTextDark),
        error = PakatStateColors(
            CategoryJunkFillDark.copy(alpha = CategoryTintDarkAlpha), DangerTextDark,
        ),
    ),
    rules = PakatRuleColors(
        allowTile = BrandPrimarySoftDark,
        allowIcon = BrandPrimaryTextDark,
        blockTile = SurfaceSubtleDark,
        blockIcon = TextPrimaryDark,
    ),
)

val LightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = BrandOnPrimary,
    primaryContainer = BrandPrimarySoftLight,
    onPrimaryContainer = BrandPrimaryTextLight,
    secondary = BrandPrimaryTextLight,
    onSecondary = BrandOnPrimary,
    secondaryContainer = BrandPrimarySoftLight,
    onSecondaryContainer = BrandPrimaryTextLight,
    tertiary = CategoryTransactionsFillLight,
    onTertiary = BrandOnPrimary,
    tertiaryContainer = CategoryTransactionsTintLight,
    onTertiaryContainer = CategoryTransactionsTextLight,
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = CanvasLight,
    surfaceContainerLow = SurfaceLight,
    surfaceContainer = SurfaceSubtleLight,
    surfaceContainerHigh = SurfaceSubtleLight,
    surfaceContainerHighest = SurfaceSubtleLight,
    surfaceDim = SurfaceSubtleLight,
    surfaceBright = SurfaceLight,
    outline = BorderStrongLight,
    outlineVariant = BorderSubtleLight,
    scrim = ScrimLight,
    inverseSurface = TextPrimaryLight,
    inverseOnSurface = SurfaceLight,
    inversePrimary = BrandPrimarySoftDark,
    error = DangerTextLight,
    onError = BrandOnPrimary,
    errorContainer = CategoryJunkTintLight,
    onErrorContainer = DangerTextLight,
)

val DarkColorScheme = darkColorScheme(
    primary = BrandPrimary,
    onPrimary = BrandOnPrimary,
    primaryContainer = BrandPrimarySoftDark,
    onPrimaryContainer = BrandPrimaryTextDark,
    secondary = BrandPrimaryTextDark,
    onSecondary = CanvasDark,
    secondaryContainer = BrandPrimarySoftDark,
    onSecondaryContainer = BrandPrimaryTextDark,
    tertiary = CategoryTransactionsFillDark,
    onTertiary = CanvasDark,
    tertiaryContainer = CategoryTransactionsFillDark.copy(alpha = CategoryTintDarkAlpha),
    onTertiaryContainer = CategoryTransactionsTextDark,
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceSubtleDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = CanvasDark,
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceSubtleDark,
    surfaceContainerHigh = SurfaceSubtleDark,
    surfaceContainerHighest = SurfaceSubtleDark,
    surfaceDim = CanvasDark,
    surfaceBright = SurfaceRaisedDark,
    outline = BorderStrongDark,
    outlineVariant = BorderSubtleDark,
    scrim = ScrimDark,
    inverseSurface = TextPrimaryDark,
    inverseOnSurface = TextPrimaryLight,
    inversePrimary = BrandPrimarySoftLight,
    error = DangerTextDark,
    onError = CanvasDark,
    errorContainer = CategoryJunkFillDark.copy(alpha = CategoryTintDarkAlpha),
    onErrorContainer = DangerTextDark,
)

/**
 * Shapes — the exact §2.7 radius table (V2-2) on squircle corners
 * (smoothing 0.6, §9.3) since V2-3; the radii did not change.
 * Slots: extraSmall = icon tile, small = snackbar / segmented track,
 * medium = inputs / buttons / selectable rows, large = standard
 * cards, extraLarge = hero & form cards / sheet tops.
 */
val PakatShapes = Shapes(
    extraSmall = squircle(PakatShapeTokens.iconTile),
    small = squircle(PakatShapeTokens.snackbar),
    medium = squircle(PakatShapeTokens.input),
    large = squircle(PakatShapeTokens.standardCard),
    extraLarge = squircle(PakatShapeTokens.heroCard),
)

val LocalPakatTokens = staticCompositionLocalOf { LightTokens }

val LocalPakatCategoryColors = staticCompositionLocalOf { LightCategoryColors }

val MaterialTheme.pakatTokens: PakatTokens
    @Composable
    @ReadOnlyComposable
    get() = LocalPakatTokens.current

val MaterialTheme.categoryColors: PakatCategoryColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPakatCategoryColors.current

@Composable
fun PAKATTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    fontFamily: FontFamily = VazirmatnFamily,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val tokens = if (darkTheme) DarkTokens else LightTokens
    CompositionLocalProvider(
        LocalPakatTokens provides tokens,
        LocalPakatCategoryColors provides tokens.categories,
        LocalIndication provides PakatIndication,
        LocalPakatHaptics provides rememberPakatHaptics(),
        LocalPakatReducedMotion provides pakatReducedMotion(),
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = pakatTypography(fontFamily),
            shapes = PakatShapes,
            content = content,
        )
    }
}
