package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixOverlayHazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

enum class MusicDockFeatureMode(
  val titleEn: String,
  val titleKm: String,
  val badgeColor: Color,
  val badgeIcon: ImageVector
) {
  PLAYING_VIBE(
    titleEn = "Playing",
    titleKm = "កំពុងចាក់",
    badgeColor = Color(0xFF10B981),
    badgeIcon = Icons.Rounded.PlayArrow
  ),
  CHILL_PAUSE(
    titleEn = "Chill",
    titleKm = "សម្រាក",
    badgeColor = Color(0xFFF59E0B),
    badgeIcon = Icons.Rounded.NightlightRound
  ),
  BASS_DND(
    titleEn = "Bass EQ",
    titleKm = "បាស EQ",
    badgeColor = Color(0xFFEF4444),
    badgeIcon = Icons.Rounded.GraphicEq
  ),
  LYRICS_STANDBY(
    titleEn = "Lyrics",
    titleKm = "អត្ថបទចម្រៀង",
    badgeColor = Color(0xFF8B5CF6),
    badgeIcon = Icons.Rounded.Lyrics
  )
}

data class TabItem(
  val label: String,
  val icon: ImageVector,
  val inactiveIcon: ImageVector = icon,
  val displayLabel: String = label
)

enum class LiquidGlassNavTheme(
  val id: String,
  val displayName: String,
  val isLight: Boolean,
  val gradientStart: Color,
  val gradientMid: Color,
  val gradientEnd: Color,
  val barGlassOpacity: Float,
  val rimStrength: Float,
  val activeIconColor: Color,
  val dimmedIconColor: Color,
  val defaultBlurPx: Float
) {
  SYSTEM(
    id = "system",
    displayName = "App Theme",
    isLight = false,
    gradientStart = Color(0xFF0284C7),
    gradientMid = Color(0xFF38BDF8),
    gradientEnd = Color(0xFF6366F1),
    barGlassOpacity = 0.14f,
    rimStrength = 1.05f,
    activeIconColor = Color(0xFF43C7F4),
    dimmedIconColor = Color(0x88FFFFFF),
    defaultBlurPx = 22f
  ),
  OCEAN(
    id = "ocean",
    displayName = "Ocean",
    isLight = false,
    gradientStart = Color(0xFF072A4C),
    gradientMid = Color(0xFF0284C7),
    gradientEnd = Color(0xFF38BDF8),
    barGlassOpacity = 0.14f,
    rimStrength = 1.00f,
    activeIconColor = Color(0xFF38BDF8),
    dimmedIconColor = Color(0x82FFFFFF),
    defaultBlurPx = 22f
  ),
  SUNSET(
    id = "sunset",
    displayName = "Sunset",
    isLight = false,
    gradientStart = Color(0xFF4C1036),
    gradientMid = Color(0xFFF43F5E),
    gradientEnd = Color(0xFFFB923C),
    barGlassOpacity = 0.16f,
    rimStrength = 1.12f,
    activeIconColor = Color(0xFFFB923C),
    dimmedIconColor = Color(0x85FFE4D6),
    defaultBlurPx = 24f
  ),
  AURORA(
    id = "aurora",
    displayName = "Aurora",
    isLight = false,
    gradientStart = Color(0xFF063432),
    gradientMid = Color(0xFF10B981),
    gradientEnd = Color(0xFF8B5CF6),
    barGlassOpacity = 0.15f,
    rimStrength = 1.18f,
    activeIconColor = Color(0xFF34D399),
    dimmedIconColor = Color(0x82CCFBF1),
    defaultBlurPx = 22f
  ),
  MIDNIGHT(
    id = "midnight",
    displayName = "Midnight",
    isLight = false,
    gradientStart = Color(0xFF060916),
    gradientMid = Color(0xFF1E1B4B),
    gradientEnd = Color(0xFF6366F1),
    barGlassOpacity = 0.11f,
    rimStrength = 0.88f,
    activeIconColor = Color(0xFF818CF8),
    dimmedIconColor = Color(0x78CBD5E1),
    defaultBlurPx = 26f
  ),
  SAKURA(
    id = "sakura",
    displayName = "Sakura",
    isLight = true,
    gradientStart = Color(0xFFFCE7F3),
    gradientMid = Color(0xFFFBCFE8),
    gradientEnd = Color(0xFFF472B6),
    barGlassOpacity = 0.36f,
    rimStrength = 1.25f,
    activeIconColor = Color(0xFF3D1032),
    dimmedIconColor = Color(0x824A1942),
    defaultBlurPx = 20f
  );

  companion object {
    const val DEFAULT_ID = "system"
    fun fromId(id: String?): LiquidGlassNavTheme =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
  }
}

private const val GLASS_THEME_TRANSITION_MS = 600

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
    if (reducedMotion) snap<Color>() else tween(GLASS_THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }
  val floatSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Float>() else tween(GLASS_THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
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

  val gradStart by animateColorAsState(targetGradStart, colorSpec, label = "dyn_glass_grad_start")
  val gradMid by animateColorAsState(targetGradMid, colorSpec, label = "dyn_glass_grad_mid")
  val gradEnd by animateColorAsState(targetGradEnd, colorSpec, label = "dyn_glass_grad_end")
  val surfaceBase by animateColorAsState(targetSurfaceBase, colorSpec, label = "dyn_glass_surface_base")
  val activeContentColor by animateColorAsState(targetActiveContent, colorSpec, label = "dyn_glass_active_fg")
  val inactiveContentColor by animateColorAsState(targetInactiveContent, colorSpec, label = "dyn_glass_inactive_fg")
  val primaryTextColor by animateColorAsState(targetPrimaryText, colorSpec, label = "dyn_glass_text_primary")
  val secondaryTextColor by animateColorAsState(targetSecondaryText, colorSpec, label = "dyn_glass_text_secondary")

  val clampedBlurPx = glassBlurPx.coerceIn(0f, 40f)
  val frostStrength = (clampedBlurPx / 22f).coerceIn(0.25f, 1.65f)
  val blurDp = (clampedBlurPx * 0.9f).coerceIn(4f, 32f).dp

  val barGlassOpacity by animateFloatAsState(
    targetValue = if (isLightGlass) 0.42f else (navTheme.barGlassOpacity + 0.08f).coerceIn(0.18f, 0.36f),
    animationSpec = floatSpec,
    label = "dyn_glass_opacity"
  )
  val rimStrength by animateFloatAsState(
    targetValue = navTheme.rimStrength,
    animationSpec = floatSpec,
    label = "dyn_glass_rim_strength"
  )

  val lensChipFill = if (isLightGlass) gradStart.copy(alpha = 0.24f) else gradStart.copy(alpha = 0.32f)
  val lensChipContent = if (isLightGlass) lerp(gradStart, Color(0xFF0F172A), 0.28f) else Color.White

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
  val hazeState = LocalAurixOverlayHazeState.current ?: LocalAurixHazeState.current
  val liquidGlass = LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val customTint = liquidGlass.tintPreset.fixedColor
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val effectiveBlurDp = liquidGlass.blurRadiusDp.coerceIn(0f, 40f).dp
  val tintAlpha = if (customTint != null) (liquidGlass.surfaceOpacity * glassStyle.tintStrength * 0.45f).coerceIn(0.01f, 0.22f) else 0f
  val customHazeStyle = remember(visuals.surfaceBase, visuals.isLightGlass, effectiveBlurDp, customTint, tintAlpha, glassStyle) {
    HazeStyle(
      backgroundColor = visuals.surfaceBase,
      tint = HazeTint(
        when {
          tintAlpha > 0.005f && customTint != null -> customTint.copy(alpha = tintAlpha)
          glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED && !visuals.isLightGlass -> Color(0xFF05070E).copy(alpha = 0.22f)
          else -> Color.Transparent
        }
      ),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }
  val dynamicFillBrush = remember(visuals, opacityScale, customTint, glassStyle) {
    if (customFillBrush != null) {
      customFillBrush
    } else {
      val baseA = if (visuals.isLightGlass) {
        (0.46f * opacityScale).coerceIn(0.06f, 0.88f)
      } else {
        (0.24f * opacityScale).coerceIn(0.04f, 0.78f)
      }
      val tMix = if (customTint != null) glassStyle.tintStrength else 0.14f
      val c1 = customTint?.let { lerp(visuals.surfaceBase, it, tMix) } ?: lerp(visuals.surfaceBase, visuals.gradStart, tMix)
      val c2 = customTint?.let { lerp(visuals.surfaceBase, it, tMix * 0.75f) } ?: lerp(visuals.surfaceBase, visuals.gradMid, tMix * 0.7f)
      val c3 = customTint?.let { lerp(visuals.surfaceBase, it, tMix * 0.85f) } ?: lerp(visuals.surfaceBase, visuals.gradEnd, tMix)
      Brush.linearGradient(
        listOf(
          c1.copy(alpha = baseA),
          c2.copy(alpha = (baseA * 0.85f).coerceIn(0.03f, 0.74f)),
          c3.copy(alpha = baseA)
        )
      )
    }
  }
  val effectiveBorderBrush = customBorderBrush ?: if (glassStyle.isPrism) {
    Brush.linearGradient(
      listOf(
        Color(0xFF67E8F9).copy(alpha = 0.70f),
        Color.White.copy(alpha = 0.64f),
        Color(0xFFC084FC).copy(alpha = 0.58f),
        Color(0xFFF472B6).copy(alpha = 0.52f)
      )
    )
  } else if (customTint != null) {
    Brush.verticalGradient(
      listOf(
        lerp(customTint, Color.White, 0.36f).copy(alpha = 0.72f),
        customTint.copy(alpha = 0.34f)
      )
    )
  } else {
    visuals.rimBrush
  }

  Box(
    modifier = modifier
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val cr = CornerRadius(rPx, rPx)
        drawRoundRect(
          color = Color.Black.copy(alpha = if (visuals.isLightGlass) 0.10f else 0.24f),
          topLeft = Offset(0f, 6.dp.toPx()),
          size = size,
          cornerRadius = cr
        )
        if (accentGlowAlpha > 0.01f) {
          drawRoundRect(
            brush = Brush.horizontalGradient(
              colors = listOf(
                visuals.gradStart.copy(alpha = accentGlowAlpha * 0.45f),
                visuals.gradMid.copy(alpha = accentGlowAlpha * 0.28f),
                visuals.gradEnd.copy(alpha = accentGlowAlpha * 0.45f)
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null && effectiveBlurDp > 0.25.dp) {
          Modifier.hazeChild(state = hazeState, style = customHazeStyle)
        } else {
          Modifier
        }
      )
      .background(dynamicFillBrush)
      .drawBehind {
        if (size.width <= 0f || size.height <= 0f) return@drawBehind
        val rPx = cornerRadius.toPx().coerceAtMost(minOf(size.width, size.height) * 0.5f)
        val cr = CornerRadius(rPx, rPx)
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (visuals.isLightGlass) 0.44f else 0.18f),
              Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.52f
          ),
          cornerRadius = cr
        )
        if (glassStyle.isPrism) {
          drawRoundRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color(0xFF22D3EE).copy(alpha = 0.08f),
                Color.Transparent,
                Color(0xFFF472B6).copy(alpha = 0.08f)
              )
            ),
            cornerRadius = cr
          )
        }
        drawRoundRect(
          brush = Brush.horizontalGradient(
            colors = listOf(
              (customTint ?: visuals.gradStart).copy(alpha = if (visuals.isLightGlass) 0.16f else 0.22f),
              Color.Transparent,
              (customTint ?: visuals.gradEnd).copy(alpha = if (visuals.isLightGlass) 0.16f else 0.22f)
            )
          ),
          cornerRadius = cr,
          style = Stroke(width = 1.8.dp.toPx())
        )
      }
      .border(
        width = borderWidth,
        brush = effectiveBorderBrush,
        shape = shape
      ),
    contentAlignment = contentAlignment,
    content = content
  )
}
