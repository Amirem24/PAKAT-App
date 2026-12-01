package com.pakat.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.LocalPakatHaptics
import com.pakat.core.designsystem.components.PakatAvatar
import com.pakat.core.designsystem.components.PakatButton
import com.pakat.core.designsystem.components.PakatButtonVariant
import com.pakat.core.designsystem.components.PakatInlineBanner
import com.pakat.core.designsystem.components.PakatSheet
import com.pakat.core.designsystem.components.PakatSheetDetent
import com.pakat.core.designsystem.components.PakatTextField
import com.pakat.core.designsystem.theme.pakatTokens
import com.pakat.core.domain.model.DeviceContact
import com.pakat.core.domain.repository.DeviceContactsRepository
import com.pakat.core.domain.repository.SimPreferencesRepository
import com.pakat.core.domain.repository.TelephonyRepository
import com.pakat.core.domain.sim.SimChoice
import com.pakat.core.domain.sim.SimChoiceResolver
import com.pakat.core.telephony.sms.SmsSender
import kotlinx.coroutines.launch

/**
 * Compose-new-message sheet (UI Override v2 §5.5, approved by the
 * owner 2026-12-01 as a floating sheet panel): recipient + message
 * + Send. The send reuses the exact path ConversationScreen uses —
 * SimChoiceResolver for the SIM (no conversation preference exists
 * yet, so app default → device default → single active), then
 * SmsSender, and insertSentSms on the Sent event. Contact
 * suggestions come from the read-only device contacts when the
 * permission is held. On success the caller resolves the thread
 * and opens it.
 */
@Composable
fun ComposeMessageSheet(
    telephonyRepository: TelephonyRepository,
    simPreferencesRepository: SimPreferencesRepository,
    deviceContactsRepository: DeviceContactsRepository,
    onDismiss: () -> Unit,
    onSent: (recipient: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptics = LocalPakatHaptics.current
    val tokens = MaterialTheme.pakatTokens

    var recipient by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var contacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var subId by remember { mutableStateOf<Int?>(null) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (deviceContactsRepository.hasPermission()) {
            contacts = runCatching {
                deviceContactsRepository.listContacts()
            }.getOrDefault(emptyList())
        }
        val sims = runCatching { telephonyRepository.activeSubscriptions() }
            .getOrDefault(emptyList())
        val appDefault = runCatching {
            simPreferencesRepository.appDefaultSim()
        }.getOrNull()
        val choice = SimChoiceResolver.resolve(
            conversationSim = null,
            appDefaultSim = appDefault,
            deviceDefaultSmsSim = sims.firstOrNull { it.isDefaultSms }
                ?.subscriptionId,
            activeSubscriptionIds = sims.map { it.subscriptionId },
        )
        subId = (choice as? SimChoice.Chosen)?.subscriptionId
    }

    val query = recipient.trim()
    val suggestions = if (query.length >= 2 && contacts.isNotEmpty()) {
        val digits = query.filter { it.isDigit() }
        contacts.filter { contact ->
            contact.displayName.contains(query, ignoreCase = true) ||
                (digits.length >= 2 && contact.numbers.any { number ->
                    number.filter { it.isDigit() }.contains(digits)
                })
        }.take(5)
    } else {
        emptyList()
    }

    PakatSheet(
        onDismissRequest = onDismiss,
        title = stringResource(R.string.compose_title),
        detent = PakatSheetDetent.Full,
    ) {
        PakatTextField(
            value = recipient,
            onValueChange = { recipient = it; error = null },
            label = stringResource(R.string.compose_recipient),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Phone,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        suggestions.forEach { contact ->
            val number = contact.numbers.firstOrNull() ?: return@forEach
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        recipient = number
                        haptics.tick()
                    }
                    .padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PakatAvatar(label = contact.displayName)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = contact.displayName,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = BidiUtils.isolateLtr(number),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.textSecondary,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PakatTextField(
            value = body,
            onValueChange = { body = it; error = null },
            label = stringResource(R.string.compose_message),
            singleLine = false,
            modifier = Modifier.fillMaxWidth(),
        )
        error?.let { message ->
            Spacer(Modifier.height(12.dp))
            PakatInlineBanner(text = message)
        }
        Spacer(Modifier.height(20.dp))
        PakatButton(
            text = stringResource(
                if (sending) R.string.compose_sending else R.string.composer_send,
            ),
            enabled = recipient.isNotBlank() && body.isNotBlank() && !sending,
            onClick = {
                val destination = recipient.trim()
                val text = body
                sending = true
                error = null
                SmsSender.send(context, destination, text, subId) { event ->
                    when (event) {
                        is SmsSender.SendEvent.Sent -> {
                            haptics.confirm()
                            scope.launch {
                                telephonyRepository.insertSentSms(
                                    destination,
                                    text,
                                    subId,
                                )
                                sending = false
                                onSent(destination)
                            }
                        }
                        is SmsSender.SendEvent.Failed -> {
                            sending = false
                            error = event.reason
                        }
                        else -> Unit
                    }
                }
            },
            variant = PakatButtonVariant.Filled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
