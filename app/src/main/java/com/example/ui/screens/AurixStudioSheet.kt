package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.example.R
import com.example.model.Song
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixReducedMotion
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixLiquidTouch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AurixStudioEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

/**
 * ============================================================================
 * AURIX CREATIVE STUDIO HUB (In-Window Translucent Liquid Glass Overlay)
 * ============================================================================
 * Uses [LocalAurixOverlayHazeState] so live app screens & artwork blur smoothly
 * directly behind the sheet and tiles without opaque black fills or bleed-through.
 */
@Composable
fun AurixStudioHubSheet(
  currentSong: Song?,
  customLyricsCount: Int,
  albumsCount: Int,
  onOpenLyricsSyncStudio: () -> Unit,
  onOpenLyricVideoMaker: () -> Unit,
  onOpenCoverArtStudio: () -> Unit,
  onOpenWidgetStudio: () -> Unit,
  onOpenMonthlyRecap: () -> Unit,
  onOpenInsights: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onDismiss: () -> Unit
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val isDark = surfaceColor.luminance() < 0.5f
  val liquidGlass = LocalAurixLiquidGlass.current
  val reducedMotion = LocalAurixReducedMotion.current
  val accent = MaterialTheme.colorScheme.primary
  val secondaryAccent = MaterialTheme.colorScheme.secondary
  val customTint = liquidGlass.resolveTintColor(accent)
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  val openProgress = remember { Animatable(if (reducedMotion) 1f else 0f) }
  val dragOffsetY = remember { Animatable(0f) }
  var isDismissing by remember { mutableStateOf(false) }

  val maxSlidePx = with(density) { 460.dp.toPx() }
  val dismissThresholdPx = with(density) { 108.dp.toPx() }

  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      openProgress.snapTo(1f)
    } else {
      openProgress.snapTo(0f)
      openProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 380, easing = AurixStudioEase)
      )
    }
  }

  fun dismissWithAnimation(afterDismiss: (() -> Unit)? = null) {
    if (isDismissing) return
    isDismissing = true
    scope.launch {
      if (!reducedMotion) {
        openProgress.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 250, easing = AurixStudioEase)
        )
      }
      onDismiss()
      afterDismiss?.invoke()
    }
  }

  BackHandler(enabled = !isDismissing) {
    dismissWithAnimation()
  }

  val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
  val p = openProgress.value.coerceIn(0f, 1f)
  val dragFrac = (dragOffsetY.value / maxSlidePx).coerceIn(0f, 1f)
  val sheetAlpha = (p * (1f - dragFrac * 0.45f)).coerceIn(0f, 1f)
  val sheetTranslationY = (1f - p) * maxSlidePx + dragOffsetY.value.coerceAtLeast(-22f)
  val scrimAlpha = (if (isDark) 0.42f else 0.18f) * p * (1f - dragFrac)

  val scrimInteraction = remember { MutableInteractionSource() }
  val sheetInteraction = remember { MutableInteractionSource() }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF06050D).copy(alpha = scrimAlpha))
      .clickable(
        interactionSource = scrimInteraction,
        indication = null,
        enabled = !isDismissing
      ) {
        dismissWithAnimation()
      },
    contentAlignment = Alignment.BottomCenter
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 600.dp)
        .statusBarsPadding()
        .padding(top = 28.dp)
        .graphicsLayer {
          translationY = sheetTranslationY
          val scale = lerp(0.96f, 1f, p)
          scaleX = scale
          scaleY = scale
          alpha = sheetAlpha
          transformOrigin = TransformOrigin(0.5f, 1f)
        }
        .aurixCrystalGlass(
          shape = sheetShape,
          darkTheme = isDark,
          tone = AurixCrystalTone.NEUTRAL,
          tintColor = customTint,
          borderWidth = 1.dp,
          cornerRadiusHint = 32.dp,
          isOverlay = true
        )
        .drawBehind {
          if (size.width <= 2f || size.height <= 2f) return@drawBehind
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(customTint.copy(alpha = if (isDark) 0.14f else 0.08f), Color.Transparent),
              center = Offset(size.width * 0.18f, size.height * 0.14f),
              radius = size.maxDimension * 0.62f
            ),
            radius = size.maxDimension * 0.62f,
            center = Offset(size.width * 0.18f, size.height * 0.14f)
          )
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(secondaryAccent.copy(alpha = if (isDark) 0.11f else 0.06f), Color.Transparent),
              center = Offset(size.width * 0.85f, size.height * 0.55f),
              radius = size.maxDimension * 0.54f
            ),
            radius = size.maxDimension * 0.54f,
            center = Offset(size.width * 0.85f, size.height * 0.55f)
          )
        }
        .clickable(
          interactionSource = sheetInteraction,
          indication = null,
          onClick = {}
        )
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 10.dp, bottom = 24.dp)
          .testTag("aurix_studio_hub_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Swipeable grab handle
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .pointerInput(isDismissing) {
              if (isDismissing) return@pointerInput
              detectVerticalDragGestures(
                onVerticalDrag = { change, dragAmount ->
                  change.consume()
                  scope.launch {
                    dragOffsetY.snapTo((dragOffsetY.value + dragAmount).coerceAtLeast(-22f))
                  }
                },
                onDragEnd = {
                  scope.launch {
                    if (dragOffsetY.value >= dismissThresholdPx) {
                      dismissWithAnimation()
                    } else {
                      dragOffsetY.animateTo(
                        targetValue = 0f,
                        animationSpec = if (reducedMotion) snap() else spring(
                          dampingRatio = 0.68f,
                          stiffness = Spring.StiffnessMedium
                        )
                      )
                    }
                  }
                },
                onDragCancel = {
                  scope.launch {
                    dragOffsetY.animateTo(
                      targetValue = 0f,
                      animationSpec = if (reducedMotion) snap() else spring(
                        dampingRatio = 0.68f,
                        stiffness = Spring.StiffnessMedium
                      )
                    )
                  }
                }
              )
            }
            .padding(vertical = 4.dp),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .width(42.dp)
              .height(4.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f))
          )
        }

        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(Brush.linearGradient(listOf(accent, secondaryAccent))),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(17.dp)
                )
              }
              Text(
                text = stringResource(id = R.string.studio_hub_title),
                style = MaterialTheme.typography.titleLarge.copy(
                  fontSize = 21.sp,
                  fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(id = R.string.studio_hub_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = { dismissWithAnimation() },
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("studio_hub_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.cd_close_sheet),
              tint = MaterialTheme.colorScheme.onSurface
            )
          }
        }

        // Active Song Context Strip (Translucent crystal capsule synced to glass settings)
        val stripAlpha = (if (isDark) 0.08f else 0.36f) * liquidGlass.resolvedOpacityScale().coerceIn(0.45f, 1.45f)
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = (if (isDark) Color.White else Color.White).copy(alpha = stripAlpha.coerceIn(0.04f, 0.72f)),
          border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.76f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (currentSong != null) {
              SongArtwork(
                song = currentSong,
                modifier = Modifier.size(40.dp),
                cornerRadius = 10.dp,
                iconSize = 18.dp
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.studio_active_track_label),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (isDark) Color(0xFF22D3EE) else accent
                )
                Text(
                  text = "${currentSong.title} • ${currentSong.artist}",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            } else {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = stringResource(id = R.string.studio_no_active_track_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        // 2x2 Primary Creative Studio Tiles
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_lyrics_title),
            subtitle = if (customLyricsCount > 0) {
              stringResource(id = R.string.studio_tile_lyrics_count, customLyricsCount)
            } else {
              stringResource(id = R.string.studio_tile_lyrics_sub)
            },
            icon = Icons.Rounded.Lyrics,
            gradientColors = listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)),
            isDark = isDark,
            enabled = currentSong != null,
            badgeText = if (currentSong == null) stringResource(id = R.string.studio_play_song_badge) else null,
            staggerDelayMs = 40,
            testTag = "studio_tile_lyrics_sync",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenLyricsSyncStudio) }
          )
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_video_title),
            subtitle = stringResource(id = R.string.studio_tile_video_sub),
            icon = Icons.Rounded.Movie,
            gradientColors = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)),
            isDark = isDark,
            enabled = currentSong != null,
            badgeText = if (currentSong == null) stringResource(id = R.string.studio_play_song_badge) else "9:16",
            staggerDelayMs = 80,
            testTag = "studio_tile_lyric_video",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenLyricVideoMaker) }
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_cover_title),
            subtitle = if (albumsCount > 0) {
              stringResource(id = R.string.studio_tile_cover_count, albumsCount)
            } else {
              stringResource(id = R.string.studio_tile_cover_sub)
            },
            icon = Icons.Rounded.Palette,
            gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF3B82F6)),
            isDark = isDark,
            enabled = true,
            staggerDelayMs = 120,
            testTag = "studio_tile_cover_art",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenCoverArtStudio) }
          )
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_widgets_title),
            subtitle = stringResource(id = R.string.studio_tile_widgets_sub),
            icon = Icons.Rounded.Widgets,
            gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEF4444)),
            isDark = isDark,
            enabled = true,
            staggerDelayMs = 160,
            testTag = "studio_tile_widget_studio",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenWidgetStudio) }
          )
        }

        // Secondary Studio Row: Monthly Recap, Insights, Equalizer
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_recap),
            icon = Icons.Rounded.AutoStories,
            tint = if (isDark) Color(0xFFA855F7) else Color(0xFF7C3AED),
            isDark = isDark,
            testTag = "studio_pill_recap",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenMonthlyRecap) }
          )
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_insights),
            icon = Icons.Rounded.Insights,
            tint = if (isDark) Color(0xFF22D3EE) else Color(0xFF0284C7),
            isDark = isDark,
            testTag = "studio_pill_insights",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenInsights) }
          )
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_eq),
            icon = Icons.Rounded.GraphicEq,
            tint = accent,
            isDark = isDark,
            testTag = "studio_pill_eq",
            modifier = Modifier.weight(1f),
            onClick = { dismissWithAnimation(onOpenEqualizer) }
          )
        }
      }
    }
  }
}

@Composable
private fun StudioFeatureTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  gradientColors: List<Color>,
  isDark: Boolean,
  enabled: Boolean,
  badgeText: String? = null,
  staggerDelayMs: Int = 0,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val reducedMotion = LocalAurixReducedMotion.current
  val customTint = liquidGlass.tintPreset.fixedColor
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val interactionSource = remember { MutableInteractionSource() }
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  val enterAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      enterAnim.snapTo(1f)
    } else {
      delay(staggerDelayMs.toLong())
      enterAnim.animateTo(1f, tween(340, easing = AurixStudioEase))
    }
  }

  val shape = RoundedCornerShape(22.dp)
  val tintMix = if (customTint != null) glassStyle.tintStrength else if (glassStyle.isPrism) 0.12f else 0f
  val surfaceFill = if (isDark) {
    val cTop = customTint?.let { lerp(Color.White, it, tintMix) } ?: Color.White
    val cBot = customTint?.let { lerp(Color.White, it, tintMix * 0.7f) } ?: Color.White
    val a1 = ((if (enabled) 0.14f else 0.06f) * opacityScale).coerceIn(0.03f, 0.36f)
    val a2 = ((if (enabled) 0.05f else 0.02f) * opacityScale).coerceIn(0.01f, 0.22f)
    Brush.verticalGradient(listOf(cTop.copy(alpha = a1), cBot.copy(alpha = a2)))
  } else {
    val cTop = customTint?.let { lerp(Color.White, it, tintMix * 0.35f) } ?: Color.White
    val cBot = customTint?.let { lerp(Color(0xFFF1F5F9), it, tintMix * 0.42f) } ?: Color(0xFFF1F5F9)
    val a1 = ((if (enabled) 0.62f else 0.38f) * opacityScale).coerceIn(0.16f, 0.92f)
    val a2 = ((if (enabled) 0.46f else 0.26f) * opacityScale).coerceIn(0.10f, 0.84f)
    Brush.verticalGradient(listOf(cTop.copy(alpha = a1), cBot.copy(alpha = a2)))
  }
  val borderScale = (opacityScale * glassStyle.borderBoost).coerceIn(0.55f, 1.40f)
  val borderBrush = when {
    glassStyle.isPrism -> Brush.linearGradient(
      listOf(
        Color(0xFF67E8F9).copy(alpha = 0.56f * borderScale.coerceAtMost(1.2f)),
        Color.White.copy(alpha = 0.48f),
        Color(0xFFC084FC).copy(alpha = 0.48f)
      )
    )
    customTint != null -> Brush.verticalGradient(
      listOf(
        lerp(customTint, Color.White, 0.40f).copy(alpha = if (enabled) 0.50f else 0.20f),
        customTint.copy(alpha = if (enabled) 0.22f else 0.08f)
      )
    )
    isDark -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = if (enabled) 0.28f else 0.10f),
        Color.White.copy(alpha = if (enabled) 0.08f else 0.04f)
      )
    )
    else -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = if (enabled) 0.92f else 0.50f),
        Color.Black.copy(alpha = if (enabled) 0.08f else 0.04f)
      )
    )
  }

  val enterLiftPx = with(density) { 12.dp.toPx() }
  val e = enterAnim.value

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .heightIn(min = 128.dp)
      .graphicsLayer {
        alpha = e
        translationY = (1f - e) * enterLiftPx
      }
      .aurixLiquidTouch(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.95f,
        glowShape = shape
      )
      .clip(shape)
      .background(surfaceFill)
      .border(1.dp, borderBrush, shape)
      .clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        enabled = enabled,
        role = Role.Button
      ) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
      .padding(14.dp)
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
              Brush.linearGradient(
                colors = if (enabled) gradientColors else gradientColors.map { it.copy(alpha = 0.35f) }
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
            modifier = Modifier.size(21.dp)
          )
        }
        if (!badgeText.isNullOrBlank()) {
          Surface(
            shape = CircleShape,
            color = if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
          }
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.5.sp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.50f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.90f else 0.50f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun StudioQuickPill(
  label: String,
  icon: ImageVector,
  tint: Color,
  isDark: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val customTint = liquidGlass.tintPreset.fixedColor
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val interactionSource = remember { MutableInteractionSource() }
  val haptic = LocalHapticFeedback.current
  val pillShape = RoundedCornerShape(16.dp)
  val fillAlpha = (if (isDark) 0.10f else 0.42f) * opacityScale.coerceIn(0.45f, 1.45f)
  val borderColor = when {
    liquidGlass.style.isPrism -> Color(0xFF67E8F9).copy(alpha = 0.45f)
    customTint != null -> customTint.copy(alpha = 0.42f)
    isDark -> Color.White.copy(alpha = 0.18f)
    else -> Color.White.copy(alpha = 0.85f)
  }

  Surface(
    onClick = {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onClick()
    },
    interactionSource = interactionSource,
    shape = pillShape,
    color = (customTint?.let { lerp(Color.White, it, 0.25f) } ?: Color.White).copy(
      alpha = fillAlpha.coerceIn(0.04f, 0.72f)
    ),
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .defaultMinSize(minHeight = 48.dp)
      .aurixLiquidTouch(
        interactionSource = interactionSource,
        pressedScale = 0.95f,
        glowShape = pillShape
      )
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
