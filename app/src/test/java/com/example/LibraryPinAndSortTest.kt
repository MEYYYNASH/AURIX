package com.example

import com.example.data.ArtistPageRepository
import com.example.model.AlbumInfo
import com.example.model.LibraryAlbumSortOrder
import com.example.model.LibrarySortAndPinHelper
import com.example.model.LibraryTrackSortOrder
import com.example.model.Song
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryPinAndSortTest {

  private val songs = listOf(
    Song(id = "s1", title = "Zebra", artist = "VannDa", artworkUrl = "", durationSeconds = 180L, streamUrl = ""),
    Song(id = "s2", title = "Alpha", artist = "VannDa feat. Vanthan", artworkUrl = "", durationSeconds = 320L, streamUrl = ""),
    Song(id = "s3", title = "Midnight", artist = "Adele", artworkUrl = "", durationSeconds = 240L, streamUrl = "")
  )

  private val albums = listOf(
    AlbumInfo(albumId = "a1", title = "Zulu", artist = "VannDa", year = "2021", coverUrl = null, automaticCoverUrl = null, tracks = listOf(songs[0])),
    AlbumInfo(albumId = "a2", title = "Aurora", artist = "Adele", year = "2024", coverUrl = null, automaticCoverUrl = null, tracks = listOf(songs[0], songs[1], songs[2])),
    AlbumInfo(albumId = "a3", title = "Born", artist = "VannDa", year = "2023", coverUrl = null, automaticCoverUrl = null, tracks = listOf(songs[0], songs[1]))
  )

  @Test
  fun sortTracks_supportsAllCustomOrders() {
    val byTitle = LibrarySortAndPinHelper.sortTracks(songs, LibraryTrackSortOrder.TITLE_AZ)
    assertEquals(listOf("s2", "s3", "s1"), byTitle.map { it.id })

    val byArtist = LibrarySortAndPinHelper.sortTracks(songs, LibraryTrackSortOrder.ARTIST_AZ)
    assertEquals(listOf("s3", "s1", "s2"), byArtist.map { it.id })

    val byDuration = LibrarySortAndPinHelper.sortTracks(songs, LibraryTrackSortOrder.DURATION_DESC)
    assertEquals(listOf("s2", "s3", "s1"), byDuration.map { it.id })

    val byPlays = LibrarySortAndPinHelper.sortTracks(
      tracks = songs,
      order = LibraryTrackSortOrder.MOST_PLAYED,
      playCountBySongId = mapOf("s1" to 42, "s3" to 15)
    )
    assertEquals(listOf("s1", "s3", "s2"), byPlays.map { it.id })
  }

  @Test
  fun sortPinnedAlbums_keepsPinnedFirstWhileSortingRemainingByOrder() {
    val sorted = LibrarySortAndPinHelper.sortPinnedAlbums(
      items = albums,
      pinnedIds = setOf("a1"),
      order = LibraryAlbumSortOrder.YEAR_DESC,
      idOf = { it.albumId },
      titleOf = { it.title },
      artistOf = { it.artist },
      trackCountOf = { it.tracks.size },
      yearOf = { it.year.toIntOrNull() ?: 0 }
    )
    assertEquals(listOf("a1", "a2", "a3"), sorted.map { it.albumId })

    val byTrackCount = LibrarySortAndPinHelper.sortPinnedAlbums(
      items = albums,
      pinnedIds = setOf("a3"),
      order = LibraryAlbumSortOrder.TRACK_COUNT_DESC,
      idOf = { it.albumId },
      titleOf = { it.title },
      artistOf = { it.artist },
      trackCountOf = { it.tracks.size },
      yearOf = { it.year.toIntOrNull() ?: 0 }
    )
    assertEquals(listOf("a3", "a2", "a1"), byTrackCount.map { it.albumId })
  }

  @Test
  fun artistPageRepository_matchesCollaborationsAndBuildsLocalSnapshot() {
    assertEquals("vannda", ArtistPageRepository.normalizeArtistKey("VannDa feat. Vanthan"))
    assertTrue(ArtistPageRepository.matchesArtist("VannDa feat. Vanthan", "VannDa"))
    assertFalse(ArtistPageRepository.matchesArtist("Adele", "VannDa"))

    val snapshot = ArtistPageRepository.buildLocalSnapshot(
      artistName = "VannDa",
      allLibrarySongs = songs,
      localAlbums = albums,
      playCountBySongId = mapOf("s1" to 9, "s2" to 25)
    )
    assertEquals(2, snapshot.localTracks.size)
    assertEquals("s2", snapshot.localTracks.first().id)
    assertEquals(34, snapshot.totalPlayCount)
    assertTrue(snapshot.albums.size + snapshot.singles.size >= 2)
  }
}
