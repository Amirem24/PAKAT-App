package com.pakat.app.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import com.pakat.core.designsystem.components.PakatSwitch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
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
        Text(
            text = stringResource(R.string.contacts_title),
            style = MaterialTheme.typography.titleLarge,
        )
        if (!granted) {
            Text(
                text = stringResource(R.string.contacts_permission_explainer),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
            TextButton(
                onClick = { permissionLauncher.launch(Manifest.permission.READ_CONTACTS) },
            ) {
                Text(stringResource(R.string.contacts_permission_grant))
            }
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
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editing = contact.numbers.first() to contact.displayName
                            }
                            .padding(vertical = 10.dp),
                    ) {
                        Text(
                            text = (profile?.alias ?: contact.displayName) +
                                if (profile?.favorite == true) " ★" else "",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = contact.numbers.joinToString(", "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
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
            mutableStateOf(
                existing?.notifyPreference
                    ?: com.pakat.core.domain.model.ContactNotifyPreference.DEFAULT,
            )
        }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(name) },
            text = {
                Column {
                    OutlinedTextField(
                        value = alias,
                        onValueChange = { alias = it },
                        label = { Text(stringResource(R.string.contacts_alias)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(stringResource(R.string.contacts_category)) },
                        singleLine = true,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 8.dp),
                    ) {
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
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    Row {
                        com.pakat.core.domain.model.ContactNotifyPreference.entries.forEach { candidate ->
                            TextButton(onClick = { notifyPreference = candidate }) {
                                Text(
                                    text = (if (candidate == notifyPreference) "● " else "○ ") +
                                        stringResource(
                                            when (candidate) {
                                                com.pakat.core.domain.model.ContactNotifyPreference.DEFAULT ->
                                                    R.string.contacts_notify_default
                                                com.pakat.core.domain.model.ContactNotifyPreference.SILENT ->
                                                    R.string.contacts_notify_silent
                                                com.pakat.core.domain.model.ContactNotifyPreference.PRIORITY ->
                                                    R.string.contacts_notify_priority
                                            },
                                        ),
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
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
                ) {
                    Text(stringResource(R.string.common_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            },
        )
    }
}
