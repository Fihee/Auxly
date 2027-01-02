package com.metrolist.shared.spotifyjam

import com.metrolist.shared.deviceconnect.SpotifyJamCommand
import com.metrolist.shared.deviceconnect.SpotifyJamController
import com.metrolist.shared.deviceconnect.SpotifyJamError
import com.metrolist.shared.deviceconnect.SpotifyJamState
import com.metrolist.shared.deviceconnect.SpotifyJamStep
import com.metrolist.shared.deviceconnect.SpotifyJamTrack
import com.metrolist.shared.deviceconnect.isSpotifyUrl
import com.metrolist.shared.deviceconnect.spotifyJamToken
import com.metrolist.shared.musiclink.MusicLinkType
import com.metrolist.shared.musiclink.spotifyLinkMetadata
import com.metrolist.shared.network.bodyAsTextLimited
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.network.sharedHttpEngine
import com.metrolist.shared.playlistimport.SpotifyUrlPlaylistImporter
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.Url
import io.ktor.http.isSuccess
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import io.ktor.websocket.send
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import meow.nyx.spotlib.LogLevel
import meow.nyx.spotlib.SpotifyClient
import meow.nyx.spotlib.SpotifyConfig
import meow.nyx.spotlib.SpotifyLogger
import meow.nyx.spotlib.SpotifySession
import meow.nyx.spotlib.SpotifySessionExpiredException
import meow.nyx.spotlib.parseTrackItem
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.seconds

private const val TAG = "SpotifyJam"
private const val DEALER_URL = "wss://dealer.spotify.com/"
private const val MAX_REDIRECTS = 5
private const val MAX_RECONNECTS = 6
private const val MAX_RESOLVED_TITLES = 12
private val PING_INTERVAL = 30.seconds
private val HANDSHAKE_TIMEOUT = 20.seconds

/**
 * Joins a Spotify Jam with the user's own account, through the service Spotify's own apps use. Spotify does not document it,
 * so it can stop working at any time. It only reads and controls the jam, and never requests audio.
 */
class SpotifyJamManager internal constructor(
    private val scope: CoroutineScope,
    private val loadSession: () -> String,
    private val saveSession: (String) -> Unit,
    private val config: SpotifyConfig,
    private val dealerUrl: String,
) : SpotifyJamController {
    constructor() : this(
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
        loadSession = { Settings.shared.spotifyJamSession },
        saveSession = { Settings.shared.spotifyJamSession = it },
        config =
            SpotifyConfig(
                engine = sharedHttpEngine,
                logLevel = LogLevel.SUMMARY,
                logger = SpotifyLogger { _, message -> YtLogger.d(TAG, message) },
            ),
        dealerUrl = DEALER_URL,
    )

    private class JamClosed(
        val error: SpotifyJamError,
    ) : Exception()

    private val mutableState = MutableStateFlow(SpotifyJamState(signedIn = loadSession().isNotBlank()))
    override val state = mutableState.asStateFlow()

    private val json = Json { ignoreUnknownKeys = true }
    private val liveClient by lazy { createHttpClient() }
    private val knownTracks = ConcurrentHashMap<String, SpotifyJamTrack>()
    private val unknownTracks = ConcurrentHashMap.newKeySet<String>()
    private val deviceId = "hobs_" + ByteArray(20).also(SecureRandom()::nextBytes).joinToString("") { "%02x".format(it) }

    @Volatile
    private var client: SpotifyClient? = null

    @Volatile
    private var session: SpotifyJamSession? = null

    @Volatile
    private var activeDeviceId = ""
    private var link = ""
    private var job: Job? = null
    private var titles: Job? = null

    override fun join(link: String) {
        if (state.value.step != SpotifyJamStep.IDLE) return
        this.link = link
        if (state.value.signedIn) connect() else show(SpotifyJamStep.WARNING)
    }

    override fun acceptWarning() {
        if (state.value.step == SpotifyJamStep.WARNING) show(SpotifyJamStep.SIGN_IN)
    }

    override fun signIn(sessionCookie: String) {
        if (state.value.step != SpotifyJamStep.SIGN_IN) return
        show(SpotifyJamStep.CONNECTING)
        start {
            val fresh = SpotifyClient.create(config)
            client = fresh
            fresh.loginWithSession(sessionCookie)
            val profile = fresh.profile()
            currentCoroutineContext().ensureActive()
            store(fresh)
            mutableState.update {
                it.copy(
                    step = SpotifyJamStep.CONFIRM_ACCOUNT,
                    signedIn = true,
                    accountName = profile.name ?: profile.username.orEmpty(),
                )
            }
        }
    }

    override fun confirmAccount() {
        if (state.value.step == SpotifyJamStep.CONFIRM_ACCOUNT) connect()
    }

    override fun retry() {
        if (state.value.step == SpotifyJamStep.IDLE && link.isNotEmpty()) join(link)
    }

    override fun leave() {
        val running = job
        val joined = session
        val active = client
        job = null
        session = null
        mutableState.update { SpotifyJamState(signedIn = it.signedIn) }
        scope.launch {
            running?.cancelAndJoin()
            // A session that arrived while the join was being cancelled still has to be left.
            val left = joined ?: session.also { session = null }
            if (left != null && active != null) leaveOnSpotify(active, left)
        }
    }

    override fun signOut() {
        leave()
        saveSession("")
        client = null
        mutableState.value = SpotifyJamState()
    }

    override fun send(command: SpotifyJamCommand) {
        scope.launch {
            val accepted = sendCommand(commandBody(command))
            mutableState.update { it.copy(commandFailed = !accepted) }
        }
    }

    override suspend fun search(query: String): List<SpotifyJamTrack> =
        withContext(Dispatchers.Default) {
            val active = client ?: return@withContext emptyList()
            active
                .searchTopResults(query)
                .mapNotNull { it.obj("item")?.obj("data") }
                .filter { it.text("__typename") == "Track" }
                .mapNotNull { data ->
                    val track = parseTrackItem(data, 0)
                    SpotifyJamTrack(
                        uri = track.uri.ifEmpty { return@mapNotNull null },
                        title = track.name,
                        artist = track.artists.joinToString(", "),
                        artwork = data.obj("albumOfTrack")?.obj("coverArt")?.firstImage(),
                    ).also { knownTracks[it.uri] = it }
                }
        }

    override suspend fun addToQueue(track: SpotifyJamTrack): Boolean =
        withContext(Dispatchers.Default) {
            sendCommand(addToQueueBody(track.uri)).also { accepted -> mutableState.update { it.copy(commandFailed = !accepted) } }
        }

    private fun show(step: SpotifyJamStep) = mutableState.update { it.copy(step = step, error = null, commandFailed = false) }

    private fun connect() {
        show(SpotifyJamStep.CONNECTING)
        start {
            val token = resolveToken(link) ?: throw JamClosed(SpotifyJamError.INVALID_LINK)
            val active = client ?: restoreClient().also { client = it }
            stayConnected(active, token)
        }
    }

    private fun start(block: suspend () -> Unit) {
        val previous = job
        job =
            scope.launch {
                previous?.cancelAndJoin()
                try {
                    block()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: JamClosed) {
                    fail(error.error)
                } catch (_: SpotifySessionExpiredException) {
                    saveSession("")
                    client = null
                    mutableState.update { it.copy(signedIn = false) }
                    fail(SpotifyJamError.SIGN_IN_EXPIRED)
                } catch (error: Exception) {
                    // Messages can hold the address with the access token or the invitation.
                    YtLogger.w(TAG, "Spotify Jam failed (${error::class.simpleName})")
                    fail(SpotifyJamError.UNREACHABLE)
                }
            }
    }

    private fun fail(error: SpotifyJamError) {
        val abandoned = session.takeIf { error == SpotifyJamError.UNREACHABLE }
        val active = client
        session = null
        if (abandoned != null && active != null) scope.launch { leaveOnSpotify(active, abandoned) }
        mutableState.update { SpotifyJamState(error = error, signedIn = it.signedIn) }
    }

    private fun restoreClient(): SpotifyClient {
        val stored =
            runCatching { json.decodeFromString<SpotifySession>(loadSession()) }
                .getOrNull()
                ?.takeIf { it.hasLoginCookie }
                ?: throw SpotifySessionExpiredException("No Spotify session is stored")
        return SpotifyClient.create(config).attachSession(stored)
    }

    /** Keeps only what signing in again needs. Access tokens stay in memory. */
    private fun store(active: SpotifyClient) {
        val cookies = active.session.cookies.filterKeys { it == "sp_dc" }
        saveSession(json.encodeToString(SpotifySession(cookies = cookies)))
    }

    private suspend fun resolveToken(link: String): String? {
        var next = link.trim()
        spotifyJamToken(next)?.let { return it }
        HttpClient(sharedHttpEngine) {
            followRedirects = false
            expectSuccess = false
        }.use { http ->
            repeat(MAX_REDIRECTS) {
                if (!isSpotifyUrl(next)) return null
                val target =
                    withTimeout(HANDSHAKE_TIMEOUT) {
                        http.prepareGet(next) { headers.append(HttpHeaders.UserAgent, config.userAgent) }.execute { response ->
                            response.headers[HttpHeaders.Location] ?: response
                                .bodyAsTextLimited(MAX_LINK_PAGE_BYTES)
                                ?.let(JAM_LINK_IN_PAGE::find)
                                ?.value
                        }
                    } ?: return null
                next = if (target.startsWith("/")) "https://${Url(next).host}$target" else target
                spotifyJamToken(next)?.let { return it }
            }
        }
        return null
    }

    private suspend fun stayConnected(
        active: SpotifyClient,
        token: String,
    ) {
        var failures = 0
        while (true) {
            try {
                listen(active, token) { failures = 0 }
            } catch (error: CancellationException) {
                currentCoroutineContext().ensureActive()
                YtLogger.w(TAG, "The live connection timed out")
            } catch (error: JamClosed) {
                throw error
            } catch (error: SpotifySessionExpiredException) {
                throw error
            } catch (error: Exception) {
                YtLogger.w(TAG, "The live connection ended (${error::class.simpleName})")
            }
            failures++
            if (session == null || failures > MAX_RECONNECTS) throw JamClosed(SpotifyJamError.UNREACHABLE)
            delay((1 shl failures).seconds)
        }
    }

    /** Returns when the connection closes. The device must be registered before joining, or Spotify sends it no updates. */
    private suspend fun listen(
        active: SpotifyClient,
        token: String,
        onJoined: () -> Unit,
    ) = coroutineScope {
        active.ensureAuth()
        val accessToken = checkNotNull(active.session.accessToken)
        val socket = withTimeout(HANDSHAKE_TIMEOUT) { liveClient.webSocketSession(dealerUrl) { parameter("access_token", accessToken) } }
        try {
            val connectionId =
                withTimeout(HANDSHAKE_TIMEOUT) {
                    var id: String? = null
                    while (id == null) id = (socket.incoming.receive() as? Frame.Text)?.let { parsePush(it.readText())?.connectionId }
                    id
                }
            register(active, connectionId)
            joinOnSpotify(active, token)
            // The playback seen before joining belongs to the account, so ask again for the jam's.
            showPlayback(register(active, connectionId))
            onJoined()
            val pings =
                launch {
                    while (true) {
                        delay(PING_INTERVAL)
                        socket.send("""{"type":"ping"}""")
                    }
                }
            for (frame in socket.incoming) {
                val push = (frame as? Frame.Text)?.let { parsePush(it.readText()) } ?: continue
                when {
                    push.uri.startsWith("hm://connect-state/v1/cluster") -> {
                        showPlayback(push.payload?.obj("cluster") ?: register(active, connectionId))
                    }

                    push.uri.startsWith("hm://social-connect/v2/session_update") -> {
                        push.payload?.let(::updateSession)
                    }
                }
            }
            pings.cancel()
        } finally {
            withContext(NonCancellable) { val _ = withTimeoutOrNull(2.seconds) { socket.close() } }
        }
    }

    private suspend fun register(
        active: SpotifyClient,
        connectionId: String,
    ): JsonObject {
        val response =
            active.connectCall(HttpMethod.Put, "connect-state/v1/devices/$deviceId", deviceRegistration(), connectionId)
        check(response.status.isSuccess()) { "Device registration failed (HTTP ${response.status.value})" }
        return json.parseToJsonElement(checkNotNull(response.body)) as JsonObject
    }

    private suspend fun joinOnSpotify(
        active: SpotifyClient,
        token: String,
    ) {
        // Free accounts may only control the host's speaker, and Auxly never plays Spotify's audio anyway.
        val path = "social-connect/v2/sessions/join/$token?playback_control=control&local_device_id=$deviceId"
        // Spotify may have let us in even if the answer is lost, so a cancelled join still reads it.
        val response =
            withContext(NonCancellable) { withTimeout(HANDSHAKE_TIMEOUT) { active.connectCall(HttpMethod.Post, path, emptyBody) } }
        when (response.status.value) {
            in 200..299 -> Unit
            401 -> throw SpotifySessionExpiredException("Spotify refused the session")
            403 -> throw JamClosed(SpotifyJamError.NOT_ALLOWED)
            400, 404, 410 -> throw JamClosed(SpotifyJamError.ENDED)
            else -> error("Joining failed (HTTP ${response.status.value})")
        }
        val body = json.parseToJsonElement(checkNotNull(response.body)) as JsonObject
        val joined = checkNotNull(parseJamSession(body.obj("session") ?: body)) { "Spotify sent no session" }
        session = joined
        currentCoroutineContext().ensureActive()
        mutableState.update { it.copy(step = SpotifyJamStep.JOINED, members = joined.members) }
    }

    private fun updateSession(update: JsonObject) {
        val changed = update.obj("session")?.let(::parseJamSession)
        // The account can be in another jam on another device.
        if (changed != null && changed.id != session?.id) return
        jamEndReason(update.text("reason"))?.let { throw JamClosed(it) }
        if (changed == null) return
        session = changed
        mutableState.update { it.copy(members = changed.members) }
    }

    private fun showPlayback(cluster: JsonObject) {
        val playback = parsePlayback(cluster)
        activeDeviceId = playback.activeDeviceId
        mutableState.update {
            it.copy(
                current = playback.current?.withDetails(),
                upcoming = playback.upcoming.map { track -> track.withDetails() },
                isPlaying = playback.isPlaying,
            )
        }
        loadTitles()
    }

    private fun SpotifyJamTrack.withDetails(): SpotifyJamTrack {
        val known = knownTracks[uri] ?: return this
        return copy(title = title.ifEmpty { known.title }, artist = artist.ifEmpty { known.artist }, artwork = artwork ?: known.artwork)
    }

    /** Spotify sends many tracks with an address only. Their public pages hold the names. */
    private fun loadTitles() {
        titles?.cancel()
        titles =
            scope.launch {
                val shown = state.value
                for (track in (listOfNotNull(shown.current) + shown.upcoming).take(MAX_RESOLVED_TITLES)) {
                    if ((track.title.isNotEmpty() && track.artist.isNotEmpty()) || track.uri in unknownTracks) continue
                    val details =
                        try {
                            loadDetails(track)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            null
                        }
                    if (details == null) {
                        unknownTracks += track.uri
                        continue
                    }
                    knownTracks[track.uri] = details
                    mutableState.update {
                        it.copy(current = it.current?.withDetails(), upcoming = it.upcoming.map { next -> next.withDetails() })
                    }
                }
            }
    }

    private suspend fun loadDetails(track: SpotifyJamTrack): SpotifyJamTrack? {
        val state = SpotifyUrlPlaylistImporter.loadEmbedState("track", track.uri.substringAfterLast(':'))
        val entity = SpotifyUrlPlaylistImporter.embedEntity(state)
        val details = spotifyLinkMetadata(MusicLinkType.SONG, entity) ?: return null
        return track.copy(title = details.title, artist = details.artist)
    }

    private suspend fun sendCommand(body: JsonObject): Boolean {
        val active = client ?: return false
        val joined = session ?: return false
        // Never reach a device of the account that has nothing to do with the jam.
        val target =
            activeDeviceId.takeIf { it.isNotEmpty() && (it.startsWith(JAM_DEVICE_PREFIX) || it == joined.hostDeviceId) }
                ?: "$JAM_DEVICE_PREFIX${joined.id}"
        return try {
            active
                .connectCall(HttpMethod.Post, "connect-state/v1/player/command/from/$deviceId/to/$target", body)
                .status
                .isSuccess()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            YtLogger.w(TAG, "A command failed (${error::class.simpleName})")
            false
        }
    }

    private suspend fun leaveOnSpotify(
        active: SpotifyClient,
        joined: SpotifyJamSession,
    ) {
        try {
            val response =
                withTimeoutOrNull(HANDSHAKE_TIMEOUT) {
                    active.connectCall(HttpMethod.Post, "social-connect/v2/sessions/${joined.id}/leave", emptyBody)
                }
            if (response?.status?.isSuccess() != true) YtLogger.w(TAG, "Spotify did not confirm leaving")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            YtLogger.w(TAG, "Leaving failed (${error::class.simpleName})")
        }
    }

    private companion object {
        const val JAM_DEVICE_PREFIX = "social-connect-"
        const val MAX_LINK_PAGE_BYTES = 512 * 1024
        val JAM_LINK_IN_PAGE = Regex("https://open\\.spotify\\.com/socialsession/[A-Za-z0-9_-]+")
        val emptyBody = buildJsonObject {}
    }
}

private fun JsonObject.firstImage(): String? =
    (this["sources"] as? JsonArray)
        ?.firstNotNullOfOrNull { (it as? JsonObject)?.text("url") }
        ?.takeIf { it.startsWith("https://") }
