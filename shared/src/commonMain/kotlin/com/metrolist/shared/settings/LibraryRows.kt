package com.metrolist.shared.settings

/** A line of the Lens Library that leads to one kind of item. */
data class LibraryRow(
    val filter: LibraryFilterType,
    val visible: Boolean = true,
)

private val DefaultLibraryRows =
    listOf(
        LibraryFilterType.PLAYLISTS,
        LibraryFilterType.ARTISTS,
        LibraryFilterType.ALBUMS,
        LibraryFilterType.TRACKS,
        LibraryFilterType.LIKED,
        LibraryFilterType.DOWNLOADED,
        LibraryFilterType.PODCASTS,
    )

/** All lines in the chosen order, the hidden ones too. A kind that the saved choice does not know yet comes last. */
fun Settings.libraryRows(): List<LibraryRow> {
    val saved =
        savedLibraryRows.split(",").mapNotNull { entry ->
            val filter = DefaultLibraryRows.firstOrNull { it.name == entry.substringBefore(":") }
            filter?.let { LibraryRow(it, visible = entry.substringAfter(":") != "false") }
        }
    val rows = (saved + DefaultLibraryRows.map { LibraryRow(it) }).distinctBy { it.filter }
    return if (hidePodcasts) rows.filterNot { it.filter == LibraryFilterType.PODCASTS } else rows
}

fun Settings.saveLibraryRows(rows: List<LibraryRow>) {
    savedLibraryRows = rows.joinToString(",") { "${it.filter.name}:${it.visible}" }
}
