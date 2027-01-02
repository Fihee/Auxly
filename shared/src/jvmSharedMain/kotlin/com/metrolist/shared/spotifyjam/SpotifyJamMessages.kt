package com.metrolist.shared.spotifyjam

import com.metrolist.shared.deviceconnect.SpotifyJamCommand
import com.metrolist.shared.deviceconnect.SpotifyJamError
import com.metrolist.shared.deviceconnect.SpotifyJamTrack
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream

/** One message of Spotify's live connection. [payload] is null when it has none or uses a format Auxly cannot read. */
internal data class SpotifyPush(
    val uri: String,
    val connectionId: String?,
    val payload: JsonObject?,
)

internal data class SpotifyJamSession(
    val id: String,
    val hostDeviceId: String?,
    val members: List<String>,
)

internal data class SpotifyPlayback(
    val activeDeviceId: String,
    val current: SpotifyJamTrack?,
    val upcoming: List<SpotifyJamTrack>,
    val isPlaying: Boolean,
)

private const val MAX_PUSH_BYTES = 4 * 1024 * 1024
private const val TRACK_PREFIX = "spotify:track:"
private val messageJson = Json { ignoreUnknownKeys = true }

internal fun parsePush(text: String): SpotifyPush? {
    val message = runCatching { messageJson.parseToJsonElement(text) as? JsonObject }.getOrNull() ?: return null
    if (message.text("type") != "message") return null
    val headers = message.obj("headers")
    val encoded = (message["payloads"] as? JsonArray)?.firstOrNull()
    val gzip = headers?.header("Transfer-Encoding") == "gzip"
    return SpotifyPush(
        uri = message.text("uri").orEmpty(),
        connectionId = headers?.header("Spotify-Connection-Id"),
        payload = encoded?.let { runCatching { decodePayload(it, gzip) }.getOrNull() },
    )
}

private fun decodePayload(
    payload: JsonElement,
    gzip: Boolean,
): JsonObject? {
    if (payload is JsonObject) return payload
    val bytes = Base64.getDecoder().decode((payload as? JsonPrimitive)?.contentOrNull ?: return null)
    val plain =
        if (gzip) GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readNBytesCompat(MAX_PUSH_BYTES) } else bytes
    return messageJson.parseToJsonElement(plain.decodeToString()) as? JsonObject
}

// InputStream.readNBytes needs Android 13.
private fun GZIPInputStream.readNBytesCompat(limit: Int): ByteArray {
    val buffer = ByteArray(8 * 1024)
    val output = ByteArrayOutputStream()
    while (true) {
        val count = read(buffer)
        if (count < 0) return output.toByteArray()
        check(output.size() + count <= limit) { "Spotify message is too large" }
        output.write(buffer, 0, count)
    }
}

internal fun parseJamSession(session: JsonObject): SpotifyJamSession? {
    val id = session.text("session_id") ?: return null
    val ownerId = session.text("session_owner_id")
    val members = (session["session_members"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
    return SpotifyJamSession(
        id = id,
        hostDeviceId = session.text("hostActiveDeviceId") ?: session.text("host_active_device_id"),
        members = members.sortedByDescending { it.text("id") == ownerId }.mapNotNull { it.text("display_name") ?: it.text("username") },
    )
}

/** The reasons arrive as names or as the numbers of the same enum, and only the names are known. */
internal fun jamEndReason(reason: String?): SpotifyJamError? =
    when (reason) {
        "SESSION_DELETED" -> SpotifyJamError.ENDED
        "YOU_LEFT" -> SpotifyJamError.ENDED
        "YOU_WERE_KICKED" -> SpotifyJamError.REMOVED
        else -> null
    }

internal fun parsePlayback(cluster: JsonObject): SpotifyPlayback {
    val player = cluster.obj("player_state")
    return SpotifyPlayback(
        activeDeviceId = cluster.text("active_device_id").orEmpty(),
        current = player?.obj("track")?.let(::parseTrack),
        upcoming =
            (player?.get("next_tracks") as? JsonArray)
                .orEmpty()
                .filterIsInstance<JsonObject>()
                .filterNot { it.obj("metadata")?.text("hidden") == "true" }
                .mapNotNull(::parseTrack)
                .take(MAX_UPCOMING),
        isPlaying = player.flag("is_playing") && !player.flag("is_paused"),
    )
}

private fun parseTrack(track: JsonObject): SpotifyJamTrack? {
    val uri = track.text("uri")?.takeIf { it.startsWith(TRACK_PREFIX) } ?: return null
    val metadata = track.obj("metadata")
    return SpotifyJamTrack(
        uri = uri,
        title = metadata?.text("title").orEmpty(),
        artist = metadata?.text("artist_name").orEmpty(),
        artwork = (metadata?.text("image_large_url") ?: metadata?.text("image_url"))?.let(::imageUrl),
    )
}

private fun imageUrl(value: String): String? =
    when {
        value.startsWith("spotify:image:") -> "https://i.scdn.co/image/${value.removePrefix("spotify:image:")}"
        value.startsWith("https://") -> value
        else -> null
    }

/** A controller that can never play, so Spotify does not send music here. */
internal fun deviceRegistration(): JsonObject =
    buildJsonObject {
        put("member_type", "CONNECT_STATE")
        putJsonObject("device") {
            putJsonObject("device_info") {
                putJsonObject("capabilities") {
                    put("can_be_player", false)
                    put("hidden", true)
                    put("needs_full_player_state", true)
                }
            }
        }
    }

internal fun commandBody(command: SpotifyJamCommand): JsonObject =
    buildJsonObject {
        putJsonObject("command") {
            put(
                "endpoint",
                when (command) {
                    SpotifyJamCommand.PLAY -> "resume"
                    SpotifyJamCommand.PAUSE -> "pause"
                    SpotifyJamCommand.NEXT -> "skip_next"
                    SpotifyJamCommand.PREVIOUS -> "skip_prev"
                },
            )
        }
    }

internal fun addToQueueBody(uri: String): JsonObject =
    buildJsonObject {
        putJsonObject("command") {
            put("endpoint", "add_to_queue")
            putJsonObject("track") {
                put("uri", uri)
                putJsonObject("metadata") { put("is_queued", "true") }
                put("provider", "queue")
            }
        }
    }

internal fun JsonObject.obj(key: String): JsonObject? = this[key] as? JsonObject

internal fun JsonObject.text(key: String): String? = (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

private fun JsonObject.header(name: String): String? = entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.let { text(it.key) }

private fun JsonObject?.flag(key: String): Boolean = (this?.get(key) as? JsonPrimitive)?.booleanOrNull == true

private const val MAX_UPCOMING = 20
