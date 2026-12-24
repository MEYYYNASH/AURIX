package com.example.ui.screens.studio

import com.example.ui.motion.aurixSpringSheetEntrance
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.LyricLine
import com.example.ui.theme.AurixFontFamilies
import com.example.ui.theme.KhmerTypography
import com.example.ui.theme.ScriptRunType
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

object StudioFonts {
  val Anton = FontFamily(Font(R.font.anton, FontWeight.Normal))
  val SpaceMono = FontFamily(Font(R.font.space_mono, FontWeight.Normal))
  val Manrope = FontFamily(Font(R.font.manrope, FontWeight.Normal))
  val PermanentMarker = FontFamily(Font(R.font.permanent_marker, FontWeight.Normal))
  val Vt323 = FontFamily(Font(R.font.vt323, FontWeight.Normal))
  val SpaceGrotesk = FontFamily(Font(R.font.space_grotesk, FontWeight.Bold))
  val KantumruyPro = AurixFontFamilies.KantumruyProFamily
}

fun containsKhmerText(text: String): Boolean =
  text.any { KhmerTypography.isKhmerChar(it) }

@Composable
fun rememberMixedStudioText(
  text: String,
  latinFamily: FontFamily,
  fontWeight: FontWeight = FontWeight.Normal,
  latinRelativeScale: Float = 1f,
  khmerRelativeScale: Float = 1.02f
): AnnotatedString = remember(text, latinFamily, fontWeight, latinRelativeScale, khmerRelativeScale) {
  if (!containsKhmerText(text)) {
    buildAnnotatedString {
      withStyle(SpanStyle(fontFamily = latinFamily, fontWeight = fontWeight)) {
        append(text)
      }
    }
  } else {
    val runs = KhmerTypography.segmentScriptRuns(text)
    buildAnnotatedString {
      runs.forEach { run ->
        when (run.type) {
          ScriptRunType.KHMER -> withStyle(
            SpanStyle(
              fontFamily = StudioFonts.KantumruyPro,
              fontWeight = fontWeight,
              letterSpacing = 0.sp
            )
          ) {
            append(run.text)
          }
          else -> withStyle(
            SpanStyle(
              fontFamily = latinFamily,
              fontWeight = fontWeight
            )
          ) {
            append(run.text)
          }
        }
      }
    }
  }
}

fun formatStudioElapsed(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return "%02d:%02d".format(mins, secs)
}

fun formatStudioRemaining(positionMs: Long, durationMs: Long): String {
  val rem = (durationMs - positionMs).coerceAtLeast(0L)
  return "-${formatStudioElapsed(rem)}"
}

@Composable
fun rememberStudioPositionProvider(fallbackPositionMs: Long): () -> Long {
  val local = LocalStudioPositionMs.current
  val fallbackState = rememberUpdatedState(fallbackPositionMs)
  return remember(local) { local ?: { fallbackState.value } }
}

@Composable
fun rememberStudioBeatProvider(fallbackBeat: Float): () -> Float {
  val local = LocalStudioBeatEnergy.current
  val fallbackState = rememberUpdatedState(fallbackBeat)
  return remember(local) { local ?: { fallbackState.value } }
}

/**
 * Leaf timestamp composable that only recomposes once per second, never at 30-60fps.
 */
@Composable
fun StudioElapsedText(
  fallbackPositionMs: Long,
  style: TextStyle,
  modifier: Modifier = Modifier,
  suffixTotalMs: Long? = null
) {
  val posProvider = rememberStudioPositionProvider(fallbackPositionMs)
  val elapsedSec by remember(posProvider) {
    derivedStateOf { (posProvider() / 1000L).coerceAtLeast(0L) }
  }
  val text = if (suffixTotalMs != null) {
    "${formatStudioElapsed(elapsedSec * 1000L)} / ${formatStudioElapsed(suffixTotalMs)}"
  } else {
    formatStudioElapsed(elapsedSec * 1000L)
  }
  Text(
    text = text,
    style = style,
    maxLines = 1,
    softWrap = false,
    modifier = modifier
  )
}

@Composable
fun StudioRemainingText(
  fallbackPositionMs: Long,
  durationMs: Long,
  style: TextStyle,
  modifier: Modifier = Modifier
) {
  val posProvider = rememberStudioPositionProvider(fallbackPositionMs)
  val remSec by remember(posProvider, durationMs) {
    derivedStateOf {
      val rem = (durationMs - posProvider()).coerceAtLeast(0L)
      rem / 1000L
    }
  }
  Text(
    text = "-${formatStudioElapsed(remSec * 1000L)}",
    style = style,
    maxLines = 1,
    softWrap = false,
    modifier = modifier
  )
}

/**
 * Leaf active-lyric preview text that only recomposes when the current lyric line changes.
 */
@Composable
fun StudioLiveLyricLine(
  lyrics: List<LyricLine>,
  fallbackPositionMs: Long,
  lyricOffsetMs: Long,
  emptyFallback: String,
  latinFont: FontFamily,
  fontWeight: FontWeight = FontWeight.Medium,
  fontSize: androidx.compose.ui.unit.TextUnit = 14.sp,
  lineHeight: androidx.compose.ui.unit.TextUnit = 21.sp,
  color: Color,
  textDecoration: TextDecoration? = null,
  modifier: Modifier = Modifier
) {
  val posProvider = rememberStudioPositionProvider(fallbackPositionMs)
  val lineText by remember(lyrics, posProvider, lyricOffsetMs, emptyFallback) {
    derivedStateOf {
      val pos = posProvider() + lyricOffsetMs
      lyrics.lastOrNull { it.timestampMs <= pos }?.text ?: emptyFallback
    }
  }
  Text(
    text = rememberMixedStudioText(lineText, latinFont, fontWeight),
    fontSize = fontSize,
    lineHeight = lineHeight,
    color = color,
    textDecoration = textDecoration,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
    modifier = modifier
  )
}

/**
 * Accessible 48dp touch-target pressable container with 0.88x scale press animation + light haptic.
 */
@Composable
fun StudioPressable(
  onClick: () -> Unit,
  contentDescription: String,
  testTag: String,
  reducedMotion: Boolean = false,
  modifier: Modifier = Modifier,
  shape: Shape = CircleShape,
  enabled: Boolean = true,
  content: @Composable BoxScope.() -> Unit
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (pressed && enabled) 0.88f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.68f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "studio_press_$testTag"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .clip(shape)
      .semantics { this.contentDescription = contentDescription }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button
      ) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
      .testTag(testTag),
    content = content
  )
}

/**
 * 64-bar Canvas waveform seek bar: played bars glow in accentColor, bars near playhead animate
 * smoothly with beatEnergy, and horizontal drag or tap scrubs playback.
 */
@Composable
fun WaveformSeekBar(
  songId: String,
  positionMs: Long,
  durationMs: Long,
  isPlaying: Boolean,
  beatEnergy: Float,
  activeColor: Color,
  inactiveColor: Color,
  reducedMotion: Boolean,
  onSeekTo: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(positionMs)
  val beatProvider = rememberStudioBeatProvider(beatEnergy)
  val dur = durationMs.coerceAtLeast(1L)
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }

  val barAmplitudes = remember(songId) {
    val seed = songId.hashCode().toLong()
    List(64) { i ->
      val v1 = abs(sin((i * 0.42f) + (seed % 97) * 0.13f))
      val v2 = abs(cos((i * 0.87f) + (seed % 53) * 0.09f))
      (0.24f + 0.76f * (0.62f * v1 + 0.38f * v2)).coerceIn(0.22f, 1.0f)
    }
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .semantics { contentDescription = "Audio waveform scrubber" }
      .pointerInput(dur) {
        detectTapGestures { offset ->
          val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSeekTo((frac * dur).roundToLong())
        }
      }
      .pointerInput(dur) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            isDragging = true
            dragFraction = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          },
          onHorizontalDrag = { change, _ ->
            change.consume()
            dragFraction = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          },
          onDragEnd = {
            onSeekTo((dragFraction * dur).roundToLong())
            isDragging = false
          },
          onDragCancel = {
            isDragging = false
          }
        )
      }
      .testTag("studio_waveform_seekbar")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val liveFraction = (posProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f)
      val displayedFraction = if (isDragging) dragFraction else liveFraction
      val liveEnergy = if (isPlaying && !reducedMotion) beatProvider().coerceIn(0f, 1f) else 0f

      val count = barAmplitudes.size
      val slotW = size.width / count.toFloat()
      val barW = (slotW * 0.56f).coerceIn(2.dp.toPx(), 4.5.dp.toPx())
      val centerY = size.height * 0.5f
      val playheadIdx = displayedFraction * (count - 1).toFloat()

      for (i in 0 until count) {
        val distFromHead = abs(i.toFloat() - playheadIdx)
        val nearFactor = (1f - (distFromHead / 5.5f)).coerceIn(0f, 1f)
        val beatLift = if (reducedMotion) 0f else nearFactor * liveEnergy * 0.36f
        val dragLift = if (isDragging && nearFactor > 0.3f) 0.16f else 0f
        val amp = (barAmplitudes[i] + beatLift + dragLift).coerceIn(0.18f, 1.0f)

        val h = (size.height * 0.86f * amp).coerceAtLeast(4.dp.toPx())
        val left = i * slotW + (slotW - barW) * 0.5f
        val top = centerY - h * 0.5f
        val barColor = if (i <= playheadIdx) activeColor else inactiveColor

        drawRoundRect(
          color = barColor,
          topLeft = Offset(left, top),
          size = Size(barW, h),
          cornerRadius = CornerRadius(barW * 0.5f, barW * 0.5f)
        )
      }

      // Crisp playhead marker line
      val headX = displayedFraction * size.width
      drawLine(
        color = activeColor,
        start = Offset(headX, 2.dp.toPx()),
        end = Offset(headX, size.height - 2.dp.toPx()),
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
      )
    }
  }
}

/**
 * Radio-style horizontal Canvas tuning dial: seconds ruler scrolls underneath a fixed red center needle.
 */
@Composable
fun TickDial(
  positionMs: Long,
  durationMs: Long,
  reducedMotion: Boolean,
  onSeekTo: (Long) -> Unit,
  modifier: Modifier = Modifier,
  backgroundColor: Color = Color(0xFF1F1C18),
  tickColor: Color = Color(0xFFE7DEC9),
  needleColor: Color = Color(0xFFD9381E)
) {
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(positionMs)
  val dur = durationMs.coerceAtLeast(1000L)
  var isDragging by remember { mutableStateOf(false) }
  var dragPosMs by remember { mutableFloatStateOf(positionMs.toFloat()) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(54.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(backgroundColor)
      .border(1.5.dp, Color(0xFF3E3830), RoundedCornerShape(10.dp))
      .semantics { contentDescription = "Radio tuning seek dial" }
      .pointerInput(dur) {
        val pxPerSec = 10.dp.toPx()
        detectHorizontalDragGestures(
          onDragStart = {
            isDragging = true
            dragPosMs = posProvider().toFloat()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          },
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            val deltaMs = -(dragAmount / pxPerSec) * 1000f
            dragPosMs = (dragPosMs + deltaMs).coerceIn(0f, dur.toFloat())
          },
          onDragEnd = {
            onSeekTo(dragPosMs.roundToLong())
            isDragging = false
          },
          onDragCancel = {
            isDragging = false
          }
        )
      }
      .testTag("studio_cassette_tick_dial")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val effectiveMs = if (isDragging) dragPosMs.roundToLong() else posProvider().coerceIn(0L, dur)
      val totalSec = (dur / 1000f).coerceAtLeast(1f)
      val currentSec = (effectiveMs / 1000f).coerceIn(0f, totalSec)

      val centerX = size.width * 0.5f
      val pxPerSec = 10.dp.toPx()
      val minSecVisible = ((currentSec - (centerX / pxPerSec)).toInt() - 2).coerceAtLeast(0)
      val maxSecVisible = ((currentSec + (centerX / pxPerSec)).toInt() + 2).coerceAtMost(totalSec.toInt())

      for (sec in minSecVisible..maxSecVisible step 2) {
        val x = centerX + (sec - currentSec) * pxPerSec
        val isMajor = sec % 10 == 0
        val topY = if (isMajor) 10.dp.toPx() else 20.dp.toPx()
        val bottomY = size.height - 10.dp.toPx()
        drawLine(
          color = if (isMajor) tickColor.copy(alpha = 0.92f) else tickColor.copy(alpha = 0.40f),
          start = Offset(x, topY),
          end = Offset(x, bottomY),
          strokeWidth = if (isMajor) 2.dp.toPx() else 1.2.dp.toPx(),
          cap = StrokeCap.Round
        )
      }

      // Fixed red tuning needle
      drawLine(
        color = needleColor,
        start = Offset(centerX, 3.dp.toPx()),
        end = Offset(centerX, size.height - 3.dp.toPx()),
        strokeWidth = 2.6.dp.toPx(),
        cap = StrokeCap.Round
      )
      drawCircle(
        color = needleColor,
        radius = 3.5.dp.toPx(),
        center = Offset(centerX, 6.dp.toPx())
      )
    }
  }
}

/**
 * Vertical seek ruler for Swiss Editorial: grid ticks with bright orange current-time indicator.
 */
@Composable
fun VerticalSeekRuler(
  positionMs: Long,
  durationMs: Long,
  inkColor: Color,
  accentColor: Color,
  onSeekTo: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(positionMs)
  val dur = durationMs.coerceAtLeast(1L)
  var isDragging by remember { mutableStateOf(false) }
  var dragFrac by remember { mutableFloatStateOf(0f) }

  Box(
    modifier = modifier
      .width(48.dp)
      .fillMaxHeight()
      .semantics { contentDescription = "Vertical timeline seek ruler" }
      .pointerInput(dur) {
        detectTapGestures { offset ->
          val next = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSeekTo((next * dur).roundToLong())
        }
      }
      .pointerInput(dur) {
        detectVerticalDragGestures(
          onDragStart = { offset ->
            isDragging = true
            dragFrac = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          },
          onVerticalDrag = { change, _ ->
            change.consume()
            dragFrac = (change.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          },
          onDragEnd = {
            onSeekTo((dragFrac * dur).roundToLong())
            isDragging = false
          },
          onDragCancel = {
            isDragging = false
          }
        )
      }
      .testTag("studio_swiss_vertical_ruler")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val liveFrac = (posProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f)
      val frac = if (isDragging) dragFrac else liveFrac
      val ticks = 28
      val markerY = frac * (size.height - 8.dp.toPx()) + 4.dp.toPx()

      for (i in 0..ticks) {
        val y = 4.dp.toPx() + (size.height - 8.dp.toPx()) * (i.toFloat() / ticks.toFloat())
        val isMajor = i % 7 == 0
        val tickLen = if (isMajor) size.width * 0.62f else size.width * 0.34f
        val passed = y <= markerY
        drawLine(
          color = if (passed) inkColor.copy(alpha = 0.90f) else inkColor.copy(alpha = 0.28f),
          start = Offset(0f, y),
          end = Offset(tickLen, y),
          strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
        )
      }

      // Sharp orange progress marker
      drawLine(
        color = accentColor,
        start = Offset(0f, markerY),
        end = Offset(size.width, markerY),
        strokeWidth = 3.dp.toPx()
      )
      drawCircle(
        color = accentColor,
        radius = 4.dp.toPx(),
        center = Offset(size.width - 5.dp.toPx(), markerY)
      )
    }
  }
}

/**
 * Play/Pause white disc inside a Canvas progress ring.
 */
@Composable
fun RingPlayButton(
  isPlaying: Boolean,
  progress: Float,
  ringColor: Color,
  trackColor: Color,
  discColor: Color = Color.White,
  iconTint: Color = Color(0xFF0A0A0D),
  discSize: Dp = 64.dp,
  reducedMotion: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  durationMs: Long = 0L
) {
  val posProvider = LocalStudioPositionMs.current
  val cd = stringResource(id = if (isPlaying) R.string.cd_pause else R.string.cd_play)

  StudioPressable(
    onClick = onClick,
    contentDescription = cd,
    testTag = "studio_ring_play_button",
    reducedMotion = reducedMotion,
    modifier = modifier.size(discSize + 14.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val liveProg = if (posProvider != null && durationMs > 0L) {
        (posProvider().toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
      } else {
        progress.coerceIn(0f, 1f)
      }
      val strokePx = 3.dp.toPx()
      val inset = strokePx * 0.5f + 1.dp.toPx()
      val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
      drawArc(
        color = trackColor,
        startAngle = -90f,
        sweepAngle = 360f,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
      )
      drawArc(
        color = ringColor,
        startAngle = -90f,
        sweepAngle = 360f * liveProg,
        useCenter = false,
        topLeft = Offset(inset, inset),
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round)
      )
    }
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(discSize)
        .clip(CircleShape)
        .background(discColor)
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = null,
        tint = iconTint,
        modifier = Modifier.size(discSize * 0.5f)
      )
    }
  }
}

enum class StudioLyricsVisualMode {
  NOIR_OUTLINE_ACCENT,
  GLASS_GLOW,
  CASSETTE_LCD,
  SWISS_UNDERLINE
}

/**
 * Shared synced Lyrics list respecting Khmer Kantumruy Pro typography,
 * tap-to-seek, smooth active-line scrolling, and empty "Search lyrics" prompt.
 */
@Composable
fun LyricsList(
  lyrics: List<LyricLine>,
  plainLyrics: String?,
  positionMs: Long,
  lyricOffsetMs: Long,
  language: String,
  accentColor: Color,
  inactiveTextColor: Color,
  activeTextColor: Color,
  latinFont: FontFamily,
  visualMode: StudioLyricsVisualMode,
  reducedMotion: Boolean,
  onLineClick: (Long) -> Unit,
  onSearchLyrics: () -> Unit,
  modifier: Modifier = Modifier
) {
  val listState = rememberLazyListState()
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(positionMs)

  val activeIndex by remember(lyrics, posProvider, lyricOffsetMs) {
    derivedStateOf {
      if (lyrics.isEmpty()) -1
      else {
        val effectivePos = posProvider() + lyricOffsetMs
        lyrics.indexOfLast { it.timestampMs <= effectivePos }.coerceAtLeast(0)
      }
    }
  }

  LaunchedEffect(activeIndex, reducedMotion) {
    if (activeIndex >= 0 && lyrics.isNotEmpty()) {
      val target = (activeIndex - 1).coerceAtLeast(0)
      if (reducedMotion) {
        listState.scrollToItem(target)
      } else {
        listState.animateScrollToItem(target)
      }
    }
  }

  if (lyrics.isEmpty() && plainLyrics.isNullOrBlank()) {
    // Empty state required by specification (Khmer + English)
    Box(
      contentAlignment = Alignment.Center,
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = 24.dp)
        .testTag("studio_lyrics_empty_state")
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "រកមិនឃើញទំនុកច្រៀងសម្រាប់បទនេះទេ",
          fontFamily = StudioFonts.KantumruyPro,
          fontSize = 18.sp,
          lineHeight = 27.sp,
          letterSpacing = 0.sp,
          fontWeight = FontWeight.SemiBold,
          color = activeTextColor,
          textAlign = TextAlign.Center
        )
        Text(
          text = "No lyrics found",
          fontFamily = latinFont,
          fontSize = 14.sp,
          color = inactiveTextColor,
          textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(4.dp))
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSearchLyrics()
          },
          shape = RoundedCornerShape(999.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = accentColor,
            contentColor = if (accentColor == Color.White || accentColor == NoirAccent.LIME.color) {
              Color(0xFF0A0A0C)
            } else {
              Color.White
            }
          ),
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("studio_search_lyrics_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (language.equals("km", ignoreCase = true)) {
              stringResource(id = R.string.studio_search_lyrics)
            } else {
              "Search lyrics"
            },
            fontFamily = if (language.equals("km", ignoreCase = true)) StudioFonts.KantumruyPro else latinFont,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (language.equals("km", ignoreCase = true)) 0.sp else 0.2.sp
          )
        }
      }
    }
    return
  }

  if (lyrics.isEmpty() && !plainLyrics.isNullOrBlank()) {
    val lines = remember(plainLyrics) { plainLyrics.lines().filter { it.isNotBlank() } }
    LazyColumn(
      modifier = modifier
        .fillMaxSize()
        .testTag("studio_plain_lyrics_list"),
      contentPadding = PaddingValues(horizontal = 20.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      itemsIndexed(lines) { _, line ->
        val isKhmer = containsKhmerText(line)
        Text(
          text = rememberMixedStudioText(line, latinFont, FontWeight.Medium),
          fontSize = if (isKhmer) 19.sp else 18.sp,
          lineHeight = if (isKhmer) 29.sp else 26.sp,
          color = activeTextColor.copy(alpha = 0.88f)
        )
      }
    }
    return
  }

  LazyColumn(
    state = listState,
    modifier = modifier
      .fillMaxSize()
      .testTag("studio_synced_lyrics_list"),
    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 28.dp),
    verticalArrangement = Arrangement.spacedBy(
      when (visualMode) {
        StudioLyricsVisualMode.NOIR_OUTLINE_ACCENT -> 18.dp
        else -> 14.dp
      }
    )
  ) {
    itemsIndexed(lyrics, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
      val isCurrent = index == activeIndex
      val isKhmer = containsKhmerText(line.text)
      val displayText = if (visualMode == StudioLyricsVisualMode.NOIR_OUTLINE_ACCENT && !isKhmer) {
        line.text.uppercase()
      } else {
        line.text
      }
      val annotated = rememberMixedStudioText(
        text = displayText,
        latinFamily = latinFont,
        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
      )

      val scaleTarget = if (isCurrent && !reducedMotion) 1.02f else 1f
      val rowScale by animateFloatAsState(
        targetValue = scaleTarget,
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "lyric_line_scale_$index"
      )

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            scaleX = rowScale
            scaleY = rowScale
          }
          .clip(RoundedCornerShape(14.dp))
          .clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onLineClick(line.timestampMs)
          }
          .padding(horizontal = 10.dp, vertical = 8.dp)
          .testTag("studio_lyric_line_$index")
      ) {
        when (visualMode) {
          StudioLyricsVisualMode.NOIR_OUTLINE_ACCENT -> {
            val baseFont = if (isKhmer) StudioFonts.KantumruyPro else StudioFonts.Anton
            val fontSize = if (isKhmer) 24.sp else 30.sp
            val lineHeight = if (isKhmer) 36.sp else 34.sp
            if (isCurrent) {
              Text(
                text = annotated,
                fontFamily = baseFont,
                fontSize = fontSize,
                lineHeight = lineHeight,
                color = accentColor,
                letterSpacing = if (isKhmer) 0.sp else 0.5.sp
              )
            } else {
              // Crisp outline stroke for inactive Noir lines
              Text(
                text = displayText,
                style = TextStyle(
                  fontFamily = baseFont,
                  fontSize = fontSize,
                  lineHeight = lineHeight,
                  letterSpacing = if (isKhmer) 0.sp else 0.5.sp,
                  color = inactiveTextColor,
                  drawStyle = Stroke(width = 2.4f)
                )
              )
            }
          }

          StudioLyricsVisualMode.SWISS_UNDERLINE -> {
            Text(
              text = annotated,
              fontSize = if (isKhmer) 20.sp else 21.sp,
              lineHeight = if (isKhmer) 31.sp else 28.sp,
              color = if (isCurrent) activeTextColor else inactiveTextColor,
              textDecoration = if (isCurrent) TextDecoration.Underline else TextDecoration.None
            )
            if (isCurrent) {
              Spacer(modifier = Modifier.height(4.dp))
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.45f)
                  .height(3.dp)
                  .background(accentColor)
              )
            }
          }

          StudioLyricsVisualMode.GLASS_GLOW -> {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = if (isCurrent) Color.White.copy(alpha = 0.14f) else Color.Transparent,
              border = if (isCurrent) BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)) else null
            ) {
              Text(
                text = annotated,
                fontSize = if (isKhmer) 20.sp else 21.sp,
                lineHeight = if (isKhmer) 31.sp else 28.sp,
                color = if (isCurrent) activeTextColor else inactiveTextColor,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              )
            }
          }

          StudioLyricsVisualMode.CASSETTE_LCD -> {
            Text(
              text = annotated,
              fontSize = if (isKhmer) 19.sp else 22.sp,
              lineHeight = if (isKhmer) 28.sp else 26.sp,
              color = if (isCurrent) accentColor else inactiveTextColor
            )
          }
        }
      }
    }
  }
}

/**
 * Clean 3-slot Studio Top Bar across all 4 skins:
 * [Back]   [Player | Lyrics]   [Controls Menu (⋮)]
 * Moves skin switching into the clean Studio Control Sheet (with long-press quick-cycle)
 * so the header stays balanced and clutter-free.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StudioSharedHeader(
  activeTab: PlayerTab,
  skin: PlayerSkin,
  language: String,
  playbackSpeed: Float,
  sleepMinutes: Int,
  sleepEndOfTrack: Boolean,
  noirAccent: NoirAccent,
  isLightSurface: Boolean,
  accentColor: Color,
  reducedMotion: Boolean,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier,
  pillContainerColor: Color? = null,
  pillBorderColor: Color? = null,
  contentTint: Color? = null
) {
  var sheetOpen by remember { mutableStateOf(false) }
  val haptic = LocalHapticFeedback.current
  val ink = contentTint ?: if (isLightSurface) Color(0xFF0D0D0D) else Color.White
  val pillBg = pillContainerColor ?: if (isLightSurface) Color(0x14000000) else Color(0x1FFFFFFF)
  val pillBorder = pillBorderColor ?: if (isLightSurface) Color(0x2E000000) else Color(0x33FFFFFF)
  val labelFont = if (language.equals("km", ignoreCase = true)) StudioFonts.KantumruyPro else {
    when (skin) {
      PlayerSkin.NoirPoster -> StudioFonts.SpaceMono
      PlayerSkin.LiquidGlass -> StudioFonts.Manrope
      PlayerSkin.Cassette -> StudioFonts.SpaceMono
      PlayerSkin.SwissEditorial -> StudioFonts.SpaceGrotesk
    }
  }

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 14.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    // Left: Back Chevron
    StudioPressable(
      onClick = callbacks.onBack,
      contentDescription = stringResource(id = R.string.studio_cd_back),
      testTag = "studio_back_button",
      reducedMotion = reducedMotion,
      modifier = Modifier
        .size(48.dp)
        .background(pillBg, CircleShape)
        .border(1.dp, pillBorder, CircleShape)
    ) {
      Icon(
        imageVector = Icons.Rounded.ChevronLeft,
        contentDescription = null,
        tint = ink,
        modifier = Modifier.size(26.dp)
      )
    }

    // Center: Player / Lyrics Segmented Toggle
    Surface(
      shape = CircleShape,
      color = pillBg,
      border = BorderStroke(1.dp, pillBorder),
      modifier = Modifier.height(44.dp)
    ) {
      Row(
        modifier = Modifier.padding(3.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        val tabs = listOf(
          PlayerTab.PLAYER to stringResource(id = R.string.np_tab_player),
          PlayerTab.LYRICS to stringResource(id = R.string.np_tab_lyrics)
        )
        tabs.forEach { (tab, label) ->
          val selected = activeTab == tab
          val segScale by animateFloatAsState(
            targetValue = if (selected) 1f else 0.96f,
            animationSpec = if (reducedMotion) snap() else tween(180),
            label = "tab_${tab.name}"
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .graphicsLayer {
                scaleX = segScale
                scaleY = segScale
              }
              .clip(CircleShape)
              .background(if (selected) accentColor else Color.Transparent)
              .clickable { callbacks.onSelectTab(tab) }
              .testTag(if (tab == PlayerTab.PLAYER) "studio_tab_player" else "studio_tab_lyrics")
              .padding(horizontal = 16.dp, vertical = 7.dp)
          ) {
            val activeTextInk = if (
              accentColor == Color.White ||
              accentColor == NoirAccent.LIME.color ||
              accentColor == Color(0xFF4CC9FF)
            ) {
              Color(0xFF0A0A0D)
            } else {
              Color.White
            }
            Text(
              text = label,
              fontFamily = if (containsKhmerText(label)) StudioFonts.KantumruyPro else labelFont,
              fontSize = 12.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = if (containsKhmerText(label)) 0.sp else 0.3.sp,
              color = if (selected) activeTextInk else ink.copy(alpha = 0.78f),
              maxLines = 1
            )
          }
        }
      }
    }

    // Right: Single clean Studio Controls button (tap opens sheet; long-press quick-cycles skin)
    val moreCd = stringResource(id = R.string.cd_more_menu)
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(48.dp)
        .clip(CircleShape)
        .background(pillBg, CircleShape)
        .border(1.dp, pillBorder, CircleShape)
        .semantics { contentDescription = moreCd }
        .combinedClickable(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            sheetOpen = true
          },
          onLongClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            callbacks.onCycleSkin()
          }
        )
        .testTag("studio_more_menu_button")
    ) {
      Icon(
        imageVector = Icons.Rounded.MoreVert,
        contentDescription = null,
        tint = ink,
        modifier = Modifier.size(21.dp)
      )
      // Subtle active accent indicator dot
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(9.dp)
          .size(6.dp)
          .clip(CircleShape)
          .background(accentColor)
      )
    }
  }

  if (sheetOpen) {
    StudioControlSheet(
      skin = skin,
      language = language,
      playbackSpeed = playbackSpeed,
      sleepMinutes = sleepMinutes,
      sleepEndOfTrack = sleepEndOfTrack,
      noirAccent = noirAccent,
      accentColor = accentColor,
      callbacks = callbacks,
      onDismiss = { sheetOpen = false }
    )
  }
}

/**
 * Clean, skin-harmonized Studio Controls Bottom Sheet replacing the legacy dark DropdownMenu:
 * 1-tap Skin Switcher (plus Noir accent dots & All Themes link), Speed pills, Sleep pills, and Language toggle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StudioControlSheet(
  skin: PlayerSkin,
  language: String,
  playbackSpeed: Float,
  sleepMinutes: Int,
  sleepEndOfTrack: Boolean,
  noirAccent: NoirAccent,
  accentColor: Color,
  callbacks: PlayerCallbacks,
  onDismiss: () -> Unit
) {
  val isKm = language.equals("km", ignoreCase = true)
  val haptic = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  val (containerColor, cardColor, inkColor) = when (skin) {
    PlayerSkin.NoirPoster -> Triple(Color(0xFF0E0F14), Color(0xFF191B23), Color.White)
    PlayerSkin.LiquidGlass -> Triple(Color(0xFF101626), Color(0xFF1A233A), Color.White)
    PlayerSkin.Cassette -> Triple(Color(0xFFF3ECE0), Color(0xFFE7DEC9), Color(0xFF1F1C18))
    PlayerSkin.SwissEditorial -> Triple(Color(0xFFF2EFE8), Color(0xFFE6E1D5), Color(0xFF0D0D0D))
  }
  val borderColor = inkColor.copy(alpha = if (skin.isLightSurface) 0.16f else 0.14f)
  val selectedInk = if (
    accentColor == Color.White ||
    accentColor == NoirAccent.LIME.color ||
    accentColor == Color(0xFF4CC9FF)
  ) {
    Color(0xFF0A0A0D)
  } else {
    Color.White
  }
  val sectionFont = if (isKm) StudioFonts.KantumruyPro else StudioFonts.Manrope

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = containerColor,
    contentColor = inkColor,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .padding(horizontal = 20.dp)
        .padding(bottom = 26.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
      // 1. Player Skin + All Themes link
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Palette,
              contentDescription = null,
              tint = accentColor,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = if (isKm) "រចនាបថកម្មវិធីចាក់" else "Player Theme",
              fontFamily = sectionFont,
              fontSize = 14.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = if (isKm) 0.sp else 0.2.sp,
              color = inkColor
            )
          }
          Surface(
            shape = CircleShape,
            color = cardColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
              .defaultMinSize(minHeight = 36.dp)
              .clip(CircleShape)
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onDismiss()
                callbacks.onOpenAllSkins()
              }
              .testTag("studio_menu_all_skins_item")
          ) {
            Text(
              text = stringResource(id = R.string.studio_menu_all_skins),
              fontFamily = if (isKm) StudioFonts.KantumruyPro else StudioFonts.Manrope,
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold,
              letterSpacing = if (isKm) 0.sp else 0.1.sp,
              color = inkColor.copy(alpha = 0.85f),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
            )
          }
        }

        // 4 Clean Skin Chips in 1 Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          PlayerSkin.entries.forEach { entry ->
            val selected = entry == skin
            val shortLabel = when (entry) {
              PlayerSkin.NoirPoster -> if (isKm) "Noir" else "Noir"
              PlayerSkin.LiquidGlass -> if (isKm) "កញ្ចក់" else "Glass"
              PlayerSkin.Cassette -> if (isKm) "កាសែត" else "Tape"
              PlayerSkin.SwissEditorial -> if (isKm) "Swiss" else "Swiss"
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) accentColor else cardColor,
              border = BorderStroke(1.dp, if (selected) accentColor else borderColor),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onSelectSkin(entry)
                }
                .testTag("studio_sheet_skin_${entry.id}")
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)) {
                Text(
                  text = shortLabel,
                  fontFamily = if (containsKhmerText(shortLabel)) StudioFonts.KantumruyPro else sectionFont,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.sp,
                  color = if (selected) selectedInk else inkColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }

        // Noir Accent Swatches (only when Noir Poster is active)
        if (skin == PlayerSkin.NoirPoster) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            NoirAccent.entries.forEach { accentOpt ->
              val active = accentOpt == noirAccent
              Surface(
                shape = CircleShape,
                color = if (active) accentOpt.color.copy(alpha = 0.22f) else cardColor,
                border = BorderStroke(1.2.dp, if (active) accentOpt.color else borderColor),
                modifier = Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 42.dp)
                  .clip(CircleShape)
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    callbacks.onSelectNoirAccent(accentOpt)
                  }
                  .testTag("studio_menu_noir_accent_${accentOpt.name.lowercase()}")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.Center,
                  modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(10.dp)
                      .clip(CircleShape)
                      .background(accentOpt.color)
                  )
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = borderColor)

      // 2. Playback Speed: Direct 1-tap Pills
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.studio_menu_speed),
            fontFamily = sectionFont,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (isKm) 0.sp else 0.2.sp,
            color = inkColor
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { speed ->
            val selected = abs(playbackSpeed - speed) < 0.06f
            val label = if (speed == 1.0f) "1.0x" else "${speed}x"
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) accentColor else cardColor,
              border = BorderStroke(1.dp, if (selected) accentColor else borderColor),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  callbacks.onSetPlaybackSpeed(speed)
                }
                .testTag("studio_sheet_speed_$label")
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 12.dp)) {
                Text(
                  text = label,
                  fontFamily = StudioFonts.SpaceMono,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (selected) selectedInk else inkColor
                )
              }
            }
          }
        }
      }

      // 3. Sleep Timer: Direct 1-tap Chips
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.studio_menu_sleep),
            fontFamily = sectionFont,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (isKm) 0.sp else 0.2.sp,
            color = inkColor
          )
        }
        val sleepOptions = listOf(
          0 to stringResource(id = R.string.studio_sleep_off),
          15 to "15m",
          30 to "30m",
          -1 to stringResource(id = R.string.studio_sleep_end_of_track)
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          sleepOptions.forEach { (mins, label) ->
            val selected = when (mins) {
              -1 -> sleepEndOfTrack
              0 -> !sleepEndOfTrack && sleepMinutes == 0
              else -> !sleepEndOfTrack && sleepMinutes == mins
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = if (selected) accentColor else cardColor,
              border = BorderStroke(1.dp, if (selected) accentColor else borderColor),
              modifier = Modifier
                .weight(if (mins == -1) 1.3f else 0.9f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  when (mins) {
                    0 -> callbacks.onCancelSleep()
                    -1 -> callbacks.onSetSleepEndOfTrack()
                    else -> callbacks.onSetSleepMinutes(mins)
                  }
                }
                .testTag("studio_sheet_sleep_$mins")
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)) {
                Text(
                  text = label,
                  fontFamily = if (containsKhmerText(label)) StudioFonts.KantumruyPro else sectionFont,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.sp,
                  color = if (selected) selectedInk else inkColor,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }

      // 4. Language Toggle: EN / ខ្មែរ
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Language,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.studio_menu_language),
            fontFamily = sectionFont,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = if (isKm) 0.sp else 0.2.sp,
            color = inkColor
          )
        }
        Surface(
          shape = CircleShape,
          color = cardColor,
          border = BorderStroke(1.dp, borderColor)
        ) {
          Row(modifier = Modifier.padding(3.dp)) {
            listOf("en" to "English", "km" to "ខ្មែរ").forEach { (code, title) ->
              val selected = language.equals(code, ignoreCase = true)
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .defaultMinSize(minHeight = 40.dp)
                  .clip(CircleShape)
                  .background(if (selected) accentColor else Color.Transparent)
                  .clickable {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    callbacks.onSetLanguage(code)
                  }
                  .padding(horizontal = 14.dp, vertical = 8.dp)
                  .testTag("studio_sheet_lang_$code")
              ) {
                Text(
                  text = title,
                  fontFamily = if (code == "km") StudioFonts.KantumruyPro else StudioFonts.Manrope,
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = 0.sp,
                  color = if (selected) selectedInk else inkColor.copy(alpha = 0.78f)
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Shared Bottom Actions Row: Queue, Equalizer, Details.
 */
@Composable
fun StudioBottomActionsBar(
  inkColor: Color,
  language: String,
  reducedMotion: Boolean,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier
) {
  val isKm = language.equals("km", ignoreCase = true)
  val font = if (isKm) StudioFonts.KantumruyPro else StudioFonts.SpaceMono

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 20.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    val actions = listOf(
      Triple(Icons.AutoMirrored.Rounded.QueueMusic, R.string.studio_action_queue, "studio_action_queue") to callbacks.onOpenQueue,
      Triple(Icons.Rounded.GraphicEq, R.string.studio_action_eq, "studio_action_eq") to callbacks.onOpenEqualizer,
      Triple(Icons.Rounded.Info, R.string.studio_action_details, "studio_action_details") to callbacks.onOpenDetails
    )

    actions.forEach { (meta, onClick) ->
      val (icon, labelRes, tag) = meta
      val label = stringResource(id = labelRes)
      StudioPressable(
        onClick = onClick,
        contentDescription = label,
        testTag = tag,
        reducedMotion = reducedMotion,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.padding(horizontal = 4.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = inkColor.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = label,
            fontFamily = if (containsKhmerText(label)) StudioFonts.KantumruyPro else font,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = if (containsKhmerText(label)) 0.sp else 0.2.sp,
            color = inkColor.copy(alpha = 0.88f)
          )
        }
      }
    }
  }
}

/**
 * Animated small skin-name toast shown when cycling between the 4 skins.
 */
@Composable
fun StudioSkinToast(
  visible: Boolean,
  skinName: String,
  accentColor: Color,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier
) {
  AnimatedVisibility(
    visible = visible,
    enter = if (reducedMotion) fadeIn(tween(80)) else fadeIn(tween(180)) + slideInVertically { -it / 2 },
    exit = if (reducedMotion) fadeOut(tween(80)) else fadeOut(tween(200)) + slideOutVertically { -it / 2 },
    modifier = modifier
  ) {
    Surface(
      shape = CircleShape,
      color = Color(0xE6111319),
      border = BorderStroke(1.dp, accentColor.copy(alpha = 0.75f)),
      shadowElevation = 6.dp
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(accentColor)
        )
        Text(
          text = skinName,
          fontFamily = if (containsKhmerText(skinName)) StudioFonts.KantumruyPro else StudioFonts.SpaceMono,
          fontSize = 12.sp,
          fontWeight = FontWeight.Bold,
          letterSpacing = if (containsKhmerText(skinName)) 0.sp else 0.4.sp,
          color = Color.White
        )
      }
    }
  }
}
