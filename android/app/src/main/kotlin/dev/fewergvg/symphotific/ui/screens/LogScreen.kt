package dev.fewergvg.symphotific.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.fewergvg.symphotific.model.DriveStatus
import dev.fewergvg.symphotific.model.ListeningLogEntry
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.components.GlassIconButton
import dev.fewergvg.symphotific.ui.components.TrackArtworkBox
import dev.fewergvg.symphotific.ui.theme.SymphoTheme
import java.text.DateFormat
import java.util.Date

@Composable
fun LogScreen(
    entries: List<ListeningLogEntry>,
    driveStatus: DriveStatus,
    syncing: Boolean,
    onBack: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenDrive: () -> Unit,
    onPlayEntry: (ListeningLogEntry) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onExport: (String) -> Unit,
) {
    var exportMenu by remember { mutableStateOf(false) }
    val ext = SymphoTheme.colors

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            GlassIconButton(
                onClick = onBack,
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Listening Log", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "${entries.size} plays" + if (driveStatus.connected) " • ${driveStatus.userEmail ?: "Synced"}" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (driveStatus.connected) {
                GlassIconButton(
                    onClick = { if (!syncing) onSyncNow() },
                    icon = Icons.Default.Sync,
                    contentDescription = "Sync now",
                )
                Spacer(Modifier.width(8.dp))
            } else {
                OutlinedButton(
                    onClick = onOpenDrive,
                    shape = RoundedCornerShape(999.dp),
                ) {
                    Text("Sign in", fontSize = 12.5.sp)
                }
                Spacer(Modifier.width(8.dp))
            }
            Box {
                GlassIconButton(
                    onClick = { exportMenu = true },
                    icon = Icons.Default.Share,
                    contentDescription = "Export log",
                )
                DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                    listOf(
                        "csv" to "Export CSV",
                        "json" to "Export JSON",
                        "md" to "Export Markdown",
                        "m3u8" to "Export M3U8",
                    ).forEach { (fmt, label) ->
                        DropdownMenuItem(
                            text = { Text(label) },
                            onClick = {
                                exportMenu = false
                                onExport(fmt)
                            },
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            items(entries, key = { "${it.id}_${it.playedAt}_${it.trackPath}" }) { e ->
                val trackProxy = remember(e.trackPath, e.title, e.coverPath) {
                    Track(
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
                }
                val shape = RoundedCornerShape(16.dp)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(shape)
                        .background(ext.surfaceElevated)
                        .border(0.75.dp, ext.cardBorder, shape)
                        .clickable { onPlayEntry(e) }
                        .padding(horizontal = 10.dp, vertical = 9.dp),
                ) {
                    TrackArtworkBox(track = trackProxy, size = 46.dp, cornerRadius = 11.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(e.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp)
                        Text(
                            text = "${e.artist} • ${DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(e.playedAt * 1000L))}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (e.bitPerfect) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ext.bitPerfectContainer,
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            Text(
                                text = "Bit-Perfect",
                                color = ext.bitPerfectGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                    IconButton(onClick = { onDeleteEntry(e.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
