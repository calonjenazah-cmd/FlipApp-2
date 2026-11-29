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

private val Context.flipLiteDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "fliplite_prefs"
)

class LauncherPrefsStore(context: Context) {
    private val dataStore = context.applicationContext.flipLiteDataStore

    val prefsFlow: Flow<LauncherPrefs> = dataStore.data.map { prefs ->
        val orderedFavorites = prefs[KEY_FAVORITES_ORDERED]
            ?.split(DELIMITER)
            ?.filter { it.isNotBlank() }
            ?: emptyList()
        LauncherPrefs(
            favoritePackages = orderedFavorites,
            hiddenPackages = prefs[KEY_HIDDEN_PACKAGES] ?: emptySet(),
            showAppLabels = prefs[KEY_SHOW_APP_LABELS] ?: true,
            showCompactClock = prefs[KEY_SHOW_COMPACT_CLOCK] ?: true,
            iconScale = IconScale.fromName(prefs[KEY_ICON_SCALE]),
            hasInitializedDefaults = prefs[KEY_INITIALIZED_DEFAULTS] ?: false,
            coverOverlayEnabled = prefs[KEY_COVER_OVERLAY_ENABLED] ?: true,
            autoExpandOnWake = prefs[KEY_AUTO_EXPAND_ON_WAKE] ?: true,
            edgeHandleOnRight = prefs[KEY_EDGE_HANDLE_ON_RIGHT] ?: true,
        )
    }

    suspend fun initializeDefaultFavoritesIfNeeded(defaultPackages: List<String>) {
        dataStore.edit { prefs ->
            val initialized = prefs[KEY_INITIALIZED_DEFAULTS] ?: false
            if (!initialized) {
                prefs[KEY_FAVORITES_ORDERED] = defaultPackages.distinct().joinToString(DELIMITER)
                prefs[KEY_INITIALIZED_DEFAULTS] = true
            }
        }
    }

    suspend fun toggleFavorite(packageName: String) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_FAVORITES_ORDERED]
                ?.split(DELIMITER)
                ?.filter { it.isNotBlank() }
                ?.toMutableList()
                ?: mutableListOf()
            if (current.contains(packageName)) {
                current.remove(packageName)
            } else {
                current.add(packageName)
            }
            prefs[KEY_FAVORITES_ORDERED] = current.joinToString(DELIMITER)
            prefs[KEY_INITIALIZED_DEFAULTS] = true
        }
    }

    suspend fun moveFavorite(packageName: String, delta: Int) {
        dataStore.edit { prefs ->
            val current = prefs[KEY_FAVORITES_ORDERED]
                ?.split(DELIMITER)
                ?.filter { it.isNotBlank() }
                ?.toMutableList()
                ?: return@edit
            val index = current.indexOf(packageName)
            if (index == -1) return@edit
            val targetIndex = (index + delta).coerceIn(0, current.lastIndex)
            if (targetIndex == index) return@edit
            val item = current.removeAt(index)
            current.add(targetIndex, item)
            prefs[KEY_FAVORITES_ORDERED] = current.joinToString(DELIMITER)
        }
    }

    suspend fun toggleHidden(packageName: String) {
        dataStore.edit { prefs ->
            val hidden = (prefs[KEY_HIDDEN_PACKAGES] ?: emptySet()).toMutableSet()
            if (!hidden.add(packageName)) {
                hidden.remove(packageName)
            } else {
                // Also remove from favorites if user explicitly hides the app
                val currentFavs = prefs[KEY_FAVORITES_ORDERED]
                    ?.split(DELIMITER)
                    ?.filter { it.isNotBlank() && it != packageName }
                    ?: emptyList()
                prefs[KEY_FAVORITES_ORDERED] = currentFavs.joinToString(DELIMITER)
            }
            prefs[KEY_HIDDEN_PACKAGES] = hidden
        }
    }

    suspend fun setShowAppLabels(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_APP_LABELS] = show
        }
    }

    suspend fun setShowCompactClock(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SHOW_COMPACT_CLOCK] = show
        }
    }

    suspend fun setIconScale(scale: IconScale) {
        dataStore.edit { prefs ->
            prefs[KEY_ICON_SCALE] = scale.name
        }
    }

    suspend fun setCoverOverlayEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_COVER_OVERLAY_ENABLED] = enabled
        }
    }

    suspend fun setAutoExpandOnWake(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AUTO_EXPAND_ON_WAKE] = enabled
        }
    }

    suspend fun setEdgeHandleOnRight(onRight: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_EDGE_HANDLE_ON_RIGHT] = onRight
        }
    }

    companion object {
        private const val DELIMITER = "|"
        private val KEY_FAVORITES_ORDERED = stringPreferencesKey("favorites_ordered")
        private val KEY_HIDDEN_PACKAGES = stringSetPreferencesKey("hidden_packages")
        private val KEY_SHOW_APP_LABELS = booleanPreferencesKey("show_app_labels")
        private val KEY_SHOW_COMPACT_CLOCK = booleanPreferencesKey("show_compact_clock")
        private val KEY_ICON_SCALE = stringPreferencesKey("icon_scale")
        private val KEY_INITIALIZED_DEFAULTS = booleanPreferencesKey("initialized_defaults")
        private val KEY_COVER_OVERLAY_ENABLED = booleanPreferencesKey("cover_overlay_enabled")
        private val KEY_AUTO_EXPAND_ON_WAKE = booleanPreferencesKey("auto_expand_on_wake")
        private val KEY_EDGE_HANDLE_ON_RIGHT = booleanPreferencesKey("edge_handle_on_right")
    }
}
