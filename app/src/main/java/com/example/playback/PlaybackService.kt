package com.example.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.MediaCodec
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.data.AppNotificationHelper
import com.example.data.AurixDatabase
import com.example.data.FavoriteSongEntity
import com.example.data.StreamHeaderRegistry
import com.example.data.YoutubeExtractor
import com.example.lyrics.LrcParser
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.widget.AurixWidgetController
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class PlaybackService : MediaSessionService() {
  private var mediaSession: MediaSession? = null
  private var mainPlayer: ExoPlayer? = null
  private var crossfadeOutPlayer: ExoPlayer? = null
  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var monitorJob: Job? = null
  private var widgetTickerJob: Job? = null
  private var lyricsWidgetSchedulerJob: Job? = null
  private var crossfadeJob: Job? = null
  private var skipFadeJob: Job? = null
  private var recoveryJob: Job? = null
  private var isCrossfadingNow = false
  private var reclaimRecoveryCount = 0
  private var currentTrackIsFavorite = false

  private val playbackAudioAttributes: AudioAttributes by lazy {
    AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()
  }

  @OptIn(UnstableApi::class)
  private fun buildExoPlayer(handleAudioFocus: Boolean): ExoPlayer {
    val renderersFactory = if (handleAudioFocus) {
      object : DefaultRenderersFactory(this) {
        override fun buildAudioSink(
          context: Context,
          enableFloatOutput: Boolean,
          enableAudioTrackPlaybackParams: Boolean
        ): AudioSink {
          return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .setAudioProcessors(arrayOf(PlaybackAudioSpectrumProcessor()))
            .build()
        }
      }.setEnableDecoderFallback(true)
    } else {
      DefaultRenderersFactory(this)
        .setEnableDecoderFallback(true)
    }

    val httpFactory = DefaultHttpDataSource.Factory()
      .setAllowCrossProtocolRedirects(true)
      .setConnectTimeoutMs(15_000)
      .setReadTimeoutMs(25_000)
    val upstreamFactory = DefaultDataSource.Factory(this, httpFactory)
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

    return ExoPlayer.Builder(this, renderersFactory)
      .setMediaSourceFactory(DefaultMediaSourceFactory(resolvingFactory))
      .setAudioAttributes(playbackAudioAttributes, handleAudioFocus)
      .apply {
        if (handleAudioFocus) {
          setHandleAudioBecomingNoisy(true)
        }
      }
      .build()
      .apply {
        trackSelectionParameters = trackSelectionParameters
          .buildUpon()
          .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
          .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
          .build()
      }
  }

  /**
   * Wraps the primary ExoPlayer so lockscreen & notification transport buttons
   * (Previous, Play/Pause, Next, Seek) always remain enabled and responsive
   * without unlocking the device—even at the first/last track of a queue.
   */
  @OptIn(UnstableApi::class)
  private fun buildSessionForwardingPlayer(delegate: ExoPlayer): ForwardingPlayer {
    return object : ForwardingPlayer(delegate) {
      override fun getAvailableCommands(): Player.Commands {
        return super.getAvailableCommands()
          .buildUpon()
          .add(Player.COMMAND_PLAY_PAUSE)
          .add(Player.COMMAND_PREPARE)
          .add(Player.COMMAND_STOP)
          .add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
          .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
          .add(Player.COMMAND_SEEK_TO_PREVIOUS)
          .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
          .add(Player.COMMAND_SEEK_TO_NEXT)
          .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
          .add(Player.COMMAND_SEEK_TO_MEDIA_ITEM)
          .add(Player.COMMAND_SET_REPEAT_MODE)
          .add(Player.COMMAND_SET_SHUFFLE_MODE)
          .add(Player.COMMAND_GET_CURRENT_MEDIA_ITEM)
          .add(Player.COMMAND_GET_TIMELINE)
          .add(Player.COMMAND_GET_METADATA)
          .build()
      }

      override fun isCommandAvailable(command: Int): Boolean {
        return when (command) {
          Player.COMMAND_PLAY_PAUSE,
          Player.COMMAND_PREPARE,
          Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
          Player.COMMAND_SEEK_TO_PREVIOUS,
          Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
          Player.COMMAND_SEEK_TO_NEXT,
          Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
          Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
          Player.COMMAND_SET_REPEAT_MODE,
          Player.COMMAND_SET_SHUFFLE_MODE -> true
          else -> super.isCommandAvailable(command)
        }
      }

      override fun play() {
        runCatching {
          if (delegate.mediaItemCount == 0) {
            restoreLastSnapshotItemAndPlay(delegate)
            return
          }
          if (delegate.playbackState == Player.STATE_IDLE) {
            delegate.prepare()
          } else if (delegate.playbackState == Player.STATE_ENDED) {
            delegate.seekToDefaultPosition()
          }
          delegate.play()
        }
      }

      override fun seekToNext() {
        runCatching {
          if (delegate.mediaItemCount == 0) {
            restoreLastSnapshotItemAndPlay(delegate)
            return
          }
          if (delegate.hasNextMediaItem()) {
            delegate.seekToNextMediaItem()
          } else if (delegate.mediaItemCount > 0) {
            delegate.seekTo(0, 0L)
          }
          if (delegate.playbackState == Player.STATE_IDLE && delegate.mediaItemCount > 0) {
            delegate.prepare()
          }
          delegate.play()
        }
      }

      override fun seekToNextMediaItem() {
        seekToNext()
      }

      override fun seekToPrevious() {
        runCatching {
          if (delegate.mediaItemCount == 0) {
            restoreLastSnapshotItemAndPlay(delegate)
            return
          }
          if (delegate.currentPosition > 3000L) {
            delegate.seekTo(0L)
          } else if (delegate.hasPreviousMediaItem()) {
            delegate.seekToPreviousMediaItem()
          } else if (delegate.mediaItemCount > 0) {
            delegate.seekTo((delegate.mediaItemCount - 1).coerceAtLeast(0), 0L)
          }
          if (delegate.playbackState == Player.STATE_IDLE && delegate.mediaItemCount > 0) {
            delegate.prepare()
          }
          delegate.play()
        }
      }

      override fun seekToPreviousMediaItem() {
        seekToPrevious()
      }
    }
  }

  private fun buildRestoredMediaItemFromSnapshot(): Pair<MediaItem, Long>? {
    val snap = AurixWidgetController.readSnapshot(this)
    if (snap.songId.isBlank() || snap.streamUrl.isBlank()) return null
    val pkg = packageName
    val artUri = if (snap.artworkUrl.isNotBlank()) {
      runCatching { Uri.parse(snap.artworkUrl) }.getOrNull()
    } else {
      runCatching { Uri.parse("android.resource://$pkg/${R.drawable.aurix_clean_logo_1794625921343}") }.getOrNull()
    }
    val meta = MediaMetadata.Builder()
      .setTitle(snap.title.ifBlank { "AURIX Music" })
      .setDisplayTitle(snap.title.ifBlank { "AURIX Music" })
      .setArtist(snap.artist.ifBlank { "AURIX" })
      .setAlbumArtist(snap.artist.ifBlank { "AURIX" })
      .setAlbumTitle("AURIX Music")
      .setSubtitle(snap.artist.ifBlank { "AURIX" })
      .setIsPlayable(true)
      .setIsBrowsable(false)
      .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
      .apply {
        if (artUri != null) setArtworkUri(artUri)
      }
      .build()
    val item = MediaItem.Builder()
      .setMediaId(snap.songId)
      .setUri(Uri.parse(snap.streamUrl))
      .setMediaMetadata(meta)
      .build()
    return item to snap.positionMs.coerceAtLeast(0L)
  }

  private fun restoreLastSnapshotItemAndPlay(player: ExoPlayer) {
    val restored = buildRestoredMediaItemFromSnapshot() ?: return
    runCatching {
      player.setMediaItem(restored.first, restored.second)
      player.prepare()
      player.play()
    }
  }

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()

    val player = runCatching { buildExoPlayer(handleAudioFocus = true) }.getOrNull() ?: return
    mainPlayer = player

    // Restart zero-polling Lyrics widget scheduler whenever async LRCLIB lyrics arrive,
    // custom Room lyrics are saved/deleted, or the lyric timing offset is adjusted.
    AurixWidgetController.onLyricsSyncStateChanged = {
      serviceScope.launch {
        val active = mainPlayer ?: return@launch
        if (active.isPlaying) {
          scheduleNextLyricsWidgetTransition(active)
        }
      }
    }

    player.addListener(object : Player.Listener {
      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        runCatching { AudioEqualizerController.attachAudioSession(audioSessionId) }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        if (!isPlaying) {
          AudioSpectrumBus.reset()
        }
        updateWidgetPlayStateAndTicker(player, isPlaying)
        runCatching {
          val fadeOut = crossfadeOutPlayer
          if (!isPlaying && isCrossfadingNow && fadeOut != null) {
            fadeOut.pause()
          } else if (isPlaying && isCrossfadingNow && fadeOut != null && fadeOut.playbackState == Player.STATE_READY) {
            fadeOut.play()
          } else if (!isPlaying && !isCrossfadingNow && fadeOut != null) {
            releaseCrossfadeOutPlayer()
          }
        }
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) {
          AudioSpectrumBus.reset()
        }
        runCatching {
          if (playbackState == Player.STATE_READY) {
            reclaimRecoveryCount = 0
          } else if ((playbackState == Player.STATE_IDLE || playbackState == Player.STATE_ENDED) && !isCrossfadingNow) {
            releaseCrossfadeOutPlayer()
          }
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        runCatching {
          reclaimRecoveryCount = 0
          val targetVol = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f)
          if (!isCrossfadingNow && reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK) {
            val settings = CrossfadeController.state.value
            if (settings.effectiveDurationSeconds > 0 && settings.fadeOnManualSkip) {
              runManualSkipFadeIn(player)
            } else {
              player.volume = targetVol
            }
          } else if (!isCrossfadingNow) {
            player.volume = targetVol
          }
        }
        if (mediaItem != null) {
          syncMediaItemToWidgets(player, mediaItem)
        }
      }

      override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
      ) {
        if (player.isPlaying) {
          val pos = player.currentPosition.coerceAtLeast(0L)
          val dur = player.duration.takeIf { it > 0L } ?: 0L
          AurixWidgetController.onPlaybackProgressTick(
            context = this@PlaybackService,
            positionMs = pos,
            durationMs = dur,
            isPlaying = true,
            allowMusicUpdate = AurixWidgetController.hasMusicWidgets(this@PlaybackService) ||
              AurixWidgetController.hasCoverWidgets(this@PlaybackService) ||
              AurixWidgetController.hasMiniWidgets(this@PlaybackService) ||
              AurixWidgetController.hasNowPlayingWidgets(this@PlaybackService),
            allowLyricsUpdate = AurixWidgetController.hasLyricsWidgets(this@PlaybackService) ||
              AurixWidgetController.hasNowPlayingWidgets(this@PlaybackService)
          )
          scheduleNextLyricsWidgetTransition(player)
        }
      }

      override fun onPlaybackParametersChanged(playbackParameters: androidx.media3.common.PlaybackParameters) {
        if (player.isPlaying) {
          scheduleNextLyricsWidgetTransition(player)
        }
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        refreshSessionCustomLayout()
      }

      override fun onPlayerError(error: PlaybackException) {
        runCatching {
          if (isRecoverableCodecError(error) && reclaimRecoveryCount < MAX_CODEC_RECOVERY_ATTEMPTS) {
            reclaimRecoveryCount += 1
            abortCrossfadeAndRestoreVolume(player)

            val itemCount = player.mediaItemCount
            if (itemCount <= 0) return
            val savedIndex = player.currentMediaItemIndex
              .takeIf { it != C.INDEX_UNSET && it in 0 until itemCount }
              ?: 0
            val savedPosition = player.currentPosition.coerceAtLeast(0L)
            val shouldPlay = player.playWhenReady

            recoveryJob?.cancel()
            recoveryJob = serviceScope.launch {
              delay(CODEC_RECOVERY_DELAY_MS)
              runCatching {
                val activePlayer = mainPlayer ?: return@launch
                if (activePlayer.mediaItemCount > 0) {
                  val targetIndex = savedIndex.coerceIn(0, activePlayer.mediaItemCount - 1)
                  activePlayer.seekTo(targetIndex, savedPosition)
                  activePlayer.prepare()
                  activePlayer.playWhenReady = shouldPlay
                }
              }
            }
          } else {
            abortCrossfadeAndRestoreVolume(player)
            runCatching {
              player.stop()
              player.clearMediaItems()
            }
          }
        }
      }
    })
    runCatching {
      if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
        AudioEqualizerController.attachAudioSession(player.audioSessionId)
      }
    }

    runCatching {
      val launchIntent = Intent(this, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(AppNotificationHelper.EXTRA_OPEN_SCREEN, AppNotificationHelper.SCREEN_NOW_PLAYING_PLAYER)
      }
      val sessionActivityPendingIntent = PendingIntent.getActivity(
        this,
        0,
        launchIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
        .setChannelId(CHANNEL_MEDIA_PLAYBACK)
        .setChannelName(R.string.app_name)
        .build()
        .apply {
          setSmallIcon(R.drawable.ic_stat_aurix)
        }
      setMediaNotificationProvider(notificationProvider)

      val toggleFavCmd = SessionCommand(CUSTOM_COMMAND_TOGGLE_FAVORITE, Bundle.EMPTY)
      val cycleRepeatCmd = SessionCommand(CUSTOM_COMMAND_CYCLE_REPEAT, Bundle.EMPTY)
      val openOutputCmd = SessionCommand(CUSTOM_COMMAND_MEDIA_OUTPUT, Bundle.EMPTY)
      val initialCustomLayout = buildLockScreenCustomLayout(
        isFavorite = currentTrackIsFavorite,
        repeatMode = player.repeatMode
      )

      val sessionPlayer = buildSessionForwardingPlayer(player)
      mediaSession = MediaSession.Builder(this, sessionPlayer)
        .setSessionActivity(sessionActivityPendingIntent)
        .setBitmapLoader(AurixSessionBitmapLoader(this))
        .setCustomLayout(initialCustomLayout)
        .setCallback(object : MediaSession.Callback {
          override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
          ): MediaSession.ConnectionResult {
            val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
              .buildUpon()
              .add(toggleFavCmd)
              .add(cycleRepeatCmd)
              .add(openOutputCmd)
              .build()
            val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
              .buildUpon()
              .add(Player.COMMAND_PLAY_PAUSE)
              .add(Player.COMMAND_PREPARE)
              .add(Player.COMMAND_STOP)
              .add(Player.COMMAND_SEEK_TO_DEFAULT_POSITION)
              .add(Player.COMMAND_SEEK_TO_PREVIOUS)
              .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
              .add(Player.COMMAND_SEEK_TO_NEXT)
              .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
              .add(Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM)
              .add(Player.COMMAND_SET_REPEAT_MODE)
              .add(Player.COMMAND_SET_SHUFFLE_MODE)
              .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
              .setAvailableSessionCommands(sessionCommands)
              .setAvailablePlayerCommands(playerCommands)
              .setCustomLayout(
                buildLockScreenCustomLayout(
                  isFavorite = currentTrackIsFavorite,
                  repeatMode = mainPlayer?.repeatMode ?: Player.REPEAT_MODE_ALL
                )
              )
              .build()
          }

          override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo
          ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val restored = buildRestoredMediaItemFromSnapshot()
            if (restored != null) {
              return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(listOf(restored.first), 0, restored.second)
              )
            }
            return super.onPlaybackResumption(mediaSession, controller)
          }

          override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
          ): ListenableFuture<SessionResult> {
            return when (customCommand.customAction) {
              CUSTOM_COMMAND_TOGGLE_FAVORITE -> {
                handleWidgetAction(AurixWidgetController.ACTION_WIDGET_LIKE)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
              }
              CUSTOM_COMMAND_CYCLE_REPEAT -> {
                val active = mainPlayer
                if (active != null) {
                  active.repeatMode = if (active.repeatMode == Player.REPEAT_MODE_ONE) {
                    Player.REPEAT_MODE_ALL
                  } else {
                    Player.REPEAT_MODE_ONE
                  }
                  refreshSessionCustomLayout()
                }
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
              }
              CUSTOM_COMMAND_MEDIA_OUTPUT -> {
                AudioOutputRouter.launchSystemMediaOutputSwitcher(this@PlaybackService)
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
              }
              else -> super.onCustomCommand(session, controller, customCommand, args)
            }
          }
        })
        .build()
    }

    serviceScope.launch {
      CrossfadeController.state.collect { cf ->
        runCatching {
          player.skipSilenceEnabled = cf.skipSilenceEnabled
          player.pauseAtEndOfMediaItems = !cf.gaplessPlaybackEnabled && cf.effectiveDurationSeconds == 0
        }
      }
    }
    serviceScope.launch {
      AudioEqualizerController.targetPlayerVolume.collect { targetVol ->
        if (!isCrossfadingNow) {
          runCatching { player.volume = targetVol.coerceIn(0.08f, 1f) }
        }
      }
    }
    serviceScope.launch {
      AudioEqualizerController.targetPlaybackParams.collect { (speed, pitch) ->
        runCatching {
          player.setPlaybackParameters(
            androidx.media3.common.PlaybackParameters(
              speed.coerceIn(0.5f, 2.0f),
              pitch.coerceIn(0.5f, 2.0f)
            )
          )
        }
      }
    }

    startCrossfadeMonitor()
  }

  private fun buildLockScreenCustomLayout(
    isFavorite: Boolean,
    repeatMode: Int
  ): List<CommandButton> {
    val favButton = CommandButton.Builder()
      .setDisplayName(getString(if (isFavorite) R.string.album_track_unfavorite else R.string.album_track_favorite))
      .setIconResId(if (isFavorite) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline)
      .setSessionCommand(SessionCommand(CUSTOM_COMMAND_TOGGLE_FAVORITE, Bundle.EMPTY))
      .build()

    val repeatOne = repeatMode == Player.REPEAT_MODE_ONE
    val repeatButton = CommandButton.Builder()
      .setDisplayName(if (repeatOne) "Repeat One" else "Repeat All")
      .setIconResId(if (repeatOne) R.drawable.ic_notif_repeat_one else R.drawable.ic_notif_repeat_all)
      .setSessionCommand(SessionCommand(CUSTOM_COMMAND_CYCLE_REPEAT, Bundle.EMPTY))
      .build()

    val mediaOutputButton = CommandButton.Builder()
      .setDisplayName(getString(R.string.audio_pro_title))
      .setIconResId(R.drawable.ic_notif_media_output)
      .setSessionCommand(SessionCommand(CUSTOM_COMMAND_MEDIA_OUTPUT, Bundle.EMPTY))
      .build()

    return listOf(favButton, repeatButton, mediaOutputButton)
  }

  private fun refreshSessionCustomLayout() {
    val session = mediaSession ?: return
    val repeatMode = mainPlayer?.repeatMode ?: Player.REPEAT_MODE_ALL
    runCatching {
      session.setCustomLayout(
        buildLockScreenCustomLayout(
          isFavorite = currentTrackIsFavorite,
          repeatMode = repeatMode
        )
      )
    }
  }

  @OptIn(UnstableApi::class)
  private fun isRecoverableCodecError(error: PlaybackException): Boolean {
    when (error.errorCode) {
      PlaybackException.ERROR_CODE_DECODING_RESOURCES_RECLAIMED,
      PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
      PlaybackException.ERROR_CODE_DECODING_FAILED,
      PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
      PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED -> return true
    }
    var cause: Throwable? = error.cause
    var depth = 0
    while (cause != null && depth < 8) {
      if (cause is MediaCodec.CodecException) return true
      cause = cause.cause
      depth++
    }
    return false
  }

  private fun abortCrossfadeAndRestoreVolume(player: ExoPlayer) {
    skipFadeJob?.cancel()
    crossfadeJob?.cancel()
    releaseCrossfadeOutPlayer()
    runCatching { player.volume = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f) }
  }

  private fun releaseCrossfadeOutPlayer() {
    val fadeOut = crossfadeOutPlayer
    crossfadeOutPlayer = null
    if (fadeOut != null) {
      runCatching { fadeOut.volume = 0f }
      runCatching { fadeOut.stop() }
      runCatching { fadeOut.clearMediaItems() }
      runCatching { fadeOut.release() }
    }
    isCrossfadingNow = false
    CrossfadeController.setCrossfadingActive(false)
  }

  private fun startCrossfadeMonitor() {
    monitorJob?.cancel()
    monitorJob = serviceScope.launch {
      while (isActive) {
        runCatching {
          val player = mainPlayer
          val settings = CrossfadeController.state.value
          val effectiveSec = settings.effectiveDurationSeconds
          if (
            player != null &&
            !isCrossfadingNow &&
            effectiveSec > 0 &&
            player.isPlaying &&
            player.playbackState == Player.STATE_READY &&
            player.repeatMode != Player.REPEAT_MODE_ONE &&
            player.hasNextMediaItem()
          ) {
            val duration = player.duration
            val position = player.currentPosition
            if (duration > 4000L && position >= 0L) {
              val maxSafeFadeMs = (duration / 2L).coerceAtLeast(1000L)
              val targetFadeMs = (effectiveSec * 1000L).coerceAtMost(maxSafeFadeMs)
              val remaining = duration - position
              if (remaining in 180L..targetFadeMs) {
                triggerCrossfade(player, remaining)
              }
            }
          }
        }
        delay(100L)
      }
    }
  }

  private fun triggerCrossfade(player: ExoPlayer, fadeDurationMs: Long) {
    runCatching {
      val outgoingItem = player.currentMediaItem ?: return
      val outgoingPosition = player.currentPosition.coerceAtLeast(0L)
      val startVolume = player.volume.coerceIn(0.1f, 1f)

      skipFadeJob?.cancel()
      crossfadeJob?.cancel()
      releaseCrossfadeOutPlayer()

      val fadeOut = buildExoPlayer(handleAudioFocus = false)
      crossfadeOutPlayer = fadeOut
      isCrossfadingNow = true
      CrossfadeController.setCrossfadingActive(true)

      fadeOut.addListener(object : Player.Listener {
        override fun onPlayerError(error: PlaybackException) {
          crossfadeJob?.cancel()
          runCatching { player.volume = 1f }
          releaseCrossfadeOutPlayer()
        }
      })

      try {
        // Hand outgoing track to fadeOut player at exact timestamp
        fadeOut.setMediaItem(outgoingItem, outgoingPosition)
        fadeOut.playbackParameters = player.playbackParameters
        fadeOut.volume = startVolume
        fadeOut.prepare()
        fadeOut.play()
      } catch (_: Exception) {
        runCatching { player.volume = 1f }
        releaseCrossfadeOutPlayer()
        return
      }

      // Start incoming track on primary MediaSession player
      player.volume = 0.02f
      player.seekToNextMediaItem()
      player.play()

      crossfadeJob = serviceScope.launch {
        val stepMs = 33L
        val totalDuration = fadeDurationMs.coerceAtLeast(400L)
        var elapsed = 0L
        try {
          while (isActive && elapsed < totalDuration) {
            runCatching {
              if (player.isPlaying) {
                val targetVol = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f)
                val progress = (elapsed.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
                val (outVol, inVol) = CrossfadeController.equalPowerGains(progress)
                crossfadeOutPlayer?.volume = (outVol * startVolume).coerceIn(0f, 1f)
                player.volume = (inVol * targetVol).coerceIn(0.02f, 1f)
              }
            }
            elapsed += stepMs
            delay(stepMs)
          }
        } finally {
          runCatching { player.volume = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f) }
          releaseCrossfadeOutPlayer()
        }
      }
    }.onFailure {
      runCatching { player.volume = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f) }
      releaseCrossfadeOutPlayer()
    }
  }

  private fun runManualSkipFadeIn(player: ExoPlayer) {
    skipFadeJob?.cancel()
    skipFadeJob = serviceScope.launch {
      val durationMs = 340L
      val stepMs = 24L
      var elapsed = 0L
      val targetVol = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f)
      runCatching { player.volume = (0.15f * targetVol).coerceIn(0.02f, 1f) }
      while (isActive && elapsed < durationMs) {
        val progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        val curTarget = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f)
        runCatching { player.volume = ((0.15f + 0.85f * progress) * curTarget).coerceIn(0f, 1f) }
        delay(stepMs)
        elapsed += stepMs
      }
      runCatching { player.volume = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f) }
    }
  }

  private fun isScreenInteractive(): Boolean {
    return runCatching {
      (getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager)?.isInteractive ?: true
    }.getOrDefault(true)
  }

  private fun updateWidgetPlayStateAndTicker(player: ExoPlayer, isPlaying: Boolean) {
    widgetTickerJob?.cancel()
    widgetTickerJob = null
    lyricsWidgetSchedulerJob?.cancel()
    lyricsWidgetSchedulerJob = null

    val hasMusicOrCompanion = AurixWidgetController.hasMusicWidgets(this) ||
      AurixWidgetController.hasCoverWidgets(this) ||
      AurixWidgetController.hasMiniWidgets(this) ||
      AurixWidgetController.hasNowPlayingWidgets(this)
    val hasLyricsOrNowPlaying = AurixWidgetController.hasLyricsWidgets(this) ||
      AurixWidgetController.hasNowPlayingWidgets(this)

    val snapshot = AurixWidgetController.readSnapshot(this)
    if (snapshot.songId.isNotBlank()) {
      val pos = player.currentPosition.coerceAtLeast(0L)
      val dur = player.duration.takeIf { it > 0L } ?: snapshot.durationMs
      if (isPlaying) {
        if (isScreenInteractive()) {
          AurixWidgetController.onPlaybackProgressTick(
            context = this,
            positionMs = pos,
            durationMs = dur,
            isPlaying = true,
            allowMusicUpdate = hasMusicOrCompanion,
            allowLyricsUpdate = hasLyricsOrNowPlaying
          )
        }
      } else {
        // Persist paused state and update Play/Pause icon once, then stop all widget jobs to save battery
        val prefs = applicationContext.getSharedPreferences("aurix_widget_snapshot_prefs", Context.MODE_PRIVATE)
        prefs.edit()
          .putBoolean("is_playing", false)
          .putLong("position_ms", pos)
          .apply()
        if (hasMusicOrCompanion) {
          AurixWidgetController.refreshAllWidgetsAsync(
            context = this,
            refreshMusic = true,
            refreshLyrics = true,
            refreshCover = true,
            refreshMini = true,
            refreshNowPlaying = true
          )
        }
      }
    }

    if (isPlaying) {
      // Tick ~1s while playing ONLY if widgets are placed and screen is interactive
      if (
        AurixWidgetController.hasMusicWidgets(this) ||
        AurixWidgetController.hasMiniWidgets(this) ||
        AurixWidgetController.hasCoverWidgets(this) ||
        AurixWidgetController.hasNowPlayingWidgets(this)
      ) {
        widgetTickerJob = serviceScope.launch {
          while (isActive) {
            delay(1_000L)
            val active = mainPlayer ?: break
            if (!active.isPlaying) break
            val anyInstalled = AurixWidgetController.hasMusicWidgets(this@PlaybackService) ||
              AurixWidgetController.hasMiniWidgets(this@PlaybackService) ||
              AurixWidgetController.hasCoverWidgets(this@PlaybackService) ||
              AurixWidgetController.hasNowPlayingWidgets(this@PlaybackService)
            if (!anyInstalled) break
            if (!isScreenInteractive()) continue
            val pos = active.currentPosition.coerceAtLeast(0L)
            val dur = active.duration.takeIf { it > 0L } ?: 0L
            AurixWidgetController.onPlaybackProgressTick(
              context = this@PlaybackService,
              positionMs = pos,
              durationMs = dur,
              isPlaying = true,
              allowMusicUpdate = true,
              allowLyricsUpdate = false
            )
          }
        }
      }

      // Lyrics widget uses zero-polling exact LRC timestamp scheduling
      scheduleNextLyricsWidgetTransition(player)
    }
  }

  private fun scheduleNextLyricsWidgetTransition(player: ExoPlayer) {
    lyricsWidgetSchedulerJob?.cancel()
    lyricsWidgetSchedulerJob = null
    if (!player.isPlaying) return
    val hasLyricsTargets = AurixWidgetController.hasLyricsWidgets(this) ||
      AurixWidgetController.hasNowPlayingWidgets(this)
    if (!hasLyricsTargets) return

    lyricsWidgetSchedulerJob = serviceScope.launch {
      while (isActive) {
        val active = mainPlayer ?: break
        if (!active.isPlaying) break
        val stillInstalled = AurixWidgetController.hasLyricsWidgets(this@PlaybackService) ||
          AurixWidgetController.hasNowPlayingWidgets(this@PlaybackService)
        if (!stillInstalled) break
        val pos = active.currentPosition.coerceAtLeast(0L)
        val speed = active.playbackParameters.speed.coerceIn(0.25f, 4.0f)
        val waitMs = AurixWidgetController.computeDelayUntilNextLyricLineMs(
          context = this@PlaybackService,
          positionMs = pos,
          playbackSpeed = speed
        ) ?: break
        delay(waitMs)

        val current = mainPlayer ?: break
        if (!current.isPlaying) break
        if (!isScreenInteractive()) continue
        val newPos = current.currentPosition.coerceAtLeast(0L)
        val newDur = current.duration.takeIf { it > 0L } ?: 0L
        AurixWidgetController.onPlaybackProgressTick(
          context = this@PlaybackService,
          positionMs = newPos,
          durationMs = newDur,
          isPlaying = true,
          allowMusicUpdate = false,
          allowLyricsUpdate = true
        )
      }
    }
  }

  private fun syncMediaItemToWidgets(player: ExoPlayer, mediaItem: MediaItem) {
    val songId = mediaItem.mediaId.takeIf { it.isNotBlank() } ?: return
    val meta = mediaItem.mediaMetadata
    val title = meta.title?.toString()?.takeIf { it.isNotBlank() } ?: return
    val artist = meta.artist?.toString()?.takeIf { it.isNotBlank() } ?: "AURIX"
    val artworkUrl = meta.artworkUri?.toString().orEmpty()
    val streamUrl = mediaItem.localConfiguration?.uri?.toString().orEmpty()
    val isPlayingNow = player.isPlaying
    val posMs = player.currentPosition.coerceAtLeast(0L)
    val durMs = player.duration.takeIf { it > 0L } ?: 0L

    serviceScope.launch {
      val (isFav, lyricsResult, offsetMs) = withContext(Dispatchers.IO) {
        runCatching {
          val dao = AurixDatabase.getInstance(applicationContext).aurixDao()
          val fav = dao.getFavoriteById(songId) != null
          val custom = dao.getCustomLyrics(songId)
          val storedOffset = dao.getLyricOffset(songId) ?: 0L
          val customRaw = custom?.lrcText?.takeIf { it.isNotBlank() }
          if (customRaw != null) {
            val parsed = LrcParser.parse(customRaw)
            val synced = if (parsed.isSynced) parsed.lines.map { LyricLine(it.timestampMs, it.text) } else null
            val plainText = parsed.lines.joinToString("\n") { it.text }.trim().ifBlank { customRaw }
            val customLyrics = LyricsResult(
              synced = synced,
              plain = plainText,
              matchedTitle = title,
              matchedArtist = artist,
              rawLrc = customRaw,
              isCustom = true
            )
            Triple(fav, customLyrics, storedOffset)
          } else {
            val cached = dao.getLyricsCache(songId)
            val lyrics = if (cached != null && cached.hasLyrics && !cached.isReportedBad) {
              val rawLrc = cached.rawLrc.orEmpty()
              val synced = if (rawLrc.isNotBlank()) {
                val parsed = LrcParser.parse(rawLrc)
                if (parsed.isSynced) parsed.lines.map { LyricLine(it.timestampMs, it.text) } else null
              } else null
              LyricsResult(
                synced = synced,
                plain = cached.plainLyrics,
                matchedTitle = cached.matchedTitle,
                matchedArtist = cached.matchedArtist,
                rawLrc = cached.rawLrc
              )
            } else null
            Triple(fav, lyrics, storedOffset)
          }
        }.getOrDefault(Triple(false, null, 0L))
      }

      currentTrackIsFavorite = isFav
      refreshSessionCustomLayout()

      val song = Song(
        id = songId,
        title = title,
        artist = artist,
        artworkUrl = artworkUrl,
        durationSeconds = (durMs / 1000L).coerceAtLeast(0L),
        streamUrl = streamUrl,
        isFavorite = isFav
      )
      AurixWidgetController.syncTrackAndLyricsState(
        context = this@PlaybackService,
        song = song,
        isPlaying = isPlayingNow,
        positionMs = posMs,
        durationMs = durMs,
        lyricsResult = lyricsResult,
        lyricOffsetMs = offsetMs
      )
      if (player.isPlaying) {
        scheduleNextLyricsWidgetTransition(player)
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    val action = intent?.action
    if (action == ACTION_SYNC_FAVORITE_STATE) {
      val targetSongId = intent.getStringExtra(EXTRA_SONG_ID).orEmpty()
      val isFav = intent.getBooleanExtra(EXTRA_IS_FAVORITE, false)
      val activeId = mainPlayer?.currentMediaItem?.mediaId.orEmpty()
      if (targetSongId.isBlank() || activeId.isBlank() || targetSongId == activeId) {
        currentTrackIsFavorite = isFav
        refreshSessionCustomLayout()
      }
    } else if (!action.isNullOrBlank()) {
      handleWidgetAction(action)
    }
    return super.onStartCommand(intent, flags, startId)
  }

  private fun handleWidgetAction(action: String) {
    val player = mediaSession?.player ?: mainPlayer ?: return
    when (action) {
      AurixWidgetController.ACTION_WIDGET_PLAY_PAUSE -> {
        runCatching {
          if (player.isPlaying) {
            player.pause()
          } else {
            if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
              player.prepare()
            } else if (player.playbackState == Player.STATE_ENDED) {
              player.seekTo(0L)
            }
            player.play()
          }
        }
      }
      AurixWidgetController.ACTION_WIDGET_PREV -> {
        runCatching {
          if (player.currentPosition > 3000L) {
            player.seekTo(0L)
          } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
            if (player.playbackState == Player.STATE_IDLE) {
              player.prepare()
            }
            player.play()
          } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
            player.play()
          }
        }
      }
      AurixWidgetController.ACTION_WIDGET_NEXT -> {
        runCatching {
          if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            if (player.playbackState == Player.STATE_IDLE) {
              player.prepare()
            }
            player.play()
          } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
            player.play()
          }
        }
      }
      AurixWidgetController.ACTION_WIDGET_LIKE -> {
        val snap = AurixWidgetController.readSnapshot(this)
        val songId = player.currentMediaItem?.mediaId?.takeIf { it.isNotBlank() } ?: snap.songId
        if (songId.isBlank()) return
        serviceScope.launch {
          val nowFav = withContext(Dispatchers.IO) {
            runCatching {
              val dao = AurixDatabase.getInstance(applicationContext).aurixDao()
              val existing = dao.getFavoriteById(songId)
              if (existing != null) {
                dao.deleteFavorite(songId)
                false
              } else {
                val meta = player.currentMediaItem?.mediaMetadata
                dao.insertFavorite(
                  FavoriteSongEntity(
                    id = songId,
                    title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: snap.title.ifBlank { "Track" },
                    artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: snap.artist.ifBlank { "Artist" },
                    artworkUrl = meta?.artworkUri?.toString()?.takeIf { it.isNotBlank() } ?: snap.artworkUrl,
                    durationSeconds = (snap.durationMs / 1000L).coerceAtLeast(0L),
                    streamUrl = player.currentMediaItem?.localConfiguration?.uri?.toString().orEmpty(),
                    source = "Widget"
                  )
                )
                true
              }
            }.getOrDefault(!snap.isFavorite)
          }
          currentTrackIsFavorite = nowFav
          refreshSessionCustomLayout()
          AurixWidgetController.syncFavoriteState(this@PlaybackService, songId, nowFav)
        }
      }
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
    return mediaSession
  }

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0 || player.playbackState == Player.STATE_ENDED) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    AurixWidgetController.onLyricsSyncStateChanged = null
    monitorJob?.cancel()
    widgetTickerJob?.cancel()
    lyricsWidgetSchedulerJob?.cancel()
    crossfadeJob?.cancel()
    skipFadeJob?.cancel()
    recoveryJob?.cancel()
    serviceScope.cancel()
    releaseCrossfadeOutPlayer()
    AudioSpectrumBus.reset()
    runCatching { AudioEqualizerController.releaseSession() }
    runCatching {
      mediaSession?.run {
        runCatching { player.release() }
        runCatching { release() }
        mediaSession = null
      }
    }
    mainPlayer = null
    super.onDestroy()
  }

  companion object {
    const val CHANNEL_MEDIA_PLAYBACK = "aurix_media_playback"
    const val CUSTOM_COMMAND_TOGGLE_FAVORITE = "com.example.aurix.COMMAND_TOGGLE_FAVORITE"
    const val CUSTOM_COMMAND_CYCLE_REPEAT = "com.example.aurix.COMMAND_CYCLE_REPEAT"
    const val CUSTOM_COMMAND_MEDIA_OUTPUT = "com.example.aurix.COMMAND_MEDIA_OUTPUT"
    const val ACTION_SYNC_FAVORITE_STATE = "com.example.aurix.ACTION_SYNC_FAVORITE_STATE"
    const val EXTRA_SONG_ID = "extra_song_id"
    const val EXTRA_IS_FAVORITE = "extra_is_favorite"
    private const val MAX_CODEC_RECOVERY_ATTEMPTS = 2
    private const val CODEC_RECOVERY_DELAY_MS = 200L

    fun notifyFavoriteStateChanged(context: Context, songId: String, isFavorite: Boolean) {
      runCatching {
        val intent = Intent(context.applicationContext, PlaybackService::class.java).apply {
          action = ACTION_SYNC_FAVORITE_STATE
          putExtra(EXTRA_SONG_ID, songId)
          putExtra(EXTRA_IS_FAVORITE, isFavorite)
        }
        context.applicationContext.startService(intent)
      }
    }
  }
}
