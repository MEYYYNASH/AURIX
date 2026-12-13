package com.example.ui.screens

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.ui.glass.LocalAurixHazeState
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/**
 * Flagship iOS 26 Liquid Glass floating navigation dock ("island") for AURIX.
 *
 * Optical recipe:
 * - True real-time Haze backdrop blur (28dp default, reduced cleanly in Performance mode) over live scrolling content.
 * - Translucent Liquid Glass surface gradient (18% -> 5% white sheen in dark mode) with zero opaque muddiness.
 * - Crisp 1dp specular optical rim, bright top inner catch-light, soft inner bottom bounce, and deep floating shadow.
 * - Luminous translucent glass lens highlight on the active tab pill with 120Hz spring horizontal morphing.
 */
@Composable
fun AurixCleanDock(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  darkTheme: Boolean,
  amoledTheme: Boolean = false,
  reducedMotion: Boolean = false,
  blurDp: Dp = 28.dp,
  hazeStateOverride: HazeState? = null,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val systemAnimScale = remember(context) {
    try {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
    } catch (_: Exception) {
      1.0f
    }
  }
  val skipAnimations = reducedMotion || systemAnimScale == 0f

  val scheme = MaterialTheme.colorScheme
  val effectiveHazeState = hazeStateOverride ?: LocalAurixHazeState.current
  val supportsHazeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveHazeState != null
  val effectiveBlurDp = remember(blurDp, reducedMotion) {
    if (reducedMotion) blurDp.coerceAtMost(10.dp) else blurDp.coerceIn(14.dp, 36.dp)
  }

  val baseGlassColor = when {
    amoledTheme -> Color(0xFF07060D)
    darkTheme -> Color(0xFF0E0D18)
    else -> Color(0xFFFFFFFF)
  }
  // Keep Haze tint ultra-clean and airy so live blurred colors shine right through the crystal surface
  val hazeTintColor = if (darkTheme) {
    baseGlassColor.copy(alpha = if (amoledTheme) 0.24f else 0.18f)
  } else {
    Color.White.copy(alpha = 0.42f)
  }
  val fallbackSurfaceColor = if (darkTheme) {
    baseGlassColor.copy(alpha = 0.68f)
  } else {
    Color.White.copy(alpha = 0.84f)
  }

  // Translucent Liquid Glass gradient sheen (18% top -> 5% bottom in dark mode)
  val liquidGlassSheenBrush = remember(darkTheme, amoledTheme) {
    if (darkTheme) {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = if (amoledTheme) 0.15f else 0.18f),
          0.42f to Color.White.copy(alpha = if (amoledTheme) 0.06f else 0.08f),
          1.0f to Color.White.copy(alpha = 0.05f)
        )
      )
    } else {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = 0.68f),
          0.50f to Color.White.copy(alpha = 0.42f),
          1.0f to Color.White.copy(alpha = 0.34f)
        )
      )
    }
  }

  // Crisp 1dp specular optical border
  val opticalBorderBrush = remember(darkTheme, amoledTheme) {
    if (darkTheme) {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = if (amoledTheme) 0.36f else 0.44f),
          0.45f to Color.White.copy(alpha = 0.12f),
          1.0f to Color.White.copy(alpha = 0.22f)
        )
      )
    } else {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = 0.92f),
          0.55f to Color.Black.copy(alpha = 0.06f),
          1.0f to Color.Black.copy(alpha = 0.14f)
        )
      )
    }
  }

  // Active tab luminous glass lens fill (subtle purple/cyan or active theme sheen over frosted white)
  val activeLensBrush = remember(scheme.primary, scheme.tertiary, darkTheme) {
    if (darkTheme) {
      Brush.horizontalGradient(
        colors = listOf(
          scheme.primary.copy(alpha = 0.34f),
          Color.White.copy(alpha = 0.20f),
          scheme.tertiary.copy(alpha = 0.28f)
        )
      )
    } else {
      Brush.horizontalGradient(
        colors = listOf(
          scheme.primary.copy(alpha = 0.18f),
          Color.White.copy(alpha = 0.80f),
          scheme.tertiary.copy(alpha = 0.16f)
        )
      )
    }
  }
  val activeLensBorderBrush = remember(scheme.primary, darkTheme) {
    if (darkTheme) {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.46f),
          scheme.primary.copy(alpha = 0.24f)
        )
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.96f),
          scheme.primary.copy(alpha = 0.22f)
        )
      )
    }
  }

  val activeContentColor = if (darkTheme) Color.White else Color(0xFF0E111A)
  val activeIconAccent = if (darkTheme) Color.White else scheme.primary
  val inactiveContentColor = if (darkTheme) {
    Color.White.copy(alpha = 0.66f)
  } else {
    Color(0xFF14171F).copy(alpha = 0.64f)
  }

  val hazeStyle = remember(baseGlassColor, hazeTintColor, effectiveBlurDp) {
    HazeStyle(
      backgroundColor = baseGlassColor.copy(alpha = 0.16f),
      tint = HazeTint(hazeTintColor),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }

  Box(
    modifier = modifier
      .padding(horizontal = 22.dp)
      .widthIn(max = 390.dp)
      .fillMaxWidth()
      .height(62.dp)
      .shadow(
        elevation = if (darkTheme) 22.dp else 12.dp,
        shape = CircleShape,
        ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.48f else 0.12f),
        spotColor = Color.Black.copy(alpha = if (darkTheme) 0.56f else 0.18f)
      )
      .clip(CircleShape)
      .then(
        if (supportsHazeBlur) {
          Modifier.hazeChild(state = effectiveHazeState!!, style = hazeStyle)
        } else {
          Modifier.background(fallbackSurfaceColor)
        }
      )
      .background(liquidGlassSheenBrush)
      .drawBehind {
        if (size.width <= 1f || size.height <= 1f) return@drawBehind
        val pillRadius = size.height * 0.5f
        val cr = CornerRadius(pillRadius, pillRadius)
        // Bright inner top specular catch-light (iOS 26 curved optical glass top lip)
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (darkTheme) 0.26f else 0.62f),
              Color.Transparent
            ),
            startY = 0f,
            endY = size.height * 0.44f
          ),
          topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
          size = Size(
            (size.width - 2.dp.toPx()).coerceAtLeast(0f),
            (size.height - 2.dp.toPx()).coerceAtLeast(0f)
          ),
          cornerRadius = cr
        )
        // Subtle inner bottom bounce rim
        drawRoundRect(
          brush = Brush.verticalGradient(
            colors = listOf(
              Color.Transparent,
              Color.White.copy(alpha = if (darkTheme) 0.11f else 0.26f)
            ),
            startY = size.height * 0.65f,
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
      .border(width = 1.dp, brush = opticalBorderBrush, shape = CircleShape)
      .testTag("aurix_clean_dock"),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(5.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEachIndexed { index, tab ->
        val isSelected = index == selectedIndex
        val interactionSource = remember(index) { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()

        val slotWeight by animateFloatAsState(
          targetValue = if (isSelected) 1.72f else 1.0f,
          animationSpec = if (skipAnimations) {
            snap()
          } else {
            spring(dampingRatio = 0.80f, stiffness = 430f)
          },
          label = "clean_dock_weight_$index"
        )
        val pressScale by animateFloatAsState(
          targetValue = if (isPressed) 0.94f else 1.0f,
          animationSpec = if (skipAnimations) {
            snap()
          } else {
            spring(dampingRatio = 0.72f, stiffness = 540f)
          },
          label = "clean_dock_press_$index"
        )
        val activeLensAlpha by animateFloatAsState(
          targetValue = if (isSelected) 1f else 0f,
          animationSpec = if (skipAnimations) snap() else tween(200),
          label = "clean_dock_lens_alpha_$index"
        )
        val contentTint by animateColorAsState(
          targetValue = if (isSelected) activeContentColor else inactiveContentColor,
          animationSpec = if (skipAnimations) snap() else tween(180),
          label = "clean_dock_tint_$index"
        )
        val iconTint by animateColorAsState(
          targetValue = if (isSelected) activeIconAccent else inactiveContentColor,
          animationSpec = if (skipAnimations) snap() else tween(180),
          label = "clean_dock_icon_tint_$index"
        )

        Box(
          modifier = Modifier
            .weight(slotWeight)
            .fillMaxHeight()
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .graphicsLayer {
              scaleX = pressScale
              scaleY = pressScale
            }
            .clip(CircleShape)
            .clickable(
              interactionSource = interactionSource,
              indication = ripple(
                bounded = true,
                color = if (isSelected) activeContentColor else scheme.primary
              )
            ) {
              if (!isSelected) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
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
          // Luminous Liquid Glass active lens highlight (fades smoothly in GPU layer)
          if (activeLensAlpha > 0.01f) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = activeLensAlpha }
                .clip(CircleShape)
                .background(activeLensBrush)
                .border(width = 0.85.dp, brush = activeLensBorderBrush, shape = CircleShape)
            )
          }

          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = if (isSelected) tab.icon else tab.inactiveIcon,
              contentDescription = null,
              tint = iconTint,
              modifier = Modifier.size(if (isSelected) 20.dp else 22.dp)
            )
            AnimatedVisibility(
              visible = isSelected,
              enter = if (skipAnimations) {
                fadeIn(snap())
              } else {
                fadeIn(tween(170)) + expandHorizontally(
                  animationSpec = spring(dampingRatio = 0.84f, stiffness = 440f),
                  expandFrom = Alignment.Start
                )
              },
              exit = if (skipAnimations) {
                fadeOut(snap())
              } else {
                fadeOut(tween(110)) + shrinkHorizontally(
                  animationSpec = tween(150),
                  shrinkTowards = Alignment.Start
                )
              }
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = tab.displayLabel,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.1).sp
                  ),
                  color = contentTint,
                  maxLines = 1,
                  softWrap = false,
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
