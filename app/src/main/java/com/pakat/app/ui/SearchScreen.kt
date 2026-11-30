package com.pakat.app.ui

import android.content.Intent
import android.speech.RecognizerIntent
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pakat.app.R
import com.pakat.app.work.SearchIndexWorker
import com.pakat.core.domain.model.AddressMatch
import com.pakat.core.domain.model.SearchHit
import com.pakat.core.domain.repository.SearchIndexRepository
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Global search (spec 01 §8; M2c step 2) over the encrypted FTS index.
 * Opening the screen kicks an incremental index sync; results are
 * debounced. The sender field is an optional post-filter. Voice input
 * uses the platform recognizer; on a device without a speech service
 * the button is replaced by an explanation (M2c exit criterion).
 */
@Composable
fun SearchScreen(
    searchIndexRepository: SearchIndexRepository,
    onOpenThread: (Long) -> Unit,
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var senderFilter by remember { mutableStateOf("") }
    var hits by remember { mutableStateOf<List<SearchHit>>(emptyList()) }
    var indexedCount by remember { mutableStateOf(0) }

    val voiceAvailable = remember {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        context.packageManager.queryIntentActivities(intent, 0).isNotEmpty()
    }
    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val spoken = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
        if (spoken != null) query = spoken
    }

    LaunchedEffect(Unit) {
        SearchIndexWorker.enqueue(context)
        indexedCount = searchIndexRepository.indexedCount()
    }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            hits = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        hits = searchIndexRepository.search(query, limit = 100)
        indexedCount = searchIndexRepository.indexedCount()
    }

    val visibleHits = if (senderFilter.isBlank()) {
        hits
    } else {
        hits.filter { AddressMatch.matches(it.address, senderFilter) }
    }

    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text(
            text = stringResource(R.string.search_title),
            style = MaterialTheme.typography.titleLarge,
        )
        Row(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.search_hint)) },
                singleLine = true,
            )
            if (voiceAvailable) {
                TextButton(
                    onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(
                                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM,
                            )
                        }
                        runCatching { voiceLauncher.launch(intent) }
                    },
                ) {
                    Text(stringResource(R.string.search_voice))
                }
            }
        }
        if (!voiceAvailable) {
            Text(
                text = stringResource(R.string.search_voice_unavailable),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = senderFilter,
            onValueChange = { senderFilter = it },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            placeholder = { Text(stringResource(R.string.search_sender_hint)) },
            singleLine = true,
        )
        Text(
            text = stringResource(R.string.search_indexed_count, indexedCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        if (query.isNotBlank() && visibleHits.isEmpty()) {
            Text(
                text = stringResource(R.string.search_no_results),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
        LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
            items(visibleHits, key = { "${it.transport}:${it.providerId}" }) { hit ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenThread(hit.threadId) }
                        .padding(vertical = 10.dp),
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = hit.address,
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
                                .format(Date(hit.timestampMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = hit.body,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
