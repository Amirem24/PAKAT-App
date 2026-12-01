package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatButton
import com.pakat.core.designsystem.components.PakatButtonSize
import com.pakat.core.designsystem.components.PakatButtonVariant
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatChip
import com.pakat.core.designsystem.components.PakatIconTile
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatProgressRing
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.components.PakatTextField
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.categoryColors
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.domain.block.BlockOutcome
import com.pakat.core.domain.block.SystemBlockService
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import com.pakat.core.domain.model.SpecCategory
import com.pakat.core.domain.model.toSpecCategory
import com.pakat.core.domain.repository.PersonalProfileRepository
import kotlinx.coroutines.launch

/** One tappable preset: fills the form, never auto-runs (§5.3). */
private data class Sample(
    val labelRes: Int,
    val sender: String,
    val body: String,
)

private val SAMPLES = listOf(
    Sample(
        labelRes = R.string.test_sample_otp,
        sender = "9830008525",
        body = "بانک ملت\nرمز پویا: 482916\nاعتبار تا ۲ دقیقه. این رمز را با هیچ‌کس به اشتراک نگذارید.",
    ),
    Sample(
        labelRes = R.string.test_sample_bank,
        sender = "9830008525",
        body = "بانک ملت\nواریز مبلغ ۵,۰۰۰,۰۰۰ ریال به حساب شما انجام شد.\nمانده: ۱۲,۴۵۰,۰۰۰ ریال",
    ),
    Sample(
        labelRes = R.string.test_sample_promo,
        sender = "982000777",
        body = "فروش ویژه پاییزه! تا ۷۰٪ تخفیف فقط تا امشب. خرید: shop.example.ir/sale",
    ),
    Sample(
        labelRes = R.string.test_sample_scam,
        sender = "+989350001122",
        body = "تبریک! شما برنده جایزه ۵۰۰ میلیون تومانی شدید. برای دریافت، همین حالا وارد شوید و اطلاعات کارت بانکی خود را ثبت کنید: prize.example.xyz",
    ),
)

/** One past test, kept for this session only (§5.3 history). */
private data class TestRecord(
    val sender: String,
    val body: String,
    val verdict: MessageVerdict,
    val atMillis: Long,
)

/**
 * Test Message (UI Override v2 §5.3, Tier A): a sandbox over the
 * REAL analysis pipeline — the same computeVerdict an incoming SMS
 * goes through; nothing is stored or sent. The result card shows
 * the category tile, up to three why-rows (the evidence that
 * actually fired) and the two honest actions: Block sender (the
 * §7.5 path, this tap is the confirmation) and Not junk (trains
 * the personal profile on this text via recordFeedback; protected
 * transactional samples are excluded, as everywhere). History is
 * the last five tests of this session.
 */
@Composable
fun TestMessageScreen(
    messageAnalysisRepository:
        com.pakat.core.data.aicore.MessageAnalysisRepository,
    systemBlockService: SystemBlockService,
    personalProfileRepository: PersonalProfileRepository,
) {
    val scope = rememberCoroutineScope()
    val context = androidx.compose.ui.platform.LocalContext.current
    val tokens = MaterialTheme.pakatTokens
    var sender by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var analyzing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<MessageVerdict?>(null) }
    var actionNote by remember { mutableStateOf<String?>(null) }
    var history by remember { mutableStateOf<List<TestRecord>>(emptyList()) }

    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(
            title = stringResource(R.string.test_title),
            subtitle = stringResource(R.string.test_explainer),
        )

        // --- Form card (§5.3).
        Spacer(Modifier.height(20.dp))
        PakatSurfaceCard {
            PakatTextField(
                value = sender,
                onValueChange = { sender = it },
                label = stringResource(R.string.test_sender_label),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            PakatTextField(
                value = body,
                onValueChange = { body = it },
                label = stringResource(R.string.test_body_label),
                singleLine = false,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row {
                SAMPLES.forEach { sample ->
                    PakatChip(
                        label = stringResource(sample.labelRes),
                        selected = false,
                        onClick = {
                            sender = sample.sender
                            body = sample.body
                            result = null
                            actionNote = null
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            if (analyzing) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    contentAlignment = Alignment.Center,
                ) { PakatProgressRing() }
            } else {
                PakatButton(
                    text = stringResource(R.string.test_analyze),
                    enabled = body.isNotBlank(),
                    onClick = {
                        analyzing = true
                        actionNote = null
                        val s = sender.trim()
                        val b = body
                        scope.launch {
                            val verdict =
                                messageAnalysisRepository.computeVerdict(
                                    sender = s,
                                    body = b,
                                    nowMillis = System.currentTimeMillis(),
                                )
                            result = verdict
                            history = (
                                listOf(
                                    TestRecord(
                                        sender = s,
                                        body = b,
                                        verdict = verdict,
                                        atMillis = System.currentTimeMillis(),
                                    ),
                                ) + history
                                ).take(5)
                            analyzing = false
                        }
                    },
                    variant = PakatButtonVariant.Filled,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // --- Result card (§5.3).
        result?.let { verdict ->
            Spacer(Modifier.height(20.dp))
            PakatSectionTitle(
                text = stringResource(R.string.test_result_title),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            PakatSurfaceCard {
                val colors = MaterialTheme.categoryColors
                val specCategory = verdict.category.toSpecCategory()
                val triplet = when (specCategory) {
                    SpecCategory.PERSONAL -> colors.personal
                    SpecCategory.TRANSACTIONS -> colors.transactions
                    SpecCategory.PROMOTIONS -> colors.promotions
                    SpecCategory.JUNK -> colors.junk
                    SpecCategory.UNKNOWN -> colors.unknown
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PakatIconTile(
                        icon = when (specCategory) {
                            SpecCategory.PERSONAL -> Icons.Filled.Person
                            SpecCategory.TRANSACTIONS -> Icons.Filled.Receipt
                            SpecCategory.PROMOTIONS -> Icons.Filled.LocalOffer
                            SpecCategory.JUNK -> Icons.Filled.Warning
                            SpecCategory.UNKNOWN -> Icons.Filled.HelpOutline
                        },
                        containerColor = triplet.tint,
                        contentColor = triplet.text,
                        large = true,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(
                            categoryLabelRes(verdict.category)
                                ?: when (verdict.category) {
                                    MessageCategory.PERSONAL ->
                                        R.string.cat_personal
                                    else -> R.string.cat_unknown
                                },
                        ),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
                when {
                    verdict.protectedTransactional -> Text(
                        text = stringResource(R.string.why_protected_note),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    verdict.hasWarning -> Text(
                        text = stringResource(R.string.test_result_warning),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.junk.text,
                    )
                    else -> Text(
                        text = stringResource(R.string.test_result_normal),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                if (verdict.reasonCodes.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.test_result_reasons),
                        style = MaterialTheme.typography.titleSmall,
                    )
                    verdict.reasonCodes.take(3).forEach { code ->
                        Text(
                            text = "• " + (
                                reasonCodeRes(code)?.let {
                                    stringResource(it)
                                } ?: code
                                ),
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
                // Actions (§5.3): Block sender / Not junk.
                Spacer(Modifier.height(16.dp))
                Row {
                    if (sender.isNotBlank()) {
                        PakatButton(
                            text = stringResource(R.string.test_block_sender),
                            onClick = {
                                val target = sender.trim()
                                scope.launch {
                                    val outcome = systemBlockService.block(
                                        target,
                                        reason = null,
                                        userConfirmed = true,
                                    )
                                    actionNote = context.getString(
                                        when (outcome) {
                                            BlockOutcome.Applied,
                                            BlockOutcome.AlreadyBlocked ->
                                                R.string.test_blocked_done
                                            else -> R.string.test_block_failed
                                        },
                                    )
                                }
                            },
                            variant = PakatButtonVariant.Neutral,
                            size = PakatButtonSize.Standard,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (!verdict.protectedTransactional &&
                        (verdict.hasWarning ||
                            verdict.category == MessageCategory.PROMOTION)
                    ) {
                        PakatButton(
                            text = stringResource(R.string.test_not_junk),
                            onClick = {
                                val s = sender.trim()
                                val b = body
                                scope.launch {
                                    personalProfileRepository.recordFeedback(
                                        sender = s,
                                        body = b,
                                        isSpam = false,
                                    )
                                    actionNote = context.getString(
                                        R.string.test_notjunk_done,
                                    )
                                }
                            },
                            variant = PakatButtonVariant.Tinted,
                            size = PakatButtonSize.Standard,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                actionNote?.let { note ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = note,
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.test_result_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = tokens.textSecondary,
                )
            }
        }

        // --- History (§5.3): the last five tests of this session.
        if (history.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PakatSectionTitle(
                    text = stringResource(R.string.test_history),
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { history = emptyList() }) {
                    Text(stringResource(R.string.test_clear_history))
                }
            }
            PakatSurfaceCard(
                contentPadding = androidx.compose.foundation.layout
                    .PaddingValues(8.dp),
            ) {
                history.forEachIndexed { index, record ->
                    if (index > 0) {
                        com.pakat.core.designsystem.components
                            .PakatRowDivider()
                    }
                    val colors = MaterialTheme.categoryColors
                    val triplet = when (
                        record.verdict.category.toSpecCategory()
                    ) {
                        SpecCategory.PERSONAL -> colors.personal
                        SpecCategory.TRANSACTIONS -> colors.transactions
                        SpecCategory.PROMOTIONS -> colors.promotions
                        SpecCategory.JUNK -> colors.junk
                        SpecCategory.UNKNOWN -> colors.unknown
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                sender = record.sender
                                body = record.body
                                result = record.verdict
                                actionNote = null
                            }
                            .padding(horizontal = 8.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(triplet.fill),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = record.body.lineSequence()
                                    .firstOrNull().orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(
                                    categoryLabelRes(record.verdict.category)
                                        ?: when (record.verdict.category) {
                                            MessageCategory.PERSONAL ->
                                                R.string.cat_personal
                                            else -> R.string.cat_unknown
                                        },
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = triplet.text,
                            )
                        }
                        Text(
                            text = PakatDates.time(record.atMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.textSecondary,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
