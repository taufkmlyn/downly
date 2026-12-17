package com.taopik.mediadownloader.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore("settings")

enum class AppLanguage { EN, ID }

data class Settings(
    val language: AppLanguage = AppLanguage.EN,
    val defaultQuality: Quality = Quality.P720,
    val folderTreeUri: String? = null,      // SAF folder; null = Download/Downly
    val reduceTransparency: Boolean = false,
    val darkMode: Boolean? = null,          // null = follow system
    val ytDlpVersion: String = "",
    val watermark: WatermarkPreference = WatermarkPreference.WITH,
    val libraryGrid: Boolean = true,
    /** yt-dlp update channel: "NIGHTLY" (newest, default) or "STABLE". */
    val ytDlpChannel: String = "NIGHTLY",
    val ytDlpAutoUpdated: Boolean = false,
)

class SettingsRepository(private val context: Context) {
    private val qualityKey = stringPreferencesKey("default_quality")
    private val folderKey = stringPreferencesKey("folder_tree_uri")
    private val reduceKey = booleanPreferencesKey("reduce_transparency")
    private val darkKey = stringPreferencesKey("dark_mode")
    private val versionKey = stringPreferencesKey("ytdlp_version")
    private val watermarkKey = stringPreferencesKey("watermark_preference")
    private val libraryGridKey = booleanPreferencesKey("library_grid")
    private val channelKey = stringPreferencesKey("ytdlp_channel")
    private val autoUpdatedKey = booleanPreferencesKey("ytdlp_auto_updated")
    private val languageKey = stringPreferencesKey("language")

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            language = runCatching { AppLanguage.valueOf(p[languageKey] ?: "") }.getOrDefault(AppLanguage.EN),
            defaultQuality = runCatching { Quality.valueOf(p[qualityKey] ?: "") }
                .getOrDefault(Quality.P720),
            folderTreeUri = p[folderKey],
            reduceTransparency = p[reduceKey] ?: false,
            darkMode = when (p[darkKey]) { "dark" -> true; "light" -> false; else -> null },
            ytDlpVersion = p[versionKey] ?: "",
            watermark = runCatching { WatermarkPreference.valueOf(p[watermarkKey] ?: "") }
                .getOrDefault(WatermarkPreference.WITH),
            libraryGrid = p[libraryGridKey] ?: true,
            ytDlpChannel = p[channelKey] ?: "NIGHTLY",
            ytDlpAutoUpdated = p[autoUpdatedKey] ?: false,
        )
    }
    suspend fun setQuality(q: Quality) = context.dataStore.edit { it[qualityKey] = q.name }
    suspend fun setFolder(uri: String?) = context.dataStore.edit {
        if (uri == null) it.remove(folderKey) else it[folderKey] = uri
    }
    suspend fun setReduceTransparency(v: Boolean) =
        context.dataStore.edit { it[reduceKey] = v }
    suspend fun setDarkMode(v: Boolean?) = context.dataStore.edit {
        it[darkKey] = when (v) { true -> "dark"; false -> "light"; null -> "system" }
    }
    suspend fun setYtDlpVersion(v: String) = context.dataStore.edit { it[versionKey] = v }
    suspend fun setWatermark(v: WatermarkPreference) =
        context.dataStore.edit { it[watermarkKey] = v.name }
    suspend fun setLibraryGrid(v: Boolean) =
        context.dataStore.edit { it[libraryGridKey] = v }
    suspend fun setYtDlpChannel(v: String) =
        context.dataStore.edit { it[channelKey] = v }
    suspend fun setLanguage(v: AppLanguage) = context.dataStore.edit { it[languageKey] = v.name }
    suspend fun setYtDlpAutoUpdated(v: Boolean) =
        context.dataStore.edit { it[autoUpdatedKey] = v }
}
