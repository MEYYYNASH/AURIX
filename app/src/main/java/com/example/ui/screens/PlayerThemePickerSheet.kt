package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.Song
import com.example.ui.theme.AurixFontFamilies
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private enum class PlayerThemeFilterTab(val label: String) {
  ALL("All"),
  VIDEO("Video"),
  STUDIO("Studio"),
  CLASSIC("Classic")
}

private val ThemePickerEaseOut = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
private val StagePopInk = Color(0xFF111216)
private val StagePopLime = Color(0xFFD9FF4A)
private val StagePopLilac = Color(0xFFEBE2F6)
private val StagePopCream = Color(0xFFF9F7F2)
private val StageSwissPaper = Color(0xFFF2EFE8)
private val StageSwissInk = Color(0xFF0D0D0D)
private val StageSwissOrange = Color(0xFFFF3D00)
private val StageRetroCream = Color(0xFFF3ECE0)
private val StageRetroInk = Color(0xFF1F1C18)

private val GrayscaleColorMatrix = ColorMatrix().apply { setToSaturation(0f) }

private fun skinsForFilterTab(tab: PlayerThemeFilterTab): List<AurixPlayerSkin> {
  return when (tab) {
    PlayerThemeFilterTab.ALL -> AurixPlayerSkin.entries
    PlayerThemeFilterTab.VIDEO -> AurixPlayerSkin.entries.filter { it.supportsVideo }
    PlayerThemeFilterTab.STUDIO -> listOf(
      AurixPlayerSkin.NOIR_POSTER,
      AurixPlayerSkin.LIQUID_GLASS,
      AurixPlayerSkin.CASSETTE,
      AurixPlayerSkin.SWISS_EDITORIAL
    )
    PlayerThemeFilterTab.CLASSIC -> listOf(
      AurixPlayerSkin.CLASSIC,
      AurixPlayerSkin.POP,
      AurixPlayerSkin.IMMERSIVE,
      AurixPlayerSkin.ARC,
      AurixPlayerSkin.VINYL,
      AurixPlayerSkin.RADIAL
    )
  }
}

private fun skinPrimaryAccentColor(skin: AurixPlayerSkin): Color {
  return runCatching { Color(android.graphics.Color.parseColor(skin.accentHex)) }
    .getOrElse { Color(0xFF38BDF8) }
}

private fun skinAmbientBackdropColors(skin: AurixPlayerSkin): List<Color> {
  return when (skin) {
    AurixPlayerSkin.NOIR_POSTER -> listOf(Color(0xFF1A1518), Color(0xFF070709))
    AurixPlayerSkin.LIQUID_GLASS -> listOf(Color(0xFF28194E), Color(0xFF0B273A), Color(0xFF130B24))
    AurixPlayerSkin.CASSETTE -> listOf(Color(0xFFF3ECE0), Color(0xFFE4DAC4))
    AurixPlayerSkin.SWISS_EDITORIAL -> listOf(Color(0xFFF2EFE8), Color(0xFFE7E1D3))
    AurixPlayerSkin.POP -> listOf(StagePopLilac, StagePopCream)
    AurixPlayerSkin.IMMERSIVE -> listOf(Color(0xFF6A2B88), Color(0xFF150D22))
    AurixPlayerSkin.ARC -> listOf(Color(0xFF1B4E3A), Color(0xFF081410))
    AurixPlayerSkin.CLASSIC -> listOf(Color(0xFF1E325B), Color(0xFF09101E))
    AurixPlayerSkin.VINYL -> listOf(Color(0xFF3A2715), Color(0xFF120D0A))
    AurixPlayerSkin.EDITORIAL -> listOf(Color(0xFF20232C), Color(0xFF090A0D))
    AurixPlayerSkin.RADIAL -> listOf(Color(0xFF0E1626), Color(0xFF030508))
    AurixPlayerSkin.CINEMATIC_BLUE -> listOf(Color(0xFF6483C9), Color(0xFF0B1630))
    AurixPlayerSkin.THEATER_CINEMA -> listOf(Color(0xFF0F1B33), Color(0xFF04060B))
    AurixPlayerSkin.REELS_VERTICAL -> listOf(Color(0xFF5D193C), Color(0xFF190E2B), Color(0xFF08080D))
  }
}

/**
 * Calm, uncluttered Player Themes sheet:
 * 1. Header row (title + "Sync app" switch chip)
 * 2. Live ~16:10 real-theme mini-player stage (swipeable + Play/Pause demo)
 * 3. Filter tabs (All / Video / Studio / Classic) with a single sliding highlight
 * 4. Independently scrolling 3-column grid with top-edge fade and clean thumbnail+name cards
 * 5. Thumb-reach bottom action bar with previewed details and Apply / Applied action
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSkinPickerBottomSheet(
  currentSkin: AurixPlayerSkin,
  darkTheme: Boolean,
  onSelectSkin: (AurixPlayerSkin) -> Unit,
  onApplyFullTheme: ((AurixPlayerSkin) -> Unit)? = null,
  onDismiss: () -> Unit,
  reducedMotion: Boolean = false,
  previewSong: Song? = null,
  initialSyncAppTheme: Boolean? = null,
  onSyncAppThemeChanged: ((Boolean) -> Unit)? = null
) {
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var appliedSkin by remember(currentSkin) { mutableStateOf(currentSkin) }
  var previewSkin by remember { mutableStateOf(currentSkin) }
  var syncAppTheme by remember(initialSyncAppTheme) {
    mutableStateOf(initialSyncAppTheme ?: (onApplyFullTheme != null))
  }
  var activeTab by remember { mutableStateOf(PlayerThemeFilterTab.ALL) }
  var slideDirection by remember { mutableIntStateOf(1) }
  var isDemoPlaying by remember { mutableStateOf(false) }
  var demoProgress by remember { mutableFloatStateOf(0.38f) }
  var demoReelAngle by remember { mutableFloatStateOf(0f) }

  val filteredSkins = remember(activeTab) { skinsForFilterTab(activeTab) }
  val gridState = rememberLazyGridState()

  LaunchedEffect(isDemoPlaying, reducedMotion) {
    if (!isDemoPlaying) return@LaunchedEffect
    val tickMs = if (reducedMotion) 180L else 33L
    val progressStep = tickMs / 16000f
    val rotationStep = tickMs * 0.085f
    while (isActive) {
      delay(tickMs)
      demoProgress = (demoProgress + progressStep).let { if (it >= 1f) 0f else it }
      if (!reducedMotion) {
        demoReelAngle = (demoReelAngle + rotationStep) % 360f
      }
    }
  }

  val previewAccent = remember(previewSkin) { skinPrimaryAccentColor(previewSkin) }
  val baseSheetColor = if (darkTheme) Color(0xFF0C1018) else Color(0xFFF6F7FB)
  val animatedTintColor by animateColorAsState(
    targetValue = lerp(baseSheetColor, previewAccent, if (darkTheme) 0.16f else 0.10f),
    animationSpec = if (reducedMotion) snap() else tween(340, easing = ThemePickerEaseOut),
    label = "player_themes_sheet_tint"
  )
  val animatedGlowColor by animateColorAsState(
    targetValue = previewAccent.copy(alpha = if (darkTheme) 0.22f else 0.13f),
    animationSpec = if (reducedMotion) snap() else tween(340, easing = ThemePickerEaseOut),
    label = "player_themes_top_wash"
  )

  fun selectPreviewSkin(target: AurixPlayerSkin, explicitDirection: Int? = null, scrollGrid: Boolean = true) {
    if (target == previewSkin) return
    val oldIndex = filteredSkins.indexOf(previewSkin)
    val newIndex = filteredSkins.indexOf(target)
    slideDirection = explicitDirection ?: when {
      oldIndex >= 0 && newIndex >= 0 -> if (newIndex >= oldIndex) 1 else -1
      else -> 1
    }
    previewSkin = target
    if (scrollGrid && newIndex >= 0) {
      scope.launch {
        if (reducedMotion) {
          gridState.scrollToItem(newIndex)
        } else {
          gridState.animateScrollToItem(newIndex)
        }
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = animatedTintColor,
    contentColor = if (darkTheme) Color.White else StagePopInk,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 10.dp, bottom = 4.dp)
          .width(38.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(
            if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.18f)
          )
      )
    }
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.90f)
        .aurixSpringSheetEntrance(reducedMotion)
        .drawBehind {
          drawRect(
            brush = Brush.radialGradient(
              colors = listOf(animatedGlowColor, Color.Transparent),
              center = Offset(size.width * 0.5f, size.height * 0.14f),
              radius = size.width * 0.95f
            )
          )
        }
    ) {
      BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val compactHeight = maxHeight < 580.dp
        val stageMaxHeight = if (compactHeight) 168.dp else 232.dp

        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
        ) {
          // 1. Header row: Title left + compact "Sync app" switch chip right
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp, bottom = if (compactHeight) 8.dp else 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Player Themes",
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )

            SyncAppSwitchChip(
              checked = syncAppTheme,
              enabled = onApplyFullTheme != null || onSyncAppThemeChanged != null,
              darkTheme = darkTheme,
              accent = previewAccent,
              reducedMotion = reducedMotion,
              onToggle = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val next = !syncAppTheme
                syncAppTheme = next
                onSyncAppThemeChanged?.invoke(next)
              },
              modifier = Modifier.testTag("skin_picker_sync_theme_toggle")
            )
          }

          // 2. Preview stage (~16:10): Real mini player preview, swipeable, Play/Pause demo
          SwipeableRealThemeStage(
            previewSkin = previewSkin,
            filteredSkins = filteredSkins,
            slideDirection = slideDirection,
            previewSong = previewSong,
            isDemoPlaying = isDemoPlaying,
            demoProgress = demoProgress,
            demoReelAngle = demoReelAngle,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            onToggleDemo = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              isDemoPlaying = !isDemoPlaying
            },
            onSwipeNavigate = { step ->
              if (filteredSkins.size > 1) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val curIdx = filteredSkins.indexOf(previewSkin).coerceAtLeast(0)
                val nextIdx = (curIdx + step + filteredSkins.size) % filteredSkins.size
                selectPreviewSkin(
                  target = filteredSkins[nextIdx],
                  explicitDirection = if (step >= 0) 1 else -1,
                  scrollGrid = true
                )
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 10f)
              .heightIn(max = stageMaxHeight)
              .testTag("skin_picker_preview_stage")
          )

          Spacer(modifier = Modifier.height(if (compactHeight) 8.dp else 12.dp))

          // 3. Filter tabs: All / Video / Studio / Classic with one sliding highlight
          ThemeFilterTabBar(
            activeTab = activeTab,
            darkTheme = darkTheme,
            accent = previewAccent,
            reducedMotion = reducedMotion,
            onSelectTab = { nextTab ->
              if (nextTab != activeTab) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                val direction = if (nextTab.ordinal >= activeTab.ordinal) 1 else -1
                activeTab = nextTab
                val nextSkins = skinsForFilterTab(nextTab)
                if (previewSkin !in nextSkins && nextSkins.isNotEmpty()) {
                  slideDirection = direction
                  previewSkin = nextSkins.first()
                }
                scope.launch {
                  val targetIdx = nextSkins.indexOf(previewSkin).coerceAtLeast(0)
                  if (reducedMotion) {
                    gridState.scrollToItem(targetIdx)
                  } else {
                    gridState.animateScrollToItem(targetIdx)
                  }
                }
              }
            }
          )

          // 4. Independently scrolling 3-column grid with soft top-edge fade
          LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            state = gridState,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
              .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
              .drawWithContent {
                drawContent()
                val fadeHeightPx = 16.dp.toPx()
                val fadeFraction = (fadeHeightPx / size.height.coerceAtLeast(1f)).coerceIn(0.01f, 0.25f)
                drawRect(
                  brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    fadeFraction to Color.Black,
                    1f to Color.Black
                  ),
                  blendMode = BlendMode.DstIn
                )
              }
              .testTag("skin_picker_grid"),
            contentPadding = PaddingValues(top = 14.dp, bottom = 12.dp, start = 2.dp, end = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            itemsIndexed(
              items = filteredSkins,
              key = { _, skin -> skin.id }
            ) { index, skin ->
              DeclutteredThemeGridCard(
                skin = skin,
                isPreviewed = skin == previewSkin,
                isApplied = skin == appliedSkin,
                darkTheme = darkTheme,
                reducedMotion = reducedMotion,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  selectPreviewSkin(skin, scrollGrid = false)
                  scope.launch {
                    if (reducedMotion) {
                      gridState.scrollToItem(index)
                    } else {
                      gridState.animateScrollToItem(index)
                    }
                  }
                },
                modifier = Modifier.testTag("skin_card_${skin.id}")
              )
            }
          }

          // 5. Bottom action bar docked in thumb reach
          HorizontalDivider(
            thickness = 0.8.dp,
            color = if (darkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .padding(top = 10.dp, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = previewSkin.title,
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = (-0.1).sp
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = previewSkin.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            val isAlreadyApplied = previewSkin == appliedSkin
            val buttonContainerColor by animateColorAsState(
              targetValue = if (isAlreadyApplied) {
                if (darkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
              } else {
                previewAccent
              },
              animationSpec = if (reducedMotion) snap() else tween(220, easing = ThemePickerEaseOut),
              label = "apply_btn_bg"
            )
            val buttonContentColor = if (isAlreadyApplied) {
              if (darkTheme) Color.White.copy(alpha = 0.56f) else StagePopInk.copy(alpha = 0.48f)
            } else {
              if (previewAccent.luminance() > 0.55f) StagePopInk else Color.White
            }

            Button(
              onClick = {
                if (!isAlreadyApplied) {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onSyncAppThemeChanged?.invoke(syncAppTheme)
                  if (syncAppTheme && onApplyFullTheme != null) {
                    onApplyFullTheme(previewSkin)
                  } else {
                    onSelectSkin(previewSkin)
                  }
                  appliedSkin = previewSkin
                }
              },
              enabled = !isAlreadyApplied,
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(
                containerColor = buttonContainerColor,
                contentColor = buttonContentColor,
                disabledContainerColor = buttonContainerColor,
                disabledContentColor = buttonContentColor
              ),
              contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics {
                  contentDescription = if (isAlreadyApplied) {
                    "${previewSkin.title} is already applied"
                  } else {
                    "Apply ${previewSkin.title} theme"
                  }
                }
                .testTag("skin_picker_apply_button")
            ) {
              AnimatedContent(
                targetState = isAlreadyApplied,
                transitionSpec = {
                  if (reducedMotion) {
                    fadeIn(snap()) togetherWith fadeOut(snap())
                  } else {
                    fadeIn(tween(200, easing = ThemePickerEaseOut)) togetherWith
                      fadeOut(tween(150, easing = ThemePickerEaseOut))
                  }
                },
                label = "apply_btn_content"
              ) { applied ->
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  if (applied) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp)
                    )
                    Text(
                      text = "Applied",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                    )
                  } else {
                    Text(
                      text = "Apply",
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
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

@Composable
private fun SyncAppSwitchChip(
  checked: Boolean,
  enabled: Boolean,
  darkTheme: Boolean,
  accent: Color,
  reducedMotion: Boolean,
  onToggle: () -> Unit,
  modifier: Modifier = Modifier
) {
  val chipBg by animateColorAsState(
    targetValue = when {
      checked -> accent.copy(alpha = if (darkTheme) 0.22f else 0.14f)
      darkTheme -> Color.White.copy(alpha = 0.08f)
      else -> Color.Black.copy(alpha = 0.05f)
    },
    animationSpec = if (reducedMotion) snap() else tween(220, easing = ThemePickerEaseOut),
    label = "sync_chip_bg"
  )
  val borderColor by animateColorAsState(
    targetValue = when {
      checked -> accent.copy(alpha = 0.50f)
      darkTheme -> Color.White.copy(alpha = 0.16f)
      else -> Color.Black.copy(alpha = 0.12f)
    },
    animationSpec = if (reducedMotion) snap() else tween(220, easing = ThemePickerEaseOut),
    label = "sync_chip_border"
  )
  val trackColor by animateColorAsState(
    targetValue = if (checked) accent else if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.20f),
    animationSpec = if (reducedMotion) snap() else tween(200, easing = ThemePickerEaseOut),
    label = "sync_track_bg"
  )
  val thumbOffset by animateDpAsState(
    targetValue = if (checked) 14.dp else 2.dp,
    animationSpec = if (reducedMotion) snap() else tween(200, easing = ThemePickerEaseOut),
    label = "sync_thumb_offset"
  )

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .heightIn(min = 48.dp)
      .clip(CircleShape)
      .clickable(
        enabled = enabled,
        role = Role.Switch,
        onClick = onToggle
      )
      .semantics {
        contentDescription = "Sync app theme"
        stateDescription = if (checked) "On" else "Off"
      }
      .padding(vertical = 6.dp),
    contentAlignment = Alignment.Center
  ) {
    Surface(
      shape = CircleShape,
      color = chipBg,
      border = BorderStroke(0.9.dp, borderColor)
    ) {
      Row(
        modifier = Modifier.padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Sync app",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = if (darkTheme) Color.White else StagePopInk
        )
        Box(
          modifier = Modifier
            .width(30.dp)
            .height(18.dp)
            .clip(CircleShape)
            .background(trackColor),
          contentAlignment = Alignment.CenterStart
        ) {
          Box(
            modifier = Modifier
              .offset(x = thumbOffset)
              .size(14.dp)
              .clip(CircleShape)
              .background(Color.White)
          )
        }
      }
    }
  }
}

@Composable
private fun ThemeFilterTabBar(
  activeTab: PlayerThemeFilterTab,
  darkTheme: Boolean,
  accent: Color,
  reducedMotion: Boolean,
  onSelectTab: (PlayerThemeFilterTab) -> Unit
) {
  val tabs = PlayerThemeFilterTab.entries
  val containerBg = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.055f)
  val borderStroke = BorderStroke(
    width = 0.8.dp,
    color = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
  )

  Surface(
    shape = CircleShape,
    color = containerBg,
    border = borderStroke,
    modifier = Modifier
      .fillMaxWidth()
      .height(48.dp)
  ) {
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(4.dp)
    ) {
      val tabWidth = maxWidth / tabs.size
      val indicatorOffset by animateDpAsState(
        targetValue = tabWidth * activeTab.ordinal,
        animationSpec = if (reducedMotion) snap() else tween(260, easing = ThemePickerEaseOut),
        label = "filter_tab_highlight_x"
      )
      val highlightColor by animateColorAsState(
        targetValue = if (darkTheme) lerp(Color.White.copy(alpha = 0.18f), accent, 0.24f) else Color.White,
        animationSpec = if (reducedMotion) snap() else tween(240, easing = ThemePickerEaseOut),
        label = "filter_tab_highlight_bg"
      )

      // Single sliding highlight pill + underline bar
      Box(
        modifier = Modifier
          .offset(x = indicatorOffset)
          .width(tabWidth)
          .fillMaxHeight()
          .clip(CircleShape)
          .background(highlightColor)
          .border(
            width = 0.8.dp,
            color = if (darkTheme) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.08f),
            shape = CircleShape
          )
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 3.dp)
            .width(18.dp)
            .height(2.5.dp)
            .clip(CircleShape)
            .background(accent)
        )
      }

      Row(modifier = Modifier.fillMaxSize()) {
        tabs.forEach { tab ->
          val isSelected = tab == activeTab
          Box(
            modifier = Modifier
              .weight(1f)
              .fillMaxHeight()
              .clip(CircleShape)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = { onSelectTab(tab) }
              )
              .semantics {
                selected = isSelected
                contentDescription = "${tab.label} themes tab"
              }
              .testTag("skin_filter_tab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
              ),
              color = if (isSelected) {
                if (darkTheme) Color.White else StagePopInk
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
              maxLines = 1
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SwipeableRealThemeStage(
  previewSkin: AurixPlayerSkin,
  filteredSkins: List<AurixPlayerSkin>,
  slideDirection: Int,
  previewSong: Song?,
  isDemoPlaying: Boolean,
  demoProgress: Float,
  demoReelAngle: Float,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  onToggleDemo: () -> Unit,
  onSwipeNavigate: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val density = LocalDensity.current
  val swipeThresholdPx = with(density) { 44.dp.toPx() }
  var dragOffsetPx by remember { mutableFloatStateOf(0f) }
  val settledDragPx by animateFloatAsState(
    targetValue = dragOffsetPx,
    animationSpec = if (reducedMotion) snap() else tween(160, easing = ThemePickerEaseOut),
    label = "stage_drag_follow"
  )
  val latestOnSwipe by rememberUpdatedState(onSwipeNavigate)
  val canSwipe = filteredSkins.size > 1

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(24.dp))
      .border(
        width = 1.dp,
        color = if (darkTheme) Color.White.copy(alpha = 0.16f) else Color.Black.copy(alpha = 0.09f),
        shape = RoundedCornerShape(24.dp)
      )
      .pointerInput(canSwipe) {
        if (!canSwipe) return@pointerInput
        detectHorizontalDragGestures(
          onDragStart = { dragOffsetPx = 0f },
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(-swipeThresholdPx * 2.2f, swipeThresholdPx * 2.2f)
          },
          onDragEnd = {
            val total = dragOffsetPx
            dragOffsetPx = 0f
            if (abs(total) >= swipeThresholdPx) {
              // Swipe left (negative drag) -> next (+1), swipe right (positive drag) -> previous (-1)
              latestOnSwipe(if (total < 0f) 1 else -1)
            }
          },
          onDragCancel = { dragOffsetPx = 0f }
        )
      }
      .graphicsLayer {
        translationX = settledDragPx * 0.28f
      }
  ) {
    AnimatedContent(
      targetState = previewSkin,
      transitionSpec = {
        if (reducedMotion) {
          fadeIn(snap()) togetherWith fadeOut(snap())
        } else {
          val dir = if (slideDirection >= 0) 1 else -1
          (slideInHorizontally(
            animationSpec = tween(320, easing = ThemePickerEaseOut),
            initialOffsetX = { fullWidth -> dir * (fullWidth * 0.42f).roundToInt() }
          ) + fadeIn(tween(280, easing = ThemePickerEaseOut)))
            .togetherWith(
              slideOutHorizontally(
                animationSpec = tween(280, easing = ThemePickerEaseOut),
                targetOffsetX = { fullWidth -> -dir * (fullWidth * 0.42f).roundToInt() }
              ) + fadeOut(tween(220, easing = ThemePickerEaseOut))
            )
        }
      },
      label = "real_theme_stage_transition"
    ) { skin ->
      RealThemeMiniPlayerStage(
        skin = skin,
        song = previewSong,
        isDemoPlaying = isDemoPlaying,
        demoProgress = demoProgress,
        demoReelAngle = demoReelAngle,
        reducedMotion = reducedMotion,
        modifier = Modifier.fillMaxSize()
      )
    }

    // Small Play/Pause demo toggle button on stage (>=48dp accessible target, paused by default)
    val isLightStage = previewSkin == AurixPlayerSkin.CASSETTE ||
      previewSkin == AurixPlayerSkin.SWISS_EDITORIAL ||
      previewSkin == AurixPlayerSkin.POP
    Box(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .padding(4.dp)
        .minimumInteractiveComponentSize()
        .size(48.dp)
        .clip(CircleShape)
        .clickable(
          role = Role.Button,
          onClick = onToggleDemo
        )
        .semantics {
          contentDescription = if (isDemoPlaying) {
            "Pause theme preview demo"
          } else {
            "Play theme preview demo"
          }
        }
        .testTag("skin_picker_demo_play_toggle"),
      contentAlignment = Alignment.Center
    ) {
      Surface(
        shape = CircleShape,
        color = if (isLightStage) Color.Black.copy(alpha = 0.72f) else Color.Black.copy(alpha = 0.48f),
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.28f))
      ) {
        Icon(
          imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier
            .padding(6.dp)
            .size(18.dp)
        )
      }
    }
  }
}

/**
 * Renders an authentic miniature representation of each of the 14 real Now Playing themes
 * inside the 16:10 preview stage using real song info & cover art when available.
 */
@Composable
private fun RealThemeMiniPlayerStage(
  skin: AurixPlayerSkin,
  song: Song?,
  isDemoPlaying: Boolean,
  demoProgress: Float,
  demoReelAngle: Float,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier
) {
  val accent = remember(skin) { skinPrimaryAccentColor(skin) }
  val bgColors = remember(skin) { skinAmbientBackdropColors(skin) }
  val songTitle = song?.title?.takeIf { it.isNotBlank() } ?: "Midnight Echoes"
  val songArtist = song?.artist?.takeIf { it.isNotBlank() } ?: "AURIX Studio"
  val artworkModel = remember(song?.id, song?.artworkUrl, song?.source) {
    if (song != null && song.artworkUrl.isNotBlank()) resolveArtworkModel(song.artworkUrl, song.source) else null
  }
  val demoPulsePhase = if (isDemoPlaying && !reducedMotion) {
    0.5f - 0.5f * cos(demoProgress * 24f * PI.toFloat())
  } else {
    0f
  }
  val artworkBreathScale = if (isDemoPlaying && !reducedMotion) {
    1f + demoPulsePhase * 0.032f
  } else {
    1f
  }
  val formattedCurrent = formatStageSeconds((demoProgress * 204f).roundToInt())

  Box(
    modifier = modifier.background(Brush.linearGradient(bgColors))
  ) {
    when (skin) {
      AurixPlayerSkin.NOIR_POSTER -> {
        Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xFF1D1D22))
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF424249), Color(0xFF151519)),
                grayscale = true,
                modifier = Modifier.fillMaxSize()
              )
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(10.dp)
                  .align(Alignment.TopCenter)
                  .graphicsLayer { rotationZ = -2.5f }
                  .background(Color(0xFFFF3B2F))
              )
            }

            Column(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = songTitle.uppercase(),
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Black,
                    letterSpacing = 0.6.sp
                  ),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.padding(end = 40.dp)
                )
                Text(
                  text = songArtist.uppercase(),
                  style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                  color = Color(0xFFFF3B2F),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Canvas(modifier = Modifier.fillMaxWidth().height(28.dp)) {
                val count = 28
                val slot = size.width / count
                val activeCutoff = (demoProgress * count).toInt()
                for (i in 0 until count) {
                  val amp = 0.28f + ((i * 29) % 10) * 0.068f +
                    if (isDemoPlaying && i == activeCutoff) 0.14f else 0f
                  val h = size.height * amp.coerceAtMost(0.95f)
                  drawLine(
                    color = if (i <= activeCutoff) Color(0xFFFF3B2F) else Color.White.copy(alpha = 0.26f),
                    start = Offset(i * slot + slot * 0.5f, size.height * 0.5f - h * 0.5f),
                    end = Offset(i * slot + slot * 0.5f, size.height * 0.5f + h * 0.5f),
                    strokeWidth = 2.4.dp.toPx(),
                    cap = StrokeCap.Round
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
                Box(
                  modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(2.dp, Color(0xFFFF3B2F), CircleShape),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(20.dp))
              }
            }
          }
        }
      }

      AurixPlayerSkin.LIQUID_GLASS -> {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .drawBehind {
              drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x667C5CFF), Color.Transparent)),
                radius = size.height * 0.8f,
                center = Offset(size.width * 0.2f, size.height * 0.2f)
              )
              drawCircle(
                brush = Brush.radialGradient(listOf(Color(0x5519C3FF), Color.Transparent)),
                radius = size.height * 0.75f,
                center = Offset(size.width * 0.82f, size.height * 0.78f)
              )
            }
            .padding(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(RoundedCornerShape(20.dp))
                .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(20.dp))
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF7C5CFF), Color(0xFF19C3FF), Color(0xFFFF5FA2)),
                modifier = Modifier.fillMaxSize()
              )
            }

            Column(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column(
                modifier = Modifier.padding(end = 40.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = songTitle,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = songArtist,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.72f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(Color.White.copy(alpha = 0.14f))
                  .border(0.7.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                  .padding(horizontal = 10.dp, vertical = 6.dp)
              ) {
                Text(
                  text = "Dancing under neon glass...",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = Color.White.copy(alpha = 0.94f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StageProgressCapsule(
                  progress = demoProgress,
                  fillColor = Color(0xFF19C3FF),
                  trackColor = Color.White.copy(alpha = 0.20f)
                )
                StageMiniTransportRow(
                  tint = Color.White,
                  playContainerColor = Color.White.copy(alpha = 0.92f),
                  playIconColor = Color(0xFF0A1D2C),
                  isDemoPlaying = isDemoPlaying
                )
              }
            }
          }
        }
      }

      AurixPlayerSkin.CASSETTE -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(end = 40.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = songTitle,
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = StageRetroInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0xFF132619))
                .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
              Text(
                text = formattedCurrent,
                style = MaterialTheme.typography.labelSmall.copy(
                  fontFamily = FontFamily.Monospace,
                  fontWeight = FontWeight.Bold
                ),
                color = Color(0xFF72FF9D)
              )
            }
          }

          // Retro Cassette deck window with rotating spools
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(vertical = 8.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0xFF211E1B))
              .border(1.2.dp, StageRetroInk, RoundedCornerShape(12.dp))
              .padding(horizontal = 18.dp, vertical = 8.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxSize(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              CassetteDemoSpool(angleDeg = demoReelAngle)
              Box(
                modifier = Modifier
                  .weight(1f)
                  .padding(horizontal = 12.dp)
                  .fillMaxHeight(0.76f)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFFE7DEC9))
                  .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = songArtist,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = StageRetroInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  StageProgressCapsule(
                    progress = demoProgress,
                    fillColor = Color(0xFFD9481F),
                    trackColor = StageRetroInk.copy(alpha = 0.18f),
                    height = 4.dp
                  )
                }
              }
              CassetteDemoSpool(angleDeg = demoReelAngle)
            }
          }

          // Latched tactile keys
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            listOf(
              Icons.Rounded.SkipPrevious to false,
              (if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow) to true,
              Icons.Rounded.SkipNext to false,
              Icons.Rounded.FavoriteBorder to false
            ).forEach { (icon, activeKey) ->
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(26.dp)
                  .clip(RoundedCornerShape(5.dp))
                  .background(if (activeKey) Color(0xFFD9481F) else StageRetroInk),
                contentAlignment = Alignment.Center
              ) {
                Icon(icon, contentDescription = null, tint = StageRetroCream, modifier = Modifier.size(15.dp))
              }
            }
          }
        }
      }

      AurixPlayerSkin.SWISS_EDITORIAL -> {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .border(1.dp, StageSwissInk)
            .padding(10.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(end = 36.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = formattedCurrent,
              style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.Black,
                fontFamily = AurixFontFamilies.OutfitLatinTitleFamily
              ),
              color = StageSwissInk
            )
            Text(
              text = songTitle.uppercase(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.8.sp
              ),
              color = StageSwissInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(start = 10.dp)
            )
          }

          HorizontalDivider(thickness = 1.dp, color = StageSwissInk)

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .border(1.dp, StageSwissInk)
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF454545), Color(0xFF1A1A1A)),
                grayscale = true,
                modifier = Modifier.fillMaxSize()
              )
            }
            Box(
              modifier = Modifier
                .width(4.dp)
                .fillMaxHeight()
                .background(StageSwissInk.copy(alpha = 0.14f))
            ) {
              Box(
                modifier = Modifier
                  .width(4.dp)
                  .fillMaxHeight(demoProgress.coerceIn(0.08f, 1f))
                  .align(Alignment.BottomCenter)
                  .background(StageSwissOrange)
              )
            }
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = songArtist.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = StageSwissInk.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "Clarity in rhythm",
                style = MaterialTheme.typography.bodySmall.copy(
                  fontWeight = FontWeight.Bold,
                  textDecoration = TextDecoration.Underline
                ),
                color = StageSwissOrange,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(26.dp)
              .border(1.dp, StageSwissInk)
          ) {
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = StageSwissInk, modifier = Modifier.size(15.dp))
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(StageSwissInk))
            Box(Modifier.weight(1.3f).fillMaxHeight().background(StageSwissInk), contentAlignment = Alignment.Center) {
              Icon(
                imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = StageSwissPaper,
                modifier = Modifier.size(16.dp)
              )
            }
            Box(Modifier.width(1.dp).fillMaxHeight().background(StageSwissInk))
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
              Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = StageSwissInk, modifier = Modifier.size(15.dp))
            }
          }
        }
      }

      AurixPlayerSkin.POP -> {
        Row(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .aspectRatio(1f)
              .graphicsLayer {
                scaleX = artworkBreathScale
                scaleY = artworkBreathScale
              }
              .drawBehind {
                drawRoundRect(
                  color = StagePopInk,
                  topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                  size = size,
                  cornerRadius = CornerRadius(14.dp.toPx())
                )
              }
              .clip(RoundedCornerShape(14.dp))
              .border(1.6.dp, StagePopInk, RoundedCornerShape(14.dp))
          ) {
            StageArtwork(
              model = artworkModel,
              fallbackColors = listOf(Color(0xFFFFA6C9), Color(0xFF8B5CF6)),
              modifier = Modifier.fillMaxSize()
            )
          }

          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.padding(end = 38.dp)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = StagePopInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = StagePopInk.copy(alpha = 0.65f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                  drawRoundRect(
                    color = StagePopInk,
                    topLeft = Offset(2.5.dp.toPx(), 2.5.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(10.dp.toPx())
                  )
                }
                .clip(RoundedCornerShape(10.dp))
                .background(StagePopLime)
                .border(1.5.dp, StagePopInk, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
              Text(
                text = "Turn up the stereo!",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = StagePopInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              StageProgressCapsule(
                progress = demoProgress,
                fillColor = Color(0xFF8B5CF6),
                trackColor = StagePopInk.copy(alpha = 0.14f)
              )
              StageMiniTransportRow(
                tint = StagePopInk,
                playContainerColor = StagePopInk,
                playIconColor = StagePopLime,
                isDemoPlaying = isDemoPlaying
              )
            }
          }
        }
      }

      AurixPlayerSkin.IMMERSIVE -> {
        Box(modifier = Modifier.fillMaxSize()) {
          StageArtwork(
            model = artworkModel,
            fallbackColors = listOf(Color(0xFFC85AE0), Color(0xFF5E3CE8), Color(0xFF140D20)),
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                scaleX = artworkBreathScale
                scaleY = artworkBreathScale
              }
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  listOf(
                    Color.Black.copy(alpha = 0.18f),
                    Color(0xFF170B24).copy(alpha = 0.62f),
                    Color(0xFF0E0718).copy(alpha = 0.94f)
                  )
                )
              )
          )
          Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.padding(end = 40.dp)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Text(
              text = "Fading into midnight lights...",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              StageProgressCapsule(
                progress = demoProgress,
                fillColor = Color(0xFFD5A6FF),
                trackColor = Color.White.copy(alpha = 0.24f)
              )
              StageMiniTransportRow(
                tint = Color.White,
                playContainerColor = Color.White,
                playIconColor = Color(0xFF1A0E2E),
                isDemoPlaying = isDemoPlaying
              )
            }
          }
        }
      }

      AurixPlayerSkin.ARC -> {
        Row(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .aspectRatio(1f),
            contentAlignment = Alignment.Center
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawArc(
                color = Color.White.copy(alpha = 0.14f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
              )
              drawArc(
                color = Color(0xFF34D399),
                startAngle = 140f,
                sweepAngle = 260f * demoProgress.coerceIn(0.05f, 1f),
                useCenter = false,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
              )
            }
            Box(
              modifier = Modifier
                .fillMaxSize(0.76f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(CircleShape)
                .border(1.dp, Color(0xFF34D399).copy(alpha = 0.55f), CircleShape)
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF52E5A8), Color(0xFF174534)),
                modifier = Modifier.fillMaxSize()
              )
            }
          }

          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.padding(end = 38.dp)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF34D399),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Text(
              text = formattedCurrent,
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace),
              color = Color.White.copy(alpha = 0.85f)
            )
            StageMiniTransportRow(
              tint = Color.White,
              playContainerColor = Color(0xFF34D399),
              playIconColor = Color(0xFF042217),
              isDemoPlaying = isDemoPlaying
            )
          }
        }
      }

      AurixPlayerSkin.CLASSIC -> {
        Box(modifier = Modifier.fillMaxSize().padding(14.dp)) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF38BDF8), Color(0xFF6366F1)),
                modifier = Modifier.fillMaxSize()
              )
            }

            Column(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.padding(end = 40.dp)) {
                Text(
                  text = songTitle,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = songArtist,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.72f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              // Subtle glass audio bars
              Row(
                modifier = Modifier.fillMaxWidth().height(16.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.Bottom
              ) {
                val count = 14
                for (i in 0 until count) {
                  val base = 0.35f + ((i * 19) % 7) * 0.09f
                  val activeHeight = if (isDemoPlaying && !reducedMotion) {
                    (base + 0.25f * sin(demoProgress * 30f + i)).coerceIn(0.2f, 1f)
                  } else {
                    base
                  }
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .fillMaxHeight(activeHeight)
                      .clip(CircleShape)
                      .background(Color(0xFF38BDF8).copy(alpha = 0.78f))
                  )
                }
              }

              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                StageProgressCapsule(
                  progress = demoProgress,
                  fillColor = Color(0xFF38BDF8),
                  trackColor = Color.White.copy(alpha = 0.18f)
                )
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f))
                    .border(0.7.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                  Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                  Box(
                    modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                      contentDescription = null,
                      tint = Color(0xFF0A101E),
                      modifier = Modifier.size(16.dp)
                    )
                  }
                  Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
                  Icon(Icons.Rounded.Repeat, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(14.dp))
                }
              }
            }
          }
        }
      }

      AurixPlayerSkin.VINYL -> {
        Row(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier.fillMaxHeight().aspectRatio(1.16f),
            contentAlignment = Alignment.CenterStart
          ) {
            // Spinning vinyl platter peeking out
            Box(
              modifier = Modifier
                .align(Alignment.CenterEnd)
                .fillMaxHeight(0.86f)
                .aspectRatio(1f)
                .graphicsLayer { rotationZ = demoReelAngle }
                .clip(CircleShape)
                .background(Color(0xFF141417))
                .border(1.2.dp, Color(0xFFF59E0B).copy(alpha = 0.55f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Box(
                modifier = Modifier
                  .fillMaxSize(0.36f)
                  .clip(CircleShape)
                  .background(Color(0xFFF59E0B))
              )
            }

            // Record sleeve
            Box(
              modifier = Modifier
                .fillMaxHeight(0.88f)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFFE08E3B), Color(0xFF6B3A1E)),
                modifier = Modifier.fillMaxSize()
              )
            }
          }

          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.padding(end = 38.dp)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFF5B942),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              StageProgressCapsule(
                progress = demoProgress,
                fillColor = Color(0xFFF59E0B),
                trackColor = Color.White.copy(alpha = 0.18f)
              )
              StageMiniTransportRow(
                tint = Color.White,
                playContainerColor = Color(0xFFF59E0B),
                playIconColor = Color(0xFF1F1205),
                isDemoPlaying = isDemoPlaying
              )
            }
          }
        }
      }

      AurixPlayerSkin.EDITORIAL -> {
        Row(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          horizontalArrangement = Arrangement.spacedBy(14.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .aspectRatio(1f)
              .graphicsLayer {
                scaleX = artworkBreathScale
                scaleY = artworkBreathScale
              }
              .clip(RoundedCornerShape(6.dp))
              .border(1.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(6.dp))
          ) {
            StageArtwork(
              model = artworkModel,
              fallbackColors = listOf(Color(0xFF343844), Color(0xFF12141A)),
              modifier = Modifier.fillMaxSize()
            )
          }

          Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.padding(end = 40.dp)) {
              Text(
                text = songTitle.uppercase(),
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 1.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.9.sp),
                color = Color.White.copy(alpha = 0.62f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(2.5.dp)
                  .background(Color.White.copy(alpha = 0.22f))
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(demoProgress.coerceIn(0.05f, 1f))
                    .fillMaxHeight()
                    .background(Color.White)
                )
              }
              StageMiniTransportRow(
                tint = Color.White,
                playContainerColor = Color.White,
                playIconColor = Color(0xFF0A0B0E),
                isDemoPlaying = isDemoPlaying
              )
            }
          }
        }
      }

      AurixPlayerSkin.RADIAL -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          verticalArrangement = Arrangement.SpaceBetween,
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(end = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(RoundedCornerShape(10.dp))
                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFF63D2FF), Color(0xFF2563EB)),
                modifier = Modifier.fillMaxSize()
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF63D2FF),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // Curved tick dial
          Canvas(modifier = Modifier.fillMaxWidth().height(26.dp)) {
            val ticks = 27
            val activeTick = (demoProgress * (ticks - 1)).toInt()
            val cx = size.width * 0.5f
            val r = size.width * 0.92f
            val cy = 3.dp.toPx() - r
            for (i in 0 until ticks) {
              val frac = i.toFloat() / (ticks - 1)
              val theta = -0.34f + 0.68f * frac
              val dx = sin(theta)
              val dy = cos(theta)
              val isMajor = i % 5 == 0
              val len = if (isMajor) 10.dp.toPx() else 6.dp.toPx()
              drawLine(
                color = if (i <= activeTick) Color(0xFF63D2FF) else Color.White.copy(alpha = 0.24f),
                start = Offset(cx + dx * r, cy + dy * r),
                end = Offset(cx + dx * (r + len), cy + dy * (r + len)),
                strokeWidth = if (isMajor) 2.dp.toPx() else 1.4.dp.toPx(),
                cap = StrokeCap.Round
              )
            }
          }

          StageMiniTransportRow(
            tint = Color.White,
            playContainerColor = Color.White,
            playIconColor = Color(0xFF030508),
            isDemoPlaying = isDemoPlaying
          )
        }
      }

      AurixPlayerSkin.CINEMATIC_BLUE -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(14.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            // Signature asymmetric curved dome
            Box(
              modifier = Modifier
                .fillMaxHeight()
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
                .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 36.dp, bottomEnd = 10.dp))
                .border(
                  width = 1.dp,
                  color = Color.White.copy(alpha = 0.36f),
                  shape = RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp, bottomStart = 36.dp, bottomEnd = 10.dp)
                )
            ) {
              StageArtwork(
                model = artworkModel,
                fallbackColors = listOf(Color(0xFFA9C0FF), Color(0xFF5673B3), Color(0xFF283D6D)),
                modifier = Modifier.fillMaxSize()
              )
            }

            Column(
              modifier = Modifier.weight(1f).fillMaxHeight(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.padding(end = 38.dp)) {
                Text(
                  text = songTitle,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = songArtist,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.78f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                val count = 17
                val activeCount = (demoProgress * count).toInt()
                for (i in 0 until count) {
                  val x = size.width * (i.toFloat() / (count - 1))
                  val curveY = (1f - i.toFloat() / count) * 4.dp.toPx()
                  val len = if (i % 5 == 0) 9.dp.toPx() else 5.dp.toPx()
                  drawLine(
                    color = if (i <= activeCount) Color.White else Color.White.copy(alpha = 0.35f),
                    start = Offset(x, curveY),
                    end = Offset(x, curveY + len),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round
                  )
                }
              }

              Text(
                text = "Golden hour memories...",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          // Horizontal frosted glass control capsule
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height(34.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.16f))
              .border(0.7.dp, Color.White.copy(alpha = 0.28f), CircleShape)
              .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Icon(Icons.Rounded.FavoriteBorder, contentDescription = null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(15.dp))
            Icon(Icons.Rounded.SkipPrevious, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            Box(
              modifier = Modifier.size(24.dp).clip(CircleShape).background(Color.White),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color(0xFF0B1630),
                modifier = Modifier.size(16.dp)
              )
            }
            Icon(Icons.Rounded.SkipNext, contentDescription = null, tint = Color.White, modifier = Modifier.size(17.dp))
            Icon(Icons.Rounded.Repeat, contentDescription = null, tint = Color.White.copy(alpha = 0.78f), modifier = Modifier.size(15.dp))
          }
        }
      }

      AurixPlayerSkin.THEATER_CINEMA -> {
        Column(
          modifier = Modifier.fillMaxSize().padding(12.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          // 16:9 widescreen cinema viewport
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .border(0.9.dp, Color(0xFF60A5FA).copy(alpha = 0.45f), RoundedCornerShape(12.dp))
          ) {
            StageArtwork(
              model = artworkModel,
              fallbackColors = listOf(Color(0xFF1D4ED8), Color(0xFF0F172A)),
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  scaleX = artworkBreathScale
                  scaleY = artworkBreathScale
                }
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.65f))))
            )
            Text(
              text = "\"Under cinema lights we play\"",
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color = Color.White,
              modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp, start = 12.dp, end = 12.dp),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Spacer(modifier = Modifier.height(4.dp))
              StageProgressCapsule(
                progress = demoProgress,
                fillColor = Color(0xFF60A5FA),
                trackColor = Color.White.copy(alpha = 0.18f),
                height = 4.dp
              )
            }
            Box(
              modifier = Modifier.size(30.dp).clip(CircleShape).background(Color.White),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color(0xFF04060B),
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }

      AurixPlayerSkin.REELS_VERTICAL -> {
        Box(modifier = Modifier.fillMaxSize().padding(12.dp)) {
          // Centered 9:16 vertical reel stage
          Box(
            modifier = Modifier
              .fillMaxHeight()
              .aspectRatio(9f / 14f)
              .align(Alignment.Center)
              .graphicsLayer {
                scaleX = artworkBreathScale
                scaleY = artworkBreathScale
              }
              .clip(RoundedCornerShape(14.dp))
              .border(1.dp, Color.White.copy(alpha = 0.42f), RoundedCornerShape(14.dp))
          ) {
            StageArtwork(
              model = artworkModel,
              fallbackColors = listOf(Color(0xFFFF4D6D), Color(0xFF6D28D9)),
              modifier = Modifier.fillMaxSize()
            )
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))))
            )
            Column(
              modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
            ) {
              Text(
                text = songTitle,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = songArtist,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.78f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // Floating vertical action rail on right edge
          Column(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(end = 10.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Box(
              modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color(0xFFFF4D6D), modifier = Modifier.size(14.dp))
            }
            Box(
              modifier = Modifier.size(26.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp)
              )
            }
          }

          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(top = 4.dp)
          ) {
            StageProgressCapsule(
              progress = demoProgress,
              fillColor = Color(0xFFFF4D6D),
              trackColor = Color.White.copy(alpha = 0.22f),
              height = 3.dp
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StageArtwork(
  model: Any?,
  fallbackColors: List<Color>,
  grayscale: Boolean = false,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier.background(Brush.linearGradient(fallbackColors))
  ) {
    if (model != null) {
      AsyncImage(
        model = model,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        colorFilter = if (grayscale) ColorFilter.colorMatrix(GrayscaleColorMatrix) else null,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}

@Composable
private fun StageProgressCapsule(
  progress: Float,
  fillColor: Color,
  trackColor: Color,
  height: Dp = 5.dp
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(height)
      .clip(CircleShape)
      .background(trackColor)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth(progress.coerceIn(0.04f, 1f))
        .fillMaxHeight()
        .clip(CircleShape)
        .background(fillColor)
    )
  }
}

@Composable
private fun StageMiniTransportRow(
  tint: Color,
  playContainerColor: Color,
  playIconColor: Color,
  isDemoPlaying: Boolean
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceEvenly
  ) {
    Icon(
      imageVector = Icons.Rounded.SkipPrevious,
      contentDescription = null,
      tint = tint.copy(alpha = 0.80f),
      modifier = Modifier.size(18.dp)
    )
    Box(
      modifier = Modifier
        .size(30.dp)
        .clip(CircleShape)
        .background(playContainerColor),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (isDemoPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = null,
        tint = playIconColor,
        modifier = Modifier.size(18.dp)
      )
    }
    Icon(
      imageVector = Icons.Rounded.SkipNext,
      contentDescription = null,
      tint = tint.copy(alpha = 0.80f),
      modifier = Modifier.size(18.dp)
    )
  }
}

@Composable
private fun CassetteDemoSpool(angleDeg: Float) {
  Canvas(modifier = Modifier.size(28.dp)) {
    rotate(angleDeg) {
      drawCircle(color = StageRetroCream)
      drawCircle(
        color = Color(0xFFD9481F),
        style = Stroke(width = 3.dp.toPx())
      )
      for (i in 0 until 3) {
        val rad = (i * 120f) * (PI.toFloat() / 180f)
        drawLine(
          color = StageRetroInk,
          start = center,
          end = Offset(center.x + cos(rad) * size.minDimension * 0.34f, center.y + sin(rad) * size.minDimension * 0.34f),
          strokeWidth = 2.dp.toPx(),
          cap = StrokeCap.Round
        )
      }
    }
  }
}

/**
 * Decluttered grid card:
 * - Shows ONLY the preview thumbnail and the theme name.
 * - Selected (previewed) = outer ring with a clean gap around it.
 * - Currently applied = small check badge.
 * - No corner tags, dot subtitles, double borders, or extra labels.
 */
@Composable
private fun DeclutteredThemeGridCard(
  skin: AurixPlayerSkin,
  isPreviewed: Boolean,
  isApplied: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = remember(skin) { skinPrimaryAccentColor(skin) }
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  val pressScale by animateFloatAsState(
    targetValue = if (isPressed && !reducedMotion) 0.965f else 1f,
    animationSpec = if (reducedMotion) snap() else tween(160, easing = ThemePickerEaseOut),
    label = "theme_card_press_${skin.id}"
  )
  val ringColor by animateColorAsState(
    targetValue = if (isPreviewed) accent else Color.Transparent,
    animationSpec = if (reducedMotion) snap() else tween(200, easing = ThemePickerEaseOut),
    label = "theme_card_ring_${skin.id}"
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .clip(RoundedCornerShape(18.dp))
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
      )
      .semantics(mergeDescendants = true) {
        selected = isPreviewed
        stateDescription = when {
          isApplied && isPreviewed -> "Previewing, currently applied"
          isApplied -> "Currently applied"
          isPreviewed -> "Previewing"
          else -> "Available"
        }
        contentDescription = "${skin.title} player theme"
      },
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    // Outer ring with small 3dp gap when previewed; single clean edge when unselected
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1.26f)
        .border(
          width = 2.dp,
          color = ringColor,
          shape = RoundedCornerShape(16.dp)
        )
        .padding(3.dp)
    ) {
      val thumbShape = RoundedCornerShape(13.dp)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clip(thumbShape)
          .background(Brush.linearGradient(skinAmbientBackdropColors(skin)))
          .then(
            if (!isPreviewed) {
              Modifier.border(
                width = 0.8.dp,
                color = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f),
                shape = thumbShape
              )
            } else {
              Modifier
            }
          )
      ) {
        ThemeCardMiniatureArt(skin = skin, modifier = Modifier.fillMaxSize())

        // Currently applied check badge only
        androidx.compose.animation.AnimatedVisibility(
          visible = isApplied,
          enter = if (reducedMotion) fadeIn(snap()) else scaleIn(tween(220, easing = ThemePickerEaseOut), initialScale = 0.7f) + fadeIn(tween(180)),
          exit = if (reducedMotion) fadeOut(snap()) else scaleOut(tween(150)) + fadeOut(tween(150)),
          modifier = Modifier
            .align(Alignment.TopEnd)
            .padding(5.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(18.dp)
              .clip(CircleShape)
              .background(accent)
          ) {
            Icon(
              imageVector = Icons.Rounded.Check,
              contentDescription = null,
              tint = if (accent.luminance() > 0.55f) StagePopInk else Color.White,
              modifier = Modifier.size(12.dp)
            )
          }
        }
      }
    }

    Text(
      text = skin.title,
      style = MaterialTheme.typography.labelMedium.copy(
        fontWeight = if (isPreviewed) FontWeight.Bold else FontWeight.Medium
      ),
      color = if (isPreviewed) {
        if (darkTheme) Color.White else StagePopInk
      } else {
        MaterialTheme.colorScheme.onSurfaceVariant
      },
      textAlign = TextAlign.Center,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.padding(horizontal = 2.dp)
    )
  }
}

@Composable
private fun ThemeCardMiniatureArt(
  skin: AurixPlayerSkin,
  modifier: Modifier = Modifier
) {
  Box(modifier = modifier.padding(8.dp)) {
    when (skin) {
      AurixPlayerSkin.NOIR_POSTER -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
          Box(
            Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(5.dp))
              .background(Color(0xFF232328))
          ) {
            Box(
              Modifier
                .fillMaxWidth()
                .height(4.dp)
                .graphicsLayer { rotationZ = -2f }
                .background(Color(0xFFFF3B2F))
            )
          }
          Spacer(Modifier.height(5.dp))
          Row(Modifier.fillMaxWidth().height(8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
            repeat(9) { i ->
              Box(
                Modifier
                  .weight(1f)
                  .fillMaxHeight(0.35f + (i % 3) * 0.25f)
                  .clip(CircleShape)
                  .background(if (i < 5) Color(0xFFFF3B2F) else Color.White.copy(alpha = 0.28f))
              )
            }
          }
        }
      }
      AurixPlayerSkin.LIQUID_GLASS -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(9.dp))
              .background(Brush.linearGradient(listOf(Color(0xFF7C5CFF), Color(0xFF19C3FF), Color(0xFFFF5FA2))))
          )
          Box(
            Modifier
              .fillMaxWidth(0.85f)
              .height(8.dp)
              .clip(CircleShape)
              .background(Color.White.copy(alpha = 0.18f))
          )
        }
      }
      AurixPlayerSkin.CASSETTE -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(5.dp))
              .background(Color(0xFF211E1B)),
            contentAlignment = Alignment.Center
          ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
              Box(Modifier.size(11.dp).clip(CircleShape).background(StageRetroCream).border(1.5.dp, Color(0xFFD9481F), CircleShape))
              Box(Modifier.size(11.dp).clip(CircleShape).background(StageRetroCream).border(1.5.dp, Color(0xFFD9481F), CircleShape))
            }
          }
          Spacer(Modifier.height(4.dp))
          Box(Modifier.fillMaxWidth(0.85f).height(6.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF132619)))
        }
      }
      AurixPlayerSkin.SWISS_EDITORIAL -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Box(Modifier.width(26.dp).height(10.dp).background(StageSwissInk))
            Box(Modifier.width(12.dp).height(10.dp).background(StageSwissOrange))
          }
          Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(20.dp).background(Color(0xFF424242)))
            Box(Modifier.width(2.5.dp).height(18.dp).background(StageSwissOrange))
          }
          Box(Modifier.fillMaxWidth().height(6.dp).background(StageSwissInk))
        }
      }
      AurixPlayerSkin.POP -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(26.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Color(0xFFFFA6C9))
              .border(1.dp, StagePopInk, RoundedCornerShape(6.dp))
          )
          Box(
            Modifier
              .fillMaxWidth(0.86f)
              .height(10.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(StagePopLime)
              .border(1.dp, StagePopInk, RoundedCornerShape(4.dp))
          )
        }
      }
      AurixPlayerSkin.IMMERSIVE -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(7.dp))
              .background(Brush.horizontalGradient(listOf(Color(0xFFC85AE0), Color(0xFF5E3CE8))))
          )
          Spacer(Modifier.height(5.dp))
          Box(Modifier.size(12.dp).clip(CircleShape).background(Color.White))
        }
      }
      AurixPlayerSkin.ARC -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(30.dp)
              .clip(CircleShape)
              .background(Brush.radialGradient(listOf(Color(0xFF52E5A8), Color(0xFF174534))))
              .border(1.2.dp, Color(0xFF34D399), CircleShape)
          )
          Box(Modifier.fillMaxWidth(0.65f).height(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.25f)))
        }
      }
      AurixPlayerSkin.CLASSIC -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(8.dp))
              .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1))))
          )
          Box(Modifier.fillMaxWidth(0.88f).height(11.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.18f)))
        }
      }
      AurixPlayerSkin.VINYL -> {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Box(
            Modifier
              .offset(x = 8.dp)
              .size(28.dp)
              .clip(CircleShape)
              .background(Color(0xFF141418))
              .border(1.dp, Color(0xFFF59E0B), CircleShape)
          )
          Box(
            Modifier
              .offset(x = (-8).dp)
              .size(28.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Brush.linearGradient(listOf(Color(0xFFE08E3B), Color(0xFF6B3A1E))))
          )
        }
      }
      AurixPlayerSkin.EDITORIAL -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(28.dp)
              .clip(RoundedCornerShape(4.dp))
              .background(Color(0xFF23262F))
              .border(0.8.dp, Color.White.copy(alpha = 0.38f), RoundedCornerShape(4.dp))
          )
          Box(Modifier.fillMaxWidth(0.82f).height(2.dp).background(Color.White.copy(alpha = 0.85f)))
        }
      }
      AurixPlayerSkin.RADIAL -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .size(24.dp)
              .clip(RoundedCornerShape(6.dp))
              .background(Brush.linearGradient(listOf(Color(0xFF63D2FF), Color(0xFF3B82F6))))
          )
          Canvas(Modifier.fillMaxWidth().height(9.dp)) {
            val ticks = 9
            for (i in 0 until ticks) {
              val x = size.width * (i / (ticks - 1f))
              drawLine(
                color = if (i <= 4) Color(0xFF63D2FF) else Color.White.copy(alpha = 0.25f),
                start = Offset(x, 0f),
                end = Offset(x, size.height),
                strokeWidth = 1.2.dp.toPx(),
                cap = StrokeCap.Round
              )
            }
          }
          Box(Modifier.size(10.dp).clip(CircleShape).background(Color.White))
        }
      }
      AurixPlayerSkin.CINEMATIC_BLUE -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
          Box(
            Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 16.dp, bottomEnd = 5.dp))
              .background(Brush.linearGradient(listOf(Color(0xFFA9C0FF), Color(0xFF5673B3))))
          )
          Spacer(Modifier.height(5.dp))
          Box(Modifier.fillMaxWidth().height(9.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.20f)))
        }
      }
      AurixPlayerSkin.THEATER_CINEMA -> {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.CenterHorizontally) {
          Box(
            Modifier
              .fillMaxWidth()
              .weight(1f)
              .clip(RoundedCornerShape(5.dp))
              .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0F172A))))
              .border(0.7.dp, Color(0xFF60A5FA).copy(alpha = 0.55f), RoundedCornerShape(5.dp))
          )
          Spacer(Modifier.height(5.dp))
          Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(CircleShape).background(Color(0xFF60A5FA)))
        }
      }
      AurixPlayerSkin.REELS_VERTICAL -> {
        Box(Modifier.fillMaxSize()) {
          Box(
            Modifier
              .width(24.dp)
              .fillMaxHeight()
              .align(Alignment.Center)
              .clip(RoundedCornerShape(5.dp))
              .background(Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFF6D28D9))))
          )
        }
      }
    }
  }
}

private fun formatStageSeconds(totalSeconds: Int): String {
  val mins = (totalSeconds / 60).coerceAtLeast(0)
  val secs = (totalSeconds % 60).coerceAtLeast(0)
  return "%02d:%02d".format(mins, secs)
}
