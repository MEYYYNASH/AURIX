package com.example.ui.screens.studio

import android.content.res.Configuration
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.screens.resolveArtworkModel
import kotlinx.coroutines.delay
import kotlin.math.roundToLong

private val AuroraViolet = Color(0xFF7C5CFF)
private val AuroraCyan = Color(0xFF19C3FF)
private val AuroraPink = Color(0xFFFF5FA2)

/**
 * SKIN 2: LIQUID GLASS (dark aurora canvas with 3 slow drifting blurred blobs, RenderEffect-frosted
 * UI capsules on Android 12+, floating squircle art with 6s light sweep, and glowing gradient seeker).
 */
@Composable
fun LiquidGlassSkin(
  state: PlayerUiState,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier
) {
  val isReduced = state.reducedMotion
  val haptic = LocalHapticFeedback.current

  val infinite = if (isReduced) null else rememberInfiniteTransition(label = "liquid_glass_motion")
  val floatOffsetYState = infinite?.animateFloat(
    initialValue = -6f,
    targetValue = 6f,
    animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "cover_float_y"
  ) ?: remember { mutableStateOf(0f) }

  val coverScale by animateFloatAsState(
    targetValue = if (state.isPlaying) 1.0f else 0.92f,
    animationSpec = if (isReduced) snap() else spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
    label = "glass_cover_scale"
  )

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
      .background(Color(0xFF06070C))
  ) {
    // Hardware-accelerated dynamic aurora blobs derived from album artwork colors (0 recompositions per frame)
    LiquidGlassAuroraBackdrop(
      palette = state.paletteColors,
      isPlaying = state.isPlaying,
      isReduced = isReduced
    )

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
        isLightSurface = false,
        accentColor = AuroraCyan,
        reducedMotion = isReduced,
        callbacks = callbacks,
        pillContainerColor = Color.White.copy(alpha = 0.13f),
        pillBorderColor = Color.White.copy(alpha = 0.28f)
      )

      AnimatedContent(
        targetState = state.activeTab,
        transitionSpec = {
          if (isReduced) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
          else fadeIn(tween(240)) togetherWith fadeOut(tween(200))
        },
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        label = "liquid_glass_tab"
      ) { tab ->
        if (tab == PlayerTab.LYRICS) {
          LyricsList(
            lyrics = state.lyrics,
            plainLyrics = state.plainLyrics,
            positionMs = state.positionMs,
            lyricOffsetMs = state.lyricOffsetMs,
            language = state.language,
            accentColor = AuroraCyan,
            inactiveTextColor = Color.White.copy(alpha = 0.50f),
            activeTextColor = Color.White,
            latinFont = StudioFonts.Manrope,
            visualMode = StudioLyricsVisualMode.GLASS_GLOW,
            reducedMotion = isReduced,
            onLineClick = callbacks.onSeekTo,
            onSearchLyrics = callbacks.onSearchLyrics
          )
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceEvenly
          ) {
            // Floating Squircle Art in Frosted Aurora Frame + 6s Light Sweep
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .fillMaxWidth(0.76f)
                .widthIn(max = 310.dp)
                .aspectRatio(1f)
                .graphicsLayer {
                  scaleX = coverScale
                  scaleY = coverScale
                  translationY = if (state.isPlaying && !isReduced) floatOffsetYState.value * density else 0f
                }
                .shadow(28.dp, RoundedCornerShape(36.dp), ambientColor = AuroraViolet, spotColor = AuroraCyan)
                .clip(RoundedCornerShape(36.dp))
                .background(
                  Brush.linearGradient(
                    listOf(
                      AuroraViolet.copy(alpha = 0.28f),
                      AuroraCyan.copy(alpha = 0.22f),
                      AuroraPink.copy(alpha = 0.26f)
                    )
                  )
                )
                .border(
                  width = 1.4.dp,
                  brush = Brush.linearGradient(
                    listOf(Color.White.copy(alpha = 0.55f), AuroraCyan.copy(alpha = 0.40f), AuroraPink.copy(alpha = 0.45f))
                  ),
                  shape = RoundedCornerShape(36.dp)
                )
                .padding(8.dp)
                .pointerInput(state.song.id) {
                  detectTapGestures(
                    onDoubleTap = {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      doubleTapHeartVisible = true
                      callbacks.onToggleFavorite()
                    }
                  )
                }
                .testTag("liquid_glass_cover")
            ) {
              val model = resolveArtworkModel(state.song.artworkUrl, state.song.source)
                ?: R.mipmap.ic_launcher_round
              AsyncImage(
                model = model,
                contentDescription = stringResource(id = R.string.studio_double_tap_fav_cd),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .fillMaxSize()
                  .clip(RoundedCornerShape(29.dp))
              )

              // Periodic 6s diagonal light sweep across cover (stays mounted, zero composition churn)
              if (!isReduced) {
                LiquidGlassSweepOverlay(
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(29.dp))
                )
              }

              if (doubleTapHeartVisible) {
                Icon(
                  imageVector = Icons.Rounded.Favorite,
                  contentDescription = null,
                  tint = AuroraPink,
                  modifier = Modifier.size(64.dp)
                )
              }
            }

            // Title, Artist & Favorite
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = rememberMixedStudioText(state.song.title.ifBlank { "AURIX" }, StudioFonts.Manrope, FontWeight.ExtraBold),
                  fontSize = 21.sp,
                  lineHeight = 29.sp,
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = rememberMixedStudioText(state.song.artist.ifBlank { "AURIX" }, StudioFonts.Manrope, FontWeight.Medium),
                  fontSize = 14.sp,
                  lineHeight = 20.sp,
                  color = Color.White.copy(alpha = 0.72f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              StudioPressable(
                onClick = callbacks.onToggleFavorite,
                contentDescription = stringResource(id = R.string.cd_favorite),
                testTag = "glass_favorite_button",
                reducedMotion = isReduced,
                modifier = Modifier
                  .size(48.dp)
                  .background(Color.White.copy(alpha = 0.12f), CircleShape)
                  .border(1.dp, Color.White.copy(alpha = 0.24f), CircleShape)
              ) {
                Icon(
                  imageVector = if (state.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                  contentDescription = null,
                  tint = if (state.isFavorite) AuroraPink else Color.White,
                  modifier = Modifier.size(21.dp)
                )
              }
            }

            // Frosted Glass Lyric Pill (tap opens synced lyrics — leaf recomposes only on line change)
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = Color.White.copy(alpha = 0.11f),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(999.dp))
                .clickable { callbacks.onSelectTab(PlayerTab.LYRICS) }
                .testTag("glass_lyric_pill")
            ) {
              StudioLiveLyricLine(
                lyrics = state.lyrics,
                fallbackPositionMs = state.positionMs,
                lyricOffsetMs = state.lyricOffsetMs,
                emptyFallback = if (state.language.equals("km", true)) "ចុចដើម្បីមើលទំនុកច្រៀង" else "Tap to view synced lyrics",
                latinFont = StudioFonts.Manrope,
                fontWeight = FontWeight.Medium,
                fontSize = 13.5.sp,
                lineHeight = 21.sp,
                color = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
              )
            }

            // Glowing Gradient Seekbar with Large Growing Glass Knob
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              LiquidGlassSeekBar(
                positionMs = state.positionMs,
                durationMs = state.effectiveDurationMs,
                reducedMotion = isReduced,
                onSeekTo = callbacks.onSeekTo
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                StudioElapsedText(
                  fallbackPositionMs = state.positionMs,
                  style = androidx.compose.ui.text.TextStyle(
                    fontFamily = StudioFonts.Manrope,
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.72f)
                  )
                )
                StudioRemainingText(
                  fallbackPositionMs = state.positionMs,
                  durationMs = state.effectiveDurationMs,
                  style = androidx.compose.ui.text.TextStyle(
                    fontFamily = StudioFonts.Manrope,
                    fontSize = 11.5.sp,
                    color = Color.White.copy(alpha = 0.72f)
                  )
                )
              }
            }

            // Frosted Controls Capsule + Big Glowing White-Blue Play Button
            Surface(
              shape = RoundedCornerShape(34.dp),
              color = Color.White.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("glass_controls_capsule")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                StudioPressable(
                  onClick = callbacks.onToggleShuffle,
                  contentDescription = stringResource(id = R.string.studio_cd_shuffle),
                  testTag = "glass_shuffle_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = null,
                    tint = if (state.shuffleEnabled) AuroraCyan else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.size(21.dp)
                  )
                }

                StudioPressable(
                  onClick = callbacks.onPrevious,
                  contentDescription = stringResource(id = R.string.cd_previous_track),
                  testTag = "glass_prev_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                  )
                }

                // Glowing white-blue play button
                StudioPressable(
                  onClick = callbacks.onTogglePlayPause,
                  contentDescription = stringResource(id = if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                  testTag = "glass_play_button",
                  reducedMotion = isReduced,
                  modifier = Modifier
                    .size(64.dp)
                    .shadow(18.dp, CircleShape, ambientColor = AuroraCyan, spotColor = AuroraCyan)
                    .background(
                      Brush.linearGradient(listOf(Color.White, Color(0xFFBDEFFF))),
                      CircleShape
                    )
                ) {
                  Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF0A1124),
                    modifier = Modifier.size(32.dp)
                  )
                }

                StudioPressable(
                  onClick = callbacks.onNext,
                  contentDescription = stringResource(id = R.string.cd_next_track),
                  testTag = "glass_next_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(30.dp)
                  )
                }

                StudioPressable(
                  onClick = callbacks.onToggleRepeat,
                  contentDescription = stringResource(id = R.string.studio_cd_repeat),
                  testTag = "glass_repeat_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = null,
                    tint = if (state.repeatEnabled) AuroraPink else Color.White.copy(alpha = 0.56f),
                    modifier = Modifier.size(21.dp)
                  )
                }
              }
            }
          }
        }
      }

      StudioBottomActionsBar(
        inkColor = Color.White,
        language = state.language,
        reducedMotion = isReduced,
        callbacks = callbacks
      )
    }
  }
}

@Composable
private fun LiquidGlassAuroraBackdrop(
  palette: ExtractedPaletteColors,
  isPlaying: Boolean,
  isReduced: Boolean
) {
  val colorSpec = remember(isReduced) {
    if (isReduced) snap<Color>() else tween<Color>(durationMillis = 700, easing = FastOutSlowInEasing)
  }
  val c1State = animateColorAsState(targetValue = palette.dominant, animationSpec = colorSpec, label = "lg_c1")
  val c2State = animateColorAsState(targetValue = palette.vibrant, animationSpec = colorSpec, label = "lg_c2")
  val c3State = animateColorAsState(targetValue = palette.muted, animationSpec = colorSpec, label = "lg_c3")
  val baseState = animateColorAsState(targetValue = palette.darkMuted, animationSpec = colorSpec, label = "lg_base")
  val energyState = animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0.65f,
    animationSpec = if (isReduced) snap() else tween(600, easing = FastOutSlowInEasing),
    label = "lg_energy"
  )

  val infinite = if (isReduced) null else rememberInfiniteTransition(label = "liquid_aurora_drift")
  val driftAState = infinite?.animateFloat(
    initialValue = -0.14f,
    targetValue = 0.16f,
    animationSpec = infiniteRepeatable(tween(9800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "blob_a"
  ) ?: remember { mutableStateOf(0f) }
  val driftBState = infinite?.animateFloat(
    initialValue = 0.14f,
    targetValue = -0.16f,
    animationSpec = infiniteRepeatable(tween(12400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "blob_b"
  ) ?: remember { mutableStateOf(0f) }

  Canvas(modifier = Modifier.fillMaxSize()) {
    val da = driftAState.value
    val db = driftBState.value
    val energy = energyState.value
    val c1 = c1State.value
    val c2 = c2State.value
    val c3 = c3State.value
    val deep = baseState.value

    drawRect(
      brush = Brush.verticalGradient(
        colors = listOf(
          androidx.compose.ui.graphics.lerp(Color(0xFF06070C), deep, 0.55f),
          Color(0xFF05060B)
        )
      )
    )
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to c1.copy(alpha = 0.54f * energy),
        0.52f to c1.copy(alpha = 0.20f * energy),
        1.0f to Color.Transparent
      ),
      radius = size.width * 0.84f,
      center = Offset(size.width * (0.28f + da), size.height * (0.24f + db * 0.45f))
    )
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to c2.copy(alpha = 0.46f * energy),
        0.52f to c2.copy(alpha = 0.16f * energy),
        1.0f to Color.Transparent
      ),
      radius = size.width * 0.78f,
      center = Offset(size.width * (0.76f + db), size.height * (0.44f + da * 0.55f))
    )
    drawCircle(
      brush = Brush.radialGradient(
        0.0f to c3.copy(alpha = 0.40f * energy),
        0.52f to c3.copy(alpha = 0.14f * energy),
        1.0f to Color.Transparent
      ),
      radius = size.width * 0.78f,
      center = Offset(size.width * (0.50f - da * 0.75f), size.height * (0.78f + db * 0.35f))
    )
  }
}

@Composable
private fun LiquidGlassSweepOverlay(modifier: Modifier = Modifier) {
  val infinite = rememberInfiniteTransition(label = "glass_sweep_inf")
  val sweepPhaseState = infinite.animateFloat(
    initialValue = -0.6f,
    targetValue = 2.4f,
    animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Restart),
    label = "cover_light_sweep"
  )
  Canvas(modifier = modifier) {
    val phase = sweepPhaseState.value
    if (phase in -0.2f..1.4f) {
      val xCenter = size.width * phase
      drawRect(
        brush = Brush.linearGradient(
          colors = listOf(
            Color.Transparent,
            Color.White.copy(alpha = 0.26f),
            Color.Transparent
          ),
          start = Offset(xCenter - size.width * 0.3f, 0f),
          end = Offset(xCenter + size.width * 0.3f, size.height)
        )
      )
    }
  }
}

@Composable
private fun LiquidGlassSeekBar(
  positionMs: Long,
  durationMs: Long,
  reducedMotion: Boolean,
  onSeekTo: (Long) -> Unit
) {
  val haptic = LocalHapticFeedback.current
  val posProvider = rememberStudioPositionProvider(positionMs)
  val dur = durationMs.coerceAtLeast(1L)
  var isDragging by remember { mutableStateOf(false) }
  var dragFrac by remember { mutableFloatStateOf(0f) }

  val knobRadius by animateDpAsState(
    targetValue = if (isDragging) 13.dp else 8.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
    label = "glass_knob_size"
  )

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .height(44.dp)
      .pointerInput(dur) {
        detectTapGestures { offset ->
          val next = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSeekTo((next * dur).roundToLong())
        }
      }
      .pointerInput(dur) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            isDragging = true
            dragFrac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          },
          onHorizontalDrag = { change, _ ->
            change.consume()
            dragFrac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
          },
          onDragEnd = {
            onSeekTo((dragFrac * dur).roundToLong())
            isDragging = false
          },
          onDragCancel = { isDragging = false }
        )
      }
      .testTag("liquid_glass_seekbar")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val liveFrac = (posProvider().toFloat() / dur.toFloat()).coerceIn(0f, 1f)
      val frac = if (isDragging) dragFrac else liveFrac
      val cy = size.height * 0.5f
      val trackH = 6.dp.toPx()
      val activeW = (size.width * frac).coerceAtLeast(trackH)
      val knobR = knobRadius.toPx()

      // Inactive glass rail
      drawRoundRect(
        color = Color.White.copy(alpha = 0.16f),
        topLeft = Offset(0f, cy - trackH * 0.5f),
        size = Size(size.width, trackH),
        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
      )
      // Glowing aurora fill
      drawRoundRect(
        brush = Brush.horizontalGradient(listOf(AuroraViolet, AuroraCyan, AuroraPink)),
        topLeft = Offset(0f, cy - trackH * 0.5f),
        size = Size(activeW, trackH),
        cornerRadius = CornerRadius(trackH * 0.5f, trackH * 0.5f)
      )
      // Soft halo around glass knob
      drawCircle(
        color = AuroraCyan.copy(alpha = if (isDragging) 0.45f else 0.28f),
        radius = knobR * 1.7f,
        center = Offset(activeW.coerceIn(knobR, size.width - knobR), cy)
      )
      // Frosted glass knob
      val center = Offset(activeW.coerceIn(knobR, size.width - knobR), cy)
      drawCircle(color = Color.White.copy(alpha = 0.94f), radius = knobR, center = center)
    }
  }
}

@Preview(name = "Liquid Glass Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun LiquidGlassDarkPreview() {
  MaterialTheme {
    LiquidGlassSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.LiquidGlass),
      callbacks = PlayerCallbacks()
    )
  }
}

@Preview(name = "Liquid Glass Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun LiquidGlassLightPreview() {
  MaterialTheme {
    LiquidGlassSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.LiquidGlass, language = "km"),
      callbacks = PlayerCallbacks()
    )
  }
}
