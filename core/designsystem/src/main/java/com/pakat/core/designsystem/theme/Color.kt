package com.pakat.core.designsystem.theme

import androidx.compose.ui.graphics.Color

/**
 * PAKAT design tokens — UI Override v2 §2.1–§2.4.
 * All values are normative (v2 §1.1: "≈" is banned). No hex value may
 * appear outside the theme module. Dynamic Color is disabled (§2.1):
 * this file is the single source of truth for light and dark.
 */

// Brand (§2.1) — same in both themes.
val BrandPrimary = Color(0xFF0873E2)
val BrandPrimaryPressed = Color(0xFF0762C4)
val BrandOnPrimary = Color(0xFFFFFFFF)
val BrandPrimarySoftLight = Color(0xFFE8F3FF)
val BrandPrimarySoftDark = Color(0xFF14304F)
val BrandPrimaryTextLight = Color(0xFF0A5CB8)
val BrandPrimaryTextDark = Color(0xFF6DB4FF)

// Light neutrals (§2.1)
val CanvasLight = Color(0xFFF7F7FB)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceRaisedLight = Color(0xFFFFFFFF)
val SurfaceSubtleLight = Color(0xFFF2F3F8)
val TextPrimaryLight = Color(0xFF20212A)
val TextSecondaryLight = Color(0xFF6B6D79)
val TextDisabledLight = Color(0xFFA4A6B3)
val BorderSubtleLight = Color(0xFFE9EAF0)
val BorderStrongLight = Color(0xFF8E90A0)

// Dark neutrals (§2.1)
val CanvasDark = Color(0xFF0F1117)
val SurfaceDark = Color(0xFF1A1C25)
val SurfaceRaisedDark = Color(0xFF22252F)
val SurfaceSubtleDark = Color(0xFF262A35)
val TextPrimaryDark = Color(0xFFF2F3F8)
val TextSecondaryDark = Color(0xFFA3A6B5)
val TextDisabledDark = Color(0xFF5E6172)
val BorderSubtleDark = Color(0xFF2E3140)
val BorderStrongDark = Color(0xFF6C7084)

// Danger + scrim (§2.1). Red is reserved for destructive actions and
// errors only (§2.3) — never for category or rule semantics.
val DangerFill = Color(0xFFD32F3A)
val DangerTextLight = Color(0xFFB42631)
val DangerTextDark = Color(0xFFFF8087)
val ScrimLight = Color(0xFF000000).copy(alpha = 0.32f)
val ScrimDark = Color(0xFF000000).copy(alpha = 0.56f)

// Message category tokens (§2.2) — Fill / Text / Tint triplets.
// Light tints are exact spec values.
val CategoryPersonalFillLight = Color(0xFF25A875)
val CategoryPersonalTextLight = Color(0xFF0F7A54)
val CategoryPersonalTintLight = Color(0xFFE6F6EF)

val CategoryTransactionsFillLight = Color(0xFF8063D8)
val CategoryTransactionsTextLight = Color(0xFF6A4DC9)
val CategoryTransactionsTintLight = Color(0xFFEFEAFB)

val CategoryPromotionsFillLight = Color(0xFFCF7D00)
val CategoryPromotionsTextLight = Color(0xFF9A5B00)
val CategoryPromotionsTintLight = Color(0xFFFFF3DC)

val CategoryJunkFillLight = Color(0xFFE35D63)
val CategoryJunkTextLight = Color(0xFFB42631)
val CategoryJunkTintLight = Color(0xFFFDECEE)

val CategoryUnknownFillLight = Color(0xFF788397)
val CategoryUnknownTextLight = Color(0xFF566174)
val CategoryUnknownTintLight = Color(0xFFEEF0F4)

// Dark category fills / texts (§2.2). Dark tint is NOT a hex: it is the
// fill at 16% alpha over `surface`, composited at draw time — the
// triplet stores it as the translucent fill so any surface it is drawn
// on produces exactly that composite.
val CategoryPersonalFillDark = Color(0xFF34C58C)
val CategoryPersonalTextDark = Color(0xFF5FD9A6)

val CategoryTransactionsFillDark = Color(0xFF9B83F0)
val CategoryTransactionsTextDark = Color(0xFFB7A5FF)

val CategoryPromotionsFillDark = Color(0xFFF0A83A)
val CategoryPromotionsTextDark = Color(0xFFF5C06B)

val CategoryJunkFillDark = Color(0xFFF2757B)
val CategoryJunkTextDark = Color(0xFFFF9096)

val CategoryUnknownFillDark = Color(0xFF8B97AD)
val CategoryUnknownTextDark = Color(0xFFA9B3C6)

/** Alpha at which a dark category fill is composited over surface to form its tint (§2.2). */
const val CategoryTintDarkAlpha = 0.16f

// Canvas gradient stops (§2.4) — canvas layer only, never on cards,
// rows, chips, buttons, bubbles or bars.
val GradientPink = Color(0xFFF8DDE5)
val GradientLilac = Color(0xFFE9DDF7)
val GradientBlue = Color(0xFFDDE9FF)
val GradientGlowDark = Color(0xFF2A3A6E)
