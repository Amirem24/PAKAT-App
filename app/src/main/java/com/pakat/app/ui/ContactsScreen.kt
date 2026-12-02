package com.pakat.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.BidiUtils
import com.pakat.core.designsystem.components.PakatAvatar
import com.pakat.core.designsystem.components.PakatButton
import com.pakat.core.designsystem.components.PakatButtonSize
import com.pakat.core.designsystem.components.PakatButtonVariant
import com.pakat.core.designsystem.components.PakatLargeTitle
import com.pakat.core.designsystem.components.PakatSegmentedControl
import com.pakat.core.designsystem.components.PakatSheet
import com.pakat.core.designsystem.components.PakatSheetDetent
import com.pakat.core.designsystem.components.PakatSwitch
import com.pakat.core.designsystem.components.PakatTextField
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.domain.model.ContactNotifyPreference
import com.pakat.core.domain.model.ContactProfile
import com.pakat.core.domain.model.DeviceContact
import com.pakat.core.domain.repository.ContactProfileRepository
import com.pakat.core.domain.repository.DeviceContactsRepository
import kotlinx.coroutines.launch

/**
 * Contacts (§10): the device address book, read-only, plus PAKAT's own
 * profile layer (alias / favorite / category / trusted) edited per
 * number. Android Contacts data is never modified — the editor writes
 * only to PAKAT's encrypted DB. Without READ_CONTACTS the screen asks
 * for it in context; the SMS role never depends on it.
 *
 * UI v2 (V2-9c, Tier B): large-title header, avatar rows with
 * LTR-isolated numbers, and the profile editor as a Full sheet
 * (PakatTextField / PakatSwitch / PakatSegmentedControl) instead of
 * the old AlertDialog.
 */
@Composable
fun ContactsScreen(
    deviceContactsRepository: DeviceContactsRepository,
    contactProfileRepository: ContactProfileRepository,
) {
    val scope = rememberCoroutineScope()
    var granted by remember { mutableStateOf(deviceContactsRepository.hasPermission()) }
    var contacts by remember { mutableStateOf<List<DeviceContact>>(emptyList()) }
    var profiles by remember { mutableStateOf<List<ContactProfile>>(emptyList()) }
    var editing by remember { mutableStateOf<Pair<String, String>?>(null) } // number to name

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted = it }

    suspend fun reload() {
        contacts = deviceContactsRepository.listContacts()
        profiles = contactProfileRepository.profiles()
    }

    LaunchedEffect(granted) {
        if (granted) reload()
    }

    Column(modifier = Modifier.fillMaxSize().pakatCanvas(PakatGradientLevel.Header).padding(16.dp)) {
        PakatLargeTitle(title = stringResource(R.string.contacts_title))
        if (!granted) {
            Text(
                text = stringResource(R.string.contacts_permission_explainer),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            PakatButton(
                text = stringResource(R.string.contacts_permission_grant),
                onClick = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
                variant = PakatButtonVariant.Tinted,
                size = PakatButtonSize.Standard,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else if (contacts.isEmpty()) {
            Text(
                text = stringResource(R.string.contacts_empty),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        } else {
            LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(contacts, key = { it.lookupKey }) { contact ->
                    val profile = contact.numbers
                        .firstNotNullOfOrNull { number ->
                            profiles.firstOrNull { it.address == number }
                        }
                    val displayName = profile?.alias ?: contact.displayName
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editing = contact.numbers.first() to contact.displayName
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        PakatAvatar(label = displayName)
                        Column {
                            Text(
                                text = displayName +
                                    if (profile?.favorite == true) " ★" else "",
                                style = MaterialTheme.typography.titleSmall,
                            )
                            Text(
                                text = BidiUtils.isolateLtr(contact.numbers.joinToString(", ")),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }

    editing?.let { (number, name) ->
        val existing = profiles.firstOrNull { it.address == number }
        var alias by remember(number) { mutableStateOf(existing?.alias ?: "") }
        var category by remember(number) { mutableStateOf(existing?.category ?: "") }
        var favorite by remember(number) { mutableStateOf(existing?.favorite ?: false) }
        var trusted by remember(number) { mutableStateOf(existing?.trusted ?: false) }
        var notifyPreference by remember(number) {
            mutableStateOf(existing?.notifyPreference ?: ContactNotifyPreference.DEFAULT)
        }
        PakatSheet(
            onDismissRequest = { editing = null },
            title = name,
            detent = PakatSheetDetent.Full,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PakatTextField(
                    value = alias,
                    onValueChange = { alias = it },
                    label = stringResource(R.string.contacts_alias),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                PakatTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = stringResource(R.string.contacts_category),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.contacts_favorite),
                        modifier = Modifier.weight(1f),
                    )
                    PakatSwitch(checked = favorite, onCheckedChange = { favorite = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = stringResource(R.string.contacts_trusted),
                        modifier = Modifier.weight(1f),
                    )
                    PakatSwitch(checked = trusted, onCheckedChange = { trusted = it })
                }
                Text(
                    text = stringResource(R.string.contacts_notify),
                    style = MaterialTheme.typography.bodyMedium,
                )
                PakatSegmentedControl(
                    options = listOf(
                        stringResource(R.string.contacts_notify_default),
                        stringResource(R.string.contacts_notify_silent),
                        stringResource(R.string.contacts_notify_priority),
                    ),
                    selectedIndex = ContactNotifyPreference.entries.indexOf(notifyPreference),
                    onSelected = { notifyPreference = ContactNotifyPreference.entries[it] },
                    modifier = Modifier.fillMaxWidth(),
                )
                PakatButton(
                    text = stringResource(R.string.common_save),
                    onClick = {
                        editing = null
                        scope.launch {
                            contactProfileRepository.save(
                                ContactProfile(
                                    address = number,
                                    alias = alias,
                                    favorite = favorite,
                                    category = category,
                                    trusted = trusted,
                                    notifyPreference = notifyPreference,
                                ),
                            )
                            reload()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}
