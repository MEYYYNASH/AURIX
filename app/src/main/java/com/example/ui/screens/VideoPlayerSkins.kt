package com.example.ui.screens

import android.content.Context
import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import android.view.TextureView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import coil.compose.AsyncImage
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
import java.io.File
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

@OptIn(UnstableApi::class)
private object AurixVideoMediaCache {
  @Volatile
  private var cache: SimpleCache? = null

  fun get(context: Context): SimpleCache {
    return cache ?: synchronized(this) {
      cache ?: run {
        val appCtx = context.applicationContext
        val dir = File(appCtx.cacheDir, "aurix_video_stream_cache").apply {
          if (!exists()) mkdirs()
        }
        val evictor = LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L)
        val dbProvider = StandaloneDatabaseProvider(appCtx)
        SimpleCache(dir, evictor, dbProvider).also { cache = it }
      }
    }
  }
}

private class AurixAspectTextureView(context: Context) : TextureView(context) {
  var attachedPlayer: ExoPlayer? = null
  private var lastVideoW = 0
  private var lastVideoH = 0
  private var lastViewW = 0
  private var lastViewH = 0
  private var lastCrop = false

  fun applyTransformIfNeeded(videoW: Int, videoH: Int, cropToFill: Boolean) {
    val viewW = width
    val viewH = height
    if (viewW <= 0 || viewH <= 0 || videoW <= 0 || videoH <= 0) return
    if (
      videoW == lastVideoW &&
      videoH == lastVideoH &&
      viewW == lastViewW &&
      viewH == lastViewH &&
      cropToFill == lastCrop
    ) {
      return
    }
    lastVideoW = videoW
    lastVideoH = videoH
    lastViewW = viewW
    lastViewH = viewH
    lastCrop = cropToFill

    val videoAspect = videoW.toFloat() / videoH.toFloat()
    val viewAspect = viewW.toFloat() / viewH.toFloat()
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
    setTransform(matrix)
  }
}

/**
 * Muted ExoPlayer video surface strictly synchronized to PlaybackService's audio clock.
 * Features:
 * - Shared 150 MB disk SimpleCache for remote TikTok/CDN MP4s (instant re-buffering & looping)
 * - Fast-start LoadControl (<350ms playback start) with hardware decoder fallback
 * - Disabled audio & subtitle tracks so PlaybackService keeps exclusive audio decoder resources
 * - Two-stage AV sync (gentle +/-4..8% cadence nudge for small drift, cooldown-guarded seek for jumps)
 * - Zero-thrash TextureView transform caching so parent recompositions never invalidate the GPU surface
 */
@OptIn(UnstableApi::class)
@Composable
fun AurixSyncedVideoPlayerSurface(
  videoUri: Uri,
  isTrackVideo: Boolean,
  isPlaying: Boolean,
  currentPositionMs: Long = 0L,
  positionProvider: () -> Long,
  playbackSpeed: Float = 1f,
  cropToFill: Boolean = true,
  modifier: Modifier = Modifier,
  onFirstFrameRendered: () -> Unit = {}
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  val latestIsPlaying by rememberUpdatedState(isPlaying)
  val latestBaseSpeed by rememberUpdatedState(playbackSpeed.coerceIn(0.5f, 2.0f))
  val latestIsTrackVideo by rememberUpdatedState(isTrackVideo)
  val latestPositionProvider by rememberUpdatedState(positionProvider)
  val latestOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)

  var isLifecycleStarted by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> isLifecycleStarted = true
        Lifecycle.Event.ON_STOP -> isLifecycleStarted = false
        else -> Unit
      }
    }
    isLifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  var videoWidth by remember(videoUri) { mutableIntStateOf(0) }
  var videoHeight by remember(videoUri) { mutableIntStateOf(0) }
  var firstFrameReady by remember(videoUri) { mutableStateOf(false) }
  var textureRef by remember { mutableStateOf<AurixAspectTextureView?>(null) }

  val exoPlayer = remember(context, videoUri) {
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(12_000)
      .setReadTimeoutMs(20_000)
    val resolvingHttpFactory = ResolvingDataSource.Factory(httpFactory) { dataSpec ->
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
    val cachedHttpFactory = CacheDataSource.Factory()
      .setCache(AurixVideoMediaCache.get(context))
      .setUpstreamDataSourceFactory(resolvingHttpFactory)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    val dataSourceFactory = DefaultDataSource.Factory(context, cachedHttpFactory)

    val renderersFactory = DefaultRenderersFactory(context)
      .setEnableDecoderFallback(true)
    val loadControl = DefaultLoadControl.Builder()
      .setBufferDurationsMs(
        /* minBufferMs = */ 12_000,
        /* maxBufferMs = */ 45_000,
        /* bufferForPlaybackMs = */ 350,
        /* bufferForPlaybackAfterRebufferMs = */ 800
      )
      .setPrioritizeTimeOverSizeThresholds(true)
      .build()

    ExoPlayer.Builder(context, renderersFactory)
      .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
      .setLoadControl(loadControl)
      .build()
      .apply {
        volume = 0f
        videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
        videoChangeFrameRateStrategy = C.VIDEO_CHANGE_FRAME_RATE_STRATEGY_OFF
        trackSelectionParameters = trackSelectionParameters
          .buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, true)
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
          .build()
        setSeekParameters(SeekParameters.CLOSEST_SYNC)
        setMediaItem(MediaItem.fromUri(videoUri))
        prepare()
      }
  }

  LaunchedEffect(exoPlayer, isTrackVideo) {
    exoPlayer.repeatMode = if (isTrackVideo) Player.REPEAT_MODE_OFF else Player.REPEAT_MODE_ALL
  }

  LaunchedEffect(exoPlayer, isPlaying, isLifecycleStarted) {
    exoPlayer.playWhenReady = isPlaying && isLifecycleStarted
  }

  LaunchedEffect(exoPlayer, playbackSpeed) {
    exoPlayer.playbackParameters = PlaybackParameters(playbackSpeed.coerceIn(0.5f, 2.0f))
  }

  // Broadcast-grade two-stage audio-clock synchronization without MediaCodec seek stutter
  LaunchedEffect(exoPlayer, videoUri) {
    var lastHardSeekElapsedMs = 0L
    var activeDriftRate = 1.0f
    var didInitialSync = false
    var prevTargetPos = -1L
    var lastPausedSeekTarget = Long.MIN_VALUE

    while (true) {
      val trackVideo = latestIsTrackVideo
      val playing = latestIsPlaying && isLifecycleStarted
      val baseSpeed = latestBaseSpeed
      val ready = exoPlayer.playbackState == Player.STATE_READY && !exoPlayer.isLoading

      if (trackVideo) {
        val rawTarget = latestPositionProvider().coerceAtLeast(0L)
        val videoDur = exoPlayer.duration
        val clampedTarget = if (videoDur > 0L) rawTarget.coerceIn(0L, videoDur) else rawTarget
        val userJumped = prevTargetPos >= 0L && abs(clampedTarget - prevTargetPos) > 1200L
        prevTargetPos = clampedTarget

        if (!didInitialSync && exoPlayer.playbackState != Player.STATE_IDLE) {
          didInitialSync = true
          if (abs(exoPlayer.currentPosition - clampedTarget) > 220L) {
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            exoPlayer.seekTo(clampedTarget)
            lastHardSeekElapsedMs = SystemClock.elapsedRealtime()
          }
        } else if (playing && ready) {
          if (videoDur > 0L && rawTarget > videoDur + 350L) {
            if (exoPlayer.playWhenReady) {
              exoPlayer.playWhenReady = false
            }
          } else {
            if (!exoPlayer.playWhenReady) {
              exoPlayer.playWhenReady = true
            }
            val signedDrift = clampedTarget - exoPlayer.currentPosition
            val absDrift = abs(signedDrift)
            val nowMs = SystemClock.elapsedRealtime()

            if (absDrift > 1350L && (userJumped || (nowMs - lastHardSeekElapsedMs) > 1600L)) {
              exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
              exoPlayer.seekTo(clampedTarget)
              lastHardSeekElapsedMs = nowMs
              activeDriftRate = 1.0f
            } else if (signedDrift > 140L) {
              // Video slightly behind audio -> gently speed up without flushing hardware decoder
              activeDriftRate = if (signedDrift > 480L) 1.08f else 1.04f
            } else if (signedDrift < -140L) {
              // Video slightly ahead of audio -> gently slow down without flushing hardware decoder
              activeDriftRate = if (signedDrift < -480L) 0.92f else 0.96f
            } else if (absDrift <= 65L) {
              activeDriftRate = 1.0f
            }

            val desiredRate = (baseSpeed * activeDriftRate).coerceIn(0.5f, 2.0f)
            if (abs(exoPlayer.playbackParameters.speed - desiredRate) > 0.005f) {
              exoPlayer.playbackParameters = PlaybackParameters(desiredRate)
            }
          }
        } else if (!playing && ready) {
          activeDriftRate = 1.0f
          if (abs(exoPlayer.playbackParameters.speed - baseSpeed) > 0.005f) {
            exoPlayer.playbackParameters = PlaybackParameters(baseSpeed)
          }
          if (abs(exoPlayer.currentPosition - clampedTarget) > 180L &&
            abs(clampedTarget - lastPausedSeekTarget) > 80L
          ) {
            exoPlayer.setSeekParameters(SeekParameters.CLOSEST_SYNC)
            exoPlayer.seekTo(clampedTarget)
            lastPausedSeekTarget = clampedTarget
          }
        }
      } else {
        if (abs(exoPlayer.playbackParameters.speed - baseSpeed) > 0.005f) {
          exoPlayer.playbackParameters = PlaybackParameters(baseSpeed)
        }
      }

      delay(if (playing) 320L else 110L)
    }
  }

  DisposableEffect(exoPlayer) {
    val listener = object : Player.Listener {
      override fun onVideoSizeChanged(videoSize: VideoSize) {
        videoWidth = videoSize.width
        videoHeight = videoSize.height
        textureRef?.applyTransformIfNeeded(videoSize.width, videoSize.height, cropToFill)
      }

      override fun onRenderedFirstFrame() {
        firstFrameReady = true
        latestOnFirstFrame()
      }
    }
    exoPlayer.addListener(listener)
    onDispose {
      exoPlayer.removeListener(listener)
      textureRef?.let { tv ->
        if (tv.attachedPlayer === exoPlayer) {
          exoPlayer.clearVideoTextureView(tv)
          tv.attachedPlayer = null
        }
      }
      exoPlayer.release()
    }
  }

  LaunchedEffect(textureRef, videoWidth, videoHeight, cropToFill) {
    textureRef?.applyTransformIfNeeded(videoWidth, videoHeight, cropToFill)
  }

  val videoAlpha by animateFloatAsState(
    targetValue = if (firstFrameReady) 1f else 0f,
    animationSpec = if (firstFrameReady) tween(durationMillis = 180) else snap(),
    label = "aurix_video_first_frame_alpha"
  )

  AndroidView(
    factory = { ctx ->
      AurixAspectTextureView(ctx).apply {
        isOpaque = false
        attachedPlayer = exoPlayer
        textureRef = this
        exoPlayer.setVideoTextureView(this)
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
          applyTransformIfNeeded(videoWidth, videoHeight, cropToFill)
        }
      }
    },
    update = { tv ->
      textureRef = tv
      if (tv.attachedPlayer !== exoPlayer) {
        tv.attachedPlayer = exoPlayer
        exoPlayer.setVideoTextureView(tv)
      }
      tv.applyTransformIfNeeded(videoWidth, videoHeight, cropToFill)
    },
    onRelease = { tv ->
      if (tv.attachedPlayer === exoPlayer) {
        exoPlayer.clearVideoTextureView(tv)
        tv.attachedPlayer = null
      }
      if (textureRef === tv) {
        textureRef = null
      }
    },
    modifier = modifier.graphicsLayer { alpha = videoAlpha }
  )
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

  val safeDuration = durationMs.coerceAtLeast(1L)
  val cinemaBlue = Color(0xFF60A5FA)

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
        TheaterCinemaLiveLyricsPane(
          songId = song.id,
          isPlaying = isPlaying,
          initialPositionMs = currentPositionMs,
          positionProvider = positionProvider,
          lyricsResult = lyricsResult,
          lyricOffsetMs = lyricOffsetMs,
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

          // Subtitle-Style Live Lyric Strip beneath cinema screen (leaf-isolated position ticker)
          TheaterCinemaLiveSubtitleStrip(
            songId = song.id,
            isPlaying = isPlaying,
            initialPositionMs = currentPositionMs,
            positionProvider = positionProvider,
            lyricsResult = lyricsResult,
            lyricOffsetMs = lyricOffsetMs,
            accentColor = cinemaBlue,
            khmerLyricsFont = khmerLyricsFont,
            khmerTranslationState = khmerTranslationState,
            onOpenLyrics = { onToggleLyrics(true) }
          )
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

      // Timecode Scrubber (leaf-isolated so video stage never recomposes on progress ticks)
      TheaterCinemaLiveScrubber(
        songId = song.id,
        isPlaying = isPlaying,
        initialPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        durationMs = durationMs,
        safeDurationMs = safeDuration,
        accentColor = cinemaBlue,
        onSeek = onSeek
      )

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

  val safeDuration = durationMs.coerceAtLeast(1L)
  val reelsRose = Color(0xFFFF4D6D)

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
    // Edge-to-edge full-screen video or artwork stage (isolated from live position recompositions)
    if (effectiveVideoUri != null) {
      AurixSyncedVideoPlayerSurface(
        videoUri = effectiveVideoUri,
        isTrackVideo = isTrackVideo,
        isPlaying = isPlaying,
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
        ReelsLiveLyricsPane(
          songId = song.id,
          isPlaying = isPlaying,
          initialPositionMs = currentPositionMs,
          positionProvider = positionProvider,
          lyricsResult = lyricsResult,
          lyricOffsetMs = lyricOffsetMs,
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
            ReelsLiveSubtitleCard(
              songId = song.id,
              isPlaying = isPlaying,
              initialPositionMs = currentPositionMs,
              positionProvider = positionProvider,
              lyricsResult = lyricsResult,
              lyricOffsetMs = lyricOffsetMs,
              khmerLyricsFont = khmerLyricsFont,
              khmerTranslationState = khmerTranslationState,
              onOpenLyrics = { showFullLyrics = true }
            )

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

      // Slim Reels Transport & Scrubber Capsule (leaf-isolated position polling)
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        ReelsLiveSlider(
          songId = song.id,
          isPlaying = isPlaying,
          initialPositionMs = currentPositionMs,
          positionProvider = positionProvider,
          safeDurationMs = safeDuration,
          accentColor = reelsRose,
          onSeek = onSeek
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          ReelsLiveTimeLabel(
            songId = song.id,
            isPlaying = isPlaying,
            initialPositionMs = currentPositionMs,
            positionProvider = positionProvider,
            durationMs = durationMs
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

@Composable
private fun rememberLeafPlaybackPositionMs(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  intervalMs: Long = 100L
): Long {
  val latestProvider by rememberUpdatedState(positionProvider)
  var posMs by remember(songId) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
  LaunchedEffect(songId, isPlaying) {
    while (true) {
      val current = latestProvider().coerceAtLeast(0L)
      if (current != posMs) {
        posMs = current
      }
      delay(if (isPlaying) intervalMs else 220L)
    }
  }
  return posMs
}

@Composable
private fun TheaterCinemaLiveLyricsPane(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  glowColor: Color,
  reducedMotion: Boolean,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  onToggleKhmerTranslation: () -> Unit,
  onRetryKhmerTranslation: () -> Unit,
  modifier: Modifier = Modifier
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = if (reducedMotion) 180L else 60L
  )
  GlowingSyncedLyricsPane(
    lyricsResult = lyricsResult,
    currentPositionMs = livePosMs,
    lyricOffsetMs = lyricOffsetMs,
    skin = AurixPlayerSkin.THEATER_CINEMA,
    glowColor = glowColor,
    reducedMotion = reducedMotion,
    onLineClick = onLineClick,
    onRetryLyrics = onRetryLyrics,
    lyricsAnimationStyle = lyricsAnimationStyle,
    khmerTranslationState = khmerTranslationState,
    onToggleKhmerTranslation = onToggleKhmerTranslation,
    onRetryKhmerTranslation = onRetryKhmerTranslation,
    modifier = modifier
  )
}

@Composable
private fun TheaterCinemaLiveSubtitleStrip(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  accentColor: Color,
  khmerLyricsFont: KhmerLyricsFont,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  onOpenLyrics: () -> Unit
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = 110L
  )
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
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = Color.White.copy(alpha = 0.06f),
    border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.14f)),
    modifier = Modifier
      .fillMaxWidth()
      .clickable { onOpenLyrics() }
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
            color = accentColor,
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

@Composable
private fun TheaterCinemaLiveScrubber(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  durationMs: Long,
  safeDurationMs: Long,
  accentColor: Color,
  onSeek: (Long) -> Unit
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = 85L
  )
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  val progress = if (isDragging) {
    dragFraction
  } else {
    (livePosMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
  }
  val displayMs = if (isDragging) (dragFraction * safeDurationMs).roundToLong() else livePosMs

  Column(modifier = Modifier.fillMaxWidth()) {
    Slider(
      value = progress,
      onValueChange = { frac ->
        isDragging = true
        dragFraction = frac.coerceIn(0f, 1f)
      },
      onValueChangeFinished = {
        val target = (dragFraction * safeDurationMs).roundToLong()
        isDragging = false
        onSeek(target)
      },
      colors = SliderDefaults.colors(
        thumbColor = accentColor,
        activeTrackColor = accentColor,
        inactiveTrackColor = Color.White.copy(alpha = 0.18f)
      )
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = formatCinemaTimeMs(displayMs),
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
}

@Composable
private fun ReelsLiveLyricsPane(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  glowColor: Color,
  reducedMotion: Boolean,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  onToggleKhmerTranslation: () -> Unit,
  onRetryKhmerTranslation: () -> Unit,
  modifier: Modifier = Modifier
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = if (reducedMotion) 180L else 60L
  )
  GlowingSyncedLyricsPane(
    lyricsResult = lyricsResult,
    currentPositionMs = livePosMs,
    lyricOffsetMs = lyricOffsetMs,
    skin = AurixPlayerSkin.REELS_VERTICAL,
    glowColor = glowColor,
    reducedMotion = reducedMotion,
    onLineClick = onLineClick,
    onRetryLyrics = onRetryLyrics,
    lyricsAnimationStyle = lyricsAnimationStyle,
    khmerTranslationState = khmerTranslationState,
    onToggleKhmerTranslation = onToggleKhmerTranslation,
    onRetryKhmerTranslation = onRetryKhmerTranslation,
    modifier = modifier
  )
}

@Composable
private fun ReelsLiveSubtitleCard(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  khmerLyricsFont: KhmerLyricsFont,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  onOpenLyrics: () -> Unit
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = 110L
  )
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
  val activeLine = syncedLines?.getOrNull(activeLyricIndex)
  val khmerLine = if (activeLyricIndex >= 0) {
    khmerTranslationState.translationsByLineIndex[activeLyricIndex]
  } else null
  if (activeLine != null) {
    Surface(
      onClick = onOpenLyrics,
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
}

@Composable
private fun ReelsLiveSlider(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  safeDurationMs: Long,
  accentColor: Color,
  onSeek: (Long) -> Unit
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = 85L
  )
  var isDragging by remember { mutableStateOf(false) }
  var dragFraction by remember { mutableFloatStateOf(0f) }
  val progress = if (isDragging) {
    dragFraction
  } else {
    (livePosMs.toFloat() / safeDurationMs.toFloat()).coerceIn(0f, 1f)
  }
  Slider(
    value = progress,
    onValueChange = { frac ->
      isDragging = true
      dragFraction = frac.coerceIn(0f, 1f)
    },
    onValueChangeFinished = {
      val target = (dragFraction * safeDurationMs).roundToLong()
      isDragging = false
      onSeek(target)
    },
    colors = SliderDefaults.colors(
      thumbColor = accentColor,
      activeTrackColor = accentColor,
      inactiveTrackColor = Color.White.copy(alpha = 0.25f)
    ),
    modifier = Modifier.fillMaxWidth()
  )
}

@Composable
private fun ReelsLiveTimeLabel(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  durationMs: Long
) {
  val livePosMs = rememberLeafPlaybackPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    intervalMs = 250L
  )
  Text(
    text = "${formatCinemaTimeMs(livePosMs)} / ${formatCinemaTimeMs(durationMs)}",
    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
    color = Color.White.copy(alpha = 0.78f)
  )
}

private fun formatCinemaTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
