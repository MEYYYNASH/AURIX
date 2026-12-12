package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.theme.HeartRed
import kotlin.math.min

/**
 * 5. VINYL TURNTABLE PLAYER SKIN ("ANALOG")
 * Spinning grooved vinyl record emerging from the album sleeve with an animated tonearm,
 * warm studio lighting, full Dynamic Background + Ambient Glow support, and glowing synced lyrics.
 */
@Composable
fun VinylTurntablePlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  dynamicBg: Boolean,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit
) {
  val context = LocalContext.current
  val warmGold = Color(0xFFF5B942)
  val warmObsidian = Color(0xFF100E0C)
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  // Continuous, pause-preserving vinyl rotation (zero jump on pause/resume)
  var vinylAngle by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(isPlaying, reducedMotion) {
    if (!isPlaying || reducedMotion) return@LaunchedEffect
    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtSec = ((now - lastFrameNanos).coerceAtMost(50_000_000L)) / 1_000_000_000f
      lastFrameNanos = now
      vinylAngle = (vinylAngle + dtSec * 38f) % 360f
    }
  }

  val tonearmAngle by animateFloatAsState(
    targetValue = if (isPlaying) 24f else 6f,
    animationSpec = spring(stiffness = Spring.StiffnessLow, dampingRatio = 0.78f),
    label = "vinyl_tonearm_angle"
  )

  val discPeekFraction by animateFloatAsState(
    targetValue = if (isPlaying) 1f else 0.72f,
    animationSpec = spring(stiffness = Spring.StiffnessMediumLow, dampingRatio = 0.82f),
    label = "vinyl_disc_peek"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(warmObsidian)
      .testTag("np_skin_vinyl_root")
  ) {
    // Dynamic Blurred Album Backdrop & Warm Ambient Glow
    if (dynamicBg) {
      val bgReq = remember(song.artworkUrl, context) {
        ImageRequest.Builder(context)
          .data(song.artworkUrl)
          .size(160)
          .crossfade(400)
          .build()
      }
      if (!song.artworkUrl.isNullOrBlank()) {
        AsyncImage(
          model = bgReq,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .then(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) Modifier.blur(46.dp) else Modifier)
            .alpha(if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) 0.42f else 0.24f)
        )
      }
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(
                c1.copy(alpha = 0.36f),
                c2.copy(alpha = 0.18f),
                warmObsidian.copy(alpha = 0.90f)
              ),
              radius = 1250f
            )
          )
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(
                Color.Black.copy(alpha = 0.32f),
                warmObsidian.copy(alpha = 0.62f),
                warmObsidian.copy(alpha = 0.94f)
              )
            )
          )
      )
    } else {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              listOf(Color(0xFF1A1612), warmObsidian, Color(0xFF0A0908))
            )
          )
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 22.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      ExtraSkinTopHeader(
        showLyrics = showLyrics,
        accentColor = warmGold,
        pillSurface = Color.Black.copy(alpha = 0.32f),
        onToggleLyrics = onToggleLyrics,
        onOpenSkinPicker = onOpenSkinPicker,
        onToggleSideways = onToggleSideways,
        onClose = onClose
      )

      if (showLyrics) {
        Spacer(Modifier.height(14.dp))
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.VINYL,
          glowColor = warmGold,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        )
      } else {
        Spacer(Modifier.weight(0.55f))

        // Turntable Stage: Album Sleeve + Peeking Spinning Vinyl Record + Tonearm
        BoxWithConstraints(
          modifier = Modifier
            .fillMaxWidth()
            .height(276.dp),
          contentAlignment = Alignment.Center
        ) {
          val sleeveSize = min(maxWidth.value * 0.62f, 224f).dp
          val discSize = sleeveSize * 0.94f
          val peekOffset = (sleeveSize * 0.30f) * discPeekFraction

          // Spinning Vinyl Record Disc (behind sleeve, peeking right)
          Box(
            modifier = Modifier
              .offset(x = peekOffset)
              .size(discSize)
              .graphicsLayer { rotationZ = vinylAngle }
              .shadow(18.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
              .clip(CircleShape)
              .background(Color(0xFF121215)),
            contentAlignment = Alignment.Center
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val radius = size.minDimension / 2f
              val center = Offset(size.width / 2f, size.height / 2f)

              // Glossy vinyl sheen sweep
              drawCircle(
                brush = Brush.sweepGradient(
                  listOf(
                    Color(0xFF141418),
                    Color(0xFF282830),
                    Color(0xFF121216),
                    Color(0xFF2C2A32),
                    Color(0xFF141418)
                  )
                ),
                radius = radius,
                center = center
              )

              // Concentric analog micro-grooves
              for (ring in 4..10) {
                val r = radius * (0.42f + ring * 0.052f)
                drawCircle(
                  color = Color.White.copy(alpha = if (ring % 2 == 0) 0.07f else 0.035f),
                  radius = r,
                  center = center,
                  style = Stroke(width = 1.dp.toPx())
                )
              }

              // Outer bevel rim
              drawCircle(
                color = warmGold.copy(alpha = 0.24f),
                radius = radius - 1.dp.toPx(),
                center = center,
                style = Stroke(width = 1.4.dp.toPx())
              )
            }

            // Center album-tinted record label + metal spindle
            Box(
              modifier = Modifier
                .size(discSize * 0.35f)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(warmGold.copy(alpha = 0.95f), c1.copy(alpha = 0.9f))))
                .border(1.5.dp, Color.Black.copy(alpha = 0.55f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              Box(
                modifier = Modifier
                  .size(12.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF1A1A1E))
                  .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
              )
            }
          }

          // Square Album Sleeve (front-left)
          Box(
            modifier = Modifier
              .offset(x = -sleeveSize * 0.16f)
              .size(sleeveSize)
              .shadow(22.dp, RoundedCornerShape(16.dp), ambientColor = Color.Black, spotColor = Color.Black)
              .clip(RoundedCornerShape(16.dp))
              .border(1.2.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(16.dp))
          ) {
            SongArtwork(
              song = song,
              modifier = Modifier.fillMaxSize(),
              cornerRadius = 16.dp,
              iconSize = 56.dp
            )
            // Subtle vinyl sleeve spine crease
            Box(
              modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(8.dp)
                .background(
                  Brush.horizontalGradient(
                    listOf(Color.Black.copy(alpha = 0.34f), Color.Transparent)
                  )
                )
            )
          }

          // Minimalist Brushed-Gold Tonearm Indicator (top-right)
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(end = 6.dp, top = 8.dp)
              .size(width = 48.dp, height = 104.dp)
              .graphicsLayer {
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.75f, 0.15f)
                rotationZ = tonearmAngle
              }
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val pivot = Offset(size.width * 0.75f, size.height * 0.15f)
              val elbow = Offset(size.width * 0.62f, size.height * 0.70f)
              val tip = Offset(size.width * 0.28f, size.height * 0.90f)

              drawLine(
                color = Color(0xFFE7D8BC).copy(alpha = 0.85f),
                start = pivot,
                end = elbow,
                strokeWidth = 3.2.dp.toPx(),
                cap = StrokeCap.Round
              )
              drawLine(
                color = warmGold,
                start = elbow,
                end = tip,
                strokeWidth = 3.8.dp.toPx(),
                cap = StrokeCap.Round
              )
              drawCircle(
                color = Color(0xFF282522),
                radius = 9.dp.toPx(),
                center = pivot
              )
              drawCircle(
                color = warmGold,
                radius = 4.dp.toPx(),
                center = pivot
              )
            }
          }
        }

        Spacer(Modifier.weight(0.55f))
      }

      // Track Info + Favorite Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = Color(0xFFFAF6EE),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = Color(0xFFFAF6EE).copy(alpha = 0.68f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onFavorite,
          modifier = Modifier.size(48.dp)
        ) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else Color(0xFFFAF6EE).copy(alpha = 0.80f),
            modifier = Modifier.size(26.dp)
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // Warm Precision Scrubber
      Slider(
        value = progress,
        onValueChange = { frac -> onSeek((frac * safeDuration).toLong()) },
        colors = SliderDefaults.colors(
          thumbColor = warmGold,
          activeTrackColor = warmGold,
          inactiveTrackColor = Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("np_vinyl_scrubber")
      )
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .offset(y = (-6).dp),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = formatExtraSkinTimeMs(currentPositionMs),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFAF6EE).copy(alpha = 0.65f)
        )
        Text(
          text = formatExtraSkinTimeMs(durationMs),
          style = MaterialTheme.typography.labelSmall,
          color = Color(0xFFFAF6EE).copy(alpha = 0.65f)
        )
      }

      Spacer(Modifier.height(8.dp))

      // Tactile Analog Transport Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) warmGold else Color.White.copy(alpha = 0.55f)
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
          Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous",
            tint = Color(0xFFFAF6EE),
            modifier = Modifier.size(34.dp)
          )
        }
        Surface(
          onClick = onPlayPause,
          shape = CircleShape,
          color = warmGold,
          shadowElevation = 10.dp,
          modifier = Modifier
            .size(68.dp)
            .testTag("np_vinyl_play_pause")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color(0xFF14110D),
              modifier = Modifier.size(36.dp)
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next",
            tint = Color(0xFFFAF6EE),
            modifier = Modifier.size(34.dp)
          )
        }
        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = if (repeatEnabled) warmGold else Color.White.copy(alpha = 0.55f)
          )
        }
      }

      Spacer(Modifier.height(12.dp))

      ExtraSkinBottomUtilityBar(
        tintColor = Color(0xFFFAF6EE).copy(alpha = 0.78f),
        onOpenQueue = onOpenQueue,
        onOpenEqualizer = onOpenEqualizer,
        onOpenDetails = onOpenDetails
      )
    }
  }
}

/**
 * 6. EDITORIAL MONO PLAYER SKIN ("MINIMAL")
 * Swiss gallery layout with razor-sharp hairline framing, high-contrast typography,
 * tactile thin linear scrubber, and restrained album-tinted edge aura (zero muddy photo blur).
 */
@Composable
fun EditorialMinimalPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  dynamicBg: Boolean,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit
) {
  val canvasBlack = Color(0xFF090A0D)
  val crispWhite = Color(0xFFF6F7F9)
  val mutedSlate = Color(0xFF9BA1AE)
  val hairline = Color.White.copy(alpha = 0.14f)
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(canvasBlack)
      .testTag("np_skin_editorial_root")
  ) {
    // Subtle restrained top-edge ambient aura (preserves stark editorial legibility)
    if (dynamicBg) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.42f)
          .background(
            Brush.verticalGradient(
              colors = listOf(
                c1.copy(alpha = 0.24f),
                c2.copy(alpha = 0.08f),
                Color.Transparent
              )
            )
          )
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 24.dp, vertical = 10.dp)
    ) {
      ExtraSkinTopHeader(
        showLyrics = showLyrics,
        accentColor = crispWhite,
        pillSurface = Color.White.copy(alpha = 0.06f),
        onToggleLyrics = onToggleLyrics,
        onOpenSkinPicker = onOpenSkinPicker,
        onToggleSideways = onToggleSideways,
        onClose = onClose
      )

      if (showLyrics) {
        Spacer(Modifier.height(16.dp))
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.EDITORIAL,
          glowColor = c1,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        )
      } else {
        Spacer(Modifier.weight(0.45f))

        // Gallery Hairline-Framed Artwork
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .border(1.dp, hairline, RoundedCornerShape(6.dp))
            .background(Color(0xFF12141A))
        ) {
          SongArtwork(
            song = song,
            modifier = Modifier.fillMaxSize(),
            cornerRadius = 6.dp,
            iconSize = 64.dp
          )
        }

        Spacer(Modifier.height(14.dp))

        // Editorial Metadata Strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (dynamicBg) "EDITION · EDGE AURA" else "EDITION · MONO",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 1.6.sp,
              fontSize = 10.sp
            ),
            color = mutedSlate
          )
          Text(
            text = "${formatExtraSkinTimeMs(currentPositionMs)} / ${formatExtraSkinTimeMs(durationMs)}",
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.Medium,
              letterSpacing = 0.8.sp
            ),
            color = mutedSlate
          )
        }

        Spacer(Modifier.weight(0.45f))
      }

      // Bold Swiss Title & Artist Hierarchy
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.headlineMedium.copy(
              fontWeight = FontWeight.Bold,
              letterSpacing = (-0.5).sp
            ),
            color = crispWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.SemiBold,
              letterSpacing = 1.2.sp
            ),
            color = mutedSlate,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(
          onClick = onFavorite,
          modifier = Modifier.size(48.dp)
        ) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else crispWhite.copy(alpha = 0.72f)
          )
        }
      }

      Spacer(Modifier.height(18.dp))

      // Hairline Custom Precision Scrubber (48dp touch zone, 3dp razor track)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(36.dp)
          .pointerInput(safeDuration) {
            detectTapGestures { offset ->
              val frac = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              onSeek((frac * safeDuration).toLong())
            }
          }
          .pointerInput(safeDuration) {
            detectHorizontalDragGestures { change, _ ->
              change.consume()
              val frac = (change.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
              onSeek((frac * safeDuration).toLong())
            }
          }
          .testTag("np_editorial_scrubber"),
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(12.dp)) {
          val trackY = size.height / 2f
          val trackHeight = 2.5.dp.toPx()
          drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(0f, trackY - trackHeight / 2f),
            size = Size(size.width, trackHeight),
            cornerRadius = CornerRadius(trackHeight, trackHeight)
          )
          val fillW = (size.width * progress).coerceIn(0f, size.width)
          drawRoundRect(
            color = crispWhite,
            topLeft = Offset(0f, trackY - trackHeight / 2f),
            size = Size(fillW, trackHeight),
            cornerRadius = CornerRadius(trackHeight, trackHeight)
          )
          // Crisp rectangular editorial playhead tick
          drawRoundRect(
            color = crispWhite,
            topLeft = Offset((fillW - 2.dp.toPx()).coerceIn(0f, size.width - 4.dp.toPx()), 0f),
            size = Size(4.dp.toPx(), size.height),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      // Minimal Monochrome Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) crispWhite else mutedSlate.copy(alpha = 0.65f)
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
          Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = "Previous",
            tint = crispWhite,
            modifier = Modifier.size(32.dp)
          )
        }
        Surface(
          onClick = onPlayPause,
          shape = RoundedCornerShape(14.dp),
          color = crispWhite,
          modifier = Modifier
            .size(width = 76.dp, height = 56.dp)
            .testTag("np_editorial_play_pause")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = canvasBlack,
              modifier = Modifier.size(32.dp)
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = "Next",
            tint = crispWhite,
            modifier = Modifier.size(32.dp)
          )
        }
        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = if (repeatEnabled) crispWhite else mutedSlate.copy(alpha = 0.65f)
          )
        }
      }

      Spacer(Modifier.height(14.dp))
      HorizontalDivider(color = hairline, thickness = 1.dp)
      Spacer(Modifier.height(6.dp))

      ExtraSkinBottomUtilityBar(
        tintColor = mutedSlate,
        onOpenQueue = onOpenQueue,
        onOpenEqualizer = onOpenEqualizer,
        onOpenDetails = onOpenDetails
      )
    }
  }
}

@Composable
private fun ExtraSkinTopHeader(
  showLyrics: Boolean,
  accentColor: Color,
  pillSurface: Color,
  onToggleLyrics: (Boolean) -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onClose: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    IconButton(
      onClick = onClose,
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(pillSurface)
        .testTag("np_close_button")
    ) {
      Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
    }

    Surface(
      shape = CircleShape,
      color = pillSurface,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
      Row(modifier = Modifier.padding(3.dp)) {
        listOf(false to "Player", true to "Lyrics").forEach { (isLyricsTab, label) ->
          val selected = showLyrics == isLyricsTab
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(if (selected) accentColor.copy(alpha = 0.24f) else Color.Transparent)
              .clickable { onToggleLyrics(isLyricsTab) }
              .padding(horizontal = 16.dp, vertical = 7.dp)
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (selected) Color.White else Color.White.copy(alpha = 0.68f)
            )
          }
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      IconButton(
        onClick = onToggleSideways,
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(pillSurface)
          .testTag("np_sideways_toggle_button")
      ) {
        Icon(Icons.Rounded.ScreenRotation, contentDescription = "Sideways Mode", tint = Color.White, modifier = Modifier.size(20.dp))
      }
      IconButton(
        onClick = onOpenSkinPicker,
        modifier = Modifier
          .size(44.dp)
          .clip(CircleShape)
          .background(pillSurface)
          .testTag("np_skin_picker_button")
      ) {
        Icon(Icons.Rounded.Palette, contentDescription = "Pick Theme & Player", tint = Color.White, modifier = Modifier.size(20.dp))
      }
    }
  }
}

@Composable
private fun ExtraSkinBottomUtilityBar(
  tintColor: Color,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    TextButton(onClick = onOpenQueue, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
      Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = tintColor, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("Queue", style = MaterialTheme.typography.labelMedium, color = tintColor)
    }
    TextButton(onClick = onOpenEqualizer, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
      Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = tintColor, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("EQ", style = MaterialTheme.typography.labelMedium, color = tintColor)
    }
    TextButton(onClick = onOpenDetails, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
      Icon(Icons.Rounded.Info, contentDescription = null, tint = tintColor, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("Details", style = MaterialTheme.typography.labelMedium, color = tintColor)
    }
  }
}

private fun formatExtraSkinTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
