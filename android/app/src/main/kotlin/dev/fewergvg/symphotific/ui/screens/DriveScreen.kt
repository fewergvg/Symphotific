package dev.fewergvg.symphotific.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.cloud.GoogleClientCredentials
import dev.fewergvg.symphotific.model.AppSettings
import dev.fewergvg.symphotific.model.DownloadProgress
import dev.fewergvg.symphotific.model.DriveItem
import dev.fewergvg.symphotific.model.DriveStatus
import dev.fewergvg.symphotific.model.Playlist
import dev.fewergvg.symphotific.ui.FolderCrumb
import dev.fewergvg.symphotific.ui.components.GlassIconButton
import dev.fewergvg.symphotific.ui.components.PlaylistPickerDropdown
import dev.fewergvg.symphotific.ui.components.SymphoSearchPill
import dev.fewergvg.symphotific.ui.theme.SymphoTheme

@Composable
fun DriveScreen(
    settings: AppSettings,
    status: DriveStatus,
    authBusy: Boolean,
    authError: String?,
    authNotice: String?,
    breadcrumbs: List<FolderCrumb>,
    items: List<DriveItem>,
    loading: Boolean,
    syncingLog: Boolean,
    buffering: DownloadProgress?,
    playlists: List<Playlist>,
    onParseCredentials: (String) -> Result<GoogleClientCredentials>,
    onSignIn: (String, String) -> Unit,
    onSignOut: () -> Unit,
    onClearCache: () -> Unit,
    onRefresh: (String?) -> Unit,
    onOpenFolder: (DriveItem) -> Unit,
    onBreadcrumb: (Int) -> Unit,
    onPlayItems: (List<DriveItem>, Int) -> Unit,
    onQueueItems: (List<DriveItem>) -> Unit,
    onAddFolderToPlaylist: (String, String, Long?, String?) -> Unit,
    onAddItemsToPlaylist: (List<DriveItem>, Long?, String?) -> Unit,
    onSyncLog: () -> Unit,
) {
    var credsJson by remember { mutableStateOf("") }
    var clientId by remember(settings.gdriveClientId) { mutableStateOf(settings.gdriveClientId) }
    var clientSecret by remember(settings.gdriveClientSecret) { mutableStateOf(settings.gdriveClientSecret) }
    var search by remember { mutableStateOf("") }
    var currentFolderMenu by remember { mutableStateOf(false) }
    val ext = SymphoTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.Cloud, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Google Drive", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = if (status.connected) {
                        "${status.userEmail ?: "Signed in"} • ${status.lastSyncedCount ?: 0} synced plays"
                    } else {
                        "Stream Hi-Res audio & auto-sync across devices"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (status.connected) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassIconButton(
                        onClick = { if (!loading) onRefresh(search.ifBlank { null }) },
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh Drive",
                    )
                    GlassIconButton(
                        onClick = { if (!syncingLog) onSyncLog() },
                        icon = Icons.Default.Sync,
                        contentDescription = "Sync Log",
                    )
                    GlassIconButton(
                        onClick = onSignOut,
                        icon = Icons.Default.CloudOff,
                        contentDescription = "Sign out",
                    )
                }
            }
        }

        if (buffering != null) {
            Spacer(Modifier.height(10.dp))
            val bufShape = RoundedCornerShape(14.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(bufShape)
                    .background(ext.surfaceElevated)
                    .border(0.75.dp, ext.cardBorder, bufShape)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text("Buffering: ${buffering.name}", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val pct = if (buffering.totalBytes > 0) buffering.downloadedBytes.toFloat() / buffering.totalBytes.toFloat() else 0.4f
                LinearProgressIndicator(
                    progress = { pct.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(999.dp)),
                )
            }
        }

        if (!status.connected) {
            Spacer(Modifier.height(16.dp))
            val cardShape = RoundedCornerShape(22.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(ext.surfaceElevated)
                    .border(0.75.dp, ext.cardBorder, cardShape)
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Sign in with Google", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Paste your Desktop OAuth credentials.json (same file used on Linux Symphotific) or enter your Client ID & Secret, then tap Sign in.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = credsJson,
                    onValueChange = { raw ->
                        credsJson = raw
                        if (raw.trim().startsWith("{")) {
                            onParseCredentials(raw).onSuccess {
                                clientId = it.clientId
                                clientSecret = it.clientSecret
                            }
                        }
                    },
                    label = { Text("Paste credentials.json (optional)") },
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = clientId,
                    onValueChange = { clientId = it },
                    label = { Text("Google OAuth Client ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = clientSecret,
                    onValueChange = { clientSecret = it },
                    label = { Text("Google OAuth Client Secret") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    enabled = !authBusy && (clientId.isNotBlank() || status.hasOauthClient),
                    onClick = { onSignIn(clientId, clientSecret) },
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                ) {
                    if (authBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Waiting for Google Sign-In...")
                    } else {
                        Text("Sign in with Google", fontWeight = FontWeight.Bold)
                    }
                }
                if (!authNotice.isNullOrBlank()) {
                    Text(
                        text = authNotice,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                if (!authError.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = authError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
            return
        }

        Spacer(Modifier.height(12.dp))
        // Sleek Breadcrumb Bar
        LazyRow(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(breadcrumbs) { idx, crumb ->
                val isLast = idx == breadcrumbs.lastIndex
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLast) MaterialTheme.colorScheme.primaryContainer else ext.surfaceSubtle,
                    modifier = Modifier.clickable { onBreadcrumb(idx) },
                ) {
                    Text(
                        text = crumb.name,
                        fontSize = 12.sp,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Medium,
                        color = if (isLast) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                if (!isLast) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SymphoSearchPill(
                value = search,
                onValueChange = { search = it },
                placeholder = "Search Drive audio...",
                modifier = Modifier.weight(1f),
            )
            GlassIconButton(
                onClick = { onRefresh(search.ifBlank { null }) },
                icon = Icons.Default.Search,
                contentDescription = "Search Drive",
            )
            GlassIconButton(
                onClick = onClearCache,
                icon = Icons.Default.Delete,
                contentDescription = "Clear Drive cache",
            )
        }

        val currentFolder = breadcrumbs.last()
        val folders = items.filter { it.isFolder }
        val audioFiles = items.filter { !it.isFolder }

        if (audioFiles.isNotEmpty() || items.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                if (audioFiles.isNotEmpty()) {
                    Button(
                        onClick = { onPlayItems(audioFiles, 0) },
                        shape = RoundedCornerShape(999.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Icon(Icons.Default.PlayArrow, null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play (${audioFiles.size})", fontWeight = FontWeight.SemiBold)
                    }
                }
                if (items.isNotEmpty()) {
                    Box {
                        FilledTonalButton(
                            onClick = { currentFolderMenu = true },
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Default.CreateNewFolder, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Save Folder to Playlist")
                        }
                        PlaylistPickerDropdown(
                            expanded = currentFolderMenu,
                            onDismiss = { currentFolderMenu = false },
                            suggestedName = currentFolder.name,
                            playlists = playlists,
                            onSelect = { pid, newName ->
                                onAddFolderToPlaylist(currentFolder.id, currentFolder.name, pid, newName)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(folders) { folder ->
                    var folderMenu by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(16.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(ext.surfaceElevated)
                            .border(0.75.dp, ext.cardBorder, shape)
                            .clickable { onOpenFolder(folder) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Folder, null, tint = MaterialTheme.colorScheme.primary)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = folder.name,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box {
                            IconButton(onClick = { folderMenu = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add folder to playlist", modifier = Modifier.size(19.dp))
                            }
                            PlaylistPickerDropdown(
                                expanded = folderMenu,
                                onDismiss = { folderMenu = false },
                                suggestedName = folder.name,
                                playlists = playlists,
                                onSelect = { pid, newName ->
                                    onAddFolderToPlaylist(folder.id, folder.name, pid, newName)
                                },
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                itemsIndexed(audioFiles) { idx, file ->
                    var fileMenu by remember { mutableStateOf(false) }
                    val shape = RoundedCornerShape(14.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(ext.surfaceElevated)
                            .border(0.75.dp, ext.cardBorder, shape)
                            .clickable { onPlayItems(audioFiles, idx) }
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (file.cached) ext.bitPerfectContainer else ext.surfaceSubtle),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = file.extensionLabel().take(4),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (file.cached) ext.bitPerfectGreen else MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = file.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            )
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "${"%.1f".format(file.size / (1024f * 1024f))} MB",
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (file.cached) {
                                    Surface(shape = RoundedCornerShape(999.dp), color = ext.bitPerfectContainer) {
                                        Text(
                                            text = "Cached",
                                            color = ext.bitPerfectGreen,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = { onQueueItems(listOf(file)) }, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "Queue", modifier = Modifier.size(19.dp))
                        }
                        Box {
                            IconButton(onClick = { fileMenu = true }, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Default.Add, contentDescription = "Add to playlist", modifier = Modifier.size(19.dp))
                            }
                            PlaylistPickerDropdown(
                                expanded = fileMenu,
                                onDismiss = { fileMenu = false },
                                suggestedName = currentFolder.name,
                                playlists = playlists,
                                onSelect = { pid, newName ->
                                    onAddItemsToPlaylist(listOf(file), pid, newName)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
