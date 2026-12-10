package dev.fewergvg.symphotific.ui.screens

import android.app.Activity
import android.graphics.BitmapFactory
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.media3.common.Player
import dev.fewergvg.symphotific.audio.PlaybackUiState
import dev.fewergvg.symphotific.data.SymphotificDatabase
import dev.fewergvg.symphotific.model.AppSettings
import dev.fewergvg.symphotific.model.ConnectedDeviceStatus
import dev.fewergvg.symphotific.model.LyricsData
import dev.fewergvg.symphotific.model.SpotifyTrackVisual
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.components.AnimatedEqualizerBars
import dev.fewergvg.symphotific.ui.components.AudioSpecPill
import dev.fewergvg.symphotific.ui.components.BitPerfectPill
import dev.fewergvg.symphotific.ui.components.GlassIconButton
import dev.fewergvg.symphotific.ui.components.SegmentedPillBar
import dev.fewergvg.symphotific.ui.components.TrackArtworkBox
import dev.fewergvg.symphotific.ui.components.deterministicGradientFor
import dev.fewergvg.symphotific.ui.components.rememberTrackArtwork
import dev.fewergvg.symphotific.ui.theme.SymphoTheme
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    playback: PlaybackUiState,
    lyrics: LyricsData?,
    lyricsLoading: Boolean,
    aiLyricsLoading: Boolean,
    settings: AppSettings,
    canvasVisual: SpotifyTrackVisual?,
    connectDevices: List<ConnectedDeviceStatus>,
    selectedRemoteDevice: ConnectedDeviceStatus?,
    connectTransport: String,
    onDismiss: () -> Unit,
    onSelectRemoteDevice: (String?) -> Unit,
    onOpenDevicesDialog: () -> Unit,
    onRemoteCommand: (String, Double?) -> Unit,
    onUpdateSettings: (AppSettings) -> Unit,
    onPickTrackCanvas: (String) -> Unit,
    onClearTrackCanvas: (String) -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onSeek: (Long) -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleFavorite: () -> Unit,
    onAnnotateAi: () -> Unit,
    onJumpQueue: (Int) -> Unit,
) {
    val ext = SymphoTheme.colors
    val view = LocalView.current
    if (!view.isInEditMode) {
        DisposableEffect(view, ext.isDark) {
            val window = (view.context as? Activity)?.window
            val controller = window?.let { WindowCompat.getInsetsController(it, view) }
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
            onDispose {
                val restoreLight = !ext.isDark
                controller?.isAppearanceLightStatusBars = restoreLight
                controller?.isAppearanceLightNavigationBars = restoreLight
            }
        }
    }

    if (selectedRemoteDevice != null) {
        RemoteNowPlayingContent(
            remote = selectedRemoteDevice,
            transport = connectTransport,
            connectDeviceCount = connectDevices.size,
            onDismiss = onDismiss,
            onSwitchToPhone = { onSelectRemoteDevice(null) },
            onOpenDevicesDialog = onOpenDevicesDialog,
            onRemoteCommand = onRemoteCommand,
        )
        return
    }

    val track = playback.currentTrack
    if (track == null) {
        EmptyPlayerSheet(
            connectDevices = connectDevices,
            onDismiss = onDismiss,
            onOpenDevicesDialog = onOpenDevicesDialog,
            onSelectRemoteDevice = onSelectRemoteDevice,
        )
        return
    }

    val effectiveArtPath = remember(
        track.coverUri,
        canvasVisual?.customCanvasPath,
        canvasVisual?.cachedArtworkPath,
        settings.canvasPreferSpotifyArt,
    ) {
        track.coverUri
            ?: canvasVisual?.customCanvasPath
            ?: if (settings.canvasPreferSpotifyArt) canvasVisual?.cachedArtworkPath else null
    }
    val heroArtwork = rememberTrackArtwork(
        coverUri = effectiveArtPath,
        filePath = track.path,
        sizePx = 640,
    )
    val accentTarget = heroArtwork?.accentColor ?: Color(0xFFF6B888)
    val accentColor by animateColorAsState(
        targetValue = accentTarget,
        animationSpec = tween(550),
        label = "np_accent",
    )

    var stageMode by remember { mutableIntStateOf(0) } // 0 Artwork, 1 Lyrics, 2 Canvas
    var showQueueSheet by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val activeIdx = remember(lyrics, playback.positionMs) {
        val lines = lyrics?.lines.orEmpty()
        if (lines.isEmpty() || lyrics?.synced != true) -1
        else lines.indexOfLast { playback.positionMs + 150L >= it.startMs }.coerceAtLeast(0)
    }

    LaunchedEffect(activeIdx, stageMode) {
        if (activeIdx >= 0 && stageMode == 1) {
            runCatching { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF07080D)),
    ) {
        // Dynamic ambient radial + concentric ring backdrop (Desktop-cohesive)
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accentColor.copy(alpha = 0.24f),
                        Color(0xFF0B0D14),
                        Color(0xFF06070B),
                    )
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(accentColor.copy(alpha = 0.30f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.28f),
                    radius = size.width * 0.95f,
                ),
                center = Offset(size.width * 0.5f, size.height * 0.28f),
                radius = size.width * 0.95f,
            )
            val ringCenter = Offset(size.width * 0.85f, size.height * 0.72f)
            for (i in 1..4) {
                drawCircle(
                    color = accentColor.copy(alpha = 0.055f),
                    radius = size.width * (0.28f * i),
                    center = ringCenter,
                    style = Stroke(width = 2f),
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            // Subtle drag pill + top bar
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            )
            Spacer(Modifier.height(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                GlassIconButton(
                    onClick = onDismiss,
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    containerColor = Color.White.copy(alpha = 0.09f),
                    contentColor = Color.White,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (track.isDriveTrack) "GOOGLE DRIVE STREAM" else "NOW PLAYING",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        color = accentColor,
                    )
                    Text(
                        text = track.album.ifBlank { track.artist },
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        onClick = onOpenDevicesDialog,
                        icon = Icons.Default.Devices,
                        contentDescription = "Symphotific Connect",
                        badgeCount = connectDevices.size,
                        containerColor = Color.White.copy(alpha = 0.09f),
                        contentColor = Color.White,
                    )
                    GlassIconButton(
                        onClick = { showQueueSheet = true },
                        icon = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = "Up Next Queue",
                        badgeCount = if (playback.queue.size > 1) playback.queue.size else 0,
                        containerColor = Color.White.copy(alpha = 0.09f),
                        contentColor = Color.White,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // Sleek 3-mode stage switcher
            SegmentedPillBar(
                options = listOf("Artwork", "Lyrics", "Canvas"),
                selectedIndex = stageMode,
                onSelect = { stageMode = it },
                containerColor = Color.White.copy(alpha = 0.08f),
                activeColor = accentColor.copy(alpha = 0.28f),
                activeContentColor = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            )

            Spacer(Modifier.height(14.dp))

            // Main Stage Area (Artwork / Lyrics / Canvas)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when (stageMode) {
                    0 -> {
                        val artScale by animateFloatAsState(
                            targetValue = if (playback.playing) 1.0f else 0.92f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessLow,
                            ),
                            label = "art_scale",
                        )
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            val artSize = minOf(maxWidth, maxHeight).coerceAtMost(340.dp)
                            val grad = remember(track.album, track.artist) {
                                deterministicGradientFor(track.album.ifBlank { track.artist })
                            }
                            val artShape = RoundedCornerShape(26.dp)
                            Box(
                                modifier = Modifier
                                    .size(artSize)
                                    .graphicsLayer {
                                        scaleX = artScale
                                        scaleY = artScale
                                    }
                                    .shadow(
                                        elevation = 28.dp,
                                        shape = artShape,
                                        ambientColor = accentColor,
                                        spotColor = accentColor,
                                    )
                                    .clip(artShape)
                                    .background(Brush.linearGradient(listOf(grad.first, grad.second)))
                                    .border(1.dp, Color.White.copy(alpha = 0.14f), artShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (heroArtwork != null) {
                                    Image(
                                        bitmap = heroArtwork.bitmap,
                                        contentDescription = track.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(
                                            imageVector = if (track.isDriveTrack) Icons.Default.Cloud else Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(72.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        ImmersiveLyricsStage(
                            lyrics = lyrics,
                            lyricsLoading = lyricsLoading,
                            aiLyricsLoading = aiLyricsLoading,
                            settings = settings,
                            activeIdx = activeIdx,
                            accentColor = accentColor,
                            listState = listState,
                            onSeek = onSeek,
                            onAnnotateAi = onAnnotateAi,
                        )
                    }

                    else -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AudioCanvasStage(
                                track = track,
                                visual = canvasVisual,
                                settings = settings,
                                isPlaying = playback.playing,
                                accentColor = accentColor,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth(),
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CanvasActionChip(
                                    label = if (canvasVisual?.customCanvasPath != null) "Change Canvas" else "Custom Canvas",
                                    icon = Icons.Default.Image,
                                    selected = canvasVisual?.customCanvasPath != null,
                                    accentColor = accentColor,
                                    onClick = { onPickTrackCanvas(track.path) },
                                )
                                if (canvasVisual?.customCanvasPath != null) {
                                    CanvasActionChip(
                                        label = "Clear",
                                        selected = false,
                                        accentColor = accentColor,
                                        onClick = { onClearTrackCanvas(track.path) },
                                    )
                                }
                                listOf(
                                    "aurora" to "Aurora",
                                    "visualizer" to "Visualizer",
                                    "spotify-backdrop" to "Backdrop",
                                    "vinyl-pulse" to "Pulse",
                                ).forEach { (id, label) ->
                                    CanvasActionChip(
                                        label = label,
                                        selected = settings.canvasStyle == id && settings.canvasEnabled,
                                        accentColor = accentColor,
                                        onClick = {
                                            onUpdateSettings(settings.copy(canvasEnabled = true, canvasStyle = id))
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Track Info Row
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = buildString {
                            append(track.artist)
                            if (track.album.isNotBlank() && track.album != "Unknown Album") {
                                append(" — ")
                                append(track.album)
                            }
                        },
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f)),
                ) {
                    Icon(
                        imageVector = if (track.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favorite",
                        tint = if (track.isFavorite) accentColor else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Audiophile Signal Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AudioSpecPill(text = track.specLabel(), isHiRes = track.isHiRes)
                BitPerfectPill(
                    active = playback.usbStatus.bitPerfectActive,
                    deviceName = playback.usbStatus.deviceName,
                )
            }

            Spacer(Modifier.height(10.dp))

            // Interactive Scrubber (local drag state prevents ticker stutter)
            val dur = playback.durationMs.coerceAtLeast(track.durationMs).coerceAtLeast(1L)
            var draggingFraction by remember(track.path) { mutableStateOf<Float?>(null) }
            val currentFrac = (playback.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val sliderVal = draggingFraction ?: currentFrac
            val shownPosMs = draggingFraction?.let { (it * dur).toLong() } ?: playback.positionMs
            val remainingMs = (dur - shownPosMs).coerceAtLeast(0L)

            Slider(
                value = sliderVal,
                onValueChange = { draggingFraction = it },
                onValueChangeFinished = {
                    draggingFraction?.let { frac -> onSeek((frac * dur).toLong()) }
                    draggingFraction = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = SymphotificDatabase.formatDurationMmSs(shownPosMs),
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = "-${SymphotificDatabase.formatDurationMmSs(remainingMs)}",
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.65f),
                    fontWeight = FontWeight.Medium,
                )
            }

            Spacer(Modifier.height(6.dp))

            // Hero Transport Bar with Signature Rounded-Squircle Play/Pause
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onToggleShuffle) {
                        Icon(
                            imageVector = Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = if (playback.shuffle) accentColor else Color.White.copy(alpha = 0.62f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (playback.shuffle) accentColor else Color.Transparent),
                    )
                }

                IconButton(onClick = onPrev, modifier = Modifier.size(50.dp)) {
                    Icon(
                        imageVector = Icons.Default.SkipPrevious,
                        contentDescription = "Previous",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }

                val squircleShape = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(16.dp, squircleShape, ambientColor = accentColor, spotColor = accentColor)
                        .clip(squircleShape)
                        .background(accentColor)
                        .clickable { onTogglePause() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (playback.playing) "Pause" else "Play",
                        tint = Color(0xFF10121C),
                        modifier = Modifier.size(34.dp),
                    )
                }

                IconButton(onClick = onNext, modifier = Modifier.size(50.dp)) {
                    Icon(
                        imageVector = Icons.Default.SkipNext,
                        contentDescription = "Next",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp),
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(onClick = onCycleRepeat) {
                        Icon(
                            imageVector = if (playback.repeatMode == Player.REPEAT_MODE_ONE) Icons.Default.RepeatOne else Icons.Default.Repeat,
                            contentDescription = "Repeat",
                            tint = if (playback.repeatMode != Player.REPEAT_MODE_OFF) accentColor else Color.White.copy(alpha = 0.62f),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(4.dp)
                            .clip(CircleShape)
                            .background(if (playback.repeatMode != Player.REPEAT_MODE_OFF) accentColor else Color.Transparent),
                    )
                }
            }
        }
    }

    if (showQueueSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showQueueSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp),
            ) {
                Text(
                    text = "Up Next • ${playback.queue.size} tracks",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Playing ${playback.currentIndex + 1} of ${playback.queue.size}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.height(380.dp),
                ) {
                    itemsIndexed(playback.queue) { idx, qTrack ->
                        val active = idx == playback.currentIndex
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else Color.Transparent
                                )
                                .clickable {
                                    onJumpQueue(idx)
                                    showQueueSheet = false
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            TrackArtworkBox(
                                track = qTrack,
                                size = 44.dp,
                                cornerRadius = 10.dp,
                                isPlaying = playback.playing,
                                isActive = active,
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = qTrack.title,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${qTrack.artist} • ${qTrack.specLabel()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (active) {
                                AnimatedEqualizerBars(
                                    isPlaying = playback.playing,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasActionChip(
    label: String,
    selected: Boolean,
    accentColor: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier
            .clip(shape)
            .background(
                if (selected) accentColor.copy(alpha = 0.28f)
                else Color.White.copy(alpha = 0.09f)
            )
            .border(
                0.75.dp,
                if (selected) accentColor.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.14f),
                shape,
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun ImmersiveLyricsStage(
    lyrics: LyricsData?,
    lyricsLoading: Boolean,
    aiLyricsLoading: Boolean,
    settings: AppSettings,
    activeIdx: Int,
    accentColor: Color,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSeek: (Long) -> Unit,
    onAnnotateAi: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.White.copy(alpha = 0.1f),
            ) {
                Text(
                    text = lyrics?.source ?: "Synced Lyrics",
                    color = accentColor,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (lyrics != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(accentColor.copy(alpha = 0.22f))
                        .border(0.75.dp, accentColor.copy(alpha = 0.48f), RoundedCornerShape(999.dp))
                        .clickable(enabled = !aiLyricsLoading) { onAnnotateAi() }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    if (aiLyricsLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(13.dp),
                            strokeWidth = 2.dp,
                            color = Color.White,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp),
                        )
                    }
                    Text(
                        text = if (aiLyricsLoading) "Translating..." else "AI Translate",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }

        when {
            lyricsLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accentColor)
            }
            lyrics == null || lyrics.lines.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(
                        imageVector = Icons.Default.MusicNote,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(40.dp),
                    )
                    Text(
                        text = "No lyrics found for this track",
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 14.sp,
                    )
                }
            }
            else -> LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                contentPadding = PaddingValues(vertical = 28.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(lyrics.lines) { idx, line ->
                    val isCur = idx == activeIdx
                    val textAlpha by animateFloatAsState(
                        targetValue = if (isCur) 1f else 0.45f,
                        animationSpec = tween(260),
                        label = "lyric_alpha",
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isCur) Color.White.copy(alpha = 0.08f) else Color.Transparent
                            )
                            .clickable(enabled = lyrics.synced) { onSeek(line.startMs) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                            .alpha(textAlpha),
                    ) {
                        Text(
                            text = line.text,
                            fontSize = if (isCur) 22.sp else 17.sp,
                            lineHeight = if (isCur) 29.sp else 23.sp,
                            fontWeight = if (isCur) FontWeight.Bold else FontWeight.SemiBold,
                            color = Color.White,
                        )
                        if (settings.showRomanization && !line.romanization.isNullOrBlank()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = line.romanization,
                                fontSize = 13.sp,
                                color = accentColor,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (settings.showTranslation && !line.translation.isNullOrBlank()) {
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = line.translation,
                                fontSize = 13.5.sp,
                                color = Color(0xFF7BEAC6),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AudioCanvasStage(
    track: Track,
    visual: SpotifyTrackVisual?,
    settings: AppSettings,
    isPlaying: Boolean,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
) {
    val bgPath = remember(visual?.customCanvasPath, visual?.cachedArtworkPath, settings.canvasPreferSpotifyArt) {
        visual?.customCanvasPath ?: if (settings.canvasPreferSpotifyArt) visual?.cachedArtworkPath else null
    }
    val bgBitmap: ImageBitmap? = remember(bgPath) {
        bgPath?.let { p -> runCatching { BitmapFactory.decodeFile(p)?.asImageBitmap() }.getOrNull() }
    }

    val transition = rememberInfiniteTransition(label = "sympho_canvas")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isPlaying) 6000 else 18000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val driftScale by transition.animateFloat(
        initialValue = 1.03f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scale",
    )

    val secondaryColor = Color(0xFF34D399)
    val tertiaryColor = Color(0xFF8B95FF)
    val shape = RoundedCornerShape(24.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF0E121D))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape),
        contentAlignment = Alignment.Center,
    ) {
        if (bgBitmap != null) {
            Image(
                bitmap = bgBitmap,
                contentDescription = track.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        if (isPlaying && settings.canvasEnabled) {
                            scaleX = driftScale
                            scaleY = driftScale
                        }
                    },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.65f),
                            )
                        )
                    )
            )
        }

        if (settings.canvasEnabled) {
            val energy = (visual?.energy ?: 0.65).toFloat()
            val showViz = settings.canvasShowVisualizer &&
                (settings.canvasStyle == "visualizer" || settings.canvasStyle == "aurora" || settings.canvasStyle == "spotify-backdrop")
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                if (settings.canvasStyle != "visualizer") {
                    val cx = w * (0.5f + 0.22f * cos(phase))
                    val cy = h * (0.45f + 0.18f * sin(phase * 0.8f))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(accentColor.copy(alpha = 0.42f), Color.Transparent),
                            center = Offset(cx, cy),
                            radius = maxOf(w, h) * 0.55f,
                        ),
                        center = Offset(cx, cy),
                        radius = maxOf(w, h) * 0.55f,
                    )
                    val cx2 = w * (0.5f - 0.2f * sin(phase))
                    val cy2 = h * (0.6f - 0.15f * cos(phase))
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(secondaryColor.copy(alpha = 0.35f), Color.Transparent),
                            center = Offset(cx2, cy2),
                            radius = maxOf(w, h) * 0.48f,
                        ),
                        center = Offset(cx2, cy2),
                        radius = maxOf(w, h) * 0.48f,
                    )
                }

                if (settings.canvasStyle == "vinyl-pulse" && isPlaying) {
                    val center = Offset(w / 2f, h / 2f)
                    val baseR = minOf(w, h) * 0.18f
                    for (r in 0..3) {
                        val frac = ((phase / (2f * PI.toFloat()) + r * 0.25f) % 1f)
                        drawCircle(
                            color = tertiaryColor.copy(alpha = (1f - frac) * 0.40f),
                            radius = baseR + frac * baseR * 1.45f,
                            center = center,
                            style = Stroke(width = 4.5f),
                        )
                    }
                }

                if (showViz) {
                    val bars = 32
                    val gap = w / (bars * 2.2f)
                    val barW = (w - gap * (bars + 1)) / bars
                    val maxH = h * if (settings.canvasStyle == "visualizer") 0.55f else 0.28f
                    for (i in 0 until bars) {
                        val env = sin(i.toFloat() / bars * PI).toFloat()
                        val amp = if (isPlaying) {
                            (0.2f + 0.8f * abs(sin(phase * 2.4f + i * 0.45f))) * (0.5f + 0.5f * energy) * (0.4f + 0.6f * env)
                        } else 0.08f
                        val bh = (maxH * amp).coerceAtLeast(8f)
                        val x = gap + i * (barW + gap)
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.62f),
                            topLeft = Offset(x, h - bh - 14f),
                            size = Size(barW, bh),
                            cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                        )
                    }
                }
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(16.dp),
        ) {
            if (bgBitmap == null) {
                Surface(shape = CircleShape, color = accentColor.copy(alpha = 0.22f)) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.padding(22.dp).size(44.dp),
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
            if (visual?.matched == true) {
                Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.58f)) {
                    Text(
                        buildString {
                            append("Spotify Canvas Visual")
                            visual.tempo?.let { append(" • ${it.toInt()} BPM") }
                        },
                        color = Color.White,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RemoteNowPlayingContent(
    remote: ConnectedDeviceStatus,
    transport: String,
    connectDeviceCount: Int,
    onDismiss: () -> Unit,
    onSwitchToPhone: () -> Unit,
    onOpenDevicesDialog: () -> Unit,
    onRemoteCommand: (String, Double?) -> Unit,
) {
    val accentColor = Color(0xFF8B95FF)
    var livePosMs by remember(remote.deviceId, remote.positionMs, remote.updatedAtMs) {
        mutableStateOf(remote.positionMs)
    }
    var draggingFraction by remember(remote.deviceId, remote.trackTitle) { mutableStateOf<Float?>(null) }
    var volSlider by remember(remote.deviceId, remote.volume) {
        mutableFloatStateOf(remote.volume.toFloat().coerceIn(0f, 100f))
    }

    LaunchedEffect(remote.deviceId, remote.playing, remote.positionMs, remote.durationMs, remote.updatedAtMs) {
        livePosMs = remote.positionMs
        if (!remote.playing || remote.durationMs <= 0L) return@LaunchedEffect
        val startWall = System.currentTimeMillis()
        while (true) {
            kotlinx.coroutines.delay(250L)
            val elapsed = System.currentTimeMillis() - startWall
            livePosMs = (remote.positionMs + elapsed).coerceAtMost(remote.durationMs)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF191D3D), Color(0xFF0A0B12), Color(0xFF06070B))
                )
            ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .width(38.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            )

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                GlassIconButton(
                    onClick = onDismiss,
                    icon = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Minimize remote player",
                    containerColor = Color.White.copy(alpha = 0.09f),
                    contentColor = Color.White,
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (transport == "lan") "LAN DIRECT CONTROL" else "CLOUD RELAY CONTROL",
                        color = Color(0xFF34D399),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp,
                    )
                    Text(
                        text = remote.deviceName,
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                GlassIconButton(
                    onClick = onOpenDevicesDialog,
                    icon = Icons.Default.Devices,
                    contentDescription = "Switch device",
                    badgeCount = connectDeviceCount,
                    containerColor = Color.White.copy(alpha = 0.09f),
                    contentColor = Color.White,
                )
            }

            // Switch back pill
            Box(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(999.dp))
                    .clickable { onSwitchToPhone() }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = "Switch to This Phone",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            // Remote hero artwork stage
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color.White.copy(alpha = 0.06f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(26.dp)),
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF3E4899), Color(0xFF1D224A)))
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Default.Devices,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                    Text(
                        text = remote.trackTitle.ifBlank { "No Active Track on ${remote.deviceName}" },
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(remote.trackArtist.ifBlank { remote.platform.uppercase() })
                            if (remote.trackAlbum.isNotBlank()) append(" — ${remote.trackAlbum}")
                        },
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 13.5.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (remote.format.isNotBlank() || remote.sampleRate != null) {
                        val spec = buildString {
                            if (remote.format.isNotBlank()) append(remote.format)
                            if (remote.bitDepth != null) append(" • ${remote.bitDepth}-bit")
                            if (remote.sampleRate != null) append(" • ${remote.sampleRate / 1000.0} kHz")
                        }
                        AudioSpecPill(text = spec, isHiRes = (remote.sampleRate ?: 0) > 48_000 || (remote.bitDepth ?: 0) >= 24)
                    }
                }
            }

            val dur = remote.durationMs.coerceAtLeast(1L)
            val remoteFrac = (livePosMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            val shownPos = draggingFraction?.let { (it * dur).toLong() } ?: livePosMs
            Slider(
                value = draggingFraction ?: remoteFrac,
                onValueChange = { draggingFraction = it },
                onValueChangeFinished = {
                    draggingFraction?.let { frac ->
                        val target = (frac * dur).toLong()
                        livePosMs = target
                        onRemoteCommand("seek", target.toDouble())
                    }
                    draggingFraction = null
                },
                colors = SliderDefaults.colors(
                    thumbColor = accentColor,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = Color.White.copy(alpha = 0.16f),
                ),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(SymphotificDatabase.formatDurationMmSs(shownPos), fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
                Text("-${SymphotificDatabase.formatDurationMmSs((dur - shownPos).coerceAtLeast(0L))}", fontSize = 12.sp, color = Color.White.copy(alpha = 0.65f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { onRemoteCommand("toggle_shuffle", null) }) {
                    Icon(
                        Icons.Default.Shuffle,
                        null,
                        tint = if (remote.shuffle) accentColor else Color.White.copy(alpha = 0.65f),
                    )
                }
                IconButton(onClick = { onRemoteCommand("prev", null) }) {
                    Icon(Icons.Default.SkipPrevious, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                val squircle = RoundedCornerShape(22.dp)
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(squircle)
                        .background(accentColor)
                        .clickable { onRemoteCommand("toggle_pause", null) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (remote.playing) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = "Remote Play/Pause",
                        tint = Color(0xFF0D1024),
                        modifier = Modifier.size(34.dp),
                    )
                }
                IconButton(onClick = { onRemoteCommand("next", null) }) {
                    Icon(Icons.Default.SkipNext, null, tint = Color.White, modifier = Modifier.size(34.dp))
                }
                IconButton(onClick = { onRemoteCommand("cycle_repeat", null) }) {
                    Icon(
                        if (remote.repeatMode == "one") Icons.Default.RepeatOne else Icons.Default.Repeat,
                        null,
                        tint = if (remote.repeatMode != "off") accentColor else Color.White.copy(alpha = 0.65f),
                    )
                }
            }

            // Sleek Volume Control (uses AutoMirrored VolumeUp — zero deprecation warning)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.07f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.75.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(18.dp)),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Volume", tint = accentColor)
                    Slider(
                        value = volSlider,
                        onValueChange = { v -> volSlider = v },
                        onValueChangeFinished = {
                            onRemoteCommand("volume", volSlider.toDouble().coerceIn(0.0, 100.0))
                        },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = accentColor,
                            activeTrackColor = accentColor,
                            inactiveTrackColor = Color.White.copy(alpha = 0.18f),
                        ),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "${volSlider.roundToInt()}%",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPlayerSheet(
    connectDevices: List<ConnectedDeviceStatus>,
    onDismiss: () -> Unit,
    onOpenDevicesDialog: () -> Unit,
    onSelectRemoteDevice: (String?) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0B10))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
    ) {
        GlassIconButton(
            onClick = onDismiss,
            icon = Icons.Default.KeyboardArrowDown,
            contentDescription = "Close",
            containerColor = Color.White.copy(alpha = 0.09f),
            contentColor = Color.White,
            modifier = Modifier.align(Alignment.TopStart),
        )
        Column(
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF1D2240)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Headphones, null, modifier = Modifier.size(44.dp), tint = Color(0xFF8B95FF))
            }
            Text("Nothing Playing Yet", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Pick a local Hi-Res track, stream from Google Drive, or control another device.",
                color = Color.White.copy(alpha = 0.68f),
                fontSize = 13.5.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.1f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(999.dp))
                    .clickable { onOpenDevicesDialog() }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Icon(Icons.Default.Devices, null, tint = Color.White, modifier = Modifier.size(17.dp))
                Text(
                    text = if (connectDevices.isEmpty()) "Symphotific Connect" else "Linked Devices (${connectDevices.size})",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            connectDevices.take(3).forEach { dev ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .clickable { onSelectRemoteDevice(dev.deviceId) }
                        .padding(14.dp),
                ) {
                    Icon(Icons.Default.Devices, null, tint = Color(0xFF8B95FF))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dev.deviceName, color = Color.White, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            dev.trackTitle.ifBlank { if (dev.playing) "Playing" else "Idle" },
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text("Control", color = Color(0xFF8B95FF), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
