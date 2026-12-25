package com.example.model

enum class LibraryTrackSortOrder(val id: String) {
  RECENT("recent"),
  TITLE_AZ("title_az"),
  ARTIST_AZ("artist_az"),
  DURATION_DESC("duration_desc"),
  MOST_PLAYED("most_played");

  companion object {
    fun fromId(id: String?): LibraryTrackSortOrder =
      entries.firstOrNull { it.id == id } ?: RECENT
  }
}

enum class LibraryAlbumSortOrder(val id: String) {
  RECENT("recent"),
  TITLE_AZ("title_az"),
  ARTIST_AZ("artist_az"),
  TRACK_COUNT_DESC("track_count_desc"),
  YEAR_DESC("year_desc");

  companion object {
    fun fromId(id: String?): LibraryAlbumSortOrder =
      entries.firstOrNull { it.id == id } ?: RECENT
  }
}

object LibrarySortAndPinHelper {
  fun sortTracks(
    tracks: List<Song>,
    order: LibraryTrackSortOrder,
    playCountBySongId: Map<String, Int> = emptyMap()
  ): List<Song> {
    return when (order) {
      LibraryTrackSortOrder.RECENT -> tracks
      LibraryTrackSortOrder.TITLE_AZ -> tracks.sortedWith(
        compareBy<Song> { it.title.lowercase() }.thenBy { it.artist.lowercase() }
      )
      LibraryTrackSortOrder.ARTIST_AZ -> tracks.sortedWith(
        compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() }
      )
      LibraryTrackSortOrder.DURATION_DESC -> tracks.sortedWith(
        compareByDescending<Song> { it.durationSeconds }.thenBy { it.title.lowercase() }
      )
      LibraryTrackSortOrder.MOST_PLAYED -> tracks.sortedWith(
        compareByDescending<Song> { playCountBySongId[it.id] ?: 0 }
          .thenBy { it.title.lowercase() }
      )
    }
  }

  fun <T> sortPinnedAlbums(
    items: List<T>,
    pinnedIds: Set<String>,
    order: LibraryAlbumSortOrder,
    idOf: (T) -> String,
    titleOf: (T) -> String,
    artistOf: (T) -> String,
    trackCountOf: (T) -> Int,
    yearOf: (T) -> Int
  ): List<T> {
    val pinnedComparator = compareByDescending<T> { idOf(it) in pinnedIds }
    val secondary: Comparator<T> = when (order) {
      LibraryAlbumSortOrder.RECENT -> Comparator { _, _ -> 0 }
      LibraryAlbumSortOrder.TITLE_AZ -> compareBy<T> { titleOf(it).lowercase() }
      LibraryAlbumSortOrder.ARTIST_AZ -> compareBy<T> { artistOf(it).lowercase() }.thenBy { titleOf(it).lowercase() }
      LibraryAlbumSortOrder.TRACK_COUNT_DESC -> compareByDescending<T> { trackCountOf(it) }.thenBy { titleOf(it).lowercase() }
      LibraryAlbumSortOrder.YEAR_DESC -> compareByDescending<T> { yearOf(it) }.thenBy { titleOf(it).lowercase() }
    }
    return items.sortedWith(pinnedComparator.thenComparing(secondary))
  }

  fun <T> sortPinnedFirst(
    items: List<T>,
    pinnedIds: Set<String>,
    idOf: (T) -> String
  ): List<T> {
    if (pinnedIds.isEmpty()) return items
    return items.sortedByDescending { idOf(it) in pinnedIds }
  }
}
