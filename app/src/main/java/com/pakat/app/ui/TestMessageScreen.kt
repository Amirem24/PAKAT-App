package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCategoryChip
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatPrimaryButton
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.categoryColors
import com.pakat.core.domain.model.MessageCategory
import com.pakat.core.domain.model.MessageVerdict
import kotlinx.coroutines.launch

/** One tappable sample: fills the form, never auto-runs. */
private data class Sample(
    val labelRes: Int,
    val category: MessageCategory,
    val sender: String,
    val body: String,
)

private val SAMPLES = listOf(
    Sample(
        labelRes = R.string.test_sample_otp,
        category = MessageCategory.BANKING_OTP,
        sender = "9830008525",
        body = "بانک ملت\nرمز پویا: 482916\nاعتبار تا ۲ دقیقه. این رمز را با هیچ‌کس به اشتراک نگذارید.",
    ),
    Sample(
        labelRes = R.string.test_sample_promo,
        category = MessageCategory.PROMOTION,
        sender = "982000777",
        body = "فروش ویژه پاییزه! تا ۷۰٪ تخفیف فقط تا امشب. خرید: shop.example.ir/sale",
    ),
    Sample(
        labelRes = R.string.test_sample_scam,
        category = MessageCategory.SCAM,
        sender = "+989350001122",
        body = "تبریک! شما برنده جایزه ۵۰۰ میلیون تومانی شدید. برای دریافت، همین حالا وارد شوید و اطلاعات کارت بانکی خود را ثبت کنید: prize.example.xyz",
    ),
)

/**
 * Test Message (override §6.4, UI-8): a sandbox over the REAL
 * analysis pipeline — the same computeVerdict an incoming SMS goes
 * through. The result shows the category and the evidence that
 * actually fired; the risk score itself is never dressed up as a
 * percentage or a guarantee.
 */
@Composable
fun TestMessageScreen(
    messageAnalysisRepository:
        com.pakat.core.data.aicore.MessageAnalysisRepository,
) {
    val scope = rememberCoroutineScope()
    var sender by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var analyzing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<MessageVerdict?>(null) }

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
        Spacer(Modifier.height(20.dp))
        PakatSurfaceCard {
            OutlinedTextField(
                value = sender,
                onValueChange = { sender = it },
                label = { Text(stringResource(R.string.test_sender_label)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = body,
                onValueChange = { body = it },
                label = { Text(stringResource(R.string.test_body_label)) },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Row {
                SAMPLES.forEach { sample ->
                    PakatCategoryChip(
                        color = verdictCategoryColor(sample.category),
                        label = stringResource(sample.labelRes),
                        selected = false,
                        onClick = {
                            sender = sample.sender
                            body = sample.body
                            result = null
                        },
                    )
                    Spacer(Modifier.width(8.dp))
                }
            }
            Spacer(Modifier.height(16.dp))
            PakatPrimaryButton(
                text = stringResource(R.string.test_analyze),
                enabled = body.isNotBlank() && !analyzing,
                onClick = {
                    analyzing = true
                    scope.launch {
                        result = messageAnalysisRepository.computeVerdict(
                            sender = sender.trim(),
                            body = body,
                            nowMillis = System.currentTimeMillis(),
                        )
                        analyzing = false
                    }
                },
            )
        }

        result?.let { verdict ->
            Spacer(Modifier.height(20.dp))
            PakatSectionTitle(
                text = stringResource(R.string.test_result_title),
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            PakatSurfaceCard {
                val color = verdictCategoryColor(verdict.category)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier.size(12.dp).clip(CircleShape)
                            .background(color),
                    )
                    Spacer(Modifier.width(10.dp))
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
                        color = MaterialTheme.categoryColors.junk.text,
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
                    verdict.reasonCodes.forEach { code ->
                        Text(
                            text = "• " + (
                                reasonCodeRes(code)?.let { stringResource(it) }
                                    ?: code
                                ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.test_result_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
