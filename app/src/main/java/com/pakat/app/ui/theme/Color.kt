package com.pakat.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * PAKAT design tokens — TextSentry-style override spec §3.
 * Brand blue + semantic category colors; pastel canvas in light,
 * deep navy/charcoal canvas in dark (designed, not inverted).
 */

// Brand (§3.1)
val BrandPrimary = Color(0xFF1687F8)
val BrandPrimaryPressed = Color(0xFF0873E2)
val BrandPrimarySoft = Color(0xFFE8F3FF)
val BrandOnPrimary = Color(0xFFFFFFFF)

// Light tokens (§3.1)
val CanvasLight = Color(0xFFF7F7FB)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceSubtleLight = Color(0xFFF2F3F8)
val TextPrimaryLight = Color(0xFF20212A)
val TextSecondaryLight = Color(0xFF777985)
val BorderSubtleLight = Color(0xFFE9EAF0)

// Dark tokens (§3.4)
val CanvasDark = Color(0xFF12141C)
val SurfaceDark = Color(0xFF1B1E28)
val SurfaceSubtleDark = Color(0xFF232633)
val TextPrimaryDark = Color(0xFFECEEF4)
val TextSecondaryDark = Color(0xFF9BA1B0)
val BorderSubtleDark = Color(0xFF2C303E)
val BrandPrimaryDark = Color(0xFF4DA3FF)
val BrandPrimarySoftDark = Color(0xFF16324F)

// Message category colors (§3.2) — small indicators/chips/tints only.
val CategoryPersonal = Color(0xFF25A875)
val CategoryTransactions = Color(0xFF8063D8)
val CategoryPromotions = Color(0xFFE59A20)
val CategoryJunk = Color(0xFFE35D63)
val CategoryUnknown = Color(0xFF788397)

// Dark variants, lightened for contrast on the navy canvas.
val CategoryPersonalDark = Color(0xFF3FBF8C)
val CategoryTransactionsDark = Color(0xFFA58AE8)
val CategoryPromotionsDark = Color(0xFFF0B04A)
val CategoryJunkDark = Color(0xFFF0858A)
val CategoryUnknownDark = Color(0xFF9AA7BC)

// Pastel gradient stops (§3.3) — canvas/intro/AI areas only.
val PastelPink = Color(0xFFF8DDE5)
val PastelLilac = Color(0xFFE9DDF7)
val PastelBlue = Color(0xFFDDE9FF)
