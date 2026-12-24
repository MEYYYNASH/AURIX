package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import com.example.model.Song
import com.example.ui.screens.MiniPlayer
import com.example.ui.screens.applyMiniPlayerElasticResistance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MiniPlayerGestureTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  private val sampleSong = Song(
    id = "mini_gesture_1",
    title = "Aurora Echoes",
    artist = "AURIX Artist",
    artworkUrl = "",
    durationSeconds = 210L,
    fullDurationSeconds = 210L,
    streamUrl = "file:///music/aurora.mp3",
    source = "LOCAL"
  )

  @Test
  fun elasticResistance_tracksLinearInsideThresholdAndDampsBeyond() {
    val threshold = 100f
    val maxTravel = 180f

    assertEquals(0f, applyMiniPlayerElasticResistance(0f, threshold, maxTravel), 0.001f)
    assertEquals(65f, applyMiniPlayerElasticResistance(65f, threshold, maxTravel), 0.001f)
    assertEquals(-100f, applyMiniPlayerElasticResistance(-100f, threshold, maxTravel), 0.001f)

    val dampedPos = applyMiniPlayerElasticResistance(250f, threshold, maxTravel)
    assertTrue("Beyond threshold must keep growing past $threshold", dampedPos > threshold)
    assertTrue("Beyond threshold must stay strictly below $maxTravel", dampedPos < maxTravel)

    val dampedNeg = applyMiniPlayerElasticResistance(-250f, threshold, maxTravel)
    assertTrue("Negative drag beyond threshold must stay > -$maxTravel", dampedNeg > -maxTravel)
    assertTrue("Negative drag beyond threshold must exceed -$threshold", dampedNeg < -threshold)
  }

  @Test
  fun miniPlayer_swipeLeftRightUpDownAndToggleOff_dispatchExpectedActions() {
    var nextCount = 0
    var prevCount = 0
    var swipeExpandCount = 0
    var swipeDismissCount = 0
    var tapCount = 0
    var freeScrollEnabled by mutableStateOf(true)

    composeTestRule.setContent {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        MiniPlayer(
          song = sampleSong,
          isPlaying = true,
          currentPositionMs = 30_000L,
          durationMs = 210_000L,
          darkTheme = true,
          reducedMotion = true,
          freeScrollEnabled = freeScrollEnabled,
          onPlayPauseClick = {},
          onFavoriteClick = {},
          onSwipeNext = { nextCount++ },
          onSwipePrevious = { prevCount++ },
          onSwipeUpExpand = { swipeExpandCount++ },
          onSwipeDownDismiss = { swipeDismissCount++ },
          onClick = { tapCount++ }
        )
      }
    }

    composeTestRule.waitForIdle()

    // 1. Swipe left -> Next Track
    composeTestRule.onNodeWithTag("mini_player_card").performTouchInput {
      swipeLeft(startX = width * 0.72f, endX = width * 0.12f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    assertEquals("Swipe left must trigger next track", 1, nextCount)
    assertEquals(0, prevCount)

    // 2. Swipe right -> Previous Track
    composeTestRule.onNodeWithTag("mini_player_card").performTouchInput {
      swipeRight(startX = width * 0.20f, endX = width * 0.80f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    assertEquals("Swipe right must trigger previous track", 1, prevCount)

    // 3. Scroll up -> Expand Full Player
    composeTestRule.onNodeWithTag("mini_player_card").performTouchInput {
      swipeUp(startY = height * 0.75f, endY = -height * 1.6f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    assertEquals("Scroll up must expand Full Player", 1, swipeExpandCount)

    // 4. Scroll down -> Dismiss Mini-Player
    composeTestRule.onNodeWithTag("mini_player_card").performTouchInput {
      swipeDown(startY = height * 0.25f, endY = height * 2.4f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    assertEquals("Scroll down must dismiss Mini-Player", 1, swipeDismissCount)

    // 5. Turn free scroll OFF -> vertical up/down do nothing, tap & horizontal swipes still work
    freeScrollEnabled = false
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("mini_player_card").performTouchInput {
      swipeUp(startY = height * 0.75f, endY = -height * 1.6f, durationMillis = 120L)
      swipeDown(startY = height * 0.25f, endY = height * 2.4f, durationMillis = 120L)
    }
    composeTestRule.waitForIdle()
    assertEquals("Vertical scroll up must be ignored when free scroll toggle is OFF", 1, swipeExpandCount)
    assertEquals("Vertical scroll down must be ignored when free scroll toggle is OFF", 1, swipeDismissCount)

    // 6. Tap -> Expand Full Player
    composeTestRule.onNodeWithTag("mini_player_card").performClick()
    composeTestRule.waitForIdle()
    assertEquals("Tap must trigger onClick to open Full Player", 1, tapCount)
  }
}
