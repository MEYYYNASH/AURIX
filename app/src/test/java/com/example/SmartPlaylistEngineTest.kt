package com.example

import com.example.data.PlayLogEntity
import com.example.model.Song
import com.example.recommendation.CustomSmartPlaylistRule
import com.example.recommendation.SmartPlaylistCategory
import com.example.recommendation.SmartPlaylistEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SmartPlaylistEngineTest {

  private fun song(
    id: String,
    title: String,
    artist: String,
    genre: String = "Pop",
    bpm: Int = 110,
    mood: String = "Chill",
    isFavorite: Boolean = false,
    addedAtMs: Long = 0L
  ) = Song(
    id = id,
    title = title,
    artist = artist,
    artworkUrl = "",
    durationSeconds = 180L,
    streamUrl = "file:///music/$id.mp3",
    source = "Local",
    isFavorite = isFavorite,
    genre = genre,
    bpm = bpm,
    mood = mood,
    chill = if (mood == "Chill") 0.8f else 0.2f,
    energetic = if (mood == "Energetic") 0.85f else 0.2f,
    hasMoodMetadata = true,
    addedAtMs = addedAtMs
  )

  private fun log(song: Song, skipped: Boolean = false) = PlayLogEntity(
    songId = song.id,
    title = song.title,
    artist = song.artist,
    artworkUrl = song.artworkUrl,
    durationSeconds = song.durationSeconds,
    streamUrl = song.streamUrl,
    source = song.source,
    genre = song.genre,
    bpm = song.bpm,
    mood = song.mood,
    skipped = skipped
  )

  @Test
  fun generateSmartPlaylists_createsBehavioralSmartAutoPlaylistsAndCustomRules() {
    val heavyA = song("heavy_a", "Midnight Echo", "Artist A", genre = "Phonk", bpm = 132, mood = "Energetic", addedAtMs = 1_000L)
    val heavyB = song("heavy_b", "Neon Rush", "Artist B", genre = "Phonk", bpm = 136, mood = "Energetic", addedAtMs = 2_000L)
    val favFreshA = song("fav_a", "Velvet Haze", "Artist C", genre = "Lo-fi", bpm = 82, mood = "Chill", isFavorite = true, addedAtMs = 5_000L)
    val favFreshB = song("fav_b", "Rainy Coffee", "Artist D", genre = "Lo-fi", bpm = 84, mood = "Chill", isFavorite = true, addedAtMs = 6_000L)

    val logs = listOf(
      log(heavyA), log(heavyA), log(heavyA),
      log(heavyB), log(heavyB),
      log(favFreshA, skipped = true), // skipped plays do not promote into Heavy Rotation
      log(favFreshA, skipped = false) // 1 valid play -> still qualifies for Unheard Favorites
    )

    val customRule = CustomSmartPlaylistRule(
      id = "rule_phonk",
      name = "Night Phonk Drive",
      moodFilter = "Energetic",
      genreFilter = "Phonk",
      minBpm = 122,
      maxBpm = 160,
      favoritesOnly = false
    )

    val playlists = SmartPlaylistEngine.generateSmartPlaylists(
      songs = listOf(heavyA, heavyB, favFreshA, favFreshB),
      playLogs = logs,
      customRules = listOf(customRule)
    )

    val heavyPl = playlists.firstOrNull { it.id == "smart_auto_heavy_rotation" }
    assertNotNull(heavyPl)
    assertEquals(SmartPlaylistCategory.SMART, heavyPl!!.category)
    assertEquals(setOf("heavy_a", "heavy_b"), heavyPl.tracks.map { it.id }.toSet())

    val freshPl = playlists.firstOrNull { it.id == "smart_auto_recent_adds" }
    assertNotNull(freshPl)
    assertEquals(SmartPlaylistCategory.SMART, freshPl!!.category)
    assertEquals(4, freshPl.tracks.size)

    val unheardFavPl = playlists.firstOrNull { it.id == "smart_auto_unheard_favs" }
    assertNotNull(unheardFavPl)
    assertEquals(setOf("fav_a", "fav_b"), unheardFavPl!!.tracks.map { it.id }.toSet())

    val customPl = playlists.firstOrNull { it.id == "smart_custom_rule_phonk" }
    assertNotNull(customPl)
    assertEquals(SmartPlaylistCategory.CUSTOM, customPl!!.category)
    assertEquals("Night Phonk Drive", customPl.title)
    assertEquals(setOf("heavy_a", "heavy_b"), customPl.tracks.map { it.id }.toSet())
  }

  @Test
  fun encodeAndDecodeCustomRules_roundTripsAllFieldsAndHandlesMalformedJson() {
    val original = listOf(
      CustomSmartPlaylistRule(
        id = "r1",
        name = "Chill Favorites",
        moodFilter = "Chill",
        genreFilter = "Lo-fi",
        minBpm = 70,
        maxBpm = 95,
        favoritesOnly = true,
        minDurationSec = 90,
        createdAtMs = 123456L
      ),
      CustomSmartPlaylistRule(
        id = "r2",
        name = "High BPM",
        minBpm = 122,
        maxBpm = 240,
        favoritesOnly = false,
        createdAtMs = 654321L
      )
    )

    val json = SmartPlaylistEngine.encodeCustomRules(original)
    val decoded = SmartPlaylistEngine.decodeCustomRules(json)
    assertEquals(original, decoded)

    assertTrue(SmartPlaylistEngine.decodeCustomRules("").isEmpty())
    assertTrue(SmartPlaylistEngine.decodeCustomRules("not-valid-json").isEmpty())
  }
}
