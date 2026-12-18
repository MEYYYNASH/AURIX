package com.example.ui.screens.studio

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.screens.resolveArtworkModel
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val RetroCreamBg = Color(0xFFF3ECE0)
private val RetroInk = Color(0xFF1F1C18)
private val RetroOrange = Color(0xFFD9481F)
private val LcdScreenBg = Color(0xFF132619)
private val LcdGreen = Color(0xFF86EFAC)

/**
 * SKIN 3: CASSETTE (warm retro deck on cream scanline paper, Canvas cassette with shrinking/growing
 * spinning tape reels & handwritten Permanent Marker label, green VT323 LCD + analog VU meter needle,
 * radio TickDial scrubber, latched mechanical keys, and LED toggles).
 */
@Composable
fun CassetteSkin(
  state: PlayerUiState,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier
) {
  val isReduced = state.reducedMotion
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(state.positionMs)
  val beatProvider = rememberStudioBeatProvider(state.beatEnergy)
  val dur = state.effectiveDurationMs.coerceAtLeast(1L)

  val infinite = if (isReduced || !state.isPlaying) null else rememberInfiniteTransition(label = "cassette_spin")
  val reelAngleState = infinite?.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
    label = "reel_angle"
  ) ?: remember { mutableStateOf(0f) }

  var doubleTapHeartVisible by remember { mutableStateOf(false) }
  LaunchedEffect(doubleTapHeartVisible) {
    if (doubleTapHeartVisible) {
      delay(650L)
      doubleTapHeartVisible = false
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(RetroCreamBg)
  ) {
    // Faint warm scanlines drawn once in isolated static Canvas
    CassetteScanlinesBackdrop()

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      StudioSharedHeader(
        activeTab = state.activeTab,
        skin = state.skin,
        language = state.language,
        playbackSpeed = state.playbackSpeed,
        sleepMinutes = state.sleepMinutes,
        sleepEndOfTrack = state.sleepEndOfTrack,
        noirAccent = state.noirAccent,
        isLightSurface = true,
        accentColor = RetroOrange,
        reducedMotion = isReduced,
        callbacks = callbacks,
        pillContainerColor = RetroInk.copy(alpha = 0.08f),
        pillBorderColor = RetroInk.copy(alpha = 0.22f),
        contentTint = RetroInk
      )

      AnimatedContent(
        targetState = state.activeTab,
        transitionSpec = {
          if (isReduced) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
          else fadeIn(tween(220)) togetherWith fadeOut(tween(180))
        },
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        label = "cassette_tab"
      ) { tab ->
        if (tab == PlayerTab.LYRICS) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(16.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(LcdScreenBg)
              .border(2.dp, RetroInk, RoundedCornerShape(16.dp))
          ) {
            LyricsList(
              lyrics = state.lyrics,
              plainLyrics = state.plainLyrics,
              positionMs = state.positionMs,
              lyricOffsetMs = state.lyricOffsetMs,
              language = state.language,
              accentColor = LcdGreen,
              inactiveTextColor = LcdGreen.copy(alpha = 0.42f),
              activeTextColor = LcdGreen,
              latinFont = StudioFonts.Vt323,
              visualMode = StudioLyricsVisualMode.CASSETTE_LCD,
              reducedMotion = isReduced,
              onLineClick = callbacks.onSeekTo,
              onSearchLyrics = callbacks.onSearchLyrics
            )
          }
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.SpaceEvenly,
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            // Large Canvas-Drawn Cassette Deck Shell + Cover Label + Dynamic Spool Window
            CassetteTapeBody(
              songTitle = state.song.title,
              songArtist = state.song.artist,
              artworkUrl = state.song.artworkUrl,
              source = state.song.source,
              progressProvider = { (posProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f) },
              reelRotationProvider = { reelAngleState.value },
              doubleTapHeartVisible = doubleTapHeartVisible,
              onDoubleTapCover = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                doubleTapHeartVisible = true
                callbacks.onToggleFavorite()
              }
            )

            // Green LCD Counter (VT323) + Analog VU Meter
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // LCD Display + Current Lyric Line
              Column(
                modifier = Modifier
                  .weight(1.45f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(10.dp))
                  .background(LcdScreenBg)
                  .border(1.8.dp, RetroInk, RoundedCornerShape(10.dp))
                  .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  StudioElapsedText(
                    fallbackPositionMs = state.positionMs,
                    suffixTotalMs = state.effectiveDurationMs,
                    style = androidx.compose.ui.text.TextStyle(
                      fontFamily = StudioFonts.Vt323,
                      fontSize = 23.sp,
                      color = LcdGreen
                    )
                  )
                  Text(
                    text = if (state.isPlaying) "PLAY" else "HOLD",
                    fontFamily = StudioFonts.Vt323,
                    fontSize = 15.sp,
                    color = LcdGreen.copy(alpha = 0.78f)
                  )
                }

                val emptyTapeMsg = if (state.language.equals("km", true)) {
                  "♪ កំពុងចាក់កាសែត..."
                } else {
                  "♪ TAPE DECK READY..."
                }
                StudioLiveLyricLine(
                  lyrics = state.lyrics,
                  fallbackPositionMs = state.positionMs,
                  lyricOffsetMs = state.lyricOffsetMs,
                  emptyFallback = emptyTapeMsg,
                  latinFont = StudioFonts.Vt323,
                  fontWeight = FontWeight.Normal,
                  fontSize = if (state.language.equals("km", true)) 13.5.sp else 17.sp,
                  lineHeight = if (state.language.equals("km", true)) 20.sp else 18.sp,
                  color = LcdGreen.copy(alpha = 0.92f),
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { callbacks.onSelectTab(PlayerTab.LYRICS) }
                )
              }

              // Analog VU Meter Needle (draw-phase only)
              AnalogVuMeter(
                isPlaying = state.isPlaying,
                reducedMotion = isReduced,
                beatProvider = beatProvider,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              )
            }

            // Radio-Style Horizontal TickDial Seek Control
            TickDial(
              positionMs = state.positionMs,
              durationMs = state.effectiveDurationMs,
              reducedMotion = isReduced,
              onSeekTo = callbacks.onSeekTo
            )

            // Shuffle / Repeat LED Toggles + 4 Latched Mechanical Transport Keys (REW, PLAY, PAUSE, FF)
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                  CassetteLedToggle(
                    label = "SHUF",
                    active = state.shuffleEnabled,
                    ledColor = RetroOrange,
                    contentDescription = stringResource(id = R.string.studio_cd_shuffle),
                    testTag = "cassette_shuffle_led",
                    reducedMotion = isReduced,
                    onClick = callbacks.onToggleShuffle
                  )
                  CassetteLedToggle(
                    label = "RPT",
                    active = state.repeatEnabled,
                    ledColor = Color(0xFF16A34A),
                    contentDescription = stringResource(id = R.string.studio_cd_repeat),
                    testTag = "cassette_repeat_led",
                    reducedMotion = isReduced,
                    onClick = callbacks.onToggleRepeat
                  )
                }

                StudioPressable(
                  onClick = callbacks.onToggleFavorite,
                  contentDescription = stringResource(id = R.string.cd_favorite),
                  testTag = "cassette_favorite_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = if (state.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (state.isFavorite) RetroOrange else RetroInk.copy(alpha = 0.72f),
                    modifier = Modifier.size(22.dp)
                  )
                }
              }

              // 4 Chunky Mechanical Keys: REW | PLAY | PAUSE | FF
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                CassetteMechanicalKey(
                  label = "REW",
                  icon = Icons.Rounded.FastRewind,
                  latched = false,
                  accent = RetroInk,
                  contentDescription = stringResource(id = R.string.studio_cd_rewind),
                  testTag = "cassette_key_rew",
                  reducedMotion = isReduced,
                  onClick = callbacks.onRewind10,
                  modifier = Modifier.weight(1f)
                )
                CassetteMechanicalKey(
                  label = "PLAY",
                  icon = Icons.Rounded.PlayArrow,
                  latched = state.isPlaying,
                  accent = RetroOrange,
                  contentDescription = stringResource(id = R.string.cd_play),
                  testTag = "cassette_key_play",
                  reducedMotion = isReduced,
                  onClick = { if (!state.isPlaying) callbacks.onTogglePlayPause() else callbacks.onNext() },
                  modifier = Modifier.weight(1f)
                )
                CassetteMechanicalKey(
                  label = "PAUSE",
                  icon = Icons.Rounded.Pause,
                  latched = !state.isPlaying,
                  accent = RetroInk,
                  contentDescription = stringResource(id = R.string.cd_pause),
                  testTag = "cassette_key_pause",
                  reducedMotion = isReduced,
                  onClick = { if (state.isPlaying) callbacks.onTogglePlayPause() },
                  modifier = Modifier.weight(1f)
                )
                CassetteMechanicalKey(
                  label = "FF",
                  icon = Icons.Rounded.FastForward,
                  latched = false,
                  accent = RetroInk,
                  contentDescription = stringResource(id = R.string.studio_cd_fast_forward),
                  testTag = "cassette_key_ff",
                  reducedMotion = isReduced,
                  onClick = callbacks.onFastForward10,
                  modifier = Modifier.weight(1f)
                )
              }
            }
          }
        }
      }

      StudioBottomActionsBar(
        inkColor = RetroInk,
        language = state.language,
        reducedMotion = isReduced,
        callbacks = callbacks
      )
    }
  }
}

@Composable
private fun CassetteScanlinesBackdrop() {
  Canvas(modifier = Modifier.fillMaxSize()) {
    val step = 5.dp.toPx()
    var y = 0f
    while (y < size.height) {
      drawLine(
        color = RetroInk.copy(alpha = 0.035f),
        start = Offset(0f, y),
        end = Offset(size.width, y),
        strokeWidth = 1.dp.toPx()
      )
      y += step
    }
  }
}

@Composable
private fun CassetteTapeBody(
  songTitle: String,
  songArtist: String,
  artworkUrl: String,
  source: String,
  progressProvider: () -> Float,
  reelRotationProvider: () -> Float,
  doubleTapHeartVisible: Boolean,
  onDoubleTapCover: () -> Unit
) {
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aspectRatio(1.62f)
      .pointerInput(songTitle) {
        detectTapGestures(onDoubleTap = { onDoubleTapCover() })
      }
      .testTag("cassette_canvas_shell")
  ) {
    // Full Canvas Shell + Window + Dynamic Tape Spools & Spinning Reels (draw-phase only)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val progress = progressProvider()
      val reelRotationDeg = reelRotationProvider()
      val shellW = size.width
      val shellH = size.height
      val corner = 16.dp.toPx()

      // Outer shadow
      drawRoundRect(
        color = RetroInk.copy(alpha = 0.24f),
        topLeft = Offset(3.dp.toPx(), 6.dp.toPx()),
        size = Size(shellW, shellH),
        cornerRadius = CornerRadius(corner, corner)
      )
      // Molded dark shell
      drawRoundRect(
        color = Color(0xFF211E1B),
        topLeft = Offset.Zero,
        size = Size(shellW, shellH),
        cornerRadius = CornerRadius(corner, corner)
      )
      drawRoundRect(
        color = Color(0xFF3A342E),
        topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
        size = Size(shellW - 4.dp.toPx(), shellH - 4.dp.toPx()),
        cornerRadius = CornerRadius(corner - 2.dp.toPx(), corner - 2.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx())
      )

      // 4 Corner screws
      val screwInset = 12.dp.toPx()
      val screwPts = listOf(
        Offset(screwInset, screwInset),
        Offset(shellW - screwInset, screwInset),
        Offset(screwInset, shellH - screwInset),
        Offset(shellW - screwInset, shellH - screwInset)
      )
      screwPts.forEach { pt ->
        drawCircle(color = Color(0xFF554F47), radius = 4.dp.toPx(), center = pt)
        drawLine(
          color = Color(0xFF181614),
          start = Offset(pt.x - 2.5.dp.toPx(), pt.y - 2.5.dp.toPx()),
          end = Offset(pt.x + 2.5.dp.toPx(), pt.y + 2.5.dp.toPx()),
          strokeWidth = 1.2.dp.toPx()
        )
      }

      // Paper label area
      val labelLeft = shellW * 0.08f
      val labelTop = shellH * 0.11f
      val labelW = shellW * 0.84f
      val labelH = shellH * 0.67f
      drawRoundRect(
        color = Color(0xFFF6EFE2),
        topLeft = Offset(labelLeft, labelTop),
        size = Size(labelW, labelH),
        cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx())
      )
      // Retro terracotta stripe on bottom of label
      drawRect(
        color = RetroOrange,
        topLeft = Offset(labelLeft, labelTop + labelH - 8.dp.toPx()),
        size = Size(labelW, 8.dp.toPx())
      )

      // Center tape window cutout
      val winW = labelW * 0.72f
      val winH = labelH * 0.44f
      val winLeft = labelLeft + (labelW - winW) * 0.5f
      val winTop = labelTop + labelH * 0.44f
      drawRoundRect(
        color = Color(0xFF181614),
        topLeft = Offset(winLeft, winTop),
        size = Size(winW, winH),
        cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
      )

      // Left reel (shrinks with progress) & Right reel (grows with progress)
      val leftCenter = Offset(winLeft + winW * 0.25f, winTop + winH * 0.5f)
      val rightCenter = Offset(winLeft + winW * 0.75f, winTop + winH * 0.5f)
      val maxTapeR = winH * 0.44f
      val minTapeR = winH * 0.22f
      val leftTapeR = maxTapeR - (maxTapeR - minTapeR) * progress.coerceIn(0f, 1f)
      val rightTapeR = minTapeR + (maxTapeR - minTapeR) * progress.coerceIn(0f, 1f)

      // Magnetic tape spools
      drawCircle(color = Color(0xFF2D231C), radius = leftTapeR, center = leftCenter)
      drawCircle(color = Color(0xFF2D231C), radius = rightTapeR, center = rightCenter)

      val hubR = winH * 0.19f
      listOf(leftCenter, rightCenter).forEach { center ->
        drawCircle(color = Color(0xFFE7DEC9), radius = hubR, center = center)
        drawCircle(color = Color(0xFF181614), radius = hubR * 0.42f, center = center)
        rotate(degrees = reelRotationDeg, pivot = center) {
          for (tooth in 0 until 6) {
            val angle = tooth * 60.0 * PI / 180.0
            val sx = center.x + (hubR * 0.45f) * cos(angle).toFloat()
            val sy = center.y + (hubR * 0.45f) * sin(angle).toFloat()
            val ex = center.x + (hubR * 0.90f) * cos(angle).toFloat()
            val ey = center.y + (hubR * 0.90f) * sin(angle).toFloat()
            drawLine(
              color = Color(0xFF181614),
              start = Offset(sx, sy),
              end = Offset(ex, ey),
              strokeWidth = 2.dp.toPx()
            )
          }
        }
      }

      // Bottom cassette bridge trapezoid
      val trapPath = Path().apply {
        moveTo(shellW * 0.22f, shellH)
        lineTo(shellW * 0.27f, shellH * 0.82f)
        lineTo(shellW * 0.73f, shellH * 0.82f)
        lineTo(shellW * 0.78f, shellH)
        close()
      }
      drawPath(trapPath, color = Color(0xFF161412))
    }

    // Paper label header: small Cover Photo + Handwritten Permanent Marker Title & Artist
    Row(
      modifier = Modifier
        .fillMaxWidth(0.80f)
        .align(Alignment.TopCenter)
        .padding(top = 26.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      val model = resolveArtworkModel(artworkUrl, source) ?: R.mipmap.ic_launcher_round
      AsyncImage(
        model = model,
        contentDescription = stringResource(id = R.string.studio_double_tap_fav_cd),
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .size(44.dp)
          .clip(RoundedCornerShape(6.dp))
          .border(1.5.dp, RetroInk, RoundedCornerShape(6.dp))
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = rememberMixedStudioText(
            songTitle.ifBlank { "SIDE A - TRACK 01" },
            StudioFonts.PermanentMarker,
            FontWeight.Normal
          ),
          fontSize = if (containsKhmerText(songTitle)) 15.sp else 17.sp,
          lineHeight = 22.sp,
          color = RetroInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = rememberMixedStudioText(
            songArtist.ifBlank { "AURIX ARCHIVE" },
            StudioFonts.PermanentMarker,
            FontWeight.Normal
          ),
          fontSize = if (containsKhmerText(songArtist)) 12.sp else 12.5.sp,
          lineHeight = 18.sp,
          color = RetroInk.copy(alpha = 0.72f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (doubleTapHeartVisible) {
      Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = null,
        tint = RetroOrange,
        modifier = Modifier
          .align(Alignment.Center)
          .size(56.dp)
      )
    }
  }
}

@Composable
private fun AnalogVuMeter(
  isPlaying: Boolean,
  reducedMotion: Boolean,
  beatProvider: () -> Float,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(Color(0xFFFAF2DC))
      .border(1.8.dp, RetroInk, RoundedCornerShape(10.dp))
      .padding(6.dp)
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val level = if (isPlaying && !reducedMotion) beatProvider().coerceIn(0.05f, 1f) else 0.05f
      val pivot = Offset(size.width * 0.5f, size.height * 0.92f)
      val arcRadius = size.height * 0.78f
      // Normal arc + Red peak zone
      drawArc(
        color = RetroInk.copy(alpha = 0.75f),
        startAngle = 215f,
        sweepAngle = 78f,
        useCenter = false,
        topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
      )
      drawArc(
        color = RetroOrange,
        startAngle = 293f,
        sweepAngle = 32f,
        useCenter = false,
        topLeft = Offset(pivot.x - arcRadius, pivot.y - arcRadius),
        size = Size(arcRadius * 2f, arcRadius * 2f),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
      )

      // Swinging needle (-48 deg to +48 deg from vertical up)
      val sweepDeg = -48f + (level.coerceIn(0f, 1f) * 96f)
      val rad = (sweepDeg - 90f) * (PI / 180f).toFloat()
      val tip = Offset(
        pivot.x + arcRadius * 0.94f * cos(rad),
        pivot.y + arcRadius * 0.94f * sin(rad)
      )
      drawLine(
        color = Color(0xFFB91C1C),
        start = pivot,
        end = tip,
        strokeWidth = 2.2.dp.toPx(),
        cap = StrokeCap.Round
      )
      drawCircle(color = RetroInk, radius = 4.dp.toPx(), center = pivot)
    }
    Text(
      text = "VU dB",
      fontFamily = StudioFonts.SpaceMono,
      fontSize = 8.5.sp,
      fontWeight = FontWeight.Bold,
      color = RetroInk.copy(alpha = 0.72f),
      modifier = Modifier.align(Alignment.TopStart)
    )
  }
}

@Composable
private fun CassetteLedToggle(
  label: String,
  active: Boolean,
  ledColor: Color,
  contentDescription: String,
  testTag: String,
  reducedMotion: Boolean,
  onClick: () -> Unit
) {
  StudioPressable(
    onClick = onClick,
    contentDescription = contentDescription,
    testTag = testTag,
    reducedMotion = reducedMotion,
    shape = RoundedCornerShape(8.dp)
  ) {
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = Color(0xFFE7DEC9),
      border = BorderStroke(1.2.dp, RetroInk)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (active) ledColor else Color(0xFF8C8476))
            .border(1.dp, RetroInk, CircleShape)
        )
        Text(
          text = label,
          fontFamily = StudioFonts.SpaceMono,
          fontSize = 11.sp,
          fontWeight = FontWeight.Bold,
          color = RetroInk
        )
      }
    }
  }
}

@Composable
private fun CassetteMechanicalKey(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  latched: Boolean,
  accent: Color,
  contentDescription: String,
  testTag: String,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val depressed = latched || pressed

  val offsetY by animateDpAsState(
    targetValue = if (depressed) 4.dp else 0.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
    label = "mech_key_$testTag"
  )
  val pressScale by animateFloatAsState(
    targetValue = if (pressed) 0.88f else 1f,
    animationSpec = if (reducedMotion) snap() else tween(90),
    label = "mech_key_scale_$testTag"
  )

  Box(
    modifier = modifier
      .height(58.dp)
      .minimumInteractiveComponentSize()
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .semantics { this.contentDescription = contentDescription }
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        role = Role.Button
      ) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
      .testTag(testTag)
  ) {
    // Bottom housing well
    Box(
      modifier = Modifier
        .fillMaxSize()
        .padding(top = 5.dp)
        .clip(RoundedCornerShape(8.dp))
        .background(RetroInk)
    )
    // Tactile top key cap
    Surface(
      shape = RoundedCornerShape(8.dp),
      color = if (latched) Color(0xFFDCD2BF) else Color(0xFFF6EFE2),
      border = BorderStroke(1.5.dp, RetroInk),
      modifier = Modifier
        .fillMaxWidth()
        .height(52.dp)
        .offset(y = offsetY)
    ) {
      Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (latched) accent else RetroInk,
          modifier = Modifier.size(20.dp)
        )
        Text(
          text = label,
          fontFamily = StudioFonts.SpaceMono,
          fontSize = 9.5.sp,
          fontWeight = FontWeight.Bold,
          color = if (latched) accent else RetroInk
        )
      }
    }
  }
}

@Preview(name = "Cassette Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun CassetteLightPreview() {
  MaterialTheme {
    CassetteSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.Cassette),
      callbacks = PlayerCallbacks()
    )
  }
}

@Preview(name = "Cassette Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun CassetteDarkPreview() {
  MaterialTheme {
    CassetteSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.Cassette, language = "km"),
      callbacks = PlayerCallbacks()
    )
  }
}
