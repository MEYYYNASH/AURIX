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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowUp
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Song
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.theme.HeartRed
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot

internal const val MINI_PLAYER_SLIDE_UP_DAMPING = 0.84f
internal const val MINI_PLAYER_SLIDE_UP_STIFFNESS = 420f
internal const val MINI_PLAYER_EXPAND_SCALE_DOWN = 0.92f
internal const val MINI_PLAYER_PRESS_SCALE = 0.972f
internal const val MINI_PLAYER_EXPAND_ALPHA = 0.40f
internal const val MINI_PLAYER_EXPAND_LIFT_DP = -14f
internal const val MINI_PLAYER_HIGH_REFRESH_OPTIMIZED = true

internal fun applyMiniPlayerElasticResistance(
  rawDeltaPx: Float,
  thresholdPx: Float,
  maxTravelPx: Float
): Float {
  val absRaw = abs(rawDeltaPx)
  if (absRaw <= thresholdPx) return rawDeltaPx
  val extra = absRaw - thresholdPx
  val cap = (maxTravelPx - thresholdPx).coerceAtLeast(1f)
  val dampedExtra = cap * (extra / (extra + cap * 1.35f))
  return (if (rawDeltaPx < 0f) -1f else 1f) * (thresholdPx + dampedExtra)
}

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
  blurDp: Dp = 28.dp,
  glassOpacity: Float = 0.30f,
  hazeStateOverride: HazeState? = null,
  onCheckLyrics: ((Song) -> Unit)? = null,
  onPlayPauseClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onSwipeNext: () -> Unit = {},
  onSwipePrevious: () -> Unit = {},
  onExpandDragProgress: (Float) -> Unit = {},
  onArtworkBoundsChanged: ((Rect) -> Unit)? = null,
  onSwipeUpExpand: (() -> Unit)? = null,
  onSwipeDownDismiss: (() -> Unit)? = null,
  freeScrollEnabled: Boolean = true,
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
  val liquidGlass = com.example.ui.glass.LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val customTint = liquidGlass.tintPreset.fixedColor
  val effectiveHazeState = hazeStateOverride ?: com.example.ui.glass.LocalAurixOverlayHazeState.current ?: LocalAurixHazeState.current
  val effectiveBlurDp = remember(blurDp, reducedMotion) {
    val clamped = blurDp.coerceIn(0.dp, 40.dp)
    if (reducedMotion) clamped.coerceAtMost(10.dp) else clamped
  }
  val supportsHazeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
    effectiveHazeState != null &&
    effectiveBlurDp > 0.5.dp
  val clampedOpacity = glassOpacity.coerceIn(0.05f, 0.80f)
  val opacityScale = liquidGlass.resolvedOpacityScale()

  // Unified iOS 26 Crystal Liquid Glass material matching AurixCleanDock
  val baseGlassColor = if (darkTheme) {
    if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF060710) else Color(0xFF0E0D18)
  } else {
    Color(0xFFFFFFFF)
  }
  val tintedGlassColor = customTint?.let {
    androidx.compose.ui.graphics.lerp(baseGlassColor, it, glassStyle.tintStrength)
  } ?: baseGlassColor
  val hazeTintColor = if (customTint != null) {
    customTint.copy(alpha = (clampedOpacity * glassStyle.tintStrength * 0.55f).coerceIn(0.015f, 0.28f))
  } else if (darkTheme) {
    tintedGlassColor.copy(alpha = (clampedOpacity * 0.44f * glassStyle.opacityMultiplier).coerceIn(0.018f, 0.72f))
  } else {
    Color.White.copy(alpha = (clampedOpacity * 0.82f * glassStyle.opacityMultiplier).coerceIn(0.03f, 0.84f))
  }
  val fallbackSurfaceColor = if (darkTheme) {
    tintedGlassColor.copy(alpha = ((0.24f + clampedOpacity * 0.72f) * glassStyle.opacityMultiplier.coerceIn(0.75f, 1.3f)).coerceIn(0.22f, 0.94f))
  } else {
    tintedGlassColor.copy(alpha = ((0.40f + clampedOpacity * 0.62f) * glassStyle.opacityMultiplier.coerceIn(0.75f, 1.3f)).coerceIn(0.34f, 0.96f))
  }
  val primaryTextColor = if (darkTheme) Color.White else Color(0xFF0F172A)
  val secondaryTextColor = if (darkTheme) Color.White.copy(alpha = 0.68f) else Color(0xFF334155)
  val buttonBgColor = if (darkTheme) Color.White.copy(alpha = 0.94f) else MaterialTheme.colorScheme.primary
  val buttonIconColor = if (darkTheme) Color(0xFF0E0D18) else MaterialTheme.colorScheme.onPrimary

  val totalMs = durationMs.coerceAtLeast(song.durationSeconds * 1000L).coerceAtLeast(1L)

  val heartScaleState = animateFloatAsState(
    targetValue = if (song.isFavorite) 1.2f else 1.0f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy),
    label = "mini_heart"
  )

  val scope = rememberCoroutineScope()
  val density = LocalDensity.current
  val viewConfig = LocalViewConfiguration.current
  val dragOffsetX = remember { Animatable(0f) }
  val dragOffsetY = remember { Animatable(0f) }
  val swipeThresholdPx = with(density) { 56.dp.toPx() }
  val maxHorizontalTravelPx = with(density) { 96.dp.toPx() }
  val swipeUpThresholdPx = with(density) { 58.dp.toPx() }
  val swipeDownThresholdPx = with(density) { 52.dp.toPx() }
  val verticalUpLinearCapPx = with(density) { 105.dp.toPx() }
  val verticalDownLinearCapPx = with(density) { 72.dp.toPx() }
  val maxVerticalUpTravelPx = with(density) { 210.dp.toPx() }
  val maxVerticalDownTravelPx = with(density) { 126.dp.toPx() }
  val haptic = LocalHapticFeedback.current
  var thresholdZone by remember { mutableIntStateOf(0) } // -1 = up/left threshold, 0 = neutral, +1 = down/right threshold

  LaunchedEffect(song.id) {
    dragOffsetX.snapTo(0f)
    dragOffsetY.snapTo(0f)
  }

  // Report live expand drag progress back to AurixApp (0f -> 1f) without triggering recomposition
  LaunchedEffect(Unit) {
    snapshotFlow {
      (-dragOffsetY.value / swipeUpThresholdPx).coerceIn(0f, 1f)
    }.collect { progress ->
      onExpandDragProgress(progress)
    }
  }
  DisposableEffect(Unit) {
    onDispose { onExpandDragProgress(0f) }
  }

  // +1 = next track (slide left), -1 = previous track (slide right), 0 = vertical slide-up + fade
  var pendingSwipeDirection by remember { mutableIntStateOf(0) }
  var activeTransitionDirection by remember { mutableIntStateOf(0) }
  var lastTrackId by remember { mutableStateOf(song.id) }
  if (song.id != lastTrackId) {
    activeTransitionDirection = pendingSwipeDirection
    pendingSwipeDirection = 0
    lastTrackId = song.id
  }

  val cardInteractionSource = remember { MutableInteractionSource() }
  val isCardPressed by cardInteractionSource.collectIsPressedAsState()
  val expandLiftPx = with(density) { MINI_PLAYER_EXPAND_LIFT_DP.dp.toPx() }
  val transitionSpringSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Float>() else spring(
      dampingRatio = MINI_PLAYER_SLIDE_UP_DAMPING,
      stiffness = 460f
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

  val hazeStyle = remember(tintedGlassColor, hazeTintColor, effectiveBlurDp, clampedOpacity) {
    HazeStyle(
      backgroundColor = tintedGlassColor.copy(alpha = (clampedOpacity * 0.28f).coerceIn(0.012f, 0.30f)),
      tint = HazeTint(hazeTintColor),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }

  val liquidGlassSheenBrush = remember(darkTheme, opacityScale, customTint) {
    val sheenBase = customTint?.let { androidx.compose.ui.graphics.lerp(Color.White, it, 0.16f) } ?: Color.White
    if (darkTheme) {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to sheenBase.copy(alpha = (0.16f * opacityScale).coerceIn(0.024f, 0.36f)),
          0.44f to sheenBase.copy(alpha = (0.07f * opacityScale).coerceIn(0.010f, 0.20f)),
          1.0f to sheenBase.copy(alpha = (0.04f * opacityScale).coerceIn(0.008f, 0.14f))
        )
      )
    } else {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to sheenBase.copy(alpha = (0.52f * opacityScale).coerceIn(0.05f, 0.90f)),
          0.52f to sheenBase.copy(alpha = (0.30f * opacityScale).coerceIn(0.025f, 0.82f)),
          1.0f to sheenBase.copy(alpha = (0.24f * opacityScale).coerceIn(0.02f, 0.78f))
        )
      )
    }
  }

  val auraBrush = remember(animatedArtC1, animatedArtC2, darkTheme, customTint) {
    val c1 = customTint ?: animatedArtC1
    val c2 = customTint?.let { androidx.compose.ui.graphics.lerp(animatedArtC2, it, 0.35f) } ?: animatedArtC2
    Brush.horizontalGradient(
      colors = listOf(
        c1.copy(alpha = if (darkTheme) 0.14f else 0.08f),
        c2.copy(alpha = if (darkTheme) 0.08f else 0.04f),
        Color.Transparent
      )
    )
  }

  val borderBrush = remember(darkTheme, glassStyle, customTint) {
    when {
      glassStyle.isPrism -> Brush.horizontalGradient(
        colors = listOf(
          Color(0xFF67E8F9).copy(alpha = 0.72f),
          Color.White.copy(alpha = 0.60f),
          Color(0xFFC084FC).copy(alpha = 0.64f),
          Color(0xFFF472B6).copy(alpha = 0.68f)
        )
      )
      customTint != null -> Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to androidx.compose.ui.graphics.lerp(Color.White, customTint, 0.38f).copy(alpha = if (darkTheme) 0.56f else 0.92f),
          0.50f to customTint.copy(alpha = 0.22f),
          1.0f to customTint.copy(alpha = 0.34f)
        )
      )
      darkTheme -> Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = 0.44f),
          0.45f to Color.White.copy(alpha = 0.12f),
          1.0f to Color.White.copy(alpha = 0.22f)
        )
      )
      else -> Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = 0.92f),
          0.55f to Color.Black.copy(alpha = 0.06f),
          1.0f to Color.Black.copy(alpha = 0.14f)
        )
      )
    }
  }

  val miniPillShape = RoundedCornerShape(34.dp)
  val gestureDescription = stringResource(id = R.string.mini_player_gesture_hint)

  Box(
    modifier = Modifier
      .padding(horizontal = 16.dp)
      .widthIn(max = 420.dp)
      .fillMaxWidth()
      .height(74.dp)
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
    // Edge-mounted Crystal Liquid Glass directional skip & vertical expand/dismiss cues (pure graphicsLayer, 0 recomposition)
    MiniPlayerSwipeCues(
      dragOffsetXProvider = { dragOffsetX.value },
      dragOffsetYProvider = { dragOffsetY.value },
      swipeThresholdPx = swipeThresholdPx,
      swipeUpThresholdPx = swipeUpThresholdPx,
      swipeDownThresholdPx = swipeDownThresholdPx,
      allowSwipeDownDismiss = onSwipeDownDismiss != null,
      accentColor = accentColor,
      darkTheme = darkTheme,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 6.dp)
    )

    // Unified iOS 26 Crystal Liquid Glass Capsule
    Box(
      modifier = Modifier
        .matchParentSize()
        .graphicsLayer {
          val dx = dragOffsetX.value
          val dy = dragOffsetY.value
          val upFrac = (-dy / swipeUpThresholdPx).coerceIn(0f, 1.6f)
          val downFrac = (dy / swipeDownThresholdPx).coerceIn(0f, 1.5f)
          val dragFrac = (abs(dx) / swipeThresholdPx).coerceIn(0f, 1.3f)
          translationX = dx * 0.62f
          translationY = if (dy < 0f) dy * 0.94f else dy * 0.92f
          rotationZ = if (reducedMotion) 0f else (dx / swipeThresholdPx).coerceIn(-1.2f, 1.2f) * 1.6f
          val upExpandScale = if (reducedMotion) 1f else (1f + upFrac.coerceAtMost(1.2f) * 0.045f)
          val downTuckScale = if (reducedMotion || onSwipeDownDismiss == null) {
            1f
          } else {
            (1f - downFrac.coerceAtMost(1.2f) * 0.075f)
          }
          val horizCompress = if (reducedMotion) 1f else (1f - dragFrac.coerceAtMost(1f) * 0.016f)
          val combinedScale = upExpandScale * downTuckScale * horizCompress
          scaleX = combinedScale
          scaleY = combinedScale
          alpha = if (dy > 0f && onSwipeDownDismiss != null) {
            (1f - (downFrac - 0.18f).coerceAtLeast(0f) * 0.48f).coerceIn(0.36f, 1f)
          } else {
            1f
          }
          transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
        .shadow(
          elevation = if (darkTheme) 22.dp else 12.dp,
          shape = miniPillShape,
          ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.46f else 0.12f),
          spotColor = Color.Black.copy(alpha = if (darkTheme) 0.54f else 0.18f)
        )
        .clip(miniPillShape)
        .then(
          if (supportsHazeBlur) {
            Modifier.hazeChild(state = effectiveHazeState!!, style = hazeStyle)
          } else {
            Modifier.background(fallbackSurfaceColor)
          }
        )
        .background(liquidGlassSheenBrush)
        .background(auraBrush)
        .drawBehind {
          if (size.width <= 1f || size.height <= 1f) return@drawBehind
          val pillRadius = 34.dp.toPx().coerceAtMost(size.height * 0.5f)
          val cr = CornerRadius(pillRadius, pillRadius)
          val upGlowBoost = (-dragOffsetY.value / swipeUpThresholdPx).coerceIn(0f, 1f)
          val downDimBoost = (dragOffsetY.value / swipeDownThresholdPx).coerceIn(0f, 1f)
          // Bright inner top specular catch-light (boosts softly on upward pull, dims on downward dismiss)
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(
                  alpha = ((if (darkTheme) 0.25f else 0.60f) + upGlowBoost * 0.18f - downDimBoost * 0.14f)
                    .coerceIn(0.06f, 0.85f)
                ),
                Color.Transparent
              ),
              startY = 0f,
              endY = size.height * 0.46f
            ),
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(
              (size.width - 2.dp.toPx()).coerceAtLeast(0f),
              (size.height - 2.dp.toPx()).coerceAtLeast(0f)
            ),
            cornerRadius = cr
          )
          // Minimal centered top scroll handle bar (expands cleanly while scrolling up/down when free scroll is ON)
          if (freeScrollEnabled) {
            val handleW = (28.dp.toPx() + upGlowBoost * 10.dp.toPx() - downDimBoost * 4.dp.toPx())
              .coerceAtLeast(18.dp.toPx())
            val handleH = 3.dp.toPx()
            if (size.width > handleW * 2f) {
              val handleColor = when {
                upGlowBoost > 0.85f -> accentColor.copy(alpha = 0.88f)
                downDimBoost > 0.85f && onSwipeDownDismiss != null -> Color(0xFFFB7185).copy(alpha = 0.88f)
                else -> primaryTextColor.copy(alpha = 0.18f + upGlowBoost * 0.42f + downDimBoost * 0.24f)
              }
              drawRoundRect(
                color = handleColor,
                topLeft = Offset((size.width - handleW) * 0.5f, 4.5.dp.toPx()),
                size = Size(handleW, handleH),
                cornerRadius = CornerRadius(handleH * 0.5f, handleH * 0.5f)
              )
            }
          }
          // Subtle inner bottom reflected edge
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = if (darkTheme) 0.11f else 0.24f)
              ),
              startY = size.height * 0.66f,
              endY = size.height
            ),
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(
              (size.width - 2.dp.toPx()).coerceAtLeast(0f),
              (size.height - 2.dp.toPx()).coerceAtLeast(0f)
            ),
            cornerRadius = cr,
            style = Stroke(width = 1.dp.toPx())
          )
        }
        .border(width = 1.dp, brush = borderBrush, shape = miniPillShape)
        .pointerInput(song.id, reducedMotion, freeScrollEnabled, onSwipeDownDismiss != null) {
          var lockedAxis = 0 // 0 = undecided, 1 = horizontal skip, 2 = free vertical scroll (up = expand, down = dismiss)
          var rawDx = 0f
          var rawDy = 0f
          val velocityTracker = VelocityTracker()
          val axisSlopPx = viewConfig.touchSlop.coerceAtLeast(6.dp.toPx())
          val flickHorizontalMinPx = 20.dp.toPx()
          val flickVerticalMinPx = 18.dp.toPx()
          fun computeFreeVerticalOffset(rawY: Float): Float {
            return if (rawY < 0f) {
              applyMiniPlayerElasticResistance(rawY, verticalUpLinearCapPx, maxVerticalUpTravelPx)
            } else if (onSwipeDownDismiss != null) {
              applyMiniPlayerElasticResistance(rawY, verticalDownLinearCapPx, maxVerticalDownTravelPx)
            } else {
              applyMiniPlayerElasticResistance(rawY, 18.dp.toPx(), 42.dp.toPx())
            }
          }
          detectDragGestures(
            onDragStart = {
              thresholdZone = 0
              lockedAxis = 0
              rawDx = 0f
              rawDy = 0f
              velocityTracker.resetTracking()
            },
            onDrag = { change, dragAmount ->
              velocityTracker.addPosition(change.uptimeMillis, change.position)
              if (lockedAxis == 0) {
                rawDx += dragAmount.x
                rawDy += dragAmount.y
                if (hypot(rawDx, rawDy) >= axisSlopPx) {
                  val wantsHorizontal = abs(rawDx) > abs(rawDy) * 1.15f
                  if (!wantsHorizontal && !freeScrollEnabled) {
                    // Let parent vertical containers or tap handling behave normally when free scroll is OFF
                    lockedAxis = -1
                    return@detectDragGestures
                  }
                  change.consume()
                  lockedAxis = if (wantsHorizontal) 1 else 2
                  if (lockedAxis == 1) {
                    val resistedX = applyMiniPlayerElasticResistance(rawDx, swipeThresholdPx, maxHorizontalTravelPx)
                    scope.launch { dragOffsetX.snapTo(resistedX) }
                    thresholdZone = when {
                      resistedX <= -swipeThresholdPx -> -1
                      resistedX >= swipeThresholdPx -> 1
                      else -> 0
                    }
                  } else {
                    val nextY = computeFreeVerticalOffset(rawDy)
                    scope.launch { dragOffsetY.snapTo(nextY) }
                    thresholdZone = when {
                      nextY <= -swipeUpThresholdPx -> -1
                      onSwipeDownDismiss != null && nextY >= swipeDownThresholdPx -> 1
                      else -> 0
                    }
                  }
                }
              } else if (lockedAxis == 1) {
                change.consume()
                rawDx += dragAmount.x
                val nextOffset = applyMiniPlayerElasticResistance(rawDx, swipeThresholdPx, maxHorizontalTravelPx)
                scope.launch { dragOffsetX.snapTo(nextOffset) }
                val nextZone = when {
                  nextOffset <= -swipeThresholdPx -> -1
                  nextOffset >= swipeThresholdPx -> 1
                  else -> 0
                }
                if (nextZone != 0 && nextZone != thresholdZone) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                thresholdZone = nextZone
              } else if (lockedAxis == 2) {
                change.consume()
                rawDy += dragAmount.y
                val nextY = computeFreeVerticalOffset(rawDy)
                scope.launch { dragOffsetY.snapTo(nextY) }
                val nextZone = when {
                  nextY <= -swipeUpThresholdPx -> -1
                  onSwipeDownDismiss != null && nextY >= swipeDownThresholdPx -> 1
                  else -> 0
                }
                if (nextZone != 0 && nextZone != thresholdZone) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                thresholdZone = nextZone
              }
            },
            onDragEnd = {
              val releasedX = dragOffsetX.value
              val releasedY = dragOffsetY.value
              val velocity = velocityTracker.calculateVelocity()
              val vx = velocity.x
              val vy = velocity.y
              val resetSpec = if (reducedMotion) snap<Float>() else spring(
                dampingRatio = 0.78f,
                stiffness = 440f
              )
              var dismissingDown = false
              if (lockedAxis == 1) {
                val triggerNext = releasedX <= -swipeThresholdPx || (vx < -420f && releasedX <= -flickHorizontalMinPx)
                val triggerPrev = releasedX >= swipeThresholdPx || (vx > 420f && releasedX >= flickHorizontalMinPx)
                if (triggerNext) {
                  pendingSwipeDirection = 1
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onSwipeNext()
                } else if (triggerPrev) {
                  pendingSwipeDirection = -1
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onSwipePrevious()
                }
              } else if (lockedAxis == 2) {
                val triggerExpandUp = releasedY <= -swipeUpThresholdPx || (vy < -340f && releasedY <= -flickVerticalMinPx)
                val triggerDismissDown = onSwipeDownDismiss != null &&
                  (releasedY >= swipeDownThresholdPx || (vy > 340f && releasedY >= flickVerticalMinPx))
                if (triggerExpandUp) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  (onSwipeUpExpand ?: onClick)()
                } else if (triggerDismissDown) {
                  dismissingDown = true
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onSwipeDownDismiss?.invoke()
                }
              }
              scope.launch { dragOffsetX.animateTo(0f, animationSpec = resetSpec) }
              if (dismissingDown) {
                scope.launch {
                  dragOffsetY.animateTo(
                    targetValue = swipeDownThresholdPx * 1.45f,
                    animationSpec = if (reducedMotion) snap() else tween(180, easing = FastOutSlowInEasing)
                  )
                }
              } else {
                scope.launch { dragOffsetY.animateTo(0f, animationSpec = resetSpec) }
              }
              lockedAxis = 0
              thresholdZone = 0
            },
            onDragCancel = {
              lockedAxis = 0
              thresholdZone = 0
              velocityTracker.resetTracking()
              val resetSpec = if (reducedMotion) snap<Float>() else spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = 440f
              )
              scope.launch { dragOffsetX.animateTo(0f, animationSpec = resetSpec) }
              scope.launch { dragOffsetY.animateTo(0f, animationSpec = resetSpec) }
            }
          )
        }
        .clickable(
          interactionSource = cardInteractionSource,
          indication = ripple(bounded = true),
          onClick = onClick
        )
        .semantics { stateDescription = gestureDescription }
        .testTag("mini_player_card")
    ) {
      // Foreground Row Content
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Smooth Slide + Scale + Fade Enter/Exit Track Transition with subtle swipe parallax
        AnimatedContent(
          targetState = song,
          contentKey = { it.id },
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              val enterFade = fadeIn(tween(210, easing = FastOutSlowInEasing))
              val exitFade = fadeOut(tween(140, easing = FastOutSlowInEasing))
              when {
                activeTransitionDirection > 0 -> {
                  (slideInHorizontally(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 460f)
                  ) { width -> (width * 0.34f).toInt() } +
                    scaleIn(initialScale = 0.94f, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                    enterFade)
                    .togetherWith(
                      slideOutHorizontally(
                        animationSpec = tween(190, easing = FastOutSlowInEasing)
                      ) { width -> -(width * 0.28f).toInt() } +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                        exitFade
                    )
                }
                activeTransitionDirection < 0 -> {
                  (slideInHorizontally(
                    animationSpec = spring(dampingRatio = 0.86f, stiffness = 460f)
                  ) { width -> -(width * 0.34f).toInt() } +
                    scaleIn(initialScale = 0.94f, animationSpec = tween(220, easing = FastOutSlowInEasing)) +
                    enterFade)
                    .togetherWith(
                      slideOutHorizontally(
                        animationSpec = tween(190, easing = FastOutSlowInEasing)
                      ) { width -> (width * 0.28f).toInt() } +
                        scaleOut(targetScale = 0.94f, animationSpec = tween(180, easing = FastOutSlowInEasing)) +
                        exitFade
                    )
                }
                else -> {
                  (slideInVertically(
                    animationSpec = tween(240, easing = FastOutSlowInEasing)
                  ) { height -> (height * 0.42f).toInt() } + enterFade)
                    .togetherWith(
                      slideOutVertically(
                        animationSpec = tween(180, easing = FastOutSlowInEasing)
                      ) { height -> -(height * 0.38f).toInt() } + exitFade
                    )
                }
              }
            }
          },
          label = "mini_player_track_transition",
          modifier = Modifier
            .weight(1f)
            .clipToBounds()
            .graphicsLayer {
              val dx = dragOffsetX.value
              val frac = (abs(dx) / swipeThresholdPx).coerceIn(0f, 1f)
              translationX = dx * 0.28f
              alpha = 1f - frac * 0.22f
            }
        ) { animatedSong ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .onGloballyPositioned { coords ->
                  onArtworkBoundsChanged?.invoke(coords.boundsInRoot())
                }
                .graphicsLayer {
                  val dy = dragOffsetY.value
                  val upFrac = (-dy / swipeUpThresholdPx).coerceIn(0f, 1.4f)
                  val downFrac = (dy / swipeDownThresholdPx).coerceIn(0f, 1f)
                  val artScale = if (reducedMotion) {
                    1f
                  } else if (dy < 0f) {
                    1f + upFrac.coerceAtMost(1.2f) * 0.14f
                  } else if (onSwipeDownDismiss != null) {
                    1f - downFrac * 0.06f
                  } else {
                    1f
                  }
                  scaleX = artScale
                  scaleY = artScale
                  alpha = if (isExpandingToFullPlayer) 0.12f else 1f
                  rotationZ = if (reducedMotion) 0f else (dragOffsetX.value * 0.08f).coerceIn(-12f, 12f)
                }
                .clip(CircleShape)
                .border(1.dp, Color.White.copy(alpha = if (darkTheme) 0.34f else 0.88f), CircleShape)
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
            .minimumInteractiveComponentSize()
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
  dragOffsetYProvider: () -> Float,
  swipeThresholdPx: Float,
  swipeUpThresholdPx: Float,
  swipeDownThresholdPx: Float,
  allowSwipeDownDismiss: Boolean,
  accentColor: Color,
  darkTheme: Boolean,
  modifier: Modifier = Modifier
) {
  val neutralBg = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.86f)
  val neutralBorder = if (darkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.10f)
  val dismissRose = Color(0xFFFB7185)
  Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left badge: Previous track (revealed when dragging right)
    Box(
      modifier = Modifier
        .size(34.dp)
        .graphicsLayer {
          val frac = (dragOffsetXProvider() / swipeThresholdPx).coerceIn(0f, 1.15f)
          alpha = if (frac > 0.06f) frac.coerceAtMost(1f) else 0f
          val s = 0.72f + 0.34f * frac.coerceAtMost(1f)
          scaleX = s
          scaleY = s
          translationX = (1f - frac.coerceAtMost(1f)) * 12f
        }
        .clip(CircleShape)
        .background(neutralBg)
        .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipPrevious,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(20.dp)
      )
    }

    // Center floating vertical cues (Expand Full Player on scroll up, Dismiss on scroll down)
    Box(contentAlignment = Alignment.Center) {
      // Up cue: rises above the capsule when scrolling up freely
      Box(
        modifier = Modifier
          .size(34.dp)
          .graphicsLayer {
            val dy = dragOffsetYProvider()
            val frac = (-dy / swipeUpThresholdPx).coerceIn(0f, 1.35f)
            alpha = if (dy < -4f && frac > 0.08f) frac.coerceAtMost(1f) else 0f
            val s = 0.74f + 0.34f * frac.coerceAtMost(1.1f)
            scaleX = s
            scaleY = s
            translationY = (dy * 0.94f) - 42.dp.toPx() - 10.dp.toPx() * frac.coerceAtMost(1f)
          }
          .clip(CircleShape)
          .background(neutralBg)
          .border(1.dp, accentColor.copy(alpha = 0.62f), CircleShape),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.KeyboardArrowUp,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(21.dp)
        )
      }

      // Down cue: appears cleanly above the sinking capsule when scrolling down to dismiss
      if (allowSwipeDownDismiss) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .graphicsLayer {
              val dy = dragOffsetYProvider()
              val frac = (dy / swipeDownThresholdPx).coerceIn(0f, 1.25f)
              alpha = if (dy > 4f && frac > 0.10f) frac.coerceAtMost(1f) else 0f
              val s = 0.74f + 0.32f * frac.coerceAtMost(1.05f)
              scaleX = s
              scaleY = s
              translationY = (-30.dp.toPx() + (dy * 0.32f)).coerceAtMost(4.dp.toPx())
            }
            .clip(CircleShape)
            .background(neutralBg)
            .border(1.dp, dismissRose.copy(alpha = 0.65f), CircleShape),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            tint = dismissRose,
            modifier = Modifier.size(18.dp)
          )
        }
      }
    }

    // Right badge: Next track (revealed when dragging left)
    Box(
      modifier = Modifier
        .size(34.dp)
        .graphicsLayer {
          val frac = (-dragOffsetXProvider() / swipeThresholdPx).coerceIn(0f, 1.15f)
          alpha = if (frac > 0.06f) frac.coerceAtMost(1f) else 0f
          val s = 0.72f + 0.34f * frac.coerceAtMost(1f)
          scaleX = s
          scaleY = s
          translationX = -(1f - frac.coerceAtMost(1f)) * 12f
        }
        .clip(CircleShape)
        .background(neutralBg)
        .border(1.dp, accentColor.copy(alpha = 0.55f), CircleShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.SkipNext,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(20.dp)
      )
    }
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
