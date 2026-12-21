package com.example.ui.screens

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

@Immutable
data class DockQuickAction(
  val id: String,
  val label: String,
  val icon: ImageVector,
  val onClick: () -> Unit
)

/**
 * Flagship iOS 26 Liquid Glass floating navigation dock ("island") for AURIX.
 *
 * Tactile & Optical Features:
 * - True real-time Haze backdrop blur (0–40dp, default 28dp) + live glass opacity (5%–80%).
 * - Continuous GPU-accelerated sliding Liquid Glass lens pill with 120Hz spring glide & velocity stretch.
 * - Press & Hold pickup: blooms the dock & magnifies the glass lens smoothly under your finger.
 * - Hold & Slide across tabs: 1:1 finger-tracked glass lens scrubbing with proximity icon lift, edge
 *   rubber-banding, and crisp haptic ticks when crossing tabs.
 * - Long-Press Quick Actions: holding a tab in place springs open a matching frosted Liquid Glass
 *   quick-action pill menu directly above the dock.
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
  glassOpacity: Float = 0.30f,
  hazeStateOverride: HazeState? = null,
  quickActionsByTab: Map<Int, List<DockQuickAction>> = emptyMap(),
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()
  val systemAnimScale = remember(context) {
    try {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
    } catch (_: Exception) {
      1.0f
    }
  }
  val skipAnimations = reducedMotion || systemAnimScale == 0f

  val scheme = MaterialTheme.colorScheme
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

  val baseGlassColor = when {
    amoledTheme -> Color(0xFF07060D)
    darkTheme && glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED -> Color(0xFF060710)
    darkTheme -> Color(0xFF0E0D18)
    else -> Color(0xFFFFFFFF)
  }
  val tintedGlassColor = customTint?.let {
    androidx.compose.ui.graphics.lerp(baseGlassColor, it, glassStyle.tintStrength)
  } ?: baseGlassColor
  val hazeTintColor = if (customTint != null) {
    customTint.copy(alpha = (clampedOpacity * glassStyle.tintStrength * 0.55f).coerceIn(0.015f, 0.28f))
  } else if (darkTheme) {
    tintedGlassColor.copy(alpha = (clampedOpacity * (if (amoledTheme) 0.58f else 0.44f) * glassStyle.opacityMultiplier).coerceIn(0.018f, 0.74f))
  } else {
    Color.White.copy(alpha = (clampedOpacity * 0.82f * glassStyle.opacityMultiplier).coerceIn(0.03f, 0.84f))
  }
  val fallbackSurfaceColor = if (darkTheme) {
    tintedGlassColor.copy(alpha = ((0.24f + clampedOpacity * 0.72f) * glassStyle.opacityMultiplier.coerceIn(0.75f, 1.3f)).coerceIn(0.22f, 0.94f))
  } else {
    tintedGlassColor.copy(alpha = ((0.40f + clampedOpacity * 0.62f) * glassStyle.opacityMultiplier.coerceIn(0.75f, 1.3f)).coerceIn(0.34f, 0.96f))
  }

  val liquidGlassSheenBrush = remember(darkTheme, amoledTheme, opacityScale, customTint) {
    val sheenBase = customTint?.let { androidx.compose.ui.graphics.lerp(Color.White, it, 0.16f) } ?: Color.White
    if (darkTheme) {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to sheenBase.copy(alpha = ((if (amoledTheme) 0.13f else 0.16f) * opacityScale).coerceIn(0.022f, 0.36f)),
          0.42f to sheenBase.copy(alpha = ((if (amoledTheme) 0.05f else 0.07f) * opacityScale).coerceIn(0.010f, 0.20f)),
          1.0f to sheenBase.copy(alpha = (0.04f * opacityScale).coerceIn(0.008f, 0.14f))
        )
      )
    } else {
      Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to sheenBase.copy(alpha = (0.50f * opacityScale).coerceIn(0.05f, 0.90f)),
          0.50f to sheenBase.copy(alpha = (0.28f * opacityScale).coerceIn(0.025f, 0.82f)),
          1.0f to sheenBase.copy(alpha = (0.22f * opacityScale).coerceIn(0.02f, 0.78f))
        )
      )
    }
  }

  val opticalBorderBrush = remember(darkTheme, amoledTheme, glassStyle, customTint) {
    when {
      glassStyle.isPrism -> Brush.horizontalGradient(
        colors = listOf(
          Color(0xFF67E8F9).copy(alpha = 0.72f),
          Color.White.copy(alpha = 0.62f),
          Color(0xFFC084FC).copy(alpha = 0.64f),
          Color(0xFFF472B6).copy(alpha = 0.68f)
        )
      )
      customTint != null -> Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to androidx.compose.ui.graphics.lerp(Color.White, customTint, 0.38f).copy(alpha = if (darkTheme) 0.56f else 0.92f),
          0.45f to customTint.copy(alpha = 0.20f),
          1.0f to customTint.copy(alpha = 0.32f)
        )
      )
      darkTheme -> Brush.verticalGradient(
        colorStops = arrayOf(
          0.0f to Color.White.copy(alpha = if (amoledTheme) 0.36f else 0.46f),
          0.45f to Color.White.copy(alpha = 0.12f),
          1.0f to Color.White.copy(alpha = 0.24f)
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

  val activeTintBase = customTint ?: scheme.primary
  val activeLensBrush = remember(activeTintBase, scheme.tertiary, darkTheme) {
    if (darkTheme) {
      Brush.horizontalGradient(
        colors = listOf(
          activeTintBase.copy(alpha = 0.36f),
          Color.White.copy(alpha = 0.22f),
          scheme.tertiary.copy(alpha = 0.30f)
        )
      )
    } else {
      Brush.horizontalGradient(
        colors = listOf(
          activeTintBase.copy(alpha = 0.18f),
          Color.White.copy(alpha = 0.86f),
          scheme.tertiary.copy(alpha = 0.16f)
        )
      )
    }
  }
  val activeLensBorderBrush = remember(activeTintBase, darkTheme) {
    if (darkTheme) {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.54f),
          activeTintBase.copy(alpha = 0.30f)
        )
      )
    } else {
      Brush.verticalGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.98f),
          activeTintBase.copy(alpha = 0.24f)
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

  val hazeStyle = remember(tintedGlassColor, hazeTintColor, effectiveBlurDp, clampedOpacity) {
    HazeStyle(
      backgroundColor = tintedGlassColor.copy(alpha = (clampedOpacity * 0.28f).coerceIn(0.012f, 0.30f)),
      tint = HazeTint(hazeTintColor),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }

  // Interactive Hold + Drag Lens State
  val tabCount = tabs.size
  val safeSelectedIndex = selectedIndex.coerceIn(0, (tabCount - 1).coerceAtLeast(0))
  val currentSelectedState by rememberUpdatedState(safeSelectedIndex)
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentQuickActions by rememberUpdatedState(quickActionsByTab)

  var innerRowWidthPx by remember { mutableFloatStateOf(0f) }
  var isHoldingDock by remember { mutableStateOf(false) }
  var isDraggingLens by remember { mutableStateOf(false) }
  var pressedTabIndex by remember { mutableIntStateOf(-1) }
  var hoveredTabIndex by remember { mutableIntStateOf(safeSelectedIndex) }
  var openQuickActionsTab by remember { mutableStateOf<Int?>(null) }

  // Fractional lens position in tab coordinates [0f .. tabCount - 1]
  val lensPosition = remember { Animatable(safeSelectedIndex.toFloat()) }
  val dragStretch = remember { Animatable(0f) }

  // Sync sliding lens smoothly whenever external selectedIndex changes (e.g. Back button or direct tap)
  LaunchedEffect(safeSelectedIndex, skipAnimations) {
    if (!isDraggingLens) {
      hoveredTabIndex = safeSelectedIndex
      if (skipAnimations) {
        lensPosition.snapTo(safeSelectedIndex.toFloat())
      } else {
        lensPosition.animateTo(
          targetValue = safeSelectedIndex.toFloat(),
          animationSpec = spring(dampingRatio = 0.74f, stiffness = 460f)
        )
      }
    }
  }

  // Dismiss quick-action popover automatically if user switches tabs externally
  LaunchedEffect(safeSelectedIndex) {
    if (openQuickActionsTab != null && openQuickActionsTab != safeSelectedIndex) {
      openQuickActionsTab = null
    }
  }

  val dockScaleX by animateFloatAsState(
    targetValue = if (isHoldingDock && !skipAnimations) 1.022f else 1f,
    animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.68f, stiffness = 420f),
    label = "dock_hold_scale_x"
  )
  val dockScaleY by animateFloatAsState(
    targetValue = if (isHoldingDock && !skipAnimations) 1.045f else 1f,
    animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.68f, stiffness = 420f),
    label = "dock_hold_scale_y"
  )
  val lensHoldScale by animateFloatAsState(
    targetValue = when {
      skipAnimations -> 1f
      isDraggingLens -> 1.12f
      isHoldingDock -> 1.07f
      else -> 1f
    },
    animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.66f, stiffness = 460f),
    label = "dock_lens_hold_scale"
  )
  val lensGlowAlpha by animateFloatAsState(
    targetValue = when {
      isDraggingLens -> 0.42f
      isHoldingDock -> 0.30f
      else -> 0.14f
    },
    animationSpec = if (skipAnimations) snap() else tween(160),
    label = "dock_lens_glow_alpha"
  )

  val innerPadPx = with(density) { 5.dp.toPx() }
  val activePopupActions = openQuickActionsTab?.let { quickActionsByTab[it] }.orEmpty()

  Column(
    modifier = modifier
      .padding(horizontal = 18.dp)
      .widthIn(max = 420.dp)
      .fillMaxWidth(),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    // Floating Liquid Glass Quick-Action Bubble triggered by Holding a Tab
    AnimatedVisibility(
      visible = openQuickActionsTab != null && activePopupActions.isNotEmpty(),
      enter = if (skipAnimations) {
        fadeIn(snap())
      } else {
        fadeIn(tween(150)) +
          scaleIn(
            initialScale = 0.88f,
            transformOrigin = TransformOrigin(0.5f, 1f),
            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
          ) +
          slideInVertically(
            animationSpec = spring(dampingRatio = 0.76f, stiffness = 460f)
          ) { it / 3 }
      },
      exit = if (skipAnimations) {
        fadeOut(snap())
      } else {
        fadeOut(tween(120)) +
          scaleOut(
            targetScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 1f),
            animationSpec = tween(130)
          ) +
          slideOutVertically(animationSpec = tween(130)) { it / 4 }
      }
    ) {
      Row(
        modifier = Modifier
          .padding(bottom = 10.dp)
          .shadow(
            elevation = if (darkTheme) 18.dp else 10.dp,
            shape = RoundedCornerShape(22.dp),
            ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.46f else 0.12f),
            spotColor = Color.Black.copy(alpha = if (darkTheme) 0.54f else 0.18f)
          )
          .clip(RoundedCornerShape(22.dp))
          .then(
            if (supportsHazeBlur) {
              Modifier.hazeChild(state = effectiveHazeState!!, style = hazeStyle)
            } else {
              Modifier.background(fallbackSurfaceColor)
            }
          )
          .background(liquidGlassSheenBrush)
          .border(width = 1.dp, brush = opticalBorderBrush, shape = RoundedCornerShape(22.dp))
          .padding(horizontal = 6.dp, vertical = 5.dp)
          .testTag("dock_quick_actions_popup"),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        activePopupActions.forEach { action ->
          DockQuickActionChip(
            action = action,
            darkTheme = darkTheme,
            accentColor = scheme.primary,
            skipAnimations = skipAnimations,
            onDismissAndRun = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              openQuickActionsTab = null
              action.onClick()
            }
          )
        }
      }
    }

    // Main Floating Liquid Glass Navigation Island
    val dockShape = RoundedCornerShape(34.dp)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(70.dp)
        .graphicsLayer {
          scaleX = dockScaleX
          scaleY = dockScaleY
          transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
        .shadow(
          elevation = if (darkTheme) 22.dp else 12.dp,
          shape = dockShape,
          ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.48f else 0.12f),
          spotColor = Color.Black.copy(alpha = if (darkTheme) 0.56f else 0.18f)
        )
        .clip(dockShape)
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
          val pillRadius = 34.dp.toPx().coerceAtMost(size.height * 0.5f)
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
        .border(width = 1.dp, brush = opticalBorderBrush, shape = dockShape)
        .testTag("aurix_clean_dock"),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .padding(5.dp)
          .onSizeChanged { innerRowWidthPx = it.width.toFloat() }
          .pointerInput(tabCount, skipAnimations) {
            val dragSlopPx = viewConfiguration.touchSlop * 0.55f
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false)
              val width = size.width.toFloat().coerceAtLeast(1f)
              val slotW = width / tabCount.toFloat()
              val startX = down.position.x
              val startTab = (startX / slotW).toInt().coerceIn(0, tabCount - 1)

              isHoldingDock = true
              pressedTabIndex = startTab
              var dragging = false
              var longPressTriggered = false
              var lastCrossedTab = startTab
              var lastX = startX

              // Long-press timer: holding stationary for 380ms pops open Quick Actions for that tab
              val longPressJob: Job = scope.launch {
                delay(380L)
                if (isHoldingDock && !dragging) {
                  val actions = currentQuickActions[startTab].orEmpty()
                  if (actions.isNotEmpty()) {
                    longPressTriggered = true
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    openQuickActionsTab = if (openQuickActionsTab == startTab) null else startTab
                  }
                }
              }

              try {
                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                  if (change == null || !change.pressed) {
                    // Pointer released
                    longPressJob.cancel()
                    val finalTab = if (dragging) {
                      hoveredTabIndex.coerceIn(0, tabCount - 1)
                    } else {
                      startTab
                    }
                    isHoldingDock = false
                    isDraggingLens = false
                    pressedTabIndex = -1
                    scope.launch {
                      dragStretch.animateTo(
                        targetValue = 0f,
                        animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.65f, stiffness = 420f)
                      )
                    }
                    if (!longPressTriggered) {
                      openQuickActionsTab = null
                      hoveredTabIndex = finalTab
                      scope.launch {
                        if (skipAnimations) {
                          lensPosition.snapTo(finalTab.toFloat())
                        } else {
                          lensPosition.animateTo(
                            targetValue = finalTab.toFloat(),
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f)
                          )
                        }
                      }
                      if (finalTab != currentSelectedState) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        currentOnSelect(finalTab)
                      }
                    }
                    break
                  }

                  val x = change.position.x
                  val dxFromStart = x - startX
                  val stepDx = x - lastX
                  lastX = x

                  if (!dragging && abs(dxFromStart) > dragSlopPx) {
                    dragging = true
                    isDraggingLens = true
                    longPressJob.cancel()
                    openQuickActionsTab = null
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }

                  if (dragging) {
                    change.consume()
                    // Convert finger X to continuous fractional tab index with gentle edge rubber-banding
                    val rawFrac = (x - slotW * 0.5f) / slotW
                    val maxIdx = (tabCount - 1).toFloat()
                    val rubberBanded = when {
                      rawFrac < 0f -> rawFrac * 0.22f
                      rawFrac > maxIdx -> maxIdx + (rawFrac - maxIdx) * 0.22f
                      else -> rawFrac
                    }
                    scope.launch {
                      lensPosition.snapTo(rubberBanded)
                      val velocityStretch = (abs(stepDx) / 36f).coerceIn(0f, 0.14f)
                      dragStretch.snapTo(velocityStretch)
                    }
                    val targetTab = rawFrac.coerceIn(0f, maxIdx).let { kotlin.math.round(it).toInt() }
                      .coerceIn(0, tabCount - 1)
                    if (targetTab != lastCrossedTab) {
                      lastCrossedTab = targetTab
                      hoveredTabIndex = targetTab
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                  }
                }
              } finally {
                longPressJob.cancel()
                isHoldingDock = false
                isDraggingLens = false
                pressedTabIndex = -1
              }
            }
          }
      ) {
        // Continuous GPU-Accelerated Sliding Liquid Glass Lens Pill
        if (innerRowWidthPx > 1f) {
          val slotWidthPx = innerRowWidthPx / tabCount.toFloat()
          val slotWidthDp = with(density) { slotWidthPx.toDp() }
          Box(
            modifier = Modifier
              .width(slotWidthDp)
              .fillMaxHeight()
              .graphicsLayer {
                val stretch = dragStretch.value
                translationX = lensPosition.value * slotWidthPx
                scaleX = lensHoldScale + stretch
                scaleY = (lensHoldScale - stretch * 0.35f).coerceAtLeast(0.92f)
                transformOrigin = TransformOrigin(0.5f, 0.5f)
              }
              .drawBehind {
                if (size.width <= 1f || size.height <= 1f) return@drawBehind
                val r = size.height * 0.5f
                drawRoundRect(
                  brush = Brush.horizontalGradient(
                    colors = listOf(
                      scheme.primary.copy(alpha = lensGlowAlpha * 0.72f),
                      scheme.tertiary.copy(alpha = lensGlowAlpha * 0.58f)
                    )
                  ),
                  cornerRadius = CornerRadius(r, r)
                )
              }
              .clip(CircleShape)
              .background(activeLensBrush)
              .border(width = 0.9.dp, brush = activeLensBorderBrush, shape = CircleShape)
          )
        }

        // Foreground Tab Slots (Icons + Crisp Labels + Proximity Lift + Accessibility/Test Support)
        Row(
          modifier = Modifier.fillMaxSize(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          tabs.forEachIndexed { index, tab ->
            val isHighlighted = if (isDraggingLens) index == hoveredTabIndex else index == safeSelectedIndex
            val isSlotPressed = pressedTabIndex == index && !isDraggingLens

            // Proximity boost when the sliding glass lens glides over this tab
            val distFromLens = abs(lensPosition.value - index.toFloat()).coerceIn(0f, 1.25f)
            val lensProximity = (1f - distFromLens).coerceIn(0f, 1f)

            val slotScale by animateFloatAsState(
              targetValue = when {
                skipAnimations -> 1f
                isSlotPressed -> 0.91f
                isDraggingLens -> 1f + (0.14f * lensProximity)
                isHighlighted -> 1.03f
                else -> 1f
              },
              animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.68f, stiffness = 520f),
              label = "dock_slot_scale_$index"
            )
            val slotLiftPx by animateFloatAsState(
              targetValue = if (!skipAnimations && isDraggingLens) {
                with(density) { (-3.dp * lensProximity).toPx() }
              } else {
                0f
              },
              animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.74f, stiffness = 480f),
              label = "dock_slot_lift_$index"
            )
            val contentTint by animateColorAsState(
              targetValue = if (isHighlighted) activeContentColor else inactiveContentColor,
              animationSpec = if (skipAnimations) snap() else tween(160),
              label = "clean_dock_tint_$index"
            )
            val iconTint by animateColorAsState(
              targetValue = if (isHighlighted) activeIconAccent else inactiveContentColor,
              animationSpec = if (skipAnimations) snap() else tween(160),
              label = "clean_dock_icon_tint_$index"
            )

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .graphicsLayer {
                  scaleX = slotScale
                  scaleY = slotScale
                  translationY = slotLiftPx
                  transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(CircleShape)
                .semantics(mergeDescendants = true) {
                  role = Role.Tab
                  selected = index == safeSelectedIndex
                  contentDescription = tab.label
                  onClick {
                    openQuickActionsTab = null
                    if (index != safeSelectedIndex) {
                      onSelect(index)
                    }
                    true
                  }
                }
                .testTag("nav_tab_${tab.label.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 4.dp)
              ) {
                Icon(
                  imageVector = if (isHighlighted) tab.icon else tab.inactiveIcon,
                  contentDescription = null,
                  tint = iconTint,
                  modifier = Modifier.size(if (isHighlighted) 21.dp else 20.dp)
                )
                Spacer(modifier = Modifier.height(1.5.dp))
                Text(
                  text = tab.displayLabel,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = if (isHighlighted) FontWeight.Bold else FontWeight.Medium,
                    letterSpacing = (-0.1).sp,
                    lineHeight = 11.sp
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

@Composable
private fun DockQuickActionChip(
  action: DockQuickAction,
  darkTheme: Boolean,
  accentColor: Color,
  skipAnimations: Boolean,
  onDismissAndRun: () -> Unit
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val chipScale by animateFloatAsState(
    targetValue = if (isPressed && !skipAnimations) 0.92f else 1f,
    animationSpec = if (skipAnimations) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = 520f),
    label = "dock_quick_chip_${action.id}"
  )

  Row(
    modifier = Modifier
      .defaultMinSize(minHeight = 40.dp)
      .graphicsLayer {
        scaleX = chipScale
        scaleY = chipScale
      }
      .clip(CircleShape)
      .background(
        if (darkTheme) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.05f)
      )
      .clickable(
        interactionSource = interactionSource,
        indication = ripple(bounded = true, color = accentColor),
        onClick = onDismissAndRun
      )
      .padding(horizontal = 12.dp, vertical = 8.dp)
      .testTag("dock_quick_action_${action.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Icon(
      imageVector = action.icon,
      contentDescription = null,
      tint = accentColor,
      modifier = Modifier.size(16.dp)
    )
    Text(
      text = action.label,
      style = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
      ),
      color = if (darkTheme) Color.White else Color(0xFF0E111A),
      maxLines = 1,
      softWrap = false,
      overflow = TextOverflow.Ellipsis
    )
  }
}
