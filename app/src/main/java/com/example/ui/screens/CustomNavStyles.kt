package com.example.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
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
import androidx.compose.ui.unit.sp
import com.example.model.Song
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.aurixGlassHazeStyle
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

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
    gradStart.copy(alpha = 0.22f)
  } else {
    gradStart.copy(alpha = 0.30f)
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
 * Renders:
 * 1. Real backdrop blur via `LocalAurixHazeState` (`hazeChild`) when available on Android 12+
 * 2. Translucent dynamic music-theme glass fill + top specular refraction sheen + chromatic edge rim
 * 3. Soft floating ambient drop shadow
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
 * Unified entry point for all 7 AURIX Navigation Bar styles:
 * Every single navigation style is built with Dynamic Liquid-Glass that adapts live to:
 * - Current Song Album Art palette (`ambientColors` + `MaterialTheme.colorScheme.primary`)
 * - System / Light / Dark / AMOLED mode
 * - Selected `LiquidGlassNavTheme` (`App Theme`, `Ocean`, `Sunset`, `Aurora`, `Midnight`, `Sakura`)
 * - Selected `glassBlurPx` frost & refraction strength (0..40px)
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
  hasLyrics: Boolean = false,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null,
  glassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  glassBlurPx: Float = 22f,
  commitOnDrag: Boolean = false,
  onPlayPauseClick: () -> Unit = {},
  onNextTrackClick: () -> Unit = {},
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
        hasLyrics = hasLyrics,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        onPlayPauseClick = onPlayPauseClick,
        onNextTrackClick = onNextTrackClick,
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

/**
 * ============================================================================
 * STYLE 1 (VIDEO REPLICA FOR MUSIC APP): MorphingMiniPlayerNavBar
 * ============================================================================
 * Full 4-tab Liquid-Glass bar with vinyl badge that morphs into a floating Quick-Play /
 * Mood glass card & split inline Liquid-Glass Mini-Player dock!
 * - Synchronized with Dynamic Album Art Theme, System App Theme, and Liquid Glass Themes.
 */
@Composable
fun MorphingMiniPlayerNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  hasLyrics: Boolean,
  reducedMotion: Boolean,
  ambientColors: Pair<Color, Color>?,
  darkThemeOverride: Boolean?,
  glassThemeId: String,
  glassBlurPx: Float,
  onPlayPauseClick: () -> Unit,
  onNextTrackClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onOpenNowPlaying: () -> Unit,
  onOpenEqualizerOrStandby: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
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
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else false
        if (!ok) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      Unit
    }
  }

  // Track whether the dock is morphed into the Split Mini-Player + Feature Card state (like the video)
  var isMorphedSplit by remember { mutableStateOf(false) }
  var showFeatureCard by remember { mutableStateOf(false) }
  var selectedFeatureMode by remember(isPlaying) {
    mutableStateOf(
      if (isPlaying) MusicDockFeatureMode.PLAYING_VIBE else MusicDockFeatureMode.CHILL_PAUSE
    )
  }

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

  val songTitle = currentSong?.title?.takeIf { it.isNotBlank() } ?: "AURIX Music"
  val songSubtitle = currentSong?.artist?.takeIf { it.isNotBlank() } ?: selectedFeatureMode.titleEn

  Column(
    modifier = modifier
      .fillMaxWidth(0.94f)
      .widthIn(max = 392.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 1. FLOATING LIQUID-GLASS FEATURE MODE POPUP CARD (Exact spring pop-up card from the video!)
    AnimatedVisibility(
      visible = isMorphedSplit && showFeatureCard,
      enter = if (reducedMotion) {
        fadeIn(snap())
      } else {
        slideInVertically(
          animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
        ) { fullH -> (fullH * 0.45f).toInt() } +
          scaleIn(
            initialScale = 0.88f,
            transformOrigin = TransformOrigin(0.75f, 1f),
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
          ) +
          fadeIn(tween(180))
      },
      exit = if (reducedMotion) {
        fadeOut(snap())
      } else {
        slideOutVertically(
          animationSpec = tween(190, easing = FastOutSlowInEasing)
        ) { fullH -> (fullH * 0.35f).toInt() } +
          scaleOut(
            targetScale = 0.90f,
            transformOrigin = TransformOrigin(0.75f, 1f),
            animationSpec = tween(180, easing = FastOutSlowInEasing)
          ) +
          fadeOut(tween(150))
      }
    ) {
      DynamicLiquidGlassContainer(
        visuals = visuals,
        shape = RoundedCornerShape(28.dp),
        cornerRadius = 28.dp,
        accentGlowAlpha = 0.26f,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("morph_nav_feature_card")
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          MusicDockFeatureMode.entries.forEach { mode ->
            val isModeSelected = selectedFeatureMode == mode
            val dynamicRowTint = lerp(mode.badgeColor, visuals.gradStart, 0.25f)
            val rowBg by animateColorAsState(
              targetValue = if (isModeSelected) {
                dynamicRowTint.copy(alpha = if (visuals.isLightGlass) 0.18f else 0.24f)
              } else {
                Color.Transparent
              },
              animationSpec = if (reducedMotion) snap() else tween(180),
              label = "feature_mode_row_bg_${mode.id}"
            )

            Row(
              modifier = Modifier
                .fillMaxWidth()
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
                .clickable {
                  performTick()
                  selectedFeatureMode = mode
                  showFeatureCard = false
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
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(mode.badgeColor)
                  .border(1.dp, Color.White.copy(alpha = 0.38f), CircleShape),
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

              if (isModeSelected) {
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

    // 2. MORPHING LIQUID-GLASS BOTTOM BAR:
    // Smoothly transitions between:
    // - Collapsed 4-Tab Liquid-Glass Bar (with active glass lens + vinyl status badge on the right)
    // - Split Floating Liquid-Glass Mini-Player Dock:
    //   [Circular Glass Tab Orb] [Circular Glass AURIX/Next Orb] [Wide Liquid-Glass Mini-Player Pill]
    AnimatedContent(
      targetState = isMorphedSplit,
      transitionSpec = {
        if (reducedMotion) {
          fadeIn(snap()) togetherWith fadeOut(snap())
        } else {
          (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.94f,
              animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)
            )) togetherWith
            (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
              scaleOut(targetScale = 0.95f, animationSpec = tween(150)))
        }
      },
      label = "morph_nav_bar_state"
    ) { splitMode ->
      if (splitMode) {
        // ====================================================================
        // SPLIT FLOATING LIQUID-GLASS MINI-PLAYER DOCK MODE (Matches 00:02 - 00:04 of video!)
        // [Bell/Tab Glass Circle] [AURIX/Vinyl Glass Circle] [Wide Glass Mini-Player Pill]
        // ====================================================================
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Left Circular Liquid-Glass Button: Collapses back to full 4-tab navigation bar
          val activeTab = tabs.getOrElse(selectedIndex.coerceIn(0, tabs.lastIndex)) { tabs.first() }
          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            accentGlowAlpha = 0.22f,
            modifier = Modifier
              .size(58.dp)
              .clickable {
                performTick()
                showFeatureCard = false
                isMorphedSplit = false
              }
              .testTag("nav_tab_${activeTab.label.lowercase()}")
          ) {
            Icon(
              imageVector = activeTab.icon,
              contentDescription = activeTab.label,
              tint = visuals.activeContentColor,
              modifier = Modifier.size(23.dp)
            )
          }

          // Middle Circular Liquid-Glass Button: Cycles tabs ("nutmag" circle in video -> "AURIX" glass orb)
          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            accentGlowAlpha = 0.22f,
            modifier = Modifier
              .size(58.dp)
              .clickable {
                performTick()
                val nextIdx = (selectedIndex + 1) % tabs.size
                onSelect(nextIdx)
              }
              .testTag("morph_nav_cycle_tab_orb")
          ) {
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
              Text(
                text = tabs.getOrNull((selectedIndex + 1) % tabs.size)?.displayLabel ?: "Next",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 8.sp
                ),
                color = visuals.activeContentColor,
                maxLines = 1
              )
            }
          }

          // Right Wide Inline Liquid-Glass Mini-Player Pill (Spinning Vinyl Avatar + Song Title/Mode + Live Status Action Badge)
          DynamicLiquidGlassContainer(
            visuals = visuals,
            shape = CircleShape,
            cornerRadius = 29.dp,
            borderWidth = 1.3.dp,
            accentGlowAlpha = 0.30f,
            modifier = Modifier
              .weight(1f)
              .height(58.dp)
              .clickable {
                performTick()
                showFeatureCard = !showFeatureCard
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
              // Spinning Album Art / Vinyl Avatar with dynamic theme ring
              Box(
                modifier = Modifier
                  .size(40.dp)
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
                  .border(1.2.dp, visuals.rimBrush, CircleShape)
                  .clickable {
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
                    cornerRadius = 20.dp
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

              // Song Title & Current Feature Mode Subtitle
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clickable {
                    performTick()
                    if (currentSong != null) onOpenNowPlaying() else showFeatureCard = !showFeatureCard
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
                Text(
                  text = "${selectedFeatureMode.titleEn} · $songSubtitle",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                  ),
                  color = visuals.secondaryTextColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              // Right Colored Status / Play-Pause Button (Matches the yellow "||" button in the video!)
              val activeBadgeColor = if (isPlaying) {
                MusicDockFeatureMode.PLAYING_VIBE.badgeColor
              } else {
                selectedFeatureMode.badgeColor
              }
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(activeBadgeColor)
                  .border(1.dp, Color.White.copy(alpha = 0.45f), CircleShape)
                  .clickable {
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
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = if (activeBadgeColor == MusicDockFeatureMode.CHILL_PAUSE.badgeColor) {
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
      } else {
        // ====================================================================
        // COLLAPSED 4-TAB LIQUID-GLASS BAR WITH RIGHT MINI-VINYL STATUS AVATAR (00:05 of video)
        // ====================================================================
        DynamicLiquidGlassContainer(
          visuals = visuals,
          shape = RoundedCornerShape(36.dp),
          cornerRadius = 36.dp,
          accentGlowAlpha = 0.24f,
          modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            tabs.forEachIndexed { index, tab ->
              val isSelected = index == selectedIndex
              val isRightmostAvatarTab = index == tabs.lastIndex
              val tint by animateColorAsState(
                targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "morph_tab_tint_$index"
              )
              val tabGlassFill by animateColorAsState(
                targetValue = if (isSelected) visuals.lensChipFill else Color.Transparent,
                animationSpec = if (reducedMotion) snap() else tween(200),
                label = "morph_tab_lens_fill_$index"
              )

              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(28.dp))
                  .background(tabGlassFill)
                  .then(
                    if (isSelected) {
                      Modifier.border(
                        width = 1.dp,
                        brush = visuals.rimBrush,
                        shape = RoundedCornerShape(28.dp)
                      )
                    } else {
                      Modifier
                    }
                  )
                  .clickable {
                    performTick()
                    if (isRightmostAvatarTab) {
                      // Tapping the 4th vinyl badge tab selects it AND morphs the bar into the floating Mini-Player Split Dock!
                      onSelect(index)
                      isMorphedSplit = true
                      showFeatureCard = true
                    } else {
                      onSelect(index)
                    }
                  }
                  .semantics {
                    role = Role.Tab
                    selected = isSelected
                    contentDescription = tab.label
                  }
                  .testTag("nav_tab_${tab.label.lowercase()}"),
                contentAlignment = Alignment.Center
              ) {
                if (isRightmostAvatarTab) {
                  // Rightmost slot displays the AURIX Vinyl Mini-Player Avatar + Live Status Dot (like "nutmag + avatar + yellow dot" in video!)
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = "AURIX",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Black,
                          fontSize = 9.sp
                        ),
                        color = if (isSelected) visuals.activeContentColor else visuals.primaryTextColor
                      )
                      Text(
                        text = tab.displayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 9.sp
                        ),
                        color = tint,
                        maxLines = 1
                      )
                    }

                    Box(contentAlignment = Alignment.BottomEnd) {
                      Box(
                        modifier = Modifier
                          .size(34.dp)
                          .graphicsLayer {
                            rotationZ = if (isPlaying && !reducedMotion) vinylRotation else 0f
                          }
                          .clip(CircleShape)
                          .border(
                            width = if (isSelected) 1.6.dp else 1.1.dp,
                            brush = visuals.rimBrush,
                            shape = CircleShape
                          )
                          .background(
                            Brush.sweepGradient(
                              colors = listOf(
                                visuals.gradStart.copy(alpha = 0.55f),
                                visuals.surfaceBase,
                                visuals.gradEnd.copy(alpha = 0.55f),
                                visuals.surfaceBase,
                                visuals.gradStart.copy(alpha = 0.55f)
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
                            cornerRadius = 17.dp
                          )
                        } else {
                          Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                          )
                        }
                      }

                      // Colored status indicator dot at bottom-right of vinyl avatar (matches the video!)
                      val statusDotColor = if (isPlaying) {
                        MusicDockFeatureMode.PLAYING_VIBE.badgeColor
                      } else {
                        selectedFeatureMode.badgeColor
                      }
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
                } else {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                  ) {
                    Icon(
                      imageVector = tab.icon,
                      contentDescription = null,
                      tint = tint,
                      modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text = tab.displayLabel,
                      fontSize = 11.sp,
                      lineHeight = 13.sp,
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
 * - The active tab smoothly expands into a glowing glass capsule with Icon + Label
 *   and a vibrant per-tab + Dynamic Music Theme tint.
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
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  // Signature per-tab palette from Photo 1/5 harmonized with the active Dynamic Music Theme & Glass Theme
  val tabPalette = remember(visuals.gradStart, visuals.gradMid, visuals.gradEnd, visuals.dynamicPrimary) {
    listOf(
      lerp(Color(0xFF6366F1), visuals.gradStart, 0.58f), // Dynamic Primary / Indigo
      lerp(Color(0xFFEC4899), visuals.gradMid, 0.42f),   // Rose Pink + Theme Mid
      lerp(Color(0xFFF59E0B), visuals.gradEnd, 0.38f),   // Warm Amber Gold + Theme End
      lerp(Color(0xFF06B6D4), visuals.dynamicPrimary, 0.45f) // Cyan Teal + Dynamic Accent
    )
  }

  DynamicLiquidGlassContainer(
    visuals = visuals,
    shape = RoundedCornerShape(34.dp),
    cornerRadius = 34.dp,
    accentGlowAlpha = 0.24f,
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(66.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEachIndexed { index, tab ->
        val isSelected = index == selectedIndex
        val tabAccent = tabPalette[index % tabPalette.size]
        val pillBg by animateColorAsState(
          targetValue = when {
            !isSelected -> Color.Transparent
            visuals.isLightGlass -> tabAccent.copy(alpha = 0.22f)
            else -> tabAccent.copy(alpha = 0.36f)
          },
          animationSpec = if (reducedMotion) snap() else tween(220, easing = FastOutSlowInEasing),
          label = "expanding_pill_bg_$index"
        )
        val contentColor by animateColorAsState(
          targetValue = when {
            !isSelected -> visuals.inactiveContentColor
            visuals.isLightGlass -> lerp(tabAccent, Color(0xFF0F172A), 0.22f)
            else -> Color.White
          },
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "expanding_pill_fg_$index"
        )

        Box(
          modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(pillBg)
            .then(
              if (isSelected) {
                Modifier.border(
                  width = 1.dp,
                  brush = Brush.horizontalGradient(
                    colors = listOf(
                      Color.White.copy(alpha = if (visuals.isLightGlass) 0.75f else 0.48f),
                      tabAccent.copy(alpha = 0.65f)
                    )
                  ),
                  shape = CircleShape
                )
              } else {
                Modifier
              }
            )
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null
            ) {
              if (index != selectedIndex) {
                runCatching {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                  } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                }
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
              modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
              visible = isSelected,
              enter = if (reducedMotion) {
                fadeIn(snap())
              } else {
                expandHorizontally(
                  animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                  )
                ) + fadeIn(tween(180))
              },
              exit = if (reducedMotion) {
                fadeOut(snap())
              } else {
                shrinkHorizontally(
                  animationSpec = tween(180, easing = FastOutSlowInEasing)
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

/**
 * ============================================================================
 * STYLE 3 (PHOTO 3 & 6): MonoSplitCapsuleNavBar (Dynamic Liquid-Glass Edition)
 * ============================================================================
 * - Left translucent smoked/frosted liquid-glass capsule holding the main tabs where the active tab
 *   is enclosed in a glowing dynamic glass lens chip.
 * - Right detached circular liquid-glass action orb (`60.dp`) for the 4th tab.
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
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  val mainTabs = if (tabs.size >= 4) tabs.subList(0, 3) else tabs
  val rightOrbTab = if (tabs.size >= 4) tabs[3] else null
  val isRightOrbSelected = rightOrbTab != null && selectedIndex == 3

  val activeChipBg = if (visuals.isLightGlass) {
    Color.White.copy(alpha = 0.88f)
  } else {
    visuals.gradStart.copy(alpha = 0.36f)
  }
  val activeChipFg = if (visuals.isLightGlass) {
    lerp(visuals.gradStart, Color(0xFF0F172A), 0.25f)
  } else {
    Color.White
  }

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left Liquid-Glass Capsule with expanding active glass chip
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = CircleShape,
      cornerRadius = 31.dp,
      accentGlowAlpha = 0.24f,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        mainTabs.forEachIndexed { index, tab ->
          val isSelected = index == selectedIndex
          val chipBg by animateColorAsState(
            targetValue = if (isSelected) activeChipBg else Color.Transparent,
            animationSpec = if (reducedMotion) snap() else tween(200),
            label = "mono_split_chip_bg_$index"
          )
          val chipFg by animateColorAsState(
            targetValue = if (isSelected) activeChipFg else visuals.inactiveContentColor,
            animationSpec = if (reducedMotion) snap() else tween(180),
            label = "mono_split_chip_fg_$index"
          )

          Box(
            modifier = Modifier
              .fillMaxHeight()
              .clip(CircleShape)
              .background(chipBg)
              .then(
                if (isSelected) {
                  Modifier.border(
                    width = 1.dp,
                    brush = visuals.rimBrush,
                    shape = CircleShape
                  )
                } else {
                  Modifier
                }
              )
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
              ) {
                if (index != selectedIndex) {
                  runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    } else {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                  }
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
                modifier = Modifier.size(20.dp)
              )
              AnimatedVisibility(
                visible = isSelected,
                enter = if (reducedMotion) fadeIn(snap()) else expandHorizontally() + fadeIn(tween(160)),
                exit = if (reducedMotion) fadeOut(snap()) else shrinkHorizontally() + fadeOut(tween(120))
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

    // Right Detached Circular Liquid-Glass Orb (4th Tab)
    if (rightOrbTab != null) {
      val orbFg by animateColorAsState(
        targetValue = if (isRightOrbSelected) activeChipFg else visuals.inactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "mono_split_orb_fg"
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
          .clickable {
            runCatching {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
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
 * - Frosted dynamic liquid-glass capsule with 5 items:
 *   [Home] [Search] [CENTER DYNAMIC-GLASS STUDIO PLAYER SQUIRCLE] [Library] [Profile]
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
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      // Left 2 Tabs (Home, Search)
      leftTabs.forEachIndexed { idx, tab ->
        StudioTabSlot(
          tab = tab,
          isSelected = selectedIndex == idx,
          visuals = visuals,
          reducedMotion = reducedMotion,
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

      // Center Elevated Dynamic-Glass Studio Squircle (like Photo 2's central dark-glass squircle button)
      Box(
        modifier = Modifier
          .width(68.dp)
          .height(50.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.85f else 0.72f),
                visuals.gradMid.copy(alpha = if (visuals.isLightGlass) 0.78f else 0.58f),
                visuals.gradEnd.copy(alpha = if (visuals.isLightGlass) 0.85f else 0.72f)
              )
            )
          )
          .border(
            width = 1.2.dp,
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.65f),
                visuals.gradStart.copy(alpha = 0.35f)
              )
            ),
            shape = RoundedCornerShape(24.dp)
          )
          .clickable {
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
        Icon(
          imageVector = when {
            isPlaying -> Icons.Rounded.GraphicEq
            currentSong != null -> Icons.Rounded.PlayArrow
            else -> Icons.Rounded.AutoAwesome
          },
          contentDescription = "Studio Now Playing",
          tint = Color.White,
          modifier = Modifier.size(24.dp)
        )
      }

      // Right 2 Tabs (Library, Settings)
      rightTabs.forEachIndexed { offset, tab ->
        val actualIdx = offset + 2
        StudioTabSlot(
          tab = tab,
          isSelected = selectedIndex == actualIdx,
          visuals = visuals,
          reducedMotion = reducedMotion,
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

@Composable
private fun StudioTabSlot(
  tab: TabItem,
  isSelected: Boolean,
  visuals: DynamicNavGlassVisuals,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tint by animateColorAsState(
    targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "studio_slot_tint_${tab.label}"
  )
  val slotBg by animateColorAsState(
    targetValue = if (isSelected) visuals.lensChipFill else Color.Transparent,
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "studio_slot_bg_${tab.label}"
  )
  Box(
    modifier = modifier
      .fillMaxHeight()
      .padding(vertical = 6.dp, horizontal = 2.dp)
      .clip(RoundedCornerShape(20.dp))
      .background(slotBg)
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
 * - 4 connected liquid-glass squircle bubbles for each navigation destination + a 5th dynamic
 *   accent / warm gold glass squircle bubble for instant Play/Pause or Now Playing!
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
  val haptic = LocalHapticFeedback.current
  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )
  val dynamicAccentGold = lerp(Color(0xFFFBBF24), visuals.gradStart, 0.52f)

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(5.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    tabs.forEachIndexed { index, tab ->
      val isSelected = index == selectedIndex
      val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 22.dp else 26.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 400f),
        label = "bubble_corner_$index"
      )
      val fg by animateColorAsState(
        targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "bubble_fg_$index"
      )

      val bubbleFillBrush = remember(isSelected, visuals.glassFillBrush, visuals.gradStart, visuals.gradEnd, visuals.isLightGlass) {
        if (isSelected) {
          Brush.linearGradient(
            colors = listOf(
              visuals.gradStart.copy(alpha = if (visuals.isLightGlass) 0.34f else 0.46f),
              visuals.gradEnd.copy(alpha = if (visuals.isLightGlass) 0.24f else 0.34f)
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
        accentGlowAlpha = if (isSelected) 0.32f else 0.16f,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .clickable {
            if (index != selectedIndex) {
              runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
              }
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
          if (isSelected) {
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

    // 5th Dynamic Music-Theme / Gold Liquid-Glass Quick-Play Squircle Bubble
    val playBubbleBrush = remember(dynamicAccentGold, visuals.gradEnd) {
      Brush.linearGradient(
        colors = listOf(
          dynamicAccentGold.copy(alpha = 0.86f),
          lerp(dynamicAccentGold, visuals.gradEnd, 0.45f).copy(alpha = 0.78f)
        )
      )
    }
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = RoundedCornerShape(22.dp),
      cornerRadius = 22.dp,
      borderWidth = 1.3.dp,
      customFillBrush = playBubbleBrush,
      accentGlowAlpha = 0.36f,
      modifier = Modifier
        .size(60.dp)
        .clickable {
          runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            } else {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
          }
          onAccentBubbleClick()
        }
        .testTag("bubble_dock_play_action")
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = if (isPlaying) "Pause" else "Play",
        tint = if (dynamicAccentGold.luminance() > 0.55f) Color(0xFF0F172A) else Color.White,
        modifier = Modifier.size(24.dp)
      )
    }
  }
}
