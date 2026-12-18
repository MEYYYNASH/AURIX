package com.example.ui.screens.studio

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.screens.resolveArtworkModel
import kotlinx.coroutines.delay

private val SwissPaperBg = Color(0xFFF2EFE8)
private val SwissInk = Color(0xFF0D0D0D)
private val SwissOrange = Color(0xFFFF3D00)

/**
 * SKIN 4: SWISS EDITORIAL (paper-white #F2EFE8, crisp black ink, single International Orange #FF3D00,
 * hairline rules, huge tabular ~27%-width clock, B&W square cover + vertical seek ruler + vertical title,
 * orange-underlined active lyric line, and a ruled 5-cell control grid with inverted PLAY cell).
 */
@Composable
fun SwissEditorialSkin(
  state: PlayerUiState,
  callbacks: PlayerCallbacks,
  modifier: Modifier = Modifier
) {
  val isReduced = state.reducedMotion
  val haptic = LocalHapticFeedback.current
  val bwMatrix = remember {
    ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
  }

  var doubleTapHeartVisible by remember { mutableStateOf(false) }
  LaunchedEffect(doubleTapHeartVisible) {
    if (doubleTapHeartVisible) {
      delay(650L)
      doubleTapHeartVisible = false
    }
  }

  val activeLyric by remember(state.lyrics, state.positionMs, state.lyricOffsetMs) {
    derivedStateOf {
      val pos = state.positionMs + state.lyricOffsetMs
      state.lyrics.lastOrNull { it.timestampMs <= pos }?.text
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(SwissPaperBg)
      .windowInsetsPadding(WindowInsets.safeDrawing)
  ) {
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
        isLightSurface = true,
        accentColor = SwissOrange,
        reducedMotion = isReduced,
        callbacks = callbacks,
        pillContainerColor = Color.Transparent,
        pillBorderColor = SwissInk.copy(alpha = 0.24f),
        contentTint = SwissInk
      )

      HorizontalDivider(thickness = 1.dp, color = SwissInk.copy(alpha = 0.85f))

      AnimatedContent(
        targetState = state.activeTab,
        transitionSpec = {
          if (isReduced) fadeIn(tween(80)) togetherWith fadeOut(tween(80))
          else fadeIn(tween(200)) togetherWith fadeOut(tween(180))
        },
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        label = "swiss_tab"
      ) { tab ->
        if (tab == PlayerTab.LYRICS) {
          LyricsList(
            lyrics = state.lyrics,
            plainLyrics = state.plainLyrics,
            positionMs = state.positionMs,
            lyricOffsetMs = state.lyricOffsetMs,
            language = state.language,
            accentColor = SwissOrange,
            inactiveTextColor = SwissInk.copy(alpha = 0.40f),
            activeTextColor = SwissInk,
            latinFont = StudioFonts.SpaceGrotesk,
            visualMode = StudioLyricsVisualMode.SWISS_UNDERLINE,
            reducedMotion = isReduced,
            onLineClick = callbacks.onSeekTo,
            onSearchLyrics = callbacks.onSearchLyrics
          )
        } else {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            // Huge tabular time readout (~27% of screen width)
            BoxWithConstraints(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
              val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
              val clockSp = ((maxWidth.value * 0.23f) / fontScale).coerceIn(48f, 96f).sp
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = formatStudioElapsed(state.positionMs),
                  style = TextStyle(
                    fontFamily = StudioFonts.SpaceGrotesk,
                    fontWeight = FontWeight.Bold,
                    fontSize = clockSp,
                    lineHeight = clockSp * 0.92f,
                    letterSpacing = (-2).sp,
                    fontFeatureSettings = "tnum",
                    color = SwissInk
                  ),
                  maxLines = 1,
                  softWrap = false,
                  modifier = Modifier.weight(1f, fill = false)
                )

                Column(
                  horizontalAlignment = Alignment.End,
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                  modifier = Modifier.padding(bottom = 8.dp)
                ) {
                  Text(
                    text = formatStudioRemaining(state.positionMs, state.effectiveDurationMs),
                    style = TextStyle(
                      fontFamily = StudioFonts.SpaceGrotesk,
                      fontWeight = FontWeight.Bold,
                      fontSize = 15.sp,
                      fontFeatureSettings = "tnum",
                      color = SwissOrange
                    )
                  )
                  Text(
                    text = if (state.song.bpm > 0) "${state.song.bpm} BPM" else "44.1 kHz",
                    fontFamily = StudioFonts.SpaceMono,
                    fontSize = 10.sp,
                    color = SwissInk.copy(alpha = 0.65f)
                  )
                }
              }
            }

            HorizontalDivider(thickness = 1.dp, color = SwissInk.copy(alpha = 0.85f))

            // Grid Middle: Square B&W Cover | Vertical Seek Ruler | Vertical Rotated Title
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              // Square B&W Cover
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .weight(1f)
                  .aspectRatio(1f)
                  .border(1.5.dp, SwissInk)
                  .pointerInput(state.song.id) {
                    detectTapGestures(
                      onDoubleTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        doubleTapHeartVisible = true
                        callbacks.onToggleFavorite()
                      }
                    )
                  }
                  .testTag("swiss_bw_cover")
              ) {
                val model = resolveArtworkModel(state.song.artworkUrl, state.song.source)
                  ?: R.mipmap.ic_launcher_round
                AsyncImage(
                  model = model,
                  contentDescription = stringResource(id = R.string.studio_double_tap_fav_cd),
                  contentScale = ContentScale.Crop,
                  colorFilter = bwMatrix,
                  modifier = Modifier.fillMaxSize()
                )

                if (doubleTapHeartVisible) {
                  Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = SwissOrange,
                    modifier = Modifier.size(64.dp)
                  )
                }
              }

              Spacer(modifier = Modifier.width(10.dp))

              // Vertical Seek Ruler with red marker
              VerticalSeekRuler(
                positionMs = state.positionMs,
                durationMs = state.effectiveDurationMs,
                inkColor = SwissInk,
                accentColor = SwissOrange,
                onSeekTo = callbacks.onSeekTo,
                modifier = Modifier.fillMaxHeight(0.88f)
              )

              Spacer(modifier = Modifier.width(6.dp))

              // Vertical rotated title running along the cover
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .width(26.dp)
                  .fillMaxHeight()
              ) {
                val vertTitle = state.song.title.ifBlank { "AURIX" }
                Text(
                  text = rememberMixedStudioText(
                    text = if (containsKhmerText(vertTitle)) vertTitle else vertTitle.uppercase(),
                    latinFamily = StudioFonts.SpaceGrotesk,
                    fontWeight = FontWeight.Bold
                  ),
                  fontSize = 11.5.sp,
                  color = SwissInk,
                  maxLines = 1,
                  softWrap = false,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier
                    .layout { measurable, constraints ->
                      val maxW = if (constraints.hasBoundedHeight) constraints.maxHeight else constraints.maxWidth
                      val maxH = if (constraints.hasBoundedWidth) constraints.maxWidth else constraints.maxHeight
                      val placeable = measurable.measure(
                        constraints.copy(
                          minWidth = 0,
                          maxWidth = maxW.coerceAtLeast(0),
                          minHeight = 0,
                          maxHeight = maxH.coerceAtLeast(0)
                        )
                      )
                      val outW = placeable.height.coerceIn(
                        constraints.minWidth,
                        constraints.maxWidth.coerceAtLeast(constraints.minWidth)
                      )
                      val outH = placeable.width.coerceIn(
                        constraints.minHeight,
                        constraints.maxHeight.coerceAtLeast(constraints.minHeight)
                      )
                      layout(outW, outH) {
                        placeable.place(
                          x = (outW - placeable.width) / 2,
                          y = (outH - placeable.height) / 2
                        )
                      }
                    }
                    .graphicsLayer { rotationZ = -90f }
                )
              }
            }

            HorizontalDivider(thickness = 1.dp, color = SwissInk.copy(alpha = 0.85f))

            // Track Metadata + Favorite + Current Orange-Underlined Lyric Row
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = rememberMixedStudioText(
                      state.song.title.ifBlank { "AURIX" },
                      StudioFonts.SpaceGrotesk,
                      FontWeight.Bold
                    ),
                    fontSize = 18.sp,
                    lineHeight = 25.sp,
                    color = SwissInk,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = rememberMixedStudioText(
                      state.song.artist.ifBlank { "AURIX" },
                      StudioFonts.SpaceMono,
                      FontWeight.Normal
                    ),
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = SwissInk.copy(alpha = 0.68f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                StudioPressable(
                  onClick = callbacks.onToggleFavorite,
                  contentDescription = stringResource(id = R.string.cd_favorite),
                  testTag = "swiss_favorite_button",
                  reducedMotion = isReduced
                ) {
                  Icon(
                    imageVector = if (state.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (state.isFavorite) SwissOrange else SwissInk,
                    modifier = Modifier.size(22.dp)
                  )
                }
              }

              // Orange-underlined active lyric strip (tap opens full Lyrics tab)
              val previewLine = activeLyric ?: if (state.language.equals("km", true)) {
                "ចុចដើម្បីបើកទំនុកច្រៀង"
              } else {
                "Tap to open synced lyrics index"
              }
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { callbacks.onSelectTab(PlayerTab.LYRICS) }
                  .testTag("swiss_lyric_strip")
              ) {
                Text(
                  text = rememberMixedStudioText(previewLine, StudioFonts.SpaceGrotesk, FontWeight.Medium),
                  fontSize = if (containsKhmerText(previewLine)) 14.5.sp else 14.sp,
                  lineHeight = if (containsKhmerText(previewLine)) 22.sp else 20.sp,
                  color = SwissInk,
                  textDecoration = TextDecoration.Underline,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Box(
                  modifier = Modifier
                    .fillMaxWidth(0.38f)
                    .height(2.5.dp)
                    .background(SwissOrange)
                )
              }
            }

            // Ruled 5-Cell Control Grid: SHUF | PREV | PLAY (inverted) | NEXT | REPEAT
            HorizontalDivider(thickness = 1.dp, color = SwissInk)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(64.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              // Cell 1: SHUF
              StudioPressable(
                onClick = callbacks.onToggleShuffle,
                contentDescription = stringResource(id = R.string.studio_cd_shuffle),
                testTag = "swiss_shuffle_cell",
                reducedMotion = isReduced,
                shape = RectangleShape,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              ) {
                Icon(
                  imageVector = Icons.Rounded.Shuffle,
                  contentDescription = null,
                  tint = if (state.shuffleEnabled) SwissOrange else SwissInk.copy(alpha = 0.56f),
                  modifier = Modifier.size(21.dp)
                )
              }

              VerticalDivider(thickness = 1.dp, color = SwissInk, modifier = Modifier.fillMaxHeight())

              // Cell 2: PREV
              StudioPressable(
                onClick = callbacks.onPrevious,
                contentDescription = stringResource(id = R.string.cd_previous_track),
                testTag = "swiss_prev_cell",
                reducedMotion = isReduced,
                shape = RectangleShape,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              ) {
                Icon(
                  imageVector = Icons.Rounded.SkipPrevious,
                  contentDescription = null,
                  tint = SwissInk,
                  modifier = Modifier.size(28.dp)
                )
              }

              VerticalDivider(thickness = 1.dp, color = SwissInk, modifier = Modifier.fillMaxHeight())

              // Cell 3: INVERTED PLAY/PAUSE CELL
              StudioPressable(
                onClick = callbacks.onTogglePlayPause,
                contentDescription = stringResource(id = if (state.isPlaying) R.string.cd_pause else R.string.cd_play),
                testTag = "swiss_play_cell",
                reducedMotion = isReduced,
                shape = RectangleShape,
                modifier = Modifier
                  .weight(1.25f)
                  .fillMaxHeight()
                  .background(SwissInk)
              ) {
                Icon(
                  imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = SwissPaperBg,
                  modifier = Modifier.size(30.dp)
                )
              }

              VerticalDivider(thickness = 1.dp, color = SwissInk, modifier = Modifier.fillMaxHeight())

              // Cell 4: NEXT
              StudioPressable(
                onClick = callbacks.onNext,
                contentDescription = stringResource(id = R.string.cd_next_track),
                testTag = "swiss_next_cell",
                reducedMotion = isReduced,
                shape = RectangleShape,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              ) {
                Icon(
                  imageVector = Icons.Rounded.SkipNext,
                  contentDescription = null,
                  tint = SwissInk,
                  modifier = Modifier.size(28.dp)
                )
              }

              VerticalDivider(thickness = 1.dp, color = SwissInk, modifier = Modifier.fillMaxHeight())

              // Cell 5: REPEAT
              StudioPressable(
                onClick = callbacks.onToggleRepeat,
                contentDescription = stringResource(id = R.string.studio_cd_repeat),
                testTag = "swiss_repeat_cell",
                reducedMotion = isReduced,
                shape = RectangleShape,
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
              ) {
                Icon(
                  imageVector = Icons.Rounded.Repeat,
                  contentDescription = null,
                  tint = if (state.repeatEnabled) SwissOrange else SwissInk.copy(alpha = 0.56f),
                  modifier = Modifier.size(21.dp)
                )
              }
            }
            HorizontalDivider(thickness = 1.dp, color = SwissInk)
          }
        }
      }

      StudioBottomActionsBar(
        inkColor = SwissInk,
        language = state.language,
        reducedMotion = isReduced,
        callbacks = callbacks
      )
    }
  }
}

@Preview(name = "Swiss Editorial Light", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
fun SwissEditorialLightPreview() {
  MaterialTheme {
    SwissEditorialSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.SwissEditorial),
      callbacks = PlayerCallbacks()
    )
  }
}

@Preview(name = "Swiss Editorial Dark Mode", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
fun SwissEditorialDarkPreview() {
  MaterialTheme {
    SwissEditorialSkin(
      state = StudioPreviewFixtures.sampleState(PlayerSkin.SwissEditorial, language = "km"),
      callbacks = PlayerCallbacks()
    )
  }
}
