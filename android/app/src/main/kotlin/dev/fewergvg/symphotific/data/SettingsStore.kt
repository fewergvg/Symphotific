package dev.fewergvg.symphotific.data

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import dev.fewergvg.symphotific.model.AppSettings
import dev.fewergvg.symphotific.model.HomeLayoutConfig
import dev.fewergvg.symphotific.model.HomeSectionConfig
import dev.fewergvg.symphotific.model.ThemeMode
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom

data class StoredGoogleTokens(
    val clientId: String,
    val clientSecret: String,
    val accessToken: String?,
    val refreshToken: String?,
    val tokenExpiresAt: Long?,
    val userEmail: String?,
    val userName: String?,
    val backupFolderId: String?,
    val backupFileId: String?,
    val profileFileId: String? = null,
    val profileUpdatedAt: Long = 0L,
    val lastSyncedAt: Long?,
    val lastSyncedCount: Int?,
)

class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("symphotific_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val themeName = prefs.getString("theme", ThemeMode.DARK.name) ?: ThemeMode.DARK.name
        val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.DARK)

        var connectDevId = prefs.getString("connect_device_id", "")?.trim().orEmpty()
        var connectDevName = prefs.getString("connect_device_name", "")?.trim().orEmpty()
        var connectTok = prefs.getString("connect_token", "")?.trim().orEmpty()
        var initChanged = false
        if (connectDevId.isEmpty()) {
            connectDevId = "and-${randomHex(8)}"
            initChanged = true
        }
        if (connectDevName.isEmpty()) {
            val model = Build.MODEL?.takeIf { it.isNotBlank() } ?: "Android Phone"
            connectDevName = "$model (Android)"
            initChanged = true
        }
        if (connectTok.isEmpty()) {
            connectTok = randomHex(16)
            initChanged = true
        }
        if (initChanged) {
            prefs.edit()
                .putString("connect_device_id", connectDevId)
                .putString("connect_device_name", connectDevName)
                .putString("connect_token", connectTok)
                .apply()
        }

        return AppSettings(
            theme = theme,
            alwaysShuffle = prefs.getBoolean("always_shuffle", false),
            usbBitPerfect = prefs.getBoolean("usb_bit_perfect", true),
            geminiEnabled = prefs.getBoolean("gemini_enabled", true),
            geminiApiKey = prefs.getString("gemini_api_key", "") ?: "",
            geminiModel = prefs.getString("gemini_model", "gemini-3.5-flash-lite") ?: "gemini-3.5-flash-lite",
            geminiTargetLanguage = prefs.getString("gemini_target_lang", "English") ?: "English",
            showRomanization = prefs.getBoolean("show_romanization", true),
            showTranslation = prefs.getBoolean("show_translation", true),
            autoGenerateAiLyrics = prefs.getBoolean("auto_gen_ai_lyrics", true),
            gdriveClientId = prefs.getString("gdrive_client_id", "") ?: "",
            gdriveClientSecret = prefs.getString("gdrive_client_secret", "") ?: "",
            gdriveAutoSyncLog = prefs.getBoolean("gdrive_auto_sync_log", true),
            gdriveMaxCacheMb = prefs.getLong("gdrive_max_cache_mb", 2048L),
            gdrivePreloadCount = prefs.getInt("gdrive_preload_count", 1).coerceIn(0, 10),
            customIconPath = prefs.getString("custom_icon_path", null),
            autoCheckUpdates = prefs.getBoolean("auto_check_updates", true),
            homeLayoutJson = prefs.getString("home_layout_json", "") ?: "",
            spotifyClientId = prefs.getString("spotify_client_id", "") ?: "",
            spotifyClientSecret = prefs.getString("spotify_client_secret", "") ?: "",
            canvasEnabled = prefs.getBoolean("canvas_enabled", true),
            canvasStyle = prefs.getString("canvas_style", "aurora") ?: "aurora",
            canvasShowVisualizer = prefs.getBoolean("canvas_show_visualizer", true),
            canvasPreferSpotifyArt = prefs.getBoolean("canvas_prefer_spotify_art", true),
            connectEnabled = prefs.getBoolean("connect_enabled", true),
            connectDeviceId = connectDevId,
            connectDeviceName = connectDevName,
            connectToken = connectTok,
            discordEnabled = prefs.getBoolean("discord_enabled", true),
            discordClientId = prefs.getString("discord_client_id", "") ?: "",
            discordBannerMode = prefs.getString("discord_banner_mode", "album-art-or-banner") ?: "album-art-or-banner",
            discordCustomBannerUrl = prefs.getString("discord_custom_banner_url", "") ?: "",
            discordCustomBannerLocalPath = prefs.getString("discord_custom_banner_local_path", null),
            discordCustomBannerFileId = prefs.getString("discord_custom_banner_file_id", null),
            discordCustomBannerText = prefs.getString("discord_custom_banner_text", "") ?: "",
            discordSmallImageUrl = prefs.getString("discord_small_image_url", "") ?: "",
            discordSmallImageText = prefs.getString("discord_small_image_text", "") ?: "",
            discordShowTimestamps = prefs.getBoolean("discord_show_timestamps", true),
            discordShowAudioSpec = prefs.getBoolean("discord_show_audio_spec", true),
            discordShowPaused = prefs.getBoolean("discord_show_paused", false),
            discordShowRemoteDevices = prefs.getBoolean("discord_show_remote_devices", true),
            discordButton1Label = prefs.getString("discord_btn1_label", "") ?: "",
            discordButton1Url = prefs.getString("discord_btn1_url", "") ?: "",
            discordButton2Label = prefs.getString("discord_btn2_label", "Symphotific") ?: "Symphotific",
            discordButton2Url = prefs.getString("discord_btn2_url", "https://github.com/fewergvg/Symphotific")
                ?: "https://github.com/fewergvg/Symphotific",
        )
    }

    fun getConnectFileId(): String? = prefs.getString("connect_file_id", null)

    fun setConnectFileId(fid: String?) {
        prefs.edit().apply {
            if (fid.isNullOrBlank()) remove("connect_file_id") else putString("connect_file_id", fid)
        }.apply()
    }

    private fun randomHex(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun saveSettings(s: AppSettings) {
        prefs.edit()
            .putString("theme", s.theme.name)
            .putBoolean("always_shuffle", s.alwaysShuffle)
            .putBoolean("usb_bit_perfect", s.usbBitPerfect)
            .putBoolean("gemini_enabled", s.geminiEnabled)
            .putString("gemini_api_key", s.geminiApiKey)
            .putString("gemini_model", s.geminiModel)
            .putString("gemini_target_lang", s.geminiTargetLanguage)
            .putBoolean("show_romanization", s.showRomanization)
            .putBoolean("show_translation", s.showTranslation)
            .putBoolean("auto_gen_ai_lyrics", s.autoGenerateAiLyrics)
            .putString("gdrive_client_id", s.gdriveClientId)
            .putString("gdrive_client_secret", s.gdriveClientSecret)
            .putBoolean("gdrive_auto_sync_log", s.gdriveAutoSyncLog)
            .putLong("gdrive_max_cache_mb", s.gdriveMaxCacheMb)
            .putInt("gdrive_preload_count", s.gdrivePreloadCount.coerceIn(0, 10))
            .putBoolean("auto_check_updates", s.autoCheckUpdates)
            .putString("home_layout_json", s.homeLayoutJson)
            .putString("spotify_client_id", s.spotifyClientId)
            .putString("spotify_client_secret", s.spotifyClientSecret)
            .putBoolean("canvas_enabled", s.canvasEnabled)
            .putString("canvas_style", s.canvasStyle)
            .putBoolean("canvas_show_visualizer", s.canvasShowVisualizer)
            .putBoolean("canvas_prefer_spotify_art", s.canvasPreferSpotifyArt)
            .putBoolean("connect_enabled", s.connectEnabled)
            .putBoolean("discord_enabled", s.discordEnabled)
            .putString("discord_client_id", s.discordClientId)
            .putString("discord_banner_mode", s.discordBannerMode)
            .putString("discord_custom_banner_url", s.discordCustomBannerUrl)
            .putString("discord_custom_banner_text", s.discordCustomBannerText)
            .putString("discord_small_image_url", s.discordSmallImageUrl)
            .putString("discord_small_image_text", s.discordSmallImageText)
            .putBoolean("discord_show_timestamps", s.discordShowTimestamps)
            .putBoolean("discord_show_audio_spec", s.discordShowAudioSpec)
            .putBoolean("discord_show_paused", s.discordShowPaused)
            .putBoolean("discord_show_remote_devices", s.discordShowRemoteDevices)
            .putString("discord_btn1_label", s.discordButton1Label)
            .putString("discord_btn1_url", s.discordButton1Url)
            .putString("discord_btn2_label", s.discordButton2Label)
            .putString("discord_btn2_url", s.discordButton2Url)
            .apply {
                putNullableString("discord_custom_banner_local_path", s.discordCustomBannerLocalPath)
                putNullableString("discord_custom_banner_file_id", s.discordCustomBannerFileId)
                if (s.connectDeviceId.isNotBlank()) putString("connect_device_id", s.connectDeviceId)
                if (s.connectDeviceName.isNotBlank()) putString("connect_device_name", s.connectDeviceName)
                if (s.connectToken.isNotBlank()) putString("connect_token", s.connectToken)
            }
            .apply {
                if (s.customIconPath == null) remove("custom_icon_path")
                else putString("custom_icon_path", s.customIconPath)
            }
            .apply()
    }

    fun loadGoogleTokens(): StoredGoogleTokens {
        return StoredGoogleTokens(
            clientId = prefs.getString("gdrive_client_id", "") ?: "",
            clientSecret = prefs.getString("gdrive_client_secret", "") ?: "",
            accessToken = prefs.getString("gdrive_access_token", null),
            refreshToken = prefs.getString("gdrive_refresh_token", null),
            tokenExpiresAt = if (prefs.contains("gdrive_token_expires_at")) {
                prefs.getLong("gdrive_token_expires_at", 0L)
            } else null,
            userEmail = prefs.getString("gdrive_user_email", null),
            userName = prefs.getString("gdrive_user_name", null),
            backupFolderId = prefs.getString("gdrive_backup_folder_id", null),
            backupFileId = prefs.getString("gdrive_backup_file_id", null),
            profileFileId = prefs.getString("gdrive_profile_file_id", null),
            profileUpdatedAt = prefs.getLong("gdrive_profile_updated_at", 0L),
            lastSyncedAt = if (prefs.contains("gdrive_last_synced_at")) {
                prefs.getLong("gdrive_last_synced_at", 0L)
            } else null,
            lastSyncedCount = if (prefs.contains("gdrive_last_synced_count")) {
                prefs.getInt("gdrive_last_synced_count", 0)
            } else null,
        )
    }

    fun touchProfileUpdatedAt(): Long {
        val now = System.currentTimeMillis() / 1000L
        prefs.edit().putLong("gdrive_profile_updated_at", now).apply()
        return now
    }

    fun saveGoogleTokens(tokens: StoredGoogleTokens) {
        prefs.edit().apply {
            putString("gdrive_client_id", tokens.clientId)
            putString("gdrive_client_secret", tokens.clientSecret)
            putNullableString("gdrive_access_token", tokens.accessToken)
            putNullableString("gdrive_refresh_token", tokens.refreshToken)
            if (tokens.tokenExpiresAt != null) putLong("gdrive_token_expires_at", tokens.tokenExpiresAt)
            else remove("gdrive_token_expires_at")
            putNullableString("gdrive_user_email", tokens.userEmail)
            putNullableString("gdrive_user_name", tokens.userName)
            putNullableString("gdrive_backup_folder_id", tokens.backupFolderId)
            putNullableString("gdrive_backup_file_id", tokens.backupFileId)
            putNullableString("gdrive_profile_file_id", tokens.profileFileId)
            putLong("gdrive_profile_updated_at", tokens.profileUpdatedAt)
            if (tokens.lastSyncedAt != null) putLong("gdrive_last_synced_at", tokens.lastSyncedAt)
            else remove("gdrive_last_synced_at")
            if (tokens.lastSyncedCount != null) putInt("gdrive_last_synced_count", tokens.lastSyncedCount)
            else remove("gdrive_last_synced_count")
        }.apply()
    }

    fun clearGoogleAuthOnly() {
        prefs.edit()
            .remove("gdrive_access_token")
            .remove("gdrive_refresh_token")
            .remove("gdrive_token_expires_at")
            .remove("gdrive_user_email")
            .remove("gdrive_user_name")
            .apply()
    }

    private fun SharedPreferences.Editor.putNullableString(key: String, value: String?) {
        if (value == null) remove(key) else putString(key, value)
    }

    companion object {
        fun encodeHomeLayout(cfg: HomeLayoutConfig): String {
            val sectionsArr = JSONArray()
            for (sec in cfg.sections) {
                sectionsArr.put(
                    JSONObject().apply {
                        put("id", sec.id)
                        put("visible", sec.visible)
                    }
                )
            }
            val pinnedArr = JSONArray()
            for (id in cfg.pinnedPlaylistIds) pinnedArr.put(id)

            return JSONObject().apply {
                put("sections", sectionsArr)
                put("pinnedPlaylistIds", pinnedArr)
                put("customHeading", cfg.customHeading)
                put("showHeroStats", cfg.showHeroStats)
            }.toString()
        }

        fun decodeHomeLayout(raw: String?): HomeLayoutConfig {
            if (raw.isNullOrBlank()) return HomeLayoutConfig()
            return runCatching {
                val obj = JSONObject(raw)
                val secArr = obj.optJSONArray("sections")
                val parsedSections = ArrayList<HomeSectionConfig>()
                val seen = HashSet<String>()
                if (secArr != null) {
                    for (i in 0 until secArr.length()) {
                        val item = secArr.optJSONObject(i) ?: continue
                        val id = item.optString("id").trim()
                        if (id.isNotEmpty() && seen.add(id)) {
                            parsedSections += HomeSectionConfig(
                                id = id,
                                visible = item.optBoolean("visible", true),
                            )
                        }
                    }
                }
                for (def in HomeLayoutConfig.DEFAULT_SECTIONS) {
                    if (seen.add(def.id)) parsedSections += def
                }

                val pinnedArr = obj.optJSONArray("pinnedPlaylistIds")
                val pinned = ArrayList<Long>()
                if (pinnedArr != null) {
                    for (i in 0 until pinnedArr.length()) {
                        pinned += pinnedArr.optLong(i)
                    }
                }

                HomeLayoutConfig(
                    sections = if (parsedSections.isEmpty()) HomeLayoutConfig.DEFAULT_SECTIONS else parsedSections,
                    pinnedPlaylistIds = pinned,
                    customHeading = obj.optString("customHeading", ""),
                    showHeroStats = obj.optBoolean("showHeroStats", true),
                )
            }.getOrDefault(HomeLayoutConfig())
        }
    }
}
