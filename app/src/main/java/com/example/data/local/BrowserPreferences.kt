package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nova_settings")

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val searchUrlTemplate: String,
    val homeUrl: String,
    val tagline: String
) {
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        searchUrlTemplate = "https://duckduckgo.com/?q=%s",
        homeUrl = "https://duckduckgo.com",
        tagline = "Gizlilik Odaklı • İzleme Yok"
    ),
    YAANI(
        id = "yaani",
        displayName = "Yaani",
        searchUrlTemplate = "https://www.yaani.com/search?q=%s",
        homeUrl = "https://www.yaani.com",
        tagline = "Yerli Arama Motoru"
    ),
    QWANT(
        id = "qwant",
        displayName = "Qwant",
        searchUrlTemplate = "https://www.qwant.com/?q=%s",
        homeUrl = "https://www.qwant.com",
        tagline = "Bağımsız Avrupa Arama Motoru"
    ),
    BING(
        id = "bing",
        displayName = "Bing",
        searchUrlTemplate = "https://www.bing.com/search?q=%s",
        homeUrl = "https://www.bing.com",
        tagline = "Geniş Web Dizini"
    ),
    GOOGLE(
        id = "google",
        displayName = "Google",
        searchUrlTemplate = "https://www.google.com/search?q=%s",
        homeUrl = "https://www.google.com",
        tagline = "Klasik Arama Motoru"
    );

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id == id } ?: DUCKDUCKGO
    }
}

data class BrowserSettings(
    val searchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val trackerShieldEnabled: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val desktopModeDefault: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val totalTrackersBlocked: Int = 0
)

class BrowserPreferences(private val context: Context) {
    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val TRACKER_SHIELD = booleanPreferencesKey("tracker_shield")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val DESKTOP_MODE_DEFAULT = booleanPreferencesKey("desktop_mode_default")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val TOTAL_TRACKERS_BLOCKED = intPreferencesKey("total_trackers_blocked")
    }

    val settingsFlow: Flow<BrowserSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_PREFERENCE] ?: ThemePreference.DARK.name
        val theme = runCatching { ThemePreference.valueOf(themeStr) }.getOrDefault(ThemePreference.DARK)
        BrowserSettings(
            searchEngine = SearchEngine.fromId(prefs[Keys.SEARCH_ENGINE]),
            trackerShieldEnabled = prefs[Keys.TRACKER_SHIELD] ?: true,
            javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            desktopModeDefault = prefs[Keys.DESKTOP_MODE_DEFAULT] ?: false,
            themePreference = theme,
            totalTrackersBlocked = prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0
        )
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.dataStore.edit { it[Keys.SEARCH_ENGINE] = engine.id }
    }

    suspend fun setTrackerShield(enabled: Boolean) {
        context.dataStore.edit { it[Keys.TRACKER_SHIELD] = enabled }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    }

    suspend fun setDesktopModeDefault(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DESKTOP_MODE_DEFAULT] = enabled }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.dataStore.edit { it[Keys.THEME_PREFERENCE] = theme.name }
    }

    suspend fun incrementTrackersBlocked(count: Int = 1) {
        context.dataStore.edit { prefs ->
            val current = prefs[Keys.TOTAL_TRACKERS_BLOCKED] ?: 0
            prefs[Keys.TOTAL_TRACKERS_BLOCKED] = current + count
        }
    }
}
