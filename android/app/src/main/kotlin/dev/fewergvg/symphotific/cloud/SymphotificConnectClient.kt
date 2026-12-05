package dev.fewergvg.symphotific.cloud

import dev.fewergvg.symphotific.data.SettingsStore
import dev.fewergvg.symphotific.model.ConnectCommand
import dev.fewergvg.symphotific.model.ConnectedDeviceStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

class SymphotificConnectClient(
    private val settingsStore: SettingsStore,
    private val driveClient: GoogleDriveSyncClient,
) {
    private val lanHttp = OkHttpClient.Builder()
        .connectTimeout(1500, TimeUnit.MILLISECONDS)
        .readTimeout(1500, TimeUnit.MILLISECONDS)
        .writeTimeout(1500, TimeUnit.MILLISECONDS)
        .build()

    suspend fun fetchLanStatus(lanUrls: List<String>, token: String): ConnectedDeviceStatus? =
        withContext(Dispatchers.IO) {
            val tok = token.trim()
            if (tok.isEmpty()) return@withContext null
            for (rawBase in lanUrls) {
                val base = rawBase.trim().trimEnd('/')
                if (base.isEmpty()) continue
                val req = Request.Builder()
                    .url("$base/api/status")
                    .header("X-Symphotific-Token", tok)
                    .build()
                val res = runCatching {
                    lanHttp.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use null
                        val body = resp.body?.string().orEmpty()
                        val dev = parseDeviceSnapshot(JSONObject(body))
                        if (base in dev.lanUrls) dev else dev.copy(lanUrls = listOf(base) + dev.lanUrls)
                    }
                }.getOrNull()
                if (res != null) return@withContext res
            }
            null
        }

    suspend fun probeManualLanDevice(hostPort: String, tokenInput: String): ConnectedDeviceStatus =
        withContext(Dispatchers.IO) {
            val trimmed = hostPort.trim().trimEnd('/')
            require(trimmed.isNotEmpty()) { "Enter host:port (e.g. 192.168.1.25:17892)" }
            val base = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) trimmed else "http://$trimmed"
            val token = tokenInput.trim().ifEmpty { settingsStore.loadSettings().connectToken.trim() }
            require(token.isNotEmpty()) { "Missing Connect link token" }
            val req = Request.Builder()
                .url("$base/api/status")
                .header("X-Symphotific-Token", token)
                .build()
            lanHttp.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Device rejected request (HTTP ${resp.code})")
                val dev = parseDeviceSnapshot(JSONObject(resp.body?.string().orEmpty()))
                if (base in dev.lanUrls) dev else dev.copy(lanUrls = listOf(base) + dev.lanUrls)
            }
        }

    suspend fun sendLanCommand(
        lanUrls: List<String>,
        token: String,
        action: String,
        value: Double? = null,
    ): ConnectedDeviceStatus? = withContext(Dispatchers.IO) {
        val tok = token.trim()
        if (tok.isEmpty()) return@withContext null
        val json = JSONObject().apply {
            put("action", action)
            if (value != null) put("value", value)
        }.toString()
        val mediaType = "application/json; charset=utf-8".toMediaType()
        for (rawBase in lanUrls) {
            val base = rawBase.trim().trimEnd('/')
            if (base.isEmpty()) continue
            val req = Request.Builder()
                .url("$base/api/command")
                .header("X-Symphotific-Token", tok)
                .post(json.toRequestBody(mediaType))
                .build()
            val res = runCatching {
                lanHttp.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val body = resp.body?.string().orEmpty()
                    val dev = parseDeviceSnapshot(JSONObject(body))
                    if (base in dev.lanUrls) dev else dev.copy(lanUrls = listOf(base) + dev.lanUrls)
                }
            }.getOrNull()
            if (res != null) return@withContext res
        }
        null
    }

    suspend fun syncCloudState(
        localSnapshot: ConnectedDeviceStatus,
        executedIds: Set<String>,
        newOutgoingCommands: List<ConnectCommand> = emptyList(),
        forceWrite: Boolean = true,
    ): Triple<List<ConnectedDeviceStatus>, List<ConnectCommand>, JSONObject> {
        val (rawText, foundFid) = driveClient.readBackupTextFile(
            fileName = CONNECT_STATE_FILE_NAME,
            cachedFileId = settingsStore.getConnectFileId(),
        )
        if (!foundFid.isNullOrBlank()) {
            settingsStore.setConnectFileId(foundFid)
        }
        val (mergedDoc, pendingForLocal, remoteDevices) = mergeConnectDocument(
            rawJson = rawText,
            localSnapshot = localSnapshot,
            executedIds = executedIds,
            newOutgoingCommands = newOutgoingCommands,
            nowMs = System.currentTimeMillis(),
        )
        if (forceWrite || foundFid.isNullOrBlank() || newOutgoingCommands.isNotEmpty() || pendingForLocal.isNotEmpty()) {
            val newFid = driveClient.writeBackupTextFile(
                fileName = CONNECT_STATE_FILE_NAME,
                existingFileId = foundFid,
                payloadJson = mergedDoc.toString(),
            )
            if (newFid.isNotBlank()) {
                settingsStore.setConnectFileId(newFid)
            }
        }
        return Triple(remoteDevices, pendingForLocal, mergedDoc)
    }

    suspend fun sendCommandHybrid(
        target: ConnectedDeviceStatus,
        token: String,
        localSnapshot: ConnectedDeviceStatus,
        executedIds: Set<String>,
        action: String,
        value: Double? = null,
    ): Pair<ConnectedDeviceStatus?, String> {
        if (target.lanUrls.isNotEmpty() && token.isNotBlank()) {
            val lanUpdated = sendLanCommand(target.lanUrls, token, action, value)
            if (lanUpdated != null) {
                return lanUpdated to "lan"
            }
        }
        val cmd = ConnectCommand(
            id = "cmd-${System.currentTimeMillis()}-${randomShortHex()}",
            fromDeviceId = localSnapshot.deviceId,
            targetDeviceId = target.deviceId,
            action = action,
            value = value,
            createdAtMs = System.currentTimeMillis(),
        )
        val (remotes, _, _) = syncCloudState(
            localSnapshot = localSnapshot,
            executedIds = executedIds,
            newOutgoingCommands = listOf(cmd),
            forceWrite = true,
        )
        return remotes.firstOrNull { it.deviceId == target.deviceId } to "cloud"
    }

    private fun randomShortHex(): String {
        val bytes = ByteArray(4)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    companion object {
        const val CONNECT_STATE_FILE_NAME = "symphotific-connect-state.json"
        private const val COMMAND_TTL_MS = 60_000L
        private const val DEVICE_TTL_MS = 30L * 60L * 1000L

        fun parseDeviceSnapshot(obj: JSONObject): ConnectedDeviceStatus {
            val urlsArr = obj.optJSONArray("lanUrls")
            val urls = ArrayList<String>()
            if (urlsArr != null) {
                for (i in 0 until urlsArr.length()) {
                    val u = urlsArr.optString(i, "").trim()
                    if (u.isNotEmpty()) urls += u
                }
            }
            return ConnectedDeviceStatus(
                deviceId = obj.optString("deviceId", ""),
                deviceName = obj.optString("deviceName", "Linked Device"),
                platform = obj.optString("platform", "linux"),
                lanUrls = urls,
                playing = obj.optBoolean("playing", false),
                paused = obj.optBoolean("paused", false),
                trackTitle = obj.optString("trackTitle", ""),
                trackArtist = obj.optString("trackArtist", ""),
                trackAlbum = obj.optString("trackAlbum", ""),
                trackPath = obj.optString("trackPath", "").takeIf { it.isNotBlank() },
                format = obj.optString("format", ""),
                sampleRate = obj.optInt("sampleRate", 0).takeIf { it > 0 },
                bitDepth = obj.optInt("bitDepth", 0).takeIf { it > 0 },
                positionMs = obj.optLong("positionMs", 0L).coerceAtLeast(0L),
                durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L),
                volume = obj.optDouble("volume", 100.0).coerceIn(0.0, 100.0),
                muted = obj.optBoolean("muted", false),
                shuffle = obj.optBoolean("shuffle", false),
                repeatMode = obj.optString("repeatMode", "off").ifBlank { "off" },
                updatedAtMs = obj.optLong("updatedAtMs", 0L),
            )
        }

        fun encodeDeviceSnapshot(dev: ConnectedDeviceStatus): JSONObject {
            val urlsArr = JSONArray().apply {
                dev.lanUrls.forEach { put(it) }
            }
            return JSONObject().apply {
                put("deviceId", dev.deviceId)
                put("deviceName", dev.deviceName)
                put("platform", dev.platform)
                put("lanUrls", urlsArr)
                put("playing", dev.playing)
                put("paused", dev.paused)
                put("trackTitle", dev.trackTitle)
                put("trackArtist", dev.trackArtist)
                put("trackAlbum", dev.trackAlbum)
                if (!dev.trackPath.isNullOrBlank()) put("trackPath", dev.trackPath)
                put("format", dev.format)
                if (dev.sampleRate != null) put("sampleRate", dev.sampleRate)
                if (dev.bitDepth != null) put("bitDepth", dev.bitDepth)
                put("positionMs", dev.positionMs)
                put("durationMs", dev.durationMs)
                put("volume", dev.volume)
                put("muted", dev.muted)
                put("shuffle", dev.shuffle)
                put("repeatMode", dev.repeatMode)
                put("updatedAtMs", dev.updatedAtMs)
            }
        }

        fun mergeConnectDocument(
            rawJson: String?,
            localSnapshot: ConnectedDeviceStatus,
            executedIds: Set<String>,
            newOutgoingCommands: List<ConnectCommand>,
            nowMs: Long,
        ): Triple<JSONObject, List<ConnectCommand>, List<ConnectedDeviceStatus>> {
            val prev = rawJson?.takeIf { it.isNotBlank() }?.let {
                runCatching { JSONObject(it) }.getOrNull()
            }

            val devMap = LinkedHashMap<String, ConnectedDeviceStatus>()
            val prevDevs = prev?.optJSONArray("devices")
            if (prevDevs != null) {
                for (i in 0 until prevDevs.length()) {
                    val item = prevDevs.optJSONObject(i) ?: continue
                    val dev = parseDeviceSnapshot(item)
                    if (dev.deviceId.isBlank() || dev.deviceId == localSnapshot.deviceId) continue
                    if (nowMs - dev.updatedAtMs <= DEVICE_TTL_MS) {
                        devMap[dev.deviceId] = dev
                    }
                }
            }
            devMap[localSnapshot.deviceId] = localSnapshot

            val remotes = devMap.values
                .filter { it.deviceId != localSnapshot.deviceId }
                .sortedByDescending { it.updatedAtMs }

            val allDevices = devMap.values.sortedBy { it.deviceId }

            val parsedPrevCmds = ArrayList<ConnectCommand>()
            val prevCmdsArr = prev?.optJSONArray("commands")
            if (prevCmdsArr != null) {
                for (i in 0 until prevCmdsArr.length()) {
                    val o = prevCmdsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    parsedPrevCmds += ConnectCommand(
                        id = id,
                        fromDeviceId = o.optString("fromDeviceId", ""),
                        targetDeviceId = o.optString("targetDeviceId", ""),
                        action = o.optString("action", ""),
                        value = if (o.has("value") && !o.isNull("value")) o.optDouble("value") else null,
                        createdAtMs = o.optLong("createdAtMs", 0L),
                    )
                }
            }

            val pendingForLocal = ArrayList<ConnectCommand>()
            val keptCommands = ArrayList<ConnectCommand>()
            val seenIds = HashSet<String>()

            for (cmd in parsedPrevCmds + newOutgoingCommands) {
                if (cmd.id.isBlank() || !seenIds.add(cmd.id)) continue
                if (nowMs - cmd.createdAtMs > COMMAND_TTL_MS) continue
                if (cmd.id in executedIds) continue
                if (cmd.targetDeviceId == localSnapshot.deviceId) {
                    pendingForLocal += cmd
                } else {
                    keptCommands += cmd
                }
            }

            val doc = JSONObject().apply {
                put("version", 1)
                put("updatedAtMs", nowMs)
                put("devices", JSONArray().apply { allDevices.forEach { put(encodeDeviceSnapshot(it)) } })
                put("commands", JSONArray().apply {
                    keptCommands.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("fromDeviceId", c.fromDeviceId)
                            put("targetDeviceId", c.targetDeviceId)
                            put("action", c.action)
                            if (c.value != null) put("value", c.value)
                            put("createdAtMs", c.createdAtMs)
                        })
                    }
                })
            }

            return Triple(doc, pendingForLocal, remotes)
        }
    }
}
