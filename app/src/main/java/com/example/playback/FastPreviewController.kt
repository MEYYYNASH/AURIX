package com.example.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.data.NetworkClient
import com.example.data.StreamHeaderRegistry
import com.example.data.YoutubeExtractor
import com.example.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

data class FastPreviewState(
  val songId: String? = null,
  val isLoading: Boolean = false,
  val isPlaying: Boolean = false,
  val progress: Float = 0f,
  val title: String = "",
  val artist: String = ""
)

/**
 * Isolated low-latency song preview engine.
 * Auditions 25-30s snippets from cached iTunes preview URLs, local files (chorus jump),
 * or quick stream extraction without mutating the user's active PlaybackService queue.
 */
class FastPreviewController(
  private val context: Context,
  private val scope: CoroutineScope,
  private val onRequestPauseMain: () -> Boolean,
  private val onRequestResumeMain: () -> Unit
) {
  private val _state = MutableStateFlow(FastPreviewState())
  val state: StateFlow<FastPreviewState> = _state.asStateFlow()

  private var previewPlayer: ExoPlayer? = null
  private var toggleJob: Job? = null
  private var tickerJob: Job? = null
  private var prefetchJob: Job? = null
  private var pausedMainForPreview = false

  // Maps normalized (title|artist) or songId -> resolved fast preview URL + optional start offset Ms
  private val previewUrlCache = ConcurrentHashMap<String, Pair<String, Long>>()

  fun togglePreview(song: Song) {
    val cur = _state.value
    if (cur.songId == song.id && (cur.isPlaying || cur.isLoading)) {
      stop(restoreMain = true)
      return
    }
    startPreview(song)
  }

  fun stop(restoreMain: Boolean = true) {
    toggleJob?.cancel()
    tickerJob?.cancel()
    runCatching {
      previewPlayer?.stop()
      previewPlayer?.clearMediaItems()
    }
    val shouldResume = restoreMain && pausedMainForPreview
    pausedMainForPreview = false
    _state.value = FastPreviewState()
    if (shouldResume) {
      onRequestResumeMain()
    }
  }

  fun stopForMainPlayback() {
    pausedMainForPreview = false
    stop(restoreMain = false)
  }

  fun prefetch(songs: List<Song>) {
    val candidates = songs.filter {
      it.id.isNotBlank() &&
        !isLocalSong(it) &&
        !previewUrlCache.containsKey(cacheKey(it))
    }.take(8)
    if (candidates.isEmpty()) return
    prefetchJob?.cancel()
    prefetchJob = scope.launch(Dispatchers.IO) {
      for (song in candidates) {
        if (!isActive) break
        runCatching { resolvePreviewUrl(song) }
        delay(120L)
      }
    }
  }

  private fun startPreview(song: Song) {
    toggleJob?.cancel()
    tickerJob?.cancel()
    if (!pausedMainForPreview) {
      pausedMainForPreview = onRequestPauseMain()
    }
    _state.value = FastPreviewState(
      songId = song.id,
      isLoading = true,
      isPlaying = false,
      progress = 0f,
      title = song.title,
      artist = song.artist
    )

    toggleJob = scope.launch {
      val resolved = withContext(Dispatchers.IO) {
        resolvePreviewUrl(song)
      }
      if (!isActive || _state.value.songId != song.id) return@launch
      if (resolved == null || resolved.first.isBlank()) {
        stop(restoreMain = true)
        return@launch
      }

      val (url, startPosMs) = resolved
      val player = ensurePlayer()
      runCatching {
        player.stop()
        player.clearMediaItems()
        player.volume = 0.05f
        val item = MediaItem.Builder()
          .setMediaId("preview_${song.id}")
          .setUri(Uri.parse(url))
          .build()
        player.setMediaItem(item, startPosMs.coerceAtLeast(0L))
        player.prepare()
        player.play()
      }.onFailure {
        stop(restoreMain = true)
        return@launch
      }

      // Smooth 160ms fade-in + 25s preview progress tracker
      val maxPreviewMs = 25_000L
      tickerJob = launch {
        var fadeStep = 0
        while (fadeStep < 8 && isActive) {
          fadeStep++
          runCatching { player.volume = (fadeStep / 8f).coerceIn(0.1f, 1f) }
          delay(20L)
        }
        val startedAt = System.currentTimeMillis()
        while (isActive && _state.value.songId == song.id) {
          val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(0L)
          val p = (elapsed.toFloat() / maxPreviewMs.toFloat()).coerceIn(0f, 1f)
          val playingNow = player.isPlaying || player.playbackState == Player.STATE_BUFFERING
          _state.update {
            it.copy(
              isLoading = player.playbackState == Player.STATE_BUFFERING,
              isPlaying = player.isPlaying,
              progress = p
            )
          }
          if (player.playbackState == Player.STATE_ENDED || elapsed >= maxPreviewMs) {
            stop(restoreMain = true)
            break
          }
          if (!playingNow && elapsed > 4_000L) {
            stop(restoreMain = true)
            break
          }
          delay(60L)
        }
      }
    }
  }

  private suspend fun resolvePreviewUrl(song: Song): Pair<String, Long>? {
    val key = cacheKey(song)
    previewUrlCache[key]?.let { return it }

    // 1. Local files jump directly near the chorus (~25% into the track)
    if (isLocalSong(song) && song.streamUrl.isNotBlank()) {
      val durMs = (song.durationSeconds * 1000L).coerceAtLeast(0L)
      val chorusStart = if (durMs > 45_000L) (durMs * 0.25).toLong() else 0L
      return (song.streamUrl to chorusStart).also { previewUrlCache[key] = it }
    }

    // 2. Direct non-watch playable HTTP stream (e.g. already resolved or iTunes preview)
    val urlLower = song.streamUrl.lowercase()
    if (
      song.streamUrl.startsWith("http", ignoreCase = true) &&
      !urlLower.contains("youtube.com/watch") &&
      !urlLower.contains("youtu.be/")
    ) {
      val chorusStart = if (urlLower.contains("mzstatic.com")) 0L else {
        val durMs = (song.durationSeconds * 1000L).coerceAtLeast(0L)
        if (durMs > 45_000L) (durMs * 0.22).toLong() else 0L
      }
      return (song.streamUrl to chorusStart).also { previewUrlCache[key] = it }
    }

    // 3. Fast iTunes 30-second AAC preview lookup (<250ms, tiny CDN file)
    val cleanQuery = "${song.title} ${song.artist}"
      .replace(Regex("\\(.*?\\)|\\[.*?]"), " ")
      .replace(Regex("\\s+"), " ")
      .trim()
    if (cleanQuery.isNotBlank()) {
      val itunesHits = runCatching {
        NetworkClient.itunesApi.searchTracks(term = cleanQuery, limit = 4, country = "US").results
      }.getOrNull().orEmpty()
      val matchedPreview = itunesHits.firstOrNull { !it.previewUrl.isNullOrBlank() }?.previewUrl
      if (!matchedPreview.isNullOrBlank()) {
        return (matchedPreview to 0L).also { previewUrlCache[key] = it }
      }
    }

    // 4. Fallback to YouTube audio format extraction starting at chorus
    val videoId = extractYoutubeVideoId(song) ?: return null
    val extracted = runCatching { YoutubeExtractor.extractFullAudio(videoId) }.getOrNull() ?: return null
    val bestFmt = extracted.audioFormats.minByOrNull { fmt ->
      fmt.qualityLabel.filter { it.isDigit() }.toIntOrNull() ?: 128
    } ?: extracted.audioFormats.firstOrNull()
      ?: return null
    StreamHeaderRegistry.register(bestFmt.streamUrl, bestFmt.requiredUserAgent)
    val durMs = (extracted.durationSeconds.takeIf { it > 0L } ?: bestFmt.durationSeconds) * 1000L
    val chorusStart = if (durMs > 45_000L) (durMs * 0.25).toLong() else 0L
    return (bestFmt.streamUrl to chorusStart).also { previewUrlCache[key] = it }
  }

  private fun isLocalSong(song: Song): Boolean {
    return song.source == "Local" ||
      song.source == "Imported" ||
      song.source == "Downloaded" ||
      song.streamUrl.startsWith("content://", ignoreCase = true) ||
      song.streamUrl.startsWith("file://", ignoreCase = true)
  }

  private fun extractYoutubeVideoId(song: Song): String? {
    val idClean = song.id.removePrefix("yt_").removePrefix("yt:")
    if (idClean.length == 11 && !idClean.contains(' ')) return idClean
    val m = Regex("(?:v=|youtu\\.be/|/shorts/)([A-Za-z0-9_-]{11})").find(song.streamUrl)
    return m?.groupValues?.getOrNull(1)
  }

  private fun cacheKey(song: Song): String {
    return "${song.title.trim().lowercase()}|${song.artist.trim().lowercase()}|${song.id}"
  }

  private fun ensurePlayer(): ExoPlayer {
    previewPlayer?.let { return it }
    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(8_000)
      .setReadTimeoutMs(12_000)
    val upstream = DefaultDataSource.Factory(context, httpFactory)
    val resolving = ResolvingDataSource.Factory(upstream) { dataSpec ->
      val url = dataSpec.uri.toString()
      val ua = StreamHeaderRegistry.resolveUserAgent(url)
      if (!ua.isNullOrBlank()) dataSpec.withAdditionalHeaders(mapOf("User-Agent" to ua)) else dataSpec
    }
    return ExoPlayer.Builder(context)
      .setMediaSourceFactory(DefaultMediaSourceFactory(resolving))
      .setAudioAttributes(
        AudioAttributes.Builder()
          .setUsage(C.USAGE_MEDIA)
          .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
          .build(),
        false
      )
      .build()
      .also { previewPlayer = it }
  }

  fun release() {
    toggleJob?.cancel()
    tickerJob?.cancel()
    prefetchJob?.cancel()
    runCatching { previewPlayer?.release() }
    previewPlayer = null
  }
}
