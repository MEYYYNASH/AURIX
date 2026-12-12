package com.example.ui.screens

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Clean Split Frosted Glass Pill + Detached Circular Search Orb navigation bar
 * inspired by modern iOS/ZYX floating glass tab bars:
 * - Left frosted glass capsule holds the 3 primary tabs (Home, Library, Settings)
 *   with crisp icon + label stacks and a smooth 120Hz spring-sliding active pill.
 * - Right detached circular frosted orb holds the Search destination with matching
 *   real Haze backdrop blur, specular rim, and subtle active accent glow.
 */
@Composable
fun SplitGlassSearchOrbNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null,
  glassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  glassBlurPx: Float = 22f
) {
  if (tabs.isEmpty()) return

  // Standard AURIX tab order is [Home (0), Search (1), Library (2), Settings (3)].
  // Detach index 1 (Search) into the right circular orb, keeping [Home, Library, Settings] in the left pill.
  val searchSourceIdx = if (tabs.size >= 4) 1 else (tabs.size - 1).coerceAtLeast(0)
  val pillIndices = remember(tabs.size, searchSourceIdx) {
    if (tabs.size >= 2) tabs.indices.filter { it != searchSourceIdx } else tabs.indices.toList()
  }
  val searchTab = if (tabs.size >= 2) tabs[searchSourceIdx] else null
  val isSearchSelected = searchTab != null && selectedIndex == searchSourceIdx
  val activePillPos = pillIndices.indexOf(selectedIndex).takeIf { it >= 0 }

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

  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkThemeOverride,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = skipAnimations
  )
  val isLight = visuals.isLightGlass
  val scheme = MaterialTheme.colorScheme
  val accentColor = visuals.activeContentColor

  // Clean frosted fill calibrated for crisp contrast in both Light and Dark/AMOLED themes
  val capsuleFillBrush = remember(isLight, visuals.surfaceBase, accentColor) {
    if (isLight) {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.88f),
          visuals.surfaceBase.copy(alpha = 0.80f)
        )
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color(0xFF1F2330).copy(alpha = 0.84f),
          Color(0xFF141720).copy(alpha = 0.90f)
        )
      )
    }
  }

  val capsuleBorderBrush = remember(isLight, accentColor) {
    if (isLight) {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.95f),
          Color.Black.copy(alpha = 0.08f)
        )
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.24f),
          Color.White.copy(alpha = 0.06f)
        )
      )
    }
  }

  // Remember the last active pill slot so fade-out stays anchored when switching to Search
  var lastPillPos by remember { mutableIntStateOf(activePillPos ?: 0) }
  if (activePillPos != null) {
    lastPillPos = activePillPos
  }

  val pillHighlightAlpha by animateFloatAsState(
    targetValue = if (activePillPos != null) 1f else 0f,
    animationSpec = if (skipAnimations) snap() else tween(200),
    label = "split_orb_pill_alpha"
  )

  val barHeight = 62.dp

  Row(
    modifier = modifier
      .padding(horizontal = 16.dp)
      .widthIn(max = 404.dp)
      .fillMaxWidth()
      .height(barHeight)
      .testTag("nav_bar_split_search_orb"),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // 1. Left Frosted Glass Capsule (Home, Library, Settings)
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = CircleShape,
      cornerRadius = 31.dp,
      borderWidth = 1.dp,
      customFillBrush = capsuleFillBrush,
      customBorderBrush = capsuleBorderBrush,
      accentGlowAlpha = if (isLight) 0.08f else 0.14f,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
    ) {
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .padding(4.dp)
      ) {
        val count = pillIndices.size.coerceAtLeast(1)
        val slotWidth = maxWidth / count
        val targetSlot = (activePillPos ?: lastPillPos).coerceIn(0, count - 1)
        val indicatorOffsetX by animateDpAsState(
          targetValue = slotWidth * targetSlot,
          animationSpec = if (skipAnimations) {
            snap()
          } else {
            spring(dampingRatio = 0.78f, stiffness = 360f)
          },
          label = "split_orb_indicator_x"
        )

        // Smooth sliding frosted inner active pill
        if (pillHighlightAlpha > 0.01f) {
          Box(
            modifier = Modifier
              .offset(x = indicatorOffsetX)
              .width(slotWidth)
              .fillMaxHeight()
              .graphicsLayer { alpha = pillHighlightAlpha }
              .clip(CircleShape)
              .background(
                if (isLight) {
                  Brush.verticalGradient(
                    colors = listOf(
                      accentColor.copy(alpha = 0.14f),
                      accentColor.copy(alpha = 0.08f)
                    )
                  )
                } else {
                  Brush.verticalGradient(
                    colors = listOf(
                      Color.White.copy(alpha = 0.16f),
                      accentColor.copy(alpha = 0.16f)
                    )
                  )
                }
              )
              .border(
                width = 0.85.dp,
                brush = Brush.verticalGradient(
                  colors = if (isLight) {
                    listOf(
                      Color.White.copy(alpha = 0.90f),
                      accentColor.copy(alpha = 0.18f)
                    )
                  } else {
                    listOf(
                      Color.White.copy(alpha = 0.28f),
                      accentColor.copy(alpha = 0.14f)
                    )
                  }
                ),
                shape = CircleShape
              )
          )
        }

        // Primary tab buttons (Icon + crisp label)
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          pillIndices.forEach { origIdx ->
            val tab = tabs[origIdx]
            val isSelected = origIdx == selectedIndex
            val activeContentColor = if (isLight) {
              accentColor
            } else {
              Color.White
            }
            val inactiveContentColor = if (isLight) {
              Color(0xFF555E6D)
            } else {
              Color.White.copy(alpha = 0.62f)
            }
            val tint by animateColorAsState(
              targetValue = if (isSelected) activeContentColor else inactiveContentColor,
              animationSpec = if (skipAnimations) snap() else tween(180),
              label = "split_orb_tab_tint_$origIdx"
            )
            val iconScale by animateFloatAsState(
              targetValue = if (isSelected) 1.07f else 1.0f,
              animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.72f, stiffness = 420f),
              label = "split_orb_tab_scale_$origIdx"
            )
            val interactionSource = remember(origIdx) { MutableInteractionSource() }

            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .clip(CircleShape)
                .clickable(
                  interactionSource = interactionSource,
                  indication = ripple(bounded = true, color = accentColor)
                ) {
                  if (selectedIndex != origIdx) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelect(origIdx)
                  }
                }
                .semantics {
                  role = Role.Tab
                  selected = isSelected
                  contentDescription = tab.label
                }
                .testTag("nav_tab_${tab.label.lowercase()}"),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier
                  .size(21.dp)
                  .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                  }
              )
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = tab.displayLabel,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.5.sp,
                  lineHeight = 12.sp,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  letterSpacing = 0.1.sp
                ),
                color = tint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }

    // 2. Right Detached Circular Search Orb
    if (searchTab != null) {
      val searchScale by animateFloatAsState(
        targetValue = if (isSearchSelected) 1.05f else 1.0f,
        animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "split_orb_search_scale"
      )
      val searchIconTint by animateColorAsState(
        targetValue = when {
          isSearchSelected && isLight -> accentColor
          isSearchSelected && !isLight -> Color.White
          isLight -> Color(0xFF1F2530)
          else -> Color.White.copy(alpha = 0.88f)
        },
        animationSpec = if (skipAnimations) snap() else tween(180),
        label = "split_orb_search_tint"
      )
      val searchFillBrush = remember(isSearchSelected, isLight, accentColor, visuals.surfaceBase) {
        if (isSearchSelected) {
          if (isLight) {
            Brush.radialGradient(
              colors = listOf(
                accentColor.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.90f)
              )
            )
          } else {
            Brush.radialGradient(
              colors = listOf(
                accentColor.copy(alpha = 0.42f),
                Color(0xFF181C28).copy(alpha = 0.92f)
              )
            )
          }
        } else {
          capsuleFillBrush
        }
      }
      val searchBorderBrush = remember(isSearchSelected, isLight, accentColor, capsuleBorderBrush) {
        if (isSearchSelected) {
          Brush.verticalGradient(
            colors = listOf(
              Color.White.copy(alpha = if (isLight) 0.95f else 0.45f),
              accentColor.copy(alpha = 0.65f)
            )
          )
        } else {
          capsuleBorderBrush
        }
      }
      val searchInteraction = remember { MutableInteractionSource() }

      DynamicLiquidGlassContainer(
        visuals = visuals,
        shape = CircleShape,
        cornerRadius = 31.dp,
        borderWidth = if (isSearchSelected) 1.35.dp else 1.dp,
        customFillBrush = searchFillBrush,
        customBorderBrush = searchBorderBrush,
        accentGlowAlpha = if (isSearchSelected) 0.34f else if (isLight) 0.08f else 0.14f,
        modifier = Modifier
          .size(barHeight)
          .graphicsLayer {
            scaleX = searchScale
            scaleY = searchScale
          }
          .clip(CircleShape)
          .clickable(
            interactionSource = searchInteraction,
            indication = ripple(bounded = true, color = accentColor)
          ) {
            if (selectedIndex != searchSourceIdx) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSelect(searchSourceIdx)
            }
          }
          .semantics {
            role = Role.Tab
            selected = isSearchSelected
            contentDescription = searchTab.label
          }
          .testTag("nav_tab_${searchTab.label.lowercase()}")
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .drawBehind {
              if (isSearchSelected) {
                val dotRadius = 2.dp.toPx()
                drawCircle(
                  color = if (isLight) accentColor else scheme.primary,
                  radius = dotRadius,
                  center = Offset(size.width * 0.5f, size.height - 10.dp.toPx())
                )
              }
            },
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = searchTab.icon,
            contentDescription = null,
            tint = searchIconTint,
            modifier = Modifier.size(23.dp)
          )
        }
      }
    }
  }
}
