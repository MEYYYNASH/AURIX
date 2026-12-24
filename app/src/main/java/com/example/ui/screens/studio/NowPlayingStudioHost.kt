package com.example.ui.screens.studio

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.PreferencesManager
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.playback.AudioSpectrumBus
import com.example.playback.EqualizerUiState
import com.example.ui.screens.computeOrbiBeatEnergy
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Unified 4-Skin Studio Now Playing Host integrated with AURIX's live Media3 state,
 * DataStore preferences, Palette color cache, swipe-down dismiss gesture, and skin-name toast.
 */
@Composable
fun NowPlayingStudioHost(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyricsTab: Boolean,
  onToggleLyricsTab: (Boolean) -> Unit,
  activeSkin: PlayerSkin,
  onSelectSkinId: (String) -> Unit,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  playbackSpeed: Float,
  sleepMinutes: Int,
  sleepRemainingSeconds: Long,
  sleepEndOfTrack: Boolean,
  beatEnergy: Float,
  appReducedMotion: Boolean,
  currentLanguage: String,
  onSetLanguage: (String) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onSearchLyrics: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetSleepMinutes: (Int) -> Unit,
  onSetSleepEndOfTrack: () -> Unit,
  onCancelSleep: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onOpenAllSkins: () -> Unit,
  onClose: () -> Unit,
  equalizerState: EqualizerUiState = EqualizerUiState(),
  queue: List<Song> = emptyList(),
  freeScrollCollapseEnabled: Boolean = true,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val haptic = LocalHapticFeedback.current
  val prefs = remember(context) { PreferencesManager(context) }

  val noirAccentHex by prefs.studioNoirAccentHex.collectAsStateWithLifecycle(initialValue = "#FF3B2F")
  val noirAccent = remember(noirAccentHex) { NoirAccent.fromHex(noirAccentHex) }
  val reducedMotion = rememberEffectiveReducedMotion(appReducedMotion)

  val (paletteColors, _) = rememberStudioPaletteAndBitmap(song.artworkUrl, song.source)

  // Leaf-isolated live position & beat state (zero root recomposition on tick)
  val livePositionState = remember(song.id) { mutableLongStateOf(currentPositionMs) }
  val liveBeatState = remember { mutableFloatStateOf(beatEnergy) }
  LaunchedEffect(currentPositionMs) {
    livePositionState.longValue = currentPositionMs
  }
  LaunchedEffect(beatEnergy) {
    liveBeatState.floatValue = beatEnergy
  }
  LaunchedEffect(isPlaying, song.id, reducedMotion) {
    if (isPlaying) {
      val stepDelay = if (reducedMotion) 180L else 33L
      while (isActive) {
        livePositionState.longValue = positionProvider().coerceAtLeast(0L)
        val rawBars = AudioSpectrumBus.bars.value
        liveBeatState.floatValue = if (rawBars.isNotEmpty()) {
          computeOrbiBeatEnergy(rawBars, true, reducedMotion)
        } else {
          0f
        }
        delay(stepDelay)
      }
    } else {
      liveBeatState.floatValue = 0f
    }
  }
  val positionReader = remember(song.id) { { livePositionState.longValue } }
  val beatReader = remember { { liveBeatState.floatValue } }

  // Skin-name Toast on skin switch
  var toastVisible by remember { mutableStateOf(false) }
  var toastSkinName by remember { mutableStateOf(activeSkin.labelFor(currentLanguage)) }
  var toastTrigger by remember { mutableLongStateOf(0L) }
  LaunchedEffect(toastTrigger) {
    if (toastTrigger > 0L) {
      toastVisible = true
      delay(1600L)
      toastVisible = false
    }
  }

  // Swipe-down to close
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  val dismissThresholdPx = with(LocalDensity.current) { 140.dp.toPx() }
  val animatedOffsetPx by animateFloatAsState(
    targetValue = dragOffsetPx,
    animationSpec = if (reducedMotion) snap() else tween(140),
    label = "studio_swipe_down_offset"
  )

  val uiState = remember(
    song,
    durationMs,
    isPlaying,
    shuffleEnabled,
    repeatEnabled,
    lyricsResult,
    lyricOffsetMs,
    showLyricsTab,
    activeSkin,
    noirAccent,
    paletteColors,
    playbackSpeed,
    sleepMinutes,
    sleepRemainingSeconds,
    sleepEndOfTrack,
    currentLanguage,
    reducedMotion,
    equalizerState,
    queue
  ) {
    PlayerUiState(
      song = song,
      positionMs = currentPositionMs,
      durationMs = durationMs,
      isPlaying = isPlaying,
      shuffleEnabled = shuffleEnabled,
      repeatEnabled = repeatEnabled,
      isFavorite = song.isFavorite,
      lyrics = lyricsResult?.synced.orEmpty(),
      plainLyrics = lyricsResult?.plain,
      lyricOffsetMs = lyricOffsetMs,
      activeTab = if (showLyricsTab) PlayerTab.LYRICS else PlayerTab.PLAYER,
      skin = activeSkin,
      noirAccent = noirAccent,
      paletteColors = paletteColors,
      playbackSpeed = playbackSpeed,
      sleepMinutes = sleepMinutes,
      sleepRemainingSeconds = sleepRemainingSeconds,
      sleepEndOfTrack = sleepEndOfTrack,
      language = currentLanguage,
      beatEnergy = 0f,
      reducedMotion = reducedMotion,
      equalizerState = equalizerState,
      queue = queue
    )
  }

  val latestSkin by rememberUpdatedState(activeSkin)
  val latestNoirAccent by rememberUpdatedState(noirAccent)
  val latestLanguage by rememberUpdatedState(currentLanguage)
  val latestDurationMs by rememberUpdatedState(durationMs)
  val latestSongDurationMs by rememberUpdatedState(song.durationSeconds * 1000L)

  val callbacks = remember {
    PlayerCallbacks(
      onBack = onClose,
      onSelectTab = { tab -> onToggleLyricsTab(tab == PlayerTab.LYRICS) },
      onCycleSkin = {
        val nextSkin = latestSkin.next()
        toastSkinName = nextSkin.labelFor(latestLanguage)
        toastTrigger++
        onSelectSkinId(nextSkin.id)
      },
      onSelectSkin = { chosen ->
        if (chosen != latestSkin) {
          toastSkinName = chosen.labelFor(latestLanguage)
          toastTrigger++
          onSelectSkinId(chosen.id)
        }
      },
      onCycleNoirAccent = {
        val nextAccent = latestNoirAccent.next()
        scope.launch { prefs.setStudioNoirAccentHex(nextAccent.hex) }
      },
      onSelectNoirAccent = { chosen ->
        scope.launch { prefs.setStudioNoirAccentHex(chosen.hex) }
      },
      onTogglePlayPause = onPlayPause,
      onNext = onNext,
      onPrevious = onPrevious,
      onSeekTo = onSeekTo,
      onRewind10 = { onSeekTo((positionReader() - 10_000L).coerceAtLeast(0L)) },
      onFastForward10 = {
        val maxDur = latestDurationMs.coerceAtLeast(latestSongDurationMs)
        onSeekTo((positionReader() + 10_000L).coerceAtMost(maxDur))
      },
      onToggleShuffle = onToggleShuffle,
      onToggleRepeat = onToggleRepeat,
      onToggleFavorite = onToggleFavorite,
      onSearchLyrics = onSearchLyrics,
      onOpenQueue = onOpenQueue,
      onOpenEqualizer = onOpenEqualizer,
      onOpenDetails = onOpenDetails,
      onOpenAllSkins = onOpenAllSkins,
      onSetLanguage = onSetLanguage,
      onSetPlaybackSpeed = onSetPlaybackSpeed,
      onSetSleepMinutes = onSetSleepMinutes,
      onSetSleepEndOfTrack = onSetSleepEndOfTrack,
      onCancelSleep = onCancelSleep
    )
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .graphicsLayer {
        translationY = animatedOffsetPx
        val frac = (animatedOffsetPx / dismissThresholdPx).coerceIn(0f, 1f)
        alpha = 1f - (frac * 0.25f)
      }
      .pointerInput(dismissThresholdPx, showLyricsTab, freeScrollCollapseEnabled) {
        if (!showLyricsTab && freeScrollCollapseEnabled) {
          detectVerticalDragGestures(
            onVerticalDrag = { _, dragAmount ->
              if (dragOffsetPx + dragAmount >= 0f) {
                dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
              }
            },
            onDragEnd = {
              if (dragOffsetPx >= dismissThresholdPx) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClose()
              }
              dragOffsetPx = 0f
            },
            onDragCancel = { dragOffsetPx = 0f }
          )
        }
      }
  ) {
    CompositionLocalProvider(
      LocalStudioPositionMs provides positionReader,
      LocalStudioBeatEnergy provides beatReader
    ) {
      AnimatedContent(
        targetState = uiState.skin,
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(tween(80)) togetherWith fadeOut(tween(80))
          } else {
            (fadeIn(tween(240)) + slideInHorizontally { it / 10 }) togetherWith
              (fadeOut(tween(190)) + slideOutHorizontally { -it / 12 })
          }
        },
        label = "studio_skin_switch",
        modifier = Modifier.fillMaxSize()
      ) { skin ->
        when (skin) {
          PlayerSkin.NoirPoster -> NoirPosterSkin(state = uiState, callbacks = callbacks)
          PlayerSkin.LiquidGlass -> LiquidGlassSkin(state = uiState, callbacks = callbacks)
          PlayerSkin.Cassette -> CassetteSkin(state = uiState, callbacks = callbacks)
          PlayerSkin.SwissEditorial -> SwissEditorialSkin(state = uiState, callbacks = callbacks)
        }
      }
    }

    // Small skin-name toast under the top bar
    StudioSkinToast(
      visible = toastVisible,
      skinName = toastSkinName,
      accentColor = when (activeSkin) {
        PlayerSkin.NoirPoster -> noirAccent.color
        else -> activeSkin.defaultAccent
      },
      reducedMotion = reducedMotion,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(top = 64.dp)
    )
  }
}

@Preview(name = "Studio Host Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun NowPlayingStudioHostPreviewDark() {
  MaterialTheme {
    NoirPosterSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.NoirPoster),
      callbacks = PlayerCallbacks()
    )
  }
}

@Preview(name = "Studio Host Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun NowPlayingStudioHostPreviewLight() {
  MaterialTheme {
    SwissEditorialSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.SwissEditorial),
      callbacks = PlayerCallbacks()
    )
  }
}
