package com.pakat.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NoAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Update
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatRowDivider
import com.pakat.core.designsystem.components.PakatSettingRow
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatCanvas

private data class PrivacyStatement(
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
)

private val STATEMENTS = listOf(
    PrivacyStatement(
        Icons.Filled.PhoneAndroid,
        R.string.privacy_ondevice_title,
        R.string.privacy_ondevice_desc,
    ),
    PrivacyStatement(
        Icons.Filled.NoAccounts,
        R.string.privacy_noaccount_title,
        R.string.privacy_noaccount_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Update,
        R.string.privacy_updates_title,
        R.string.privacy_updates_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Lock,
        R.string.privacy_storage_title,
        R.string.privacy_storage_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Contacts,
        R.string.privacy_contacts_title,
        R.string.privacy_contacts_desc,
    ),
    PrivacyStatement(
        Icons.Filled.Person,
        R.string.privacy_profile_title,
        R.string.privacy_profile_desc,
    ),
)

/**
 * Privacy (override §6.6, UI-9): an information page, not a control
 * panel. Every statement is a verifiable fact about this build —
 * on-device analysis (the pipeline is local code), the single
 * consented network use (the signed AI Core updater is the app's
 * only network code), the encrypted metadata database, and the
 * read-only contacts access. Nothing here promises what the app
 * does not do.
 */
@Composable
fun PrivacyScreen() {
    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(
            title = stringResource(R.string.privacy_title),
            subtitle = stringResource(R.string.privacy_explainer),
        )
        Spacer(Modifier.height(20.dp))
        PakatSurfaceCard {
            STATEMENTS.forEachIndexed { index, statement ->
                if (index > 0) PakatRowDivider()
                PakatSettingRow(
                    title = stringResource(statement.titleRes),
                    description = stringResource(statement.descRes),
                    icon = statement.icon,
                ) {}
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}
