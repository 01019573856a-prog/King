package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Database(
    entities = [DownloadEntity::class, BookmarkEntity::class],
    version = 1,
    exportSchema = false,
)
@TypeConverters(MediaFlowConverters::class)
abstract class MediaFlowDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        @Volatile
        private var instance: MediaFlowDatabase? = null

        fun getInstance(context: Context): MediaFlowDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MediaFlowDatabase::class.java,
                    "mediaflow.db",
                ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
    }
}

private val Context.mediaFlowDataStore: DataStore<Preferences> by preferencesDataStore(name = "mediaflow_prefs")

class AppPreferences(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_STYLE = stringPreferencesKey("theme_style")
        val WHATSAPP_TREE_URI = stringPreferencesKey("whatsapp_tree_uri")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode")
        val SEARCH_OPTION = stringPreferencesKey("search_option")
        val SEARCH_HISTORY = stringPreferencesKey("search_history")
    }

    val darkThemeFlow: Flow<Boolean> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.DARK_THEME] ?: true
    }

    val themeStyleFlow: Flow<String> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.THEME_STYLE] ?: "KING_CORAL"
    }

    val whatsappTreeUriFlow: Flow<String?> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.WHATSAPP_TREE_URI]
    }

    val wifiOnlyFlow: Flow<Boolean> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.WIFI_ONLY] ?: false
    }

    val adBlockEnabledFlow: Flow<Boolean> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.AD_BLOCK_ENABLED] ?: true
    }

    val desktopModeFlow: Flow<Boolean> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.DESKTOP_MODE] ?: false
    }

    val searchOptionFlow: Flow<String> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.SEARCH_OPTION] ?: "BEST_AVAILABLE"
    }

    val searchHistoryFlow: Flow<List<String>> = context.mediaFlowDataStore.data.map { prefs ->
        prefs[Keys.SEARCH_HISTORY]
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }
            .orEmpty()
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.mediaFlowDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setThemeStyle(styleName: String) {
        context.mediaFlowDataStore.edit { it[Keys.THEME_STYLE] = styleName }
    }

    suspend fun setWhatsappTreeUri(uri: String?) {
        context.mediaFlowDataStore.edit {
            if (uri == null) it.remove(Keys.WHATSAPP_TREE_URI) else it[Keys.WHATSAPP_TREE_URI] = uri
        }
    }

    suspend fun setWifiOnly(enabled: Boolean) {
        context.mediaFlowDataStore.edit { it[Keys.WIFI_ONLY] = enabled }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.mediaFlowDataStore.edit { it[Keys.AD_BLOCK_ENABLED] = enabled }
    }

    suspend fun setDesktopMode(enabled: Boolean) {
        context.mediaFlowDataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setSearchOption(optionName: String) {
        context.mediaFlowDataStore.edit { it[Keys.SEARCH_OPTION] = optionName }
    }

    suspend fun addSearchHistory(query: String) {
        val cleaned = query.trim().replace("\n", " ")
        if (cleaned.isBlank()) return
        context.mediaFlowDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() && !it.equals(cleaned, ignoreCase = true) }
                .orEmpty()
            val updated = (listOf(cleaned) + current).take(8)
            prefs[Keys.SEARCH_HISTORY] = updated.joinToString("\n")
        }
    }

    suspend fun removeSearchHistory(query: String) {
        context.mediaFlowDataStore.edit { prefs ->
            val current = prefs[Keys.SEARCH_HISTORY]
                ?.split('\n')
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() && it != query }
                .orEmpty()
            prefs[Keys.SEARCH_HISTORY] = current.joinToString("\n")
        }
    }
}
