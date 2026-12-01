package com.pakat.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * PAKAT theme — TextSentry-style override spec §3/§9.
 * All design tokens live here and in Color.kt; screens consume
 * MaterialTheme roles plus the category-color extension below and
 * never hard-code hex values.
 */

val LightColorScheme = lightColorScheme(
    primary = BrandPrimary,
    onPrimary = BrandOnPrimary,
    primaryContainer = BrandPrimarySoft,
    onPrimaryContainer = Color(0xFF0B3D75),
    secondary = Color(0xFF5A6B7F),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = BrandPrimarySoft,
    onSecondaryContainer = Color(0xFF0B3D75),
    tertiary = CategoryTransactions,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEFE9FB),
    onTertiaryContainer = Color(0xFF2E1A5E),
    background = CanvasLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = TextSecondaryLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = Color(0xFFFBFBFD),
    surfaceContainer = SurfaceSubtleLight,
    surfaceContainerHigh = Color(0xFFECEEF3),
    surfaceContainerHighest = Color(0xFFE6E8EF),
    outline = BorderSubtleLight,
    outlineVariant = BorderSubtleLight,
    error = Color(0xFFD64550),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF7A1F24),
)

val DarkColorScheme = darkColorScheme(
    primary = BrandPrimaryDark,
    onPrimary = Color(0xFF0A2A4A),
    primaryContainer = BrandPrimarySoftDark,
    onPrimaryContainer = Color(0xFFCFE6FF),
    secondary = Color(0xFF9FB2C8),
    onSecondary = Color(0xFF16222E),
    secondaryContainer = BrandPrimarySoftDark,
    onSecondaryContainer = Color(0xFFCFE6FF),
    tertiary = CategoryTransactionsDark,
    onTertiary = Color(0xFF241543),
    tertiaryContainer = Color(0xFF322357),
    onTertiaryContainer = Color(0xFFE4DBFC),
    background = CanvasDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceSubtleDark,
    onSurfaceVariant = TextSecondaryDark,
    surfaceContainerLowest = Color(0xFF0E1017),
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceSubtleDark,
    surfaceContainerHigh = Color(0xFF282C3B),
    surfaceContainerHighest = Color(0xFF303545),
    outline = BorderSubtleDark,
    outlineVariant = BorderSubtleDark,
    error = Color(0xFFF0858A),
    onError = Color(0xFF4A0E12),
    errorContainer = Color(0xFF3A1D20),
    onErrorContainer = Color(0xFFF6C6C9),
)

/** Shapes — override §3.6: cards 20–24, inputs/rows 14–18, buttons 16. */
val PakatShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Semantic message-category colors (§3.2), theme-aware. */
data class PakatCategoryColors(
    val personal: Color,
    val transactions: Color,
    val promotions: Color,
    val junk: Color,
    val unknown: Color,
)

val LightCategoryColors = PakatCategoryColors(
    personal = CategoryPersonal,
    transactions = CategoryTransactions,
    promotions = CategoryPromotions,
    junk = CategoryJunk,
    unknown = CategoryUnknown,
)

val DarkCategoryColors = PakatCategoryColors(
    personal = CategoryPersonalDark,
    transactions = CategoryTransactionsDark,
    promotions = CategoryPromotionsDark,
    junk = CategoryJunkDark,
    unknown = CategoryUnknownDark,
)

val LocalPakatCategoryColors = staticCompositionLocalOf { LightCategoryColors }

/** The pastel canvas gradient (§3.3); dark theme gets a subtle navy glow. */
val LocalPakatCanvasBrush = staticCompositionLocalOf {
    Brush.linearGradient(listOf(PastelPink, PastelLilac, PastelBlue))
}

val MaterialTheme.categoryColors: PakatCategoryColors
    @Composable
    @ReadOnlyComposable
    get() = LocalPakatCategoryColors.current

val MaterialTheme.canvasBrush: Brush
    @Composable
    @ReadOnlyComposable
    get() = LocalPakatCanvasBrush.current

@Composable
fun PAKATTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val categoryColors = if (darkTheme) DarkCategoryColors else LightCategoryColors
    val canvasBrush = if (darkTheme) {
        Brush.linearGradient(listOf(Color(0xFF171A26), Color(0xFF141824), Color(0xFF12161F)))
    } else {
        Brush.linearGradient(listOf(PastelPink, PastelLilac, PastelBlue))
    }
    CompositionLocalProvider(
        LocalPakatCategoryColors provides categoryColors,
        LocalPakatCanvasBrush provides canvasBrush,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = PakatShapes,
            content = content,
        )
    }
}
