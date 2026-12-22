package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.LanguagePreference
import com.example.domain.model.LayoutMode
import com.example.domain.model.ReaderViewMode
import com.example.domain.model.ReadingColorFilter
import com.example.domain.model.ThemePreference
import com.example.domain.model.UserPreferences
import com.example.domain.model.ZoomPreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.krasPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "kras_pdf_preferences"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_preference")
        val LANGUAGE = stringPreferencesKey("language_preference")
        val DEFAULT_VIEW_MODE = stringPreferencesKey("default_view_mode")
        val DEFAULT_ZOOM = stringPreferencesKey("default_zoom")
        val LAYOUT_MODE = stringPreferencesKey("layout_mode")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val READING_FILTER = stringPreferencesKey("reading_filter")
        val SAMPLES_SEEDED = booleanPreferencesKey("samples_seeded")
    }

    val preferencesFlow: Flow<UserPreferences> = context.krasPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            theme = prefs[Keys.THEME]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.SYSTEM,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { LanguagePreference.valueOf(it) }.getOrNull() }
                ?: LanguagePreference.SYSTEM,
            defaultViewMode = prefs[Keys.DEFAULT_VIEW_MODE]?.let { runCatching { ReaderViewMode.valueOf(it) }.getOrNull() }
                ?: ReaderViewMode.CONTINUOUS,
            defaultZoom = prefs[Keys.DEFAULT_ZOOM]?.let { runCatching { ZoomPreference.valueOf(it) }.getOrNull() }
                ?: ZoomPreference.FIT_WIDTH,
            layoutMode = prefs[Keys.LAYOUT_MODE]?.let { runCatching { LayoutMode.valueOf(it) }.getOrNull() }
                ?: LayoutMode.LIST,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: false,
            readingFilter = prefs[Keys.READING_FILTER]?.let { runCatching { ReadingColorFilter.valueOf(it) }.getOrNull() }
                ?: ReadingColorFilter.NORMAL
        )
    }

    val samplesSeededFlow: Flow<Boolean> = context.krasPreferencesDataStore.data.map { prefs ->
        prefs[Keys.SAMPLES_SEEDED] ?: false
    }

    suspend fun markSamplesSeeded() {
        context.krasPreferencesDataStore.edit { it[Keys.SAMPLES_SEEDED] = true }
    }

    suspend fun setTheme(theme: ThemePreference) {
        context.krasPreferencesDataStore.edit { it[Keys.THEME] = theme.name }
    }

    suspend fun setLanguage(language: LanguagePreference) {
        context.krasPreferencesDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setDefaultViewMode(mode: ReaderViewMode) {
        context.krasPreferencesDataStore.edit { it[Keys.DEFAULT_VIEW_MODE] = mode.name }
    }

    suspend fun setDefaultZoom(zoom: ZoomPreference) {
        context.krasPreferencesDataStore.edit { it[Keys.DEFAULT_ZOOM] = zoom.name }
    }

    suspend fun setLayoutMode(mode: LayoutMode) {
        context.krasPreferencesDataStore.edit { it[Keys.LAYOUT_MODE] = mode.name }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.krasPreferencesDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setReadingFilter(filter: ReadingColorFilter) {
        context.krasPreferencesDataStore.edit { it[Keys.READING_FILTER] = filter.name }
    }
}
