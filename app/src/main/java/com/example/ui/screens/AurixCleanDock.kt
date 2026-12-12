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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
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
import com.example.ui.glass.LocalAurixHazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

/**
 * Singular flagship bottom navigation dock for AURIX.
 *
 * Design principles:
 * - Exact horizontal silhouette alignment with MiniPlayer (22.dp inset, 390.dp max width).
 * - Matte-frosted obsidian/alabaster capsule with real API 31+ Haze blur and a single 0.85.dp hairline edge.
 * - Dynamic active pill expansion: the active destination smoothly morphs into a high-contrast
 *   capsule showing a filled icon + crisp label, while inactive tabs remain ultra-clean outlined icons.
 */
@Composable
fun AurixCleanDock(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  darkTheme: Boolean,
  amoledTheme: Boolean = false,
  reducedMotion: Boolean = false,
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
  val hazeState = LocalAurixHazeState.current
  val supportsHazeBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null

  val surfaceColor = when {
    amoledTheme -> Color(0xFF0B0C10).copy(alpha = 0.94f)
    darkTheme -> Color(0xFF14171F).copy(alpha = 0.88f)
    else -> Color(0xFFFFFFFF).copy(alpha = 0.93f)
  }
  val borderColor = if (darkTheme) {
    Color.White.copy(alpha = if (amoledTheme) 0.10f else 0.12f)
  } else {
    Color.Black.copy(alpha = 0.08f)
  }
  val activePillBg = scheme.primary
  val activeContentColor = remember(activePillBg) {
    if (activePillBg.luminance() > 0.52f) Color(0xFF0E1015) else Color.White
  }
  val inactiveContentColor = if (darkTheme) {
    Color.White.copy(alpha = 0.56f)
  } else {
    Color(0xFF14171F).copy(alpha = 0.52f)
  }

  val hazeStyle = remember(surfaceColor, darkTheme) {
    HazeStyle(
      backgroundColor = surfaceColor,
      tint = HazeTint(surfaceColor.copy(alpha = if (darkTheme) 0.42f else 0.55f)),
      blurRadius = 24.dp,
      noiseFactor = 0f
    )
  }

  Box(
    modifier = modifier
      .padding(horizontal = 22.dp)
      .widthIn(max = 390.dp)
      .fillMaxWidth()
      .height(60.dp)
      .shadow(
        elevation = if (darkTheme) 18.dp else 12.dp,
        shape = CircleShape,
        ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.45f else 0.14f),
        spotColor = Color.Black.copy(alpha = if (darkTheme) 0.55f else 0.20f)
      )
      .clip(CircleShape)
      .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null) {
          Modifier.hazeChild(state = hazeState, style = hazeStyle)
        } else {
          Modifier
        }
      )
      .background(surfaceColor)
      .border(width = 0.85.dp, color = borderColor, shape = CircleShape)
      .testTag("aurix_clean_dock"),
    contentAlignment = Alignment.Center
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(6.dp),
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
            spring(dampingRatio = 0.82f, stiffness = 420f)
          },
          label = "clean_dock_weight_$index"
        )
        val pressScale by animateFloatAsState(
          targetValue = if (isPressed) 0.93f else 1.0f,
          animationSpec = if (skipAnimations) {
            snap()
          } else {
            spring(dampingRatio = 0.72f, stiffness = 520f)
          },
          label = "clean_dock_press_$index"
        )
        val itemBg by animateColorAsState(
          targetValue = if (isSelected) activePillBg else Color.Transparent,
          animationSpec = if (skipAnimations) snap() else tween(200),
          label = "clean_dock_bg_$index"
        )
        val contentTint by animateColorAsState(
          targetValue = if (isSelected) activeContentColor else inactiveContentColor,
          animationSpec = if (skipAnimations) snap() else tween(180),
          label = "clean_dock_tint_$index"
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
            .background(itemBg)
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
          Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = if (isSelected) tab.icon else tab.inactiveIcon,
              contentDescription = null,
              tint = contentTint,
              modifier = Modifier.size(if (isSelected) 20.dp else 22.dp)
            )
            AnimatedVisibility(
              visible = isSelected,
              enter = if (skipAnimations) {
                fadeIn(snap())
              } else {
                fadeIn(tween(170)) + expandHorizontally(
                  animationSpec = spring(dampingRatio = 0.85f, stiffness = 440f),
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
