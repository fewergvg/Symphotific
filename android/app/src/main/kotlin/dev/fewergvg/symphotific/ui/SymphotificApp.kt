package dev.fewergvg.symphotific.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.audio.PlaybackUiState
import dev.fewergvg.symphotific.model.AppSettings
import dev.fewergvg.symphotific.model.ConnectedDeviceStatus
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.components.TrackArtworkBox
import dev.fewergvg.symphotific.ui.components.rememberTrackArtwork
import dev.fewergvg.symphotific.ui.screens.DriveScreen
import dev.fewergvg.symphotific.ui.screens.HomeScreen
import dev.fewergvg.symphotific.ui.screens.LibraryScreen
import dev.fewergvg.symphotific.ui.screens.LogScreen
import dev.fewergvg.symphotific.ui.screens.NowPlayingSheet
import dev.fewergvg.symphotific.ui.screens.SettingsScreen
import dev.fewergvg.symphotific.ui.theme.SymphoTheme

private enum class SymphoTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    LIBRARY("Library", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic),
    DRIVE("Drive", Icons.Filled.Cloud, Icons.Outlined.Cloud),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings),
    LOG("Log", Icons.Filled.Home, Icons.Outlined.Home),
}

@Composable
fun SymphotificApp(
    vm: SymphotificViewModel,
    hasMediaPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onPickCustomIcon: () -> Unit,
    onPickPlaylistCover: (Long) -> Unit,
    onPickTrackCanvas: (String) -> Unit,
    onPickDiscordBanner: () -> Unit,
) {
    val settings by vm.settings.collectAsState()
    val tracks by vm.tracks.collectAsState()
    val playlists by vm.playlists.collectAsState()
    val homeLayout by vm.homeLayout.collectAsState()
    val log by vm.listeningLog.collectAsState()
    val driveStatus by vm.driveStatus.collectAsState()
    val syncingLog by vm.syncingLog.collectAsState()
    val breadcrumbs by vm.driveBreadcrumbs.collectAsState()
    val driveItems by vm.driveItems.collectAsState()
    val driveLoading by vm.driveLoading.collectAsState()
    val playback by vm.playback.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val lyricsLoading by vm.lyricsLoading.collectAsState()
    val aiLyricsLoading by vm.aiLyricsLoading.collectAsState()
    val currentCanvasVisual by vm.currentCanvasVisual.collectAsState()
    val spotifyTesting by vm.spotifyTesting.collectAsState()
    val spotifyTestMessage by vm.spotifyTestMessage.collectAsState()
    val toast by vm.toast.collectAsState()
    val authBusy by vm.authBusy.collectAsState()
    val authError by vm.authError.collectAsState()
    val authNotice by vm.authNotice.collectAsState()
    val updateInfo by vm.updateInfo.collectAsState()
    val checkingUpdates by vm.checkingUpdates.collectAsState()
    val updatingApp by vm.updatingApp.collectAsState()
    val updateProgress by vm.updateProgress.collectAsState()
    val connectDevices by vm.connectDevices.collectAsState()
    val selectedRemoteDeviceId by vm.selectedRemoteDeviceId.collectAsState()
    val connectTransport by vm.connectTransport.collectAsState()
    val connectRefreshing by vm.connectRefreshing.collectAsState()

    var currentTab by remember { mutableStateOf(SymphoTab.HOME) }
    var previousTab by remember { mutableStateOf(SymphoTab.HOME) }
    var showNowPlaying by remember { mutableStateOf(false) }
    var openPlaylistInLibraryId by remember { mutableStateOf<Long?>(null) }
    var updateBannerDismissed by remember { mutableStateOf(false) }
    var showConnectDialog by remember { mutableStateOf(false) }

    val selectedRemoteDevice = remember(connectDevices, selectedRemoteDeviceId) {
        connectDevices.firstOrNull { it.deviceId == selectedRemoteDeviceId }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val customIconBitmap: ImageBitmap? = remember(settings.customIconPath) {
        settings.customIconPath?.let { p ->
            runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull()
        }
    }

    LaunchedEffect(toast) {
        toast?.let { snackbarHostState.showSnackbar(it) }
    }

    BackHandler(enabled = showNowPlaying) {
        showNowPlaying = false
    }
    BackHandler(enabled = currentTab == SymphoTab.LOG && !showNowPlaying) {
        currentTab = previousTab
    }

    val openLogScreen: () -> Unit = {
        if (currentTab != SymphoTab.LOG) {
            previousTab = currentTab
            currentTab = SymphoTab.LOG
        }
    }

    val openDevicesDialog: () -> Unit = {
        showConnectDialog = true
        vm.refreshConnectedDevices()
    }

    val ext = SymphoTheme.colors

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    val track = playback.currentTrack
                    val activeRemote = selectedRemoteDevice
                        ?: if (track == null) connectDevices.firstOrNull { it.playing || it.trackTitle.isNotBlank() } else null

                    if (activeRemote != null && (selectedRemoteDevice != null || track == null)) {
                        FloatingMiniRemotePlayer(
                            remote = activeRemote,
                            onOpen = {
                                if (selectedRemoteDevice == null) {
                                    vm.selectRemoteDevice(activeRemote.deviceId)
                                }
                                showNowPlaying = true
                            },
                            onTogglePause = {
                                if (selectedRemoteDevice == null) vm.selectRemoteDevice(activeRemote.deviceId)
                                vm.sendRemoteCommand("toggle_pause")
                            },
                            onNext = {
                                if (selectedRemoteDevice == null) vm.selectRemoteDevice(activeRemote.deviceId)
                                vm.sendRemoteCommand("next")
                            },
                        )
                    } else if (track != null) {
                        FloatingMiniPlayer(
                            track = track,
                            playback = playback,
                            onOpen = { showNowPlaying = true },
                            onTogglePause = { vm.playerController.togglePause() },
                            onNext = { vm.playerController.playNext(false) },
                        )
                    }

                    SymphoBottomBar(
                        currentTab = if (currentTab == SymphoTab.LOG) previousTab else currentTab,
                        onSelectTab = { currentTab = it },
                    )
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (updateInfo?.updateAvailable == true && !updateBannerDismissed) {
                    val info = updateInfo!!
                    val bannerShape = RoundedCornerShape(16.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                            .clip(bannerShape)
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f))
                            .border(0.75.dp, ext.cardBorder, bannerShape)
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Update available: v${info.latestVersion}",
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "Current: v${info.currentVersion}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                            Button(
                                enabled = !updatingApp,
                                onClick = { vm.installAvailableUpdate() },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            ) {
                                Text(if (updatingApp) "Downloading..." else "Update", fontSize = 12.5.sp)
                            }
                            TextButton(onClick = { updateBannerDismissed = true }) {
                                Text("Later", fontSize = 12.5.sp)
                            }
                        }
                        if (updateProgress != null) {
                            val p = updateProgress!!
                            val pct = if (p.totalBytes > 0L) p.downloadedBytes.toFloat() / p.totalBytes.toFloat() else 0.4f
                            LinearProgressIndicator(
                                progress = { pct.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (currentTab) {
                        SymphoTab.HOME -> HomeScreen(
                            tracks = tracks,
                            playlists = playlists,
                            listeningLog = log,
                            homeLayout = homeLayout,
                            currentTrack = playback.currentTrack,
                            isPlaying = playback.playing,
                            customIconBitmap = customIconBitmap,
                            connectDeviceCount = connectDevices.size,
                            onUpdateHomeLayout = { vm.updateHomeLayout(it) },
                            onResetHomeLayout = { vm.resetHomeLayout() },
                            onScan = { vm.scanLocalLibrary() },
                            onOpenLog = openLogScreen,
                            onOpenDevicesDialog = openDevicesDialog,
                            onPlayList = { list, idx -> vm.playerController.playList(list, idx) },
                            onPlayPlaylist = { pl -> vm.playPlaylist(pl, 0) },
                            onOpenPlaylist = { pid ->
                                openPlaylistInLibraryId = pid
                                currentTab = SymphoTab.LIBRARY
                            },
                            onPickPlaylistCover = onPickPlaylistCover,
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onAddTrackToPlaylist = { pid, path -> vm.addTrackToPlaylist(pid, path) },
                            onPlayNext = { vm.playerController.playNextInQueue(it) },
                            onAddToQueue = { vm.playerController.appendToQueue(listOf(it)) },
                            resolveTrack = { vm.resolveTrackByPath(it) },
                        )

                        SymphoTab.LIBRARY -> LibraryScreen(
                            tracks = tracks,
                            playlists = playlists,
                            initialSelectedPlaylistId = openPlaylistInLibraryId,
                            onConsumedInitialPlaylist = { openPlaylistInLibraryId = null },
                            currentTrack = playback.currentTrack,
                            isPlaying = playback.playing,
                            connectDeviceCount = connectDevices.size,
                            hasPermission = hasMediaPermission,
                            onRequestPermission = onRequestPermissions,
                            onScan = { vm.scanLocalLibrary() },
                            onOpenLog = openLogScreen,
                            onOpenDevicesDialog = openDevicesDialog,
                            onPlayList = { list, idx -> vm.playerController.playList(list, idx) },
                            onToggleFavorite = { vm.toggleFavorite(it) },
                            onCreatePlaylist = { vm.createPlaylist(it) },
                            onDeletePlaylist = { vm.deletePlaylist(it) },
                            onRenamePlaylist = { pid, name -> vm.renamePlaylist(pid, name) },
                            onPickPlaylistCover = onPickPlaylistCover,
                            onResetPlaylistCover = { vm.resetPlaylistCover(it) },
                            onAddTrackToPlaylist = { pid, path -> vm.addTrackToPlaylist(pid, path) },
                            onRemoveTrackFromPlaylist = { pid, path -> vm.removeTrackFromPlaylist(pid, path) },
                            onPlayPlaylist = { pl, idx -> vm.playPlaylist(pl, idx) },
                            onPlayNext = { vm.playerController.playNextInQueue(it) },
                            onAddToQueue = { vm.playerController.appendToQueue(listOf(it)) },
                            resolveTrack = { vm.resolveTrackByPath(it) },
                        )

                        SymphoTab.DRIVE -> DriveScreen(
                            settings = settings,
                            status = driveStatus,
                            authBusy = authBusy,
                            authError = authError,
                            authNotice = authNotice,
                            breadcrumbs = breadcrumbs,
                            items = driveItems,
                            loading = driveLoading,
                            syncingLog = syncingLog,
                            buffering = playback.bufferingDrive,
                            playlists = playlists,
                            onParseCredentials = { vm.parseCredentialsJson(it) },
                            onSignIn = { cid, csec -> vm.signInWithGoogle(cid, csec) },
                            onSignOut = { vm.signOutGoogle() },
                            onClearCache = { vm.clearDriveCache() },
                            onRefresh = { vm.refreshDriveFolder(it) },
                            onOpenFolder = { vm.openDriveFolder(it) },
                            onBreadcrumb = { vm.navigateBreadcrumb(it) },
                            onPlayItems = { list, idx -> vm.playDriveItems(list, idx) },
                            onQueueItems = { list -> vm.playerController.appendToQueue(vm.driveItemsToTracks(list)) },
                            onAddFolderToPlaylist = { fid, fname, pid, newName ->
                                vm.addDriveFolderToPlaylist(fid, fname, pid, newName)
                            },
                            onAddItemsToPlaylist = { list, pid, newName ->
                                vm.addDriveItemsToPlaylist(list, pid, newName)
                            },
                            onSyncLog = { vm.syncListeningLogNow(silent = false) },
                        )

                        SymphoTab.LOG -> LogScreen(
                            entries = log,
                            driveStatus = driveStatus,
                            syncing = syncingLog,
                            onBack = { currentTab = previousTab },
                            onSyncNow = { vm.syncListeningLogNow(silent = false) },
                            onOpenDrive = { currentTab = SymphoTab.DRIVE },
                            onPlayEntry = { vm.playLogEntry(it) },
                            onDeleteEntry = { vm.deleteLogEntry(it) },
                            onExport = { fmt -> vm.exportLogAndShare(fmt) },
                        )

                        SymphoTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            driveStatus = driveStatus,
                            usbStatus = playback.usbStatus,
                            syncing = syncingLog,
                            customIconBitmap = customIconBitmap,
                            currentVersion = vm.currentAppVersion(),
                            updateInfo = updateInfo,
                            checkingUpdates = checkingUpdates,
                            updatingApp = updatingApp,
                            updateProgress = updateProgress,
                            spotifyTesting = spotifyTesting,
                            spotifyTestMessage = spotifyTestMessage,
                            onTestSpotify = { vm.testSpotifyConnection() },
                            onCheckForUpdates = { vm.checkForUpdates(silent = false) },
                            onInstallUpdate = { vm.installAvailableUpdate() },
                            onUpdateSettings = { vm.updateSettings(it) },
                            onRefreshUsb = { vm.playerController.refreshUsbStatus() },
                            onOpenDrive = { currentTab = SymphoTab.DRIVE },
                            onOpenConnectDialog = openDevicesDialog,
                            connectDeviceCount = connectDevices.size,
                            onQuickSignIn = { vm.signInWithGoogle(settings.gdriveClientId, settings.gdriveClientSecret) },
                            onSignOut = { vm.signOutGoogle() },
                            onSyncNow = { vm.syncListeningLogNow(silent = false) },
                            onUploadAppIcon = onPickCustomIcon,
                            onResetAppIcon = { vm.resetCustomIcon() },
                            onPinAppIcon = { vm.pinCustomIconToHomeScreen() },
                            onPickDiscordBanner = onPickDiscordBanner,
                            onClearDiscordBanner = { vm.clearDiscordBanner() },
                        )
                    }
                }
            }
        }

        // Full-Screen Immersive Now Playing Overlay
        AnimatedVisibility(
            visible = showNowPlaying,
            enter = slideInVertically(animationSpec = tween(320)) { it } + fadeIn(animationSpec = tween(220)),
            exit = slideOutVertically(animationSpec = tween(280)) { it } + fadeOut(animationSpec = tween(180)),
        ) {
            NowPlayingSheet(
                playback = playback,
                lyrics = lyrics,
                lyricsLoading = lyricsLoading,
                aiLyricsLoading = aiLyricsLoading,
                settings = settings,
                canvasVisual = currentCanvasVisual,
                connectDevices = connectDevices,
                selectedRemoteDevice = selectedRemoteDevice,
                connectTransport = connectTransport,
                onDismiss = { showNowPlaying = false },
                onSelectRemoteDevice = { vm.selectRemoteDevice(it) },
                onOpenDevicesDialog = openDevicesDialog,
                onRemoteCommand = { action, value -> vm.sendRemoteCommand(action, value) },
                onUpdateSettings = { vm.updateSettings(it) },
                onPickTrackCanvas = onPickTrackCanvas,
                onClearTrackCanvas = { vm.clearCustomTrackCanvas(it) },
                onTogglePause = { vm.playerController.togglePause() },
                onNext = { vm.playerController.playNext(false) },
                onPrev = { vm.playerController.playPrevious() },
                onSeek = { vm.playerController.seekTo(it) },
                onToggleShuffle = { vm.playerController.toggleShuffle() },
                onCycleRepeat = { vm.playerController.cycleRepeat() },
                onToggleFavorite = { playback.currentTrack?.let { vm.toggleFavorite(it.path) } },
                onAnnotateAi = { vm.annotateCurrentLyrics(force = true, silent = false) },
                onJumpQueue = { idx -> vm.playerController.playList(playback.queue, idx) },
            )
        }
    }

    if (showConnectDialog) {
        ConnectDevicesSheet(
            settings = settings,
            remoteDevices = connectDevices,
            selectedDeviceId = selectedRemoteDeviceId,
            refreshing = connectRefreshing,
            onDismiss = { showConnectDialog = false },
            onRefresh = { vm.refreshConnectedDevices() },
            onSelectDevice = { id ->
                vm.selectRemoteDevice(id)
                showConnectDialog = false
                if (id != null) showNowPlaying = true
            },
            onConnectManualLan = { hostPort, token -> vm.connectManualLanDevice(hostPort, token) },
        )
    }
}

@Composable
private fun FloatingMiniPlayer(
    track: Track,
    playback: PlaybackUiState,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
) {
    val ext = SymphoTheme.colors
    val art = rememberTrackArtwork(coverUri = track.coverUri, filePath = track.path, sizePx = 160)
    val tint by animateColorAsState(
        targetValue = art?.accentColor ?: MaterialTheme.colorScheme.primary,
        animationSpec = tween(420),
        label = "mini_tint",
    )
    val dur = playback.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
    val pct = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(14.dp, shape)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        tint.copy(alpha = if (ext.isDark) 0.24f else 0.16f),
                        ext.surfaceElevated,
                    )
                )
            )
            .border(0.75.dp, ext.cardBorder, shape)
            .clickable { onOpen() },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 7.dp),
        ) {
            TrackArtworkBox(
                track = track,
                size = 44.dp,
                cornerRadius = 11.dp,
                isPlaying = playback.playing,
                isActive = true,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    text = "${track.artist} • ${track.specLabel()}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onTogglePause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.SkipNext, contentDescription = "Next", modifier = Modifier.size(22.dp))
            }
        }
        LinearProgressIndicator(
            progress = { pct },
            color = tint,
            trackColor = ext.surfaceSubtle,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 6.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
    }
}

@Composable
private fun FloatingMiniRemotePlayer(
    remote: ConnectedDeviceStatus,
    onOpen: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
) {
    val ext = SymphoTheme.colors
    val dur = remote.durationMs.coerceAtLeast(1L)
    val pct = (remote.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    val shape = RoundedCornerShape(18.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .shadow(14.dp, shape)
            .clip(shape)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        ext.surfaceElevated,
                    )
                )
            )
            .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), shape)
            .clickable { onOpen() },
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 10.dp, end = 8.dp, top = 8.dp, bottom = 7.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Devices, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = remote.trackTitle.ifBlank { remote.deviceName },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                )
                Text(
                    text = "Remote • ${remote.deviceName}${if (remote.trackArtist.isNotBlank()) " — ${remote.trackArtist}" else ""}",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { onTogglePause() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (remote.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Remote Play/Pause",
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Default.SkipNext, contentDescription = "Remote Next", modifier = Modifier.size(22.dp))
            }
        }
        LinearProgressIndicator(
            progress = { pct },
            color = ext.bitPerfectGreen,
            trackColor = ext.surfaceSubtle,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .padding(bottom = 6.dp)
                .height(2.5.dp)
                .clip(RoundedCornerShape(999.dp)),
        )
    }
}

@Composable
private fun SymphoBottomBar(
    currentTab: SymphoTab,
    onSelectTab: (SymphoTab) -> Unit,
) {
    val ext = SymphoTheme.colors
    val primaryTabs = remember {
        listOf(SymphoTab.HOME, SymphoTab.LIBRARY, SymphoTab.DRIVE, SymphoTab.SETTINGS)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ext.navBarBackground),
    ) {
        HorizontalDivider(thickness = 0.75.dp, color = ext.cardBorder)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            primaryTabs.forEach { tab ->
                val selected = currentTab == tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primaryContainer
                                else Color.Transparent
                            )
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConnectDevicesSheet(
    settings: AppSettings,
    remoteDevices: List<ConnectedDeviceStatus>,
    selectedDeviceId: String?,
    refreshing: Boolean,
    onDismiss: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDevice: (String?) -> Unit,
    onConnectManualLan: (String, String) -> Unit,
) {
    var showManual by remember { mutableStateOf(false) }
    var hostInput by remember { mutableStateOf("") }
    var tokenInput by remember { mutableStateOf("") }
    val ext = SymphoTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Default.Wifi, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Symphotific Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Monitor & control synced Symphotific devices",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(enabled = !refreshing, onClick = onRefresh) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh devices")
                }
            }

            // Local device card
            val localShape = RoundedCornerShape(16.dp)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(localShape)
                    .background(
                        if (selectedDeviceId == null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        else ext.surfaceElevated
                    )
                    .border(
                        0.75.dp,
                        if (selectedDeviceId == null) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else ext.cardBorder,
                        localShape,
                    )
                    .clickable { onSelectDevice(null) }
                    .padding(14.dp),
            ) {
                Icon(Icons.Default.Headphones, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(settings.connectDeviceName.ifBlank { "This Phone" }, fontWeight = FontWeight.Bold)
                    Text("Local Phone Playback", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selectedDeviceId == null) {
                    Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                }
            }

            if (remoteDevices.isEmpty()) {
                Text(
                    text = "No other Symphotific devices discovered yet. Sign in with the same Google account on your PC or use Manual Wi-Fi Connect below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                remoteDevices.forEach { dev ->
                    val isSel = dev.deviceId == selectedDeviceId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(localShape)
                            .background(
                                if (isSel) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                else ext.surfaceElevated
                            )
                            .border(
                                0.75.dp,
                                if (isSel) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else ext.cardBorder,
                                localShape,
                            )
                            .clickable { onSelectDevice(dev.deviceId) }
                            .padding(14.dp),
                    ) {
                        Box(modifier = Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Devices, null, tint = MaterialTheme.colorScheme.primary)
                            if (dev.playing) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(ext.bitPerfectGreen),
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(dev.deviceName.ifBlank { "Linked Device" }, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (dev.lanUrls.isNotEmpty()) ext.bitPerfectContainer else ext.surfaceSubtle,
                                ) {
                                    Text(
                                        text = if (dev.lanUrls.isNotEmpty()) "LAN" else "Cloud",
                                        color = if (dev.lanUrls.isNotEmpty()) ext.bitPerfectGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            val sub = buildString {
                                if (dev.playing) append("Playing: ") else if (dev.paused) append("Paused: ") else append("Idle")
                                if (dev.trackTitle.isNotBlank()) append(dev.trackTitle)
                            }
                            Text(
                                text = sub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (isSel) {
                            Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            TextButton(onClick = { showManual = !showManual }) {
                Text(if (showManual) "Hide Manual Wi-Fi Connect" else "Manual Wi-Fi Connect (IP:Port)")
            }
            if (showManual) {
                OutlinedTextField(
                    value = hostInput,
                    onValueChange = { hostInput = it },
                    label = { Text("PC LAN Address (e.g. 192.168.1.50:17892)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Link Token (optional if synced)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = hostInput.isNotBlank(),
                    onClick = { onConnectManualLan(hostInput, tokenInput) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Connect via Wi-Fi")
                }
            }
        }
    }
}
