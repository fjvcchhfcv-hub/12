package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.vibeDataStore: DataStore<Preferences> by preferencesDataStore(name = "vibe_prefs")

data class LocalPrefsSnapshot(
    val themeMode: String = "dark",
    val languageCode: String = "en",
    val autoplayEnabled: Boolean = true,
    val autoplayWifiOnly: Boolean = false,
    val dataSaverEnabled: Boolean = false,
    val defaultMuted: Boolean = true,
    val videoQuality: String = "auto",
    val recentSearches: List<String> = emptyList(),
    val hiddenPostIds: Set<String> = emptySet(),
    val seenStoryIds: Set<String> = emptySet(),
    val savedCollections: List<String> = listOf("Favorites", "Inspo", "Watch Later"),
)

class VibePreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val AUTOPLAY = booleanPreferencesKey("autoplay_enabled")
        val WIFI_ONLY = booleanPreferencesKey("autoplay_wifi_only")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val DEFAULT_MUTED = booleanPreferencesKey("default_muted")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val RECENT_SEARCHES = stringSetPreferencesKey("recent_searches")
        val HIDDEN_POSTS = stringSetPreferencesKey("hidden_posts")
        val SEEN_STORIES = stringSetPreferencesKey("seen_stories")
        val COLLECTIONS = stringSetPreferencesKey("saved_collections")
    }

    val snapshotFlow: Flow<LocalPrefsSnapshot> = context.vibeDataStore.data.map { prefs ->
        LocalPrefsSnapshot(
            themeMode = prefs[Keys.THEME_MODE] ?: "dark",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            autoplayEnabled = prefs[Keys.AUTOPLAY] ?: true,
            autoplayWifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            dataSaverEnabled = prefs[Keys.DATA_SAVER] ?: false,
            defaultMuted = prefs[Keys.DEFAULT_MUTED] ?: true,
            videoQuality = prefs[Keys.VIDEO_QUALITY] ?: "auto",
            recentSearches = (prefs[Keys.RECENT_SEARCHES] ?: emptySet()).toList(),
            hiddenPostIds = prefs[Keys.HIDDEN_POSTS] ?: emptySet(),
            seenStoryIds = prefs[Keys.SEEN_STORIES] ?: emptySet(),
            savedCollections = (prefs[Keys.COLLECTIONS] ?: setOf("Favorites", "Inspo", "Watch Later")).toList().sorted(),
        )
    }

    suspend fun setThemeMode(mode: String) {
        context.vibeDataStore.edit { it[Keys.THEME_MODE] = mode }
    }

    suspend fun setLanguage(code: String) {
        context.vibeDataStore.edit { it[Keys.LANGUAGE_CODE] = code }
    }

    suspend fun updatePlayback(
        autoplay: Boolean? = null,
        wifiOnly: Boolean? = null,
        dataSaver: Boolean? = null,
        defaultMuted: Boolean? = null,
        quality: String? = null,
    ) {
        context.vibeDataStore.edit { prefs ->
            autoplay?.let { prefs[Keys.AUTOPLAY] = it }
            wifiOnly?.let { prefs[Keys.WIFI_ONLY] = it }
            dataSaver?.let { prefs[Keys.DATA_SAVER] = it }
            defaultMuted?.let { prefs[Keys.DEFAULT_MUTED] = it }
            quality?.let { prefs[Keys.VIDEO_QUALITY] = it }
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.vibeDataStore.edit { prefs ->
            val current = (prefs[Keys.RECENT_SEARCHES] ?: emptySet()).toMutableSet()
            current.add(clean)
            prefs[Keys.RECENT_SEARCHES] = current.take(10).toSet()
        }
    }

    suspend fun clearRecentSearches() {
        context.vibeDataStore.edit { it[Keys.RECENT_SEARCHES] = emptySet() }
    }

    suspend fun hidePost(postId: String) {
        context.vibeDataStore.edit { prefs ->
            val current = (prefs[Keys.HIDDEN_POSTS] ?: emptySet()).toMutableSet()
            current.add(postId)
            prefs[Keys.HIDDEN_POSTS] = current
        }
    }

    suspend fun markStorySeen(storyId: String) {
        context.vibeDataStore.edit { prefs ->
            val current = (prefs[Keys.SEEN_STORIES] ?: emptySet()).toMutableSet()
            current.add(storyId)
            prefs[Keys.SEEN_STORIES] = current
        }
    }

    suspend fun addCollection(name: String) {
        val clean = name.trim().take(32)
        if (clean.isEmpty()) return
        context.vibeDataStore.edit { prefs ->
            val current = (prefs[Keys.COLLECTIONS] ?: setOf("Favorites", "Inspo", "Watch Later")).toMutableSet()
            current.add(clean)
            prefs[Keys.COLLECTIONS] = current
        }
    }
}
