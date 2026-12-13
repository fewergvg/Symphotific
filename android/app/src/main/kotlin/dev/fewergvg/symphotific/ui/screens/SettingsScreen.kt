package dev.fewergvg.symphotific.ui.screens

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AppShortcut
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.R
import dev.fewergvg.symphotific.cloud.UpdateDownloadProgress
import dev.fewergvg.symphotific.cloud.UpdateInfo
import dev.fewergvg.symphotific.model.AppSettings
import dev.fewergvg.symphotific.model.DriveStatus
import dev.fewergvg.symphotific.model.GEMINI_MODELS
import dev.fewergvg.symphotific.model.TRANSLATION_LANGUAGES
import dev.fewergvg.symphotific.model.ThemeMode
import dev.fewergvg.symphotific.model.UsbAudioStatus
import dev.fewergvg.symphotific.ui.theme.SymphoTheme
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    driveStatus: DriveStatus,
    usbStatus: UsbAudioStatus,
    syncing: Boolean,
    customIconBitmap: ImageBitmap?,
    currentVersion: String,
    updateInfo: UpdateInfo?,
    checkingUpdates: Boolean,
    updatingApp: Boolean,
    updateProgress: UpdateDownloadProgress?,
    spotifyTesting: Boolean,
    spotifyTestMessage: String?,
    onTestSpotify: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onInstallUpdate: () -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onRefreshUsb: () -> Unit,
    onOpenDrive: () -> Unit,
    onOpenConnectDialog: () -> Unit,
    connectDeviceCount: Int,
    onQuickSignIn: () -> Unit,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onUploadAppIcon: () -> Unit,
    onResetAppIcon: () -> Unit,
    onPinAppIcon: () -> Unit,
    onPickDiscordBanner: () -> Unit,
    onClearDiscordBanner: () -> Unit,
) {
    var apiKeyInput by remember(settings.geminiApiKey) { mutableStateOf(settings.geminiApiKey) }
    var spotifyIdInput by remember(settings.spotifyClientId) { mutableStateOf(settings.spotifyClientId) }
    var spotifySecretInput by remember(settings.spotifyClientSecret) { mutableStateOf(settings.spotifyClientSecret) }
    var modelDropdown by remember { mutableStateOf(false) }
    var langDropdown by remember { mutableStateOf(false) }
    val ext = SymphoTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Column {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                text = "Audio, cloud sync, integrations & look",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 1. Visual Theme Selector
        val cardShape = RoundedCornerShape(20.dp)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ext.surfaceElevated)
                .border(0.75.dp, ext.cardBorder, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Appearance", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ThemePreviewTile(
                    mode = ThemeMode.DARK,
                    selected = settings.theme == ThemeMode.DARK,
                    bgPreview = Color(0xFF0A0B0F),
                    cardPreview = Color(0xFF191D29),
                    accentPreview = Color(0xFF8B95FF),
                    onClick = { onUpdateSettings(settings.copy(theme = ThemeMode.DARK)) },
                    modifier = Modifier.weight(1f),
                )
                ThemePreviewTile(
                    mode = ThemeMode.AMOLED,
                    selected = settings.theme == ThemeMode.AMOLED,
                    bgPreview = Color(0xFF000000),
                    cardPreview = Color(0xFF12141E),
                    accentPreview = Color(0xFFF6B888),
                    onClick = { onUpdateSettings(settings.copy(theme = ThemeMode.AMOLED)) },
                    modifier = Modifier.weight(1f),
                )
                ThemePreviewTile(
                    mode = ThemeMode.LIGHT,
                    selected = settings.theme == ThemeMode.LIGHT,
                    bgPreview = Color(0xFFF5F6FB),
                    cardPreview = Color(0xFFFFFFFF),
                    accentPreview = Color(0xFF4B56D2),
                    onClick = { onUpdateSettings(settings.copy(theme = ThemeMode.LIGHT)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // 2. Playback Behavior Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ext.surfaceElevated)
                .border(0.75.dp, ext.cardBorder, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Shuffle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Playback", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = if (settings.alwaysShuffle) "Always Shuffle is active" else "Default sequential queue order",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SettingsSwitchRow(
                label = "Always Shuffle",
                checked = settings.alwaysShuffle,
                onCheckedChange = { onUpdateSettings(settings.copy(alwaysShuffle = it)) },
            )
            Text(
                "Keep shuffle mode always enabled across playlists, library, and Google Drive playback (synced across devices).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // 3. Google Account & Cloud Sync Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ext.surfaceElevated)
                .border(0.75.dp, ext.cardBorder, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text("Google Account & Cloud Sync", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(
                        text = if (driveStatus.connected) {
                            "${driveStatus.userEmail ?: "Google User"} • ${driveStatus.lastSyncedCount ?: 0} plays"
                        } else {
                            "Sync API keys, IDs, settings, playlists & logs"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (driveStatus.connected) {
                    Button(
                        onClick = onSyncNow,
                        enabled = !syncing,
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(if (syncing) "Syncing..." else "Sync Now")
                    }
                    OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(999.dp)) {
                        Text("Sign Out")
                    }
                } else if (driveStatus.hasOauthClient) {
                    Button(onClick = onQuickSignIn, shape = RoundedCornerShape(999.dp)) {
                        Text("Sign in with Google")
                    }
                    OutlinedButton(onClick = onOpenDrive, shape = RoundedCornerShape(999.dp)) {
                        Text("Setup")
                    }
                } else {
                    Button(onClick = onOpenDrive, shape = RoundedCornerShape(999.dp)) {
                        Text("Sign in with Google")
                    }
                }
            }
            SettingsSwitchRow(
                label = "Auto-Sync Listening Log",
                checked = settings.gdriveAutoSyncLog,
                onCheckedChange = { onUpdateSettings(settings.copy(gdriveAutoSyncLog = it)) },
            )
            HorizontalDivider(color = ext.cardBorder)
            val preloadCount = settings.gdrivePreloadCount.coerceIn(0, 10)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Preload Next Drive Tracks", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Surface(shape = RoundedCornerShape(999.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                    Text(
                        text = if (preloadCount == 0) "Off" else "$preloadCount track${if (preloadCount == 1) "" else "s"}",
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }
            Text(
                "Pre-buffers upcoming Google Drive queue tracks in the background for instant transitions.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Slider(
                value = preloadCount.toFloat(),
                onValueChange = { raw ->
                    val next = raw.roundToInt().coerceIn(0, 10)
                    if (next != settings.gdrivePreloadCount) {
                        onUpdateSettings(settings.copy(gdrivePreloadCount = next))
                    }
                },
                valueRange = 0f..10f,
                steps = 9,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // 3. Collapsible Grouped Sections
        ExpandableSettingsCard(
            icon = Icons.Default.Devices,
            iconTint = MaterialTheme.colorScheme.primary,
            title = "Symphotific Connect",
            subtitle = if (settings.connectEnabled) "Enabled • $connectDeviceCount linked device${if (connectDeviceCount == 1) "" else "s"}" else "Disabled",
        ) {
            Text(
                "Sync live playback status and control your PC or phone remotely over Wi-Fi + Google Drive.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingsSwitchRow(
                label = "Enable Cross-Device Control",
                checked = settings.connectEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(connectEnabled = it)) },
            )
            OutlinedTextField(
                value = settings.connectDeviceName,
                onValueChange = { onUpdateSettings(settings.copy(connectDeviceName = it)) },
                label = { Text("Device Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = onOpenConnectDialog,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.Devices, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text("Connected Devices ($connectDeviceCount)")
            }
        }

        ExpandableSettingsCard(
            icon = Icons.Default.Usb,
            iconTint = ext.bitPerfectGreen,
            title = "USB DAC & Bit-Perfect Audio",
            subtitle = "${usbStatus.deviceName} • ${if (settings.usbBitPerfect) "Enabled" else "Off"}",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${usbStatus.deviceName} — ${usbStatus.detail}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onRefreshUsb) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh USB status")
                }
            }
            SettingsSwitchRow(
                label = "Enable Hardware Bit-Perfect (Android 14+)",
                checked = settings.usbBitPerfect,
                onCheckedChange = { onUpdateSettings(settings.copy(usbBitPerfect = it)) },
            )
        }

        ExpandableSettingsCard(
            icon = Icons.Default.GraphicEq,
            iconTint = ext.hiResGold,
            title = "Audio Canvas & Spotify API",
            subtitle = when {
                settings.canvasEnabled && spotifyIdInput.isNotBlank() -> "Active • ${settings.canvasStyle}"
                settings.canvasEnabled -> "Visuals on (${settings.canvasStyle})"
                else -> "Disabled"
            },
        ) {
            Text(
                "Connects Spotify Web API for track matching, artist/album backdrops & BPM metadata, plus reactive Audio Canvas visuals.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SettingsSwitchRow(
                label = "Enable Audio Canvas",
                checked = settings.canvasEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(canvasEnabled = it)) },
            )
            OutlinedTextField(
                value = spotifyIdInput,
                onValueChange = {
                    spotifyIdInput = it
                    onUpdateSettings(settings.copy(spotifyClientId = it.trim()))
                },
                label = { Text("Spotify Client ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = spotifySecretInput,
                onValueChange = {
                    spotifySecretInput = it
                    onUpdateSettings(settings.copy(spotifyClientSecret = it.trim()))
                },
                label = { Text("Spotify Client Secret") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = !spotifyTesting && spotifyIdInput.isNotBlank() && spotifySecretInput.isNotBlank(),
                    onClick = onTestSpotify,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text(if (spotifyTesting) "Testing..." else "Test Spotify API")
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Visualizer", fontSize = 13.sp)
                    Spacer(Modifier.width(6.dp))
                    Switch(
                        checked = settings.canvasShowVisualizer,
                        onCheckedChange = { onUpdateSettings(settings.copy(canvasShowVisualizer = it)) },
                    )
                }
            }
            SettingsSwitchRow(
                label = "Prefer Spotify Backdrop Art",
                checked = settings.canvasPreferSpotifyArt,
                onCheckedChange = { onUpdateSettings(settings.copy(canvasPreferSpotifyArt = it)) },
            )
            if (!spotifyTestMessage.isNullOrBlank()) {
                Text(spotifyTestMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
        }

        ExpandableSettingsCard(
            icon = Icons.Default.AutoAwesome,
            iconTint = Color(0xFFA78BFA),
            title = "Gemini AI Lyrics",
            subtitle = "${settings.geminiModel} → ${settings.geminiTargetLanguage}",
        ) {
            OutlinedTextField(
                value = apiKeyInput,
                onValueChange = {
                    apiKeyInput = it
                    onUpdateSettings(settings.copy(geminiApiKey = it.trim()))
                },
                label = { Text("Gemini API Key") },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Box {
                OutlinedButton(
                    onClick = { modelDropdown = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Model: ${settings.geminiModel}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                DropdownMenu(expanded = modelDropdown, onDismissRequest = { modelDropdown = false }) {
                    GEMINI_MODELS.forEach { (id, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                modelDropdown = false
                                onUpdateSettings(settings.copy(geminiModel = id))
                            },
                        )
                    }
                }
            }
            Box {
                OutlinedButton(
                    onClick = { langDropdown = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Translate to: ${settings.geminiTargetLanguage}")
                }
                DropdownMenu(expanded = langDropdown, onDismissRequest = { langDropdown = false }) {
                    TRANSLATION_LANGUAGES.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text(lang) },
                            onClick = {
                                langDropdown = false
                                onUpdateSettings(settings.copy(geminiTargetLanguage = lang))
                            },
                        )
                    }
                }
            }
            SettingsSwitchRow(
                label = "Show Romanization",
                checked = settings.showRomanization,
                onCheckedChange = { onUpdateSettings(settings.copy(showRomanization = it)) },
            )
            SettingsSwitchRow(
                label = "Show Translation",
                checked = settings.showTranslation,
                onCheckedChange = { onUpdateSettings(settings.copy(showTranslation = it)) },
            )
            SettingsSwitchRow(
                label = "Auto-Generate When Lyrics Load",
                checked = settings.autoGenerateAiLyrics,
                onCheckedChange = { onUpdateSettings(settings.copy(autoGenerateAiLyrics = it)) },
            )
        }

        ExpandableSettingsCard(
            icon = Icons.Default.SportsEsports,
            iconTint = Color(0xFF5865F2),
            title = "Discord Rich Presence",
            subtitle = if (settings.discordEnabled) "Enabled • Banner: ${settings.discordBannerMode}" else "Disabled",
        ) {
            Text(
                "Shows live status & custom banner in Discord on desktop (including phone playback when linked via Symphotific Connect).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val localBannerBmp = remember(settings.discordCustomBannerLocalPath) {
                settings.discordCustomBannerLocalPath?.let { p ->
                    runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
                }
            }
            if (localBannerBmp != null) {
                Image(
                    bitmap = localBannerBmp,
                    contentDescription = "Custom Discord Banner Preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp)
                        .clip(RoundedCornerShape(14.dp)),
                )
            }
            SettingsSwitchRow(
                label = "Enable Discord Rich Presence",
                checked = settings.discordEnabled,
                onCheckedChange = { onUpdateSettings(settings.copy(discordEnabled = it)) },
            )
            OutlinedTextField(
                value = settings.discordClientId,
                onValueChange = { onUpdateSettings(settings.copy(discordClientId = it.trim())) },
                label = { Text("Discord Application ID") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val modes = listOf(
                    "album-art-or-banner" to "Art + Banner",
                    "custom-banner" to "Always Banner",
                    "custom-banner-with-art-badge" to "Banner + Badge",
                )
                items(modes) { (id, label) ->
                    FilterChip(
                        selected = settings.discordBannerMode == id,
                        onClick = { onUpdateSettings(settings.copy(discordBannerMode = id)) },
                        label = { Text(label, fontSize = 12.sp) },
                    )
                }
            }
            OutlinedTextField(
                value = settings.discordCustomBannerUrl,
                onValueChange = { onUpdateSettings(settings.copy(discordCustomBannerUrl = it.trim())) },
                label = { Text("Custom Banner Image / GIF URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPickDiscordBanner, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload Banner")
                }
                if (settings.discordCustomBannerUrl.isNotBlank() || settings.discordCustomBannerLocalPath != null) {
                    OutlinedButton(onClick = onClearDiscordBanner, shape = RoundedCornerShape(999.dp)) {
                        Text("Clear")
                    }
                }
            }
            OutlinedTextField(
                value = settings.discordCustomBannerText,
                onValueChange = { onUpdateSettings(settings.copy(discordCustomBannerText = it)) },
                label = { Text("Banner Hover Text (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            SettingsSwitchRow(
                label = "Relay Phone Playback to PC Discord",
                checked = settings.discordShowRemoteDevices,
                onCheckedChange = { onUpdateSettings(settings.copy(discordShowRemoteDevices = it)) },
            )
            SettingsSwitchRow(
                label = "Show Live Timestamps",
                checked = settings.discordShowTimestamps,
                onCheckedChange = { onUpdateSettings(settings.copy(discordShowTimestamps = it)) },
            )
            SettingsSwitchRow(
                label = "Show Audio Spec (FLAC / kHz)",
                checked = settings.discordShowAudioSpec,
                onCheckedChange = { onUpdateSettings(settings.copy(discordShowAudioSpec = it)) },
            )
            OutlinedTextField(
                value = settings.discordButton1Label,
                onValueChange = { onUpdateSettings(settings.copy(discordButton1Label = it)) },
                label = { Text("Button 1 Label (blank = Spotify)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = settings.discordButton1Url,
                onValueChange = { onUpdateSettings(settings.copy(discordButton1Url = it.trim())) },
                label = { Text("Button 1 URL (https://...)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        ExpandableSettingsCard(
            icon = Icons.Default.AppShortcut,
            iconTint = MaterialTheme.colorScheme.secondary,
            title = "Custom App Icon",
            subtitle = if (customIconBitmap != null) "Custom icon active" else "Default Symphotific icon",
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    if (customIconBitmap != null) {
                        Image(
                            bitmap = customIconBitmap,
                            contentDescription = "Custom App Icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.symphotific_base_icon),
                            contentDescription = "Base App Icon",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Text(
                    "Upload any photo or PNG from your phone. Updates in-app branding and lets you pin a Symphotific shortcut to your Home Screen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(onClick = onUploadAppIcon, shape = RoundedCornerShape(999.dp)) {
                    Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Upload Icon")
                }
                if (customIconBitmap != null) {
                    FilledTonalButton(onClick = onPinAppIcon, shape = RoundedCornerShape(999.dp)) {
                        Icon(Icons.Default.PushPin, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pin Icon")
                    }
                    IconButton(onClick = onResetAppIcon) {
                        Icon(Icons.Default.RestartAlt, contentDescription = "Reset default icon")
                    }
                }
            }
        }

        // 4. Updates & About Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(ext.surfaceElevated)
                .border(0.75.dp, ext.cardBorder, cardShape)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val iconShape = RoundedCornerShape(14.dp)
                if (customIconBitmap != null) {
                    Image(
                        bitmap = customIconBitmap,
                        contentDescription = "Symphotific",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(iconShape),
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.symphotific_base_icon),
                        contentDescription = "Symphotific",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(48.dp).clip(iconShape),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Symphotific v$currentVersion", fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                        Surface(shape = RoundedCornerShape(999.dp), color = ext.hiResGoldContainer) {
                            Text(
                                text = "by fewergvg",
                                color = ext.hiResGold,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = when {
                            updateInfo?.updateAvailable == true -> "New version available: v${updateInfo.latestVersion}"
                            updateInfo != null -> "Up to date (v${updateInfo.currentVersion})"
                            else -> "GitHub Releases • fewergvg/Symphotific"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            SettingsSwitchRow(
                label = "Auto-Check for Updates",
                checked = settings.autoCheckUpdates,
                onCheckedChange = { onUpdateSettings(settings.copy(autoCheckUpdates = it)) },
            )
            if (updateProgress != null) {
                val pct = if (updateProgress.totalBytes > 0L) {
                    updateProgress.downloadedBytes.toFloat() / updateProgress.totalBytes.toFloat()
                } else 0.4f
                LinearProgressIndicator(
                    progress = { pct.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    enabled = !checkingUpdates && !updatingApp,
                    onClick = onCheckForUpdates,
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (checkingUpdates) "Checking..." else "Check Updates")
                }
                if (updateInfo?.updateAvailable == true) {
                    Button(
                        enabled = !updatingApp,
                        onClick = onInstallUpdate,
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (updatingApp) "Updating..." else "Update v${updateInfo.latestVersion}")
                    }
                }
            }
            Text(
                "Hi-Res music player with Media3 playback, Android 14–17 USB DAC bit-perfect support, synced AI lyrics, Google Drive streaming & folder playlists, and cross-device Listening Log sync.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun ThemePreviewTile(
    mode: ThemeMode,
    selected: Boolean,
    bgPreview: Color,
    cardPreview: Color,
    accentPreview: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = SymphoTheme.colors
    val shape = RoundedCornerShape(14.dp)
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else ext.cardBorder
    Column(
        modifier = modifier
            .clip(shape)
            .background(ext.surfaceSubtle)
            .border(if (selected) 1.5.dp else 0.75.dp, borderColor, shape)
            .clickable { onClick() }
            .padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(42.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(bgPreview)
                .border(0.75.dp, ext.cardBorder, RoundedCornerShape(9.dp))
                .padding(6.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(accentPreview),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(cardPreview),
                )
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(10.dp))
                }
            }
        }
        Text(
            text = mode.label,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun ExpandableSettingsCard(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable(title) { mutableStateOf(false) }
    val chevronRot by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(220),
        label = "expand_chev",
    )
    val ext = SymphoTheme.colors
    val shape = RoundedCornerShape(20.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(ext.surfaceElevated)
            .border(0.75.dp, ext.cardBorder, shape),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = !expanded }
                .padding(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(iconTint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Collapse" else "Expand",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = chevronRot },
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HorizontalDivider(color = ext.cardBorder)
                content()
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
