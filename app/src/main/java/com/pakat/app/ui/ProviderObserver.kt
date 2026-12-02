package com.pakat.app.ui

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext

/**
 * Issue #110: keeps a visible screen synchronized with the Telephony
 * Provider. Registers a [ContentObserver] on the SMS and MMS tables
 * for the composition's lifetime and invokes [onChange] after a short
 * debounce, so a burst (e.g. the parts of one multipart message, each
 * its own Provider write) coalesces into a single reload instead of a
 * refresh storm. The observer is always unregistered on dispose.
 *
 * The app holds READ_SMS as the default SMS app, so change
 * notifications for these URIs are delivered. Reloads triggered by
 * the app's own writes are harmless: every reload is idempotent and
 * renders from Provider state.
 */
@Composable
fun ObserveTelephonyChanges(onChange: () -> Unit) {
    val context = LocalContext.current
    val currentOnChange = rememberUpdatedState(onChange)
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val handler = Handler(Looper.getMainLooper())
        var pending: Runnable? = null
        val observer = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                pending?.let { handler.removeCallbacks(it) }
                val task = Runnable { currentOnChange.value() }
                pending = task
                handler.postDelayed(task, DEBOUNCE_MS)
            }
        }
        resolver.registerContentObserver(Telephony.Sms.CONTENT_URI, true, observer)
        resolver.registerContentObserver(Telephony.Mms.CONTENT_URI, true, observer)
        onDispose {
            pending?.let { handler.removeCallbacks(it) }
            resolver.unregisterContentObserver(observer)
        }
    }
}

private const val DEBOUNCE_MS = 400L
