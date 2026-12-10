package dev.fewergvg.symphotific.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.data.SymphotificDatabase
import dev.fewergvg.symphotific.model.Playlist
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.components.GlassIconButton
import dev.fewergvg.symphotific.ui.components.PlaylistCoverBox
import dev.fewergvg.symphotific.ui.components.SegmentedPillBar
import dev.fewergvg.symphotific.ui.components.SymphoSearchPill
import dev.fewergvg.symphotific.ui.components.TrackRowItem
import dev.fewergvg.symphotific.ui.theme.SymphoTheme

@Composable
fun LibraryScreen(
    tracks: List<Track>,
    playlists: List<Playlist>,
    initialSelectedPlaylistId: Long?,
    onConsumedInitialPlaylist: () -> Unit,
    currentTrack: Track?,
    isPlaying: Boolean,
    connectDeviceCount: Int,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onScan: () -> Unit,
    onOpenLog: () -> Unit,
    onOpenDevicesDialog: () -> Unit,
    onPlayList: (List<Track>, Int) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDeletePlaylist: (Long) -> Unit,
    onRenamePlaylist: (Long, String) -> Unit,
    onPickPlaylistCover: (Long) -> Unit,
    onResetPlaylistCover: (Long) -> Unit,
    onAddTrackToPlaylist: (Long, String) -> Unit,
    onRemoveTrackFromPlaylist: (Long, String) -> Unit,
    onPlayPlaylist: (Playlist, Int) -> Unit,
    onPlayNext: (Track) -> Unit,
    onAddToQueue: (Track) -> Unit,
    resolveTrack: (String) -> Track?,
) {
    var subTab by remember { mutableIntStateOf(0) } // 0 Songs, 1 Playlists
    var sortMode by remember { mutableIntStateOf(0) } // 0 Title, 1 Artist, 2 Hi-Res
    var search by remember { mutableStateOf("") }
    var selectedPlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf<Playlist?>(null) }
    val ext = SymphoTheme.colors

    LaunchedEffect(initialSelectedPlaylistId, playlists) {
        if (initialSelectedPlaylistId != null) {
            val found = playlists.firstOrNull { it.id == initialSelectedPlaylistId }
            if (found != null) {
                selectedPlaylist = found
                subTab = 1
            }
            onConsumedInitialPlaylist()
        }
    }

    val syncedSelectedPlaylist = selectedPlaylist?.let { sp ->
        playlists.firstOrNull { it.id == sp.id } ?: sp
    }

    if (syncedSelectedPlaylist != null) {
        BackHandler { selectedPlaylist = null }
        val plTracks = syncedSelectedPlaylist.trackPaths.mapNotNull(resolveTrack)
        val mosaicUris = remember(syncedSelectedPlaylist.id, syncedSelectedPlaylist.trackPaths) {
            plTracks.take(6).map { it.coverUri to it.path }
        }
        Column(modifier = Modifier.fillMaxSize()) {
            // Hero playlist header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                MaterialTheme.colorScheme.background,
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        GlassIconButton(
                            onClick = { selectedPlaylist = null },
                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                        Spacer(Modifier.weight(1f))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassIconButton(
                                onClick = { showRenameDialog = syncedSelectedPlaylist },
                                icon = Icons.Default.Edit,
                                contentDescription = "Rename playlist",
                            )
                            GlassIconButton(
                                onClick = {
                                    onDeletePlaylist(syncedSelectedPlaylist.id)
                                    selectedPlaylist = null
                                },
                                icon = Icons.Default.Delete,
                                contentDescription = "Delete playlist",
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(modifier = Modifier.clickable { onPickPlaylistCover(syncedSelectedPlaylist.id) }) {
                            PlaylistCoverBox(
                                coverPath = syncedSelectedPlaylist.coverPath,
                                fallbackCoverUris = mosaicUris,
                                size = 118.dp,
                                cornerRadius = 20.dp,
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.65f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Image, null, tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "PLAYLIST",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = syncedSelectedPlaylist.name,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${plTracks.size} tracks",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            Button(
                                enabled = plTracks.isNotEmpty(),
                                onClick = { onPlayPlaylist(syncedSelectedPlaylist, 0) },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Play All")
                            }
                        }
                        item {
                            FilledTonalButton(
                                enabled = plTracks.isNotEmpty(),
                                onClick = { onPlayList(plTracks.shuffled(), 0) },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Shuffle")
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = { onPickPlaylistCover(syncedSelectedPlaylist.id) },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Icon(Icons.Default.Image, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (syncedSelectedPlaylist.coverPath != null) "Cover" else "Set Cover")
                            }
                        }
                        if (syncedSelectedPlaylist.coverPath != null) {
                            item {
                                IconButton(onClick = { onResetPlaylistCover(syncedSelectedPlaylist.id) }) {
                                    Icon(Icons.Default.RestartAlt, contentDescription = "Reset cover")
                                }
                            }
                        }
                    }
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(plTracks) { idx, t ->
                    val isActive = SymphotificDatabase.gdriveUriToTrack(t.path)?.let {
                        currentTrack?.path?.contains(t.path.removePrefix("gdrive://").substringBefore('/')) == true
                    } ?: (currentTrack?.path == t.path)
                    TrackRowItem(
                        track = t,
                        isActive = isActive,
                        isPlaying = isPlaying,
                        playlists = playlists,
                        onPlay = { onPlayList(plTracks, idx) },
                        onToggleFav = { onToggleFavorite(t.path) },
                        onAddToPlaylist = { pid -> onAddTrackToPlaylist(pid, t.path) },
                        onPlayNext = { onPlayNext(t) },
                        onAddToQueue = { onAddToQueue(t) },
                        onRemoveFromPlaylist = { onRemoveTrackFromPlaylist(syncedSelectedPlaylist.id, t.path) },
                    )
                }
            }
        }

        if (showRenameDialog != null) {
            val targetPl = showRenameDialog!!
            var editName by remember(targetPl.id) { mutableStateOf(targetPl.name) }
            AlertDialog(
                onDismissRequest = { showRenameDialog = null },
                title = { Text("Rename Playlist") },
                text = {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        singleLine = true,
                    )
                },
                confirmButton = {
                    Button(onClick = {
                        if (editName.isNotBlank()) {
                            onRenamePlaylist(targetPl.id, editName)
                            showRenameDialog = null
                        }
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showRenameDialog = null }) { Text("Cancel") } },
            )
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Library", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${tracks.size} songs • ${playlists.size} playlists",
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
            }
        }

        Spacer(Modifier.height(12.dp))
        SegmentedPillBar(
            options = listOf("Songs (${tracks.size})", "Playlists (${playlists.size})"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))
        SymphoSearchPill(
            value = search,
            onValueChange = { search = it },
            placeholder = if (subTab == 0) "Search songs, artists, albums..." else "Search playlists...",
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(10.dp))

        if (!hasPermission && subTab == 0) {
            val cardShape = RoundedCornerShape(18.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ext.surfaceElevated)
                    .border(0.75.dp, ext.cardBorder, cardShape)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Audio Permission Needed", fontWeight = FontWeight.Bold)
                Text(
                    "Grant audio permission to scan FLAC/Hi-Res songs on this device (or stream from Google Drive).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Button(onClick = onRequestPermission, shape = RoundedCornerShape(999.dp)) {
                    Text("Grant Audio Access")
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        if (subTab == 0) {
            val q = search.trim().lowercase()
            val filtered = remember(tracks, q, sortMode) {
                val base = tracks.filter {
                    q.isEmpty() || it.title.lowercase().contains(q) || it.artist.lowercase().contains(q) || it.album.lowercase().contains(q)
                }
                when (sortMode) {
                    1 -> base.sortedBy { it.artist.lowercase() }
                    2 -> base.filter { it.isHiRes }
                    else -> base
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 8.dp),
            ) {
                item {
                    FilledTonalButton(
                        enabled = filtered.isNotEmpty(),
                        onClick = { onPlayList(filtered, 0) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play", fontSize = 12.5.sp)
                    }
                }
                item {
                    FilledTonalButton(
                        enabled = filtered.isNotEmpty(),
                        onClick = { onPlayList(filtered.shuffled(), 0) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Shuffle", fontSize = 12.5.sp)
                    }
                }
                item {
                    FilterChip(
                        selected = sortMode == 0,
                        onClick = { sortMode = 0 },
                        label = { Text("Title", fontSize = 12.sp) },
                    )
                }
                item {
                    FilterChip(
                        selected = sortMode == 1,
                        onClick = { sortMode = 1 },
                        label = { Text("Artist", fontSize = 12.sp) },
                    )
                }
                item {
                    FilterChip(
                        selected = sortMode == 2,
                        onClick = { sortMode = 2 },
                        label = { Text("Hi-Res", fontSize = 12.sp) },
                    )
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.weight(1f),
            ) {
                itemsIndexed(filtered) { idx, t ->
                    TrackRowItem(
                        track = t,
                        isActive = currentTrack?.path == t.path,
                        isPlaying = isPlaying,
                        playlists = playlists,
                        onPlay = { onPlayList(filtered, idx) },
                        onToggleFav = { onToggleFavorite(t.path) },
                        onAddToPlaylist = { pid -> onAddTrackToPlaylist(pid, t.path) },
                        onPlayNext = { onPlayNext(t) },
                        onAddToQueue = { onAddToQueue(t) },
                    )
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
            ) {
                Text(
                    text = "${playlists.size} playlists",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalButton(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(999.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Playlist", fontSize = 12.5.sp)
                }
            }

            val q = search.trim().lowercase()
            val filteredPl = playlists.filter { q.isEmpty() || it.name.lowercase().contains(q) }

            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(filteredPl, key = { it.id }) { pl ->
                    val mosaicUris = remember(pl.id, pl.trackPaths) {
                        pl.trackPaths.take(6).mapNotNull { p ->
                            resolveTrack(p)?.let { it.coverUri to it.path }
                        }
                    }
                    val cardShape = RoundedCornerShape(18.dp)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(cardShape)
                            .background(ext.surfaceElevated)
                            .border(0.75.dp, ext.cardBorder, cardShape)
                            .clickable { selectedPlaylist = pl }
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            PlaylistCoverBox(
                                coverPath = pl.coverPath,
                                fallbackCoverUris = mosaicUris,
                                size = 148.dp,
                                cornerRadius = 14.dp,
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                                    .clickable { onPickPlaylistCover(pl.id) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.Image, "Set cover", tint = Color.White, modifier = Modifier.size(15.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(6.dp)
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                                    .clickable { onPlayPlaylist(pl, 0) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.PlayArrow, "Play", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(19.dp))
                            }
                        }
                        Column {
                            Text(pl.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${pl.trackCount} tracks", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var newName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Create Playlist") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Playlist name") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) {
                        onCreatePlaylist(newName)
                        showCreateDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } },
        )
    }
}
