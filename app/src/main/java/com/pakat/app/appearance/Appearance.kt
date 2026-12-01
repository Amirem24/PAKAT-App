package com.pakat.app.appearance

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import com.pakat.core.designsystem.theme.VazirmatnFamily
import java.io.File
import java.util.Locale

/**
 * Appearance choices — app language, font, text size (owner request,
 * 2026-12-01). Stored in plain SharedPreferences on purpose: the
 * language must be readable synchronously in attachBaseContext,
 * before the encrypted database exists. None of this is sensitive.
 */
class AppearancePreferences(context: Context) {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var language: String
        get() = prefs.getString(KEY_LANGUAGE, LANGUAGE_SYSTEM) ?: LANGUAGE_SYSTEM
        set(value) = prefs.edit().putString(KEY_LANGUAGE, value).apply()

    var font: String
        get() = prefs.getString(KEY_FONT, FONT_VAZIR) ?: FONT_VAZIR
        set(value) = prefs.edit().putString(KEY_FONT, value).apply()

    var fontScale: Float
        get() = prefs.getFloat(KEY_FONT_SCALE, 1f)
        set(value) = prefs.edit().putFloat(KEY_FONT_SCALE, value).apply()

    var customFontName: String?
        get() = prefs.getString(KEY_CUSTOM_FONT_NAME, null)
        set(value) = prefs.edit().putString(KEY_CUSTOM_FONT_NAME, value).apply()

    companion object {
        private const val PREFS_NAME = "appearance"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_FONT = "font"
        private const val KEY_FONT_SCALE = "font_scale"
        private const val KEY_CUSTOM_FONT_NAME = "custom_font_name"

        const val LANGUAGE_SYSTEM = "system"
        const val LANGUAGE_FA = "fa"
        const val LANGUAGE_EN = "en"

        const val FONT_VAZIR = "vazir"
        const val FONT_SYSTEM = "system"
        const val FONT_CUSTOM = "custom"

        const val MIN_FONT_SCALE = 0.85f
        const val MAX_FONT_SCALE = 1.30f

        fun customFontFile(context: Context): File =
            File(File(context.applicationContext.filesDir, "fonts"), "custom_font")
    }
}

/**
 * Wraps [base] with the saved app language; "system" returns it
 * unchanged. Applied from MainActivity.attachBaseContext — a language
 * change therefore only needs an activity recreate.
 */
fun wrapAppearanceLocale(base: Context): Context {
    val language = AppearancePreferences(base).language
    if (language == AppearancePreferences.LANGUAGE_SYSTEM) return base
    val locale = Locale(language)
    Locale.setDefault(locale)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return base.createConfigurationContext(config)
}

/**
 * Live appearance state for composition: changing the font or the
 * text size recomposes the app immediately (the Settings preview
 * included); changing the language recreates the activity via
 * [onLanguageChanged].
 */
class AppearanceController(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = AppearancePreferences(appContext)

    var language by mutableStateOf(prefs.language)
        private set
    var font by mutableStateOf(prefs.font)
        private set
    var fontScale by mutableStateOf(prefs.fontScale)
        private set
    var customFontName by mutableStateOf(prefs.customFontName)
        private set

    /** Set by the activity: recreates it so the new locale applies. */
    var onLanguageChanged: (() -> Unit)? = null

    private var customFamilyCache: FontFamily? = null

    val fontFamily: FontFamily
        get() = when (font) {
            AppearancePreferences.FONT_SYSTEM -> FontFamily.Default
            AppearancePreferences.FONT_CUSTOM -> customFontFamily() ?: VazirmatnFamily
            else -> VazirmatnFamily
        }

    private fun customFontFamily(): FontFamily? {
        val file = AppearancePreferences.customFontFile(appContext)
        if (!file.exists()) return null
        if (customFamilyCache == null) {
            customFamilyCache = FontFamily(
                Font(file = file, weight = FontWeight.Normal, style = FontStyle.Normal),
                Font(file = file, weight = FontWeight.Medium, style = FontStyle.Normal),
                Font(file = file, weight = FontWeight.SemiBold, style = FontStyle.Normal),
                Font(file = file, weight = FontWeight.Bold, style = FontStyle.Normal),
            )
        }
        return customFamilyCache
    }

    fun applyLanguage(value: String) {
        if (value == language) return
        language = value
        prefs.language = value
        onLanguageChanged?.invoke()
    }

    fun applyFont(value: String) {
        font = value
        prefs.font = value
    }

    fun applyFontScale(value: Float) {
        val coerced = value.coerceIn(
            AppearancePreferences.MIN_FONT_SCALE,
            AppearancePreferences.MAX_FONT_SCALE,
        )
        fontScale = coerced
        prefs.fontScale = coerced
    }

    /**
     * Copies a picked TTF/OTF into internal storage and selects it.
     * Returns false when the file cannot be read.
     */
    fun importCustomFont(uri: Uri): Boolean {
        val target = AppearancePreferences.customFontFile(appContext)
        return try {
            target.parentFile?.mkdirs()
            val copied = appContext.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            }
            if (copied == null || copied == 0L) return false
            customFontName = queryDisplayName(uri) ?: "Custom font"
            prefs.customFontName = customFontName
            customFamilyCache = null
            applyFont(AppearancePreferences.FONT_CUSTOM)
            true
        } catch (e: Exception) {
            false
        }
    }

    private fun queryDisplayName(uri: Uri): String? =
        try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        } catch (e: Exception) {
            null
        }
}
