package com.metrolist.shared.api.artwork

import com.metrolist.shared.network.readTextLimited
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.normalizeForSearch
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs
import kotlin.time.Duration.Companion.seconds

private const val TAG = "AppleCoverSearch"
private const val MAX_RESPONSE_BYTES = 1024 * 1024
private const val MAX_SONG_DURATION_DIFFERENCE_MS = 3_000L
private const val MAX_VIDEO_DURATION_DIFFERENCE_MS = 5_000L

/** How much longer than the song a music video may be, for its opening and closing scenes. */
private const val MAX_VIDEO_EXTRA_MS = 120_000L

private val json = Json { ignoreUnknownKeys = true }
private val bracketedRegex = Regex("""\s*[(\[\uFF08\u3010]([^()\[\]\uFF08\uFF09\u3010\u3011]*)[)\]\uFF09\u3011]""")
private val creditRegex = Regex("""^(?:feat|ft|featuring|with|prod)\b.*""")
private val trailingCreditRegex = Regex("""\s(?:feat|ft|featuring)\b.*$""", RegexOption.IGNORE_CASE)
private val videoLabelRegex =
    Regex("""^(?:(?:official|music|lyrics?|audio|video|visuali[sz]er|mv|m/v|hd|hq|4k)\s*)+$""")
private val artistSeparatorRegex = Regex("""\s*[,&\u3001]\s*|\s+(?:x|and|feat\.?|ft\.?|with)\s+""")
private val channelSuffixRegex = Regex("""(?:\s+-\s+topic|vevo)$""", RegexOption.IGNORE_CASE)
private val artworkSizeRegex = Regex("""/\d+x\d+bb\.(?:jpg|png|webp)$""")
private val compilationRegex = Regex("""\b(?:greatest hits|best of|anthology|essentials?|collection|soundtrack)\b""")

internal data class AppleCoverQuery(
    val title: String,
    val artists: List<String>,
    val album: String?,
    val durationMs: Long,
    val isVideo: Boolean,
) {
    /** The uploader of a video is often not the artist, who is then named in the title. */
    fun candidates(): List<AppleCoverQuery> {
        if (!isVideo || " - " !in title) return listOf(this)
        val split = copy(title = title.substringAfter(" - "), artists = listOf(title.substringBefore(" - ")))
        return listOf(split, this)
    }

    val searchTerm: String
        get() = candidates().first().let { "${it.artists.first().withoutChannelSuffix()} ${it.title.withoutCredits()}" }
}

@Serializable
private data class AppleSongResponse(
    val results: List<AppleSongResult> = emptyList(),
)

@Serializable
private data class AppleSongResult(
    val kind: String = "",
    val trackName: String = "",
    val artistName: String = "",
    val collectionName: String = "",
    val collectionArtistName: String? = null,
    val trackTimeMillis: Long = 0,
    val releaseDate: String = "",
    val artworkUrl100: String = "",
)

private fun String.withoutChannelSuffix(): String = replace(channelSuffixRegex, "").trim()

/** Drops guest credits and video labels. Words that name another version, such as "live" or "remix", stay. */
private fun String.withoutCredits(): String {
    val title =
        replace(bracketedRegex) { match ->
            val label = match.groupValues[1].trim().lowercase()
            if (creditRegex.matches(label) || videoLabelRegex.matches(label)) "" else match.value
        }
    return title.replace(trailingCreditRegex, "").trim()
}

private fun String.matchKey(): String = normalizeForSearch().filter { it.isLetterOrDigit() }

private fun String.titleKey(): String = withoutCredits().matchKey().ifEmpty { trim() }

private fun String.albumKey(): String = stripStandardEdition(stripArtworkEditionSuffix(stripReleaseSuffixes(trim()))).matchKey()

private fun String.artistKeys(): Set<String> {
    val name = withoutChannelSuffix()
    return (artistNameCandidates(name) + name.lowercase().split(artistSeparatorRegex))
        .mapTo(linkedSetOf()) { it.matchKey() }
        .apply { remove("") }
}

/** "A & B" on one side may be only "A" on the other, but sharing a guest is not enough. */
private fun matchesArtist(
    artists: List<String>,
    result: String,
): Boolean {
    val primary = artists.firstOrNull()?.withoutChannelSuffix() ?: return false
    val resultKeys = result.artistKeys()
    return artists.joinToString("") { it.withoutChannelSuffix() }.matchKey() == result.matchKey() ||
        artistNameCandidates(primary).any { it.matchKey() in resultKeys } ||
        primary
            .lowercase()
            .split(artistSeparatorRegex)
            .first()
            .matchKey() == result.matchKey()
}

internal fun parseAppleCover(
    body: String,
    query: AppleCoverQuery,
): String? {
    val songs = json.decodeFromString<AppleSongResponse>(body).results.filter { it.kind == "song" }
    val candidates = query.candidates()
    return candidates.firstNotNullOfOrNull { matchAppleCover(it, songs) }
        ?: candidates.takeIf { query.isVideo }?.firstNotNullOfOrNull { matchAppleCover(it, songs, extraMs = MAX_VIDEO_EXTRA_MS) }
}

/** Returns null unless title, artist, length and, when known, album all agree. A wrong cover is worse than the original one. */
private fun matchAppleCover(
    query: AppleCoverQuery,
    songs: List<AppleSongResult>,
    extraMs: Long = 0,
): String? {
    val title = query.title.titleKey()
    val album = query.album?.takeIf { it.isNotBlank() }?.albumKey()
    val tolerance = if (query.isVideo) MAX_VIDEO_DURATION_DIFFERENCE_MS else MAX_SONG_DURATION_DIFFERENCE_MS
    val matches =
        songs.filter {
            it.trackTimeMillis > 0 && query.durationMs - it.trackTimeMillis in -tolerance..tolerance + extraMs &&
                it.trackName.titleKey() == title &&
                matchesArtist(query.artists, it.artistName) &&
                appleCoverUrl(it.artworkUrl100) != null
        }
    val match =
        if (album != null) {
            matches.filter { it.collectionName.albumKey() == album }.minByOrNull { abs(it.trackTimeMillis - query.durationMs) }
        } else {
            matches
                // Compilations by several artists name their own album artist.
                .filter { it.collectionArtistName == null || matchesArtist(query.artists, it.collectionArtistName) }
                .minWithOrNull(
                    compareBy<AppleSongResult> {
                        compilationRegex.containsMatchIn(
                            it.collectionName.lowercase(),
                        )
                    }.thenBy { it.releaseDate },
                )
        }
    return match?.let { appleCoverUrl(it.artworkUrl100) }
}

private fun appleCoverUrl(artworkUrl: String): String? {
    val host = artworkUrl.substringAfter("https://", "").substringBefore('/')
    if (!host.endsWith(".mzstatic.com") || !artworkSizeRegex.containsMatchIn(artworkUrl)) return null
    return artworkUrl.replace(artworkSizeRegex, "/600x600bb.jpg")
}

internal sealed interface AppleCoverResult {
    data class Found(
        val url: String,
    ) : AppleCoverResult

    data object NoMatch : AppleCoverResult

    /** Apple did not answer, so the song should be tried again later. */
    data object Unavailable : AppleCoverResult
}

internal suspend fun searchAppleCover(
    client: HttpClient,
    query: AppleCoverQuery,
): AppleCoverResult =
    try {
        val response =
            withTimeout(8.seconds) {
                client
                    .prepareGet("https://itunes.apple.com/search") {
                        parameter("term", query.searchTerm)
                        parameter("media", "music")
                        parameter("entity", "song")
                        parameter("limit", 50)
                        Settings.shared.lastResolvedContentCountry
                            .takeIf { it.isNotBlank() }
                            ?.let { parameter("country", it) }
                    }.readTextLimited(MAX_RESPONSE_BYTES)
            }
        val body = response.body
        if (!response.status.isSuccess() || body.isNullOrBlank()) {
            YtLogger.d(TAG, "Cover search skipped: status=${response.status}")
            AppleCoverResult.Unavailable
        } else {
            parseAppleCover(body, query)?.let(AppleCoverResult::Found) ?: AppleCoverResult.NoMatch
        }
    } catch (_: TimeoutCancellationException) {
        AppleCoverResult.Unavailable
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        YtLogger.w(TAG, "Cover search failed (${error::class.simpleName})")
        AppleCoverResult.Unavailable
    }
