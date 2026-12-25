package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Environment
import com.example.model.APP_ICON_ARTWORK
import java.io.File
import com.example.model.AudioFormatOption
import com.example.model.Song
import com.example.model.YoutubeAnalysisResult
import com.example.model.YoutubeDownloadState
import com.example.recommendation.TrackMetadataClassifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

data class TrackDownloadNotificationInfo(
  val key: String,
  val title: String,
  val artist: String,
  val fraction: Float,
  val statusHint: String = ""
)

data class DownloadFeedbackEvent(
  val message: String,
  val isError: Boolean = false
)

enum class DownloadQueueStatus {
  QUEUED,
  DOWNLOADING,
  COMPLETED,
  FAILED,
  CANCELLED
}

data class DownloadQueueItem(
  val key: String,
  val songId: String,
  val batchId: String = "single",
  val song: Song,
  val status: DownloadQueueStatus = DownloadQueueStatus.QUEUED,
  val progress: Float = 0f,
  val statusHint: String = "",
  val errorMessage: String? = null,
  val updatedAtMs: Long = System.currentTimeMillis(),
  val retryAnalysis: YoutubeAnalysisResult? = null,
  val retryFormat: AudioFormatOption? = null
) {
  val isActive: Boolean
    get() = status == DownloadQueueStatus.QUEUED || status == DownloadQueueStatus.DOWNLOADING
}

object BackgroundDownloadRegistry {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val songDownloadSemaphore = Semaphore(permits = 2)
  private val queueLock = Any()
  private val queueMap = LinkedHashMap<String, DownloadQueueItem>()
  private val activeJobs = ConcurrentHashMap<String, Job>()
  private val userCancelledKeys = ConcurrentHashMap.newKeySet<String>()

  private val _queueItems = MutableStateFlow<List<DownloadQueueItem>>(emptyList())
  val queueItems: StateFlow<List<DownloadQueueItem>> = _queueItems.asStateFlow()

  private val _songDownloadProgress = MutableStateFlow<Map<String, Float>>(emptyMap())
  val songDownloadProgress: StateFlow<Map<String, Float>> = _songDownloadProgress.asStateFlow()

  private val _downloadedSongIds = MutableStateFlow<Set<String>>(emptySet())
  val downloadedSongIds: StateFlow<Set<String>> = _downloadedSongIds.asStateFlow()

  private val _activeTrackNotifications = MutableStateFlow<Map<String, TrackDownloadNotificationInfo>>(emptyMap())
  val activeTrackNotifications: StateFlow<Map<String, TrackDownloadNotificationInfo>> = _activeTrackNotifications.asStateFlow()

  // Keyed by analysis videoId so both YoutubeLinkGlassPane and YoutubeFormatPickerSheet remain synced
  private val _videoDownloadStates = MutableStateFlow<Map<String, YoutubeDownloadState>>(emptyMap())
  val videoDownloadStates: StateFlow<Map<String, YoutubeDownloadState>> = _videoDownloadStates.asStateFlow()

  private val _feedbackEvents = MutableSharedFlow<DownloadFeedbackEvent>(extraBufferCapacity = 24)
  val feedbackEvents: SharedFlow<DownloadFeedbackEvent> = _feedbackEvents.asSharedFlow()

  fun markDownloadedSongId(songId: String) {
    _downloadedSongIds.update { it + songId }
  }

  fun clearVideoDownloadState(videoId: String) {
    _videoDownloadStates.update { it - videoId }
  }

  fun hasActiveSongDownloads(): Boolean = _activeTrackNotifications.value.isNotEmpty()

  private fun publishQueueLocked() {
    val active = mutableListOf<DownloadQueueItem>()
    val failed = mutableListOf<DownloadQueueItem>()
    val done = mutableListOf<DownloadQueueItem>()
    for (item in queueMap.values) {
      when (item.status) {
        DownloadQueueStatus.DOWNLOADING,
        DownloadQueueStatus.QUEUED -> active.add(item)
        DownloadQueueStatus.FAILED -> failed.add(item)
        DownloadQueueStatus.COMPLETED,
        DownloadQueueStatus.CANCELLED -> done.add(item)
      }
    }
    _queueItems.value = active + failed + done.reversed()
  }

  private fun upsertQueueItem(item: DownloadQueueItem) {
    synchronized(queueLock) {
      queueMap[item.key] = item
      if (queueMap.size > 150) {
        val removableKeys = queueMap.values
          .filter { !it.isActive }
          .sortedBy { it.updatedAtMs }
          .take(queueMap.size - 150)
          .map { it.key }
        removableKeys.forEach { queueMap.remove(it) }
      }
      publishQueueLocked()
    }
  }

  private fun updateQueueItem(key: String, transform: (DownloadQueueItem) -> DownloadQueueItem) {
    synchronized(queueLock) {
      val existing = queueMap[key] ?: return
      queueMap[key] = transform(existing)
      publishQueueLocked()
    }
  }

  internal fun resolveYoutubeVideoId(song: Song): String? {
    if (song.id.startsWith("yt_", ignoreCase = true)) {
      val candidate = song.id.substring(3)
        .substringBefore('_')
        .substringBefore('?')
        .trim()
      if (candidate.matches(Regex("""^[A-Za-z0-9_-]{11}$"""))) {
        return candidate
      }
    }
    return YoutubeExtractor.extractVideoId(song.streamUrl)
  }

  internal fun shouldResolveViaYoutubeSearch(song: Song): Boolean {
    if (UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) return true
    if (song.streamUrl.contains("googlevideo.com", ignoreCase = true) && resolveYoutubeVideoId(song) == null) {
      return true
    }
    return false
  }

  fun isOnWifi(context: Context): Boolean {
    return runCatching {
      val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return@runCatching true
      val network = cm.activeNetwork ?: return@runCatching false
      val caps = cm.getNetworkCapabilities(network) ?: return@runCatching false
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }.getOrDefault(true)
  }

  fun computeOfflineStorageMb(context: Context): Int {
    return runCatching {
      val musicDir = context.applicationContext.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
        ?: File(context.applicationContext.filesDir, "downloads")
      if (!musicDir.exists()) return@runCatching 0
      val totalBytes = musicDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
      (totalBytes / (1024L * 1024L)).toInt().coerceAtLeast(0)
    }.getOrDefault(0)
  }

  /**
   * Batch-queues all downloadable remote tracks in a playlist/mix while honoring
   * Wi-Fi-only and offline storage cap settings. Returns number of tracks queued.
   */
  fun enqueuePlaylistDownload(
    context: Context,
    playlistTitle: String,
    tracks: List<Song>,
    wifiOnly: Boolean = false,
    storageCapMb: Int = 0
  ): Int {
    val appContext = context.applicationContext
    if (wifiOnly && !isOnWifi(appContext)) {
      _feedbackEvents.tryEmit(
        DownloadFeedbackEvent("Wi-Fi only downloads enabled — connect to Wi-Fi to download \"$playlistTitle\"", isError = true)
      )
      return 0
    }
    if (storageCapMb > 0) {
      val usedMb = computeOfflineStorageMb(appContext)
      if (usedMb >= storageCapMb) {
        _feedbackEvents.tryEmit(
          DownloadFeedbackEvent("Offline storage cap reached ($usedMb / $storageCapMb MB)", isError = true)
        )
        return 0
      }
    }

    val downloaded = _downloadedSongIds.value
    val active = _songDownloadProgress.value
    val candidates = tracks
      .distinctBy { it.id }
      .filter { song ->
        song.id !in downloaded &&
          !active.containsKey(song.id) &&
          song.streamUrl.isNotBlank() &&
          !song.streamUrl.startsWith("file://", ignoreCase = true) &&
          !song.streamUrl.startsWith("content://", ignoreCase = true)
      }

    if (candidates.isEmpty()) {
      _feedbackEvents.tryEmit(DownloadFeedbackEvent("All tracks in \"$playlistTitle\" are already offline"))
      return 0
    }

    val batchId = "playlist_${System.currentTimeMillis()}"
    candidates.forEach { song ->
      enqueueSongDownload(appContext, song, silentToast = true, batchId = batchId)
    }
    _feedbackEvents.tryEmit(
      DownloadFeedbackEvent("Queued ${candidates.size} tracks from \"$playlistTitle\" for offline download")
    )
    return candidates.size
  }

  fun enqueueSongDownload(
    context: Context,
    song: Song,
    silentToast: Boolean = false,
    batchId: String = "single",
    wifiOnly: Boolean = false,
    storageCapMb: Int = 0
  ) {
    val appContext = context.applicationContext
    if (_songDownloadProgress.value.containsKey(song.id)) return
    if (wifiOnly && !isOnWifi(appContext)) {
      if (!silentToast) {
        _feedbackEvents.tryEmit(
          DownloadFeedbackEvent("Wi-Fi only downloads enabled — connect to Wi-Fi first", isError = true)
        )
      }
      return
    }
    if (storageCapMb > 0) {
      val usedMb = computeOfflineStorageMb(appContext)
      if (usedMb >= storageCapMb) {
        if (!silentToast) {
          _feedbackEvents.tryEmit(
            DownloadFeedbackEvent("Offline storage cap reached ($usedMb / $storageCapMb MB)", isError = true)
          )
        }
        return
      }
    }

    upsertQueueItem(
      DownloadQueueItem(
        key = song.id,
        songId = song.id,
        batchId = batchId,
        song = song,
        status = DownloadQueueStatus.QUEUED,
        progress = 0.02f,
        statusHint = "Queued",
        errorMessage = null,
        updatedAtMs = System.currentTimeMillis()
      )
    )
    _songDownloadProgress.update { it + (song.id to 0.03f) }
    _activeTrackNotifications.update {
      it + (song.id to TrackDownloadNotificationInfo(song.id, song.title, song.artist, 0.03f, "Queued"))
    }
    BackgroundDownloadService.startSync(appContext)
    if (!silentToast) {
      _feedbackEvents.tryEmit(DownloadFeedbackEvent("Downloading in background: ${song.title}"))
    }

    val job = scope.launch {
      try {
        songDownloadSemaphore.withPermit {
          updateQueueItem(song.id) {
            it.copy(
              status = DownloadQueueStatus.DOWNLOADING,
              progress = it.progress.coerceAtLeast(0.05f),
              statusHint = "Connecting...",
              updatedAtMs = System.currentTimeMillis()
            )
          }
          val directYoutubeId = resolveYoutubeVideoId(song)
          val youtubeVideoId = directYoutubeId ?: if (shouldResolveViaYoutubeSearch(song)) {
            UniversalMusicLinkImporter.resolveBestYoutubeVideoForTrack(
              title = song.title,
              artist = song.artist,
              targetDurationSec = song.durationSeconds
            )?.videoId
          } else {
            null
          }

          val result = if (youtubeVideoId != null) {
            val extracted = YoutubeExtractor.extractFullAudio(youtubeVideoId)
            val initialFormat = extracted?.audioFormats?.let { fmts ->
              fmts.firstOrNull { it.extension.equals("m4a", ignoreCase = true) }
                ?: fmts.firstOrNull { it.extension.equals("mp4", ignoreCase = true) }
                ?: fmts.firstOrNull()
            }
            if (initialFormat == null) {
              Result.failure(
                IllegalStateException(
                  extracted?.extractorError ?: "Could not extract audio stream for ${song.title}"
                )
              )
            } else {
              var activeFmt: AudioFormatOption = initialFormat
              var fmtLabel = "${activeFmt.formatLabel} (${activeFmt.qualityLabel})"
              val failedClients = mutableSetOf<String>()
              val triedUrls = mutableSetOf<String>()
              var highWaterFraction = 0.05f

              suspend fun runAttempt(fmt: AudioFormatOption, label: String): Result<SavedAudioResult> {
                triedUrls.add(YoutubeExtractor.sanitizeGoogleVideoUrl(fmt.streamUrl))
                return SongDownloader.downloadFormatToApp(
                  context = appContext,
                  title = song.title,
                  artist = song.artist,
                  format = fmt
                ) { info ->
                  val clampedFraction = info.fraction.coerceAtLeast(highWaterFraction)
                  highWaterFraction = clampedFraction
                  _songDownloadProgress.update { it + (song.id to clampedFraction) }
                  _activeTrackNotifications.update { current ->
                    val existing = current[song.id]
                    if (existing != null) {
                      current + (song.id to existing.copy(fraction = clampedFraction, statusHint = label))
                    } else {
                      current
                    }
                  }
                  updateQueueItem(song.id) {
                    it.copy(
                      status = DownloadQueueStatus.DOWNLOADING,
                      progress = clampedFraction,
                      statusHint = label,
                      updatedAtMs = System.currentTimeMillis()
                    )
                  }
                }
              }

              var dlRes = runAttempt(activeFmt, fmtLabel)
              var retryAttempt = 0
              while (dlRes.isFailure && retryAttempt < 2) {
                retryAttempt++
                YoutubeExtractor.resolveClientTagFromFormatId(activeFmt.id)?.let { failedClients.add(it) }
                val mirrorHint = "Switching stream mirror ($retryAttempt/2)..."
                updateQueueItem(song.id) {
                  it.copy(
                    statusHint = mirrorHint,
                    progress = highWaterFraction,
                    updatedAtMs = System.currentTimeMillis()
                  )
                }
                val refreshed = withTimeoutOrNull(14_000L) {
                  YoutubeExtractor.extractFreshWorkingFormat(
                    videoId = youtubeVideoId,
                    preferredExtension = activeFmt.extension.lowercase(Locale.US),
                    failedFormatId = activeFmt.id,
                    additionalSkipClients = failedClients,
                    skipUrls = triedUrls
                  )
                } ?: break
                val normalizedRefreshedUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(refreshed.streamUrl)
                if (normalizedRefreshedUrl in triedUrls) {
                  break
                }
                activeFmt = refreshed
                fmtLabel = "${activeFmt.formatLabel} (${activeFmt.qualityLabel})"
                dlRes = runAttempt(activeFmt, fmtLabel)
              }
              dlRes
            }
          } else {
            SongDownloader.downloadSongToDevice(appContext, song) { progress ->
              _songDownloadProgress.update { it + (song.id to progress) }
              _activeTrackNotifications.update { current ->
                val existing = current[song.id]
                if (existing != null) {
                  current + (song.id to existing.copy(fraction = progress))
                } else {
                  current
                }
              }
              updateQueueItem(song.id) {
                it.copy(
                  status = DownloadQueueStatus.DOWNLOADING,
                  progress = progress,
                  statusHint = "Downloading...",
                  updatedAtMs = System.currentTimeMillis()
                )
              }
            }
          }

          _songDownloadProgress.update { it - song.id }
          _activeTrackNotifications.update { it - song.id }
          activeJobs.remove(song.id)

          result.onSuccess { savedAudio ->
            _downloadedSongIds.update { current ->
              if (youtubeVideoId != null) current + song.id + "yt_$youtubeVideoId" else current + song.id
            }
            val cachedCover = SongDownloader.cacheRemoteArtwork(appContext, savedAudio.uri.toString(), song.artworkUrl)
            val entity = LocalSongEntity(
              id = savedAudio.uri.toString(),
              title = song.title,
              artist = song.artist,
              artworkUrl = cachedCover ?: song.artworkUrl.ifBlank { APP_ICON_ARTWORK },
              durationSeconds = savedAudio.durationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
              streamUrl = savedAudio.uri.toString(),
              source = "Downloaded",
              album = song.album.trim(),
              trackNumber = song.trackNumber,
              year = song.year
            )
            AurixDatabase.getInstance(appContext).aurixDao().insertLocalSong(entity)
            updateQueueItem(song.id) {
              it.copy(
                status = DownloadQueueStatus.COMPLETED,
                progress = 1f,
                statusHint = "Saved to Library",
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis()
              )
            }
            AppNotificationHelper.notifySongDownloadComplete(appContext, song.id, song.title, song.artist)
            if (!silentToast) {
              _feedbackEvents.tryEmit(DownloadFeedbackEvent("Saved to My songs & Music/AURIX: ${song.title}"))
            }
          }.onFailure { err ->
            val msg = err.localizedMessage ?: "Download failed"
            updateQueueItem(song.id) {
              it.copy(
                status = DownloadQueueStatus.FAILED,
                statusHint = "Failed",
                errorMessage = msg,
                updatedAtMs = System.currentTimeMillis()
              )
            }
            runCatching { AppNotificationHelper.notifySongDownloadFailed(appContext, song.id, song.title, msg) }
            _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
          }
        }
      } catch (ce: CancellationException) {
        _songDownloadProgress.update { it - song.id }
        _activeTrackNotifications.update { it - song.id }
        activeJobs.remove(song.id)
        val wasUserCancelled = userCancelledKeys.remove(song.id)
        if (wasUserCancelled) {
          updateQueueItem(song.id) {
            if (it.status == DownloadQueueStatus.QUEUED || it.status == DownloadQueueStatus.DOWNLOADING) {
              it.copy(
                status = DownloadQueueStatus.CANCELLED,
                statusHint = "Stopped",
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis()
              )
            } else {
              it
            }
          }
        } else {
          val msg = "Download was interrupted. Tap to retry."
          updateQueueItem(song.id) {
            it.copy(
              status = DownloadQueueStatus.FAILED,
              statusHint = "Failed",
              errorMessage = msg,
              updatedAtMs = System.currentTimeMillis()
            )
          }
          _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
        }
        throw ce
      } catch (e: Throwable) {
        _songDownloadProgress.update { it - song.id }
        _activeTrackNotifications.update { it - song.id }
        activeJobs.remove(song.id)
        val msg = e.localizedMessage ?: "Download failed"
        updateQueueItem(song.id) {
          it.copy(
            status = DownloadQueueStatus.FAILED,
            statusHint = "Failed",
            errorMessage = msg,
            updatedAtMs = System.currentTimeMillis()
          )
        }
        runCatching { AppNotificationHelper.notifySongDownloadFailed(appContext, song.id, song.title, msg) }
        _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
      }
    }
    activeJobs[song.id] = job
  }

  fun enqueueFormatDownload(
    context: Context,
    songIdForBadge: String,
    analysis: YoutubeAnalysisResult,
    initialFormat: AudioFormatOption,
    batchId: String = "single",
    isFavoriteProvider: (String) -> Boolean = { false }
  ) {
    val appContext = context.applicationContext
    val notifKey = "yt_fmt_${analysis.videoId}"
    val currentState = _videoDownloadStates.value[analysis.videoId]
    if (currentState is YoutubeDownloadState.Downloading || activeJobs[notifKey]?.isActive == true) return
    userCancelledKeys.remove(notifKey)

    var activeFormat = initialFormat
    var formatLabel = "${activeFormat.formatLabel} (${activeFormat.qualityLabel})"

    val isTikTok = analysis.videoId.startsWith("tt_", ignoreCase = true) ||
      analysis.originalUrl.contains("tiktok.com", ignoreCase = true)
    val isDirectAudio = analysis.videoId.startsWith("direct_", ignoreCase = true)
    val displaySong = Song(
      id = songIdForBadge,
      title = analysis.matchedTrackTitle,
      artist = analysis.matchedArtist,
      artworkUrl = analysis.thumbnailUrl,
      durationSeconds = analysis.durationSeconds,
      streamUrl = if (isTikTok || isDirectAudio) {
        initialFormat.streamUrl.ifBlank { analysis.originalUrl }
      } else {
        "https://www.youtube.com/watch?v=${analysis.videoId}"
      },
      source = when {
        isTikTok -> "TikTok"
        isDirectAudio -> "Direct Audio"
        else -> "YouTube"
      }
    )

    fun updateVideoState(dlState: YoutubeDownloadState) {
      _videoDownloadStates.update { it + (analysis.videoId to dlState) }
    }

    upsertQueueItem(
      DownloadQueueItem(
        key = notifKey,
        songId = songIdForBadge,
        batchId = batchId,
        song = displaySong,
        status = DownloadQueueStatus.DOWNLOADING,
        progress = 0.02f,
        statusHint = formatLabel,
        errorMessage = null,
        updatedAtMs = System.currentTimeMillis(),
        retryAnalysis = analysis,
        retryFormat = initialFormat
      )
    )
    updateVideoState(YoutubeDownloadState.Downloading(0.02f, 0L, activeFormat.contentLengthBytes, formatLabel))
    _activeTrackNotifications.update {
      it + (notifKey to TrackDownloadNotificationInfo(
        key = notifKey,
        title = analysis.matchedTrackTitle,
        artist = analysis.matchedArtist,
        fraction = 0.02f,
        statusHint = formatLabel
      ))
    }
    BackgroundDownloadService.startSync(appContext)

    val job = scope.launch {
      try {
        var highWaterProgress = 0.02f
        var highWaterBytes = 0L
        val triedUrls = mutableSetOf<String>()

        suspend fun runFormatAttempt(fmt: AudioFormatOption, label: String): Result<SavedAudioResult> {
          triedUrls.add(YoutubeExtractor.sanitizeGoogleVideoUrl(fmt.streamUrl))
          return SongDownloader.downloadFormatToApp(
            context = appContext,
            title = analysis.matchedTrackTitle,
            artist = analysis.matchedArtist,
            format = fmt
          ) { progressInfo ->
            val clampedProgress = progressInfo.fraction.coerceAtLeast(highWaterProgress)
            val clampedBytes = progressInfo.downloadedBytes.coerceAtLeast(highWaterBytes)
            highWaterProgress = clampedProgress
            highWaterBytes = clampedBytes
            val totalBytes = if (progressInfo.totalBytes > 0L) progressInfo.totalBytes else fmt.contentLengthBytes
            updateVideoState(
              YoutubeDownloadState.Downloading(
                progress = clampedProgress,
                downloadedBytes = clampedBytes,
                totalBytes = totalBytes,
                formatLabel = label
              )
            )
            _activeTrackNotifications.update { current ->
              val existing = current[notifKey]
              if (existing != null) {
                current + (notifKey to existing.copy(fraction = clampedProgress, statusHint = label))
              } else {
                current
              }
            }
            updateQueueItem(notifKey) {
              it.copy(
                status = DownloadQueueStatus.DOWNLOADING,
                progress = clampedProgress,
                statusHint = label,
                updatedAtMs = System.currentTimeMillis()
              )
            }
          }
        }

        var downloadRes = runFormatAttempt(activeFormat, formatLabel)

        val canRefreshYoutubeMirror = !isTikTok && !isDirectAudio && analysis.videoId.length == 11
        val failedClients = mutableSetOf<String>()
        var retryRound = 0
        while (downloadRes.isFailure && canRefreshYoutubeMirror && retryRound < 2) {
          retryRound++
          YoutubeExtractor.resolveClientTagFromFormatId(activeFormat.id)?.let { failedClients.add(it) }
          val mirrorHint = "Switching stream mirror ($retryRound/2)..."
          // Hold high-water progress so the progress bar never jumps backwards while switching mirrors.
          updateVideoState(
            YoutubeDownloadState.Downloading(
              progress = highWaterProgress,
              downloadedBytes = highWaterBytes,
              totalBytes = activeFormat.contentLengthBytes,
              formatLabel = mirrorHint
            )
          )
          _activeTrackNotifications.update { current ->
            val existing = current[notifKey]
            if (existing != null) {
              current + (notifKey to existing.copy(fraction = highWaterProgress, statusHint = mirrorHint))
            } else {
              current
            }
          }
          updateQueueItem(notifKey) {
            it.copy(statusHint = mirrorHint, progress = highWaterProgress, updatedAtMs = System.currentTimeMillis())
          }
          val refreshed = withTimeoutOrNull(14_000L) {
            YoutubeExtractor.extractFreshWorkingFormat(
              videoId = analysis.videoId,
              preferredExtension = activeFormat.extension,
              failedFormatId = activeFormat.id,
              additionalSkipClients = failedClients,
              skipUrls = triedUrls
            )
          } ?: break
          val normalizedRefreshedUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(refreshed.streamUrl)
          if (normalizedRefreshedUrl in triedUrls) {
            break
          }
          activeFormat = refreshed
          formatLabel = "${activeFormat.formatLabel} (${activeFormat.qualityLabel})"
          downloadRes = runFormatAttempt(activeFormat, formatLabel)
        }

        _activeTrackNotifications.update { it - notifKey }
        activeJobs.remove(notifKey)

        downloadRes.onSuccess { savedAudio ->
          _downloadedSongIds.update { it + songIdForBadge + "yt_${analysis.videoId}" }
          val cachedCover = SongDownloader.cacheRemoteArtwork(
            context = appContext,
            songId = savedAudio.uri.toString(),
            imageUrl = analysis.thumbnailUrl
          )
          val artwork = cachedCover ?: analysis.thumbnailUrl.ifBlank { APP_ICON_ARTWORK }
          val finalDuration = savedAudio.durationSeconds
            .takeIf { it > 0L }
            ?: analysis.durationSeconds.takeIf { it > 0L }
            ?: activeFormat.durationSeconds

          val entity = LocalSongEntity(
            id = savedAudio.uri.toString(),
            title = analysis.matchedTrackTitle,
            artist = analysis.matchedArtist,
            artworkUrl = artwork,
            durationSeconds = finalDuration,
            streamUrl = savedAudio.uri.toString(),
            source = "Downloaded",
            album = ""
          )
          AurixDatabase.getInstance(appContext).aurixDao().insertLocalSong(entity)

          val savedSong = TrackMetadataClassifier.enrich(
            Song(
              id = entity.id,
              title = entity.title,
              artist = entity.artist,
              artworkUrl = entity.artworkUrl,
              durationSeconds = entity.durationSeconds,
              streamUrl = entity.streamUrl,
              source = entity.source,
              isFavorite = isFavoriteProvider(entity.id),
              fullDurationSeconds = entity.durationSeconds
            )
          )
          updateVideoState(YoutubeDownloadState.Saved(savedSong))
          updateQueueItem(notifKey) {
            it.copy(
              status = DownloadQueueStatus.COMPLETED,
              progress = 1f,
              statusHint = "Saved ($formatLabel)",
              errorMessage = null,
              updatedAtMs = System.currentTimeMillis()
            )
          }
          AppNotificationHelper.notifySongDownloadComplete(
            appContext,
            notifKey,
            savedSong.title,
            savedSong.artist
          )
          _feedbackEvents.tryEmit(
            DownloadFeedbackEvent(
              "Saved full song (${YoutubeExtractor.formatDurationShort(finalDuration)}): ${savedSong.title}"
            )
          )
        }.onFailure { err ->
          val msg = err.localizedMessage ?: "Download failed"
          updateVideoState(YoutubeDownloadState.Error(msg))
          updateQueueItem(notifKey) {
            it.copy(
              status = DownloadQueueStatus.FAILED,
              statusHint = "Failed",
              errorMessage = msg,
              updatedAtMs = System.currentTimeMillis()
            )
          }
          runCatching { AppNotificationHelper.notifySongDownloadFailed(appContext, notifKey, analysis.matchedTrackTitle, msg) }
          _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
        }
      } catch (ce: CancellationException) {
        _activeTrackNotifications.update { it - notifKey }
        activeJobs.remove(notifKey)
        val wasUserCancelled = userCancelledKeys.remove(notifKey)
        if (wasUserCancelled) {
          updateVideoState(YoutubeDownloadState.Idle)
          updateQueueItem(notifKey) {
            if (it.status == DownloadQueueStatus.QUEUED || it.status == DownloadQueueStatus.DOWNLOADING) {
              it.copy(
                status = DownloadQueueStatus.CANCELLED,
                statusHint = "Stopped",
                errorMessage = null,
                updatedAtMs = System.currentTimeMillis()
              )
            } else {
              it
            }
          }
        } else {
          val msg = "Download was interrupted. Tap to retry."
          updateVideoState(YoutubeDownloadState.Error(msg))
          updateQueueItem(notifKey) {
            it.copy(
              status = DownloadQueueStatus.FAILED,
              statusHint = "Failed",
              errorMessage = msg,
              updatedAtMs = System.currentTimeMillis()
            )
          }
          runCatching { AppNotificationHelper.notifySongDownloadFailed(appContext, notifKey, analysis.matchedTrackTitle, msg) }
          _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
        }
        throw ce
      } catch (e: Throwable) {
        _activeTrackNotifications.update { it - notifKey }
        activeJobs.remove(notifKey)
        val msg = e.localizedMessage ?: "Download failed"
        updateVideoState(YoutubeDownloadState.Error(msg))
        updateQueueItem(notifKey) {
          it.copy(
            status = DownloadQueueStatus.FAILED,
            statusHint = "Failed",
            errorMessage = msg,
            updatedAtMs = System.currentTimeMillis()
          )
        }
        runCatching { AppNotificationHelper.notifySongDownloadFailed(appContext, notifKey, analysis.matchedTrackTitle, msg) }
        _feedbackEvents.tryEmit(DownloadFeedbackEvent(msg, isError = true))
      }
    }
    activeJobs[notifKey] = job
  }

  fun cancelDownload(key: String, silentToast: Boolean = false): Boolean {
    userCancelledKeys.add(key)
    val cancelledJob = activeJobs.remove(key)
    cancelledJob?.cancel()
    var hadActiveItem = false
    var videoIdToReset: String? = null
    synchronized(queueLock) {
      val item = queueMap[key]
      if (item != null && item.isActive) {
        hadActiveItem = true
        videoIdToReset = item.retryAnalysis?.videoId
        queueMap[key] = item.copy(
          status = DownloadQueueStatus.CANCELLED,
          statusHint = "Stopped",
          errorMessage = null,
          updatedAtMs = System.currentTimeMillis()
        )
        publishQueueLocked()
      }
    }
    _songDownloadProgress.update { it - key }
    _activeTrackNotifications.update { it - key }
    videoIdToReset?.let { vid ->
      _videoDownloadStates.update { it + (vid to YoutubeDownloadState.Idle) }
    }
    if ((cancelledJob != null || hadActiveItem) && !silentToast) {
      _feedbackEvents.tryEmit(DownloadFeedbackEvent("Download stopped"))
    }
    return cancelledJob != null || hadActiveItem
  }

  fun cancelBatch(batchId: String, silentToast: Boolean = false): Int {
    val keysToCancel = synchronized(queueLock) {
      queueMap.values
        .filter { it.batchId == batchId && it.isActive }
        .map { it.key }
    }
    var count = 0
    keysToCancel.forEach { key ->
      if (cancelDownload(key, silentToast = true)) {
        count++
      }
    }
    if (count > 0 && !silentToast) {
      _feedbackEvents.tryEmit(DownloadFeedbackEvent("Stopped $count active downloads"))
    }
    return count
  }

  fun cancelAll(silentToast: Boolean = false): Int {
    val activeKeys = (synchronized(queueLock) {
      queueMap.values.filter { it.isActive }.map { it.key }
    } + activeJobs.keys.toList()).distinct()
    var count = 0
    activeKeys.forEach { key ->
      if (cancelDownload(key, silentToast = true)) {
        count++
      }
    }
    if (count > 0 && !silentToast) {
      _feedbackEvents.tryEmit(DownloadFeedbackEvent("Stopped all downloads ($count)"))
    }
    return count
  }

  fun retryDownload(
    context: Context,
    key: String,
    isFavoriteProvider: (String) -> Boolean = { false }
  ) {
    val item = synchronized(queueLock) { queueMap[key] } ?: return
    if (item.isActive) return
    val analysis = item.retryAnalysis
    val format = item.retryFormat
    if (analysis != null && format != null) {
      _videoDownloadStates.update { it + (analysis.videoId to YoutubeDownloadState.Idle) }
      enqueueFormatDownload(
        context = context,
        songIdForBadge = item.songId,
        analysis = analysis,
        initialFormat = format,
        batchId = item.batchId,
        isFavoriteProvider = isFavoriteProvider
      )
    } else {
      enqueueSongDownload(
        context = context,
        song = item.song,
        silentToast = false,
        batchId = item.batchId
      )
    }
  }

  fun retryAllFailed(
    context: Context,
    isFavoriteProvider: (String) -> Boolean = { false }
  ): Int {
    val failedKeys = synchronized(queueLock) {
      queueMap.values.filter { it.status == DownloadQueueStatus.FAILED }.map { it.key }
    }
    failedKeys.forEach { key ->
      retryDownload(context, key, isFavoriteProvider)
    }
    return failedKeys.size
  }

  fun clearFinished() {
    synchronized(queueLock) {
      val toRemove = queueMap.values
        .filter { it.status == DownloadQueueStatus.COMPLETED || it.status == DownloadQueueStatus.CANCELLED }
        .map { it.key }
      toRemove.forEach { queueMap.remove(it) }
      publishQueueLocked()
    }
  }
}
