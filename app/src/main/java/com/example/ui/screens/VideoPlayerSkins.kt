package com.example.ui.screens

import android.content.Context
import android.graphics.Matrix
import android.net.Uri
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
import com.example.R
import com.example.data.StreamHeaderRegistry
import com.example.data.YoutubeExtractor
import com.example.lyrics.LyricsAnimationStyle
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.image.AurixImagePipeline
import com.example.ui.image.rememberCrispArtworkRequest
import com.example.ui.theme.HeartRed
import com.example.ui.theme.KhmerLyricsFont
import com.example.ui.theme.rememberKhmerLyricsText
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToLong

private const val PREF_VIDEO_SKINS = "aurix_video_skin_prefs"
private const val KEY_SHARED_PICKED_VIDEO_URI = "shared_picked_video_uri"

fun Song.hasPlayableVideoStream(): Boolean {
  val url = streamUrl.trim()
  if (url.isBlank()) return false
  val lower = url.lowercase()
  return lower.endsWith(".mp4") ||
    lower.contains(".mp4?") ||
    id.lowercase().endsWith(".mp4") ||
    StreamHeaderRegistry.isVideoUrl(url)
}

fun resolveSongVideoUri(song: Song, customVideoUri: Uri?): Pair<Uri?, Boolean> {
  if (song.hasPlayableVideoStream()) {
    return runCatching { Uri.parse(song.streamUrl) }.getOrNull() to true
  }
  if (customVideoUri != null) {
    return customVideoUri to false
  }
  return null to false
}

/**
 * Muted ExoPlayer video surface strictly synchronized to PlaybackService's audio clock.
 * Handles both local downloaded `.mp4` files and remote TikTok MP4 CDN URLs with header resolution,
 * preserves video aspect ratio (Crop or Fit) via TextureView transform matrix, and obeys playbackSpeed.
 */
@OptIn(UnstableApi::class)
@Composable
fun AurixSyncedVideoPlayerSurface(
  videoUri: Uri,
  isTrackVideo: Boolean,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long,
  playbackSpeed: Float = 1f,
  cropToFill: Boolean = true,
  modifier: Modifier = Modifier,
  onFirstFrameRendered: () -> Unit = {}
) {
  val context = LocalContext.current
  var videoWidth by remember(videoUri) { mutableIntStateOf(0) }
  var videoHeight by remember(videoUri) { mutableIntStateOf(0) }
  var textureRef by remember { mutableStateOf<TextureView?>(null) }

  val exoPlayer = remember(context, videoUri) {
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(15_000)
      .setReadTimeoutMs(25_000)
    val upstreamFactory = DefaultDataSource.Factory(context, httpFactory)
    val resolvingFactory = ResolvingDataSource.Factory(upstreamFactory) { dataSpec ->
      runCatching {
        val url = dataSpec.uri.toString()
        val ua = StreamHeaderRegistry.resolveUserAgent(url)
          ?: YoutubeExtractor.inferPrimaryUserAgentForUrl(url)
        val referer = StreamHeaderRegistry.resolveReferer(url)
        if (!ua.isNullOrBlank() || !referer.isNullOrBlank()) {
          val headers = buildMap {
            if (!ua.isNullOrBlank()) put("User-Agent", ua)
            if (!referer.isNullOrBlank()) put("Referer", referer)
            put("Accept", "*/*")
          }
          dataSpec.withAdditionalHeaders(headers)
        } else {
          dataSpec
        }
      }.getOrDefault(dataSpec)
    }

    ExoPlayer.Builder(context)
      .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
      .build()
      .apply {
        volume = 0f
        setMediaItem(MediaItem.fromUri(videoUri))
        prepare()
      }
  }

  LaunchedEffect(exoPlayer, isTrackVideo) {
    exoPlayer.repeatMode = if (isTrackVideo) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ALL
  }

  LaunchedEffect(exoPlayer, isPlaying) {
    exoPlayer.playWhenReady = isPlaying
  }

  LaunchedEffect(exoPlayer, playbackSpeed) {
    exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f))
  }

  // Sync to PlaybackService audio clock
  LaunchedEffect(exoPlayer, videoUri, isTrackVideo, isPlaying) {
    if (isTrackVideo) {
      val initialTarget = positionProvider().coerceAtLeast(0L)
      if (abs(exoPlayer.currentPosition - initialTarget) > 250L) {
        exoPlayer.seekTo(initialTarget)
      }
    }
    while (true) {
      if (isTrackVideo) {
        val targetPos = positionProvider().coerceAtLeast(0L)
        val drift = abs(exoPlayer.currentPosition - targetPos)
        if (drift > 300L) {
          exoPlayer.seekTo(targetPos)
        }
      }
      delay(if (isPlaying) 240L else 500L)
    }
  }

  // Immediate scrub preview while paused
  LaunchedEffect(exoPlayer, currentPositionMs, isPlaying, isTrackVideo) {
    if (isTrackVideo && !isPlaying) {
      if (abs(exoPlayer.currentPosition - currentPositionMs) > 200L) {
        exoPlayer.seekTo(currentPositionMs.coerceAtLeast(0L))
      }
    }
  }

  DisposableEffect(exoPlayer) {
    val listener = object : Player.Listener {
      override fun onVideoSizeChanged(videoSize: VideoSize) {
        videoWidth = videoSize.width
        videoHeight = videoSize.height
        textureRef?.let { tv ->
          applyVideoAspectTransform(tv, videoSize.width, videoSize.height, cropToFill)
        }
      }

      override fun onRenderedFirstFrame() {
        onFirstFrameRendered()
      }
    }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      exoPlayer.release()
    }
  }

  LaunchedEffect(textureRef, videoWidth, videoHeight, cropToFill) {
    textureRef?.let { tv ->
      applyVideoAspectTransform(tv, videoWidth, videoHeight, cropToFill)
    }
  }

  AndroidView(
    factory = { ctx ->
      TextureView(ctx).apply {
        isOpaque = false
        textureRef = this
        exoPlayer.setVideoTextureView(this)
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
          applyVideoAspectTransform(this, videoWidth, videoHeight, cropToFill)
        }
      }
    },
    update = { tv ->
      textureRef = tv
      exoPlayer.setVideoTextureView(tv)
      applyVideoAspectTransform(tv, videoWidth, videoHeight, cropToFill)
    },
    modifier = modifier
  )
}

private fun applyVideoAspectTransform(
  view: TextureView,
  videoW: Int,
  videoH: Int,
  cropToFill: Boolean
) {
  val viewW = view.width.toFloat()
  val viewH = view.height.toFloat()
  if (viewW <= 0f || viewH <= 0f || videoW <= 0 || videoH <= 0) return

  val videoAspect = videoW.toFloat() / videoH.toFloat()
  val viewAspect = viewW / viewH
  val scaleX: Float
  val scaleY: Float

  if (cropToFill) {
    if (videoAspect > viewAspect) {
      scaleX = videoAspect / viewAspect
      scaleY = 1f
    } else {
      scaleX = 1f
      scaleY = viewAspect / videoAspect
    }
  } else {
    if (videoAspect > viewAspect) {
      scaleX = 1f
      scaleY = viewAspect / videoAspect
    } else {
      scaleX = videoAspect / viewAspect
      scaleY = 1f
    }
  }

  val matrix = Matrix().apply {
    setScale(scaleX, scaleY, viewW * 0.5f, viewH * 0.5f)
  }
  view.setTransform(matrix)
}

/**
 * VIDEO THEME #1: THEATER CINEMA (16:9 Widescreen Video Stage + Live Subtitle Lyrics)
 */
@Composable
fun TheaterCinemaPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  playbackSpeed: Float,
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
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val prefs = remember(context) { context.getSharedPreferences(PREF_VIDEO_SKINS, Context.MODE_PRIVATE) }
  var pickedVideoUri by remember {
    val saved = prefs.getString(KEY_SHARED_PICKED_VIDEO_URI, null)?.takeIf { it.isNotBlank() }
    mutableStateOf(saved?.let { Uri.parse(it) })
  }
  var cropToFill by remember { mutableStateOf(false) }

  val videoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      pickedVideoUri = uri
      prefs.edit().putString(KEY_SHARED_PICKED_VIDEO_URI, uri.toString()).apply()
    }
  }

  val (effectiveVideoUri, isTrackVideo) = remember(song.id, song.streamUrl, song.source, pickedVideoUri) {
    resolveSongVideoUri(song, pickedVideoUri)
  }

  var livePosMs by remember(song.id) { mutableLongStateOf(currentPositionMs) }
  LaunchedEffect(song.id, currentPositionMs) { livePosMs = currentPositionMs }
  LaunchedEffect(isPlaying, song.id, reducedMotion) {
    if (!isPlaying || reducedMotion) return@LaunchedEffect
    while (true) {
      withFrameNanos { livePosMs = positionProvider().coerceAtLeast(0L) }
    }
  }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (livePosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
  val cinemaBlue = Color(0xFF60A5FA)
  val syncedLines = lyricsResult?.synced
  val activeLyricIndex = remember(syncedLines, livePosMs, lyricOffsetMs) {
    if (syncedLines.isNullOrEmpty()) -1
    else {
      val pos = (livePosMs + lyricOffsetMs).coerceAtLeast(0L)
      var idx = -1
      for (i in syncedLines.indices) {
        if (syncedLines[i].timestampMs <= pos) idx = i else break
      }
      idx
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF04060B))
      .pointerInput(Unit) {
        var totalY = 0f
        detectVerticalDragGestures(
          onDragStart = { totalY = 0f },
          onVerticalDrag = { _, d -> totalY += d },
          onDragEnd = { if (totalY > 150f) onClose() }
        )
      }
      .testTag("np_skin_theater_cinema_root")
  ) {
    if (dynamicBg) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(c1.copy(alpha = 0.24f), c2.copy(alpha = 0.10f), Color.Transparent)
            )
          )
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 20.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Cinema Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .testTag("np_close_button")
        ) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
        }

        Surface(
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
        ) {
          Row(modifier = Modifier.padding(3.dp)) {
            listOf(false to "Cinema", true to "Lyrics").forEach { (lyricsTab, label) ->
              val selected = showLyrics == lyricsTab
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(if (selected) cinemaBlue.copy(alpha = 0.28f) else Color.Transparent)
                  .clickable { onToggleLyrics(lyricsTab) }
                  .padding(horizontal = 16.dp, vertical = 7.dp)
              ) {
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
                )
              }
            }
          }
        }

        IconButton(
          onClick = onOpenSkinPicker,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .testTag("np_skin_picker_button")
        ) {
          Icon(Icons.Rounded.Palette, contentDescription = "Player Themes", tint = Color.White, modifier = Modifier.size(20.dp))
        }
      }

      if (showLyrics) {
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = livePosMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.THEATER_CINEMA,
          glowColor = cinemaBlue,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          lyricsAnimationStyle = lyricsAnimationStyle,
          khmerTranslationState = khmerTranslationState,
          onToggleKhmerTranslation = onToggleKhmerTranslation,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(vertical = 10.dp)
        )
      } else {
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          verticalArrangement = Arrangement.Center,
          horizontalAlignment = Alignment.CenterHorizontally
        ) {
          // Ambient Glow behind 16:9 Cinema Frame
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .aspectRatio(16f / 9f)
              .clip(RoundedCornerShape(18.dp))
              .background(Color(0xFF0A0E17))
              .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
          ) {
            if (effectiveVideoUri != null) {
              AurixSyncedVideoPlayerSurface(
                videoUri = effectiveVideoUri,
                isTrackVideo = isTrackVideo,
                isPlaying = isPlaying,
                currentPositionMs = currentPositionMs,
                positionProvider = positionProvider,
                playbackSpeed = playbackSpeed,
                cropToFill = cropToFill,
                modifier = Modifier.fillMaxSize()
              )
            } else {
              SongArtwork(
                song = song,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 18.dp,
                iconSize = 64.dp
              )
            }

            // Cinema HUD top-left pill
            Surface(
              shape = CircleShape,
              color = Color.Black.copy(alpha = 0.62f),
              border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.22f)),
              modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Movie,
                  contentDescription = null,
                  tint = if (effectiveVideoUri != null) cinemaBlue else Color.White.copy(alpha = 0.72f),
                  modifier = Modifier.size(13.dp)
                )
                Text(
                  text = when {
                    isTrackVideo -> "MP4 VIDEO"
                    pickedVideoUri != null -> "CUSTOM VIDEO"
                    else -> "16:9 CINEMA"
                  },
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                  ),
                  color = Color.White
                )
              }
            }

            // Aspect toggle + Pick Video button on top-right
            Row(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              if (effectiveVideoUri != null) {
                IconButton(
                  onClick = { cropToFill = !cropToFill },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                ) {
                  Icon(
                    imageVector = Icons.Rounded.AspectRatio,
                    contentDescription = if (cropToFill) "Fit Frame" else "Fill Frame",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
              if (!isTrackVideo) {
                IconButton(
                  onClick = {
                    if (pickedVideoUri != null) {
                      pickedVideoUri = null
                      prefs.edit().remove(KEY_SHARED_PICKED_VIDEO_URI).apply()
                    } else {
                      videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                    }
                  },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.56f))
                ) {
                  Icon(
                    imageVector = if (pickedVideoUri != null) Icons.Rounded.Close else Icons.Rounded.VideoLibrary,
                    contentDescription = if (pickedVideoUri != null) "Clear Video" else "Pick Video",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(16.dp))

          // Subtitle-Style Live Lyric Strip beneath cinema screen
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.06f),
            border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onToggleLyrics(true) }
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              val activeLine = syncedLines?.getOrNull(activeLyricIndex)
              val nextLine = syncedLines?.getOrNull(activeLyricIndex + 1)
              val khmerLine = if (activeLyricIndex >= 0) {
                khmerTranslationState.translationsByLineIndex[activeLyricIndex]
              } else null
              if (activeLine != null) {
                Text(
                  text = rememberKhmerLyricsText(
                    text = activeLine.text,
                    khmerLyricsFont = khmerLyricsFont,
                    baseFontSize = 16.sp,
                    isBold = true
                  ),
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                  ),
                  color = Color.White,
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
                if (khmerTranslationState.enabled && !khmerLine.isNullOrBlank()) {
                  Text(
                    text = rememberKhmerLyricsText(
                      text = khmerLine,
                      khmerLyricsFont = khmerLyricsFont,
                      baseFontSize = 13.sp,
                      isBold = true
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = cinemaBlue,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                  )
                } else if (nextLine != null) {
                  Text(
                    text = nextLine.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.48f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              } else {
                Text(
                  text = lyricsResult?.plain?.lineSequence()?.firstOrNull { it.isNotBlank() }
                    ?: "Tap to open synced lyrics",
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color.White.copy(alpha = 0.62f),
                  textAlign = TextAlign.Center,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }

      // Track Metadata + Heart
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.68f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(onClick = onFavorite, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else Color.White.copy(alpha = 0.80f)
          )
        }
      }

      // Timecode Scrubber
      Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
          value = progress,
          onValueChange = { frac -> onSeek((frac * safeDuration).roundToLong()) },
          colors = SliderDefaults.colors(
            thumbColor = cinemaBlue,
            activeTrackColor = cinemaBlue,
            inactiveTrackColor = Color.White.copy(alpha = 0.18f)
          )
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = formatCinemaTimeMs(livePosMs),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f)
          )
          Text(
            text = formatCinemaTimeMs(durationMs),
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.65f)
          )
        }
      }

      // Transport Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) cinemaBlue else Color.White.copy(alpha = 0.56f)
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Surface(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPlayPause()
          },
          shape = CircleShape,
          color = Color.White,
          modifier = Modifier
            .size(64.dp)
            .testTag("np_theater_play_pause")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color(0xFF04060B),
              modifier = Modifier.size(32.dp)
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(32.dp))
        }
        IconButton(onClick = onToggleRepeat, modifier = Modifier.size(48.dp)) {
          Icon(
            imageVector = Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = if (repeatEnabled) cinemaBlue else Color.White.copy(alpha = 0.56f)
          )
        }
      }

      HorizontalDivider(color = Color.White.copy(alpha = 0.12f))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        TextButton(onClick = onOpenQueue, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
          Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("Queue", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
        }
        TextButton(onClick = onToggleKhmerTranslation, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
          Icon(
            Icons.Rounded.Translate,
            contentDescription = null,
            tint = if (khmerTranslationState.enabled) cinemaBlue else Color.White.copy(alpha = 0.72f),
            modifier = Modifier.size(18.dp)
          )
          Spacer(Modifier.width(5.dp))
          Text(
            "ខ្មែរ",
            color = if (khmerTranslationState.enabled) cinemaBlue else Color.White.copy(alpha = 0.72f),
            style = MaterialTheme.typography.labelMedium
          )
        }
        TextButton(onClick = onOpenEqualizer, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
          Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("EQ", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
        }
        TextButton(onClick = onOpenDetails, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
          Icon(Icons.Rounded.Info, contentDescription = null, tint = Color.White.copy(alpha = 0.72f), modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("Details", color = Color.White.copy(alpha = 0.72f), style = MaterialTheme.typography.labelMedium)
        }
      }
    }
  }
}

/**
 * VIDEO THEME #2: REELS STAGE (Full-Bleed 9:16 Vertical TikTok-Native Video Stage + Floating Controls)
 */
@Composable
fun ReelsVerticalPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  playbackSpeed: Float,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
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
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val prefs = remember(context) { context.getSharedPreferences(PREF_VIDEO_SKINS, Context.MODE_PRIVATE) }
  var pickedVideoUri by remember {
    val saved = prefs.getString(KEY_SHARED_PICKED_VIDEO_URI, null)?.takeIf { it.isNotBlank() }
    mutableStateOf(saved?.let { Uri.parse(it) })
  }
  var showFullLyrics by remember { mutableStateOf(false) }

  val videoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          uri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      pickedVideoUri = uri
      prefs.edit().putString(KEY_SHARED_PICKED_VIDEO_URI, uri.toString()).apply()
    }
  }

  val (effectiveVideoUri, isTrackVideo) = remember(song.id, song.streamUrl, song.source, pickedVideoUri) {
    resolveSongVideoUri(song, pickedVideoUri)
  }

  var livePosMs by remember(song.id) { mutableLongStateOf(currentPositionMs) }
  LaunchedEffect(song.id, currentPositionMs) { livePosMs = currentPositionMs }
  LaunchedEffect(isPlaying, song.id, reducedMotion) {
    if (!isPlaying || reducedMotion) return@LaunchedEffect
    while (true) {
      withFrameNanos { livePosMs = positionProvider().coerceAtLeast(0L) }
    }
  }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (livePosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
  val reelsRose = Color(0xFFFF4D6D)
  val syncedLines = lyricsResult?.synced
  val activeLyricIndex = remember(syncedLines, livePosMs, lyricOffsetMs) {
    if (syncedLines.isNullOrEmpty()) -1
    else {
      val pos = (livePosMs + lyricOffsetMs).coerceAtLeast(0L)
      var idx = -1
      for (i in syncedLines.indices) {
        if (syncedLines[i].timestampMs <= pos) idx = i else break
      }
      idx
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF07070B))
      .pointerInput(Unit) {
        var totalY = 0f
        detectVerticalDragGestures(
          onDragStart = { totalY = 0f },
          onVerticalDrag = { _, d -> totalY += d },
          onDragEnd = { if (totalY > 150f) onClose() }
        )
      }
      .pointerInput(onPlayPause) {
        detectTapGestures(
          onDoubleTap = { onFavorite() },
          onTap = { onPlayPause() }
        )
      }
      .testTag("np_skin_reels_vertical_root")
  ) {
    // Edge-to-edge full-screen video or artwork stage
    if (effectiveVideoUri != null) {
      AurixSyncedVideoPlayerSurface(
        videoUri = effectiveVideoUri,
        isTrackVideo = isTrackVideo,
        isPlaying = isPlaying,
        currentPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        playbackSpeed = playbackSpeed,
        cropToFill = true,
        modifier = Modifier.fillMaxSize()
      )
    } else {
      val artReq = rememberCrispArtworkRequest(model = song.artworkUrl)
      AsyncImage(
        model = artReq,
        contentDescription = song.title,
        contentScale = ContentScale.Crop,
        filterQuality = AurixImagePipeline.ARTWORK_FILTER_QUALITY,
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { alpha = 0.85f }
      )
    }

    // Legibility gradient scrims
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.56f),
            0.22f to Color.Transparent,
            0.62f to Color.Transparent,
            0.84f to Color.Black.copy(alpha = 0.72f),
            1.0f to Color.Black.copy(alpha = 0.92f)
          )
        )
    )

    if (showFullLyrics) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(Color.Black.copy(alpha = 0.62f))
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // Top Reels Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .testTag("np_close_button")
        ) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
        }

        Surface(
          onClick = {
            if (!isTrackVideo) {
              if (pickedVideoUri != null) {
                pickedVideoUri = null
                prefs.edit().remove(KEY_SHARED_PICKED_VIDEO_URI).apply()
              } else {
                videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
              }
            }
          },
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = if (effectiveVideoUri != null) Icons.Rounded.Movie else Icons.Rounded.VideoLibrary,
              contentDescription = null,
              tint = if (effectiveVideoUri != null) reelsRose else Color.White,
              modifier = Modifier.size(16.dp)
            )
            Text(
              text = when {
                isTrackVideo -> "REELS · MP4 VIDEO"
                pickedVideoUri != null -> "REELS · CLEAR VIDEO"
                else -> "ADD VIDEO BG"
              },
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp
              ),
              color = Color.White
            )
          }
        }

        IconButton(
          onClick = onOpenSkinPicker,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(44.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.42f))
            .testTag("np_skin_picker_button")
        ) {
          Icon(Icons.Rounded.Palette, contentDescription = "Themes", tint = Color.White, modifier = Modifier.size(20.dp))
        }
      }

      if (showFullLyrics) {
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = livePosMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.REELS_VERTICAL,
          glowColor = reelsRose,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          lyricsAnimationStyle = lyricsAnimationStyle,
          khmerTranslationState = khmerTranslationState,
          onToggleKhmerTranslation = onToggleKhmerTranslation,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(vertical = 8.dp)
        )
      } else {
        // Bottom-aligned metadata + floating vertical action column
        Row(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .padding(bottom = 12.dp),
          verticalAlignment = Alignment.Bottom,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          // Left: Floating Subtitle Capsule + Title/Artist
          Column(
            modifier = Modifier
              .weight(1f)
              .padding(end = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            val activeLine = syncedLines?.getOrNull(activeLyricIndex)
            val khmerLine = if (activeLyricIndex >= 0) {
              khmerTranslationState.translationsByLineIndex[activeLyricIndex]
            } else null
            if (activeLine != null) {
              Surface(
                onClick = { showFullLyrics = true },
                shape = RoundedCornerShape(14.dp),
                color = Color.Black.copy(alpha = 0.44f),
                border = BorderStroke(0.7.dp, Color.White.copy(alpha = 0.18f))
              ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
                  Text(
                    text = rememberKhmerLyricsText(
                      text = activeLine.text,
                      khmerLyricsFont = khmerLyricsFont,
                      baseFontSize = 14.sp,
                      isBold = true
                    ),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                  )
                  if (khmerTranslationState.enabled && !khmerLine.isNullOrBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                      text = rememberKhmerLyricsText(
                        text = khmerLine,
                        khmerLyricsFont = khmerLyricsFont,
                        baseFontSize = 12.sp,
                        isBold = true
                      ),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = Color(0xFFFFB3C1),
                      maxLines = 2,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Text(
                text = song.title,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "@${song.artist}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White.copy(alpha = 0.84f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // Right: Vertical TikTok-Style Quick Action Rail (>=48dp touch targets)
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            ReelsSideActionButton(
              icon = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              label = "Love",
              tint = if (song.isFavorite) reelsRose else Color.White,
              onClick = onFavorite
            )
            ReelsSideActionButton(
              icon = Icons.Rounded.Lyrics,
              label = "Lyrics",
              tint = if (showFullLyrics) reelsRose else Color.White,
              onClick = { showFullLyrics = !showFullLyrics }
            )
            ReelsSideActionButton(
              icon = Icons.Rounded.Translate,
              label = "ខ្មែរ",
              tint = if (khmerTranslationState.enabled) Color(0xFF67E8F9) else Color.White,
              onClick = onToggleKhmerTranslation
            )
            ReelsSideActionButton(
              icon = Icons.Rounded.QueueMusic,
              label = "Queue",
              tint = Color.White,
              onClick = onOpenQueue
            )
            ReelsSideActionButton(
              icon = Icons.Rounded.Equalizer,
              label = "EQ",
              tint = Color.White,
              onClick = onOpenEqualizer
            )
            ReelsSideActionButton(
              icon = Icons.Rounded.Info,
              label = "Info",
              tint = Color.White,
              onClick = onOpenDetails
            )
          }
        }
      }

      // Slim Reels Transport & Scrubber Capsule
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Slider(
          value = progress,
          onValueChange = { frac -> onSeek((frac * safeDuration).roundToLong()) },
          colors = SliderDefaults.colors(
            thumbColor = reelsRose,
            activeTrackColor = reelsRose,
            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
          ),
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "${formatCinemaTimeMs(livePosMs)} / ${formatCinemaTimeMs(durationMs)}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White.copy(alpha = 0.78f)
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            IconButton(onClick = onToggleShuffle, modifier = Modifier.size(48.dp)) {
              Icon(
                Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) reelsRose else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
              )
            }
            IconButton(onClick = onPrevious, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Surface(
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onPlayPause()
              },
              shape = CircleShape,
              color = reelsRose,
              modifier = Modifier
                .size(50.dp)
                .testTag("np_reels_play_pause")
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = Color.White,
                  modifier = Modifier.size(26.dp)
                )
              }
            }
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) {
              Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(26.dp))
            }
            IconButton(onClick = onToggleRepeat, modifier = Modifier.size(48.dp)) {
              Icon(
                Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatEnabled) reelsRose else Color.White.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ReelsSideActionButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit
) {
  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(14.dp))
      .clickable { onClick() }
      .padding(horizontal = 6.dp, vertical = 4.dp)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.42f))
        .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
    ) {
      Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(21.dp))
    }
    Spacer(Modifier.height(2.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold),
      color = Color.White.copy(alpha = 0.90f)
    )
  }
}

private fun formatCinemaTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
