package com.example.ui.screens

import android.os.Build
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

enum class AurixNavStyle(
  val id: String,
  val displayNameEn: String,
  val displayNameKm: String,
  val descEn: String,
  val descKm: String
) {
  CLASSIC(
    id = "classic",
    displayNameEn = "Liquid Glass Lens",
    displayNameKm = "កញ្ចក់រាវ (Liquid Glass)",
    descEn = "Floating glass pill with reactive lens, chromatic edge refraction & 120Hz spring physics",
    descKm = "របារកញ្ចក់រាវអណ្តែត ជាមួយកែវពង្រីកតាមម្រាមដៃ និងចលនារលូន 120Hz"
  ),
  MORPH_PLAYER(
    id = "morph_player",
    displayNameEn = "Morph Mini-Player Dock",
    displayNameKm = "របារបម្លែង Mini-Player (ដូចវីដេអូ)",
    descEn = "Full 4-tab bar with vinyl badge that morphs into a floating Quick-Play / Mood sheet & inline Mini-Player pill",
    descKm = "របារ ៤ ផ្ទាំងដែលអាចបម្លែងទៅជា Mini-Player និងផ្ទាំងប៊ូតុងមុខងាររហ័សដូចក្នុងវីដេអូ"
  ),
  EXPANDING_PILL(
    id = "expanding_pill",
    displayNameEn = "Color Expanding Pill",
    displayNameKm = "គ្រាប់ថ្នាំពង្រីកពណ៌តាមផ្ទាំង",
    descEn = "Active tab expands into a colorful horizontal pill with icon + label while inactive tabs stay minimal",
    descKm = "ផ្ទាំងកំពុងជ្រើសរើសរីកចេញជាគ្រាប់ថ្នាំមានពណ៌ និងអក្សរ ចំណែកផ្ទាំងផ្សេងទៀតបង្ហាញតែរូបតំណាង"
  ),
  SPLIT_CAPSULE(
    id = "split_capsule",
    displayNameEn = "Mono Split Capsule",
    displayNameKm = "កន្សោមបំបែកពណ៌ខ្មៅ/ស",
    descEn = "High-contrast pill capsule with expanding active chip + detached circular quick-action orb",
    descKm = "កន្សោមពណ៌ខ្មៅ/សដិតច្បាស់ ជាមួយប៊ូតុងមូលដាច់ដោយឡែកនៅខាងស្តាំ"
  ),
  CENTER_STUDIO(
    id = "center_studio",
    displayNameEn = "Center Studio Dock",
    displayNameKm = "របារប៊ូតុងកណ្តាល Studio",
    descEn = "5-item soft studio dock with an elevated center Now Playing / Quick Mix dark-glass capsule",
    descKm = "របារ ៥ ប៊ូតុងបែប Studio ជាមួយប៊ូតុងចាក់ភ្លេងធំលេចធ្លោនៅចំកណ្តាល"
  ),
  BUBBLE_DOCK(
    id = "bubble_dock",
    displayNameEn = "Modular Bubble Dock",
    displayNameKm = "របារពពុះមូលដាច់ៗ (Bubble)",
    descEn = "Connected dark squircle bubbles for each tab with a warm gold accent bubble",
    descKm = "ប៊ូតុងរាងមូលដាច់ៗតភ្ជាប់គ្នា ជាមួយប៊ូតុងពណ៌មាសដ៏ទាក់ទាញ"
  ),
  BLUR(
    id = "blur",
    displayNameEn = "Liquid Frosted Split",
    displayNameKm = "កញ្ចក់ព្រិលបំបែក (Split Blur)",
    descEn = "Frosted glass 3-tab capsule on the left + floating circular Search orb on the right",
    descKm = "កន្សោមកញ្ចក់ព្រិលនៅខាងឆ្វេង និងប៊ូតុងស្វែងរករាងមូលនៅខាងស្តាំ"
  );

  companion object {
    fun fromId(id: String?): AurixNavStyle =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC
  }
}

/**
 * Floating iOS-inspired "Liquid Blur" split navigation bar:
 * - Left frosted blur capsule holds primary destinations (Home, Library, Settings)
 *   with a glowing sliding orb indicator and real API 31+ backdrop blur.
 * - Right detached circular frosted Search orb floats beside the main capsule.
 *
 * Expects standard 4-tab order [Home, Search, Library, Settings]; falls back cleanly
 * if fewer than 2 tabs are passed.
 */
@Composable
fun LiquidBlurSplitTabBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null
) {
  if (tabs.isEmpty()) return

  val searchSourceIdx = if (tabs.size >= 4) 1 else (tabs.size - 1).coerceAtLeast(0)
  val pillIndices = remember(tabs.size, searchSourceIdx) {
    if (tabs.size >= 2) tabs.indices.filter { it != searchSourceIdx } else tabs.indices.toList()
  }
  val searchTab = if (tabs.size >= 2) tabs[searchSourceIdx] else null
  val isSearchSelected = searchTab != null && selectedIndex == searchSourceIdx
  val activePillPos = pillIndices.indexOf(selectedIndex).takeIf { it >= 0 }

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

  val darkTheme = darkThemeOverride ?: (
    MaterialTheme.colorScheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && MaterialTheme.colorScheme.surface.luminance() < 0.5f)
    )
  val accentColor = MaterialTheme.colorScheme.primary

  val barHeight = 64.dp
  val orbButtonSize = 64.dp
  val glowStart = ambientColors?.first ?: accentColor
  val glowEnd = ambientColors?.second ?: if (darkTheme) Color(0xFF7C3AED) else Color(0xFFF59E0B)

  val pillFill = if (darkTheme) Color(0xFF171E2E).copy(alpha = 0.72f) else Color(0xFFFFFBF4).copy(alpha = 0.76f)
  val topSpecHighlight = Color.White.copy(alpha = if (darkTheme) 0.52f else 0.96f)
  val rimBaseColor = Color.White.copy(alpha = if (darkTheme) 0.24f else 0.85f)
  val inactiveIconColor = if (darkTheme) Color(0xFFE7ECF8).copy(alpha = 0.88f) else Color(0xFF1F2937).copy(alpha = 0.86f)

  val borderBrush = remember(ambientColors, glowStart, glowEnd, rimBaseColor, darkTheme) {
    if (ambientColors != null) {
      Brush.horizontalGradient(
        colors = listOf(
          glowStart.copy(alpha = if (darkTheme) 0.44f else 0.36f),
          rimBaseColor,
          glowEnd.copy(alpha = if (darkTheme) 0.38f else 0.34f)
        )
      )
    } else {
      Brush.horizontalGradient(listOf(rimBaseColor, topSpecHighlight, rimBaseColor))
    }
  }

  // Sliding orb state for main pill
  val pillTabCount = pillIndices.size.coerceAtLeast(1)
  var innerWidthPx by remember { mutableFloatStateOf(0f) }
  val slotWidthPx = if (innerWidthPx > 0f) innerWidthPx / pillTabCount else 0f
  val orbX = remember { Animatable(0f) }
  var lastPillPos by remember { mutableIntStateOf(activePillPos ?: 0) }
  if (activePillPos != null) {
    lastPillPos = activePillPos
  }
  var isDragging by remember { mutableStateOf(false) }

  val orbSpring = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else spring(dampingRatio = 0.80f, stiffness = 300f)
  }
  val dragSpring = remember(skipAnimations) {
    if (skipAnimations) snap<Float>() else spring(dampingRatio = 0.86f, stiffness = 420f)
  }

  LaunchedEffect(activePillPos, slotWidthPx) {
    if (slotWidthPx > 0f && !isDragging) {
      val target = (activePillPos ?: lastPillPos).coerceIn(0, pillTabCount - 1) * slotWidthPx
      if (abs(orbX.value - target) > 0.5f) {
        orbX.animateTo(target, orbSpring)
      } else {
        orbX.snapTo(target)
      }
    }
  }

  val pillOrbAlpha by animateFloatAsState(
    targetValue = if (activePillPos != null) 1f else 0f,
    animationSpec = if (skipAnimations) snap() else tween(200),
    label = "blur_pill_orb_alpha"
  )

  val pressScale = remember { Animatable(1f) }
  val currentSelected by rememberUpdatedState(selectedIndex)
  val currentOnSelect by rememberUpdatedState(onSelect)

  Row(
    modifier = modifier
      .padding(horizontal = 20.dp)
      .widthIn(max = 368.dp)
      .fillMaxWidth()
      .height(barHeight),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // 1. Left Frosted Liquid Blur Capsule (Home, Library, Settings)
    Box(
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
    ) {
      // Soft drop shadow
      Box(
        modifier = Modifier
          .matchParentSize()
          .drawBehind {
            if (size.width <= 0f || size.height <= 0f) return@drawBehind
            val r = size.height * 0.5f
            drawRoundRect(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.Black.copy(alpha = if (darkTheme) 0.28f else 0.08f),
                  Color.Black.copy(alpha = if (darkTheme) 0.46f else 0.16f)
                )
              ),
              topLeft = Offset(0f, 6.dp.toPx()),
              size = size,
              cornerRadius = CornerRadius(r, r)
            )
          }
      )

      // Blurred ambient frosted glass backdrop
      Box(
        modifier = Modifier
          .matchParentSize()
          .clip(CircleShape)
      ) {
        Box(
          modifier = Modifier
            .matchParentSize()
            .background(
              Brush.horizontalGradient(
                colors = if (darkTheme) {
                  listOf(
                    glowStart.copy(alpha = 0.28f),
                    Color(0xFF28344B).copy(alpha = 0.42f),
                    glowEnd.copy(alpha = 0.24f)
                  )
                } else {
                  listOf(
                    glowStart.copy(alpha = 0.22f),
                    Color(0xFFFFF4E3).copy(alpha = 0.62f),
                    glowEnd.copy(alpha = 0.24f)
                  )
                }
              )
            )
        )

        Box(
          modifier = Modifier
            .matchParentSize()
            .background(pillFill)
            .border(1.dp, borderBrush, CircleShape)
            .drawBehind {
              val stroke15 = 1.5.dp.toPx()
              if (size.width <= stroke15 || size.height <= stroke15) return@drawBehind
              val inset = stroke15 * 0.5f
              val r = ((size.height - stroke15) * 0.5f).coerceAtLeast(0f)
              drawRoundRect(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    topSpecHighlight,
                    topSpecHighlight.copy(alpha = 0.12f),
                    Color.Transparent
                  ),
                  startY = 0f,
                  endY = size.height * 0.48f
                ),
                topLeft = Offset(inset, inset),
                size = Size(size.width - stroke15, size.height - stroke15),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = stroke15)
              )
            }
        )
      }

      // Interactive Slot Container
      Box(
        modifier = Modifier
          .matchParentSize()
          .padding(5.dp)
          .onSizeChanged { innerWidthPx = it.width.toFloat() }
          .pointerInput(pillIndices, slotWidthPx, skipAnimations) {
            if (slotWidthPx <= 0f) return@pointerInput
            val maxOrbX = (pillTabCount - 1) * slotWidthPx
            val dragSlopPx = 2.dp.toPx()

            coroutineScope {
              while (true) {
                awaitPointerEventScope {
                  val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: return@awaitPointerEventScope
                  down.consume()
                  isDragging = true
                  val startPos = down.position
                  var lastPos = down.position
                  var didDrag = false
                  var activeSlot = (down.position.x / slotWidthPx).toInt().coerceIn(0, pillTabCount - 1)

                  val startOrbLeft = orbX.value
                  val startedInOrb = down.position.x in (startOrbLeft - 12f)..(startOrbLeft + slotWidthPx + 12f)
                  var grabOffset = if (startedInOrb) {
                    down.position.x - (startOrbLeft + slotWidthPx * 0.5f)
                  } else {
                    0f
                  }

                  launch {
                    if (!skipAnimations) {
                      pressScale.animateTo(1.04f, dragSpring)
                    }
                    if (!startedInOrb) {
                      val pressedX = (activeSlot * slotWidthPx).coerceIn(0f, maxOrbX)
                      if (skipAnimations) orbX.snapTo(pressedX) else orbX.animateTo(pressedX, dragSpring)
                    }
                  }

                  while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                    if (change == null || !change.pressed) {
                      val safeOrb = orbX.value.takeIf { it.isFinite() } ?: 0f
                      val chosenSlot = if (!didDrag) {
                        (lastPos.x / slotWidthPx).toInt().coerceIn(0, pillTabCount - 1)
                      } else {
                        (safeOrb / slotWidthPx).roundToInt().coerceIn(0, pillTabCount - 1)
                      }
                      val targetOrigIndex = pillIndices[chosenSlot]
                      isDragging = false
                      launch { orbX.animateTo(chosenSlot * slotWidthPx, orbSpring) }
                      launch { pressScale.animateTo(1f, orbSpring) }
                      if (targetOrigIndex != currentSelected) {
                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                        currentOnSelect(targetOrigIndex)
                      }
                      break
                    }

                    change.consume()
                    lastPos = change.position
                    val dx = change.position.x - startPos.x
                    val dy = change.position.y - startPos.y
                    if (!didDrag && (abs(dx) > dragSlopPx || (dx * dx + dy * dy) > dragSlopPx * dragSlopPx * 2f)) {
                      didDrag = true
                    }

                    if (didDrag) {
                      grabOffset *= 0.88f
                      val rawX = (change.position.x - grabOffset) - slotWidthPx * 0.5f
                      val clampedX = when {
                        rawX < 0f -> rawX * 0.22f
                        rawX > maxOrbX -> maxOrbX + (rawX - maxOrbX) * 0.22f
                        else -> rawX
                      }
                      launch { orbX.snapTo(clampedX) }
                      val liveSlot = ((clampedX + slotWidthPx * 0.5f) / slotWidthPx).toInt().coerceIn(0, pillTabCount - 1)
                      if (liveSlot != activeSlot) {
                        activeSlot = liveSlot
                        runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                      }
                    }
                  }
                }
              }
            }
          }
      ) {
        // Active glowing frosted orb indicator behind the selected main tab
        Box(
          modifier = Modifier
            .matchParentSize()
            .drawBehind {
              if (size.width <= 0f || size.height <= 0f || slotWidthPx <= 0f || pillOrbAlpha <= 0.01f) return@drawBehind
              val safeOrbX = orbX.value.takeIf { it.isFinite() } ?: 0f
              val safeScale = pressScale.value.takeIf { it.isFinite() } ?: 1f
              val orbPad = 2.dp.toPx()
              val orbW = (slotWidthPx - orbPad * 2f).coerceAtLeast(size.height)
              val orbH = size.height
              val centerX = safeOrbX + slotWidthPx * 0.5f
              val scaledW = (orbW * safeScale).coerceAtLeast(1f)
              val scaledH = (orbH * (1f + (safeScale - 1f) * 0.5f)).coerceAtLeast(1f)
              if (!centerX.isFinite() || scaledW <= 1f || scaledH <= 1f) return@drawBehind
              val left = centerX - scaledW * 0.5f
              val top = (size.height - scaledH) * 0.5f
              val corner = CornerRadius(scaledH * 0.5f, scaledH * 0.5f)

              // Soft radial glow like iOS Liquid Glass pill
              drawRoundRect(
                brush = Brush.radialGradient(
                  colors = listOf(
                    accentColor.copy(alpha = (if (darkTheme) 0.34f else 0.26f) * pillOrbAlpha),
                    glowEnd.copy(alpha = (if (darkTheme) 0.14f else 0.14f) * pillOrbAlpha),
                    Color.White.copy(alpha = (if (darkTheme) 0.10f else 0.42f) * pillOrbAlpha)
                  ),
                  center = Offset(centerX, size.height * 0.5f),
                  radius = (scaledW * 0.72f).coerceAtLeast(1f)
                ),
                topLeft = Offset(left, top),
                size = Size(scaledW, scaledH),
                cornerRadius = corner
              )

              // Frosted specular rim on active orb
              val rimStroke = 1.1.dp.toPx()
              if (scaledW > rimStroke * 2f && scaledH > rimStroke * 2f) {
                drawRoundRect(
                  brush = Brush.verticalGradient(
                    colors = listOf(
                      Color.White.copy(alpha = (if (darkTheme) 0.38f else 0.90f) * pillOrbAlpha),
                      accentColor.copy(alpha = 0.18f * pillOrbAlpha)
                    )
                  ),
                  topLeft = Offset(left, top),
                  size = Size(scaledW, scaledH),
                  cornerRadius = corner,
                  style = Stroke(width = rimStroke)
                )
              }
            }
        )

        // Row of main capsule tabs
        Row(
          modifier = Modifier.matchParentSize(),
          verticalAlignment = Alignment.CenterVertically
        ) {
          pillIndices.forEach { origIdx ->
            val tab = tabs[origIdx]
            val isSelected = origIdx == selectedIndex
            val iconTint by animateColorAsState(
              targetValue = if (isSelected) accentColor else inactiveIconColor,
              animationSpec = if (skipAnimations) snap() else tween(200),
              label = "blur_tab_tint_$origIdx"
            )
            val iconScale by animateFloatAsState(
              targetValue = if (isSelected) 1.08f else 1.0f,
              animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.75f, stiffness = 360f),
              label = "blur_tab_scale_$origIdx"
            )

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                .semantics {
                  role = Role.Tab
                  selected = isSelected
                  contentDescription = tab.label
                }
                .testTag("nav_tab_${tab.label.lowercase()}"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier
                  .size(24.dp)
                  .graphicsLayer {
                    scaleX = iconScale
                    scaleY = iconScale
                  }
              )
            }
          }
        }
      }
    }

    // 2. Right Detached Circular Frosted Search Orb
    if (searchTab != null) {
      val searchScale by animateFloatAsState(
        targetValue = if (isSearchSelected) 1.05f else 1.0f,
        animationSpec = if (skipAnimations) snap() else spring(dampingRatio = 0.72f, stiffness = 340f),
        label = "blur_search_orb_scale"
      )
      val searchTint by animateColorAsState(
        targetValue = if (isSearchSelected) accentColor else inactiveIconColor,
        animationSpec = if (skipAnimations) snap() else tween(200),
        label = "blur_search_orb_tint"
      )
      val interactionSource = remember { MutableInteractionSource() }

      Box(
        modifier = Modifier
          .size(orbButtonSize)
          .graphicsLayer {
            scaleX = searchScale
            scaleY = searchScale
          }
          .drawBehind {
            if (size.minDimension <= 0f) return@drawBehind
            val r = (size.height * 0.5f).coerceAtLeast(1f)
            drawCircle(
              brush = Brush.verticalGradient(
                colors = listOf(
                  Color.Black.copy(alpha = if (darkTheme) 0.28f else 0.08f),
                  Color.Black.copy(alpha = if (darkTheme) 0.48f else 0.16f)
                )
              ),
              radius = r,
              center = Offset(size.width * 0.5f, size.height * 0.5f + 6.dp.toPx())
            )
          }
          .clip(CircleShape)
          .clickable(
            interactionSource = interactionSource,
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
          .testTag("nav_tab_${searchTab.label.lowercase()}"),
        contentAlignment = Alignment.Center
      ) {
        // Translucent optical glass orb backing
        Box(
          modifier = Modifier
            .matchParentSize()
            .drawBehind {
              if (size.minDimension <= 0f) return@drawBehind
              drawCircle(
                brush = Brush.radialGradient(
                  colors = if (isSearchSelected) {
                    listOf(
                      accentColor.copy(alpha = if (darkTheme) 0.42f else 0.30f),
                      glowEnd.copy(alpha = if (darkTheme) 0.26f else 0.22f)
                    )
                  } else if (darkTheme) {
                    listOf(
                      glowEnd.copy(alpha = 0.26f),
                      Color(0xFF1F293D).copy(alpha = 0.55f)
                    )
                  } else {
                    listOf(
                      glowStart.copy(alpha = 0.20f),
                      Color(0xFFFFF4E3).copy(alpha = 0.65f)
                    )
                  },
                  center = Offset(size.width * 0.5f, size.height * 0.5f),
                  radius = (size.maxDimension * 0.55f).coerceAtLeast(1f)
                ),
                radius = (size.minDimension * 0.5f).coerceAtLeast(1f),
                center = Offset(size.width * 0.5f, size.height * 0.5f)
              )
            }
        )

        val orbBorder = if (isSearchSelected) {
          Brush.verticalGradient(
            listOf(
              Color.White.copy(alpha = if (darkTheme) 0.55f else 0.95f),
              accentColor.copy(alpha = 0.55f)
            )
          )
        } else {
          borderBrush
        }

        Box(
          modifier = Modifier
            .matchParentSize()
            .background(pillFill)
            .border(if (isSearchSelected) 1.4.dp else 1.dp, orbBorder, CircleShape)
            .drawBehind {
              val stroke15 = 1.5.dp.toPx()
              if (size.minDimension <= stroke15) return@drawBehind
              drawCircle(
                brush = Brush.verticalGradient(
                  colors = listOf(
                    topSpecHighlight,
                    topSpecHighlight.copy(alpha = 0.14f),
                    Color.Transparent
                  ),
                  startY = 0f,
                  endY = size.height * 0.52f
                ),
                radius = ((size.minDimension - stroke15) * 0.5f).coerceAtLeast(0f),
                style = Stroke(width = stroke15)
              )
            }
        )

        Icon(
          imageVector = searchTab.icon,
          contentDescription = null,
          tint = searchTint,
          modifier = Modifier.size(25.dp)
        )
      }
    }
  }
}
