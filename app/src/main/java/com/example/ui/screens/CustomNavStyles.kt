package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewParent
import android.view.Window
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Song
import com.example.ui.glass.LocalAurixHazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

private const val NAV_GLASS_THEME_TRANSITION_MS = 800

/**
 * Shared Dynamic Liquid-Glass Theme Palette used across ALL 7 AURIX Navigation Bar styles:
 * - Synchronizes with the active Music Album Art colors (`ambientColors`), System / Dynamic Color
 *   (`MaterialTheme.colorScheme.primary`, `secondary`, `tertiary`), Light / Dark / AMOLED mode,
 *   and the user's selected `LiquidGlassNavTheme` (`App Theme`, `Ocean`, `Sunset`, `Aurora`, `Midnight`, `Sakura`)
 *   + `glassBlurPx` frost slider (0..40px).
 * - Transitions between themes animate smoothly over 800ms (0.7s–0.9s).
 */
@Immutable
data class DynamicNavGlassVisuals(
  val isLightGlass: Boolean,
  val isSystemTheme: Boolean,
  val navTheme: LiquidGlassNavTheme,
  val dynamicPrimary: Color,
  val gradStart: Color,
  val gradMid: Color,
  val gradEnd: Color,
  val surfaceBase: Color,
  val barGlassOpacity: Float,
  val rimStrength: Float,
  val frostStrength: Float,
  val blurDp: Dp,
  val activeContentColor: Color,
  val inactiveContentColor: Color,
  val primaryTextColor: Color,
  val secondaryTextColor: Color,
  val lensChipFill: Color,
  val lensChipContent: Color,
  val rimBrush: Brush,
  val glassFillBrush: Brush
)

@Composable
fun rememberDynamicNavGlassVisuals(
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  reducedMotion: Boolean
): DynamicNavGlassVisuals {
  val scheme = MaterialTheme.colorScheme
  val appIsDark = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )
  val navTheme = remember(glassThemeId) { LiquidGlassNavTheme.fromId(glassThemeId) }
  val isSystemTheme = navTheme == LiquidGlassNavTheme.SYSTEM
  val isLightGlass = when {
    isSystemTheme -> !appIsDark
    navTheme == LiquidGlassNavTheme.SAKURA -> true
    else -> false
  }

  val colorSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Color>() else tween(NAV_GLASS_THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }
  val floatSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Float>() else tween(NAV_GLASS_THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }

  val dynamicPrimary = scheme.primary
  val targetGradStart = when {
    isSystemTheme -> ambientColors?.first ?: dynamicPrimary
    ambientColors != null -> lerp(navTheme.gradientStart, ambientColors.first, 0.42f)
    else -> lerp(navTheme.gradientStart, dynamicPrimary, 0.35f)
  }
  val targetGradMid = when {
    isSystemTheme -> ambientColors?.second ?: scheme.secondary
    ambientColors != null -> lerp(navTheme.gradientMid, ambientColors.first, 0.35f)
    else -> lerp(navTheme.gradientMid, dynamicPrimary, 0.30f)
  }
  val targetGradEnd = when {
    isSystemTheme -> ambientColors?.second ?: scheme.tertiary
    ambientColors != null -> lerp(navTheme.gradientEnd, ambientColors.second, 0.42f)
    else -> lerp(navTheme.gradientEnd, scheme.tertiary, 0.25f)
  }

  val targetSurfaceBase = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> lerp(Color(0xFFFFF5FA), dynamicPrimary, 0.08f)
    navTheme == LiquidGlassNavTheme.MIDNIGHT -> lerp(Color(0xFF090D1C), dynamicPrimary, 0.14f)
    isLightGlass -> lerp(Color.White, dynamicPrimary, 0.10f)
    else -> lerp(Color(0xFF101728), dynamicPrimary, 0.16f)
  }

  val targetActiveContent = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> lerp(navTheme.activeIconColor, dynamicPrimary, 0.28f)
    isLightGlass -> lerp(dynamicPrimary, Color(0xFF0F172A), 0.15f)
    isSystemTheme -> lerp(dynamicPrimary, Color.White, 0.16f)
    else -> lerp(navTheme.activeIconColor, dynamicPrimary, 0.58f)
  }

  val targetInactiveContent = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> navTheme.dimmedIconColor
    isLightGlass -> Color(0xFF475569).copy(alpha = 0.85f)
    else -> Color(0xFFE2E8F0).copy(alpha = 0.78f)
  }

  val targetPrimaryText = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> Color(0xFF3D1032)
    isLightGlass -> Color(0xFF0F172A)
    else -> Color.White
  }

  val targetSecondaryText = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> Color(0xFF6B2150).copy(alpha = 0.82f)
    isLightGlass -> Color(0xFF475569)
    else -> Color(0xFFCBD5E1).copy(alpha = 0.84f)
  }

  val gradStart by animateColorAsState(targetGradStart, colorSpec, label = "dyn_nav_grad_start")
  val gradMid by animateColorAsState(targetGradMid, colorSpec, label = "dyn_nav_grad_mid")
  val gradEnd by animateColorAsState(targetGradEnd, colorSpec, label = "dyn_nav_grad_end")
  val surfaceBase by animateColorAsState(targetSurfaceBase, colorSpec, label = "dyn_nav_surface_base")
  val activeContentColor by animateColorAsState(targetActiveContent, colorSpec, label = "dyn_nav_active_fg")
  val inactiveContentColor by animateColorAsState(targetInactiveContent, colorSpec, label = "dyn_nav_inactive_fg")
  val primaryTextColor by animateColorAsState(targetPrimaryText, colorSpec, label = "dyn_nav_text_primary")
  val secondaryTextColor by animateColorAsState(targetSecondaryText, colorSpec, label = "dyn_nav_text_secondary")

  val clampedBlurPx = glassBlurPx.coerceIn(0f, 40f)
  val frostStrength = (clampedBlurPx / 22f).coerceIn(0.25f, 1.65f)
  val blurDp = (clampedBlurPx * 0.9f).coerceIn(4f, 32f).dp

  val barGlassOpacity by animateFloatAsState(
    targetValue = if (isLightGlass) 0.42f else (navTheme.barGlassOpacity + 0.08f).coerceIn(0.18f, 0.36f),
    animationSpec = floatSpec,
    label = "dyn_nav_glass_opacity"
  )
  val rimStrength by animateFloatAsState(
    targetValue = navTheme.rimStrength,
    animationSpec = floatSpec,
    label = "dyn_nav_rim_strength"
  )

  val lensChipFill = if (isLightGlass) {
    gradStart.copy(alpha = 0.24f)
  } else {
    gradStart.copy(alpha = 0.32f)
  }
  val lensChipContent = if (isLightGlass) {
    lerp(gradStart, Color(0xFF0F172A), 0.28f)
  } else {
    Color.White
  }

  val rimBrush = remember(gradStart, gradMid, gradEnd, isLightGlass, rimStrength) {
    val topHighlight = if (isLightGlass) {
      Color.White.copy(alpha = (0.92f * rimStrength).coerceIn(0f, 1f))
    } else {
      lerp(Color.White, gradStart, 0.32f).copy(alpha = (0.58f * rimStrength).coerceIn(0f, 0.95f))
    }
    val midRim = gradMid.copy(alpha = (0.24f * rimStrength).coerceIn(0f, 0.65f))
    val bottomRim = lerp(gradEnd, Color.White, 0.28f).copy(alpha = (0.44f * rimStrength).coerceIn(0f, 0.88f))
    Brush.linearGradient(colors = listOf(topHighlight, midRim, bottomRim))
  }

  val glassFillBrush = remember(surfaceBase, gradStart, gradMid, gradEnd, barGlassOpacity, isLightGlass, frostStrength) {
    val baseAlpha = if (isLightGlass) {
      (0.56f + 0.14f * frostStrength).coerceIn(0.45f, 0.82f)
    } else {
      (0.44f + barGlassOpacity + 0.10f * frostStrength).coerceIn(0.42f, 0.78f)
    }
    val tintAlpha = if (isLightGlass) 0.22f else 0.26f
    Brush.linearGradient(
      colors = listOf(
        lerp(surfaceBase, gradStart, tintAlpha).copy(alpha = baseAlpha),
        lerp(surfaceBase, gradMid, tintAlpha * 0.75f).copy(alpha = (baseAlpha * 0.96f).coerceIn(0.35f, 0.84f)),
        lerp(surfaceBase, gradEnd, tintAlpha).copy(alpha = baseAlpha)
      )
    )
  }

  return DynamicNavGlassVisuals(
    isLightGlass = isLightGlass,
    isSystemTheme = isSystemTheme,
    navTheme = navTheme,
    dynamicPrimary = dynamicPrimary,
    gradStart = gradStart,
    gradMid = gradMid,
    gradEnd = gradEnd,
    surfaceBase = surfaceBase,
    barGlassOpacity = barGlassOpacity,
    rimStrength = rimStrength,
    frostStrength = frostStrength,
    blurDp = blurDp,
    activeContentColor = activeContentColor,
    inactiveContentColor = inactiveContentColor,
    primaryTextColor = primaryTextColor,
    secondaryTextColor = secondaryTextColor,
    lensChipFill = lensChipFill,
    lensChipContent = lensChipContent,
    rimBrush = rimBrush,
    glassFillBrush = glassFillBrush
  )
}

/**
 * Reusable Liquid-Glass Container used by `MorphingMiniPlayerNavBar`, `ColorExpandingPillNavBar`,
 * `MonoSplitCapsuleNavBar`, `CenterStudioNavBar`, and `ModularBubbleNavBar`.
 */
@Composable
fun DynamicLiquidGlassContainer(
  visuals: DynamicNavGlassVisuals,
  shape: Shape,
  cornerRadius: Dp,
  modifier: Modifier = Modifier,
  borderWidth: Dp = 1.1.dp,
  customBorderBrush: Brush? = null,
  customFillBrush: Brush? = null,
  accentGlowAlpha: Float = 0.20f,
  contentAlignment: Alignment = Alignment.Center,
  content: @Composable BoxScope.() -> Unit
) {
  val hazeState = LocalAurixHazeState.current
  val supportsHazeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
  val customHazeStyle = remember(visuals.surfaceBase, visuals.isLightGlass, visuals.blurDp) {
    HazeStyle(
      backgroundColor = visuals.surfaceBase,
      tint = HazeTint(
        visuals.surfaceBase.copy(alpha = if (visuals.isLightGlass) 0.28f else 0.22f)
      ),
      blurRadius = visuals.blurDp,
      noiseFactor = 0f
    )
  }

  Box(
    modifier = modifier
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val cr = CornerRadius(rPx, rPx)
        // Soft floating ambient + drop shadow
        drawRoundRect(
          color = Color.Black.copy(alpha = if (visuals.isLightGlass) 0.12f else 0.30f),
          topLeft = Offset(0f, 6.dp.toPx()),
          size = size,
          cornerRadius = cr
        )
        if (accentGlowAlpha > 0.01f) {
          drawRoundRect(
            brush = Brush.horizontalGradient(
              colors = listOf(
                visuals.gradStart.copy(alpha = accentGlowAlpha * 0.55f),
                visuals.gradMid.copy(alpha = accentGlowAlpha * 0.35f),
                visuals.gradEnd.copy(alpha = accentGlowAlpha * 0.55f)
              )
            ),
            topLeft = Offset(0f, 2.dp.toPx()),
            size = size,
            cornerRadius = cr
          )
        }
      }
      .clip(shape)
      .then(
        if (supportsHazeBlur && hazeState != null) {
          Modifier.hazeChild(state = hazeState, style = customHazeStyle)
        } else {
          Modifier
        }
      )
      .background(customFillBrush ?: visuals.glassFillBrush)
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val cr = CornerRadius(rPx, rPx)
        // Top specular glass highlight
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (visuals.isLightGlass) 0.52f else 0.22f),
              Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.52f
          ),
          cornerRadius = cr
        )
        // Subtle inner chromatic edge glow
        drawRoundRect(
          brush = Brush.horizontalGradient(
            colors = listOf(
              visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.16f else 0.22f),
              Color.Transparent,
              visuals.gradEnd.copy(alpha = if (visuals.isLightGlass) 0.16f else 0.22f)
            )
          ),
          cornerRadius = cr,
          style = Stroke(width = 1.8.dp.toPx())
        )
      }
      .border(
        width = borderWidth,
        brush = customBorderBrush ?: visuals.rimBrush,
        shape = shape
      ),
    contentAlignment = contentAlignment,
    content = content
  )
}

/**
 * Helper modifier enabling horizontal finger-drag scrubbing across any multi-tab navigation bar.
 * Resolves the usability gap where tapping was supported in custom styles but dragging across tabs was not.
 */
private fun Modifier.horizontalTabScrub(
  tabCount: Int,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  onTick: () -> Unit
): Modifier = pointerInput(tabCount) {
  if (tabCount <= 1) return@pointerInput
  awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    val startX = down.position.x
    val startY = down.position.y
    val slop = viewConfiguration.touchSlop
    var dragging = false
    var lastIdx = selectedIndex
    while (true) {
      val event = awaitPointerEvent()
      val change = event.changes.firstOrNull { it.id == down.id } ?: break
      if (!change.pressed) break
      val dx = abs(change.position.x - startX)
      val dy = abs(change.position.y - startY)
      if (!dragging) {
        if (dy > slop && dy > dx) break
        if (dx > slop * 0.55f && dx >= dy) {
          dragging = true
        }
      }
      if (dragging && size.width > 0) {
        change.consume()
        val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 0.9999f)
        val idx = (fraction * tabCount).toInt().coerceIn(0, tabCount - 1)
        if (idx != lastIdx) {
          lastIdx = idx
          onTick()
          onSelect(idx)
        }
      }
    }
  }
}

/**
 * Music playback / vibe modes for the video-inspired Morphing Mini-Player Navigation Dock.
 * Mirrors the 4-row floating status card in the reference video (Online / Idle / Do Not Disturb / Invisible),
 * adapted specifically for an audiophile Music App!
 */
enum class MusicDockFeatureMode(
  val id: String,
  val titleEn: String,
  val titleKm: String,
  val badgeColor: Color,
  val badgeIcon: ImageVector
) {
  PLAYING_VIBE(
    id = "playing",
    titleEn = "Hi-Res Live Flow",
    titleKm = "កំពុងចាក់កម្រិតច្បាស់ (Live Flow)",
    badgeColor = Color(0xFF22C55E), // Emerald green dot like "Online" in video
    badgeIcon = Icons.Rounded.GraphicEq
  ),
  CHILL_PAUSE(
    id = "chill",
    titleEn = "Chill & Lo-Fi Mode",
    titleKm = "សម្រាកស្ងប់ស្ងាត់ (Chill / Pause)",
    badgeColor = Color(0xFFF59E0B), // Warm amber pause badge like "Idle" (||) in video
    badgeIcon = Icons.Rounded.Pause
  ),
  BASS_DND(
    id = "bass_focus",
    titleEn = "Pure Bass Focus",
    titleKm = "បាសធ្ងន់ និងផ្តោតអារម្មណ៍",
    badgeColor = Color(0xFFEF4444), // Crimson badge like "Do Not Disturb" (-) in video
    badgeIcon = Icons.Rounded.Speaker
  ),
  LYRICS_STANDBY(
    id = "lyrics_standby",
    titleEn = "Floating Lyrics & Standby",
    titleKm = "ប៉ារ៉ូលអណ្តែត & អេក្រង់នាឡិកា",
    badgeColor = Color(0xFF94A3B8), // Silver glass badge like "Invisible" in video
    badgeIcon = Icons.Rounded.Lyrics
  )
}

/**
 * Unified entry point for all 7 AURIX Navigation Bar styles.
 */
@Composable
fun AurixCustomNavigationDock(
  navStyleId: String,
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  currentSong: Song? = null,
  isPlaying: Boolean = false,
  positionFlow: StateFlow<Long>? = null,
  durationMs: Long = 0L,
  hasLyrics: Boolean = false,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null,
  glassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  glassBlurPx: Float = 22f,
  commitOnDrag: Boolean = false,
  onPlayPauseClick: () -> Unit = {},
  onNextTrackClick: () -> Unit = {},
  onPreviousTrackClick: () -> Unit = {},
  onFavoriteClick: () -> Unit = {},
  onOpenNowPlaying: () -> Unit = {},
  onOpenEqualizerOrStandby: () -> Unit = {}
) {
  when (AurixNavStyle.fromId(navStyleId)) {
    AurixNavStyle.CLASSIC -> {
      LiquidGlassTabBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        commitOnDrag = commitOnDrag
      )
    }
    AurixNavStyle.BLUR -> {
      LiquidBlurSplitTabBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx
      )
    }
    AurixNavStyle.MORPH_PLAYER -> {
      MorphingMiniPlayerNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        positionFlow = positionFlow,
        durationMs = durationMs,
        hasLyrics = hasLyrics,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        onPlayPauseClick = onPlayPauseClick,
        onNextTrackClick = onNextTrackClick,
        onPreviousTrackClick = onPreviousTrackClick,
        onFavoriteClick = onFavoriteClick,
        onOpenNowPlaying = onOpenNowPlaying,
        onOpenEqualizerOrStandby = onOpenEqualizerOrStandby,
        modifier = modifier
      )
    }
    AurixNavStyle.EXPANDING_PILL -> {
      ColorExpandingPillNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        modifier = modifier
      )
    }
    AurixNavStyle.SPLIT_CAPSULE -> {
      MonoSplitCapsuleNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        onQuickPlayerClick = {
          if (currentSong != null) onOpenNowPlaying() else onSelect((tabs.size - 1).coerceAtLeast(0))
        },
        modifier = modifier
      )
    }
    AurixNavStyle.CENTER_STUDIO -> {
      CenterStudioNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        onCenterClick = {
          if (currentSong != null) {
            onOpenNowPlaying()
          } else {
            onPlayPauseClick()
          }
        },
        modifier = modifier
      )
    }
    AurixNavStyle.BUBBLE_DOCK -> {
      ModularBubbleNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        onAccentBubbleClick = {
          if (currentSong != null) onPlayPauseClick() else onOpenNowPlaying()
        },
        modifier = modifier
      )
    }
  }
}

private fun View.findHostingWindow(): Window? {
  var p: ViewParent? = this.parent
  while (p != null) {
    if (p is DialogWindowProvider) return p.window
    p = p.parent
  }
  var ctx: Context? = this.context
  while (ctx is ContextWrapper) {
    if (ctx is Activity) return ctx.window
    ctx = ctx.baseContext
  }
  return null
}

/**
 * Window-level Tap-vs-Scroll Outside Detector for `MorphingMiniPlayerNavBar`:
 * - Distinguishes a clean **outside tap** from an **outside list scroll** using `touchSlopPx`.
 * - If the floating feature sheet (`showFeatureCard`) is open and the user **taps** outside:
 *   consumes the tap (dispatching `ACTION_CANCEL` to underlying views so random songs aren't clicked)
 *   and triggers the **Liquid Water-Suction (`ទឹកស្រូបចូល`)** close into the spinning Vinyl Orb.
 * - If the floating feature sheet is open and the user **scrolls** the song list outside:
 *   lets the scroll gesture pass straight through 100% smoothly while automatically sucking the
 *   floating sheet back into the Vinyl Orb so the user can see their list.
 * - If the floating feature sheet is already closed and only the split Mini-Player pill is shown,
 *   a tap on empty background smoothly sucks the split dock back into the 4-Tab Bar.
 */
private class OutsideTapWindowCallback(
  val delegate: Window.Callback,
  private val touchSlopPx: Float,
  private val isPointInsideDock: (rawX: Float, rawY: Float, winX: Float, winY: Float) -> Boolean,
  private val isSheetOpen: () -> Boolean,
  private val isSplitMorphed: () -> Boolean,
  private val onOutsideTap: () -> Boolean,
  private val onOutsideScrollWhileSheetOpen: () -> Unit
) : Window.Callback by delegate {
  private var downOutside = false
  private var downRawX = 0f
  private var downRawY = 0f
  private var movedPastSlop = false
  private var scrollNotified = false

  override fun dispatchTouchEvent(event: MotionEvent?): Boolean {
    if (event == null) return delegate.dispatchTouchEvent(event)
    val sheetOpen = isSheetOpen()
    val splitOpen = isSplitMorphed()
    if (!sheetOpen && !splitOpen) {
      downOutside = false
      return delegate.dispatchTouchEvent(event)
    }

    when (event.actionMasked) {
      MotionEvent.ACTION_DOWN -> {
        val inside = isPointInsideDock(event.rawX, event.rawY, event.x, event.y)
        downOutside = !inside
        downRawX = event.rawX
        downRawY = event.rawY
        movedPastSlop = false
        scrollNotified = false
      }
      MotionEvent.ACTION_MOVE -> {
        if (downOutside && !movedPastSlop) {
          val dist = hypot((event.rawX - downRawX).toDouble(), (event.rawY - downRawY).toDouble()).toFloat()
          if (dist > touchSlopPx) {
            movedPastSlop = true
            if (sheetOpen && !scrollNotified) {
              scrollNotified = true
              onOutsideScrollWhileSheetOpen()
            }
          }
        }
      }
      MotionEvent.ACTION_UP -> {
        if (downOutside && !movedPastSlop) {
          downOutside = false
          val shouldConsumeTap = onOutsideTap()
          if (shouldConsumeTap) {
            val cancelEvent = MotionEvent.obtain(event).apply {
              action = MotionEvent.ACTION_CANCEL
            }
            delegate.dispatchTouchEvent(cancelEvent)
            cancelEvent.recycle()
            return true
          }
        }
        downOutside = false
      }
      MotionEvent.ACTION_CANCEL -> {
        downOutside = false
      }
    }
    return delegate.dispatchTouchEvent(event)
  }
}

/**
 * ============================================================================
 * STYLE 1 (REDESIGNED ARCHITECTURAL MORPH DOCK): MorphingMiniPlayerNavBar
 * ============================================================================
 * Addresses the 4 critical UX flaws of a naive video-to-music translation + adds
 * 2-Stage Liquid Water-Suction (`ទឹកស្រូបចូល`) Physics on Outside-Tap, Downward-Drag, and Back:
 * 1. **Decoupled Navigation & Mini-Player Morph Trigger**:
 *    - In the Collapsed Bar, all 4 navigation destinations (`Home`, `Search`, `Library`, `Profile`)
 *      are clean, dedicated tabs with horizontal drag-to-scrub AND 1-tap selection.
 *    - A dedicated 5th **Vinyl Mini-Player Badge + Live Progress Ring + Colored Status Dot** sits on the right end
 *      of the dock. Tapping the Vinyl Badge smoothly morphs the dock into the Split Mini-Player Mode!
 * 2. **2-Stage Non-Blocking Outside-Tap & Scroll Auto-Close with Water-Suction (`ស្រូប ចូល`) Physics**:
 *    - **Stage 1 (Floating Feature Sheet Open)**: Tapping anywhere outside the sheet (or dragging it down / pressing Back)
 *      triggers an anisotropic **Liquid Teardrop Funnel + Metaball Water Tether (`ខ្សែទឹកស្រូបចូល`)** that sucks the
 *      sheet directly into the spinning Vinyl Orb, causing the Vinyl Orb to pulse and emit a **Liquid Splash Ripple Ring**
 *      while leaving the sleek inline Mini-Player Pill active (`00:02 -> 00:04` of reference video).
 *    - **Stage 2 (Mini-Player Pill Only)**: A second outside tap (or deep downward flick / left orb tap) sucks the split
 *      Mini-Player orbs back into the full 4-Tab Bar (`00:04 -> 00:05` of reference video).
 */
@Composable
fun MorphingMiniPlayerNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  positionFlow: StateFlow<Long>?,
  durationMs: Long,
  hasLyrics: Boolean,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  onPlayPauseClick: () -> Unit,
  onNextTrackClick: () -> Unit,
  onPreviousTrackClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onOpenNowPlaying: () -> Unit,
  onOpenEqualizerOrStandby: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val coroutineScope = rememberCoroutineScope()
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  val performTick = remember(view, haptic) {
    {
      runCatching {
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else false
        if (!ok) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      Unit
    }
  }

  // Track whether the dock is morphed into the Split Mini-Player + Feature Card state
  var isMorphedSplit by remember { mutableStateOf(false) }
  var showFeatureCard by remember { mutableStateOf(false) }
  // Option inside the floating sheet header allowing users to choose whether 1 outside tap
  // keeps the inline Mini-Player Pill (2-stage, default) or collapses everything in 1 tap.
  var collapseAllOnOutsideTap by remember { mutableStateOf(false) }
  var selectedFeatureMode by remember(isPlaying) {
    mutableStateOf(
      if (isPlaying) MusicDockFeatureMode.PLAYING_VIBE else MusicDockFeatureMode.CHILL_PAUSE
    )
  }

  // Conservation-of-mass water-absorption ripple (`រលកទឹកពេលស្រូបចូល`) triggered on the Vinyl Pod
  val waterSplashRipple = remember { Animatable(0f) }
  val triggerWaterSuctionClose = remember(coroutineScope, reducedMotion) {
    { collapseSplitToo: Boolean ->
      val wasCardOpen = showFeatureCard
      val wasSplitOpen = isMorphedSplit
      showFeatureCard = false
      if (collapseSplitToo) {
        isMorphedSplit = false
      }
      if ((wasCardOpen || (collapseSplitToo && wasSplitOpen)) && !reducedMotion) {
        coroutineScope.launch {
          waterSplashRipple.snapTo(0.01f)
          waterSplashRipple.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing)
          )
          waterSplashRipple.snapTo(0f)
        }
      }
    }
  }

  // Bounds of the MorphingMiniPlayerNavBar (including the floating card when open) in Window coordinates
  var dockBoundsInWindow by remember { mutableStateOf(Rect.Zero) }

  // System Back gesture support when the floating card or split mini-player dock is expanded
  BackHandler(enabled = showFeatureCard || isMorphedSplit) {
    performTick()
    if (showFeatureCard) {
      triggerWaterSuctionClose(collapseAllOnOutsideTap)
    } else {
      triggerWaterSuctionClose(true)
    }
  }

  // Window-level outside-tap & outside-scroll auto-close listener
  val currentShowCard by rememberUpdatedState(showFeatureCard)
  val currentMorphedSplit by rememberUpdatedState(isMorphedSplit)
  val currentCollapseAll by rememberUpdatedState(collapseAllOnOutsideTap)
  val currentDockBounds by rememberUpdatedState(dockBoundsInWindow)

  DisposableEffect(view, isMorphedSplit, showFeatureCard) {
    val window = if (isMorphedSplit || showFeatureCard) view.findHostingWindow() else null
    val originalCallback = window?.callback
    val touchSlopPx = ViewConfiguration.get(view.context).scaledTouchSlop.toFloat().coerceAtLeast(12f)

    val wrapper = if (window != null && originalCallback != null && originalCallback !is OutsideTapWindowCallback) {
      OutsideTapWindowCallback(
        delegate = originalCallback,
        touchSlopPx = touchSlopPx,
        isPointInsideDock = { rawX, rawY, winX, winY ->
          val bounds = currentDockBounds
          if (bounds.isEmpty) {
            true
          } else {
            val padded = bounds.inflate(10f)
            padded.contains(Offset(winX, winY)) || padded.contains(Offset(rawX, rawY))
          }
        },
        isSheetOpen = { currentShowCard },
        isSplitMorphed = { currentMorphedSplit },
        onOutsideTap = {
          if (currentShowCard) {
            performTick()
            triggerWaterSuctionClose(currentCollapseAll)
            true // Consume tap so background song rows aren't accidentally clicked while dismissing sheet
          } else if (currentMorphedSplit) {
            performTick()
            triggerWaterSuctionClose(true)
            false // Let outside tap pass through while gently sucking the split orbs back into the 4-tab bar
          } else {
            false
          }
        },
        onOutsideScrollWhileSheetOpen = {
          if (currentShowCard) {
            triggerWaterSuctionClose(false)
          }
        }
      ).also {
        window.callback = it
      }
    } else null

    onDispose {
      if (window != null && wrapper != null && window.callback === wrapper) {
        window.callback = wrapper.delegate
      }
    }
  }

  // Live playback progress fraction (0f..1f) read smoothly for the circular vinyl progress ring
  val livePositionMs = positionFlow?.collectAsStateWithLifecycle()?.value ?: 0L
  val effectiveDurationMs = remember(durationMs, currentSong?.durationSeconds) {
    when {
      durationMs > 0L -> durationMs
      (currentSong?.durationSeconds ?: 0L) > 0L -> (currentSong?.durationSeconds ?: 0L) * 1000L
      else -> 1L
    }
  }
  val progressFraction = remember(livePositionMs, effectiveDurationMs, currentSong) {
    if (currentSong == null || effectiveDurationMs <= 1L) 0.35f
    else (livePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0.03f, 1f)
  }

  // Continuous 120Hz spring progress for the split morph (0f = 4-Tab Bar + Vinyl Pod, 1f = Split Orbs + Mini-Player Pill)
  val morphProgress by animateFloatAsState(
    targetValue = if (isMorphedSplit) 1f else 0f,
    animationSpec = if (reducedMotion) {
      snap()
    } else {
      spring(dampingRatio = 0.75f, stiffness = 350f)
    },
    label = "morph_dock_split_progress"
  )

  // Continuous 120Hz spring progress for the floating 4-row feature card popup (Water-Suction Engine)
  val isCardTargetOpen = isMorphedSplit && showFeatureCard
  val cardOpenProgress by animateFloatAsState(
    targetValue = if (isCardTargetOpen) 1f else 0f,
    animationSpec = if (reducedMotion) {
      snap()
    } else if (isCardTargetOpen) {
      // Liquid bubble rise from the vinyl orb
      spring(dampingRatio = 0.73f, stiffness = 360f)
    } else {
      // High-velocity water-suction (`ទឹកស្រូបចូល`) contraction into the vinyl orb
      spring(dampingRatio = 0.84f, stiffness = 430f)
    },
    label = "morph_feature_card_progress"
  )

  // Interactive downward drag-to-suck offset on the floating feature card
  var verticalDragSuctionPx by remember { mutableFloatStateOf(0f) }
  val maxDragSuctionPx = with(density) { 130.dp.toPx() }
  val dragSuctionFraction = (verticalDragSuctionPx / maxDragSuctionPx).coerceIn(0f, 0.82f)
  val effectiveFluidProgress = (cardOpenProgress * (1f - dragSuctionFraction * 0.55f)).coerceIn(0f, 1f)

  // Continuous sliding glass lens across the 4 dedicated navigation tabs
  val slidingTabFloat by animateFloatAsState(
    targetValue = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat(),
    animationSpec = if (reducedMotion) {
      snap()
    } else {
      spring(dampingRatio = 0.78f, stiffness = 420f)
    },
    label = "morph_collapsed_sliding_lens"
  )

  // Continuous vinyl rotation when playing
  val infiniteTransition = rememberInfiniteTransition(label = "morph_vinyl_spin")
  val vinylRotation by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 7200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "morph_vinyl_angle"
  )

  // Conservation-of-mass elastic bounce on the Vinyl Orb when absorbing the water-suction droplet
  val splashVal = waterSplashRipple.value
  val vinylAbsorptionBounce = if (splashVal > 0.001f && !reducedMotion) {
    1f + 0.20f * sin(splashVal * PI).toFloat() * (1f - splashVal * 0.65f)
  } else {
    1f
  }

  val songTitle = currentSong?.title?.takeIf { it.isNotBlank() } ?: "AURIX Music"
  val songSubtitle = currentSong?.artist?.takeIf { it.isNotBlank() } ?: selectedFeatureMode.titleEn

  Column(
    modifier = modifier
      .fillMaxWidth(0.94f)
      .widthIn(max = 392.dp)
      .onGloballyPositioned { coords ->
        dockBoundsInWindow = coords.boundsInWindow()
      },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // ========================================================================
    // 1. FLOATING LIQUID-GLASS FEATURE SHEET WITH TRUE WATER-SUCTION (`ទឹកស្រូបចូល`) PHYSICS
    // Rendered continuously while `effectiveFluidProgress > 0.008f` so the anisotropic
    // teardrop funnel distortion and Canvas metaball water tether animate all the way into the Vinyl Orb!
    // ========================================================================
    if (effectiveFluidProgress > 0.008f || isCardTargetOpen) {
      val p = effectiveFluidProgress
      val suctionAmount = (1f - p).coerceIn(0f, 1f)
      // Anisotropic fluid squash & stretch: horizontal width narrows into a water stream faster than height
      val fluidScaleX = if (reducedMotion) p else (0.09f + 0.91f * p.pow(1.62f)).coerceIn(0.08f, 1f)
      val midSuctionStretch = if (reducedMotion || isCardTargetOpen) {
        0f
      } else {
        sin(p * PI).toFloat() * 0.13f
      }
      val fluidScaleY = if (reducedMotion) p else (0.07f + 0.93f * p.pow(0.86f) + midSuctionStretch).coerceIn(0.07f, 1.08f)
      // Directional vortex pull toward the bottom-right spinning Vinyl Pod
      val vortexPullX = with(density) { (suctionAmount.pow(1.25f) * 34.dp.toPx()) }
      val vortexPullY = with(density) { (suctionAmount.pow(1.12f) * 44.dp.toPx()) + verticalDragSuctionPx * 0.45f }
      val vortexSwirlDeg = if (reducedMotion) 0f else suctionAmount * (if (isCardTargetOpen) -4.2f else 6.8f)

      // Dynamic teardrop corner radii: bottom corners sharpen/funnel as the sheet is sucked into the vinyl orb
      val topCorner = 28.dp
      val bottomStartCorner = lerp(48.dp, 28.dp, p)
      val bottomEndCorner = lerp(66.dp, 28.dp, p)
      val fluidCardShape = RoundedCornerShape(
        topStart = topCorner,
        topEnd = topCorner,
        bottomStart = bottomStartCorner,
        bottomEnd = bottomEndCorner
      )

      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.BottomCenter
      ) {
        // Metaball Liquid Water Tether & Droplets (`ខ្សែទឹកស្រូបចូល`) connecting the sheet to the Vinyl Orb during suction!
        if (!reducedMotion && p in 0.03f..0.95f) {
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(64.dp)
              .align(Alignment.BottomCenter)
              .offset(y = 26.dp)
          ) {
            val tetherStrength = sin(((p - 0.03f) / 0.92f).coerceIn(0f, 1f) * PI).toFloat()
            // Anchor near the bottom-right Vinyl Orb (x ≈ 74%..88% of dock width)
            val topCenterX = size.width * (0.56f + 0.28f * suctionAmount)
            val bottomDrainX = size.width * (if (isMorphedSplit) 0.54f else 0.88f)
            val topHalfWidth = (size.width * 0.26f * p.pow(1.2f)).coerceAtLeast(6.dp.toPx())
            val drainHalfWidth = (11.dp.toPx() * (0.4f + 0.6f * tetherStrength))
            val topY = 0f
            val bottomY = size.height

            val funnelPath = Path().apply {
              moveTo(topCenterX - topHalfWidth, topY)
              cubicTo(
                topCenterX - topHalfWidth * 0.45f,
                bottomY * 0.48f,
                bottomDrainX - drainHalfWidth * 1.4f,
                bottomY * 0.76f,
                bottomDrainX - drainHalfWidth,
                bottomY
              )
              lineTo(bottomDrainX + drainHalfWidth, bottomY)
              cubicTo(
                bottomDrainX + drainHalfWidth * 1.4f,
                bottomY * 0.76f,
                topCenterX + topHalfWidth * 0.45f,
                bottomY * 0.48f,
                topCenterX + topHalfWidth,
                topY
              )
              close()
            }

            drawPath(
              path = funnelPath,
              brush = Brush.verticalGradient(
                colors = listOf(
                  visuals.gradStart.copy(alpha = 0.52f * tetherStrength),
                  visuals.activeContentColor.copy(alpha = 0.68f * tetherStrength),
                  visuals.gradEnd.copy(alpha = 0.35f * tetherStrength)
                )
              )
            )

            // Specular water highlight rib along the funnel stream
            drawLine(
              color = Color.White.copy(alpha = 0.58f * tetherStrength),
              start = Offset(topCenterX, topY + 2.dp.toPx()),
              end = Offset(bottomDrainX, bottomY - 2.dp.toPx()),
              strokeWidth = 2.2.dp.toPx(),
              cap = StrokeCap.Round
            )

            // Trailing micro water droplets being sucked into the drain
            val drop1Y = bottomY * (0.25f + 0.65f * suctionAmount)
            val drop1X = topCenterX + (bottomDrainX - topCenterX) * suctionAmount
            drawCircle(
              color = Color.White.copy(alpha = 0.65f * tetherStrength),
              radius = 3.2.dp.toPx() * tetherStrength,
              center = Offset(drop1X, drop1Y)
            )
          }
        }

        DynamicLiquidGlassContainer(
          visuals = visuals,
          shape = fluidCardShape,
          cornerRadius = bottomEndCorner,
          accentGlowAlpha = 0.28f * p,
          modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
              transformOrigin = TransformOrigin(0.84f, 1.06f)
              scaleX = fluidScaleX
              scaleY = fluidScaleY
              translationX = vortexPullX
              translationY = vortexPullY
              rotationZ = vortexSwirlDeg
              alpha = (p * 1.18f).coerceIn(0f, 1f)
            }
            .pointerInput(showFeatureCard) {
              if (!showFeatureCard) return@pointerInput
              detectVerticalDragGestures(
                onDragStart = { verticalDragSuctionPx = 0f },
                onVerticalDrag = { change, dragAmount ->
                  change.consume()
                  verticalDragSuctionPx = (verticalDragSuctionPx + dragAmount).coerceAtLeast(-18f)
                },
                onDragCancel = { verticalDragSuctionPx = 0f },
                onDragEnd = {
                  val closeSheetThreshold = 34.dp.toPx()
                  val collapseAllThreshold = 92.dp.toPx()
                  when {
                    verticalDragSuctionPx >= collapseAllThreshold -> {
                      verticalDragSuctionPx = 0f
                      performTick()
                      triggerWaterSuctionClose(true)
                    }
                    verticalDragSuctionPx >= closeSheetThreshold -> {
                      verticalDragSuctionPx = 0f
                      performTick()
                      triggerWaterSuctionClose(collapseAllOnOutsideTap)
                    }
                    else -> {
                      verticalDragSuctionPx = 0f
                    }
                  }
                }
              )
            }
            .testTag("morph_nav_feature_card")
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            // Top Liquid Pill Drag Handle + Outside-Tap Mode Toggle & Hint
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Box(
                  modifier = Modifier
                    .width(28.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(visuals.primaryTextColor.copy(alpha = 0.28f))
                )
                Text(
                  text = "Tap outside or pull down to suck in (ស្រូបចូល)",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                  ),
                  color = visuals.secondaryTextColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              // Toggle between 2-Stage (Keep Mini-Player Pill on outside tap) vs 1-Tap Full Collapse
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(
                    if (collapseAllOnOutsideTap) {
                      visuals.activeContentColor.copy(alpha = 0.18f)
                    } else {
                      visuals.surfaceBase.copy(alpha = 0.35f)
                    }
                  )
                  .clickable {
                    performTick()
                    collapseAllOnOutsideTap = !collapseAllOnOutsideTap
                  }
                  .padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  imageVector = if (collapseAllOnOutsideTap) Icons.Rounded.UnfoldLess else Icons.Rounded.PushPin,
                  contentDescription = null,
                  tint = visuals.activeContentColor,
                  modifier = Modifier.size(11.dp)
                )
                Text(
                  text = if (collapseAllOnOutsideTap) "1-Tap Full Close" else "Pin Mini-Player",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold
                  ),
                  color = visuals.activeContentColor
                )
              }
            }

            // Top Quick-Tab Switcher & Transport Bar (Solves the blind tab-cycling flaw!)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(visuals.surfaceBase.copy(alpha = if (visuals.isLightGlass) 0.45f else 0.38f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              // 1-Tap Direct Destination Pills (Home, Search, Library, Profile)
              Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                tabs.forEachIndexed { idx, tab ->
                  val isSelected = idx == selectedIndex
                  val chipFill by animateColorAsState(
                    targetValue = if (isSelected) visuals.lensChipFill else Color.Transparent,
                    animationSpec = if (reducedMotion) snap() else tween(180),
                    label = "quick_tray_tab_bg_$idx"
                  )
                  val chipTint by animateColorAsState(
                    targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
                    animationSpec = if (reducedMotion) snap() else tween(180),
                    label = "quick_tray_tab_fg_$idx"
                  )
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .height(34.dp)
                      .clip(CircleShape)
                      .background(chipFill)
                      .clickable {
                        performTick()
                        onSelect(idx)
                      },
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = tab.icon,
                      contentDescription = tab.label,
                      tint = chipTint,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }

              Spacer(modifier = Modifier.width(6.dp))

              // Quick Transport Buttons: Previous / Next / Expand Full Player
              Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                IconButton(
                  onClick = {
                    performTick()
                    onPreviousTrackClick()
                  },
                  modifier = Modifier.size(32.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous track",
                    tint = visuals.primaryTextColor,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(
                  onClick = {
                    performTick()
                    onNextTrackClick()
                  },
                  modifier = Modifier.size(32.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next track",
                    tint = visuals.primaryTextColor,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(
                  onClick = {
                    performTick()
                    triggerWaterSuctionClose(false)
                    onOpenNowPlaying()
                  },
                  modifier = Modifier.size(32.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.OpenInFull,
                    contentDescription = "Open Now Playing",
                    tint = visuals.activeContentColor,
                    modifier = Modifier.size(16.dp)
                  )
                }
              }
            }

            // 4-Row Video-Inspired Audio Vibe / Feature Mode Selector
            MusicDockFeatureMode.entries.forEachIndexed { modeIdx, mode ->
              val isModeSelected = selectedFeatureMode == mode
              val dynamicRowTint = lerp(mode.badgeColor, visuals.gradStart, 0.25f)
              val rowBg by animateColorAsState(
                targetValue = if (isModeSelected) {
                  dynamicRowTint.copy(alpha = if (visuals.isLightGlass) 0.18f else 0.26f)
                } else {
                  Color.Transparent
                },
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "feature_mode_row_bg_${mode.id}"
              )
              // Staggered spring cascade per row as the popup card opens / sucks in
              val rowStaggerProgress = remember(p, modeIdx, reducedMotion) {
                if (reducedMotion) 1f else {
                  val delayFrac = modeIdx * 0.07f
                  ((p - delayFrac) / (1f - delayFrac).coerceAtLeast(0.2f)).coerceIn(0f, 1f)
                }
              }
              val rowInteraction = remember { MutableInteractionSource() }
              val isRowPressed by rowInteraction.collectIsPressedAsState()
              val rowPressScale by animateFloatAsState(
                targetValue = if (isRowPressed) 0.965f else 1f,
                animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 600f),
                label = "feature_row_press_${mode.id}"
              )

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .graphicsLayer {
                    val s = (0.94f + 0.06f * rowStaggerProgress) * rowPressScale
                    scaleX = s
                    scaleY = s
                    alpha = (0.25f + 0.75f * rowStaggerProgress).coerceIn(0f, 1f)
                    translationY = (1f - rowStaggerProgress) * 18f
                  }
                  .clip(RoundedCornerShape(18.dp))
                  .background(rowBg)
                  .then(
                    if (isModeSelected) {
                      Modifier.border(
                        width = 1.dp,
                        color = dynamicRowTint.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(18.dp)
                      )
                    } else {
                      Modifier
                    }
                  )
                  .clickable(
                    interactionSource = rowInteraction,
                    indication = null
                  ) {
                    performTick()
                    selectedFeatureMode = mode
                    triggerWaterSuctionClose(false)
                    when (mode) {
                      MusicDockFeatureMode.PLAYING_VIBE -> {
                        if (!isPlaying) onPlayPauseClick()
                      }
                      MusicDockFeatureMode.CHILL_PAUSE -> {
                        if (isPlaying) onPlayPauseClick()
                      }
                      MusicDockFeatureMode.BASS_DND -> {
                        onFavoriteClick()
                      }
                      MusicDockFeatureMode.LYRICS_STANDBY -> {
                        if (currentSong != null) onOpenNowPlaying() else onOpenEqualizerOrStandby()
                      }
                    }
                  }
                  .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                // Colored circular status icon (Green / Amber Pause / Red / Silver) with glass rim
                val badgeScale by animateFloatAsState(
                  targetValue = if (isModeSelected) 1.08f else 1f,
                  animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 420f),
                  label = "feature_badge_scale_${mode.id}"
                )
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .graphicsLayer {
                      scaleX = badgeScale
                      scaleY = badgeScale
                    }
                    .clip(CircleShape)
                    .background(mode.badgeColor)
                    .border(1.dp, Color.White.copy(alpha = 0.42f), CircleShape),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = mode.badgeIcon,
                    contentDescription = null,
                    tint = if (mode == MusicDockFeatureMode.CHILL_PAUSE) Color(0xFF1E293B) else Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = mode.titleEn,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = if (isModeSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                      fontSize = 14.sp
                    ),
                    color = visuals.primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = mode.titleKm,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = visuals.secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                AnimatedVisibility(
                  visible = isModeSelected,
                  enter = if (reducedMotion) fadeIn(snap()) else scaleIn(spring(dampingRatio = 0.65f, stiffness = 450f)) + fadeIn(tween(150)),
                  exit = if (reducedMotion) fadeOut(snap()) else scaleOut(tween(120)) + fadeOut(tween(120))
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = mode.badgeColor,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }
        }
      }
    }

    // 2. CONTINUOUS SPRING-MORPHING LIQUID-GLASS BOTTOM BAR:
    val slideOffsetPx = with(density) { 28.dp.toPx() }
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(66.dp),
      contentAlignment = Alignment.Center
    ) {
      // ====================================================================
      // LAYER A: COLLAPSED 4-TAB LIQUID-GLASS BAR + DECOUPLED RIGHT VINYL PLAYER POD
      // All 4 tabs (Home, Search, Library, Profile) work purely as navigation tabs (with drag-to-scrub!).
      // The rightmost AURIX Vinyl Avatar Pod is a dedicated 5th trigger that morphs into the Split Mini-Player!
      // ====================================================================
      if (morphProgress < 0.995f) {
        val collapsedAlpha = (1f - morphProgress * 1.18f).coerceIn(0f, 1f)
        val collapsedScaleX = 1f - 0.05f * morphProgress
        val collapsedScaleY = 1f - 0.08f * morphProgress

        DynamicLiquidGlassContainer(
          visuals = visuals,
          shape = RoundedCornerShape(36.dp),
          cornerRadius = 36.dp,
          accentGlowAlpha = 0.24f * collapsedAlpha,
          modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
            .graphicsLayer {
              alpha = collapsedAlpha
              scaleX = collapsedScaleX
              scaleY = collapsedScaleY
            }
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            // Left 4-Tab Navigation Area with continuous sliding glass lens & finger drag-scrubbing
            BoxWithConstraints(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalTabScrub(
                  tabCount = tabs.size,
                  selectedIndex = selectedIndex,
                  onSelect = onSelect,
                  onTick = performTick
                )
            ) {
              val totalTabsW = maxWidth
              val slotW = if (tabs.isNotEmpty()) totalTabsW / tabs.size else totalTabsW

              // Continuous Spring-Sliding Liquid Glass Lens behind the active tab
              Box(
                modifier = Modifier
                  .width(slotW)
                  .fillMaxHeight()
                  .graphicsLayer {
                    translationX = slidingTabFloat * slotW.toPx()
                  }
                  .clip(RoundedCornerShape(26.dp))
                  .background(
                    Brush.verticalGradient(
                      colors = listOf(
                        Color.White.copy(alpha = if (visuals.isLightGlass) 0.55f else 0.18f),
                        visuals.lensChipFill
                      )
                    )
                  )
                  .border(
                    width = 1.dp,
                    brush = visuals.rimBrush,
                    shape = RoundedCornerShape(26.dp)
                  )
              )

              Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
              ) {
                tabs.forEachIndexed { index, tab ->
                  val isSelected = index == selectedIndex
                  val proximity = (1f - abs(slidingTabFloat - index)).coerceIn(0f, 1f)
                  val tint = lerp(visuals.inactiveContentColor, visuals.activeContentColor, proximity)
                  val tabScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.07f else 1f,
                    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.68f, stiffness = 420f),
                    label = "morph_collapsed_tab_scale_$index"
                  )
                  val iconLiftPx = with(density) { (-1.6f * proximity).dp.toPx() }

                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight()
                      .clip(RoundedCornerShape(26.dp))
                      .clickable(
                        enabled = !isMorphedSplit,
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                      ) {
                        if (index != selectedIndex) {
                          performTick()
                          onSelect(index)
                        }
                      }
                      .semantics {
                        role = Role.Tab
                        selected = isSelected
                        contentDescription = tab.label
                      }
                      .then(
                        if (!isMorphedSplit) Modifier.testTag("nav_tab_${tab.label.lowercase()}") else Modifier
                      ),
                    contentAlignment = Alignment.Center
                  ) {
                    Column(
                      modifier = Modifier.graphicsLayer {
                        scaleX = tabScale
                        scaleY = tabScale
                        translationY = iconLiftPx
                      },
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.Center
                    ) {
                      Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(20.dp)
                      )
                      Spacer(modifier = Modifier.height(2.dp))
                      Text(
                        text = tab.displayLabel,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }
            }

            // Dedicated Right Vinyl Mini-Player Trigger Pod ("AURIX + Spinning Vinyl + Progress Ring + Status Dot")
            val statusDotColor by animateColorAsState(
              targetValue = if (isPlaying) {
                MusicDockFeatureMode.PLAYING_VIBE.badgeColor
              } else {
                selectedFeatureMode.badgeColor
              },
              animationSpec = if (reducedMotion) snap() else tween(220),
              label = "morph_collapsed_status_dot_color"
            )

            Row(
              modifier = Modifier
                .fillMaxHeight()
                .clip(RoundedCornerShape(26.dp))
                .background(visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.14f else 0.20f))
                .border(
                  width = 1.dp,
                  brush = visuals.rimBrush,
                  shape = RoundedCornerShape(26.dp)
                )
                .clickable(enabled = !isMorphedSplit) {
                  performTick()
                  isMorphedSplit = true
                  showFeatureCard = true
                }
                .padding(horizontal = 9.dp)
                .testTag("morph_nav_vinyl_trigger_pod"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Column(horizontalAlignment = Alignment.End) {
                Text(
                  text = "AURIX",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 9.sp,
                    letterSpacing = 0.4.sp
                  ),
                  color = visuals.primaryTextColor
                )
                Text(
                  text = if (isPlaying) "LIVE" else "PLAYER",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp
                  ),
                  color = visuals.activeContentColor,
                  maxLines = 1
                )
              }

              Box(contentAlignment = Alignment.BottomEnd) {
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .graphicsLayer {
                      scaleX = vinylAbsorptionBounce
                      scaleY = vinylAbsorptionBounce
                    }
                    .drawBehind {
                      // Expanding Water-Absorption Splash Ripple Ring (`រលកទឹកពេលស្រូបចូល`)
                      if (splashVal > 0.01f) {
                        val rippleAlpha = (1f - splashVal).pow(1.35f).coerceIn(0f, 1f)
                        val baseR = size.minDimension * 0.5f
                        drawCircle(
                          color = visuals.activeContentColor.copy(alpha = 0.65f * rippleAlpha),
                          radius = baseR * (1f + 0.72f * splashVal),
                          style = Stroke(width = (2.8f * (1f - splashVal * 0.5f)).dp.toPx())
                        )
                        drawCircle(
                          color = Color.White.copy(alpha = 0.48f * rippleAlpha),
                          radius = baseR * (1f + 0.38f * splashVal),
                          style = Stroke(width = 1.5.dp.toPx())
                        )
                      }
                      // Circular Playback Progress Arc around the Vinyl Avatar
                      val strokePx = 2.dp.toPx()
                      drawArc(
                        color = visuals.activeContentColor.copy(alpha = 0.25f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                      )
                      drawArc(
                        color = visuals.activeContentColor,
                        startAngle = -90f,
                        sweepAngle = 360f * progressFraction,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                      )
                    }
                    .padding(2.5.dp)
                    .graphicsLayer {
                      rotationZ = if (isPlaying && !reducedMotion) vinylRotation else 0f
                    }
                    .clip(CircleShape)
                    .background(
                      Brush.sweepGradient(
                        colors = listOf(
                          visuals.gradStart.copy(alpha = 0.65f),
                          visuals.surfaceBase,
                          visuals.gradEnd.copy(alpha = 0.65f),
                          visuals.surfaceBase,
                          visuals.gradStart.copy(alpha = 0.65f)
                        )
                      )
                    ),
                  contentAlignment = Alignment.Center
                ) {
                  if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
                    SongArtwork(
                      song = currentSong,
                      modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape),
                      cornerRadius = 16.dp
                    )
                  } else {
                    Icon(
                      imageVector = Icons.Rounded.Album,
                      contentDescription = null,
                      tint = visuals.activeContentColor,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }

                // Live colored status dot at bottom-right of vinyl avatar (exact video detail!)
                Box(
                  modifier = Modifier
                    .size(11.dp)
                    .clip(CircleShape)
                    .background(visuals.surfaceBase)
                    .padding(1.8.dp)
                    .clip(CircleShape)
                    .background(statusDotColor)
                )
              }
            }
          }
        }
      }

      // ====================================================================
      // LAYER B: SPLIT FLOATING LIQUID-GLASS MINI-PLAYER DOCK MODE (00:02 - 00:04 of video!)
      // [Left Circular Collapse/Tab Orb] [Middle Circular AURIX Tray Orb] [Right Wide Mini-Player Pill]
      // ====================================================================
      if (morphProgress > 0.005f) {
        val splitAlpha = ((morphProgress - 0.05f) / 0.95f).coerceIn(0f, 1f)
        val invProgress = 1f - morphProgress
        val orbScale = 0.72f + 0.28f * morphProgress
        val pillScaleX = 0.82f + 0.18f * morphProgress
        val pillScaleY = 0.88f + 0.12f * morphProgress

        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // 1. Left Circular Liquid-Glass Button: Returns to the full 4-tab navigation bar with water-suction
          val activeTab = tabs.getOrElse(selectedIndex.coerceIn(0, tabs.lastIndex)) { tabs.first() }
          val leftOrbInteraction = remember { MutableInteractionSource() }
          val isLeftPressed by leftOrbInteraction.collectIsPressedAsState()
          val leftPressScale by animateFloatAsState(
            targetValue = if (isLeftPressed) 0.91f else 1f,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 550f),
            label = "morph_left_orb_press"
          )

          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            accentGlowAlpha = 0.24f * splitAlpha,
            modifier = Modifier
              .size(58.dp)
              .graphicsLayer {
                alpha = splitAlpha
                val s = orbScale * leftPressScale
                scaleX = s
                scaleY = s
                translationX = invProgress * slideOffsetPx * 1.1f
              }
              .clickable(
                enabled = isMorphedSplit,
                interactionSource = leftOrbInteraction,
                indication = null
              ) {
                performTick()
                triggerWaterSuctionClose(true)
              }
              .then(
                if (isMorphedSplit) Modifier.testTag("nav_tab_${activeTab.label.lowercase()}") else Modifier
              )
          ) {
            AnimatedContent(
              targetState = activeTab,
              transitionSpec = {
                if (reducedMotion) {
                  fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                  (scaleIn(initialScale = 0.75f, animationSpec = spring(dampingRatio = 0.68f, stiffness = 460f)) +
                    fadeIn(tween(150))) togetherWith
                    (scaleOut(targetScale = 0.75f, animationSpec = tween(120)) + fadeOut(tween(120)))
                }
              },
              label = "morph_left_orb_icon"
            ) { currentActiveTab ->
              Icon(
                imageVector = currentActiveTab.icon,
                contentDescription = currentActiveTab.label,
                tint = visuals.activeContentColor,
                modifier = Modifier.size(23.dp)
              )
            }
          }

          // 2. Middle Circular Liquid-Glass Button: Toggles the Quick-Tab & Feature Card (or cycles tab if card is open)
          val midOrbInteraction = remember { MutableInteractionSource() }
          val isMidPressed by midOrbInteraction.collectIsPressedAsState()
          val midPressScale by animateFloatAsState(
            targetValue = if (isMidPressed) 0.91f else 1f,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 550f),
            label = "morph_mid_orb_press"
          )

          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            accentGlowAlpha = 0.24f * splitAlpha,
            modifier = Modifier
              .size(58.dp)
              .graphicsLayer {
                alpha = splitAlpha
                val s = orbScale * midPressScale
                scaleX = s
                scaleY = s
                translationX = invProgress * slideOffsetPx * 0.45f
              }
              .clickable(
                enabled = isMorphedSplit,
                interactionSource = midOrbInteraction,
                indication = null
              ) {
                performTick()
                if (!showFeatureCard) {
                  showFeatureCard = true
                } else {
                  val nextIdx = (selectedIndex + 1) % tabs.size
                  onSelect(nextIdx)
                }
              }
              .testTag("morph_nav_cycle_tab_orb")
          ) {
            val activeTabLabel = activeTab.displayLabel
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Text(
                text = "AURIX",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Black,
                  fontSize = 10.sp,
                  letterSpacing = 0.6.sp
                ),
                color = visuals.primaryTextColor
              )
              AnimatedContent(
                targetState = activeTabLabel,
                transitionSpec = {
                  if (reducedMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                  } else {
                    (slideInVertically(spring(dampingRatio = 0.75f, stiffness = 450f)) { it / 2 } +
                      fadeIn(tween(150))) togetherWith
                      (slideOutVertically(tween(120)) { -it / 2 } + fadeOut(tween(110)))
                  }
                },
                label = "morph_mid_orb_label"
              ) { labelText ->
                Text(
                  text = labelText,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.sp
                  ),
                  color = visuals.activeContentColor,
                  maxLines = 1
                )
              }
            }
          }

          // 3. Right Wide Inline Liquid-Glass Mini-Player Pill
          val pillInteraction = remember { MutableInteractionSource() }
          val isPillPressed by pillInteraction.collectIsPressedAsState()
          val pillPressScale by animateFloatAsState(
            targetValue = if (isPillPressed) 0.97f else 1f,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.70f, stiffness = 520f),
            label = "morph_pill_press"
          )
          var horizontalSwipeAccum by remember { mutableFloatStateOf(0f) }

          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            borderWidth = 1.3.dp,
            accentGlowAlpha = 0.32f * splitAlpha,
            modifier = Modifier
              .weight(1f)
              .height(58.dp)
              .graphicsLayer {
                alpha = splitAlpha
                scaleX = pillScaleX * pillPressScale
                scaleY = pillScaleY * pillPressScale
                translationX = -invProgress * slideOffsetPx * 0.75f
              }
              .pointerInput(isMorphedSplit) {
                if (!isMorphedSplit) return@pointerInput
                detectHorizontalDragGestures(
                  onDragStart = { horizontalSwipeAccum = 0f },
                  onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    horizontalSwipeAccum += dragAmount
                  },
                  onDragEnd = {
                    val thresholdPx = 42.dp.toPx()
                    if (horizontalSwipeAccum <= -thresholdPx) {
                      performTick()
                      onNextTrackClick()
                    } else if (horizontalSwipeAccum >= thresholdPx) {
                      performTick()
                      onPreviousTrackClick()
                    }
                    horizontalSwipeAccum = 0f
                  }
                )
              }
              .clickable(
                enabled = isMorphedSplit,
                interactionSource = pillInteraction,
                indication = null
              ) {
                performTick()
                if (showFeatureCard) {
                  triggerWaterSuctionClose(false)
                } else {
                  showFeatureCard = true
                }
              }
              .testTag("morph_nav_mini_player_pill")
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // Spinning Album Art / Vinyl Avatar with Live Circular Progress Arc + Water-Absorption Splash Ring
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .graphicsLayer {
                    scaleX = vinylAbsorptionBounce
                    scaleY = vinylAbsorptionBounce
                  }
                  .drawBehind {
                    if (splashVal > 0.01f) {
                      val rippleAlpha = (1f - splashVal).pow(1.35f).coerceIn(0f, 1f)
                      val baseR = size.minDimension * 0.5f
                      drawCircle(
                        color = visuals.activeContentColor.copy(alpha = 0.72f * rippleAlpha),
                        radius = baseR * (1f + 0.85f * splashVal),
                        style = Stroke(width = (3.2f * (1f - splashVal * 0.5f)).dp.toPx())
                      )
                      drawCircle(
                        color = Color.White.copy(alpha = 0.55f * rippleAlpha),
                        radius = baseR * (1f + 0.42f * splashVal),
                        style = Stroke(width = 1.6.dp.toPx())
                      )
                    }
                    val strokePx = 2.dp.toPx()
                    drawArc(
                      color = visuals.activeContentColor.copy(alpha = 0.22f),
                      startAngle = -90f,
                      sweepAngle = 360f,
                      useCenter = false,
                      style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    drawArc(
                      color = visuals.activeContentColor,
                      startAngle = -90f,
                      sweepAngle = 360f * progressFraction,
                      useCenter = false,
                      style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                  }
                  .padding(2.5.dp)
                  .graphicsLayer {
                    rotationZ = if (isPlaying && !reducedMotion) vinylRotation else 0f
                  }
                  .clip(CircleShape)
                  .background(
                    Brush.sweepGradient(
                      colors = listOf(
                        visuals.gradStart,
                        Color(0xFF0F172A),
                        visuals.gradEnd,
                        Color(0xFF0F172A),
                        visuals.gradStart
                      )
                    )
                  )
                  .clickable(enabled = isMorphedSplit) {
                    performTick()
                    onOpenNowPlaying()
                  },
                contentAlignment = Alignment.Center
              ) {
                if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
                  SongArtwork(
                    song = currentSong,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape),
                    cornerRadius = 18.dp
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }

              // Song Title (opens Now Playing) & Mode Subtitle (toggles Feature Card with Water Suction)
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clickable(enabled = isMorphedSplit) {
                    performTick()
                    if (showFeatureCard) {
                      triggerWaterSuctionClose(false)
                    } else {
                      showFeatureCard = true
                    }
                  }
              ) {
                Text(
                  text = songTitle,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 15.sp
                  ),
                  color = visuals.primaryTextColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                AnimatedContent(
                  targetState = "${selectedFeatureMode.titleEn} · $songSubtitle",
                  transitionSpec = {
                    if (reducedMotion) {
                      fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                      (slideInVertically(spring(dampingRatio = 0.78f, stiffness = 420f)) { it / 2 } +
                        fadeIn(tween(180))) togetherWith
                        (slideOutVertically(tween(130)) { -it / 2 } + fadeOut(tween(110)))
                    }
                  },
                  label = "morph_pill_subtitle_transition"
                ) { subText ->
                  Text(
                    text = subText,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      lineHeight = 12.sp
                    ),
                    color = visuals.secondaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              // Right Colored Status / Play-Pause Button (Matches the yellow "||" / green badge in the video!)
              val targetBadgeColor = if (isPlaying) {
                MusicDockFeatureMode.PLAYING_VIBE.badgeColor
              } else {
                selectedFeatureMode.badgeColor
              }
              val activeBadgeColor by animateColorAsState(
                targetValue = targetBadgeColor,
                animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 380f),
                label = "morph_play_badge_color"
              )
              val badgeInteraction = remember { MutableInteractionSource() }
              val isBadgePressed by badgeInteraction.collectIsPressedAsState()
              val badgePressScale by animateFloatAsState(
                targetValue = if (isBadgePressed) 0.88f else 1f,
                animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.58f, stiffness = 600f),
                label = "morph_play_badge_press"
              )

              Box(
                modifier = Modifier
                  .size(36.dp)
                  .graphicsLayer {
                    scaleX = badgePressScale
                    scaleY = badgePressScale
                  }
                  .clip(CircleShape)
                  .background(activeBadgeColor)
                  .border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                  .clickable(
                    enabled = isMorphedSplit,
                    interactionSource = badgeInteraction,
                    indication = null
                  ) {
                    performTick()
                    onPlayPauseClick()
                    selectedFeatureMode = if (!isPlaying) {
                      MusicDockFeatureMode.PLAYING_VIBE
                    } else {
                      MusicDockFeatureMode.CHILL_PAUSE
                    }
                  }
                  .testTag("morph_nav_play_pause_badge"),
                contentAlignment = Alignment.Center
              ) {
                AnimatedContent(
                  targetState = isPlaying,
                  transitionSpec = {
                    if (reducedMotion) {
                      fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                      (scaleIn(initialScale = 0.65f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 500f)) +
                        fadeIn(tween(140))) togetherWith
                        (scaleOut(targetScale = 0.65f, animationSpec = tween(110)) + fadeOut(tween(110)))
                    }
                  },
                  label = "morph_play_pause_icon"
                ) { playingState ->
                  Icon(
                    imageVector = if (playingState) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playingState) "Pause" else "Play",
                    tint = if (targetBadgeColor == MusicDockFeatureMode.CHILL_PAUSE.badgeColor) {
                      Color(0xFF0F172A)
                    } else {
                      Color.White
                    },
                    modifier = Modifier.size(19.dp)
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

/**
 * ============================================================================
 * STYLE 2 (PHOTO 1, 5 & 8): ColorExpandingPillNavBar (Dynamic Liquid-Glass Edition)
 * ============================================================================
 * - Translucent dynamic liquid-glass rounded pill container.
 * - Supports both 1-tap selection AND horizontal finger-drag scrubbing across tabs!
 */
@Composable
fun ColorExpandingPillNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  val performTick = remember(view, haptic) {
    {
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
      }
      Unit
    }
  }

  val tabPalette = remember(visuals.gradStart, visuals.gradMid, visuals.gradEnd, visuals.dynamicPrimary) {
    listOf(
      lerp(Color(0xFF6366F1), visuals.gradStart, 0.58f),
      lerp(Color(0xFFEC4899), visuals.gradMid, 0.42f),
      lerp(Color(0xFFF59E0B), visuals.gradEnd, 0.38f),
      lerp(Color(0xFF06B6D4), visuals.dynamicPrimary, 0.45f)
    )
  }

  val safeSelectedIdx = selectedIndex.coerceIn(0, tabs.lastIndex)
  val activeTabAccent = tabPalette[safeSelectedIdx % tabPalette.size]
  val animatedPillAccent by animateColorAsState(
    targetValue = activeTabAccent,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 340f),
    label = "expanding_pill_live_accent"
  )

  val tabLefts = remember(tabs.size) { FloatArray(tabs.size) }
  val tabWidths = remember(tabs.size) { FloatArray(tabs.size) }
  var measureEpoch by remember { mutableIntStateOf(0) }

  val targetLeftPx = tabLefts.getOrElse(safeSelectedIdx) { 0f }
  val targetWidthPx = tabWidths.getOrElse(safeSelectedIdx) { 0f }

  val animatedLeftPx by animateFloatAsState(
    targetValue = targetLeftPx,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.76f, stiffness = 400f),
    label = "expanding_pill_sliding_x"
  )
  val animatedWidthPx by animateFloatAsState(
    targetValue = targetWidthPx,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f),
    label = "expanding_pill_sliding_w"
  )

  DynamicLiquidGlassContainer(
    visuals = visuals,
    shape = RoundedCornerShape(34.dp),
    cornerRadius = 34.dp,
    accentGlowAlpha = 0.24f,
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(66.dp)
      .horizontalTabScrub(
        tabCount = tabs.size,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        onTick = performTick
      )
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      if (animatedWidthPx > 1f) {
        val pillWidthDp = with(density) { animatedWidthPx.toDp() }
        Box(
          modifier = Modifier
            .width(pillWidthDp)
            .height(48.dp)
            .graphicsLayer {
              translationX = animatedLeftPx
            }
            .clip(CircleShape)
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  animatedPillAccent.copy(alpha = if (visuals.isLightGlass) 0.24f else 0.42f),
                  animatedPillAccent.copy(alpha = if (visuals.isLightGlass) 0.18f else 0.30f)
                )
              )
            )
            .border(
              width = 1.1.dp,
              brush = Brush.horizontalGradient(
                colors = listOf(
                  Color.White.copy(alpha = if (visuals.isLightGlass) 0.80f else 0.52f),
                  animatedPillAccent.copy(alpha = 0.72f)
                )
              ),
              shape = CircleShape
            )
        )
      }

      Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        tabs.forEachIndexed { index, tab ->
          val isSelected = index == safeSelectedIdx
          val tabAccent = tabPalette[index % tabPalette.size]
          val contentColor by animateColorAsState(
            targetValue = when {
              !isSelected -> visuals.inactiveContentColor
              visuals.isLightGlass -> lerp(tabAccent, Color(0xFF0F172A), 0.22f)
              else -> Color.White
            },
            animationSpec = if (reducedMotion) snap() else tween(180),
            label = "expanding_pill_fg_$index"
          )
          val iconScale by animateFloatAsState(
            targetValue = if (isSelected) 1.08f else 1f,
            animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 440f),
            label = "expanding_pill_icon_scale_$index"
          )

          Box(
            modifier = Modifier
              .height(48.dp)
              .onGloballyPositioned { coords ->
                val lx = coords.positionInParent().x
                val lw = coords.size.width.toFloat()
                if (abs(tabLefts[index] - lx) > 0.5f || abs(tabWidths[index] - lw) > 0.5f) {
                  tabLefts[index] = lx
                  tabWidths[index] = lw
                  measureEpoch++
                }
              }
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
              ) {
                if (index != selectedIndex) {
                  performTick()
                  onSelect(index)
                }
              }
              .padding(horizontal = if (isSelected) 16.dp else 14.dp)
              .semantics {
                role = Role.Tab
                selected = isSelected
                contentDescription = tab.label
              }
              .testTag("nav_tab_${tab.label.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                  .size(22.dp)
                  .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                  }
              )
              AnimatedVisibility(
                visible = isSelected,
                enter = if (reducedMotion) {
                  fadeIn(snap())
                } else {
                  expandHorizontally(
                    animationSpec = spring(
                      dampingRatio = 0.78f,
                      stiffness = 420f
                    )
                  ) + fadeIn(tween(180))
                },
                exit = if (reducedMotion) {
                  fadeOut(snap())
                } else {
                  shrinkHorizontally(
                    animationSpec = spring(
                      dampingRatio = 0.85f,
                      stiffness = 480f
                    )
                  ) + fadeOut(tween(120))
                }
              ) {
                Text(
                  text = tab.displayLabel,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                  ),
                  color = contentColor,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * ============================================================================
 * STYLE 3 (PHOTO 3 & 6): MonoSplitCapsuleNavBar (Dynamic Liquid-Glass Edition)
 * ============================================================================
 */
@Composable
fun MonoSplitCapsuleNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  onQuickPlayerClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  val performTick = remember(view, haptic) {
    {
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
      }
      Unit
    }
  }

  val mainTabs = if (tabs.size >= 4) tabs.subList(0, 3) else tabs
  val rightOrbTab = if (tabs.size >= 4) tabs[3] else null
  val isRightOrbSelected = rightOrbTab != null && selectedIndex == 3

  val activeChipBg = if (visuals.isLightGlass) {
    Color.White.copy(alpha = 0.88f)
  } else {
    visuals.gradStart.copy(alpha = 0.38f)
  }
  val activeChipFg = if (visuals.isLightGlass) {
    lerp(visuals.gradStart, Color(0xFF0F172A), 0.25f)
  } else {
    Color.White
  }

  val tabLefts = remember(mainTabs.size) { FloatArray(mainTabs.size) }
  val tabWidths = remember(mainTabs.size) { FloatArray(mainTabs.size) }
  var measureEpoch by remember { mutableIntStateOf(0) }
  val activeMainIdx = selectedIndex.takeIf { it in mainTabs.indices } ?: 0

  val targetChipX = tabLefts.getOrElse(activeMainIdx) { 0f }
  val targetChipW = tabWidths.getOrElse(activeMainIdx) { 0f }
  val animatedChipX by animateFloatAsState(
    targetValue = targetChipX,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.76f, stiffness = 410f),
    label = "mono_split_sliding_x"
  )
  val animatedChipW by animateFloatAsState(
    targetValue = targetChipW,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 430f),
    label = "mono_split_sliding_w"
  )
  val mainChipAlpha by animateFloatAsState(
    targetValue = if (selectedIndex in mainTabs.indices) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "mono_split_chip_alpha"
  )

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = CircleShape,
      cornerRadius = 31.dp,
      accentGlowAlpha = 0.24f,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .horizontalTabScrub(
          tabCount = mainTabs.size,
          selectedIndex = selectedIndex,
          onSelect = onSelect,
          onTick = performTick
        )
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.CenterStart
      ) {
        if (animatedChipW > 1f && mainChipAlpha > 0.01f) {
          val chipWidthDp = with(density) { animatedChipW.toDp() }
          Box(
            modifier = Modifier
              .width(chipWidthDp)
              .fillMaxHeight()
              .graphicsLayer {
                translationX = animatedChipX
                alpha = mainChipAlpha
              }
              .clip(CircleShape)
              .background(activeChipBg)
              .border(
                width = 1.dp,
                brush = visuals.rimBrush,
                shape = CircleShape
              )
          )
        }

        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          mainTabs.forEachIndexed { index, tab ->
            val isSelected = index == selectedIndex
            val chipFg by animateColorAsState(
              targetValue = if (isSelected) activeChipFg else visuals.inactiveContentColor,
              animationSpec = if (reducedMotion) snap() else tween(180),
              label = "mono_split_chip_fg_$index"
            )
            val iconScale by animateFloatAsState(
              targetValue = if (isSelected) 1.08f else 1f,
              animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 440f),
              label = "mono_split_icon_scale_$index"
            )

            Box(
              modifier = Modifier
                .fillMaxHeight()
                .onGloballyPositioned { coords ->
                  val lx = coords.positionInParent().x
                  val lw = coords.size.width.toFloat()
                  if (abs(tabLefts[index] - lx) > 0.5f || abs(tabWidths[index] - lw) > 0.5f) {
                    tabLefts[index] = lx
                    tabWidths[index] = lw
                    measureEpoch++
                  }
                }
                .clip(CircleShape)
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null
                ) {
                  if (index != selectedIndex) {
                    performTick()
                    onSelect(index)
                  }
                }
                .padding(horizontal = if (isSelected) 16.dp else 14.dp)
                .semantics {
                  role = Role.Tab
                  selected = isSelected
                  contentDescription = tab.label
                }
                .testTag("nav_tab_${tab.label.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
              ) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = null,
                  tint = chipFg,
                  modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer {
                      scaleX = iconScale
                      scaleY = iconScale
                    }
                )
                AnimatedVisibility(
                  visible = isSelected,
                  enter = if (reducedMotion) {
                    fadeIn(snap())
                  } else {
                    expandHorizontally(
                      animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
                    ) + fadeIn(tween(160))
                  },
                  exit = if (reducedMotion) {
                    fadeOut(snap())
                  } else {
                    shrinkHorizontally(
                      animationSpec = spring(dampingRatio = 0.85f, stiffness = 480f)
                    ) + fadeOut(tween(120))
                  }
                ) {
                  Text(
                    text = tab.displayLabel,
                    style = MaterialTheme.typography.labelLarge.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 13.sp
                    ),
                    color = chipFg,
                    maxLines = 1,
                    softWrap = false
                  )
                }
              }
            }
          }
        }
      }
    }

    if (rightOrbTab != null) {
      val orbFg by animateColorAsState(
        targetValue = if (isRightOrbSelected) activeChipFg else visuals.inactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "mono_split_orb_fg"
      )
      val orbScale by animateFloatAsState(
        targetValue = if (isRightOrbSelected) 1.06f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "mono_split_orb_scale"
      )
      val orbFillBrush = remember(isRightOrbSelected, visuals.glassFillBrush, visuals.gradStart, visuals.gradEnd) {
        if (isRightOrbSelected) {
          Brush.linearGradient(
            colors = listOf(
              visuals.gradStart.copy(alpha = 0.62f),
              visuals.gradEnd.copy(alpha = 0.48f)
            )
          )
        } else {
          visuals.glassFillBrush
        }
      }
      DynamicLiquidGlassContainer(
        visuals = visuals,
        shape = CircleShape,
        cornerRadius = 30.dp,
        borderWidth = if (isRightOrbSelected) 1.5.dp else 1.1.dp,
        customFillBrush = orbFillBrush,
        accentGlowAlpha = if (isRightOrbSelected) 0.35f else 0.22f,
        modifier = Modifier
          .size(60.dp)
          .graphicsLayer {
            scaleX = orbScale
            scaleY = orbScale
          }
          .clickable {
            performTick()
            onSelect(3)
          }
          .semantics {
            role = Role.Tab
            selected = isRightOrbSelected
            contentDescription = rightOrbTab.label
          }
          .testTag("nav_tab_${rightOrbTab.label.lowercase()}")
      ) {
        Icon(
          imageVector = rightOrbTab.icon,
          contentDescription = null,
          tint = orbFg,
          modifier = Modifier.size(22.dp)
        )
      }
    }
  }
}

/**
 * ============================================================================
 * STYLE 4 (PHOTO 2 — "Photo Edit / Studio Priority"): CenterStudioNavBar (Dynamic Liquid-Glass Edition)
 * ============================================================================
 */
@Composable
fun CenterStudioNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  onCenterClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  val leftTabs = tabs.take(2)
  val rightTabs = if (tabs.size > 2) tabs.drop(2) else emptyList()

  val slotLefts = remember(tabs.size) { FloatArray(tabs.size) }
  val slotWidths = remember(tabs.size) { FloatArray(tabs.size) }
  var measureEpoch by remember { mutableIntStateOf(0) }
  val safeSelectedIdx = selectedIndex.coerceIn(0, tabs.lastIndex)

  val targetSlotX = slotLefts.getOrElse(safeSelectedIdx) { 0f }
  val targetSlotW = slotWidths.getOrElse(safeSelectedIdx) { 0f }
  val animatedSlotX by animateFloatAsState(
    targetValue = targetSlotX,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.76f, stiffness = 400f),
    label = "studio_sliding_lens_x"
  )
  val animatedSlotW by animateFloatAsState(
    targetValue = targetSlotW,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 420f),
    label = "studio_sliding_lens_w"
  )

  val centerInteraction = remember { MutableInteractionSource() }
  val isCenterPressed by centerInteraction.collectIsPressedAsState()
  val centerPressScale by animateFloatAsState(
    targetValue = if (isCenterPressed) 0.91f else if (isPlaying) 1.04f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.62f, stiffness = 480f),
    label = "center_studio_squircle_scale"
  )

  DynamicLiquidGlassContainer(
    visuals = visuals,
    shape = RoundedCornerShape(38.dp),
    cornerRadius = 38.dp,
    borderWidth = 1.2.dp,
    accentGlowAlpha = 0.25f,
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 384.dp)
      .height(72.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp),
      contentAlignment = Alignment.CenterStart
    ) {
      if (animatedSlotW > 1f) {
        val slotWidthDp = with(density) { animatedSlotW.toDp() }
        Box(
          modifier = Modifier
            .width(slotWidthDp)
            .fillMaxHeight()
            .padding(vertical = 7.dp)
            .graphicsLayer {
              translationX = animatedSlotX
            }
            .clip(RoundedCornerShape(22.dp))
            .background(visuals.lensChipFill)
            .border(
              width = 1.dp,
              brush = visuals.rimBrush,
              shape = RoundedCornerShape(22.dp)
            )
        )
      }

      Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        leftTabs.forEachIndexed { idx, tab ->
          StudioTabSlot(
            tab = tab,
            isSelected = safeSelectedIdx == idx,
            visuals = visuals,
            reducedMotion = reducedMotion,
            onMeasured = { lx, lw ->
              if (abs(slotLefts[idx] - lx) > 0.5f || abs(slotWidths[idx] - lw) > 0.5f) {
                slotLefts[idx] = lx
                slotWidths[idx] = lw
                measureEpoch++
              }
            },
            onClick = {
              runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
              }
              onSelect(idx)
            },
            modifier = Modifier.weight(1f)
          )
        }

        Box(
          modifier = Modifier
            .padding(horizontal = 4.dp)
            .width(68.dp)
            .height(50.dp)
            .graphicsLayer {
              scaleX = centerPressScale
              scaleY = centerPressScale
            }
            .clip(RoundedCornerShape(24.dp))
            .background(
              Brush.linearGradient(
                colors = listOf(
                  visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.88f else 0.76f),
                  visuals.gradMid.copy(alpha = if (visuals.isLightGlass) 0.80f else 0.62f),
                  visuals.gradEnd.copy(alpha = if (visuals.isLightGlass) 0.88f else 0.76f)
                )
              )
            )
            .border(
              width = 1.2.dp,
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.White.copy(alpha = 0.70f),
                  visuals.gradStart.copy(alpha = 0.35f)
                )
              ),
              shape = RoundedCornerShape(24.dp)
            )
            .clickable(
              interactionSource = centerInteraction,
              indication = null
            ) {
              runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
              }
              onCenterClick()
            }
            .testTag("center_studio_action_button"),
          contentAlignment = Alignment.Center
        ) {
          AnimatedContent(
            targetState = isPlaying,
            transitionSpec = {
              if (reducedMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
              } else {
                (scaleIn(initialScale = 0.70f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 460f)) +
                  fadeIn(tween(150))) togetherWith
                  (scaleOut(targetScale = 0.70f, animationSpec = tween(120)) + fadeOut(tween(110)))
              }
            },
            label = "center_studio_icon_anim"
          ) { playing ->
            Icon(
              imageVector = when {
                playing -> Icons.Rounded.GraphicEq
                currentSong != null -> Icons.Rounded.PlayArrow
                else -> Icons.Rounded.AutoAwesome
              },
              contentDescription = "Studio Now Playing",
              tint = Color.White,
              modifier = Modifier.size(24.dp)
            )
          }
        }

        rightTabs.forEachIndexed { offset, tab ->
          val actualIdx = offset + 2
          StudioTabSlot(
            tab = tab,
            isSelected = safeSelectedIdx == actualIdx,
            visuals = visuals,
            reducedMotion = reducedMotion,
            onMeasured = { lx, lw ->
              if (abs(slotLefts[actualIdx] - lx) > 0.5f || abs(slotWidths[actualIdx] - lw) > 0.5f) {
                slotLefts[actualIdx] = lx
                slotWidths[actualIdx] = lw
                measureEpoch++
              }
            },
            onClick = {
              runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
              }
              onSelect(actualIdx)
            },
            modifier = Modifier.weight(1f)
          )
        }
      }
    }
  }
}

@Composable
private fun StudioTabSlot(
  tab: TabItem,
  isSelected: Boolean,
  visuals: DynamicNavGlassVisuals,
  reducedMotion: Boolean,
  onMeasured: (left: Float, width: Float) -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tint by animateColorAsState(
    targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "studio_slot_tint_${tab.label}"
  )
  val iconScale by animateFloatAsState(
    targetValue = if (isSelected) 1.09f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 430f),
    label = "studio_slot_scale_${tab.label}"
  )
  Box(
    modifier = modifier
      .fillMaxHeight()
      .onGloballyPositioned { coords ->
        onMeasured(coords.positionInParent().x, coords.size.width.toFloat())
      }
      .padding(vertical = 6.dp, horizontal = 2.dp)
      .clip(RoundedCornerShape(20.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
      )
      .semantics {
        role = Role.Tab
        selected = isSelected
        contentDescription = tab.label
      }
      .testTag("nav_tab_${tab.label.lowercase()}"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      modifier = Modifier.graphicsLayer {
        scaleX = iconScale
        scaleY = iconScale
      },
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = tab.icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp)
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = tab.displayLabel,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * ============================================================================
 * STYLE 5 (PHOTO 6 — "Qine Design Connected Squircle Bubbles"): ModularBubbleNavBar (Dynamic Liquid-Glass Edition)
 * ============================================================================
 */
@Composable
fun ModularBubbleNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  onAccentBubbleClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )
  val dynamicAccentGold = lerp(Color(0xFFFBBF24), visuals.gradStart, 0.52f)

  val performTick = remember(view, haptic) {
    {
      runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
      }
      Unit
    }
  }

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
        .horizontalTabScrub(
          tabCount = tabs.size,
          selectedIndex = selectedIndex,
          onSelect = onSelect,
          onTick = performTick
        ),
      horizontalArrangement = Arrangement.spacedBy(5.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEachIndexed { index, tab ->
        val isSelected = index == selectedIndex
        val cornerRadius by animateDpAsState(
          targetValue = if (isSelected) 20.dp else 26.dp,
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 400f),
          label = "bubble_corner_$index"
        )
        val bubbleWeight by animateFloatAsState(
          targetValue = if (isSelected) 1.24f else 1f,
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.74f, stiffness = 380f),
          label = "bubble_weight_$index"
        )
        val bubbleScale by animateFloatAsState(
          targetValue = if (isSelected) 1.04f else 1f,
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 420f),
          label = "bubble_scale_$index"
        )
        val bubbleLiftPx = with(density) { (if (isSelected && !reducedMotion) (-2.5).dp else 0.dp).toPx() }
        val fg by animateColorAsState(
          targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
          animationSpec = if (reducedMotion) snap() else tween(180),
          label = "bubble_fg_$index"
        )

        val bubbleFillBrush = remember(isSelected, visuals.glassFillBrush, visuals.gradStart, visuals.gradEnd, visuals.isLightGlass) {
          if (isSelected) {
            Brush.linearGradient(
              colors = listOf(
                visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.36f else 0.48f),
                visuals.gradEnd.copy(alpha = if (visuals.isLightGlass) 0.26f else 0.36f)
              )
            )
          } else {
            visuals.glassFillBrush
          }
        }

        DynamicLiquidGlassContainer(
          visuals = visuals,
          shape = RoundedCornerShape(cornerRadius),
          cornerRadius = cornerRadius,
          borderWidth = if (isSelected) 1.5.dp else 1.dp,
          customFillBrush = bubbleFillBrush,
          accentGlowAlpha = if (isSelected) 0.34f else 0.16f,
          modifier = Modifier
            .weight(bubbleWeight.coerceAtLeast(0.5f))
            .fillMaxHeight()
            .graphicsLayer {
              scaleX = bubbleScale
              scaleY = bubbleScale
              translationY = bubbleLiftPx
            }
            .clickable {
              if (index != selectedIndex) {
                performTick()
                onSelect(index)
              }
            }
            .semantics {
              role = Role.Tab
              selected = isSelected
              contentDescription = tab.label
            }
            .testTag("nav_tab_${tab.label.lowercase()}")
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(21.dp)
            )
            AnimatedVisibility(
              visible = isSelected,
              enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(160)) + scaleIn(spring(dampingRatio = 0.72f, stiffness = 420f)),
              exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(110))
            ) {
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  text = tab.displayLabel,
                  fontSize = 10.sp,
                  lineHeight = 11.sp,
                  fontWeight = FontWeight.Bold,
                  color = fg,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }

    // 5th Dynamic Music-Theme / Gold Liquid-Glass Quick-Play Squircle Bubble
    val playBubbleBrush = remember(dynamicAccentGold, visuals.gradEnd) {
      Brush.linearGradient(
        colors = listOf(
          dynamicAccentGold.copy(alpha = 0.86f),
          lerp(dynamicAccentGold, visuals.gradEnd, 0.45f).copy(alpha = 0.78f)
        )
      )
    }
    val playInteraction = remember { MutableInteractionSource() }
    val isPlayPressed by playInteraction.collectIsPressedAsState()
    val playPressScale by animateFloatAsState(
      targetValue = if (isPlayPressed) 0.90f else 1f,
      animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.62f, stiffness = 550f),
      label = "bubble_play_press_scale"
    )

    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = RoundedCornerShape(22.dp),
      cornerRadius = 22.dp,
      borderWidth = 1.3.dp,
      customFillBrush = playBubbleBrush,
      accentGlowAlpha = 0.36f,
      modifier = Modifier
        .size(60.dp)
        .graphicsLayer {
          scaleX = playPressScale
          scaleY = playPressScale
        }
        .clickable(
          interactionSource = playInteraction,
          indication = null
        ) {
          performTick()
          onAccentBubbleClick()
        }
        .testTag("bubble_dock_play_action")
    ) {
      AnimatedContent(
        targetState = isPlaying,
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(snap()) togetherWith fadeOut(snap())
          } else {
            (scaleIn(initialScale = 0.68f, animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f)) +
              fadeIn(tween(140))) togetherWith
              (scaleOut(targetScale = 0.68f, animationSpec = tween(110)) + fadeOut(tween(110)))
          }
        },
        label = "bubble_dock_play_icon"
      ) { playing ->
        Icon(
          imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (playing) "Pause" else "Play",
          tint = if (dynamicAccentGold.luminance() > 0.55f) Color(0xFF0F172A) else Color.White,
          modifier = Modifier.size(24.dp)
        )
      }
    }
  }
}
