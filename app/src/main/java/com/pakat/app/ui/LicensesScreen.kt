package com.pakat.app.ui

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.components.PakatCenteredColumn
import com.pakat.core.designsystem.components.PakatPageHeader
import com.pakat.core.designsystem.components.PakatSurfaceCard
import com.pakat.core.designsystem.theme.PakatGradientLevel
import com.pakat.core.designsystem.theme.pakatCanvas
import com.pakat.core.designsystem.theme.pakatPagePadding
import com.pakat.core.designsystem.theme.pakatTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Open-source licenses (UI Override v2 §6 closing row): the
 * bundled-asset license shipped with the app — the Vazirmatn
 * variable font under the SIL Open Font License 1.1, read from
 * the asset committed alongside the font.
 */
@Composable
fun LicensesScreen() {
    val context = LocalContext.current
    val tokens = MaterialTheme.pakatTokens
    var oflText by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        oflText = withContext(Dispatchers.IO) {
            runCatching {
                context.assets.open("licenses/vazirmatn-OFL.txt")
                    .bufferedReader().use { it.readText() }
            }.getOrNull()
        }
    }
    PakatCenteredColumn(
        modifier = Modifier
            .pakatCanvas(PakatGradientLevel.Aurora)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = pakatPagePadding(), vertical = 12.dp),
    ) {
        PakatPageHeader(title = stringResource(R.string.licenses_title))
        Spacer(Modifier.height(16.dp))
        PakatSurfaceCard {
            Text(
                text = stringResource(R.string.licenses_vazirmatn),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = oflText ?: stringResource(R.string.licenses_loading),
                style = MaterialTheme.typography.bodySmall,
                color = tokens.textSecondary,
            )
        }
        Spacer(Modifier.height(12.dp))
    }
}
