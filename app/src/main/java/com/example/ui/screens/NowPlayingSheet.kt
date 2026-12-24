package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.launch
import com.example.R
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.playback.AudioSpectrumBus
import com.example.playback.EqPreset
import com.example.playback.EqualizerUiState
import com.example.recommendation.MoodFlowPick
import com.example.recommendation.SimilarTrack
import com.example.ui.screens.studio.NowPlayingStudioHost
import com.example.ui.screens.studio.PlayerSkin
import com.example.ui.theme.HeartRed
import kotlin.math.abs

private enum class NowPlayingMainPane { PLAYER, LYRICS, QUEUE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long = { currentPositionMs },
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long = 0L,
  dynamicBg: Boolean,
  reducedMotion: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  playbackSpeed: Float,
  sleepMinutes: Int,
  sleepRemainingSeconds: Long = 0L,
  sleepEndOfTrack: Boolean = false,
  sleepFadeOutEnabled: Boolean = true,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onCycleSpeed: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit = {},
  onCycleSleep: () -> Unit,
  onSetSleepMinutes: (Int) -> Unit = {},
  onSetSleepEndOfTrack: () -> Unit = {},
  onCancelSleep: () -> Unit = {},
  onToggleSleepFadeOut: (Boolean) -> Unit = {},
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onClose: () -> Unit,
  onLineClick: (Long) -> Unit,
  onAlignLine: (Long) -> Unit = {},
  onAdjustOffset: (Long) -> Unit = {},
  onResetOffset: () -> Unit = {},
  onRetryLyrics: () -> Unit = {},
  hasLyrics: Boolean = false,
  equalizerState: EqualizerUiState = EqualizerUiState(),
  audioOutputInfo: com.example.playback.AudioOutputRouteInfo = com.example.playback.AudioOutputRouteInfo(),
  connectedAudioDevices: List<com.example.playback.AudioOutputDeviceItem> = emptyList(),
  onToggleEqualizer: (Boolean) -> Unit = {},
  onSelectEqPreset: (EqPreset) -> Unit = {},
  onEqBandLevelChanged: (Int, Int) -> Unit = { _, _ -> },
  onEqBassBoostChanged: (Int) -> Unit = {},
  onEqVirtualizerChanged: (Int) -> Unit = {},
  onResetEq: () -> Unit = {},
  onToggleLoudnessNorm: (Boolean) -> Unit = {},
  onLoudnessTargetGainChanged: (Int) -> Unit = {},
  onToggleAutoBtEq: (Boolean) -> Unit = {},
  onSelectRoutePreset: (com.example.playback.AudioOutputRoute, EqPreset) -> Unit = { _, _ -> },
  queue: List<Song> = emptyList(),
  djAutoMixEnabled: Boolean = false,
  beatfadeSeconds: Int = 4,
  bpmMatchPercent: Int = 92,
  onToggleDjAutoMix: (Boolean) -> Unit = {},
  onOptimizeQueueForDj: () -> Unit = {},
  onJumpToQueueIndex: (Int) -> Unit = {},
  onMoveQueueItem: (Int, Int) -> Unit = { _, _ -> },
  onRemoveQueueItem: (Int) -> Unit = {},
  onClearUpcomingQueue: () -> Unit = {},
  onPlayNextSong: ((Song) -> Unit)? = null,
  onAddToQueueSong: ((Song) -> Unit)? = null,
  onHideSong: () -> Unit = {},
  onBlockArtist: () -> Unit = {},
  onCheckLyrics: ((Song) -> Unit)? = null,
  onDeleteSong: (() -> Unit)? = null,
  onAddToAlbum: ((Song) -> Unit)? = null,
  similarSongsProvider: (Song) -> List<SimilarTrack> = { emptyList() },
  onPlaySimilarSong: (Song) -> Unit = {},
  moodFlowEnabled: Boolean = true,
  moodFlowPick: MoodFlowPick? = null,
  onToggleMoodFlow: () -> Unit = {},
  visualizerEnabled: Boolean = true,
  onToggleVisualizer: (Boolean) -> Unit = {},
  spectrumBars: FloatArray = FloatArray(AudioSpectrumBus.BAR_COUNT),
  initialShowLyrics: Boolean = false,
  openViewRequestTrigger: Int = 0,
  lyricsAnimationStyle: com.example.lyrics.LyricsAnimationStyle = com.example.lyrics.LyricsAnimationStyle.SLIDE_UP,
  developerModeEnabled: Boolean = false,
  onOpenLyricsEditor: (() -> Unit)? = null,
  onEditTrackInfo: ((Song) -> Unit)? = null,
  orbiMood: OrbiMood = OrbiMood.CLASSIC_IDLE,
  orbiTheme: OrbiCompanionTheme = OrbiCompanionTheme.CLASSIC,
  orbiBeatEnergy: Float = 0f,
  onOpenOrbiCompanion: () -> Unit = {},
  widgetCustomizerConfig: com.example.widget.WidgetCustomizerConfig = com.example.widget.WidgetCustomizerConfig.DEFAULT,
  khmerLyricsFont: com.example.ui.theme.KhmerLyricsFont = com.example.ui.theme.KhmerLyricsFont.KANTUMRUY_PRO,
  autoPlayOnHeadphoneConnect: Boolean = false,
  onToggleAutoPlayOnHeadphoneConnect: (Boolean) -> Unit = {},
  floatingMiniLyricsEnabled: Boolean = false,
  onToggleFloatingMiniLyrics: (Boolean) -> Unit = {},
  playerSkinId: String = AurixPlayerSkin.CLASSIC.id,
  onSelectPlayerSkin: (String) -> Unit = {},
  onApplyPlayerTheme: ((AurixPlayerSkin) -> Unit)? = null,
  playerSkinSyncApp: Boolean = true,
  onPlayerSkinSyncAppChanged: (Boolean) -> Unit = {},
  abLoopState: com.example.viewmodel.AbLoopState = com.example.viewmodel.AbLoopState(),
  onSetAbLoopA: () -> Unit = {},
  onSetAbLoopB: () -> Unit = {},
  onToggleAbLoopQuick: () -> Unit = {},
  onNudgeAbLoopA: (Long) -> Unit = {},
  onNudgeAbLoopB: (Long) -> Unit = {},
  onClearAbLoop: () -> Unit = {},
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {},
  currentLanguage: String = "en",
  onSetLanguage: (String) -> Unit = {},
  freeScrollCollapseEnabled: Boolean = true
) {
  BackHandler { onClose() }
  LaunchedEffect(song.id) {
    onCheckLyrics?.invoke(song)
  }

  var activePane by remember {
    mutableStateOf(if (initialShowLyrics) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER)
  }
  LaunchedEffect(openViewRequestTrigger, initialShowLyrics) {
    if (openViewRequestTrigger > 0) {
      activePane = if (initialShowLyrics) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
    }
  }
  var showDetails by remember { mutableStateOf(false) }
  var showShareLyrics by remember { mutableStateOf(false) }
  var showEqualizer by remember { mutableStateOf(false) }
  var showMediaOutput by remember { mutableStateOf(false) }
  var showQueue by remember { mutableStateOf(false) }
  var showSleepSpeed by remember { mutableStateOf(false) }
  var showSkinPicker by remember { mutableStateOf(false) }
  var forceSidewaysMode by rememberSaveable { mutableStateOf(false) }
  var showControlsExtras by rememberSaveable { mutableStateOf(false) }
  var dynamicControlsBlur by rememberSaveable { mutableStateOf(true) }
  val activeSkin = remember(playerSkinId) { AurixPlayerSkin.fromId(playerSkinId) }
  val isStudioFourSkin = activeSkin == AurixPlayerSkin.NOIR_POSTER ||
    activeSkin == AurixPlayerSkin.LIQUID_GLASS ||
    activeSkin == AurixPlayerSkin.CASSETTE ||
    activeSkin == AurixPlayerSkin.SWISS_EDITORIAL

  val (c1, c2) = if (isStudioFourSkin) {
    Color(0xFF141824) to Color(0xFF0A0B10)
  } else {
    rememberArtworkColors(song.artworkUrl, song.title)
  }

  val heartScale by animateFloatAsState(
    targetValue = if (!isStudioFourSkin && song.isFavorite) 1.25f else 1.0f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "np_heart"
  )

  val rootInteraction = remember { MutableInteractionSource() }
  val sheetDensity = LocalDensity.current
  val sheetViewConfig = LocalViewConfiguration.current
  val sheetHaptic = LocalHapticFeedback.current
  val sheetScope = rememberCoroutineScope()
  val sheetDragOffsetY = remember { Animatable(0f) }
  val sheetDismissThresholdPx = with(sheetDensity) { 92.dp.toPx() }
  LaunchedEffect(song.id) {
    sheetDragOffsetY.snapTo(0f)
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .graphicsLayer {
        val dy = sheetDragOffsetY.value
        if (dy > 0.5f) {
          val frac = (dy / sheetDismissThresholdPx).coerceIn(0f, 1.4f)
          translationY = dy
          val s = if (reducedMotion) 1f else (1f - frac.coerceAtMost(1.2f) * 0.055f)
          scaleX = s
          scaleY = s
          alpha = (1f - frac * 0.22f).coerceIn(0.65f, 1f)
          val radiusPx = (28.dp.toPx() * frac.coerceAtMost(1f))
          if (radiusPx > 1f) {
            shape = RoundedCornerShape(radiusPx)
            clip = true
          }
        }
      }
      .background(Color(0xFF0C0F16))
      .pointerInput(freeScrollCollapseEnabled, isStudioFourSkin, reducedMotion) {
        if (!freeScrollCollapseEnabled || isStudioFourSkin) return@pointerInput
        val slopPx = sheetViewConfig.touchSlop.coerceAtLeast(8.dp.toPx())
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val tracker = VelocityTracker()
          tracker.addPosition(down.uptimeMillis, down.position)
          var totalDx = 0f
          var totalDy = 0f
          var activeDrag = false
          var abortedForChild = false

          while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull() ?: break
            if (!change.pressed) break
            if (change.isConsumed && !activeDrag) {
              abortedForChild = true
              break
            }
            tracker.addPosition(change.uptimeMillis, change.position)
            val delta = change.positionChange()
            if (!activeDrag) {
              totalDx += delta.x
              totalDy += delta.y
              if (abs(totalDx) > slopPx && abs(totalDx) > abs(totalDy) * 1.15f) {
                abortedForChild = true
                break
              }
              if (totalDy > slopPx && totalDy > abs(totalDx) * 1.25f) {
                activeDrag = true
                change.consume()
                val nextY = (totalDy - slopPx).coerceAtLeast(0f)
                sheetScope.launch { sheetDragOffsetY.snapTo(nextY) }
              }
            } else {
              change.consume()
              val nextY = (sheetDragOffsetY.value + delta.y).coerceAtLeast(0f)
              sheetScope.launch { sheetDragOffsetY.snapTo(nextY) }
            }
          }

          if (activeDrag && !abortedForChild) {
            val vy = tracker.calculateVelocity().y
            val currentY = sheetDragOffsetY.value
            val shouldClose = currentY >= sheetDismissThresholdPx || (vy > 480f && currentY >= 24.dp.toPx())
            if (shouldClose) {
              sheetHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onClose()
            } else {
              sheetScope.launch {
                sheetDragOffsetY.animateTo(
                  targetValue = 0f,
                  animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 420f)
                )
              }
            }
          }
        }
      }
      .clickable(interactionSource = rootInteraction, indication = null) {}
  ) {
    val maxDetailsSheetHeight = (maxHeight * 0.55f).coerceAtLeast(300.dp)
    val isNaturalLandscape = maxWidth > maxHeight
    val isSidewaysActive = isNaturalLandscape || forceSidewaysMode
    val bgCustom = LocalDynamicBgCustomization.current

    if (isSidewaysActive) {
      SidewaysLandscapeStudioPlayer(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        skin = activeSkin,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onExitSideways = {
          if (forceSidewaysMode) forceSidewaysMode = false else onClose()
        },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (isStudioFourSkin) {
      val mappedStudioSkin = when (activeSkin) {
        AurixPlayerSkin.NOIR_POSTER -> PlayerSkin.NoirPoster
        AurixPlayerSkin.LIQUID_GLASS -> PlayerSkin.LiquidGlass
        AurixPlayerSkin.CASSETTE -> PlayerSkin.Cassette
        AurixPlayerSkin.SWISS_EDITORIAL -> PlayerSkin.SwissEditorial
        else -> PlayerSkin.NoirPoster
      }
      NowPlayingStudioHost(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyricsTab = activePane == NowPlayingMainPane.LYRICS,
        onToggleLyricsTab = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        activeSkin = mappedStudioSkin,
        onSelectSkinId = onSelectPlayerSkin,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        playbackSpeed = playbackSpeed,
        sleepMinutes = sleepMinutes,
        sleepRemainingSeconds = sleepRemainingSeconds,
        sleepEndOfTrack = sleepEndOfTrack,
        beatEnergy = 0f,
        appReducedMotion = reducedMotion,
        currentLanguage = currentLanguage,
        onSetLanguage = onSetLanguage,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onSeekTo = onSeek,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onToggleFavorite = onFavorite,
        onSearchLyrics = onRetryLyrics,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSetSleepMinutes = onSetSleepMinutes,
        onSetSleepEndOfTrack = onSetSleepEndOfTrack,
        onCancelSleep = onCancelSleep,
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onOpenAllSkins = { showSkinPicker = true },
        onClose = onClose,
        equalizerState = equalizerState,
        queue = queue,
        freeScrollCollapseEnabled = freeScrollCollapseEnabled
      )
    } else if (activeSkin == AurixPlayerSkin.POP) {
      PopNeoBrutalistPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        playbackSpeed = playbackSpeed,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onToggleSideways = { forceSidewaysMode = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.IMMERSIVE) {
      FullBleedImmersivePlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onToggleSideways = { forceSidewaysMode = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.ARC) {
      ArcHaloPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onToggleSideways = { forceSidewaysMode = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.VINYL) {
      VinylTurntablePlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        playbackSpeed = playbackSpeed,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onToggleSideways = { forceSidewaysMode = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.EDITORIAL) {
      EditorialMinimalPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        playbackSpeed = playbackSpeed,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onToggleSideways = { forceSidewaysMode = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.RADIAL) {
      RadialArcLyricsPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        playbackSpeed = playbackSpeed,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        khmerLyricsFont = khmerLyricsFont,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.CINEMATIC_BLUE) {
      CinematicBluePlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        playbackSpeed = playbackSpeed,
        repeatEnabled = repeatEnabled,
        reducedMotion = reducedMotion,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onToggleRepeat = onToggleRepeat,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onClose = onClose,
        khmerLyricsFont = khmerLyricsFont,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        coverPrimaryColor = c1,
        coverSecondaryColor = c2,
        beatEnergy = computeOrbiBeatEnergy(spectrumBars, isPlaying, reducedMotion),
        spectrumBars = spectrumBars,
        onOpenQueue = { showQueue = true },
        onOpenShareLyrics = { showShareLyrics = true }
      )
    } else if (activeSkin == AurixPlayerSkin.THEATER_CINEMA) {
      TheaterCinemaPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        showLyrics = activePane == NowPlayingMainPane.LYRICS,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        playbackSpeed = playbackSpeed,
        dynamicBg = dynamicBg,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onToggleLyrics = { show ->
          activePane = if (show) NowPlayingMainPane.LYRICS else NowPlayingMainPane.PLAYER
        },
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerLyricsFont = khmerLyricsFont,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else if (activeSkin == AurixPlayerSkin.REELS_VERTICAL) {
      ReelsVerticalPlayerStage(
        song = song,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        shuffleEnabled = shuffleEnabled,
        repeatEnabled = repeatEnabled,
        playbackSpeed = playbackSpeed,
        c1 = c1,
        c2 = c2,
        reducedMotion = reducedMotion,
        onPlayPause = onPlayPause,
        onNext = onNext,
        onPrevious = onPrevious,
        onToggleShuffle = onToggleShuffle,
        onToggleRepeat = onToggleRepeat,
        onSeek = onSeek,
        onFavorite = onFavorite,
        onLineClick = onLineClick,
        onRetryLyrics = onRetryLyrics,
        onOpenSkinPicker = { showSkinPicker = true },
        onOpenQueue = { showQueue = true },
        onOpenEqualizer = { showEqualizer = true },
        onOpenDetails = { showDetails = true },
        onClose = onClose,
        lyricsAnimationStyle = lyricsAnimationStyle,
        khmerLyricsFont = khmerLyricsFont,
        khmerTranslationState = khmerTranslationState,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onRetryKhmerTranslation = onRetryKhmerTranslation
      )
    } else {
    // Isolated 120Hz GPU backdrop (downsampled 160px art + graphicsLayer-only drift — 0 recompositions of NowPlayingSheet)
    NowPlayingDynamicBackdrop(
      song = song,
      dynamicBg = dynamicBg,
      reducedMotion = reducedMotion,
      c1 = c1,
      c2 = c2,
      blurRadiusDp = bgCustom.blurRadiusDp,
      dimLevel = bgCustom.dimLevel,
      modifier = Modifier.fillMaxSize()
    )

    val activeQueueIdx = remember(queue, song.id) { queue.indexOfFirst { it.id == song.id } }
    val upcomingCount = remember(queue, activeQueueIdx) {
      if (queue.isEmpty()) 0
      else if (activeQueueIdx >= 0) (queue.size - activeQueueIdx - 1).coerceAtLeast(0)
      else queue.size
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Header: Close · [Player | Lyrics | Queue] · Skins & Details
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("np_close_button")
        ) {
          Icon(
            Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(id = R.string.np_close_cd),
            tint = Color.White,
            modifier = Modifier.size(28.dp)
          )
        }

        // Liquid Glass 3-Pane Switch: Player | Lyrics | Queue
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = Color.White.copy(alpha = 0.14f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f))
        ) {
          val queueLabel = if (upcomingCount > 0) {
            "${stringResource(id = R.string.np_queue_button)} $upcomingCount"
          } else {
            stringResource(id = R.string.np_queue_button)
          }
          val tabs = listOf(
            Triple(NowPlayingMainPane.PLAYER, stringResource(id = R.string.np_tab_player), "np_tab_player"),
            Triple(NowPlayingMainPane.LYRICS, stringResource(id = R.string.np_tab_lyrics), "np_tab_lyrics"),
            Triple(NowPlayingMainPane.QUEUE, queueLabel, "np_tab_queue")
          )
          Row(modifier = Modifier.padding(3.dp)) {
            tabs.forEach { (pane, label, tag) ->
              val selected = activePane == pane
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(999.dp))
                  .background(if (selected) Color.White.copy(alpha = 0.26f) else Color.Transparent)
                  .clickable { activePane = pane }
                  .testTag(tag)
                  .padding(horizontal = 12.dp, vertical = 7.dp)
              ) {
                Text(
                  text = label,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.72f),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    lineHeight = 16.sp
                  ),
                  maxLines = 1
                )
              }
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = { showSkinPicker = true },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("np_skin_picker_button")
          ) {
            Icon(
              Icons.Rounded.Palette,
              contentDescription = "Pick Player Skin",
              tint = Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(20.dp)
            )
          }
          IconButton(
            onClick = { showDetails = true },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("np_details_button")
          ) {
            Icon(
              Icons.Rounded.MoreVert,
              contentDescription = stringResource(id = R.string.np_details_cd),
              tint = Color.White
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      val syncedLines = lyricsResult?.synced
      val effectivePositionMs = (currentPositionMs + lyricOffsetMs).coerceAtLeast(0L)
      val isPreviewClip = song.durationSeconds <= 35L &&
        !song.streamUrl.startsWith("file://") &&
        !song.streamUrl.startsWith("content://")
      val activeLyricLine = remember(syncedLines, effectivePositionMs) {
        val firstTs = syncedLines?.firstOrNull()?.timestampMs ?: 0L
        if (syncedLines.isNullOrEmpty() || effectivePositionMs + 150L < firstTs) null
        else syncedLines.lastOrNull { it.timestampMs <= effectivePositionMs + 150L }
      }

      // 3-Pane Switcher (Player | Lyrics | Queue) with smooth crossfade
      AnimatedContent(
        targetState = activePane,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        transitionSpec = {
          if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
          else fadeIn(tween(240)) togetherWith fadeOut(tween(180))
        },
        label = "np_pane"
      ) { pane ->
        when (pane) {
          NowPlayingMainPane.LYRICS -> {
            LyricsView(
              lyricsResult = lyricsResult,
              currentPositionMs = currentPositionMs,
              positionProvider = positionProvider,
              lyricOffsetMs = lyricOffsetMs,
              isPreviewClip = isPreviewClip,
              isPlaying = isPlaying,
              lyricsAnimationStyle = lyricsAnimationStyle,
              accentColor = c1,
              reducedMotion = reducedMotion,
              onLineClick = onLineClick,
              onAlignLine = onAlignLine,
              onAdjustOffset = onAdjustOffset,
              onResetOffset = onResetOffset,
              onRetryLyrics = onRetryLyrics,
              onShareLyrics = { showShareLyrics = true },
              developerModeEnabled = developerModeEnabled,
              onOpenLyricsEditor = onOpenLyricsEditor,
              widgetCustomizerConfig = widgetCustomizerConfig,
              songArtworkUrl = song.artworkUrl,
              khmerLyricsFont = khmerLyricsFont,
              khmerTranslationEnabled = khmerTranslationState.enabled,
              khmerTranslationLoading = khmerTranslationState.isLoading,
              khmerTranslations = khmerTranslationState.translationsByLineIndex,
              showKhmerFirebaseNotice = khmerTranslationState.showFirebaseNotice,
              allLinesAlreadyKhmer = khmerTranslationState.allLinesAlreadyKhmer,
              khmerTranslationFailed = khmerTranslationState.translationFailed,
              onToggleKhmerTranslation = onToggleKhmerTranslation,
              onRetryKhmerTranslation = onRetryKhmerTranslation
            )
          }

          NowPlayingMainPane.QUEUE -> {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.08f))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                .padding(14.dp)
                .testTag("np_inline_queue_pane")
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = stringResource(id = R.string.queue_subtitle, queue.size),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White
                )
                if (upcomingCount > 0) {
                  TextButton(
                    onClick = onClearUpcomingQueue,
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("np_inline_queue_clear_button")
                  ) {
                    Text(
                      text = stringResource(id = R.string.queue_clear_upcoming),
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = c1
                    )
                  }
                }
              }
              Spacer(modifier = Modifier.height(8.dp))
              UpNextQueueContent(
                currentSong = song,
                queue = queue,
                isPlaying = isPlaying,
                reducedMotion = reducedMotion,
                djAutoMixEnabled = djAutoMixEnabled,
                beatfadeSeconds = beatfadeSeconds,
                bpmMatchPercent = bpmMatchPercent,
                listMaxHeight = null,
                isDarkOverride = true,
                onToggleDjAutoMix = onToggleDjAutoMix,
                onOptimizeQueueForDj = onOptimizeQueueForDj,
                onJumpToIndex = onJumpToQueueIndex,
                onMoveItem = onMoveQueueItem,
                onRemoveItem = onRemoveQueueItem,
                modifier = Modifier.weight(1f)
              )
            }
          }

          NowPlayingMainPane.PLAYER -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              val safeDurationMs = durationMs.coerceAtLeast(1L)
              val playbackProgress = (currentPositionMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)

              NowPlayingClassicVinylStage(
                song = song,
                isPlaying = isPlaying,
                progress = playbackProgress,
                playbackSpeed = playbackSpeed,
                c1 = c1,
                c2 = c2,
                reducedMotion = reducedMotion,
                compactMode = activeLyricLine != null,
                onPlayPause = onPlayPause
              )

              Spacer(modifier = Modifier.height(16.dp))

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = com.example.ui.theme.rememberKhmerTitleText(
                        text = song.title,
                        baseFontSize = 22.sp,
                        isBold = true
                      ),
                      style = MaterialTheme.typography.titleLarge.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis,
                      color = Color.White,
                      modifier = Modifier.weight(1f, fill = false)
                    )
                    LyricsTag(
                      visible = hasLyrics,
                      size = LyricsTagSize.Full,
                      darkTheme = true,
                      reducedMotion = reducedMotion,
                      onClick = { activePane = NowPlayingMainPane.LYRICS },
                      modifier = Modifier.padding(start = 8.dp)
                    )
                  }
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = song.artist,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = Color.White.copy(alpha = 0.78f)
                  )
                }
                IconButton(
                  onClick = onFavorite,
                  modifier = Modifier.minimumInteractiveComponentSize().testTag("np_favorite_button")
                ) {
                  Icon(
                    imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (song.isFavorite) HeartRed else Color.White,
                    modifier = Modifier.scale(heartScale)
                  )
                }
              }

              if (song.hasPlayableVideoStream()) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                  onClick = { showSkinPicker = true },
                  shape = CircleShape,
                  color = Color(0xFF0EA5E9).copy(alpha = 0.18f),
                  border = BorderStroke(0.8.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
                  modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Movie,
                      contentDescription = null,
                      tint = Color(0xFF7DD3FC),
                      modifier = Modifier.size(15.dp)
                    )
                    Text(
                      text = "MP4 Video ready · Switch to a Video Theme",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = Color(0xFFE0F2FE)
                    )
                  }
                }
              }

              if (activeLyricLine != null) {
                val activeLineIdx = remember(syncedLines, activeLyricLine) {
                  syncedLines?.indexOfFirst { it.timestampMs == activeLyricLine.timestampMs && it.text == activeLyricLine.text } ?: -1
                }
                val activeKhmerLine = if (khmerTranslationState.enabled && activeLineIdx >= 0) {
                  khmerTranslationState.translationsByLineIndex[activeLineIdx]
                } else {
                  null
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.White.copy(alpha = 0.12f))
                    .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                    .clickable { activePane = NowPlayingMainPane.LYRICS }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Lyrics,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(16.dp)
                  )
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    Text(
                      text = com.example.ui.theme.rememberKhmerLyricsText(
                        text = activeLyricLine.text,
                        khmerLyricsFont = khmerLyricsFont,
                        baseFontSize = 13.sp,
                        isBold = true
                      ),
                      style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                      color = Color.White.copy(alpha = 0.94f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    if (!activeKhmerLine.isNullOrBlank()) {
                      Text(
                        text = com.example.ui.theme.rememberKhmerLyricsText(
                          text = activeKhmerLine,
                          khmerLyricsFont = khmerLyricsFont,
                          baseFontSize = 11.5.sp,
                          isBold = false
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFBAE6FD).copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }

              AnimatedVisibility(
                visible = visualizerEnabled,
                enter = if (reducedMotion) fadeIn(snap()) else expandVertically(tween(220)) + fadeIn(tween(200)),
                exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically(tween(180)) + fadeOut(tween(150))
              ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                  Spacer(modifier = Modifier.height(10.dp))
                  BeatReactiveVisualizerStrip(
                    bars = spectrumBars,
                    isPlaying = isPlaying,
                    reducedMotion = reducedMotion,
                    accentStart = c1,
                    accentEnd = c2,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("np_beat_visualizer")
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Player Controls Dock with Dynamic Album-Art-Color Blurred Glassmorphism + Open/Close Feature Toggle
      val controlsShape = RoundedCornerShape(28.dp)
      val controlsBlurActive = dynamicControlsBlur && dynamicBg
      val controlsBorderBrush = Brush.verticalGradient(
        colors = if (controlsBlurActive) {
          listOf(
            c1.copy(alpha = 0.54f),
            c2.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.14f)
          )
        } else {
          listOf(
            Color.White.copy(alpha = 0.24f),
            Color.White.copy(alpha = 0.10f)
          )
        }
      )

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(controlsShape)
          .border(1.dp, controlsBorderBrush, controlsShape)
          .testTag("np_controls_glass_card")
      ) {
        DynamicArtGlassBackdropLayer(
          song = song,
          artColors = c1 to c2,
          enabled = controlsBlurActive,
          darkTheme = true,
          reducedMotion = reducedMotion,
          blurRadius = 34.dp,
          artAlpha = 0.38f,
          scrimAlpha = if (controlsBlurActive) 0.46f else 0.56f,
          modifier = Modifier.matchParentSize()
        )

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // Seek bar with sleek circular white thumb
          val totalMs = durationMs.coerceAtLeast(song.durationSeconds * 1000L).coerceAtLeast(1L)
          val sliderPos = currentPositionMs.toFloat().coerceIn(0f, totalMs.toFloat())
          val sliderInteraction = remember { MutableInteractionSource() }

          Slider(
            value = sliderPos,
            onValueChange = { onSeek(it.toLong()) },
            valueRange = 0f..totalMs.toFloat(),
            interactionSource = sliderInteraction,
            thumb = {
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(Color.White)
                  .border(1.dp, c1.copy(alpha = 0.45f), CircleShape)
              )
            },
            track = { sliderState ->
              val fraction = ((sliderState.value - sliderState.valueRange.start) /
                (sliderState.valueRange.endInclusive - sliderState.valueRange.start).coerceAtLeast(1f))
                .coerceIn(0f, 1f)
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(5.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.24f))
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                      Brush.horizontalGradient(
                        colors = listOf(Color.White, c1.copy(alpha = 0.85f), Color.White.copy(alpha = 0.92f))
                      )
                    )
                )
              }
            }
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(text = formatTime(currentPositionMs), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
            Text(text = formatTime(totalMs), style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.78f))
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Playback controls
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
          ) {
            IconButton(onClick = onToggleShuffle, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) c1 else Color.White.copy(alpha = 0.70f)
              )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(34.dp), tint = Color.White)
            }
            Surface(
              modifier = Modifier
                .size(66.dp)
                .clip(CircleShape)
                .clickable { onPlayPause() }
                .testTag("np_play_pause_button"),
              shape = CircleShape,
              color = Color.White,
              shadowElevation = 12.dp
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = "Play or Pause",
                  tint = Color(0xFF111111),
                  modifier = Modifier.size(32.dp)
                )
              }
            }
            IconButton(onClick = onNext, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(Icons.Rounded.SkipNext, contentDescription = "Next", modifier = Modifier.size(34.dp), tint = Color.White)
            }
            IconButton(onClick = onToggleRepeat, modifier = Modifier.minimumInteractiveComponentSize()) {
              Icon(
                Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatEnabled) c1 else Color.White.copy(alpha = 0.70f)
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Clean 4-Action Primary Utility Row: Output · EQ · Queue · More
          val isExternalRoute = audioOutputInfo.route != com.example.playback.AudioOutputRoute.SPEAKER
          val outputIcon = when (audioOutputInfo.route) {
            com.example.playback.AudioOutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
            com.example.playback.AudioOutputRoute.HEADPHONES -> Icons.Rounded.Headphones
            com.example.playback.AudioOutputRoute.SPEAKER -> Icons.Rounded.SpeakerGroup
          }
          val outputLabel = when (audioOutputInfo.route) {
            com.example.playback.AudioOutputRoute.BLUETOOTH ->
              audioOutputInfo.deviceName.ifBlank { stringResource(id = R.string.audio_route_bluetooth) }
            com.example.playback.AudioOutputRoute.HEADPHONES ->
              audioOutputInfo.deviceName.ifBlank { stringResource(id = R.string.media_output_wired_headphones) }
            com.example.playback.AudioOutputRoute.SPEAKER ->
              stringResource(id = R.string.audio_route_speaker)
          }
          val eqActive = equalizerState.enabled
          val eqPresetName = presetDisplayName(EqPreset.fromId(equalizerState.presetId))
          val sleepActive = sleepEndOfTrack || sleepRemainingSeconds > 0L || sleepMinutes > 0
          val sleepChipText = when {
            sleepEndOfTrack -> stringResource(id = R.string.np_sleep_end_short)
            sleepRemainingSeconds > 0L -> "${sleepRemainingSeconds / 60}:${String.format("%02d", sleepRemainingSeconds % 60)}"
            sleepMinutes > 0 -> "${sleepMinutes}m"
            else -> stringResource(id = R.string.np_sleep_chip_off)
          }
          val speedActive = abs(playbackSpeed - 1.0f) > 0.01f
          val speedText = formatPlaybackSpeed(playbackSpeed)
          val abActive = abLoopState.songId == song.id && abLoopState.startMs != null
          val abLooping = abLoopState.songId == song.id && abLoopState.isLooping

          if (abActive) {
            val aText = formatAbTimestamp(abLoopState.startMs ?: 0L)
            val bText = abLoopState.endMs?.let { formatAbTimestamp(it) } ?: "--:--"
            Surface(
              onClick = { showSleepSpeed = true },
              shape = CircleShape,
              color = c1.copy(alpha = if (abLooping) 0.24f else 0.14f),
              border = BorderStroke(1.dp, c1.copy(alpha = 0.65f)),
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
                .testTag("np_ab_loop_active_pill")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = c1,
                    modifier = Modifier.size(15.dp)
                  )
                  Text(
                    text = if (abLooping) {
                      stringResource(id = R.string.ab_loop_pill_active, aText, bText)
                    } else {
                      stringResource(id = R.string.ab_loop_pill_point_a, aText)
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                  )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                  if (!abLooping) {
                    Surface(
                      onClick = onSetAbLoopB,
                      shape = CircleShape,
                      color = c1,
                      modifier = Modifier.testTag("np_ab_quick_set_b")
                    ) {
                      Text(
                        text = stringResource(id = R.string.ab_loop_set_b_short),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                      )
                    }
                  }
                  Surface(
                    onClick = onClearAbLoop,
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("np_ab_quick_clear")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(id = R.string.ab_loop_clear),
                      tint = Color.White,
                      modifier = Modifier
                        .padding(4.dp)
                        .size(14.dp)
                    )
                  }
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            DockControlPill(
              icon = outputIcon,
              label = outputLabel,
              active = isExternalRoute,
              accent = c1,
              contentDescription = stringResource(id = R.string.media_output_title),
              testTag = "np_media_output_button",
              modifier = Modifier.weight(1f),
              onClick = { showMediaOutput = true }
            )
            DockControlPill(
              icon = Icons.Rounded.Equalizer,
              label = if (eqActive) eqPresetName else stringResource(id = R.string.eq_button_short),
              active = eqActive,
              accent = c1,
              contentDescription = stringResource(id = R.string.eq_title),
              testTag = "np_equalizer_button",
              modifier = Modifier.weight(1f),
              onClick = { showEqualizer = true }
            )
            DockControlPill(
              icon = Icons.AutoMirrored.Rounded.QueueMusic,
              label = if (upcomingCount > 0) "${stringResource(id = R.string.np_queue_button)} · $upcomingCount" else stringResource(id = R.string.np_queue_button),
              active = activePane == NowPlayingMainPane.QUEUE || upcomingCount > 0,
              accent = c1,
              contentDescription = stringResource(id = R.string.queue_title),
              testTag = "np_queue_button",
              modifier = Modifier.weight(1f),
              onClick = {
                activePane = if (activePane == NowPlayingMainPane.QUEUE) {
                  NowPlayingMainPane.PLAYER
                } else {
                  NowPlayingMainPane.QUEUE
                }
              }
            )
            DockControlPill(
              icon = if (showControlsExtras) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Tune,
              label = if (showControlsExtras) "Less" else "More",
              active = showControlsExtras || sleepActive || speedActive || abActive,
              accent = c1,
              contentDescription = stringResource(
                id = if (showControlsExtras) R.string.np_controls_hide else R.string.np_controls_show
              ),
              testTag = "np_toggle_extras_button",
              modifier = Modifier.weight(0.9f),
              onClick = { showControlsExtras = !showControlsExtras }
            )
          }

          AnimatedVisibility(
            visible = showControlsExtras,
            enter = if (reducedMotion) fadeIn(snap()) else expandVertically(tween(220)) + fadeIn(tween(180)),
            exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically(tween(180)) + fadeOut(tween(140))
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                DockControlPill(
                  icon = Icons.Rounded.Bedtime,
                  label = sleepChipText,
                  active = sleepActive,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.sleep_sheet_title),
                  testTag = "np_sleep_button",
                  modifier = Modifier.weight(1f),
                  onClick = { showSleepSpeed = true }
                )
                DockControlPill(
                  icon = Icons.Rounded.Speed,
                  label = speedText,
                  active = speedActive,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.speed_sheet_title),
                  testTag = "np_speed_button",
                  modifier = Modifier.weight(1f),
                  onClick = { showSleepSpeed = true }
                )
                DockControlPill(
                  icon = Icons.Rounded.Repeat,
                  label = when {
                    abLooping -> "A-B"
                    abActive -> "Set B"
                    else -> "A-B"
                  },
                  active = abActive,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.ab_loop_title),
                  testTag = "np_ab_loop_button",
                  modifier = Modifier.weight(1f),
                  onClick = onToggleAbLoopQuick
                )
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                DockControlPill(
                  icon = Icons.Rounded.GraphicEq,
                  label = "Beats",
                  active = visualizerEnabled,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.np_visualizer_toggle_cd),
                  testTag = "np_toggle_visualizer_button",
                  modifier = Modifier.weight(1f),
                  onClick = { onToggleVisualizer(!visualizerEnabled) }
                )
                DockControlPill(
                  icon = if (controlsBlurActive) Icons.Rounded.BlurOn else Icons.Rounded.BlurOff,
                  label = "Glass",
                  active = controlsBlurActive,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.np_controls_blur_cd),
                  testTag = "np_toggle_controls_blur_button",
                  modifier = Modifier.weight(1f),
                  onClick = { dynamicControlsBlur = !dynamicControlsBlur }
                )
                DockControlPill(
                  icon = Icons.Rounded.ScreenRotation,
                  label = stringResource(id = R.string.np_sideways_label),
                  active = forceSidewaysMode,
                  accent = c1,
                  contentDescription = stringResource(id = R.string.np_sideways_label),
                  testTag = "np_sideways_toggle_button",
                  modifier = Modifier.weight(1f),
                  onClick = { forceSidewaysMode = true }
                )
              }

              // MoodFlow Intelligent Mood Shuffle Pill
              Surface(
                onClick = onToggleMoodFlow,
                shape = CircleShape,
                color = if (moodFlowEnabled) c1.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.09f),
                border = BorderStroke(
                  1.dp,
                  if (moodFlowEnabled) c1.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .defaultMinSize(minHeight = 44.dp)
                  .testTag("np_moodflow_chip")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = stringResource(id = R.string.moodflow_toggle_cd),
                    tint = if (moodFlowEnabled) Color.White else Color.White.copy(alpha = 0.72f),
                    modifier = Modifier.size(16.dp)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = stringResource(
                      id = if (moodFlowEnabled) R.string.moodflow_on_label else R.string.moodflow_off_label
                    ),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (moodFlowEnabled) Color.White else Color.White.copy(alpha = 0.78f)
                  )
                  if (moodFlowEnabled && moodFlowPick != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                      shape = CircleShape,
                      color = Color.White.copy(alpha = 0.20f),
                      modifier = Modifier.testTag("np_moodflow_match_badge")
                    ) {
                      Text(
                        text = stringResource(id = R.string.moodflow_match_badge, moodFlowPick.matchPercent),
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.ExtraBold,
                          fontSize = 10.5.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
    } // end Classic Glass skin branch

    if (showSkinPicker) {
      PlayerSkinPickerBottomSheet(
        currentSkin = activeSkin,
        darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f,
        onSelectSkin = { chosen -> onSelectPlayerSkin(chosen.id) },
        onApplyFullTheme = onApplyPlayerTheme,
        onDismiss = { showSkinPicker = false },
        reducedMotion = reducedMotion,
        previewSong = song,
        initialSyncAppTheme = playerSkinSyncApp,
        onSyncAppThemeChanged = onPlayerSkinSyncAppChanged
      )
    }

    if (showDetails) {
      SongDetailsSheet(
        song = song,
        hasLyrics = hasLyrics,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        maxSheetHeight = maxDetailsSheetHeight,
        similarSongs = remember(song) { similarSongsProvider(song) },
        onSelectSimilarSong = { similar ->
          showDetails = false
          onPlaySimilarSong(similar)
        },
        onDismiss = { showDetails = false },
        onPlay = {
          showDetails = false
          if (!isPlaying) onPlayPause()
        },
        onFavorite = onFavorite,
        onShare = {
          showDetails = false
          showShareLyrics = true
        },
        onHideSong = {
          showDetails = false
          onHideSong()
        },
        onBlockArtist = {
          showDetails = false
          onBlockArtist()
        },
        onAddToAlbum = onAddToAlbum?.let { cb -> { cb(song) } },
        onPlayNext = onPlayNextSong?.let { cb -> { cb(song) } },
        onAddToQueue = onAddToQueueSong?.let { cb -> { cb(song) } },
        onOpenOrbiCompanion = onOpenOrbiCompanion,
        onEditTrackInfo = onEditTrackInfo?.let { cb -> { cb(song) } },
        onEditLyrics = onOpenLyricsEditor,
        isCustomLyrics = lyricsResult?.isCustom == true,
        onDelete = onDeleteSong
      )
    }

    if (showEqualizer) {
      EqualizerSheet(
        state = equalizerState,
        onToggleEnabled = onToggleEqualizer,
        onSelectPreset = onSelectEqPreset,
        onBandLevelChanged = onEqBandLevelChanged,
        onBassBoostChanged = onEqBassBoostChanged,
        onVirtualizerChanged = onEqVirtualizerChanged,
        onReset = onResetEq,
        onToggleLoudnessNorm = onToggleLoudnessNorm,
        onLoudnessTargetGainChanged = onLoudnessTargetGainChanged,
        onToggleAutoBtEq = onToggleAutoBtEq,
        onSelectRoutePreset = onSelectRoutePreset,
        onDismiss = { showEqualizer = false }
      )
    }

    if (showMediaOutput) {
      MediaOutputSheet(
        outputInfo = audioOutputInfo,
        connectedDevices = connectedAudioDevices,
        equalizerState = equalizerState,
        accentColor = c1,
        onToggleAutoRouteEq = onToggleAutoBtEq,
        onSelectRoutePreset = onSelectRoutePreset,
        onOpenEqualizer = { showEqualizer = true },
        onDismiss = { showMediaOutput = false },
        autoPlayOnConnect = autoPlayOnHeadphoneConnect,
        onToggleAutoPlayOnConnect = onToggleAutoPlayOnHeadphoneConnect,
        floatingMiniLyricsEnabled = floatingMiniLyricsEnabled,
        onToggleFloatingMiniLyrics = onToggleFloatingMiniLyrics
      )
    }

    if (showQueue) {
      UpNextQueueSheet(
        currentSong = song,
        queue = queue,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        djAutoMixEnabled = djAutoMixEnabled,
        beatfadeSeconds = beatfadeSeconds,
        bpmMatchPercent = bpmMatchPercent,
        onToggleDjAutoMix = onToggleDjAutoMix,
        onOptimizeQueueForDj = onOptimizeQueueForDj,
        onJumpToIndex = { idx ->
          onJumpToQueueIndex(idx)
        },
        onMoveItem = onMoveQueueItem,
        onRemoveItem = onRemoveQueueItem,
        onClearUpcoming = onClearUpcomingQueue,
        onDismiss = { showQueue = false }
      )
    }

    if (showSleepSpeed) {
      SleepAndSpeedStudioSheet(
        sleepMinutes = sleepMinutes,
        sleepRemainingSeconds = sleepRemainingSeconds,
        sleepEndOfTrack = sleepEndOfTrack,
        sleepFadeOutEnabled = sleepFadeOutEnabled,
        playbackSpeed = playbackSpeed,
        abLoopState = if (abLoopState.songId == song.id) abLoopState else com.example.viewmodel.AbLoopState(),
        onSetSleepMinutes = onSetSleepMinutes,
        onSetSleepEndOfTrack = onSetSleepEndOfTrack,
        onCancelSleep = onCancelSleep,
        onToggleSleepFadeOut = onToggleSleepFadeOut,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSetAbLoopA = onSetAbLoopA,
        onSetAbLoopB = onSetAbLoopB,
        onNudgeAbLoopA = onNudgeAbLoopA,
        onNudgeAbLoopB = onNudgeAbLoopB,
        onClearAbLoop = onClearAbLoop,
        onDismiss = { showSleepSpeed = false }
      )
    }

    if (showShareLyrics) {
      ShareLyricsSheet(
        song = song,
        lyricsResult = lyricsResult,
        currentPositionMs = positionProvider(),
        positionProvider = positionProvider,
        isPlaying = isPlaying,
        lyricsAnimationStyle = lyricsAnimationStyle,
        lyricOffsetMs = lyricOffsetMs,
        reducedMotion = reducedMotion,
        onDismiss = { showShareLyrics = false }
      )
    }
  }
}

@Composable
private fun DockControlPill(
  icon: ImageVector,
  label: String,
  active: Boolean,
  accent: Color,
  contentDescription: String,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(20.dp),
    color = if (active) accent.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.06f),
    border = BorderStroke(
      1.dp,
      if (active) accent.copy(alpha = 0.78f) else Color.White.copy(alpha = 0.10f)
    ),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (active) Color.White else Color.White.copy(alpha = 0.78f),
        modifier = Modifier.size(15.dp)
      )
      Spacer(modifier = Modifier.width(4.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
          fontSize = 11.5.sp,
          fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
          lineHeight = 14.sp
        ),
        color = if (active) Color.White else Color.White.copy(alpha = 0.84f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleepAndSpeedStudioSheet(
  sleepMinutes: Int,
  sleepRemainingSeconds: Long,
  sleepEndOfTrack: Boolean,
  sleepFadeOutEnabled: Boolean,
  playbackSpeed: Float,
  abLoopState: com.example.viewmodel.AbLoopState = com.example.viewmodel.AbLoopState(),
  onSetSleepMinutes: (Int) -> Unit,
  onSetSleepEndOfTrack: () -> Unit,
  onCancelSleep: () -> Unit,
  onToggleSleepFadeOut: (Boolean) -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSetAbLoopA: () -> Unit = {},
  onSetAbLoopB: () -> Unit = {},
  onNudgeAbLoopA: (Long) -> Unit = {},
  onNudgeAbLoopB: (Long) -> Unit = {},
  onClearAbLoop: () -> Unit = {},
  onDismiss: () -> Unit
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val bgColor = MaterialTheme.colorScheme.background
  val isDark = surfaceColor.luminance() < 0.5f
  val isAmoled = isDark && bgColor == Color.Black
  val accent = MaterialTheme.colorScheme.primary

  val sheetFill = when {
    isAmoled -> Color(0xFF0A0E17).copy(alpha = 0.96f)
    isDark -> surfaceColor.copy(alpha = 0.94f)
    else -> surfaceColor.copy(alpha = 0.97f)
  }
  val topBorderBrush = Brush.verticalGradient(
    colors = if (isDark) {
      listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.04f))
    } else {
      listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.06f))
    }
  )
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    scrimColor = Color.Black.copy(alpha = 0.54f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .clip(sheetShape)
        .background(sheetFill)
        .background(
          Brush.radialGradient(
            colors = listOf(
              accent.copy(alpha = if (isDark) 0.16f else 0.09f),
              Color.Transparent
            ),
            center = Offset(240f, 100f),
            radius = 650f
          )
        )
        .border(1.dp, topBorderBrush, sheetShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 10.dp, bottom = 20.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(bottom = 14.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.sleep_sheet_title),
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
              ),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = stringResource(id = R.string.sleep_sheet_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            if (sleepEndOfTrack || sleepRemainingSeconds > 0L) {
              Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.18f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
              ) {
                val badgeText = if (sleepEndOfTrack) {
                  stringResource(id = R.string.sleep_end_of_track)
                } else {
                  "${sleepRemainingSeconds / 60}:${String.format("%02d", sleepRemainingSeconds % 60)}"
                }
                Text(
                  text = badgeText,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = accent,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("sleep_speed_close_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.cd_close_sheet),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        val sleepOptions = listOf(
          0 to stringResource(id = R.string.sleep_off),
          15 to stringResource(id = R.string.sleep_minutes_option, 15),
          30 to stringResource(id = R.string.sleep_minutes_option, 30),
          45 to stringResource(id = R.string.sleep_minutes_option, 45),
          60 to stringResource(id = R.string.sleep_minutes_option, 60),
          -1 to stringResource(id = R.string.sleep_end_of_track)
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          sleepOptions.chunked(3).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowItems.forEach { (code, label) ->
                val selected = when (code) {
                  0 -> !sleepEndOfTrack && sleepMinutes == 0 && sleepRemainingSeconds == 0L
                  -1 -> sleepEndOfTrack
                  else -> !sleepEndOfTrack && sleepMinutes == code
                }
                StudioOptionChip(
                  label = label,
                  selected = selected,
                  accent = accent,
                  isDark = isDark,
                  testTag = "sleep_option_$code",
                  modifier = Modifier.weight(1f),
                  onClick = {
                    when (code) {
                      0 -> onCancelSleep()
                      -1 -> onSetSleepEndOfTrack()
                      else -> onSetSleepMinutes(code)
                    }
                  }
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Smooth 15-second ease-out volume fade-out toggle
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.09f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onToggleSleepFadeOut(!sleepFadeOutEnabled) }
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = stringResource(id = R.string.sleep_timer_fade_out),
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Switch(
              checked = sleepFadeOutEnabled,
              onCheckedChange = onToggleSleepFadeOut,
              modifier = Modifier.testTag("sleep_fade_out_switch")
            )
          }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = stringResource(id = R.string.speed_sheet_title),
            style = MaterialTheme.typography.titleSmall.copy(
              fontSize = 15.sp,
              fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = formatPlaybackSpeed(playbackSpeed),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = accent
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        val speeds = listOf(0.75f, 0.9f, 1.0f, 1.15f, 1.25f, 1.5f)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          speeds.chunked(3).forEach { rowItems ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              rowItems.forEach { speed ->
                val selected = abs(playbackSpeed - speed) < 0.02f
                StudioOptionChip(
                  label = formatPlaybackSpeed(speed),
                  selected = selected,
                  accent = accent,
                  isDark = isDark,
                  testTag = "speed_option_$speed",
                  modifier = Modifier.weight(1f),
                  onClick = { onSetPlaybackSpeed(speed) }
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // ==================== A-B Loop & Vocal Practice Section ====================
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.ab_loop_title),
              style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
              ),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = stringResource(id = R.string.ab_loop_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          if (abLoopState.startMs != null) {
            Surface(
              shape = CircleShape,
              color = accent.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
            ) {
              val aStr = formatAbTimestamp(abLoopState.startMs)
              val bStr = abLoopState.endMs?.let { formatAbTimestamp(it) } ?: "--:--"
              Text(
                text = "$aStr ⇄ $bStr",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          StudioOptionChip(
            label = if (abLoopState.startMs != null) {
              "A • ${formatAbTimestamp(abLoopState.startMs)}"
            } else {
              stringResource(id = R.string.ab_loop_set_a)
            },
            selected = abLoopState.startMs != null,
            accent = accent,
            isDark = isDark,
            testTag = "ab_loop_set_a_button",
            modifier = Modifier.weight(1f),
            onClick = onSetAbLoopA
          )
          StudioOptionChip(
            label = if (abLoopState.endMs != null) {
              "B • ${formatAbTimestamp(abLoopState.endMs)}"
            } else {
              stringResource(id = R.string.ab_loop_set_b)
            },
            selected = abLoopState.isLooping,
            accent = accent,
            isDark = isDark,
            testTag = "ab_loop_set_b_button",
            modifier = Modifier.weight(1f),
            onClick = onSetAbLoopB
          )
          StudioOptionChip(
            label = stringResource(id = R.string.ab_loop_clear),
            selected = false,
            accent = Color(0xFFFB7185),
            isDark = isDark,
            testTag = "ab_loop_clear_button",
            modifier = Modifier.weight(0.75f),
            onClick = onClearAbLoop
          )
        }

        if (abLoopState.startMs != null) {
          Spacer(modifier = Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            StudioOptionChip(
              label = "A -0.5s",
              selected = false,
              accent = accent,
              isDark = isDark,
              testTag = "ab_loop_nudge_a_minus",
              modifier = Modifier.weight(1f),
              onClick = { onNudgeAbLoopA(-500L) }
            )
            StudioOptionChip(
              label = "A +0.5s",
              selected = false,
              accent = accent,
              isDark = isDark,
              testTag = "ab_loop_nudge_a_plus",
              modifier = Modifier.weight(1f),
              onClick = { onNudgeAbLoopA(500L) }
            )
            if (abLoopState.endMs != null) {
              StudioOptionChip(
                label = "B -0.5s",
                selected = false,
                accent = accent,
                isDark = isDark,
                testTag = "ab_loop_nudge_b_minus",
                modifier = Modifier.weight(1f),
                onClick = { onNudgeAbLoopB(-500L) }
              )
              StudioOptionChip(
                label = "B +0.5s",
                selected = false,
                accent = accent,
                isDark = isDark,
                testTag = "ab_loop_nudge_b_plus",
                modifier = Modifier.weight(1f),
                onClick = { onNudgeAbLoopB(500L) }
              )
            }
          }
        }
      }
    }
  }
}

private fun formatAbTimestamp(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format("%d:%02d", mins, secs)
}

@Composable
private fun StudioOptionChip(
  label: String,
  selected: Boolean,
  accent: Color,
  isDark: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = when {
      selected -> accent.copy(alpha = if (isDark) 0.24f else 0.14f)
      isDark -> Color.White.copy(alpha = 0.06f)
      else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
    },
    border = BorderStroke(
      1.dp,
      if (selected) accent.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    ),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .testTag(testTag)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.bodySmall.copy(
          fontSize = 13.sp,
          fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        ),
        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

private fun formatPlaybackSpeed(speed: Float): String {
  return when {
    abs(speed - 1.0f) < 0.02f -> "1x"
    abs(speed - 0.75f) < 0.02f -> "0.75x"
    abs(speed - 0.9f) < 0.02f -> "0.9x"
    abs(speed - 1.15f) < 0.02f -> "1.15x"
    abs(speed - 1.25f) < 0.02f -> "1.25x"
    abs(speed - 1.5f) < 0.02f -> "1.5x"
    else -> String.format("%.2fx", speed)
  }
}

fun formatTime(ms: Long): String {
  val totalSec = (ms / 1000).coerceAtLeast(0)
  val min = totalSec / 60
  val sec = totalSec % 60
  return "$min:${String.format("%02d", sec)}"
}

@Composable
private fun BeatReactiveVisualizerStrip(
  bars: FloatArray,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  accentStart: Color,
  accentEnd: Color,
  modifier: Modifier = Modifier
) {
  val barCount = AudioSpectrumBus.BAR_COUNT
  val animatedLevels = List(barCount) { idx ->
    val target = if (!isPlaying) {
      0.14f
    } else if (reducedMotion) {
      0.16f + (bars.getOrElse(idx) { 0f }.coerceIn(0f, 1f) * 0.48f)
    } else {
      bars.getOrElse(idx) { 0f }.coerceIn(0.10f, 1f)
    }
    animateFloatAsState(
      targetValue = target,
      animationSpec = if (reducedMotion) snap() else tween(durationMillis = 75, easing = FastOutSlowInEasing),
      label = "viz_bar_$idx"
    ).value
  }

  Box(
    modifier = modifier
      .height(34.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Color.White.copy(alpha = 0.08f))
      .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(14.dp))
      .padding(horizontal = 12.dp, vertical = 6.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val count = animatedLevels.size
      if (count <= 0) return@Canvas
      val totalWidth = size.width
      val totalHeight = size.height
      val gap = 4.dp.toPx()
      val barWidth = ((totalWidth - gap * (count - 1)) / count).coerceAtLeast(2.dp.toPx())
      val corner = CornerRadius(barWidth / 2f, barWidth / 2f)
      val barBrush = Brush.horizontalGradient(
        colors = listOf(
          accentStart.copy(alpha = 0.95f),
          Color.White.copy(alpha = 0.92f),
          accentEnd.copy(alpha = 0.95f)
        )
      )

      for (i in 0 until count) {
        val level = animatedLevels[i].coerceIn(0.10f, 1f)
        val barHeight = (totalHeight * level).coerceAtLeast(3.dp.toPx())
        val left = i * (barWidth + gap)
        val top = (totalHeight - barHeight) / 2f
        drawRoundRect(
          brush = barBrush,
          topLeft = Offset(left, top),
          size = Size(barWidth, barHeight),
          cornerRadius = corner,
          alpha = if (isPlaying) 0.92f else 0.42f
        )
      }
    }
  }
}

/**
 * Isolated 120Hz dynamic artwork backdrop for NowPlayingSheet.
 * Keeps infinite drift & fade animations strictly inside graphicsLayer on a downsampled 160px
 * blurred texture so the 1,400-line NowPlayingSheet never recomposes or relayouts during transitions.
 */
@Composable
private fun NowPlayingDynamicBackdrop(
  song: Song,
  dynamicBg: Boolean,
  reducedMotion: Boolean,
  c1: Color,
  c2: Color,
  blurRadiusDp: Float,
  dimLevel: Float,
  modifier: Modifier = Modifier
) {
  val bgAlphaState = animateFloatAsState(
    targetValue = if (dynamicBg) 1.0f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(420),
    label = "np_bg_alpha"
  )
  if (!dynamicBg && bgAlphaState.value <= 0.01f) return

  val npBlurDp = (blurRadiusDp.coerceIn(0f, 100f) * 0.36f).coerceIn(0f, 36f).dp
  val npDimEffective = dimLevel.coerceIn(0f, 0.90f).coerceAtLeast(0.22f)
  val npDimRatio = (npDimEffective / com.example.data.PreferencesManager.DEFAULT_DYNAMIC_BG_DIM)
    .coerceIn(0.45f, 2.25f)

  val context = LocalContext.current
  val bgModel = resolveArtworkModel(song.artworkUrl, song.source)
  val backdropReq = remember(context, bgModel) {
    bgModel?.let {
      ImageRequest.Builder(context)
        .data(it)
        .size(160)
        .crossfade(true)
        .build()
    }
  }

  val infiniteTransition = if (reducedMotion) null else rememberInfiniteTransition(label = "np_backdrop_drift")
  val backdropScaleState = infiniteTransition?.animateFloat(
    initialValue = 1.28f,
    targetValue = 1.42f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 6800, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "np_drift_scale"
  )
  val backdropShiftXState = infiniteTransition?.animateFloat(
    initialValue = -14f,
    targetValue = 14f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 8200, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "np_drift_x"
  )

  val topGlowBrush = remember(c1, c2) {
    Brush.radialGradient(
      colors = listOf(
        c1.copy(alpha = 0.62f),
        c2.copy(alpha = 0.34f),
        Color.Transparent
      ),
      center = Offset(320f, 380f),
      radius = 1250f
    )
  }
  val bottomGlowBrush = remember(c2) {
    Brush.radialGradient(
      colors = listOf(
        c2.copy(alpha = 0.44f),
        Color.Transparent
      ),
      center = Offset(780f, 1550f),
      radius = 1000f
    )
  }
  val scrimBrush = remember(npDimRatio) {
    Brush.verticalGradient(
      colors = listOf(
        Color(0xFF090C14).copy(alpha = (0.32f * npDimRatio).coerceIn(0.06f, 0.86f)),
        Color(0xFF090C14).copy(alpha = (0.42f * npDimRatio).coerceIn(0.08f, 0.90f)),
        Color(0xFF080A11).copy(alpha = (0.72f * npDimRatio).coerceIn(0.16f, 0.96f))
      )
    )
  }

  Box(
    modifier = modifier.graphicsLayer {
      alpha = bgAlphaState.value
    }
  ) {
    if (backdropReq != null) {
      AsyncImage(
        model = backdropReq,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            val s = backdropScaleState?.value ?: 1.32f
            scaleX = s
            scaleY = s
            translationX = (backdropShiftXState?.value ?: 0f) * density
          }
          .then(if (npBlurDp > 0.dp) Modifier.blur(npBlurDp) else Modifier)
      )
    }
    Box(modifier = Modifier.fillMaxSize().background(topGlowBrush))
    Box(modifier = Modifier.fillMaxSize().background(bottomGlowBrush))
    Box(modifier = Modifier.fillMaxSize().background(scrimBrush))
  }
}

