package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import com.example.model.AlbumInfo
import com.example.model.Song
import com.example.ui.screens.AlbumTrackListSection
import com.example.ui.screens.computeAlbumDockedBarProgress
import com.example.ui.screens.computeAlbumHeroCoverAlpha
import com.example.ui.screens.computeAlbumHeroFadeAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AlbumTelegramMotionTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun albumScrollCurves_neverOverlapHeroAndDockedTitlesAcrossFullRange() {
    assertEquals(1f, computeAlbumHeroFadeAlpha(0f), 0.0001f)
    assertEquals(1f, computeAlbumHeroCoverAlpha(0f), 0.0001f)
    assertEquals(0f, computeAlbumDockedBarProgress(0f), 0.0001f)

    assertEquals(0f, computeAlbumHeroFadeAlpha(1f), 0.0001f)
    assertEquals(0f, computeAlbumHeroCoverAlpha(1f), 0.0001f)
    assertEquals(1f, computeAlbumDockedBarProgress(1f), 0.0001f)

    var prevHeroAlpha = 1f
    var prevDockedProgress = 0f
    for (step in 0..100) {
      val fraction = step / 100f
      val heroAlpha = computeAlbumHeroFadeAlpha(fraction)
      val coverAlpha = computeAlbumHeroCoverAlpha(fraction)
      val dockedProgress = computeAlbumDockedBarProgress(fraction)

      assertTrue("Hero fade alpha must be monotonic non-increasing", heroAlpha <= prevHeroAlpha + 0.0001f)
      assertTrue("Docked bar progress must be monotonic non-decreasing", dockedProgress >= prevDockedProgress - 0.0001f)
      assertTrue("Hero cover alpha must stay in 0..1", coverAlpha in 0f..1f)
      assertFalse(
        "Hero title (alpha=$heroAlpha) and docked sticky title (progress=$dockedProgress) must never both be visible at fraction=$fraction",
        heroAlpha > 0.001f && dockedProgress > 0.001f
      )

      prevHeroAlpha = heroAlpha
      prevDockedProgress = dockedProgress
    }
  }

  @Test
  fun albumTrackListSection_elasticPullAndScrollCollapse_renderSmoothlyWithoutErrors() {
    val tracks = (1..25).map { idx ->
      Song(
        id = "album_motion_song_$idx",
        title = "Track $idx",
        artist = "AURIX Artist",
        artworkUrl = "",
        durationSeconds = 180L + idx,
        fullDurationSeconds = 180L + idx,
        streamUrl = "file:///music/track_$idx.mp3",
        source = "LOCAL"
      )
    }
    val album = AlbumInfo(
      albumId = "fav_mix",
      title = "my fav",
      artist = "AURIX Mix",
      year = "2026",
      coverUrl = null,
      automaticCoverUrl = null,
      tracks = tracks
    )

    composeTestRule.mainClock.autoAdvance = false
    composeTestRule.setContent {
      AlbumTrackListSection(
        albumTitle = album.title,
        artistName = album.artist,
        albumYear = album.year,
        albumInfo = album,
        tracks = tracks,
        currentSong = tracks.first(),
        isPlaying = true,
        reducedMotion = false,
        onBackClick = {}
      )
    }

    composeTestRule.mainClock.advanceTimeBy(300L)
    composeTestRule.onNodeWithTag("album_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("album_cover_art").assertIsDisplayed()
    composeTestRule.onNodeWithTag("album_play_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("album_shuffle_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("album_back_button").assertIsDisplayed()

    // Pull down at top (Telegram-style elastic overscroll bounce)
    composeTestRule.onNodeWithTag("album_banner").performTouchInput {
      swipeDown(startY = height * 0.25f, endY = height * 0.85f, durationMillis = 160L)
    }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.onNodeWithTag("album_cover_art").assertIsDisplayed()

    // Scroll up into collapsed docked top bar state
    composeTestRule.onNodeWithTag("album_banner").performTouchInput {
      swipeUp(startY = height * 0.85f, endY = height * 0.10f, durationMillis = 180L)
    }
    composeTestRule.mainClock.advanceTimeBy(500L)
    composeTestRule.onNodeWithTag("album_back_button").assertIsDisplayed()
  }
}
