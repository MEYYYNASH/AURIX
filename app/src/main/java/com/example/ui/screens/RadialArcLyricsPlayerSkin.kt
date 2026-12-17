package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.theme.HeartRed
import com.example.ui.theme.KhmerLyricsFont
import com.example.ui.theme.rememberKhmerLyricsText
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

private val WordTokenRegex = Regex("(\\S+\\s*|\\s+)")

/**
 * 7. RADIAL ARC LYRICS PLAYER SKIN ("LYRIC")
 * Editorial showcase inspired by full-bleed cover gradient melts, an interactive scrubbable
 * curved radial tick-mark dial with beat pulse, word-by-word glowing synced lyrics with
 * inline Khmer subtitles, bottom-left track identity, and minimalist edge controls.
 */
@Composable
fun RadialArcLyricsPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  dynamicBg: Boolean = true,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val backdropTop by animateColorAsState(
    targetValue = if (dynamicBg) lerp(c1, Color(0xFF1A1E28), 0.48f) else Color(0xFF1C212E),
    animationSpec = if (reducedMotion) snap() else tween(420),
    label = "radial_backdrop_top"
  )
  val backdropBottom by animateColorAsState(
    targetValue = if (dynamicBg) lerp(c2, Color(0xFF0E121B), 0.58f) else Color(0xFF10131C),
    animationSpec = if (reducedMotion) snap() else tween(420),
    label = "radial_backdrop_bottom"
  )
  val glowAccent = remember(c1, c2, dynamicBg) {
    if (dynamicBg) lerp(c1, Color.White, 0.34f) else Color(0xFF38BDF8)
  }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val playbackFraction = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFraction by remember { mutableFloatStateOf(playbackFraction) }
  val displayedFraction = if (isScrubbing) scrubFraction else playbackFraction
  val displayedPositionMs = if (isScrubbing) {
    (scrubFraction * safeDuration).roundToLong()
  } else {
    currentPositionMs
  }

  val backdropMid = remember(backdropTop, backdropBottom) {
    lerp(backdropTop, backdropBottom, 0.52f)
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          0.0f to backdropTop,
          0.55f to backdropMid,
          1.0f to backdropBottom
        )
      )
      .testTag("np_skin_radial_root")
  ) {
    val coverHeight = (maxHeight * 0.43f).coerceIn(236.dp, 370.dp)

    Column(modifier = Modifier.fillMaxSize()) {
      // 1. Edge-to-Edge Top Album Art dissolving cleanly into the continuous backdrop + Overlaid Curved Dial
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(coverHeight)
      ) {
        AsyncImage(
          model = song.artworkUrl,
          contentDescription = song.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                brush = Brush.verticalGradient(
                  0.0f to Color.Black,
                  0.38f to Color.Black,
                  0.66f to Color.Black.copy(alpha = 0.56f),
                  0.84f to Color.Black.copy(alpha = 0.16f),
                  0.95f to Color.Black.copy(alpha = 0.02f),
                  1.0f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
              )
            }
        )

        // Top-only subtle scrim for crystal header button legibility
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(112.dp)
            .align(Alignment.TopCenter)
            .background(
              Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.38f),
                1.0f to Color.Transparent
              )
            )
        )

        // Floating Crystal Glass Top Header Actions
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(42.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.90f,
                onClick = onClose
              )
              .testTag("np_radial_close")
          ) {
            Icon(
              imageVector = Icons.Rounded.KeyboardArrowDown,
              contentDescription = stringResource(id = R.string.cd_close_player),
              tint = Color.White,
              modifier = Modifier.size(22.dp)
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            val khmerEnabled = khmerTranslationState.enabled
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = true,
                  tone = if (khmerEnabled) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                  tintColor = Color(0xFF22D3EE),
                  pressedScale = 0.92f,
                  onClick = onToggleKhmerTranslation
                )
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("np_radial_khmer_toggle")
            ) {
              if (khmerTranslationState.isLoading) {
                CircularProgressIndicator(
                  modifier = Modifier.size(12.dp),
                  strokeWidth = 1.8.dp,
                  color = Color(0xFF67E8F9)
                )
              } else {
                Text(
                  text = "ខ្មែរ",
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                  ),
                  color = if (khmerEnabled) Color(0xFF67E8F9) else Color.White
                )
              }
            }

            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(42.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = true,
                  tone = AurixCrystalTone.NEUTRAL,
                  pressedScale = 0.90f,
                  onClick = onOpenSkinPicker
                )
                .testTag("np_radial_skin_picker")
            ) {
              Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = stringResource(id = R.string.cd_choose_player_skin),
                tint = Color.White,
                modifier = Modifier.size(19.dp)
              )
            }

            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(42.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = true,
                  tone = AurixCrystalTone.NEUTRAL,
                  pressedScale = 0.90f,
                  onClick = onOpenDetails
                )
                .testTag("np_radial_more")
            ) {
              Icon(
                imageVector = Icons.Rounded.MoreHoriz,
                contentDescription = stringResource(id = R.string.cd_song_details),
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        // 2. Curved Radial Tick-Mark Scrubber Dial overlaid seamlessly across the lower cover melt
        RadialArcTickScrubber(
          progress = displayedFraction,
          isPlaying = isPlaying,
          isScrubbing = isScrubbing,
          reducedMotion = reducedMotion,
          accentGlow = glowAccent,
          displayedTimeLabel = "${formatSkinTimeMs(displayedPositionMs)} / ${formatSkinTimeMs(safeDuration)}",
          onScrubStart = { frac ->
            isScrubbing = true
            scrubFraction = frac
          },
          onScrubMove = { frac ->
            scrubFraction = frac
          },
          onScrubCommit = { frac ->
            isScrubbing = false
            onSeek((frac * safeDuration).roundToLong())
          },
          modifier = Modifier
            .fillMaxWidth()
            .align(Alignment.BottomCenter)
            .padding(bottom = 2.dp)
        )
      }

      // 3. Center Word-by-Word Glowing Synced Lyrics + Khmer Subtitle Stage + Right Vertical Action Rail
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        RadialWordSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          glowColor = glowAccent,
          reducedMotion = reducedMotion,
          khmerTranslationState = khmerTranslationState,
          khmerLyricsFont = khmerLyricsFont,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                brush = Brush.verticalGradient(
                  0.0f to Color.Transparent,
                  0.07f to Color.Black,
                  0.88f to Color.Black,
                  1.0f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
              )
            }
        )

        // Minimalist Right-Edge Vertical Translucent Action Rail (Favorite, Queue, EQ)
        Column(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 12.dp, bottom = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = if (song.isFavorite) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                tintColor = HeartRed,
                pressedScale = 0.88f,
                onClick = onFavorite
              )
              .testTag("np_radial_favorite")
          ) {
            Icon(
              imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = stringResource(id = R.string.cd_favorite),
              tint = if (song.isFavorite) HeartRed else Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(18.dp)
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.90f,
                onClick = onOpenQueue
              )
              .testTag("np_radial_queue")
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
              contentDescription = stringResource(id = R.string.up_next),
              tint = Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(18.dp)
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.90f,
                onClick = onOpenEqualizer
              )
              .testTag("np_radial_eq")
          ) {
            Icon(
              imageVector = Icons.Rounded.Equalizer,
              contentDescription = stringResource(id = R.string.equalizer),
              tint = Color.White.copy(alpha = 0.90f),
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }

      // 4. Spacious Bottom-Left Track Metadata + Bottom-Right Compact Prev / Play-Pause / Next
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
          .padding(start = 24.dp, end = 16.dp, top = 8.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 18.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium.copy(
              fontWeight = FontWeight.Medium,
              fontSize = 13.5.sp
            ),
            color = Color.White.copy(alpha = 0.74f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${formatSkinTimeMs(displayedPositionMs)} / ${formatSkinTimeMs(safeDuration)}",
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 1
          )
        }

        // Compact Translucent Crystal Transport Pills (Prev / Play-Pause / Next)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.90f,
                onClick = onPrevious
              )
              .testTag("np_radial_prev")
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(id = R.string.cd_previous_track),
              tint = Color.White,
              modifier = Modifier.size(20.dp)
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(46.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.MILKY_PEARL,
                tintColor = glowAccent,
                pressedScale = 0.90f,
                onClick = onPlayPause
              )
              .testTag("np_radial_play_pause")
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = stringResource(
                id = if (isPlaying) R.string.cd_pause else R.string.cd_play
              ),
              tint = Color(0xFF0F172A),
              modifier = Modifier.size(25.dp)
            )
          }

          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(38.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = true,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.90f,
                onClick = onNext
              )
              .testTag("np_radial_next")
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipNext,
              contentDescription = stringResource(id = R.string.cd_next_track),
              tint = Color.White,
              modifier = Modifier.size(20.dp)
            )
          }
        }
      }
    }
  }
}

/**
 * Curved semi-circular radial tick-mark dial beneath the album cover melt.
 * Supports smooth drag & tap seeking plus subtle beat-reactive tick oscillation while playing.
 */
@Composable
private fun RadialArcTickScrubber(
  progress: Float,
  isPlaying: Boolean,
  isScrubbing: Boolean,
  reducedMotion: Boolean,
  accentGlow: Color,
  displayedTimeLabel: String,
  onScrubStart: (Float) -> Unit,
  onScrubMove: (Float) -> Unit,
  onScrubCommit: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  var lastHapticBucket by remember { mutableIntStateOf(-1) }
  var dragFrac by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

  val beatPulse = if (!isPlaying || reducedMotion) {
    0f
  } else {
    val beatTransition = rememberInfiniteTransition(label = "radial_dial_beat")
    val pulseVal by beatTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 540, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "radial_dial_beat_pulse"
    )
    pulseVal
  }

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(66.dp)
      .pointerInput(Unit) {
        detectTapGestures { offset ->
          val w = (size.width * 0.44f).coerceAtLeast(1f)
          val cx = size.width * 0.5f
          val frac = ((offset.x - (cx - w)) / (2f * w)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onScrubStart(frac)
          onScrubCommit(frac)
        }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            val w = (size.width * 0.44f).coerceAtLeast(1f)
            val cx = size.width * 0.5f
            val frac = ((offset.x - (cx - w)) / (2f * w)).coerceIn(0f, 1f)
            dragFrac = frac
            lastHapticBucket = (frac * 32f).roundToInt()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onScrubStart(frac)
          },
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            val w = (size.width * 0.44f).coerceAtLeast(1f)
            val next = (dragFrac + dragAmount / (2f * w)).coerceIn(0f, 1f)
            dragFrac = next
            val bucket = (next * 32f).roundToInt()
            if (bucket != lastHapticBucket) {
              lastHapticBucket = bucket
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onScrubMove(next)
          },
          onDragEnd = {
            onScrubCommit(dragFrac)
          },
          onDragCancel = {
            onScrubCommit(dragFrac)
          }
        )
      }
      .testTag("np_radial_arc_scrubber"),
    contentAlignment = Alignment.BottomCenter
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (size.width <= 4f || size.height <= 4f) return@Canvas
      val w = size.width * 0.45f
      val h = (size.height * 0.52f).coerceAtLeast(16f)
      val arcR = (w * w + h * h) / (2f * h)
      val thetaMax = asin((w / arcR).coerceIn(-0.99f, 0.99f))
      val peakY = size.height * 0.24f
      val cx = size.width * 0.5f
      val cy = peakY + arcR

      val tickCount = 60
      val clampedProgress = progress.coerceIn(0f, 1f)
      val activeIdx = (clampedProgress * (tickCount - 1)).roundToInt()

      val uniformLen = 9.5.dp.toPx()
      val activeHeadLen = 13.5.dp.toPx()
      val uniformStroke = 1.5.dp.toPx()

      for (i in 0 until tickCount) {
        val t = i.toFloat() / (tickCount - 1).toFloat()
        val theta = -thetaMax + (2f * thetaMax) * t
        val dirX = sin(theta)
        val dirY = -cos(theta)

        val isPassed = i <= activeIdx
        val distFromHead = abs(i - activeIdx)

        val harmonicBeat = if (isPlaying && !reducedMotion && distFromHead <= 6) {
          val falloff = 1f - (distFromHead / 7f)
          val wave = sin((t * 14f + beatPulse * PI.toFloat())).coerceAtLeast(0f)
          falloff * (0.24f * beatPulse + 0.18f * wave) * uniformLen
        } else {
          0f
        }

        val tickLen = if (distFromHead == 0) {
          activeHeadLen + harmonicBeat * 0.45f
        } else {
          uniformLen + harmonicBeat
        }

        val innerR = arcR - tickLen * 0.35f
        val outerR = arcR + tickLen * 0.65f

        val start = Offset(cx + dirX * innerR, cy + dirY * innerR)
        val end = Offset(cx + dirX * outerR, cy + dirY * outerR)

        val tickColor = when {
          distFromHead == 0 -> Color.White
          isPassed -> Color.White.copy(alpha = 0.94f)
          else -> Color.White.copy(alpha = 0.26f)
        }

        if (distFromHead == 0) {
          drawLine(
            color = accentGlow.copy(alpha = if (isScrubbing) 0.72f else 0.42f),
            start = start,
            end = end,
            strokeWidth = 5.dp.toPx(),
            cap = StrokeCap.Round
          )
        }

        drawLine(
          color = tickColor,
          start = start,
          end = end,
          strokeWidth = if (distFromHead == 0) 2.2.dp.toPx() else uniformStroke,
          cap = StrokeCap.Round
        )

        if (distFromHead == 0) {
          drawCircle(
            color = accentGlow.copy(alpha = 0.48f),
            radius = 6.dp.toPx(),
            center = end
          )
          drawCircle(
            color = Color.White,
            radius = 3.5.dp.toPx(),
            center = end
          )
        }
      }
    }

    if (isScrubbing) {
      Box(
        modifier = Modifier
          .padding(bottom = 2.dp)
          .aurixCrystalGlass(
            shape = CircleShape,
            darkTheme = true,
            tone = AurixCrystalTone.TINTED,
            tintColor = accentGlow
          )
          .padding(horizontal = 10.dp, vertical = 3.dp)
      ) {
        Text(
          text = displayedTimeLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White
        )
      }
    }
  }
}

/**
 * Editorial Word-by-Word Glowing Synced Lyrics Stage with Inline Khmer Subtitles.
 */
@Composable
private fun RadialWordSyncedLyricsPane(
  lyricsResult: LyricsResult?,
  currentPositionMs: Long,
  lyricOffsetMs: Long,
  glowColor: Color,
  reducedMotion: Boolean,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  khmerLyricsFont: KhmerLyricsFont,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onRetryKhmerTranslation: () -> Unit,
  modifier: Modifier = Modifier
) {
  val syncedLines: List<LyricLine> = lyricsResult?.synced.orEmpty()
  val plainText = lyricsResult?.plain.orEmpty()
  val noLyricsLocalized = stringResource(id = R.string.no_lyrics_found)
  val effectivePos = (currentPositionMs + lyricOffsetMs).coerceAtLeast(0L)
  val activeIndex = remember(syncedLines, effectivePos) {
    if (syncedLines.isEmpty()) -1
    else syncedLines.indexOfLast { it.timestampMs <= effectivePos + 140L }
  }
  val listState = rememberLazyListState()
  val density = LocalDensity.current.density

  LaunchedEffect(activeIndex) {
    if (activeIndex >= 0 && syncedLines.isNotEmpty()) {
      val target = (activeIndex - 1).coerceAtLeast(0)
      if (reducedMotion) {
        listState.scrollToItem(target)
      } else {
        listState.animateScrollToItem(target)
      }
    }
  }

  fun translatedKhmerFor(index: Int, originalText: String): String? {
    if (!khmerTranslationState.enabled) return null
    val trimmed = originalText.trim()
    return khmerTranslationState.translationsByLineIndex[index]?.takeIf { it.isNotBlank() }
      ?: khmerTranslationState.translationsByOriginalLine[trimmed]?.takeIf { it.isNotBlank() }
  }

  if (lyricsResult == null) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp)
      ) {
        CircularProgressIndicator(
          modifier = Modifier.size(28.dp),
          strokeWidth = 2.5.dp,
          color = glowColor
        )
        Text(
          text = stringResource(id = R.string.finding_lyrics),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          textAlign = TextAlign.Center
        )
      }
    }
    return
  }

  val isMissingLyrics = syncedLines.isEmpty() && (
    plainText.isBlank() ||
      plainText.startsWith("No lyrics found", ignoreCase = true) ||
      plainText == noLyricsLocalized
    )

  if (isMissingLyrics) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Lyrics,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.65f),
          modifier = Modifier.size(34.dp)
        )
        Text(
          text = noLyricsLocalized,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          textAlign = TextAlign.Center
        )
        Surface(
          onClick = onRetryLyrics,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.14f),
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            Text(
              text = stringResource(id = R.string.lyrics_retry_search),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = Color.White
            )
          }
        }
      }
    }
    return
  }

  if (syncedLines.isEmpty()) {
    // Plain lyrics fallback with Khmer subtitle support
    val plainLines = remember(plainText) {
      plainText.lines().map { it.trim() }.filter { it.isNotEmpty() }
    }
    Column(
      modifier = modifier
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 24.dp, vertical = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      plainLines.forEachIndexed { idx, lineText ->
        val khmerSub = translatedKhmerFor(idx, lineText)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = lineText,
            style = MaterialTheme.typography.titleLarge.copy(
              fontSize = 20.sp,
              fontWeight = FontWeight.Bold,
              lineHeight = 28.sp
            ),
            color = Color.White.copy(alpha = 0.92f)
          )
          if (!khmerSub.isNullOrBlank()) {
            val khmerAnnotated = rememberKhmerLyricsText(
              text = khmerSub,
              khmerLyricsFont = khmerLyricsFont,
              baseFontSize = 14.sp,
              isBold = false
            )
            Text(
              text = khmerAnnotated,
              style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                lineHeight = 22.sp
              ),
              color = Color(0xFF9CECFB).copy(alpha = 0.85f)
            )
          }
        }
      }
    }
    return
  }

  LazyColumn(
    state = listState,
    contentPadding = PaddingValues(start = 24.dp, end = 68.dp, top = 18.dp, bottom = 26.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
    modifier = modifier
  ) {
    if (khmerTranslationState.enabled && (khmerTranslationState.translationFailed || khmerTranslationState.allLinesAlreadyKhmer)) {
      item(key = "radial_khmer_notice") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color.White.copy(alpha = 0.12f))
            .then(
              if (khmerTranslationState.translationFailed) {
                Modifier.clickable(onClick = onRetryKhmerTranslation)
              } else {
                Modifier
              }
            )
            .padding(horizontal = 12.dp, vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (khmerTranslationState.translationFailed) {
              stringResource(id = R.string.lyrics_khmer_failed_notice)
            } else {
              stringResource(id = R.string.lyrics_khmer_already_khmer_notice)
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.weight(1f)
          )
          if (khmerTranslationState.translationFailed) {
            Text(
              text = stringResource(id = R.string.try_again),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = Color(0xFF67E8F9)
            )
          }
        }
      }
    }

    itemsIndexed(
      items = syncedLines,
      key = { idx, item -> "radial_lyric_${idx}_${item.timestampMs}" }
    ) { index, line ->
      val isActive = index == activeIndex
      val isPast = activeIndex >= 0 && index < activeIndex
      val nextTs = syncedLines.getOrNull(index + 1)?.timestampMs ?: (line.timestampMs + 3400L)
      val lineDuration = (nextTs - line.timestampMs).coerceIn(650L, 9000L)
      val sweepFraction = if (isActive) {
        ((effectivePos - line.timestampMs).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f)
      } else if (isPast) {
        1f
      } else {
        0f
      }

      val scale by animateFloatAsState(
        targetValue = if (isActive) 1.03f else 1.0f,
        animationSpec = if (reducedMotion) snap() else spring(
          dampingRatio = 0.78f,
          stiffness = Spring.StiffnessMediumLow
        ),
        label = "radial_lyric_scale"
      )
      val shiftY by animateFloatAsState(
        targetValue = when {
          reducedMotion -> 0f
          isActive -> -2f
          index > activeIndex -> 5f
          else -> 0f
        },
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 360f),
        label = "radial_lyric_y"
      )

      val displayedAnnotated = remember(line.text, isActive, sweepFraction, reducedMotion, glowColor) {
        buildWordHighlightAnnotatedString(
          text = line.text,
          isActive = isActive,
          progress = sweepFraction,
          reducedMotion = reducedMotion,
          glowColor = glowColor
        )
      }
      val khmerSub = translatedKhmerFor(index, line.text)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationY = shiftY * density
          }
          .clip(RoundedCornerShape(12.dp))
          .clickable { onLineClick(line.timestampMs) }
          .padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = displayedAnnotated,
          style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = if (isActive) 26.sp else 19.5.sp,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold,
            lineHeight = if (isActive) 34.sp else 27.sp
          ),
          color = if (isActive) Color.White else Color.White.copy(alpha = 0.35f),
          modifier = Modifier.fillMaxWidth()
        )
        if (!khmerSub.isNullOrBlank()) {
          val khmerStyled = rememberKhmerLyricsText(
            text = khmerSub,
            khmerLyricsFont = khmerLyricsFont,
            baseFontSize = if (isActive) 15.sp else 13.sp,
            isBold = isActive
          )
          Text(
            text = khmerStyled,
            style = MaterialTheme.typography.bodyMedium.copy(
              fontSize = if (isActive) 15.sp else 13.sp,
              fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
              lineHeight = if (isActive) 23.sp else 20.sp
            ),
            color = if (isActive) Color(0xFF9CECFB) else Color(0xFF9CECFB).copy(alpha = 0.48f),
            modifier = Modifier.fillMaxWidth()
          )
        }
      }
    }
  }
}

private fun buildWordHighlightAnnotatedString(
  text: String,
  isActive: Boolean,
  progress: Float,
  reducedMotion: Boolean,
  glowColor: Color
) = buildAnnotatedString {
  if (!isActive || reducedMotion || text.isBlank()) {
    append(text)
    return@buildAnnotatedString
  }
  val totalLen = text.length.coerceAtLeast(1).toFloat()
  var cursor = 0
  val shadowActive = Shadow(
    color = glowColor.copy(alpha = 0.65f),
    offset = Offset.Zero,
    blurRadius = 18f
  )

  val tokens = if (text.any { it.isWhitespace() }) {
    WordTokenRegex.findAll(text).map { it.value }.toList()
  } else {
    text.chunked(2)
  }

  for (token in tokens) {
    val startFrac = cursor / totalLen
    val endFrac = ((cursor + token.length) / totalLen).coerceAtLeast(startFrac + 0.01f)
    cursor += token.length

    when {
      progress >= endFrac -> {
        withStyle(
          SpanStyle(
            color = Color.White,
            fontWeight = FontWeight.ExtraBold,
            shadow = shadowActive
          )
        ) {
          append(token)
        }
      }
      progress <= startFrac -> {
        withStyle(
          SpanStyle(
            color = Color.White.copy(alpha = 0.40f),
            fontWeight = FontWeight.Bold
          )
        ) {
          append(token)
        }
      }
      else -> {
        val localT = ((progress - startFrac) / (endFrac - startFrac)).coerceIn(0f, 1f)
        val wordColor = lerp(Color.White.copy(alpha = 0.45f), Color.White, localT)
        withStyle(
          SpanStyle(
            color = wordColor,
            fontWeight = FontWeight.ExtraBold,
            shadow = Shadow(
              color = glowColor.copy(alpha = 0.65f * localT),
              offset = Offset.Zero,
              blurRadius = 18f * localT
            )
          )
        ) {
          append(token)
        }
      }
    }
  }
}

private fun formatSkinTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
