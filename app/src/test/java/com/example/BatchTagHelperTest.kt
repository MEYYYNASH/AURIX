package com.example

import com.example.data.TrackMetadataOverride
import com.example.model.Song
import com.example.ui.screens.BatchTagHelper
import com.example.ui.screens.BatchTagRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatchTagHelperTest {

  @Test
  fun buildOverrideForSong_updatesOnlyCheckedFieldsAndCleansYoutubeNoise() {
    val song = Song(
      id = "yt_abc",
      title = "Time To Rise (Official Music Video) [4K]",
      artist = "VannDa Official",
      artworkUrl = "https://example.com/old.jpg",
      durationSeconds = 210L,
      streamUrl = "https://youtube.com/watch?v=abc",
      album = "Original Album",
      year = "2020",
      genre = "Hip-Hop"
    )
    val existing = TrackMetadataOverride(
      songId = "yt_abc",
      title = null,
      artist = "VannDa",
      album = "Skull 2",
      year = "2021",
      genre = "Khmer Hip-Hop",
      artworkPath = "/cache/custom_art.jpg"
    )
    val request = BatchTagRequest(
      applyArtist = false,
      artist = "Ignored Artist",
      applyAlbum = true,
      album = "Khmer Classics",
      applyYear = false,
      year = "1999",
      applyGenre = true,
      genre = "Khmer",
      cleanYoutubeTitles = true,
      applyArtwork = false,
      artworkPath = "/cache/new_art.jpg"
    )

    assertTrue(request.hasAnyChange)

    val merged = BatchTagHelper.buildOverrideForSong(song, existing, request)
    assertEquals("Time To Rise", merged.title)
    // Unchecked fields preserve existing override values rather than overwriting
    assertEquals("VannDa", merged.artist)
    assertEquals("2021", merged.year)
    assertEquals("/cache/custom_art.jpg", merged.artworkPath)
    // Checked fields update cleanly
    assertEquals("Khmer Classics", merged.album)
    assertEquals("Khmer", merged.genre)

    val applied = merged.applyTo(song)
    assertEquals("Time To Rise", applied.title)
    assertEquals("VannDa", applied.artist)
    assertEquals("Khmer Classics", applied.album)
    assertEquals("2021", applied.year)
    assertEquals("Khmer", applied.genre)
    assertEquals("/cache/custom_art.jpg", applied.artworkUrl)
  }

  @Test
  fun buildOverrideForSong_returnsEmptyRequestFalseAndKeepsNullsWhenNoChangesChecked() {
    val song = Song(
      id = "local_1",
      title = "Plain Title",
      artist = "Artist",
      artworkUrl = "",
      durationSeconds = 180L,
      streamUrl = "file:///music/plain.mp3",
      source = "Local"
    )
    val emptyRequest = BatchTagRequest()
    assertFalse(emptyRequest.hasAnyChange)

    val untouched = BatchTagHelper.buildOverrideForSong(song, existing = null, request = emptyRequest)
    assertNull(untouched.title)
    assertNull(untouched.artist)
    assertNull(untouched.album)
    assertNull(untouched.year)
    assertNull(untouched.genre)
    assertNull(untouched.artworkPath)
  }
}
