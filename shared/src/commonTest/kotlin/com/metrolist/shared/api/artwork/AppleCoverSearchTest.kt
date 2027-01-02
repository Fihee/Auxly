package com.metrolist.shared.api.artwork

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Reduced from recorded iTunes Search API responses. */
class AppleCoverSearchTest {
    @Test
    fun albumDecidesBetweenReleasesOfTheSameRecording() {
        assertEquals(cover("opera"), find("Bohemian Rhapsody", "Queen", "A Night at the Opera", 354))
        assertEquals(cover("hits"), find("Bohemian Rhapsody", "Queen", "Greatest Hits", 355))
        assertNull(find("Bohemian Rhapsody", "Queen", "Stone Cold Classics", 355))
    }

    @Test
    fun songWithoutAlbumSkipsCompilations() {
        assertEquals(cover("opera"), find("Bohemian Rhapsody", "Queen", null, 355))
        assertEquals(cover("special"), find("Uptown Funk (feat. Bruno Mars)", "Mark Ronson", null, 269))
    }

    @Test
    fun anotherVersionArtistOrLengthIsNoMatch() {
        assertEquals(cover("wembley"), find("Bohemian Rhapsody (Live at Wembley Stadium / July 1986)", "Queen", null, 351))
        assertNull(find("Bohemian Rhapsody (Live)", "Queen", null, 355))
        assertNull(find("Bohemian Rhapsody", "Panic! At The Disco", null, 355))
        assertNull(find("Bohemian Rhapsody", "Queen", null, 400))
        assertNull(find("Kathang Isip", "Angela Ken", null, 307))
    }

    @Test
    fun videoTitleNamesTheArtist() {
        assertEquals(cover("special"), find("Mark Ronson - Uptown Funk (Official Video) ft. Bruno Mars", "MarkRonsonVEVO", null, 271, true))
        assertEquals(cover("isip"), find("Ben&Ben - Kathang Isip (Official Lyric Video)", "Some Channel", null, 319, true))
        assertNull(find("Ben&Ben - Kathang Isip (Karaoke)", "Some Channel", null, 319, true))
    }

    @Test
    fun musicVideoMayBeLongerThanTheSong() {
        assertEquals(cover("native"), find("OneRepublic - Counting Stars", "OneRepublic", null, 284, true))
        assertNull(find("OneRepublic - Counting Stars", "OneRepublic", null, 3600, true))
        assertNull(find("Counting Stars", "OneRepublic", null, 284))
    }

    private fun find(
        title: String,
        artist: String,
        album: String?,
        seconds: Long,
        isVideo: Boolean = false,
    ): String? = parseAppleCover(RESPONSE, AppleCoverQuery(title, listOf(artist), album, seconds * 1000, isVideo))

    private fun cover(id: String) = "https://is1-ssl.mzstatic.com/image/thumb/Music/$id.jpg/600x600bb.jpg"

    private companion object {
        fun song(
            title: String,
            artist: String,
            album: String,
            durationMs: Long,
            date: String,
            id: String,
            albumArtist: String? = null,
        ) = """{"wrapperType":"track","kind":"song","trackName":"$title","artistName":"$artist","collectionName":"$album",""" +
            albumArtist?.let { """"collectionArtistName":"$it",""" }.orEmpty() +
            """"trackTimeMillis":$durationMs,"releaseDate":"${date}T12:00:00Z",""" +
            """"artworkUrl100":"https://is1-ssl.mzstatic.com/image/thumb/Music/$id.jpg/100x100bb.jpg"}"""

        val RESPONSE =
            listOf(
                song("Bohemian Rhapsody", "Queen", "Greatest Hits", 355145, "1975-10-31", "hits"),
                song(
                    "Bohemian Rhapsody (Live At Wembley Stadium / July 1986)",
                    "Queen",
                    "Live at Wembley Stadium",
                    350613,
                    "1990-12-10",
                    "wembley",
                ),
                song("Bohemian Rhapsody", "Queen", "Bohemian Rhapsody (The Original Soundtrack)", 354947, "1975-10-31", "film"),
                song("Bohemian Rhapsody", "Queen", "A Night At The Opera", 354320, "1975-10-31", "opera"),
                song("Kathang Isip", "Ben&Ben", "Kathang Isip - Single", 318814, "2017-06-23", "isip"),
                song(
                    "Kathang Isip",
                    "Ben&Ben & Angela Ken",
                    "It's Okay to Not Be Okay - EP",
                    307592,
                    "2025-08-22",
                    "okay",
                    "Various Artists",
                ),
                song("Counting Stars", "OneRepublic", "Native", 257839, "2013-03-22", "native"),
                song("Uptown Funk (feat. Bruno Mars)", "Mark Ronson", "Uptown Special", 269658, "2014-11-10", "special"),
                song("Uptown Funk (feat. Bruno Mars)", "Mark Ronson", "Cardio Pop 2023", 270627, "2014-11-10", "cardio", "Various Artists"),
            ).joinToString(",", """{"resultCount":9,"results":[""", "]}")
    }
}
