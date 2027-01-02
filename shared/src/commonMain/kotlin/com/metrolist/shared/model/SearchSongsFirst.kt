package com.metrolist.shared.model

/**
 * Songs before videos, as YouTube often answers a song title with its video.
 *
 * A video at the top makes room for the song it belongs to, or moves below the songs when none of them matches.
 */
internal fun SearchSummaryPage.songsFirst(): SearchSummaryPage {
    val sections = summaries.map { it.copy(items = it.items.videosLast()) }
    val songSections = sections.filter { !it.isTopResult && it.items.any(YTItem::isSongTrack) }
    val rest = sections.filter { !it.isTopResult && it !in songSections }
    val top = summaries.firstOrNull { it.isTopResult } ?: return copy(summaries = songSections + rest)
    val topVideo = (top.items.firstOrNull() as? SongItem)?.takeIf { it.isVideoSong }
    val topItems = top.items.drop(1).videosLast()
    if (topVideo == null) {
        return copy(summaries = listOf(top.copy(items = top.items.take(1) + topItems)) + songSections + rest)
    }
    val matches = (topItems + songSections.flatMap { it.items }).filter { it.isSongTrack() && it.isSongOf(topVideo) }
    // A cover version has the same title.
    val song = matches.firstOrNull { it.sharesArtistWith(topVideo) } ?: matches.firstOrNull()
    if (song == null) return copy(summaries = songSections + top + rest)
    val related = (topItems.filter { it.id != song.id } + topVideo).videosLast()
    return copy(summaries = listOf(top.copy(items = listOf(song) + related)) + songSections + rest)
}

internal fun List<YTItem>.videosLast(): List<YTItem> = sortedBy { it is SongItem && it.isVideoSong }

private fun YTItem.isSongTrack(): Boolean = this is SongItem && !isVideoSong && !isPodcast

/** Video titles hold the title of the song among other words, such as "Artist - Title (Official Video)". */
private fun YTItem.isSongOf(video: SongItem): Boolean {
    val title = title.substringBefore(" (").matchKey()
    return title.isNotBlank() && " $title " in " ${video.title.matchKey()} "
}

private fun YTItem.sharesArtistWith(video: SongItem): Boolean {
    val artists = video.artists.map { it.name.matchKey() }
    return this is SongItem && this.artists.any { it.name.matchKey() in artists }
}

private fun String.matchKey(): String =
    lowercase()
        .map { if (it.isLetterOrDigit()) it else ' ' }
        .joinToString("")
        .split(' ')
        .filter(String::isNotEmpty)
        .joinToString(" ")
