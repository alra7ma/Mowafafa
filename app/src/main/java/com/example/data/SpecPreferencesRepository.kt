package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.specDataStore by preferencesDataStore(name = "spec_preferences")

enum class ExtractionMode(val arabicLabel: String) {
    WEBVIEW_DOM("متصفح تفاعلي (DOM <p>)"),
    HTTP_HTML("جلب HTML مباشر (<p>)"),
    PASTE_HTML("لصق مصدر HTML / عناصر <p>")
}

object SpecDefaults {
    const val VODAFONE_RED_URL =
        "https://eshop.vodafone.com.eg/en/lines/red/numbers?channelId=REDPlanAR&c_id=DACS0335&c_medium=PPC&c_name=REDPlanAR&c_source=Search&c_term=REDPlanAR&c_type=Anonymous"
}

class SpecPreferencesRepository(private val context: Context) {

    private object Keys {
        val TARGET_URL = stringPreferencesKey("target_url")
        val EXTRACTION_MODE = stringPreferencesKey("extraction_mode")
    }

    val targetUrl: Flow<String> = context.specDataStore.data.map { prefs ->
        prefs[Keys.TARGET_URL] ?: SpecDefaults.VODAFONE_RED_URL
    }

    val extractionMode: Flow<ExtractionMode> = context.specDataStore.data.map { prefs ->
        val raw = prefs[Keys.EXTRACTION_MODE]
        ExtractionMode.entries.firstOrNull { it.name == raw } ?: ExtractionMode.WEBVIEW_DOM
    }

    suspend fun saveTargetUrl(url: String) {
        context.specDataStore.edit { prefs ->
            prefs[Keys.TARGET_URL] = url.trim()
        }
    }

    suspend fun saveExtractionMode(mode: ExtractionMode) {
        context.specDataStore.edit { prefs ->
            prefs[Keys.EXTRACTION_MODE] = mode.name
        }
    }
}
