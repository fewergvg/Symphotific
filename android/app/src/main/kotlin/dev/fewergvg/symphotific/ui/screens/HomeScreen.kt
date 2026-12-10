package dev.fewergvg.symphotific.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.R
import dev.fewergvg.symphotific.model.HomeLayoutConfig
import dev.fewergvg.symphotific.model.ListeningLogEntry
import dev.fewergvg.symphotific.model.Playlist
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.components.GlassIconButton
import dev.fewergvg.symphotific.ui.components.PlaylistCoverBox
import dev.fewergvg.symphotific.ui.components.SectionHeader
import dev.fewergvg.symphotific.ui.components.TrackArtworkBox
import dev.fewergvg.symphotific.ui.components.TrackRowItem
import dev.fewergvg.symphotific.ui.theme.SymphoTheme
import java.util.Calendar

@Composable
fun HomeScreen(
    tracks: List<Track>,
    playlists: List<Playlist>,
    listeningLog: List<ListeningLogEntry>,
    homeLayout: HomeLayoutConfig,
    currentTrack: Track?,
    isPlaying: Boolean,
    customIconBitmap: ImageBitmap?,
    connectDeviceCount: Int,
    onUpdateHomeLayout: (HomeLayoutConfig) -> Unit,
    onResetHomeLayout: () -> Unit,
    onScan: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenDevicesDialog: () -> Unit,
    onPlayList: (List<Track>, Int) -> Unit,
    onPlayPlaylist: (Playlist) -> Unit,
    onOpenPlaylist: (Long) -> Unit,
    onPickPlaylistCover: (Long) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onAddTrackToPlaylist: (Long, String) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    resolveTrack: (String) -> Track?,
) {
    var editMode by remember { mutableStateOf(false) }
    val ext = SymphoTheme.colors

    val timeGreeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 18 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val sectionLabels = remember {
        mapOf(
            "hero" to "Greeting & Hero",
            "playlists" to "Playlists Shelf",
            "quick_picks" to "Quick Picks",
            "recently_played" to "Recently Played",
            "favorites" to "Liked Songs",
            "hires_tracks" to "Hi-Res Lossless Showcase",
        )
    }

    val sections = remember(homeLayout.sections) {
        val list = homeLayout.sections.toMutableList()
        val seen = list.map { it.id }.toHashSet()
        HomeLayoutConfig.DEFAULT_SECTIONS.forEach { def ->
            if (seen.add(def.id)) list += def
        }
        list
    }

    val displayedPlaylists = remember(playlists, homeLayout.pinnedPlaylistIds) {
        if (homeLayout.pinnedPlaylistIds.isEmpty()) playlists
        else {
            val byId = playlists.associateBy { it.id }
            homeLayout.pinnedPlaylistIds.mapNotNull { byId[it] }
        }
    }

    val quickPicks = remember(tracks) {
        val favs = tracks.filter { it.isFavorite }
        val hires = tracks.filter { it.isHiRes }
        val seen = HashSet<String>()
        val out = ArrayList<Track>()
        for (pool in listOf(favs, hires, tracks)) {
            for (t in pool) {
                if (out.size >= 10) break
                if (seen.add(t.path)) out += t
            }
        }
        out
    }

    val recentTracks = remember(listeningLog, tracks) {
        val trackMap = tracks.associateBy { it.path }
        val seen = HashSet<String>()
        listeningLog.mapNotNull { e ->
            if (!seen.add(e.trackPath)) null
            else trackMap[e.trackPath] ?: Track(
                path = e.trackPath,
                title = e.title,
                artist = e.artist,
                album = e.album,
                albumArtist = e.albumArtist,
                durationMs = e.durationMs,
                sampleRate = e.sampleRate,
                bitDepth = e.bitDepth,
                format = e.format.ifBlank { "AUDIO" },
                coverUri = e.coverPath,
            )
        }.take(10)
    }

    val favTracks = remember(tracks) { tracks.filter { it.isFavorite }.take(10) }
    val hiResTracks = remember(tracks) { tracks.filter { it.isHiRes }.take(12) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Editorial Top Header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            val iconShape = RoundedCornerShape(12.dp)
            if (customIconBitmap != null) {
                Image(
                    bitmap = customIconBitmap,
                    contentDescription = "Symphotific",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(iconShape).border(0.75.dp, ext.cardBorder, iconShape),
                )
            } else {
                Image(
                    painter = painterResource(R.drawable.symphotific_base_icon),
                    contentDescription = "Symphotific",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(40.dp).clip(iconShape).border(0.75.dp, ext.cardBorder, iconShape),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = timeGreeting,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "Symphotific Hi-Res",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassIconButton(
                    onClick = onOpenDevicesDialog,
                    icon = Icons.Default.Devices,
                    contentDescription = "Connected devices",
                    badgeCount = connectDeviceCount,
                )
                GlassIconButton(
                    onClick = onOpenLog,
                    icon = Icons.Default.History,
                    contentDescription = "Listening Log",
                )
                GlassIconButton(
                    onClick = onScan,
                    icon = Icons.Default.Refresh,
                    contentDescription = "Rescan library",
                )
                GlassIconButton(
                    onClick = { editMode = !editMode },
                    icon = if (editMode) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = if (editMode) "Done editing" else "Customize Home",
                    active = editMode,
                )
            }
        }

        if (editMode) {
            val editShape = RoundedCornerShape(20.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(editShape)
                    .background(ext.surfaceElevated)
                    .border(0.75.dp, ext.cardBorder, editShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Customize Home Screen", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = onResetHomeLayout) {
                        Icon(Icons.Default.RestartAlt, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
                OutlinedTextField(
                    value = homeLayout.customHeading,
                    onValueChange = { onUpdateHomeLayout(homeLayout.copy(customHeading = it)) },
                    label = { Text("Custom Home Heading (blank = default)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show Library Stats Banner", modifier = Modifier.weight(1f))
                    Switch(
                        checked = homeLayout.showHeroStats,
                        onCheckedChange = { onUpdateHomeLayout(homeLayout.copy(showHeroStats = it)) },
                    )
                }
                HorizontalDivider(color = ext.cardBorder)
                Text("Sections Order & Visibility", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                sections.forEachIndexed { idx, sec ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(sectionLabels[sec.id] ?: sec.id, modifier = Modifier.weight(1f), fontSize = 13.sp)
                        IconButton(enabled = idx > 0, onClick = {
                            val next = sections.toMutableList()
                            val item = next.removeAt(idx)
                            next.add(idx - 1, item)
                            onUpdateHomeLayout(homeLayout.copy(sections = next))
                        }) {
                            Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                        IconButton(enabled = idx < sections.lastIndex, onClick = {
                            val next = sections.toMutableList()
                            val item = next.removeAt(idx)
                            next.add(idx + 1, item)
                            onUpdateHomeLayout(homeLayout.copy(sections = next))
                        }) {
                            Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            val next = sections.map {
                                if (it.id == sec.id) it.copy(visible = !it.visible) else it
                            }
                            onUpdateHomeLayout(homeLayout.copy(sections = next))
                        }) {
                            Icon(
                                if (sec.visible) Icons.Default.Visibility else Icons.Default.VisibilityOff,
                                contentDescription = "Toggle visibility",
                                tint = if (sec.visible) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (playlists.isNotEmpty()) {
                    HorizontalDivider(color = ext.cardBorder)
                    Text(
                        "Pinned Playlists (${if (homeLayout.pinnedPlaylistIds.isEmpty()) "Showing All" else "${homeLayout.pinnedPlaylistIds.size} pinned"})",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.sp,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(playlists) { pl ->
                            val pinned = pl.id in homeLayout.pinnedPlaylistIds
                            FilterChip(
                                selected = pinned,
                                onClick = {
                                    val nextPinned = if (pinned) {
                                        homeLayout.pinnedPlaylistIds.filterNot { it == pl.id }
                                    } else {
                                        homeLayout.pinnedPlaylistIds + pl.id
                                    }
                                    onUpdateHomeLayout(homeLayout.copy(pinnedPlaylistIds = nextPinned))
                                },
                                label = { Text(pl.name) },
                            )
                        }
                    }
                }
            }
        }

        sections.filter { it.visible }.forEach { sec ->
            when (sec.id) {
                "hero" -> {
                    val heroShape = RoundedCornerShape(22.dp)
                    val heroBrush = if (ext.isDark) {
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF21264D), Color(0xFF131625), Color(0xFF181523))
                        )
                    } else {
                        Brush.linearGradient(
                            colors = listOf(Color(0xFFE7EAFF), Color(0xFFF3F4FC))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(heroShape)
                            .background(heroBrush)
                            .border(0.75.dp, ext.cardBorder, heroShape)
                            .padding(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = homeLayout.customHeading.trim().ifEmpty { "Your Audiophile Sanctuary" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (ext.isDark) Color.White else MaterialTheme.colorScheme.onBackground,
                            )
                            if (homeLayout.showHeroStats) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HeroStatPill("${tracks.size} Tracks", ext.isDark)
                                    HeroStatPill("${hiResTracks.size} Hi-Res", ext.isDark, highlight = hiResTracks.isNotEmpty())
                                    HeroStatPill("${playlists.size} Playlists", ext.isDark)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    enabled = tracks.isNotEmpty(),
                                    onClick = { onPlayList(tracks.shuffled(), 0) },
                                    shape = RoundedCornerShape(999.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ext.hiResGold,
                                        contentColor = Color(0xFF1A120B),
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Shuffle All", fontWeight = FontWeight.Bold)
                                }
                                FilledTonalButton(
                                    onClick = onOpenLog,
                                    shape = RoundedCornerShape(999.dp),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                ) {
                                    Icon(Icons.Default.History, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Log", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }

                "playlists" -> {
                    if (displayedPlaylists.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = if (homeLayout.pinnedPlaylistIds.isEmpty()) "Your Playlists" else "Pinned Playlists",
                                subtitle = "${displayedPlaylists.size} collections",
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                items(displayedPlaylists) { pl ->
                                    val mosaicUris = remember(pl.id, pl.trackPaths) {
                                        pl.trackPaths.take(6).mapNotNull { p ->
                                            resolveTrack(p)?.let { it.coverUri to it.path }
                                        }
                                    }
                                    Column(
                                        modifier = Modifier
                                            .width(148.dp)
                                            .clickable { onOpenPlaylist(pl.id) },
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Box(modifier = Modifier.size(148.dp)) {
                                            PlaylistCoverBox(
                                                coverPath = pl.coverPath,
                                                fallbackCoverUris = mosaicUris,
                                                size = 148.dp,
                                                cornerRadius = 18.dp,
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.BottomEnd)
                                                    .padding(8.dp)
                                                    .size(36.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                                    .clickable { onPlayPlaylist(pl) },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.PlayArrow,
                                                    contentDescription = "Play playlist",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                            }
                                            if (editMode) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(8.dp)
                                                        .size(30.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.65f))
                                                        .clickable { onPickPlaylistCover(pl.id) },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Image,
                                                        contentDescription = "Set cover",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        }
                                        Column {
                                            Text(
                                                text = pl.name,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                text = "${pl.trackCount} tracks",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                "quick_picks" -> {
                    if (quickPicks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Quick Picks",
                                actionLabel = "Play all",
                                onAction = { onPlayList(quickPicks, 0) },
                            )
                            val cardShape = RoundedCornerShape(18.dp)
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(cardShape)
                                    .background(ext.surfaceElevated)
                                    .border(0.75.dp, ext.cardBorder, cardShape)
                                    .padding(vertical = 4.dp),
                            ) {
                                quickPicks.take(5).forEachIndexed { idx, t ->
                                    TrackRowItem(
                                        track = t,
                                        isActive = currentTrack?.path == t.path,
                                        isPlaying = isPlaying,
                                        playlists = playlists,
                                        onPlay = { onPlayList(quickPicks, idx) },
                                        onToggleFav = { onToggleFavorite(t.path) },
                                        onAddToPlaylist = { pid -> onAddTrackToPlaylist(pid, t.path) },
                                        onPlayNext = { onPlayNext(t) },
                                        onAddToQueue = { onAddToQueue(t) },
                                    )
                                }
                            }
                        }
                    }
                }

                "recently_played" -> {
                    if (recentTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "Recently Played",
                                actionLabel = "Play all",
                                onAction = { onPlayList(recentTracks, 0) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(recentTracks) { idx, t ->
                                    HomeArtworkCard(
                                        track = t,
                                        isActive = currentTrack?.path == t.path,
                                        isPlaying = isPlaying,
                                        onClick = { onPlayList(recentTracks, idx) },
                                    )
                                }
                            }
                        }
                    }
                }

                "favorites" -> {
                    if (favTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "Liked Songs",
                                actionLabel = "Play all",
                                onAction = { onPlayList(favTracks, 0) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(favTracks) { idx, t ->
                                    HomeArtworkCard(
                                        track = t,
                                        isActive = currentTrack?.path == t.path,
                                        isPlaying = isPlaying,
                                        onClick = { onPlayList(favTracks, idx) },
                                    )
                                }
                            }
                        }
                    }
                }

                "hires_tracks" -> {
                    if (hiResTracks.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "Hi-Res Lossless",
                                subtitle = "24-bit & High Sample Rate",
                                actionLabel = "Play all",
                                onAction = { onPlayList(hiResTracks, 0) },
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(hiResTracks) { idx, t ->
                                    HomeArtworkCard(
                                        track = t,
                                        isActive = currentTrack?.path == t.path,
                                        isPlaying = isPlaying,
                                        onClick = { onPlayList(hiResTracks, idx) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    isDark: Boolean,
    highlight: Boolean = false,
) {
    val ext = SymphoTheme.colors
    val bg = when {
        highlight -> ext.hiResGoldContainer
        isDark -> Color.White.copy(alpha = 0.09f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    val fg = when {
        highlight -> ext.hiResGold
        isDark -> Color.White.copy(alpha = 0.88f)
        else -> MaterialTheme.colorScheme.onBackground
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun HomeArtworkCard(
    track: Track,
    isActive: Boolean,
    isPlaying: Boolean,
    onClick: () -> Unit,
) {
    val ext = SymphoTheme.colors
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable { onClick() },
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Box(modifier = Modifier.size(142.dp)) {
            TrackArtworkBox(
                track = track,
                size = 142.dp,
                cornerRadius = 18.dp,
                isPlaying = isPlaying,
                isActive = isActive,
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (track.isHiRes) Color(0xDD281B10) else Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
            ) {
                Text(
                    text = if (track.isHiRes) "HI-RES" else track.format.ifBlank { "AUDIO" },
                    color = if (track.isHiRes) ext.hiResGold else Color.White,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
        Column {
            Text(
                text = track.title,
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
