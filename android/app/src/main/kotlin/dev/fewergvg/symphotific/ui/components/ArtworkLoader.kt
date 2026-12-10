package dev.fewergvg.symphotific.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.fewergvg.symphotific.model.Track
import dev.fewergvg.symphotific.ui.theme.SymphoTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs

@Immutable
data class LoadedArtwork(
    val bitmap: ImageBitmap,
    val accentColor: Color,
)

object ArtworkCache {
    private val cache = LruCache<String, LoadedArtwork>(96)

    fun key(coverUri: String?, filePath: String?, maxSizePx: Int): String =
        "${coverUri.orEmpty()}|${filePath.orEmpty()}|$maxSizePx"

    fun get(key: String): LoadedArtwork? = cache.get(key)

    fun put(key: String, value: LoadedArtwork) {
        cache.put(key, value)
    }
}

private val FALLBACK_GRADIENTS: List<Pair<Color, Color>> = listOf(
    Color(0xFF39428C) to Color(0xFF1A1E46),
    Color(0xFF7B3B62) to Color(0xFF2D162C),
    Color(0xFF1F655E) to Color(0xFF0E2C2D),
    Color(0xFF8B5332) to Color(0xFF341E15),
    Color(0xFF473782) to Color(0xFF1D173A),
    Color(0xFF2B5982) to Color(0xFF12253B),
)

fun deterministicGradientFor(seed: String): Pair<Color, Color> {
    val idx = abs(seed.hashCode()) % FALLBACK_GRADIENTS.size
    return FALLBACK_GRADIENTS[idx]
}

private fun calculateInSampleSize(width: Int, height: Int, maxSizePx: Int): Int {
    if (width <= maxSizePx && height <= maxSizePx) return 1
    var inSample = 1
    while ((width / inSample) > maxSizePx || (height / inSample) > maxSizePx) {
        inSample *= 2
    }
    return inSample.coerceAtLeast(1)
}

private fun decodeScaledBytes(bytes: ByteArray, maxSizePx: Int): Bitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
}

private fun decodeScaledFile(path: String, maxSizePx: Int): Bitmap? {
    val f = File(path)
    if (!f.exists() || !f.isFile) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    val opts = BitmapFactory.Options().apply {
        inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
    }
    return BitmapFactory.decodeFile(path, opts)
}

private fun extractAccentColor(bitmap: Bitmap): Color {
    val fallback = Color(0xFFF6B888)
    val scaled = runCatching { Bitmap.createScaledBitmap(bitmap, 20, 20, true) }.getOrNull() ?: return fallback
    var bestScore = -1f
    var bestColorInt = 0
    val hsv = FloatArray(3)
    for (y in 0 until scaled.height) {
        for (x in 0 until scaled.width) {
            val px = scaled.getPixel(x, y)
            if (android.graphics.Color.alpha(px) < 180) continue
            android.graphics.Color.colorToHSV(px, hsv)
            val sat = hsv[1]
            val value = hsv[2]
            if (sat < 0.14f || value < 0.15f) continue
            val lumWeight = if (value in 0.28f..0.82f) 1.25f else 0.55f
            val score = sat * value * lumWeight
            if (score > bestScore) {
                bestScore = score
                bestColorInt = px
            }
        }
    }
    if (scaled !== bitmap) {
        scaled.recycle()
    }
    if (bestScore <= 0f) return fallback
    android.graphics.Color.colorToHSV(bestColorInt, hsv)
    if (hsv[2] < 0.62f) {
        hsv[2] = (hsv[2] + 0.24f).coerceAtMost(0.88f)
    }
    hsv[1] = hsv[1].coerceIn(0.32f, 0.85f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

suspend fun loadArtworkBitmap(
    context: Context,
    coverUri: String?,
    filePath: String?,
    maxSizePx: Int,
): LoadedArtwork? {
    val cacheKey = ArtworkCache.key(coverUri, filePath, maxSizePx)
    ArtworkCache.get(cacheKey)?.let { return it }

    return withContext(Dispatchers.IO) {
        ArtworkCache.get(cacheKey)?.let { return@withContext it }

        var bitmap: Bitmap? = null

        if (!coverUri.isNullOrBlank()) {
            when {
                coverUri.startsWith("/") -> {
                    bitmap = runCatching { decodeScaledFile(coverUri, maxSizePx) }.getOrNull()
                }
                coverUri.startsWith("content://") -> {
                    val bytes = runCatching {
                        context.contentResolver.openInputStream(Uri.parse(coverUri))?.use { it.readBytes() }
                    }.getOrNull()
                    if (bytes != null) {
                        bitmap = runCatching { decodeScaledBytes(bytes, maxSizePx) }.getOrNull()
                    }
                }
            }
        }

        if (bitmap == null && !filePath.isNullOrBlank() &&
            !filePath.startsWith("gdrive://") &&
            !filePath.startsWith("content://")
        ) {
            val file = File(filePath)
            if (file.exists() && file.isFile) {
                val embedded = runCatching {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(filePath)
                        retriever.embeddedPicture
                    } finally {
                        runCatching { retriever.release() }
                    }
                }.getOrNull()
                if (embedded != null) {
                    bitmap = runCatching { decodeScaledBytes(embedded, maxSizePx) }.getOrNull()
                }
            }
        }

        val bmp = bitmap ?: return@withContext null
        val loaded = LoadedArtwork(
            bitmap = bmp.asImageBitmap(),
            accentColor = extractAccentColor(bmp),
        )
        ArtworkCache.put(cacheKey, loaded)
        loaded
    }
}

@Composable
fun rememberTrackArtwork(
    coverUri: String?,
    filePath: String?,
    sizePx: Int = 256,
): LoadedArtwork? {
    val context = LocalContext.current
    val cacheKey = remember(coverUri, filePath, sizePx) {
        ArtworkCache.key(coverUri, filePath, sizePx)
    }
    val initial = remember(cacheKey) { ArtworkCache.get(cacheKey) }
    val artwork by produceState(initialValue = initial, key1 = cacheKey) {
        if (coverUri.isNullOrBlank() && filePath.isNullOrBlank()) {
            value = null
            return@produceState
        }
        value = ArtworkCache.get(cacheKey)
            ?: loadArtworkBitmap(context, coverUri, filePath, sizePx)
    }
    return artwork
}

@Composable
fun TrackArtworkBox(
    track: Track,
    size: Dp,
    cornerRadius: Dp = 12.dp,
    isPlaying: Boolean = false,
    isActive: Boolean = false,
    overrideCoverPath: String? = null,
    modifier: Modifier = Modifier,
) {
    val loaded = rememberTrackArtwork(
        coverUri = overrideCoverPath ?: track.coverUri,
        filePath = track.path,
        sizePx = if (size >= 140.dp) 512 else 220,
    )
    val gradient = remember(track.album, track.artist, track.title) {
        deterministicGradientFor(track.album.ifBlank { track.artist }.ifBlank { track.title })
    }
    val shape = RoundedCornerShape(cornerRadius)
    val border = SymphoTheme.colors.cardBorder

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(gradient.first, gradient.second)))
            .border(0.75.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (loaded != null) {
            Image(
                bitmap = loaded.bitmap,
                contentDescription = track.album.ifBlank { track.title },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = if (track.isDriveTrack) Icons.Default.Cloud else Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.size((size.value * 0.42f).dp.coerceIn(18.dp, 56.dp)),
            )
        }

        if (isActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.44f)),
                contentAlignment = Alignment.Center,
            ) {
                AnimatedEqualizerBars(
                    isPlaying = isPlaying,
                    tint = Color.White,
                    modifier = Modifier.size((size.value * 0.42f).dp.coerceIn(16.dp, 32.dp)),
                )
            }
        }
    }
}

@Composable
fun PlaylistCoverBox(
    coverPath: String?,
    fallbackCoverUris: List<Pair<String?, String?>> = emptyList(),
    size: Dp,
    cornerRadius: Dp = 16.dp,
    modifier: Modifier = Modifier,
) {
    val customArt = rememberTrackArtwork(
        coverUri = coverPath,
        filePath = null,
        sizePx = if (size >= 120.dp) 512 else 220,
    )
    val shape = RoundedCornerShape(cornerRadius)
    val border = SymphoTheme.colors.cardBorder
    val distinctFallbacks = remember(fallbackCoverUris) {
        fallbackCoverUris.distinctBy { "${it.first.orEmpty()}|${it.second.orEmpty()}" }.take(4)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF283066), Color(0xFF15182C))
                )
            )
            .border(0.75.dp, border, shape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            customArt != null -> {
                Image(
                    bitmap = customArt.bitmap,
                    contentDescription = "Playlist Cover",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            distinctFallbacks.size >= 4 -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(modifier = Modifier.weight(1f)) {
                        MosaicCell(distinctFallbacks[0], Modifier.weight(1f).fillMaxSize())
                        MosaicCell(distinctFallbacks[1], Modifier.weight(1f).fillMaxSize())
                    }
                    Row(modifier = Modifier.weight(1f)) {
                        MosaicCell(distinctFallbacks[2], Modifier.weight(1f).fillMaxSize())
                        MosaicCell(distinctFallbacks[3], Modifier.weight(1f).fillMaxSize())
                    }
                }
            }
            distinctFallbacks.isNotEmpty() -> {
                val firstArt = rememberTrackArtwork(
                    coverUri = distinctFallbacks[0].first,
                    filePath = distinctFallbacks[0].second,
                    sizePx = if (size >= 120.dp) 512 else 220,
                )
                if (firstArt != null) {
                    Image(
                        bitmap = firstArt.bitmap,
                        contentDescription = "Playlist Cover",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size((size.value * 0.44f).dp.coerceIn(20.dp, 54.dp)),
                    )
                }
            }
            else -> {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size((size.value * 0.44f).dp.coerceIn(20.dp, 54.dp)),
                )
            }
        }
    }
}

@Composable
private fun MosaicCell(
    pair: Pair<String?, String?>,
    modifier: Modifier = Modifier,
) {
    val art = rememberTrackArtwork(coverUri = pair.first, filePath = pair.second, sizePx = 160)
    val fallbackGrad = remember(pair) { deterministicGradientFor(pair.second ?: pair.first ?: "m") }
    Box(
        modifier = modifier.background(Brush.linearGradient(listOf(fallbackGrad.first, fallbackGrad.second))),
        contentAlignment = Alignment.Center,
    ) {
        if (art != null) {
            Image(
                bitmap = art.bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
