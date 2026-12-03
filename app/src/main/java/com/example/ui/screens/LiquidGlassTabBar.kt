package com.example.ui.screens

import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sqrt

data class TabItem(
  val label: String,
  val icon: ImageVector,
  val displayLabel: String = label
)

/**
 * Liquid-Glass Navigation Bar Themes:
 * - SYSTEM ("App Theme"): Automatically follows the app's System / Light / Dark / AMOLED theme
 *   and active Dynamic Album Art Color / Accent Color (`MaterialTheme.colorScheme.primary`).
 * - 5 Mood Glass Themes: Ocean, Sunset, Aurora, Midnight, Sakura (Sakura uses dark plum icons #3D1032).
 * Transitions between themes animate smoothly over 800ms (0.7–0.9s).
 */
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
    activeIconColor = Color(0xFF3D1032), // Dark plum icons for light Sakura theme
    dimmedIconColor = Color(0x824A1942),
    defaultBlurPx = 20f
  );

  companion object {
    const val DEFAULT_ID = "system"
    fun fromId(id: String?): LiquidGlassNavTheme =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: SYSTEM
  }
}

private const val THEME_TRANSITION_MS = 800 // 0.8s (within 0.7s to 0.9s spec)

/**
 * Non-recomposition mutable physics holder for locked 120Hz zero-jank lens tracking.
 * All per-frame values are stepped inside a single `withFrameNanos` loop or direct
 * pointer tracking and written to `MutableFloatState`s that are read ONLY inside
 * `drawBehind` and `graphicsLayer`.
 */
private class LiquidNavPhysicsState {
  var isPointerDown: Boolean = false
  var isActivelyDragging: Boolean = false
  var targetX: Float = 0f
  var currentX: Float = 0f
  var velX: Float = 0f
  var smoothedVelX: Float = 0f
  var overscrollPx: Float = 0f
  var pressTarget: Float = 0f
  var pressCurrent: Float = 0f
  var pressVel: Float = 0f
  var frameLoopJob: Job? = null
  var settleJob: Job? = null
  var commitNavJob: Job? = null
}

private fun stepNavSpring(
  value: Float,
  velocity: Float,
  target: Float,
  dtSeconds: Float,
  stiffness: Float,
  dampingRatio: Float,
  subSteps: Int = 4
): Pair<Float, Float> {
  val clampedDt = dtSeconds.coerceIn(1f / 240f, 1f / 30f)
  val steps = subSteps.coerceAtLeast(1)
  val subDt = clampedDt / steps
  val damping = 2f * dampingRatio * sqrt(stiffness)
  var curVal = value
  var curVel = velocity
  repeat(steps) {
    val accel = stiffness * (target - curVal) - damping * curVel
    curVel += accel * subDt
    curVal += curVel * subDt
  }
  return curVal to curVel
}

private fun applyRubberBandOverscroll(
  rawX: Float,
  minX: Float,
  maxX: Float,
  maxStretchPx: Float
): Pair<Float, Float> {
  return when {
    rawX < minX -> {
      val over = minX - rawX // positive
      val resisted = maxStretchPx * (1f - 1f / (1f + over / (maxStretchPx * 2.2f)))
      (minX - resisted) to -over
    }
    rawX > maxX -> {
      val over = rawX - maxX // positive
      val resisted = maxStretchPx * (1f - 1f / (1f + over / (maxStretchPx * 2.2f)))
      (maxX + resisted) to over
    }
    else -> rawX to 0f
  }
}

@Composable
fun LiquidGlassTabBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null,
  glassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  glassBlurPx: Float = 22f,
  commitOnDrag: Boolean = false
) {
  if (tabs.isEmpty()) return

  val context = LocalContext.current
  val view = LocalView.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val systemAnimScale = remember(context) {
    try {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
    } catch (_: Exception) {
      1.0f
    }
  }
  val skipAnimations = reducedMotion || systemAnimScale == 0f
  val currentSkipAnimations by rememberUpdatedState(skipAnimations)

  val scheme = MaterialTheme.colorScheme
  val appIsDark = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )

  val navTheme = remember(glassThemeId) {
    LiquidGlassNavTheme.fromId(glassThemeId)
  }
  val isSystemTheme = navTheme == LiquidGlassNavTheme.SYSTEM
  val effectiveIsLightGlass = when {
    isSystemTheme -> !appIsDark
    navTheme == LiquidGlassNavTheme.SAKURA -> true
    else -> !appIsDark && navTheme == LiquidGlassNavTheme.OCEAN && glassThemeId.isBlank()
  }

  val themeSpecColor = remember(skipAnimations) {
    if (skipAnimations) snap<Color>() else tween(durationMillis = THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }
  val themeSpecFloat = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else tween(durationMillis = THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }

  // Dynamic Color synchronization:
  // Active icon, label, lens glow, and rim follow MaterialTheme.colorScheme.primary (Dynamic Album Color / Accent Color).
  val dynamicPrimary = scheme.primary
  val targetGradStart = when {
    isSystemTheme -> ambientColors?.first ?: dynamicPrimary
    ambientColors != null -> lerp(navTheme.gradientStart, ambientColors.first, 0.35f)
    else -> lerp(navTheme.gradientStart, dynamicPrimary, 0.30f)
  }
  val targetGradMid = when {
    isSystemTheme -> scheme.secondary
    else -> lerp(navTheme.gradientMid, dynamicPrimary, 0.25f)
  }
  val targetGradEnd = when {
    isSystemTheme -> ambientColors?.second ?: scheme.tertiary
    ambientColors != null -> lerp(navTheme.gradientEnd, ambientColors.second, 0.35f)
    else -> navTheme.gradientEnd
  }
  val targetSurfaceBase = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> Color(0xFFFFF5FA)
    navTheme == LiquidGlassNavTheme.MIDNIGHT -> Color(0xFF0A0E1E)
    effectiveIsLightGlass -> lerp(Color.White, scheme.surfaceContainerLowest, 0.50f)
    else -> lerp(Color(0xFF141D30), scheme.surfaceContainerHigh, 0.68f)
  }

  // Active icon & label color follows Dynamic Color (scheme.primary) so changing song artwork or accent color
  // immediately updates the active tab icon and label!
  val targetActiveIconColor = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> lerp(navTheme.activeIconColor, dynamicPrimary, 0.25f)
    isSystemTheme && effectiveIsLightGlass -> lerp(dynamicPrimary, Color(0xFF0F172A), 0.10f)
    isSystemTheme -> lerp(dynamicPrimary, Color.White, 0.14f)
    effectiveIsLightGlass -> lerp(dynamicPrimary, Color(0xFF0F172A), 0.15f)
    else -> lerp(navTheme.activeIconColor, dynamicPrimary, 0.55f)
  }
  val targetDimmedIconColor = when {
    navTheme == LiquidGlassNavTheme.SAKURA -> navTheme.dimmedIconColor
    effectiveIsLightGlass -> Color(0xFF52607A).copy(alpha = 0.82f)
    isSystemTheme -> scheme.onSurfaceVariant.copy(alpha = 0.78f)
    else -> navTheme.dimmedIconColor
  }

  val gradStart by animateColorAsState(targetGradStart, themeSpecColor, label = "nav_grad_start")
  val gradMid by animateColorAsState(targetGradMid, themeSpecColor, label = "nav_grad_mid")
  val gradEnd by animateColorAsState(targetGradEnd, themeSpecColor, label = "nav_grad_end")
  val glassSurfaceBase by animateColorAsState(targetSurfaceBase, themeSpecColor, label = "nav_surface_base")
  val barGlassOpacity by animateFloatAsState(
    targetValue = if (effectiveIsLightGlass) 0.32f else navTheme.barGlassOpacity,
    animationSpec = themeSpecFloat,
    label = "nav_glass_opacity"
  )
  val rimStrength by animateFloatAsState(navTheme.rimStrength, themeSpecFloat, label = "nav_rim_strength")
  val activeIconColor by animateColorAsState(targetActiveIconColor, themeSpecColor, label = "nav_active_icon")
  val dimmedIconColor by animateColorAsState(targetDimmedIconColor, themeSpecColor, label = "nav_dimmed_icon")

  // Glass Frost / Refraction intensity from the 0..40 slider (pure GPU optical shaders — zero RenderEffect blur lag)
  val clampedBlurPx = glassBlurPx.coerceIn(0f, 40f)
  val frostStrength = (clampedBlurPx / 22f).coerceIn(0f, 1.65f)

  // Geometry:
  // - Bar: Width 92% of screen, max 380.dp, Height 68.dp, 40.dp corner radius, 6.dp inner padding.
  // - Lens: Width of one tab, 12.dp shorter than the bar (56.dp), 34.dp corner radius.
  val barHeightDp = 68.dp
  val barCornerDp = 40.dp
  val innerPadDp = 6.dp
  val lensBaseHeightPx = with(density) { (barHeightDp - innerPadDp * 2).toPx() } // 56.dp
  val lensCornerRadiusPx = with(density) { 34.dp.toPx() }
  val iconLiftMaxPx = with(density) { 2.dp.toPx() }
  val maxRubberStretchPx = with(density) { 12.dp.toPx() }

  var innerWidthPx by remember { mutableFloatStateOf(0f) }
  val tabCount = tabs.size
  val tabWidthPx = if (innerWidthPx > 0f) innerWidthPx / tabCount else 0f

  // Non-recomposition frame-locked physics states:
  // Read ONLY inside graphicsLayer and drawBehind / Canvas DrawScope for locked 120FPS motion.
  val physics = remember { LiquidNavPhysicsState() }
  val lensAnimX = remember { Animatable(0f) }
  val pressAnim = remember { Animatable(0f) }

  val renderLensXState = remember { mutableFloatStateOf(0f) }
  val renderPressState = remember { mutableFloatStateOf(0f) }
  val renderVelXState = remember { mutableFloatStateOf(0f) }
  val renderOverscrollState = remember { mutableFloatStateOf(0f) }
  var hasInitializedPosition by remember { mutableStateOf(false) }
  var lastTargetTabIndex by remember { mutableIntStateOf(selectedIndex.coerceIn(0, tabCount - 1)) }

  val currentSelected by rememberUpdatedState(selectedIndex.coerceIn(0, tabCount - 1))
  val currentOnSelect by rememberUpdatedState(onSelect)
  val currentCommitOnDrag by rememberUpdatedState(commitOnDrag)

  val performTickHaptic = remember(view, haptic) {
    {
      runCatching {
        val performed = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else {
          false
        }
        if (!performed) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
      }
      Unit
    }
  }

  /**
   * Launches the lens settle animation and coordinates `onSelect(clampedIdx)`:
   * - If `notifyOnSelect == true` and animations are active, we give the GPU lens spring a
   *   2-frame (22ms) head start so the touch release feels 100% instant and never shares
   *   its very first frame with a heavy destination screen mount (Home / Search / Library / Settings).
   * - If `skipAnimations == true`, `onSelect` is invoked synchronously so tests and
   *   reduced-motion users observe immediate navigation.
   */
  fun launchSettleToTab(
    targetIdx: Int,
    releaseVelX: Float,
    holdDelayMs: Long = 0L,
    notifyOnSelect: Boolean = false
  ) {
    val clampedIdx = targetIdx.coerceIn(0, tabCount - 1)
    lastTargetTabIndex = clampedIdx

    if (tabWidthPx <= 0f) {
      if (notifyOnSelect && clampedIdx != currentSelected) {
        currentOnSelect(clampedIdx)
      }
      return
    }
    val targetX = clampedIdx * tabWidthPx

    physics.frameLoopJob?.cancel()
    physics.frameLoopJob = null
    physics.settleJob?.cancel()
    physics.commitNavJob?.cancel()

    if (currentSkipAnimations) {
      physics.currentX = targetX
      physics.targetX = targetX
      physics.velX = 0f
      physics.smoothedVelX = 0f
      physics.overscrollPx = 0f
      physics.pressCurrent = 0f
      physics.pressVel = 0f
      renderLensXState.floatValue = targetX
      renderPressState.floatValue = 0f
      renderVelXState.floatValue = 0f
      renderOverscrollState.floatValue = 0f
      scope.launch {
        lensAnimX.snapTo(targetX)
        pressAnim.snapTo(0f)
      }
      if (notifyOnSelect && clampedIdx != currentSelected) {
        currentOnSelect(clampedIdx)
      }
      return
    }

    if (notifyOnSelect && clampedIdx != currentSelected) {
      val distanceRatio = (abs(targetX - physics.currentX) / tabWidthPx.coerceAtLeast(1f)).coerceIn(0f, 3f)
      // Give the lens settle animation a 18..28ms head-start before mounting the new destination screen
      val deferMs = if (distanceRatio > 0.25f) 24L else 14L
      physics.commitNavJob = scope.launch {
        delay(deferMs)
        if (lastTargetTabIndex == clampedIdx) {
          currentOnSelect(clampedIdx)
        }
      }
    }

    physics.settleJob = scope.launch {
      lensAnimX.snapTo(physics.currentX)
      pressAnim.snapTo(physics.pressCurrent)
      renderOverscrollState.floatValue = 0f
      physics.overscrollPx = 0f

      // Fast, critically-damped liquid settle spring
      val settleSpring = spring<Float>(dampingRatio = 0.82f, stiffness = 520f)
      val pressReleaseSpring = spring<Float>(dampingRatio = 0.86f, stiffness = 540f)

      val xJob = launch {
        lensAnimX.animateTo(
          targetValue = targetX,
          initialVelocity = releaseVelX,
          animationSpec = settleSpring
        ) {
          physics.currentX = value
          physics.velX = velocity
          physics.smoothedVelX = physics.smoothedVelX * 0.55f + velocity * 0.45f
          renderLensXState.floatValue = value
          renderVelXState.floatValue = physics.smoothedVelX
        }
        physics.currentX = targetX
        physics.velX = 0f
        physics.smoothedVelX = 0f
        renderLensXState.floatValue = targetX
        renderVelXState.floatValue = 0f
      }

      val pJob = launch {
        if (holdDelayMs > 0L) delay(holdDelayMs)
        pressAnim.animateTo(
          targetValue = 0f,
          initialVelocity = physics.pressVel,
          animationSpec = pressReleaseSpring
        ) {
          physics.pressCurrent = value
          physics.pressVel = velocity
          renderPressState.floatValue = value
        }
        physics.pressCurrent = 0f
        physics.pressVel = 0f
        renderPressState.floatValue = 0f
      }

      xJob.join()
      pJob.join()
    }
  }

  LaunchedEffect(selectedIndex, tabWidthPx, skipAnimations) {
    if (tabWidthPx <= 0f) return@LaunchedEffect
    val clampedIdx = selectedIndex.coerceIn(0, tabCount - 1)
    val targetX = clampedIdx * tabWidthPx

    if (!hasInitializedPosition || skipAnimations) {
      physics.frameLoopJob?.cancel()
      physics.settleJob?.cancel()
      physics.commitNavJob?.cancel()
      lensAnimX.snapTo(targetX)
      pressAnim.snapTo(0f)
      physics.currentX = targetX
      physics.targetX = targetX
      physics.velX = 0f
      physics.smoothedVelX = 0f
      physics.overscrollPx = 0f
      physics.pressCurrent = 0f
      physics.pressVel = 0f
      renderLensXState.floatValue = targetX
      renderPressState.floatValue = 0f
      renderVelXState.floatValue = 0f
      renderOverscrollState.floatValue = 0f
      lastTargetTabIndex = clampedIdx
      hasInitializedPosition = true
      return@LaunchedEffect
    }

    // Only trigger an external settle if selectedIndex changed from outside (e.g. Back button / shortcut),
    // never cancelling an already-running tap or drag-release settle animation!
    if (!physics.isPointerDown && clampedIdx != lastTargetTabIndex) {
      launchSettleToTab(targetIdx = clampedIdx, releaseVelX = physics.velX, notifyOnSelect = false)
    } else if (!physics.isPointerDown && physics.settleJob?.isActive != true && abs(physics.currentX - targetX) > 1f) {
      launchSettleToTab(targetIdx = clampedIdx, releaseVelX = 0f, notifyOnSelect = false)
    }
  }

  val barShape = remember { RoundedCornerShape(barCornerDp) }
  val reusableLensPath = remember { Path() }

  Box(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(barHeightDp)
      .focusable()
      .onKeyEvent { event ->
        if (event.type == KeyEventType.KeyDown) {
          when (event.key) {
            Key.DirectionLeft -> {
              val prev = (lastTargetTabIndex - 1).coerceAtLeast(0)
              if (prev != lastTargetTabIndex) {
                performTickHaptic()
                launchSettleToTab(targetIdx = prev, releaseVelX = 0f, notifyOnSelect = true)
              }
              true
            }
            Key.DirectionRight -> {
              val next = (lastTargetTabIndex + 1).coerceAtMost(tabCount - 1)
              if (next != lastTargetTabIndex) {
                performTickHaptic()
                launchSettleToTab(targetIdx = next, releaseVelX = 0f, notifyOnSelect = true)
              }
              true
            }
            else -> false
          }
        } else {
          false
        }
      }
      .graphicsLayer {
        // Subtle, responsive bar scale while held (read strictly in GPU layer phase)
        val p = if (skipAnimations) 0f else renderPressState.floatValue.coerceIn(0f, 1.2f)
        scaleX = 1f + 0.016f * p
        scaleY = 1f + 0.024f * p
      },
    contentAlignment = Alignment.Center
  ) {
    // 1. Soft Optical Drop Shadow
    Box(
      modifier = Modifier
        .matchParentSize()
        .drawBehind {
          if (size.width <= 0f || size.height <= 0f) return@drawBehind
          val r = 40.dp.toPx()
          val yOffset = 10.dp.toPx()
          val spread = 3.dp.toPx()
          val peakAlpha = if (effectiveIsLightGlass) 0.11f else 0.24f
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.Black.copy(alpha = peakAlpha * 0.45f),
                Color.Black.copy(alpha = peakAlpha),
                Color.Black.copy(alpha = peakAlpha * 0.15f)
              ),
              startY = yOffset - spread,
              endY = size.height + yOffset + 12.dp.toPx()
            ),
            topLeft = Offset(-spread * 0.5f, yOffset * 0.55f),
            size = Size(size.width + spread, size.height + yOffset * 0.45f),
            cornerRadius = CornerRadius(r, r)
          )
        }
    )

    // 2. Crystal-Clear Optical Liquid-Glass Capsule (Pure GPU gradients — zero per-frame RenderEffect blur lag!)
    Box(
      modifier = Modifier
        .matchParentSize()
        .clip(barShape)
        .drawBehind {
          val r = 40.dp.toPx()
          val corner = CornerRadius(r, r)

          // A. Translucent glass base synchronized with System / App Theme (Light, Dark, AMOLED)
          val baseAlpha = if (effectiveIsLightGlass) 0.86f else 0.80f
          drawRoundRect(
            color = glassSurfaceBase.copy(alpha = baseAlpha),
            cornerRadius = corner
          )

          // B. Subtle refractive color aura from active Dynamic Color / App Accent / Glass Theme
          val auraAlpha = (0.15f + 0.06f * frostStrength).coerceIn(0.08f, 0.28f)
          drawRoundRect(
            brush = Brush.linearGradient(
              colors = listOf(
                gradStart.copy(alpha = auraAlpha),
                gradMid.copy(alpha = auraAlpha * 0.75f),
                gradEnd.copy(alpha = auraAlpha)
              ),
              start = Offset.Zero,
              end = Offset(size.width, size.height)
            ),
            cornerRadius = corner
          )

          // C. 14% white optical glass frost fill (modulated by theme opacity & 0..40 frost slider)
          val whiteFrostAlpha = (barGlassOpacity * (0.72f + 0.28f * frostStrength)).coerceIn(0.06f, 0.48f)
          drawRoundRect(
            color = Color.White.copy(alpha = whiteFrostAlpha),
            cornerRadius = corner
          )

          // D. Crisp top inner specular highlight arc
          val topSpecAlpha = (if (effectiveIsLightGlass) 0.88f else 0.36f * rimStrength).coerceIn(0.14f, 0.95f)
          val specStroke = 1.4.dp.toPx()
          val specInset = specStroke * 0.5f
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(alpha = topSpecAlpha),
                Color.White.copy(alpha = topSpecAlpha * 0.16f),
                Color.Transparent
              ),
              startY = 0f,
              endY = size.height * 0.44f
            ),
            topLeft = Offset(specInset, specInset),
            size = Size(size.width - specStroke, size.height - specStroke),
            cornerRadius = CornerRadius(r - specInset, r - specInset),
            style = Stroke(width = specStroke)
          )

          // E. 1dp diagonal gradient rim tinted by active Dynamic Color
          val strokePx = 1.dp.toPx()
          val inset = strokePx * 0.5f
          val brightRimAlpha = (if (effectiveIsLightGlass) 0.85f else 0.54f * rimStrength).coerceIn(0.22f, 0.94f)
          val faintMiddleAlpha = (if (effectiveIsLightGlass) 0.28f else 0.12f * rimStrength).coerceIn(0.05f, 0.32f)
          val rimTopLeft = lerp(Color.White, gradStart, if (effectiveIsLightGlass) 0.22f else 0.30f)
          val rimBottomRight = lerp(Color.White, gradEnd, if (effectiveIsLightGlass) 0.22f else 0.30f)
          drawRoundRect(
            brush = Brush.linearGradient(
              colorStops = arrayOf(
                0.00f to rimTopLeft.copy(alpha = brightRimAlpha),
                0.26f to Color.White.copy(alpha = brightRimAlpha * 0.52f),
                0.50f to Color.White.copy(alpha = faintMiddleAlpha),
                0.74f to Color.White.copy(alpha = brightRimAlpha * 0.52f),
                1.00f to rimBottomRight.copy(alpha = brightRimAlpha)
              ),
              start = Offset.Zero,
              end = Offset(size.width, size.height)
            ),
            topLeft = Offset(inset, inset),
            size = Size(size.width - strokePx, size.height - strokePx),
            cornerRadius = CornerRadius(r - inset, r - inset),
            style = Stroke(width = strokePx)
          )
        }
    )

    // 3. Interactive Inner Container (6.dp inner padding -> 56.dp inner height)
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(innerPadDp)
        .onSizeChanged { innerWidthPx = it.width.toFloat() }
        .pointerInput(tabCount, tabWidthPx, skipAnimations) {
          if (tabWidthPx <= 0f) return@pointerInput
          val maxLensX = (tabCount - 1) * tabWidthPx
          val dragSlopPx = 2.dp.toPx()

          coroutineScope {
            while (true) {
              awaitPointerEventScope {
                val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: return@awaitPointerEventScope
                down.consume()

                val pressStartMs = System.currentTimeMillis()
                val startPos = down.position
                var lastPos = down.position
                var lastUptimeMillis = down.uptimeMillis
                var didDrag = false
                val pointerId = down.id

                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                // Cancel any active settle animation and start a single frame-locked 120Hz physics loop
                physics.settleJob?.cancel()
                physics.settleJob = null
                physics.commitNavJob?.cancel()
                physics.commitNavJob = null
                physics.isPointerDown = true
                physics.isActivelyDragging = false
                physics.pressTarget = 1f

                // Immediately kick off tactile pickup so the very first frame shows instant feedback
                if (!currentSkipAnimations && physics.pressCurrent < 0.22f) {
                  physics.pressCurrent = 0.22f
                  renderPressState.floatValue = 0.22f
                }

                // If user grabs inside the current lens pill, preserve grab offset so dragging (ទាញ) starts with zero jump!
                val startLensLeft = physics.currentX
                val startLensRight = startLensLeft + tabWidthPx
                val startedInLens = down.position.x in (startLensLeft - 12f)..(startLensRight + 12f)
                var grabOffsetFromCenter = if (startedInLens) {
                  down.position.x - (startLensLeft + tabWidthPx * 0.5f)
                } else {
                  0f
                }

                val pressedTabIdx = (down.position.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                if (startedInLens) {
                  physics.targetX = startLensLeft
                  physics.overscrollPx = 0f
                } else {
                  // Pressed on another tab: target the tapped tab center cleanly so clicking/holding never wiggles off-center
                  physics.targetX = (pressedTabIdx * tabWidthPx).coerceIn(0f, maxLensX)
                  physics.overscrollPx = 0f
                }

                var activeHoverTab = pressedTabIdx
                if (activeHoverTab != lastTargetTabIndex) {
                  performTickHaptic()
                  if (currentCommitOnDrag) {
                    lastTargetTabIndex = activeHoverTab
                    currentOnSelect(activeHoverTab)
                  }
                }

                physics.frameLoopJob?.cancel()
                physics.frameLoopJob = scope.launch {
                  var lastFrameNanos = 0L
                  while (isActive && physics.isPointerDown) {
                    withFrameNanos { frameNanos ->
                      if (!physics.isPointerDown) return@withFrameNanos
                      val dt = if (lastFrameNanos == 0L) {
                        1f / 120f
                      } else {
                        ((frameNanos - lastFrameNanos) / 1_000_000_000f)
                          .coerceIn(1f / 240f, 1f / 30f)
                      }
                      lastFrameNanos = frameNanos

                      if (currentSkipAnimations) {
                        physics.currentX = physics.targetX
                        physics.velX = 0f
                        physics.smoothedVelX = 0f
                        physics.pressCurrent = physics.pressTarget
                        physics.pressVel = 0f
                      } else {
                        // When actively dragging (ទាញ), pointer move events drive currentX directly (1:1 zero latency),
                        // and this loop only smoothly converges any remaining gap or press pickup scale.
                        val xStiffness = if (physics.isActivelyDragging) 2400f else 820f
                        val xDamping = if (physics.isActivelyDragging) 0.98f else 0.88f
                        val (nextX, nextVx) = stepNavSpring(
                          value = physics.currentX,
                          velocity = physics.velX,
                          target = physics.targetX,
                          dtSeconds = dt,
                          stiffness = xStiffness,
                          dampingRatio = xDamping,
                          subSteps = 4
                        )
                        val (nextP, nextVp) = stepNavSpring(
                          value = physics.pressCurrent,
                          velocity = physics.pressVel,
                          target = physics.pressTarget,
                          dtSeconds = dt,
                          stiffness = 680f,
                          dampingRatio = 0.84f,
                          subSteps = 4
                        )
                        physics.currentX = nextX
                        physics.velX = nextVx
                        physics.pressCurrent = nextP
                        physics.pressVel = nextVp
                        val smoothFactor = 1f - exp(-28f * dt)
                        physics.smoothedVelX += (nextVx - physics.smoothedVelX) * smoothFactor
                      }

                      renderLensXState.floatValue = physics.currentX
                      renderPressState.floatValue = physics.pressCurrent
                      renderVelXState.floatValue = physics.smoothedVelX
                      renderOverscrollState.floatValue = physics.overscrollPx
                    }
                  }
                }

                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                  if (change == null || !change.pressed) {
                    if (change != null) {
                      velocityTracker.addPosition(change.uptimeMillis, change.position)
                    }
                    physics.isPointerDown = false
                    physics.isActivelyDragging = false
                    physics.pressTarget = 0f

                    val vX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                      .takeIf { it.isFinite() }?.coerceIn(-4800f, 4800f) ?: 0f
                    val elapsed = System.currentTimeMillis() - pressStartMs

                    val nearestIdx = if (!didDrag) {
                      (lastPos.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                    } else {
                      (physics.currentX / tabWidthPx).roundToInt().coerceIn(0, tabCount - 1)
                    }

                    // A quick flick carries the lens to the next tab
                    val flickCarry = if (didDrag && abs(vX) > 420f) {
                      vX.sign.toInt()
                    } else {
                      0
                    }
                    val finalIdx = (nearestIdx + flickCarry).coerceIn(0, tabCount - 1)

                    if (finalIdx != activeHoverTab) {
                      performTickHaptic()
                    }

                    val releaseVel = if (abs(vX) > abs(physics.velX)) {
                      vX
                    } else {
                      physics.velX * 0.65f + vX * 0.35f
                    }
                    val holdRemain = if (!didDrag) (45L - elapsed).coerceAtLeast(0L) else 0L

                    // Settle lens with a 2-frame head-start before mounting the destination screen so release is 100% butter-smooth
                    launchSettleToTab(
                      targetIdx = finalIdx,
                      releaseVelX = releaseVel,
                      holdDelayMs = holdRemain,
                      notifyOnSelect = true
                    )
                    break
                  }

                  change.consume()
                  val dtMoveSec = ((change.uptimeMillis - lastUptimeMillis).coerceIn(1L, 64L)) / 1000f
                  lastUptimeMillis = change.uptimeMillis
                  lastPos = change.position
                  velocityTracker.addPosition(change.uptimeMillis, change.position)

                  val dxTotal = change.position.x - startPos.x
                  val dyTotal = change.position.y - startPos.y
                  if (!didDrag && (abs(dxTotal) > dragSlopPx || (dxTotal * dxTotal + dyTotal * dyTotal) > dragSlopPx * dragSlopPx * 2f)) {
                    didDrag = true
                    physics.isActivelyDragging = true
                  }

                  if (didDrag) {
                    // Smoothly decay grabOffsetFromCenter as user drags across the bar
                    grabOffsetFromCenter *= 0.88f
                    val rawX = (change.position.x - grabOffsetFromCenter) - tabWidthPx * 0.5f
                    val (rubberX, overPx) = applyRubberBandOverscroll(
                      rawX = rawX,
                      minX = 0f,
                      maxX = maxLensX,
                      maxStretchPx = maxRubberStretchPx
                    )
                    physics.targetX = rubberX
                    physics.overscrollPx = overPx

                    // Direct 1:1 finger tracking during active drag (ទាញ):
                    // If the lens is already under the finger, lock 1:1 with zero spring lag;
                    // if catching up from another tab, blend rapidly toward the finger within a couple of frames.
                    val gap = rubberX - physics.currentX
                    val directStep = if (abs(gap) < tabWidthPx * 0.35f) {
                      rubberX
                    } else {
                      physics.currentX + gap * 0.52f
                    }
                    val instantVx = ((directStep - physics.currentX) / dtMoveSec).coerceIn(-4800f, 4800f)
                    physics.currentX = directStep
                    physics.velX = instantVx
                    physics.smoothedVelX = physics.smoothedVelX * 0.55f + instantVx * 0.45f

                    renderLensXState.floatValue = physics.currentX
                    renderVelXState.floatValue = physics.smoothedVelX
                    renderOverscrollState.floatValue = physics.overscrollPx

                    val liveIdx = ((rubberX + tabWidthPx * 0.5f) / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                    if (liveIdx != activeHoverTab) {
                      activeHoverTab = liveIdx
                      performTickHaptic()
                      if (currentCommitOnDrag && liveIdx != currentSelected) {
                        lastTargetTabIndex = liveIdx
                        currentOnSelect(liveIdx)
                      }
                    }
                  }
                }
              }
            }
          }
        }
    ) {
      // A. Liquid-Glass Lens (Hardware-accelerated DrawScope only — 0 recompositions per frame!)
      Box(
        modifier = Modifier
          .matchParentSize()
          .graphicsLayer { clip = false }
          .drawBehind {
            if (tabWidthPx <= 0f || size.width <= 0f || size.height <= 0f) return@drawBehind

            val p = if (skipAnimations) 0f else renderPressState.floatValue.coerceIn(0f, 1.2f)
            val safeVx = if (skipAnimations) 0f else renderVelXState.floatValue
            val safeOverscroll = if (skipAnimations) 0f else renderOverscrollState.floatValue
            val safeLensX = renderLensXState.floatValue

            // Balanced lens pickup scale (+8% width, +6% height) + velocity stretch & perpendicular squash
            val holdScaleW = 1f + 0.08f * p
            val holdScaleH = 1f + 0.06f * p
            val speedRatio = min(abs(safeVx) / 3600f, 0.14f)
            val rubberRatio = min(abs(safeOverscroll) / (tabWidthPx.coerceAtLeast(1f) * 0.90f), 0.14f)
            val stretchX = 1f + speedRatio + rubberRatio * 0.75f
            val squashY = (1f - speedRatio * 0.34f - rubberRatio * 0.28f).coerceAtLeast(0.86f)

            val lensW = (tabWidthPx * holdScaleW * stretchX).coerceAtLeast(1f)
            val lensH = (lensBaseHeightPx * holdScaleH * squashY).coerceAtLeast(1f)
            val centerX = safeLensX + tabWidthPx * 0.5f + safeOverscroll * 0.12f
            val centerY = size.height * 0.5f

            val left = centerX - lensW * 0.5f
            val top = centerY - lensH * 0.5f
            val r = min(lensCornerRadiusPx * (1f + 0.06f * p), lensH * 0.5f)
            val corner = CornerRadius(r, r)
            val topLeft = Offset(left, top)
            val lensSize = Size(lensW, lensH)
            val rr = RoundRect(
              rect = Rect(left, top, left + lensW, top + lensH),
              cornerRadius = corner
            )

            // 1. Subtle floating shadow under the glass lens pill
            val shadowY = (2f + 2f * p).dp.toPx()
            val shadowAlpha = if (effectiveIsLightGlass) (0.07f + 0.04f * p) else (0.18f + 0.08f * p)
            drawRoundRect(
              color = Color.Black.copy(alpha = shadowAlpha),
              topLeft = Offset(left, top + shadowY),
              size = lensSize,
              cornerRadius = corner
            )

            // 2. Chromatic edge refraction (RGB dispersion split at lens meniscus edges, stronger while held)
            val supportsRefraction = !skipAnimations && clampedBlurPx >= 2f
            if (supportsRefraction) {
              val chromaStrength = ((0.18f + 0.48f * p) * (0.65f + 0.35f * (clampedBlurPx / 40f))).coerceIn(0f, 0.80f)
              val shiftPx = (1.2f + 1.8f * p).dp.toPx()
              val chromaStroke = (1.3f + 0.6f * p).dp.toPx()

              // Red channel edge refraction (shifted left/up)
              drawRoundRect(
                brush = Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xFFFF3B5C).copy(alpha = 0.32f * chromaStrength),
                    Color.Transparent,
                    Color(0xFFFF3B5C).copy(alpha = 0.12f * chromaStrength)
                  ),
                  startX = rr.left - shiftPx,
                  endX = rr.right
                ),
                topLeft = Offset(rr.left - shiftPx * 0.5f, rr.top - shiftPx * 0.22f),
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = chromaStroke)
              )

              // Green channel harmonic mid-refraction
              drawRoundRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color(0xFF2EE59D).copy(alpha = 0.22f * chromaStrength),
                    Color.Transparent,
                    Color(0xFF2EE59D).copy(alpha = 0.18f * chromaStrength)
                  ),
                  startY = rr.top,
                  endY = rr.bottom
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = chromaStroke * 0.88f)
              )

              // Blue channel edge refraction (shifted right/down)
              drawRoundRect(
                brush = Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = 0.12f * chromaStrength),
                    Color.Transparent,
                    Color(0xFF38BDF8).copy(alpha = 0.36f * chromaStrength)
                  ),
                  startX = rr.left,
                  endX = rr.right + shiftPx
                ),
                topLeft = Offset(rr.left + shiftPx * 0.5f, rr.top + shiftPx * 0.22f),
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = chromaStroke)
              )
            }

            // 3. Optical Glass Lens Fill + Dynamic Color Caustic Glow + Convex Top Specular Sheen
            reusableLensPath.rewind()
            reusableLensPath.addRoundRect(rr)
            clipPath(reusableLensPath) {
              // 28% white fill at 40% strength + brightness boost while held
              val topFillAlpha = if (effectiveIsLightGlass) (0.72f + 0.14f * p) else (0.20f + 0.12f * p)
              val bottomFillAlpha = if (effectiveIsLightGlass) (0.50f + 0.12f * p) else (0.10f + 0.08f * p)
              drawRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color.White.copy(alpha = topFillAlpha.coerceIn(0.10f, 0.90f)),
                    Color.White.copy(alpha = bottomFillAlpha.coerceIn(0.08f, 0.75f))
                  ),
                  startY = rr.top,
                  endY = rr.bottom
                ),
                topLeft = topLeft,
                size = lensSize
              )

              // Dynamic Color caustic highlight inside the lens
              drawRect(
                brush = Brush.radialGradient(
                  colors = listOf(
                    gradStart.copy(alpha = if (effectiveIsLightGlass) (0.22f + 0.10f * p) else (0.30f + 0.14f * p)),
                    gradEnd.copy(alpha = if (effectiveIsLightGlass) (0.10f + 0.06f * p) else (0.14f + 0.08f * p)),
                    Color.Transparent
                  ),
                  center = Offset(rr.left + rr.width * 0.5f, rr.top + rr.height * 0.26f),
                  radius = (rr.width * 0.90f).coerceAtLeast(1f)
                ),
                topLeft = topLeft,
                size = lensSize
              )

              // Soft inner radial glass glow
              drawRect(
                brush = Brush.radialGradient(
                  colors = listOf(
                    Color.White.copy(alpha = (0.26f + 0.16f * p) * rimStrength),
                    Color.White.copy(alpha = 0.06f * rimStrength),
                    Color.Transparent
                  ),
                  center = Offset(rr.left + rr.width * 0.5f, rr.top + rr.height * 0.34f),
                  radius = (maxOf(rr.width, rr.height) * 0.72f).coerceAtLeast(1f)
                ),
                topLeft = topLeft,
                size = lensSize
              )
            }

            // 4. Diagonal specular rim gradient on the lens tinted by Dynamic Color
            val lensRimStroke = (1.2f + 0.35f * p).dp.toPx()
            val lensRimBright = (0.78f * rimStrength + 0.14f * p).coerceIn(0.32f, 0.96f)
            val lensRimMid = (0.20f * rimStrength).coerceIn(0.08f, 0.40f)
            val lensRimAccent = lerp(Color.White, gradStart, 0.32f)
            drawRoundRect(
              brush = Brush.linearGradient(
                colorStops = arrayOf(
                  0.00f to Color.White.copy(alpha = lensRimBright),
                  0.32f to lensRimAccent.copy(alpha = lensRimBright * 0.62f),
                  0.50f to Color.White.copy(alpha = lensRimMid),
                  0.68f to lensRimAccent.copy(alpha = lensRimBright * 0.62f),
                  1.00f to Color.White.copy(alpha = lensRimBright)
                ),
                start = topLeft,
                end = Offset(rr.right, rr.bottom)
              ),
              topLeft = topLeft,
              size = lensSize,
              cornerRadius = corner,
              style = Stroke(width = lensRimStroke)
            )
          }
      )

      // B. 4 Equal Tabs Reacting Continuously to Lens Proximity in Draw/Layer Phases (0 Frame Recompositions!)
      Row(
        modifier = Modifier.matchParentSize(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        tabs.forEachIndexed { index, tab ->
          LiquidGlassNavTabSlot(
            index = index,
            tab = tab,
            isSelected = (index == selectedIndex),
            tabWidthPx = tabWidthPx,
            iconLiftMaxPx = iconLiftMaxPx,
            skipAnimations = skipAnimations,
            activeIconColor = activeIconColor,
            dimmedIconColor = dimmedIconColor,
            renderLensXState = renderLensXState,
            renderPressState = renderPressState,
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
          )
        }
      }
    }
  }
}

@Composable
private fun LiquidGlassNavTabSlot(
  index: Int,
  tab: TabItem,
  isSelected: Boolean,
  tabWidthPx: Float,
  iconLiftMaxPx: Float,
  skipAnimations: Boolean,
  activeIconColor: Color,
  dimmedIconColor: Color,
  renderLensXState: FloatState,
  renderPressState: FloatState,
  modifier: Modifier = Modifier
) {
  val housePath = remember { Path() }
  val doorPath = remember { Path() }
  val cardPath = remember { Path() }
  val shouldersPath = remember { Path() }

  fun computeProximity(): Float {
    val lensTabPos = if (tabWidthPx > 0f) {
      val x = renderLensXState.floatValue
      if (x.isFinite()) x / tabWidthPx else index.toFloat()
    } else {
      if (isSelected) index.toFloat() else -10f
    }
    return (1f - abs(lensTabPos - index)).coerceIn(0f, 1f)
  }

  Box(
    modifier = modifier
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
      // Outline Icon (22.dp, 1.8.dp stroke, round caps)
      // Refined scale (+12% active, +4% extra when held) & 2.dp lift so it never looks overly large on click,
      // and interpolates Dynamic Color smoothly in the Draw phase!
      Canvas(
        modifier = Modifier
          .size(22.dp)
          .graphicsLayer {
            if (!skipAnimations) {
              val proximity = computeProximity()
              val holdBoost = renderPressState.floatValue.coerceIn(0f, 1.15f)
              val iconScale = 1f + (0.12f * proximity) + (0.04f * holdBoost * proximity)
              scaleX = iconScale
              scaleY = iconScale
              translationY = -iconLiftMaxPx * proximity
            }
          }
      ) {
        val proximity = computeProximity()
        val reactiveColor = lerp(dimmedIconColor, activeIconColor, proximity)
        val strokePx = 1.8.dp.toPx()
        val stroke = Stroke(
          width = strokePx,
          cap = StrokeCap.Round,
          join = StrokeJoin.Round
        )
        when (index % 4) {
          0 -> drawHomeOutlineIcon(reactiveColor, stroke, housePath, doorPath)
          1 -> drawSearchOutlineIcon(reactiveColor, stroke)
          2 -> drawLibraryOutlineIcon(reactiveColor, stroke, cardPath)
          else -> drawProfileOutlineIcon(reactiveColor, stroke, shouldersPath)
        }
      }

      Spacer(modifier = Modifier.height(3.dp))

      // 11.sp Label below icon:
      // Uses constant FontWeight.SemiBold (zero text layout pass on tab change) and tints dynamically
      // by lens proximity in the Draw phase so label color tracks the sliding lens in real time!
      Text(
        text = tab.displayLabel,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = Color.White,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
          .graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
          }
          .drawWithContent {
            val proximity = computeProximity()
            val reactiveLabelColor = lerp(dimmedIconColor, activeIconColor, proximity)
            drawContent()
            drawRect(
              color = reactiveLabelColor,
              blendMode = BlendMode.SrcIn
            )
          }
      )
    }
  }
}

private fun DrawScope.drawHomeOutlineIcon(
  color: Color,
  stroke: Stroke,
  housePath: Path,
  doorPath: Path
) {
  val w = size.width
  val h = size.height
  housePath.rewind()
  housePath.moveTo(w * 0.16f, h * 0.44f)
  housePath.lineTo(w * 0.50f, h * 0.15f)
  housePath.lineTo(w * 0.84f, h * 0.44f)
  housePath.lineTo(w * 0.84f, h * 0.82f)
  housePath.quadraticTo(w * 0.84f, h * 0.86f, w * 0.78f, h * 0.86f)
  housePath.lineTo(w * 0.22f, h * 0.86f)
  housePath.quadraticTo(w * 0.16f, h * 0.86f, w * 0.16f, h * 0.82f)
  housePath.close()
  drawPath(path = housePath, color = color, style = stroke)

  doorPath.rewind()
  doorPath.moveTo(w * 0.41f, h * 0.86f)
  doorPath.lineTo(w * 0.41f, h * 0.62f)
  doorPath.quadraticTo(w * 0.41f, h * 0.55f, w * 0.50f, h * 0.55f)
  doorPath.quadraticTo(w * 0.59f, h * 0.55f, w * 0.59f, h * 0.62f)
  doorPath.lineTo(w * 0.59f, h * 0.86f)
  drawPath(path = doorPath, color = color, style = stroke)
}

private fun DrawScope.drawSearchOutlineIcon(color: Color, stroke: Stroke) {
  val w = size.width
  val h = size.height
  val radius = w * 0.27f
  val center = Offset(w * 0.44f, h * 0.44f)
  drawCircle(
    color = color,
    radius = radius,
    center = center,
    style = stroke
  )
  drawLine(
    color = color,
    start = Offset(w * 0.64f, h * 0.64f),
    end = Offset(w * 0.84f, h * 0.84f),
    strokeWidth = stroke.width,
    cap = StrokeCap.Round
  )
}

private fun DrawScope.drawLibraryOutlineIcon(
  color: Color,
  stroke: Stroke,
  cardPath: Path
) {
  val w = size.width
  val h = size.height
  drawLine(
    color = color,
    start = Offset(w * 0.20f, h * 0.22f),
    end = Offset(w * 0.20f, h * 0.82f),
    strokeWidth = stroke.width,
    cap = StrokeCap.Round
  )
  drawLine(
    color = color,
    start = Offset(w * 0.36f, h * 0.18f),
    end = Offset(w * 0.36f, h * 0.82f),
    strokeWidth = stroke.width,
    cap = StrokeCap.Round
  )
  cardPath.rewind()
  cardPath.moveTo(w * 0.52f, h * 0.22f)
  cardPath.lineTo(w * 0.78f, h * 0.28f)
  cardPath.lineTo(w * 0.82f, h * 0.82f)
  cardPath.lineTo(w * 0.52f, h * 0.82f)
  cardPath.close()
  drawPath(path = cardPath, color = color, style = stroke)
}

private fun DrawScope.drawProfileOutlineIcon(
  color: Color,
  stroke: Stroke,
  shouldersPath: Path
) {
  val w = size.width
  val h = size.height
  drawCircle(
    color = color,
    radius = w * 0.16f,
    center = Offset(w * 0.50f, h * 0.33f),
    style = stroke
  )
  shouldersPath.rewind()
  shouldersPath.moveTo(w * 0.20f, h * 0.83f)
  shouldersPath.quadraticTo(w * 0.22f, h * 0.59f, w * 0.50f, h * 0.59f)
  shouldersPath.quadraticTo(w * 0.78f, h * 0.59f, w * 0.80f, h * 0.83f)
  drawPath(path = shouldersPath, color = color, style = stroke)
}
