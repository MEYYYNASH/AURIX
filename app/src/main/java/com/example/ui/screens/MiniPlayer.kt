package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Song
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.theme.HeartRed
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val MINI_PLAYER_SLIDE_UP_DAMPING = 0.84f
internal const val MINI_PLAYER_SLIDE_UP_STIFFNESS = 420f
internal const val MINI_PLAYER_EXPAND_SCALE_DOWN = 0.92f
internal const val MINI_PLAYER_PRESS_SCALE = 0.972f
internal const val MINI_PLAYER_EXPAND_ALPHA = 0.40f
internal const val MINI_PLAYER_EXPAND_LIFT_DP = -10f
internal const val MINI_PLAYER_HIGH_REFRESH_OPTIMIZED = true

@Composable
fun MiniPlayer(
  song: Song?,
  isPlaying: Boolean,
  currentPositionMs: Long = 0L,
  positionFlow: StateFlow<Long>? = null,
  durationMs: Long,
  darkTheme: Boolean,
  reducedMotion: Boolean = false,
  isExpandingToFullPlayer: Boolean = false,
  hasLyrics: Boolean = false,
  audioOutputInfo: com.example.playback.AudioOutputRouteInfo = com.example.playback.AudioOutputRouteInfo(),
  onCheckLyrics: ((Song) -> Unit)? = null,
  onPlayPauseClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onSwipeNext: () -> Unit = {},
  onSwipePrevious: () -> Unit = {},
  onClick: () -> Unit
) {
  if (song == null) return

  LaunchedEffect(song.id) {
    onCheckLyrics?.invoke(song)
  }

  val (artC1, artC2) = rememberArtworkColors(song.artworkUrl, song.title)
  val animatedArtC1 by animateColorAsState(
    targetValue = artC1,
    animationSpec = if (reducedMotion) snap() else tween(360, easing = FastOutSlowInEasing),
    label = "mini_art_c1"
  )
  val animatedArtC2 by animateColorAsState(
    targetValue = artC2,
    animationSpec = if (reducedMotion) snap() else tween(360, easing = FastOutSlowInEasing),
    label = "mini_art_c2"
  )

  val accentColor = MaterialTheme.colorScheme.primary
  val hazeState = LocalAurixHazeState.current
  val supportsHazeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null

  // Unified frosted glass material matching AurixCleanDock (30% glass translucency + subtle album tint)
  val baseGlassColor = if (darkTheme) Color(0xFF141824) else Color(0xFFFFFFFF)
  val glassTintColor = baseGlassColor.copy(alpha = if (supportsHazeBlur) 0.34f else 0.72f)
  val primaryTextColor = if (darkTheme) Color.White else Color(0xFF0F172A)
  val secondaryTextColor = if (darkTheme) Color.White.copy(alpha = 0.72f) else Color(0xFF334155)
  val buttonBgColor = if (darkTheme) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.primary
  val buttonIconColor = if (darkTheme) Color(0xFF0F172A) else MaterialTheme.colorScheme.onPrimary

  val totalMs = durationMs.coerceAtLeast(song.durationSeconds * 1000L).coerceAtLeast(1L)

  // All container motion states stay in graphicsLayer for 120Hz zero-layout-pass smoothness.
  val heartScaleState = animateFloatAsState(
    targetValue = if (song.isFavorite) 1.2f else 1.0f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "mini_heart"
  )

  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val dragOffsetX = remember { Animatable(0f) }
  val swipeThresholdPx = with(density) { 72.dp.toPx() }
  val haptic = LocalHapticFeedback.current
  var thresholdCrossed by remember { mutableStateOf(false) }

  // Tracks directional intent for smooth slide + fade track transitions:
  // +1 = next track (slide left), -1 = previous track (slide right), 0 = vertical slide-up + fade
  var pendingSwipeDirection by remember { mutableIntStateOf(0) }
  var activeTransitionDirection by remember { mutableIntStateOf(0) }
  var lastTrackId by remember { mutableStateOf(song.id) }
  if (song.id != lastTrackId) {
    activeTransitionDirection = pendingSwipeDirection
    pendingSwipeDirection = 0
    lastTrackId = song.id
  }

  // Tactile press-in + smooth slight scale-down continuity when expanding into the full-screen player
  val cardInteractionSource = remember { MutableInteractionSource() }
  val isCardPressed by cardInteractionSource.collectIsPressedAsState()
  val expandLiftPx = with(density) { MINI_PLAYER_EXPAND_LIFT_DP.dp.toPx() }
  val transitionSpringSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Float>() else spring(
      dampingRatio = MINI_PLAYER_SLIDE_UP_DAMPING,
      stiffness = 440f
    )
  }
  val containerScaleState = animateFloatAsState(
    targetValue = when {
      isExpandingToFullPlayer -> MINI_PLAYER_EXPAND_SCALE_DOWN
      isCardPressed && !reducedMotion -> MINI_PLAYER_PRESS_SCALE
      else -> 1f
    },
    animationSpec = transitionSpringSpec,
    label = "mini_player_expand_scale"
  )
  val containerAlphaState = animateFloatAsState(
    targetValue = if (isExpandingToFullPlayer) MINI_PLAYER_EXPAND_ALPHA else 1f,
    animationSpec = transitionSpringSpec,
    label = "mini_player_expand_alpha"
  )
  val containerLiftYState = animateFloatAsState(
    targetValue = if (isExpandingToFullPlayer && !reducedMotion) expandLiftPx else 0f,
    animationSpec = transitionSpringSpec,
    label = "mini_player_expand_lift"
  )

  val hazeStyle = remember(baseGlassColor, glassTintColor) {
    HazeStyle(
      backgroundColor = baseGlassColor.copy(alpha = 0.34f),
      tint = HazeTint(glassTintColor),
      blurRadius = 26.dp,
      noiseFactor = 0f
    )
  }

  val auraBrush = remember(animatedArtC1, animatedArtC2, darkTheme) {
    Brush.horizontalGradient(
      colors = listOf(
        animatedArtC1.copy(alpha = if (darkTheme) 0.18f else 0.10f),
        animatedArtC2.copy(alpha = if (darkTheme) 0.10f else 0.06f),
        Color.Transparent
      )
    )
  }

  val borderBrush = remember(darkTheme) {
    if (darkTheme) {
      Brush.verticalGradient(
        listOf(
          Color.White.copy(alpha = 0.26f),
          Color.White.copy(alpha = 0.08f)
        )
      )
    } else {
      Brush.verticalGradient(
        listOf(
          Color.White.copy(alpha = 0.78f),
          Color.Black.copy(alpha = 0.12f)
        )
      )
    }
  }

  Box(
    modifier = Modifier
      .padding(horizontal = 22.dp)
      .widthIn(max = 390.dp)
      .fillMaxWidth()
      .height(64.dp)
      .graphicsLayer {
        val s = containerScaleState.value
        scaleX = s
        scaleY = s
        alpha = containerAlphaState.value
        translationY = containerLiftYState.value
        transformOrigin = TransformOrigin(0.5f, 0.5f)
      },
    contentAlignment = Alignment.Center
  ) {
    // Directional swipe-to-skip cues (pure graphicsLayer — never recomposes MiniPlayer while dragging)
    MiniPlayerSwipeCues(
      dragOffsetXProvider = { dragOffsetX.value },
      swipeThresholdPx = swipeThresholdPx,
      accentColor = accentColor,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
    )

    // Unified 30%-family Frosted Glass Capsule matching AurixCleanDock
    Box(
      modifier = Modifier
        .matchParentSize()
        .graphicsLayer {
          translationX = dragOffsetX.value
        }
        .shadow(
          elevation = if (darkTheme) 16.dp else 10.dp,
          shape = CircleShape,
          ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.36f else 0.12f),
          spotColor = Color.Black.copy(alpha = if (darkTheme) 0.44f else 0.16f)
        )
        .clip(CircleShape)
        .then(
          if (supportsHazeBlur) {
            Modifier.hazeChild(state = hazeState!!, style = hazeStyle)
          } else {
            Modifier.background(glassTintColor)
          }
        )
        .background(auraBrush)
        .border(width = 1.dp, brush = borderBrush, shape = CircleShape)
        .pointerInput(song.id, reducedMotion) {
          detectHorizontalDragGestures(
            onDragStart = { thresholdCrossed = false },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              val nextOffset = (dragOffsetX.value + dragAmount).coerceIn(-swipeThresholdPx * 1.35f, swipeThresholdPx * 1.35f)
              scope.launch { dragOffsetX.snapTo(nextOffset) }
              val crossed = abs(nextOffset) >= swipeThresholdPx
              if (crossed && !thresholdCrossed) {
                thresholdCrossed = true
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              } else if (!crossed) {
                thresholdCrossed = false
              }
            },
            onDragEnd = {
              val releasedOffset = dragOffsetX.value
              scope.launch {
                dragOffsetX.animateTo(
                  targetValue = 0f,
                  animationSpec = if (reducedMotion) snap() else spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                  )
                )
              }
              if (releasedOffset <= -swipeThresholdPx) {
                pendingSwipeDirection = 1
                onSwipeNext()
              } else if (releasedOffset >= swipeThresholdPx) {
                pendingSwipeDirection = -1
                onSwipePrevious()
              }
            },
            onDragCancel = {
              scope.launch {
                dragOffsetX.animateTo(
                  targetValue = 0f,
                  animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                )
              }
            }
          )
        }
        .clickable(
          interactionSource = cardInteractionSource,
          indication = ripple(bounded = true),
          onClick = onClick
        )
        .testTag("mini_player_card")
    ) {
      // Foreground Row Content
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Smooth Slide + Fade Enter/Exit Track Transition (clipped cleanly inside the left slot)
        AnimatedContent(
          targetState = song,
          contentKey = { it.id },
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              val enterFade = fadeIn(tween(220, easing = FastOutSlowInEasing))
              val exitFade = fadeOut(tween(150, easing = FastOutSlowInEasing))
              when {
                activeTransitionDirection > 0 -> {
                  // Next track: slide in from right, slide out to left
                  (slideInHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                  ) { width -> (width * 0.28f).toInt() } + enterFade)
                    .togetherWith(
                      slideOutHorizontally(
                        animationSpec = tween(200, easing = FastOutSlowInEasing)
                      ) { width -> -(width * 0.24f).toInt() } + exitFade
                    )
                }
                activeTransitionDirection < 0 -> {
                  // Previous track: slide in from left, slide out to right
                  (slideInHorizontally(
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                  ) { width -> -(width * 0.28f).toInt() } + enterFade)
                    .togetherWith(
                      slideOutHorizontally(
                        animationSpec = tween(200, easing = FastOutSlowInEasing)
                      ) { width -> (width * 0.24f).toInt() } + exitFade
                    )
                }
                else -> {
                  // Direct track pick / auto-advance: smooth vertical slide & fade enter/exit
                  (slideInVertically(
                    animationSpec = tween(250, easing = FastOutSlowInEasing)
                  ) { height -> (height * 0.45f).toInt() } + enterFade)
                    .togetherWith(
                      slideOutVertically(
                        animationSpec = tween(190, easing = FastOutSlowInEasing)
                      ) { height -> -(height * 0.40f).toInt() } + exitFade
                    )
                }
              }
            }
          },
          label = "mini_player_track_transition",
          modifier = Modifier
            .weight(1f)
            .clipToBounds()
        ) { animatedSong ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = if (darkTheme) 0.28f else 0.85f), CircleShape)
            ) {
              SongArtwork(
                song = animatedSong,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 23.dp,
                iconSize = 20.dp
              )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                if (isPlaying) {
                  EqualizerBars(
                    isPlaying = true,
                    color = accentColor,
                    reducedMotion = reducedMotion,
                    barWidth = 2.5.dp,
                    maxHeight = 11.dp
                  )
                }
                Text(
                  text = com.example.ui.theme.rememberKhmerTitleText(
                    text = animatedSong.title,
                    baseFontSize = 14.sp,
                    isBold = true
                  ),
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  color = primaryTextColor,
                  modifier = Modifier.weight(1f, fill = false)
                )
                LyricsTag(
                  visible = hasLyrics && animatedSong.id == song.id,
                  size = LyricsTagSize.Mini,
                  darkTheme = darkTheme,
                  reducedMotion = reducedMotion,
                  modifier = Modifier.padding(start = 2.dp)
                )
              }
              val routeSubtitle = when (audioOutputInfo.route) {
                com.example.playback.AudioOutputRoute.BLUETOOTH -> {
                  val btName = audioOutputInfo.deviceName.ifBlank { "Bluetooth" }
                  "${animatedSong.artist} · $btName"
                }
                com.example.playback.AudioOutputRoute.HEADPHONES -> {
                  val hpName = audioOutputInfo.deviceName.ifBlank { "Wired" }
                  "${animatedSong.artist} · $hpName"
                }
                com.example.playback.AudioOutputRoute.SPEAKER -> animatedSong.artist
              }
              Text(
                text = routeSubtitle,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (audioOutputInfo.route != com.example.playback.AudioOutputRoute.SPEAKER) accentColor else secondaryTextColor
              )
            }
          }
        }

        IconButton(
          onClick = onFavoriteClick,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("mini_favorite_button")
        ) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else primaryTextColor.copy(alpha = 0.80f),
            modifier = Modifier
              .size(20.dp)
              .graphicsLayer {
                val hs = heartScaleState.value
                scaleX = hs
                scaleY = hs
              }
          )
        }

        // Circular Play/Pause Button surrounded by isolated live progress ring
        Box(
          modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .clickable { onPlayPauseClick() }
            .testTag("mini_play_pause_button"),
          contentAlignment = Alignment.Center
        ) {
          MiniPlayerProgressRing(
            positionFlow = positionFlow,
            fallbackPositionMs = currentPositionMs,
            totalMs = totalMs,
            trackColor = primaryTextColor.copy(alpha = 0.16f),
            accentColor = accentColor,
            modifier = Modifier
              .matchParentSize()
              .padding(1.5.dp)
          )
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .background(buttonBgColor),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = "Play or Pause",
              tint = buttonIconColor,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MiniPlayerSwipeCues(
  dragOffsetXProvider: () -> Float,
  swipeThresholdPx: Float,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Icon(
      imageVector = Icons.Rounded.SkipPrevious,
      contentDescription = null,
      tint = accentColor,
      modifier = Modifier
        .size(24.dp)
        .graphicsLayer {
          val frac = (dragOffsetXProvider() / swipeThresholdPx).coerceIn(0f, 1f)
          alpha = if (frac > 0.04f) frac else 0f
          val s = 0.85f + 0.25f * frac
          scaleX = s
          scaleY = s
        }
    )
    Icon(
      imageVector = Icons.Rounded.SkipNext,
      contentDescription = null,
      tint = accentColor,
      modifier = Modifier
        .size(24.dp)
        .graphicsLayer {
          val frac = (-dragOffsetXProvider() / swipeThresholdPx).coerceIn(0f, 1f)
          alpha = if (frac > 0.04f) frac else 0f
          val s = 0.85f + 0.25f * frac
          scaleX = s
          scaleY = s
        }
    )
  }
}

@Composable
private fun MiniPlayerProgressRing(
  positionFlow: StateFlow<Long>?,
  fallbackPositionMs: Long,
  totalMs: Long,
  trackColor: Color,
  accentColor: Color,
  modifier: Modifier = Modifier
) {
  val livePositionState = positionFlow?.collectAsStateWithLifecycle()
  Canvas(modifier = modifier) {
    val posMs = livePositionState?.value ?: fallbackPositionMs
    val progress = (posMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
    val strokePx = 2.5.dp.toPx()
    drawArc(
      color = trackColor,
      startAngle = 0f,
      sweepAngle = 360f,
      useCenter = false,
      style = Stroke(width = strokePx)
    )
    if (progress > 0.005f) {
      drawArc(
        color = accentColor,
        startAngle = -90f,
        sweepAngle = 360f * progress,
        useCenter = false,
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
      )
    }
  }
}
