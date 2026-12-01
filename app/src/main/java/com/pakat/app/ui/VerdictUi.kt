package com.pakat.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.pakat.app.R
import com.pakat.core.designsystem.theme.PakatCategory
import com.pakat.core.designsystem.theme.categoryColors
import com.pakat.core.domain.model.MessageCategory

/** Category token triplet from the v2 palette (§2.2). */
@Composable
fun verdictCategoryTokens(category: MessageCategory?): PakatCategory = when (category) {
    MessageCategory.PERSONAL -> MaterialTheme.categoryColors.personal
    MessageCategory.BANKING_OTP, MessageCategory.SERVICE ->
        MaterialTheme.categoryColors.transactions
    MessageCategory.PROMOTION -> MaterialTheme.categoryColors.promotions
    MessageCategory.SCAM, MessageCategory.PHISHING ->
        MaterialTheme.categoryColors.junk
    else -> MaterialTheme.categoryColors.unknown
}

/** Category Fill colour (§2.2) — dots and icon tints only. */
@Composable
fun verdictCategoryColor(category: MessageCategory?): Color =
    verdictCategoryTokens(category).fill

/** String resource for a verdict category label, or null for no label. */
fun categoryLabelRes(category: MessageCategory?): Int? = when (category) {
    MessageCategory.PROMOTION -> R.string.cat_promotion
    MessageCategory.SCAM -> R.string.cat_scam
    MessageCategory.PHISHING -> R.string.cat_phishing
    MessageCategory.BANKING_OTP -> R.string.cat_banking
    MessageCategory.SERVICE -> R.string.cat_service
    else -> null
}

/**
 * String resource for a reason code (§8.6). Unknown codes return null
 * and the UI shows the raw code — the why-page only ever renders
 * evidence that actually fired, never invented explanations.
 */
fun reasonCodeRes(code: String): Int? = when (code) {
    "SHORT_URL_DETECTED" -> R.string.reason_SHORT_URL_DETECTED
    "KNOWN_PHISHING_DOMAIN" -> R.string.reason_KNOWN_PHISHING_DOMAIN
    "PROMOTIONAL_OPT_OUT_MARKER" -> R.string.reason_PROMOTIONAL_OPT_OUT_MARKER
    "BULK_SENDER_PATTERN" -> R.string.reason_BULK_SENDER_PATTERN
    "REPEATED_SENDER_BURST" -> R.string.reason_REPEATED_SENDER_BURST
    "PRIZE_OR_URGENT_MONEY_LANGUAGE" -> R.string.reason_PRIZE_OR_URGENT_MONEY_LANGUAGE
    "SENDER_REPUTATION_HIGH_RISK" -> R.string.reason_SENDER_REPUTATION_HIGH_RISK
    "SUSPICIOUS_USSD_ACTION" -> R.string.reason_SUSPICIOUS_USSD_ACTION
    "SUSPICIOUS_CALL_REQUEST" -> R.string.reason_SUSPICIOUS_CALL_REQUEST
    "OTP_SHARING_REQUEST" -> R.string.reason_OTP_SHARING_REQUEST
    "SENDER_ID_CONTENT_MISMATCH" -> R.string.reason_SENDER_ID_CONTENT_MISMATCH
    "MODEL_HIGH_SPAM_PROBABILITY" -> R.string.reason_MODEL_HIGH_SPAM_PROBABILITY
    "MODEL_PREDICTED_CATEGORY" -> R.string.reason_MODEL_PREDICTED_CATEGORY
    "PROMOTIONAL_OFFER" -> R.string.reason_PROMOTIONAL_OFFER
    else -> null
}
