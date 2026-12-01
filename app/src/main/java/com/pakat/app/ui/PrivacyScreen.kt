package com.pakat.app.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Message
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatIconTile
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatRowDivider
import com.pakat.core.designsystem.components.PakatSectionTitle
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatTokens

private data class PrivacyStatement(
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
)

/** §6 group 1: what PAKAT accesses. */
private val ACCESS = listOf(
    PrivacyStatement(
        Icons.Filled.Message,
        R.string.privacy_access_title,
        R.string.privacy_access_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Contacts,
        R.string.privacy_contacts_title,
        R.string.privacy_contacts_desc_v2,
    ),
    PrivacyStatement(
        Icons.Filled.Notifications,
        R.string.privacy_notifications_title,
        R.string.privacy_notifications_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Update,
        R.string.privacy_updates_title,
        R.string.privacy_updates_desc,
    ),
)

/** §6 group 2: what stays on the device. */
private val ON_DEVICE = listOf(
    PrivacyStatement(
        Icons.Filled.PhoneAndroid,
        R.string.privacy_ondevice_title,
        R.string.privacy_ondevice_desc_v2,
    ),
    PrivacyStatement(
        Icons.Filled.School,
        R.string.privacy_learning_title,
        R.string.privacy_learning_desc,
    ),
    PrivacyStatement(
        Icons.Filled.NoAccounts,
        R.string.privacy_noaccount_title,
        R.string.privacy_noaccount_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Lock,
        R.string.privacy_storage_title,
        R.string.privacy_storage_desc,
    ),
)

/** §6 group 3: backup and deletion. */
private val BACKUP_DELETION = listOf(
    PrivacyStatement(
        Icons.Filled.Backup,
        R.string.privacy_backups_title,
        R.string.privacy_backups_desc,
    ),
    PrivacyStatement(
        Icons.Filled.DeleteSweep,
        R.string.privacy_deletion_title,
        R.string.privacy_deletion_desc,
    ),
)

/**
 * Privacy (UI Override v2 §5.4 + §6, Tier A): a hero promise card
 * and the §6 copy table in three groups. Every line is a verified
 * fact about this build — the default-SMS role, on-device
 * filtering, read-only contacts, the single consented network use
 * (the signed AI Core updater), OS backups, and the learning-data
 * reset on the AI Core page. The §6 full-policy link row is
 * omitted: no policy URL exists, and a fake link is worse than
 * none. The licenses row opens the bundled-license page (§6).
 */
@Composable
fun PrivacyScreen(onOpenLicenses: () -> Unit) {
    val tokens = MaterialTheme.pakatTokens
    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(title = stringResource(R.string.privacy_title))

        // Hero promise card (§5.4).
        Spacer(Modifier.height(16.dp))
        PakatSurfaceCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PakatIconTile(
                    icon = Icons.Filled.Lock,
                    containerColor = tokens.brandPrimary,
                    contentColor = tokens.brandOnPrimary,
                    large = true,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.privacy_hero_title),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.privacy_explainer),
                style = MaterialTheme.typography.bodyMedium,
                color = tokens.textSecondary,
            )
        }

        PrivacyGroup(R.string.privacy_group_access, ACCESS)
        PrivacyGroup(R.string.privacy_group_device, ON_DEVICE)
        PrivacyGroup(R.string.privacy_group_backup, BACKUP_DELETION)

        // Licenses (§6 closing row).
        Spacer(Modifier.height(24.dp))
        PakatSurfaceCard(
            contentPadding = androidx.compose.foundation.layout
                .PaddingValues(8.dp),
        ) {
            PakatSettingRow(
                title = stringResource(R.string.privacy_licenses_row),
                description = stringResource(R.string.licenses_desc),
                icon = Icons.Filled.Lock,
                trailing = {
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = tokens.textSecondary,
                    )
                },
                onClick = onOpenLicenses,
            ) {}
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PrivacyGroup(titleRes: Int, rows: List<PrivacyStatement>) {
    Spacer(Modifier.height(24.dp))
    PakatSectionTitle(
        text = stringResource(titleRes),
        modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
    )
    PakatSurfaceCard {
        rows.forEachIndexed { index, statement ->
            if (index > 0) PakatRowDivider()
            PakatSettingRow(
                title = stringResource(statement.titleRes),
                description = stringResource(statement.descRes),
                icon = statement.icon,
            ) {}
        }
    }
}
