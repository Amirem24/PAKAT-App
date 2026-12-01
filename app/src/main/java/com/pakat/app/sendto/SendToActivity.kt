package com.pakat.app.sendto

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.core.designsystem.theme.PAKATTheme

/**
 * ACTION_SENDTO entry for the Default SMS contract (spec 01 §5.2).
 *
 * M0 stub: proves the activity resolves sms:/smsto:/mms:/mmsto: links from other
 * apps. The real composer is part of the messaging milestones (M2b+).
 */
class SendToActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val target = intent?.data?.schemeSpecificPart
        val body = intent?.getStringExtra(Intent.EXTRA_TEXT) ?: intent?.getStringExtra("sms_body")

        setContent {
            PAKATTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    SendToStubScreen(target = target, body = body)
                }
            }
        }
    }
}

@Composable
private fun SendToStubScreen(target: String?, body: String?) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(WindowInsets.safeDrawing.asPaddingValues())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(R.string.m0_sendto_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Text(
            text = stringResource(R.string.m0_sendto_target, target ?: "—"),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (!body.isNullOrBlank()) {
            Text(text = body, style = MaterialTheme.typography.bodyMedium)
        }
        Text(
            text = stringResource(R.string.m0_sendto_body),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
