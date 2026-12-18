package com.example.ui.screens.studio

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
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
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * SKIN 1: NOIR POSTER (dark brutalist cinema poster with B&W cover, glitch on track change,
 * difference-blended giant Anton title, tilted tape ticker, 64-bar waveform & progress ring play disc).
 */
@Composable
fun NoirPosterSkin(
  state: PlayerUiState,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier
) {
  val accent = state.noirAccent.color
  val isReduced = state.reducedMotion
  val haptic = LocalHapticFeedback.current
  val beatProvider = rememberStudioBeatProvider(state.beatEnergy)

  val infiniteTransition = if (isReduced) null else rememberInfiniteTransition(label = "noir_bg_motion")
  val slowZoomState = infiniteTransition?.animateFloat(
    initialValue = 1.0f,
    targetValue = 1.07f,
    animationSpec = infiniteRepeatable(tween(9000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "noir_slow_zoom"
  ) ?: remember { mutableStateOf(1f) }
  val marqueeState = infiniteTransition?.animateFloat(
    initialValue = 0f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(9500, easing = LinearEasing), RepeatMode.Restart),
    label = "noir_tape_marquee"
  ) ?: remember { mutableStateOf(0f) }

  // Track-change glitch trigger
  val glitchAnim = remember { Animatable(0f) }
  LaunchedEffect(state.song.id, isReduced) {
    if (!isReduced) {
      glitchAnim.snapTo(1f)
      glitchAnim.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
    }
  }

  var doubleTapHeartVisible by remember { mutableStateOf(false) }
  LaunchedEffect(doubleTapHeartVisible) {
    if (doubleTapHeartVisible) {
      delay(650L)
      doubleTapHeartVisible = false
    }
  }

  val bwContrastFilter = remember {
    val cm = ColorMatrix().apply { setToSaturation(0f) }
    val contrast = ColorMatrix(
      floatArrayOf(
        1.28f, 0f, 0f, 0f, -24f,
        0f, 1.28f, 0f, 0f, -24f,
        0f, 0f, 1.28f, 0f, -24f,
        0f, 0f, 0f, 1f, 0f
      )
    )
    cm.timesAssign(contrast)
    ColorFilter.colorMatrix(cm)
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(Color(0xFF070709))
      .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
    // Leaf-isolated animated film grain backdrop (zero parent recomposition)
    NoirFilmGrainBackdrop(isReduced = isReduced)

    Column(
      modifier = Modifier.fillMaxSize(),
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
        accentColor = accent,
        reducedMotion = isReduced,
        callbacks = callbacks
      )

      AnimatedContent(
        targetState = state.activeTab,
        transitionSpec = {
          if (isReduced) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
          else (fadeIn(tween(220)) + slideInVertically { it / 14 }) togetherWith
            (fadeOut(tween(180)) + slideOutVertically { -it / 16 })
        },
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        label = "noir_tab_transition"
      ) { tab ->
        if (tab == PlayerTab.LYRICS) {
          LyricsList(
            lyrics = state.lyrics,
            plainLyrics = state.plainLyrics,
            positionMs = state.positionMs,
            lyricOffsetMs = state.lyricOffsetMs,
            language = state.language,
            accentColor = accent,
            inactiveTextColor = Color.White.copy(alpha = 0.36f),
            activeTextColor = accent,
            latinFont = StudioFonts.Anton,
            visualMode = StudioLyricsVisualMode.NOIR_OUTLINE_ACCENT,
            reducedMotion = isReduced,
            onLineClick = callbacks.onSeekTo,
            onSearchLyrics = callbacks.onSearchLyrics
          )
        } else {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            // Full-width high-contrast B&W Hero Cover with Scanlines, Difference-Blend Title, & Tilted Tape Strip
            BoxWithConstraints(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(18.dp))
                .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                .pointerInput(state.song.id) {
                  detectTapGestures(
                    onDoubleTap = {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      doubleTapHeartVisible = true
                      callbacks.onToggleFavorite()
                    }
                  )
                }
                .testTag("noir_poster_cover_hero")
            ) {
              val coverWidthDp = maxWidth
              val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
              val diffPaint = remember { Paint().apply { blendMode = BlendMode.Difference } }
              val isTitleKhmer = containsKhmerText(state.song.title)
              val posterWords = remember(state.song.title) {
                val raw = state.song.title.ifBlank { "AURIX" }.trim()
                val split = raw.split(" ").filter { it.isNotBlank() }
                if (split.size >= 2) {
                  val mid = (split.size + 1) / 2
                  split.take(mid).joinToString(" ") to split.drop(mid).joinToString(" ")
                } else {
                  raw to ""
                }
              }
              // ~27% of screen width condensed title for Latin poster headlines, normalized against fontScale
              val rawTitleSp = ((coverWidthDp.value * if (isTitleKhmer) 0.115f else 0.255f) / fontScale)
                .coerceIn(28f, 92f).sp

              // Offscreen layer so BlendMode.Difference composites cleanly against the cover inside
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
              ) {
                val model = resolveArtworkModel(state.song.artworkUrl, state.song.source)
                  ?: R.mipmap.ic_launcher_round
                val glitchOffsetPx = with(LocalDensity.current) { (glitchAnim.value * 14f).dp.toPx() }
                AsyncImage(
                  model = model,
                  contentDescription = stringResource(id = R.string.studio_double_tap_fav_cd),
                  contentScale = ContentScale.Crop,
                  colorFilter = bwContrastFilter,
                  modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                      val beat = if (state.isPlaying && !isReduced) beatProvider().coerceIn(0f, 1f) * 0.032f else 0f
                      val scale = slowZoomState.value * (1f + beat)
                      scaleX = scale
                      scaleY = scale
                      translationX = if (glitchAnim.value > 0.2f) glitchOffsetPx else 0f
                    }
                )

                // Soft accent glow at bottom of hero cover
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .background(
                      Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.22f),
                        0.60f to Color.Transparent,
                        1.0f to accent.copy(alpha = 0.42f)
                      )
                    )
                )

                // Subtle CRT scanlines + glitch bars on track switch (reads glitchAnim strictly in draw phase)
                Canvas(modifier = Modifier.fillMaxSize()) {
                  val gap = 4.dp.toPx()
                  var y = 0f
                  while (y < size.height) {
                    drawLine(
                      color = Color.Black.copy(alpha = 0.16f),
                      start = Offset(0f, y),
                      end = Offset(size.width, y),
                      strokeWidth = 1.dp.toPx()
                    )
                    y += gap
                  }
                  val g = glitchAnim.value
                  if (g > 0.05f) {
                    drawRect(
                      color = accent.copy(alpha = 0.40f * g),
                      topLeft = Offset(0f, size.height * 0.26f),
                      size = Size(size.width * 0.85f, 10.dp.toPx())
                    )
                    drawRect(
                      color = Color.Cyan.copy(alpha = 0.35f * g),
                      topLeft = Offset(size.width * 0.15f, size.height * 0.64f),
                      size = Size(size.width * 0.85f, 7.dp.toPx())
                    )
                  }
                }

                // Giant stacked condensed title with BlendMode.Difference sliding up on track change
                AnimatedContent(
                  targetState = posterWords,
                  transitionSpec = {
                    if (isReduced) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
                    else (slideInVertically { it / 2 } + fadeIn(tween(260))) togetherWith
                      (slideOutVertically { -it / 2 } + fadeOut(tween(180)))
                  },
                  modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                  label = "noir_title_slide"
                ) { (line1, line2) ->
                  Column(
                    modifier = Modifier.drawWithContent {
                      if (size.width > 0f && size.height > 0f) {
                        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), diffPaint)
                        drawContent()
                        drawContext.canvas.restore()
                      } else {
                        drawContent()
                      }
                    }
                  ) {
                    val fontFam = if (isTitleKhmer) StudioFonts.KantumruyPro else StudioFonts.Anton
                    Text(
                      text = if (isTitleKhmer) line1 else line1.uppercase(),
                      fontFamily = fontFam,
                      fontSize = rawTitleSp,
                      lineHeight = rawTitleSp * 0.96f,
                      letterSpacing = if (isTitleKhmer) 0.sp else (-1).sp,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      color = Color.White
                    )
                    if (line2.isNotBlank()) {
                      Text(
                        text = if (isTitleKhmer) line2 else line2.uppercase(),
                        fontFamily = fontFam,
                        fontSize = rawTitleSp,
                        lineHeight = rawTitleSp * 0.96f,
                        letterSpacing = if (isTitleKhmer) 0.sp else (-1).sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color.White
                      )
                    }
                  }
                }
              }

              // Tilted accent tape strip scrolling across top of cover
              val tickerText = remember(state.song.title, state.song.artist) {
                val t = state.song.title.ifBlank { "AURIX" }.uppercase()
                val a = state.song.artist.ifBlank { "STUDIO" }.uppercase()
                "$t ✦ $a ✦ NOW PLAYING ✦ "
              }
              val isTapeLightInk = accent == Color.White || accent == NoirAccent.LIME.color || accent == NoirAccent.ICE_BLUE.color
              Box(
                modifier = Modifier
                  .align(Alignment.TopCenter)
                  .padding(top = 14.dp)
                  .fillMaxWidth(1.08f)
                  .graphicsLayer { rotationZ = -2.4f }
                  .background(accent)
                  .clipToBounds()
                  .padding(vertical = 4.dp)
              ) {
                Text(
                  text = "$tickerText$tickerText$tickerText",
                  fontFamily = if (containsKhmerText(tickerText)) StudioFonts.KantumruyPro else StudioFonts.SpaceMono,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.Bold,
                  letterSpacing = if (containsKhmerText(tickerText)) 0.sp else 1.2.sp,
                  color = if (isTapeLightInk) Color(0xFF0A0A0D) else Color.White,
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.graphicsLayer { translationX = -(marqueeState.value * 180f) }
                )
              }

              // Double-tap heart flash
              if (doubleTapHeartVisible) {
                Icon(
                  imageVector = Icons.Rounded.Favorite,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier
                    .align(Alignment.Center)
                    .size(72.dp)
                )
              }
            }

            // Artist + Accent cycler + Favorite row
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = state.song.artist.ifBlank { "AURIX" },
                  fontFamily = if (containsKhmerText(state.song.artist)) StudioFonts.KantumruyPro else StudioFonts.SpaceMono,
                  fontSize = 13.sp,
                  color = Color.White.copy(alpha = 0.78f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                // Quick cycle accent pill (Red / Lime / Ice Blue / White)
                StudioPressable(
                  onClick = callbacks.onCycleNoirAccent,
                  contentDescription = stringResource(id = R.string.studio_menu_accent),
                  testTag = "noir_cycle_accent_button",
                  reducedMotion = isReduced
                ) {
                  Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.65f))
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(5.dp),
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                      Box(
                        modifier = Modifier
                          .size(8.dp)
                          .clip(CircleShape)
                          .background(accent)
                      )
                      Text(
                        text = state.noirAccent.labelEn.substringAfter(" "),
                        fontFamily = StudioFonts.SpaceMono,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                      )
                    }
                  }
                }

                StudioPressable(
                  onClick = callbacks.onToggleFavorite,
                  contentDescription = stringResource(id = R.string.cd_favorite),
                  testTag = "noir_favorite_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = if (state.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (state.isFavorite) accent else Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(22.dp)
                  )
                }
              }
            }

            // 64-Bar Waveform SeekBar + Mono Timestamps
            WaveformSeekBar(
              songId = state.song.id,
              positionMs = state.positionMs,
              durationMs = state.effectiveDurationMs,
              isPlaying = state.isPlaying,
              beatEnergy = state.beatEnergy,
              activeColor = accent,
              inactiveColor = Color.White.copy(alpha = 0.22f),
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
                  fontFamily = StudioFonts.SpaceMono,
                  fontSize = 11.sp,
                  color = accent
                )
              )
              StudioRemainingText(
                fallbackPositionMs = state.positionMs,
                durationMs = state.effectiveDurationMs,
                style = androidx.compose.ui.text.TextStyle(
                  fontFamily = StudioFonts.SpaceMono,
                  fontSize = 11.sp,
                  color = Color.White.copy(alpha = 0.56f)
                )
              )
            }

            // Transport: SHUF | PREV | RingPlayButton | NEXT | RPT
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceEvenly
            ) {
              StudioPressable(
                onClick = callbacks.onToggleShuffle,
                contentDescription = stringResource(id = R.string.studio_cd_shuffle),
                testTag = "noir_shuffle_button",
                reducedMotion = isReduced
              ) {
                Text(
                  text = "SHUF",
                  fontFamily = StudioFonts.SpaceMono,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (state.shuffleEnabled) accent else Color.White.copy(alpha = 0.50f)
                )
              }

              StudioPressable(
                onClick = callbacks.onPrevious,
                contentDescription = stringResource(id = R.string.cd_previous_track),
                testTag = "noir_prev_button",
                reducedMotion = isReduced
              ) {
                Icon(
                  imageVector = Icons.Outlined.SkipPrevious,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(32.dp)
                )
              }

              RingPlayButton(
                isPlaying = state.isPlaying,
                progress = state.progress,
                ringColor = accent,
                trackColor = Color.White.copy(alpha = 0.16f),
                discColor = Color.White,
                iconTint = Color(0xFF070709),
                discSize = 62.dp,
                reducedMotion = isReduced,
                onClick = callbacks.onTogglePlayPause,
                durationMs = state.effectiveDurationMs
              )

              StudioPressable(
                onClick = callbacks.onNext,
                contentDescription = stringResource(id = R.string.cd_next_track),
                testTag = "noir_next_button",
                reducedMotion = isReduced
              ) {
                Icon(
                  imageVector = Icons.Outlined.SkipNext,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(32.dp)
                )
              }

              StudioPressable(
                onClick = callbacks.onToggleRepeat,
                contentDescription = stringResource(id = R.string.studio_cd_repeat),
                testTag = "noir_repeat_button",
                reducedMotion = isReduced
              ) {
                Text(
                  text = "RPT",
                  fontFamily = StudioFonts.SpaceMono,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  color = if (state.repeatEnabled) accent else Color.White.copy(alpha = 0.50f)
                )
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
private fun NoirFilmGrainBackdrop(isReduced: Boolean) {
  val grainAnim = if (isReduced) null else rememberInfiniteTransition(label = "noir_grain")
  val grainSeedState = grainAnim?.animateFloat(
    initialValue = 0f,
    targetValue = 36f,
    animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
    label = "noir_grain_seed"
  ) ?: remember { mutableStateOf(7f) }

  Canvas(modifier = Modifier.fillMaxSize()) {
    val step = grainSeedState.value.roundToInt()
    val rng = Random(step)
    val dots = if (isReduced) 70 else 110
    repeat(dots) {
      val x = rng.nextFloat() * size.width
      val y = rng.nextFloat() * size.height
      val a = 0.03f + rng.nextFloat() * 0.055f
      drawRect(
        color = Color.White.copy(alpha = a),
        topLeft = Offset(x, y),
        size = Size(2f, 2f)
      )
    }
  }
}

@Preview(name = "Noir Poster Dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun NoirPosterDarkPreview() {
  MaterialTheme {
    NoirPosterSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.NoirPoster),
      callbacks = PlayerCallbacks()
    )
  }
}

@Preview(name = "Noir Poster Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun NoirPosterLightPreview() {
  MaterialTheme {
    NoirPosterSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.NoirPoster, language = "km")
        .copy(noirAccent = NoirAccent.LIME),
      callbacks = PlayerCallbacks()
    )
  }
}
