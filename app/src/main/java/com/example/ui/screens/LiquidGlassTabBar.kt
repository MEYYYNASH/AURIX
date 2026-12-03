package com.example.ui.screens

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sign

data class TabItem(
  val label: String,
  val icon: ImageVector,
  val displayLabel: String = label
)

/**
 * 5 Liquid-Glass themes: Ocean, Sunset, Aurora, Midnight, Sakura.
 * Each theme defines the background gradient, glass fill opacity, rim strength,
 * active/dimmed icon & label colors (Sakura uses dark plum icons), and default blur.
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
  OCEAN(
    id = "ocean",
    displayName = "Ocean",
    isLight = false,
    gradientStart = Color(0xFF072A4C),
    gradientMid = Color(0xFF0284C7),
    gradientEnd = Color(0xFF38BDF8),
    barGlassOpacity = 0.14f,
    rimStrength = 1.00f,
    activeIconColor = Color(0xFFFFFFFF),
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
    activeIconColor = Color(0xFFFFFBF5),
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
    activeIconColor = Color(0xFFF0FDFA),
    dimmedIconColor = Color(0x82CCFBF1),
    defaultBlurPx = 22f
  ),
  MIDNIGHT(
    id = "midnight",
    displayName = "Midnight",
    isLight = false,
    gradientStart = Color(0xFF060916),
    gradientMid = Color(0xFF1E1B4B),
    gradientEnd = Color(0xFF3730A3),
    barGlassOpacity = 0.11f,
    rimStrength = 0.88f,
    activeIconColor = Color(0xFFF8FAFC),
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
    const val DEFAULT_ID = "ocean"
    fun fromId(id: String?): LiquidGlassNavTheme =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: OCEAN
  }
}

private const val THEME_TRANSITION_MS = 800 // 0.8s (within 0.7s to 0.9s spec)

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
  glassBlurPx: Float = 22f
) {
  if (tabs.isEmpty()) return

  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current

  val systemAnimScale = remember(context) {
    try {
      Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1.0f)
    } catch (_: Exception) {
      1.0f
    }
  }
  val skipAnimations = reducedMotion || systemAnimScale == 0f

  val navTheme = remember(glassThemeId, darkThemeOverride) {
    val parsed = LiquidGlassNavTheme.fromId(glassThemeId)
    if (darkThemeOverride == false && parsed == LiquidGlassNavTheme.OCEAN && glassThemeId.isBlank()) {
      LiquidGlassNavTheme.SAKURA
    } else {
      parsed
    }
  }

  val themeSpecColor = remember(skipAnimations) {
    if (skipAnimations) snap<Color>() else tween(durationMillis = THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }
  val themeSpecFloat = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else tween(durationMillis = THEME_TRANSITION_MS, easing = FastOutSlowInEasing)
  }

  // Smooth 0.8s transitions between Ocean, Sunset, Aurora, Midnight, and Sakura
  val gradStart by animateColorAsState(
    targetValue = ambientColors?.first?.let { lerp(navTheme.gradientStart, it, 0.35f) } ?: navTheme.gradientStart,
    animationSpec = themeSpecColor,
    label = "nav_theme_grad_start"
  )
  val gradMid by animateColorAsState(
    targetValue = navTheme.gradientMid,
    animationSpec = themeSpecColor,
    label = "nav_theme_grad_mid"
  )
  val gradEnd by animateColorAsState(
    targetValue = ambientColors?.second?.let { lerp(navTheme.gradientEnd, it, 0.35f) } ?: navTheme.gradientEnd,
    animationSpec = themeSpecColor,
    label = "nav_theme_grad_end"
  )
  val barGlassOpacity by animateFloatAsState(
    targetValue = navTheme.barGlassOpacity,
    animationSpec = themeSpecFloat,
    label = "nav_theme_glass_opacity"
  )
  val rimStrength by animateFloatAsState(
    targetValue = navTheme.rimStrength,
    animationSpec = themeSpecFloat,
    label = "nav_theme_rim_strength"
  )
  val activeIconColor by animateColorAsState(
    targetValue = navTheme.activeIconColor,
    animationSpec = themeSpecColor,
    label = "nav_theme_active_icon"
  )
  val dimmedIconColor by animateColorAsState(
    targetValue = navTheme.dimmedIconColor,
    animationSpec = themeSpecColor,
    label = "nav_theme_dim_icon"
  )
  val effectiveBlurDp = glassBlurPx.coerceIn(0f, 40f).dp

  // Exact Geometry from specification:
  // - Bar: Width 92% of screen, max 380.dp, Height 68.dp, 40.dp corner radius, 6.dp inner padding.
  // - Lens: Width of one tab, 12.dp shorter than the bar (56.dp), 34.dp corner radius.
  val barHeightDp = 68.dp
  val barCornerDp = 40.dp
  val innerPadDp = 6.dp
  val lensBaseHeightPx = with(density) { (barHeightDp - innerPadDp * 2).toPx() } // 56.dp (12.dp shorter than 68.dp bar)
  val lensCornerRadiusPx = with(density) { 34.dp.toPx() }
  val iconLiftMaxPx = with(density) { 3.dp.toPx() }

  var innerWidthPx by remember { mutableFloatStateOf(0f) }
  val tabCount = tabs.size
  val tabWidthPx = if (innerWidthPx > 0f) innerWidthPx / tabCount else 0f

  // Frame-locked Animatables so 120Hz lens tracking and stretch never trigger layout recomposition
  val lensX = remember { Animatable(0f) }
  val pressProgress = remember { Animatable(0f) }
  var velocityX by remember { mutableFloatStateOf(0f) }
  var overscrollPx by remember { mutableFloatStateOf(0f) }
  var isPointerActive by remember { mutableStateOf(false) }

  val currentSelected by rememberUpdatedState(selectedIndex)
  val currentOnSelect by rememberUpdatedState(onSelect)

  // Springs, not fixed-duration animations:
  // - Firm and tight while dragging
  // - Soft with one gentle overshoot when settling
  val dragXSpring = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else spring(dampingRatio = 0.88f, stiffness = 540f)
  }
  val settleXSpring = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else spring(dampingRatio = 0.67f, stiffness = 230f)
  }
  val pressSpring = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else spring(dampingRatio = 0.72f, stiffness = 290f)
  }

  LaunchedEffect(selectedIndex, tabWidthPx) {
    if (tabWidthPx > 0f && !isPointerActive) {
      val target = selectedIndex.coerceIn(0, tabCount - 1) * tabWidthPx
      if (abs(lensX.value - target) > 0.5f) {
        lensX.animateTo(target, settleXSpring)
      } else {
        lensX.snapTo(target)
      }
    }
  }

  fun computeLensRoundRect(rowSize: Size): RoundRect {
    if (tabWidthPx <= 0f || rowSize.width <= 0f || rowSize.height <= 0f) {
      return RoundRect(0f, 0f, 0f, 0f, CornerRadius.Zero)
    }
    val p = if (skipAnimations) 0f else (pressProgress.value.takeIf { it.isFinite() }?.coerceIn(0f, 1.3f) ?: 0f)
    val safeVx = if (skipAnimations) 0f else (velocityX.takeIf { it.isFinite() } ?: 0f)
    val safeOverscroll = if (skipAnimations) 0f else (overscrollPx.takeIf { it.isFinite() } ?: 0f)

    // Lens grows to ~1.2x when held, stretches slightly with speed/overscroll, and squashes the other way
    val holdScale = 1f + 0.20f * p
    val speedRatio = min(abs(safeVx) / 3400f, 0.18f)
    val rubberRatio = min(abs(safeOverscroll) / (tabWidthPx.coerceAtLeast(1f) * 0.9f), 0.16f)
    val stretchX = 1f + speedRatio + rubberRatio * 0.85f
    val squashY = (1f - speedRatio * 0.42f - rubberRatio * 0.35f).coerceAtLeast(0.82f)

    val lensW = (tabWidthPx * holdScale * stretchX).coerceAtLeast(1f)
    val lensH = (lensBaseHeightPx * (1f + 0.14f * p) * squashY).coerceAtLeast(1f)

    val safeLensX = lensX.value.takeIf { it.isFinite() } ?: 0f
    val centerX = safeLensX + tabWidthPx * 0.5f + safeOverscroll * 0.15f
    val centerY = rowSize.height * 0.5f

    val left = centerX - lensW * 0.5f
    val top = centerY - lensH * 0.5f
    val r = min(lensCornerRadiusPx * (1f + 0.12f * p), lensH * 0.5f)
    return RoundRect(
      rect = Rect(left, top, left + lensW, top + lensH),
      cornerRadius = CornerRadius(r, r)
    )
  }

  val barShape = remember { RoundedCornerShape(barCornerDp) }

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
              val prev = (currentSelected - 1).coerceAtLeast(0)
              if (prev != currentSelected) {
                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                currentOnSelect(prev)
              }
              true
            }
            Key.DirectionRight -> {
              val next = (currentSelected + 1).coerceAtMost(tabCount - 1)
              if (next != currentSelected) {
                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                currentOnSelect(next)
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
        // Whole bar scales slightly while held: 1.035 wide, 1.06 tall
        val p = if (skipAnimations) 0f else pressProgress.value.coerceIn(0f, 1.25f)
        scaleX = 1f + 0.035f * p
        scaleY = 1f + 0.060f * p
      },
    contentAlignment = Alignment.Center
  ) {
    // 1. Soft Drop Shadow (0 12px 32px, 22% black)
    Box(
      modifier = Modifier
        .matchParentSize()
        .drawBehind {
          if (size.width <= 0f || size.height <= 0f) return@drawBehind
          val r = 40.dp.toPx()
          val yOffset = 12.dp.toPx()
          val spread = 4.dp.toPx()
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.Black.copy(alpha = 0.10f),
                Color.Black.copy(alpha = 0.22f),
                Color.Black.copy(alpha = 0.04f)
              ),
              startY = yOffset - spread,
              endY = size.height + yOffset + 16.dp.toPx()
            ),
            topLeft = Offset(-spread * 0.5f, yOffset * 0.65f),
            size = Size(size.width + spread, size.height + yOffset * 0.5f),
            cornerRadius = CornerRadius(r, r)
          )
        }
    )

    // 2. Bar Glass Pill (14% white fill modulated by theme, background blur 0..40px, saturation 1.8 tint, 1px diagonal gradient rim)
    Box(
      modifier = Modifier
        .matchParentSize()
        .clip(barShape)
    ) {
      // Blurred saturated theme gradient backdrop (fallback to plain translucent fill when blur == 0 or below API 31)
      Box(
        modifier = Modifier
          .matchParentSize()
          .then(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
              Modifier.blur(effectiveBlurDp)
            } else {
              Modifier
            }
          )
          .background(
            Brush.linearGradient(
              colors = listOf(
                gradStart.copy(alpha = if (navTheme.isLight) 0.74f else 0.62f),
                gradMid.copy(alpha = if (navTheme.isLight) 0.66f else 0.48f),
                gradEnd.copy(alpha = if (navTheme.isLight) 0.72f else 0.58f)
              ),
              start = Offset.Zero,
              end = Offset(900f, 240f)
            )
          )
      )

      // 14% white glass fill + 1px diagonal gradient rim (bright top-left & bottom-right, faint in the middle)
      Box(
        modifier = Modifier
          .matchParentSize()
          .drawBehind {
            val r = 40.dp.toPx()
            // Base 14% white fill (scaled by active theme opacity)
            drawRoundRect(
              color = Color.White.copy(alpha = barGlassOpacity.coerceIn(0.08f, 0.55f)),
              cornerRadius = CornerRadius(r, r)
            )

            // Subtle top specular sheen
            drawRoundRect(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.White.copy(alpha = (0.18f * rimStrength).coerceIn(0f, 0.45f)),
                  Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.48f
              ),
              cornerRadius = CornerRadius(r, r)
            )

            // 1px diagonal gradient rim: bright top-left and bottom-right, faint in the middle
            val strokePx = 1.dp.toPx()
            val inset = strokePx * 0.5f
            val brightRimAlpha = (0.58f * rimStrength).coerceIn(0.20f, 0.92f)
            val faintMiddleAlpha = (0.10f * rimStrength).coerceIn(0.04f, 0.24f)
            drawRoundRect(
              brush = Brush.linearGradient(
                colorStops = arrayOf(
                  0.00f to Color.White.copy(alpha = brightRimAlpha),
                  0.26f to Color.White.copy(alpha = brightRimAlpha * 0.52f),
                  0.50f to Color.White.copy(alpha = faintMiddleAlpha),
                  0.74f to Color.White.copy(alpha = brightRimAlpha * 0.52f),
                  1.00f to Color.White.copy(alpha = brightRimAlpha)
                ),
                start = Offset(0f, 0f),
                end = Offset(size.width, size.height)
              ),
              topLeft = Offset(inset, inset),
              size = Size(size.width - strokePx, size.height - strokePx),
              cornerRadius = CornerRadius(r - inset, r - inset),
              style = Stroke(width = strokePx)
            )
          }
      )
    }

    // 3. Interactive Inner Container (6.dp inner padding -> 56.dp inner height)
    Box(
      modifier = Modifier
        .matchParentSize()
        .padding(innerPadDp)
        .onSizeChanged { innerWidthPx = it.width.toFloat() }
        .pointerInput(tabCount, tabWidthPx, skipAnimations) {
          if (tabWidthPx <= 0f) return@pointerInput
          val maxLensX = (tabCount - 1) * tabWidthPx
          val touchSlopSq = viewConfiguration.touchSlop * viewConfiguration.touchSlop
          var releaseJob: Job? = null

          coroutineScope {
            while (true) {
              awaitPointerEventScope {
                val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: return@awaitPointerEventScope
                down.consume()
                releaseJob?.cancel()
                val pressStartMs = System.currentTimeMillis()
                isPointerActive = true
                val startPos = down.position
                var didDrag = false
                var activeIndex = currentSelected.coerceIn(0, tabCount - 1)
                val velocityTracker = VelocityTracker()
                velocityTracker.addPosition(down.uptimeMillis, down.position)

                // Pressing anywhere on the bar immediately picks up the lens
                launch { pressProgress.animateTo(1f, pressSpring) }
                val initialRawX = down.position.x - tabWidthPx * 0.5f
                val initialClampedX = initialRawX.coerceIn(0f, maxLensX)
                val initialTab = (down.position.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                if (initialTab != activeIndex) {
                  activeIndex = initialTab
                  runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                  currentOnSelect(initialTab)
                }
                launch { lensX.animateTo(initialClampedX, dragXSpring) }

                val pointerId = down.id
                var lastPos = down.position

                while (true) {
                  val event = awaitPointerEvent()
                  val change = event.changes.firstOrNull { it.id == pointerId } ?: event.changes.firstOrNull()
                  if (change == null || !change.pressed) {
                    val vX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                      .takeIf { it.isFinite() } ?: 0f
                    velocityX = vX
                    val elapsed = System.currentTimeMillis() - pressStartMs

                    val safeVal = lensX.value.takeIf { it.isFinite() } ?: 0f
                    val nearestIdx = if (!didDrag) {
                      (lastPos.x / tabWidthPx).toInt().coerceIn(0, tabCount - 1)
                    } else {
                      (safeVal / tabWidthPx).roundToInt().coerceIn(0, tabCount - 1)
                    }

                    // A quick flick carries the lens to the next tab
                    val flickCarry = if (didDrag && abs(vX) > 520f) {
                      vX.sign.toInt()
                    } else {
                      0
                    }
                    val finalIdx = (nearestIdx + flickCarry).coerceIn(0, tabCount - 1)

                    if (finalIdx != currentSelected) {
                      runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                      currentOnSelect(finalIdx)
                    }

                    val targetX = finalIdx * tabWidthPx
                    overscrollPx = 0f
                    launch { lensX.animateTo(targetX, settleXSpring) }
                    releaseJob = launch {
                      val remainingHold = if (!didDrag) (140L - elapsed).coerceAtLeast(0L) else 0L
                      if (remainingHold > 0L) delay(remainingHold)
                      isPointerActive = false
                      velocityX = 0f
                      pressProgress.animateTo(0f, pressSpring)
                    }
                    break
                  }

                  change.consume()
                  lastPos = change.position
                  velocityTracker.addPosition(change.uptimeMillis, change.position)

                  val dxTotal = change.position.x - startPos.x
                  val dyTotal = change.position.y - startPos.y
                  if (!didDrag && (dxTotal * dxTotal + dyTotal * dyTotal) > touchSlopSq) {
                    didDrag = true
                  }

                  if (didDrag || change.positionChange() != Offset.Zero) {
                    velocityX = runCatching { velocityTracker.calculateVelocity().x }.getOrDefault(0f)
                      .takeIf { it.isFinite() } ?: 0f
                    val rawX = change.position.x - tabWidthPx * 0.5f

                    // Rubber-band resistance at the ends instead of stopping hard
                    val rubberX: Float
                    when {
                      rawX < 0f -> {
                        rubberX = rawX * 0.24f
                        overscrollPx = rawX
                      }
                      rawX > maxLensX -> {
                        rubberX = maxLensX + (rawX - maxLensX) * 0.24f
                        overscrollPx = rawX - maxLensX
                      }
                      else -> {
                        rubberX = rawX
                        overscrollPx = 0f
                      }
                    }
                    launch { lensX.animateTo(rubberX, dragXSpring) }

                    val liveIdx = (rubberX / tabWidthPx).roundToInt().coerceIn(0, tabCount - 1)
                    if (liveIdx != activeIndex) {
                      activeIndex = liveIdx
                      runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                      currentOnSelect(liveIdx)
                    }
                  }
                }
              }
            }
          }
        }
    ) {
      // A. Liquid Glass Lens with Chromatic Edge Refraction, 28% White Fill at 40% Strength, Rim Gradient & Soft Inner Glow
      Box(
        modifier = Modifier
          .matchParentSize()
          .drawBehind {
            val rr = computeLensRoundRect(size)
            if (rr.width <= 0f || rr.height <= 0f) return@drawBehind
            val p = if (skipAnimations) 0f else pressProgress.value.coerceIn(0f, 1.2f)
            val corner = CornerRadius(rr.topLeftCornerRadius.x, rr.topLeftCornerRadius.y)
            val topLeft = Offset(rr.left, rr.top)
            val lensSize = Size(rr.width, rr.height)

            val lensPath = Path().apply { addRoundRect(rr) }

            // 1. Bent background refraction inside the lens edges + RGB chromatic dispersion split
            val supportsRefraction = !skipAnimations && glassBlurPx >= 4f
            if (supportsRefraction) {
              val chromaStrength = (0.24f + 0.56f * p).coerceIn(0f, 0.85f)
              val shiftPx = (1.6f + 2.4f * p).dp.toPx()

              // Red channel edge refraction (shifted left/up)
              drawRoundRect(
                brush = Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xFFFF3B5C).copy(alpha = 0.34f * chromaStrength),
                    Color.Transparent,
                    Color(0xFFFF3B5C).copy(alpha = 0.14f * chromaStrength)
                  ),
                  startX = rr.left - shiftPx,
                  endX = rr.right
                ),
                topLeft = Offset(rr.left - shiftPx * 0.55f, rr.top - shiftPx * 0.25f),
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = (1.6f + 0.8f * p).dp.toPx())
              )

              // Green channel harmonic mid-refraction
              drawRoundRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    Color(0xFF2EE59D).copy(alpha = 0.26f * chromaStrength),
                    Color.Transparent,
                    Color(0xFF2EE59D).copy(alpha = 0.22f * chromaStrength)
                  ),
                  startY = rr.top,
                  endY = rr.bottom
                ),
                topLeft = topLeft,
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = (1.4f + 0.6f * p).dp.toPx())
              )

              // Blue channel edge refraction (shifted right/down)
              drawRoundRect(
                brush = Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xFF38BDF8).copy(alpha = 0.14f * chromaStrength),
                    Color.Transparent,
                    Color(0xFF38BDF8).copy(alpha = 0.38f * chromaStrength)
                  ),
                  startX = rr.left,
                  endX = rr.right + shiftPx
                ),
                topLeft = Offset(rr.left + shiftPx * 0.55f, rr.top + shiftPx * 0.25f),
                size = lensSize,
                cornerRadius = corner,
                style = Stroke(width = (1.6f + 0.8f * p).dp.toPx())
              )

              // Bent background caustic highlight inside the lens
              clipPath(lensPath) {
                drawRoundRect(
                  brush = Brush.radialGradient(
                    colors = listOf(
                      gradEnd.copy(alpha = 0.22f + 0.14f * p),
                      gradMid.copy(alpha = 0.10f + 0.08f * p),
                      Color.Transparent
                    ),
                    center = Offset(rr.left + rr.width * 0.5f, rr.top + rr.height * 0.22f),
                    radius = rr.width * 0.85f
                  ),
                  topLeft = topLeft,
                  size = lensSize,
                  cornerRadius = corner
                )
              }
            }

            // 2. Lens glass: 28% white fill at 40% strength + brightness boost while held
            val baseLensFillAlpha = if (navTheme.isLight) {
              (0.46f + 0.18f * p)
            } else {
              (0.28f * 0.55f + 0.14f * p)
            }
            drawRoundRect(
              color = Color.White.copy(alpha = baseLensFillAlpha.coerceIn(0.12f, 0.72f)),
              topLeft = topLeft,
              size = lensSize,
              cornerRadius = corner
            )

            // 3. Soft inner glow inside the lens
            drawRoundRect(
              brush = Brush.radialGradient(
                colors = listOf(
                  Color.White.copy(alpha = (0.24f + 0.18f * p) * rimStrength),
                  Color.White.copy(alpha = 0.06f * rimStrength),
                  Color.Transparent
                ),
                center = Offset(rr.left + rr.width * 0.5f, rr.top + rr.height * 0.38f),
                radius = maxOf(rr.width, rr.height) * 0.72f
              ),
              topLeft = topLeft,
              size = lensSize,
              cornerRadius = corner
            )

            // 4. Stronger diagonal rim gradient on the lens (bright top-left & bottom-right, soft center)
            val lensRimStroke = (1.25f + 0.55f * p).dp.toPx()
            val lensRimBright = (0.76f * rimStrength + 0.18f * p).coerceIn(0.30f, 0.98f)
            val lensRimMid = (0.18f * rimStrength).coerceIn(0.06f, 0.38f)
            drawRoundRect(
              brush = Brush.linearGradient(
                colorStops = arrayOf(
                  0.00f to Color.White.copy(alpha = lensRimBright),
                  0.32f to Color.White.copy(alpha = lensRimBright * 0.55f),
                  0.50f to Color.White.copy(alpha = lensRimMid),
                  0.68f to Color.White.copy(alpha = lensRimBright * 0.55f),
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

      // B. 4 Equal Tabs Reacting Continuously to the Lens Proximity
      Row(
        modifier = Modifier.matchParentSize(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        tabs.forEachIndexed { index, tab ->
          // Continuous lens proximity (1.0 when lens is centered on this tab, fading to 0.0 at adjacent tabs)
          val lensTabPos = if (tabWidthPx > 0f) {
            (lensX.value / tabWidthPx).takeIf { it.isFinite() } ?: selectedIndex.toFloat()
          } else {
            selectedIndex.toFloat()
          }
          val proximity = (1f - abs(lensTabPos - index)).coerceIn(0f, 1f)
          val holdBoost = if (skipAnimations) 0f else pressProgress.value.coerceIn(0f, 1.2f)
          val reactiveColor = lerp(dimmedIconColor, activeIconColor, proximity)

          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .semantics {
                role = Role.Tab
                selected = (index == selectedIndex)
                contentDescription = tab.label
              }
              .testTag("nav_tab_${tab.label.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              // Outline Icon (24.dp, 1.8.dp stroke, round caps)
              // Lifts 3.dp and scales up ~25% as the lens approaches, and more while held
              LiquidGlassOutlineTabIcon(
                tabIndex = index,
                color = reactiveColor,
                modifier = Modifier
                  .size(24.dp)
                  .graphicsLayer {
                    if (!skipAnimations) {
                      val iconScale = 1f + (0.25f * proximity) + (0.09f * holdBoost * proximity)
                      scaleX = iconScale
                      scaleY = iconScale
                      translationY = -iconLiftMaxPx * proximity * (1f + 0.25f * holdBoost)
                    }
                  }
              )
              Spacer(modifier = Modifier.height(3.dp))
              Text(
                text = tab.displayLabel,
                fontSize = 11.sp,
                lineHeight = 13.sp,
                fontWeight = if (proximity > 0.55f) FontWeight.Bold else FontWeight.Medium,
                color = reactiveColor,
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

/**
 * Custom 24.dp outline icons with exact 1.8.dp stroke width and round caps/joins
 * for the 4 tabs: Home (0), Search (1), Library (2), Profile / Settings (3).
 */
@Composable
private fun LiquidGlassOutlineTabIcon(
  tabIndex: Int,
  color: Color,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier) {
    val strokePx = 1.8.dp.toPx()
    val stroke = Stroke(
      width = strokePx,
      cap = StrokeCap.Round,
      join = StrokeJoin.Round
    )
    when (tabIndex % 4) {
      0 -> drawHomeOutlineIcon(color, stroke)
      1 -> drawSearchOutlineIcon(color, stroke)
      2 -> drawLibraryOutlineIcon(color, stroke)
      else -> drawProfileOutlineIcon(color, stroke)
    }
  }
}

private fun DrawScope.drawHomeOutlineIcon(color: Color, stroke: Stroke) {
  val w = size.width
  val h = size.height
  val housePath = Path().apply {
    moveTo(w * 0.16f, h * 0.44f)
    lineTo(w * 0.50f, h * 0.15f)
    lineTo(w * 0.84f, h * 0.44f)
    lineTo(w * 0.84f, h * 0.82f)
    quadraticTo(w * 0.84f, h * 0.86f, w * 0.78f, h * 0.86f)
    lineTo(w * 0.22f, h * 0.86f)
    quadraticTo(w * 0.16f, h * 0.86f, w * 0.16f, h * 0.82f)
    close()
  }
  drawPath(path = housePath, color = color, style = stroke)

  // Rounded doorway arch
  val doorPath = Path().apply {
    moveTo(w * 0.41f, h * 0.86f)
    lineTo(w * 0.41f, h * 0.62f)
    quadraticTo(w * 0.41f, h * 0.55f, w * 0.50f, h * 0.55f)
    quadraticTo(w * 0.59f, h * 0.55f, w * 0.59f, h * 0.62f)
    lineTo(w * 0.59f, h * 0.86f)
  }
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

private fun DrawScope.drawLibraryOutlineIcon(color: Color, stroke: Stroke) {
  val w = size.width
  val h = size.height
  // Left vertical book/spine
  drawLine(
    color = color,
    start = Offset(w * 0.20f, h * 0.22f),
    end = Offset(w * 0.20f, h * 0.82f),
    strokeWidth = stroke.width,
    cap = StrokeCap.Round
  )
  // Middle vertical book/spine
  drawLine(
    color = color,
    start = Offset(w * 0.36f, h * 0.18f),
    end = Offset(w * 0.36f, h * 0.82f),
    strokeWidth = stroke.width,
    cap = StrokeCap.Round
  )
  // Tilted album record sleeve on the right
  val cardPath = Path().apply {
    moveTo(w * 0.52f, h * 0.22f)
    lineTo(w * 0.78f, h * 0.28f)
    lineTo(w * 0.82f, h * 0.82f)
    lineTo(w * 0.52f, h * 0.82f)
    close()
  }
  drawPath(path = cardPath, color = color, style = stroke)
}

private fun DrawScope.drawProfileOutlineIcon(color: Color, stroke: Stroke) {
  val w = size.width
  val h = size.height
  // Head outline circle
  drawCircle(
    color = color,
    radius = w * 0.16f,
    center = Offset(w * 0.50f, h * 0.33f),
    style = stroke
  )
  // Rounded shoulders arc
  val shouldersPath = Path().apply {
    moveTo(w * 0.20f, h * 0.83f)
    quadraticTo(w * 0.22f, h * 0.59f, w * 0.50f, h * 0.59f)
    quadraticTo(w * 0.78f, h * 0.59f, w * 0.80f, h * 0.83f)
  }
  drawPath(path = shouldersPath, color = color, style = stroke)
}
