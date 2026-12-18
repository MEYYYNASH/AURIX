package com.example.ui.screens.studio

import android.app.Application
import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.PreferencesManager
import com.example.lyrics.LrcParser
import com.example.model.LyricLine
import com.example.model.Song
import com.example.playback.PlaybackService
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File

/**
 * Dedicated StateFlow ViewModel feeding the 4-skin Now Playing Studio screen
 * from Media3 MediaController, DataStore PreferencesManager, and Palette cover cache.
 */
class NowPlayingStudioViewModel(application: Application) : AndroidViewModel(application) {
  private val prefs = PreferencesManager(application)
  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null

  private val _uiState = MutableStateFlow(
    PlayerUiState(
      song = Song(
        id = "",
        title = "",
        artist = "",
        artworkUrl = "",
        durationSeconds = 0L,
        streamUrl = ""
      )
    )
  )
  val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

  private val playerListener = object : Player.Listener {
    override fun onIsPlayingChanged(isPlaying: Boolean) {
      syncFromController()
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      syncFromController()
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
      syncFromController()
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
      syncFromController()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      syncFromController()
    }
  }

  init {
    observePreferences()
    connectMediaController()
    startPositionTicker()
  }

  private fun observePreferences() {
    viewModelScope.launch {
      prefs.playerSkin.collectLatest { skinId ->
        _uiState.update { it.copy(skin = PlayerSkin.fromId(skinId)) }
      }
    }
    viewModelScope.launch {
      prefs.studioNoirAccentHex.collectLatest { hex ->
        _uiState.update { it.copy(noirAccent = NoirAccent.fromHex(hex)) }
      }
    }
    viewModelScope.launch {
      prefs.language.collectLatest { lang ->
        _uiState.update { it.copy(language = lang) }
      }
    }
    viewModelScope.launch {
      prefs.reducedMotion.collectLatest { reduced ->
        _uiState.update { it.copy(reducedMotion = reduced) }
      }
    }
  }

  private fun connectMediaController() {
    val context: Context = getApplication()
    val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
    val future = MediaController.Builder(context, token).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        runCatching {
          val controller = future.get()
          mediaController = controller
          controller.addListener(playerListener)
          syncFromController()
        }
      },
      ContextCompat.getMainExecutor(context)
    )
  }

  private fun startPositionTicker() {
    viewModelScope.launch {
      while (isActive) {
        mediaController?.let { controller ->
          if (controller.isPlaying) {
            _uiState.update { state ->
              state.copy(
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.takeIf { it > 0L } ?: state.durationMs
              )
            }
          }
        }
        delay(120L)
      }
    }
  }

  private fun syncFromController() {
    val controller = mediaController ?: return
    val item = controller.currentMediaItem
    val meta = item?.mediaMetadata
    val song = Song(
      id = item?.mediaId ?: _uiState.value.song.id,
      title = meta?.title?.toString().orEmpty(),
      artist = meta?.artist?.toString().orEmpty(),
      artworkUrl = meta?.artworkUri?.toString().orEmpty(),
      durationSeconds = ((controller.duration.coerceAtLeast(0L)) / 1000L),
      streamUrl = item?.localConfiguration?.uri?.toString().orEmpty(),
      isFavorite = _uiState.value.isFavorite
    )
    _uiState.update { state ->
      state.copy(
        song = if (song.title.isNotBlank()) song else state.song,
        positionMs = controller.currentPosition.coerceAtLeast(0L),
        durationMs = controller.duration.takeIf { it > 0L } ?: state.durationMs,
        isPlaying = controller.isPlaying,
        shuffleEnabled = controller.shuffleModeEnabled,
        repeatEnabled = controller.repeatMode != Player.REPEAT_MODE_OFF,
        playbackSpeed = controller.playbackParameters.speed
      )
    }
    loadPaletteAndLocalLrc(song)
  }

  private fun loadPaletteAndLocalLrc(song: Song) {
    if (song.id.isBlank()) return
    val app = getApplication<Application>()
    viewModelScope.launch {
      val (palette, _) = StudioPaletteCache.loadPaletteAndBitmap(app, song.artworkUrl, song.source)
      val localLyrics = loadSidecarLrc(song.streamUrl)
      _uiState.update { current ->
        current.copy(
          paletteColors = palette,
          lyrics = if (localLyrics.isNotEmpty()) localLyrics else current.lyrics
        )
      }
    }
  }

  private fun loadSidecarLrc(streamUrl: String): List<LyricLine> {
    if (streamUrl.isBlank() || !streamUrl.startsWith("file://")) return emptyList()
    return runCatching {
      val audioPath = streamUrl.removePrefix("file://")
      val audioFile = File(audioPath)
      val lrcFile = File(audioFile.parentFile, "${audioFile.nameWithoutExtension}.lrc")
      if (!lrcFile.exists() || !lrcFile.canRead()) return emptyList()
      LrcParser.parse(lrcFile.readText()).lines.map { parsed ->
        LyricLine(timestampMs = parsed.timestampMs, text = parsed.text)
      }
    }.getOrDefault(emptyList())
  }

  fun selectTab(tab: PlayerTab) {
    _uiState.update { it.copy(activeTab = tab) }
  }

  fun cycleSkin(): PlayerSkin {
    val next = _uiState.value.skin.next()
    selectSkin(next)
    return next
  }

  fun selectSkin(skin: PlayerSkin) {
    _uiState.update { it.copy(skin = skin) }
    viewModelScope.launch { prefs.setPlayerSkin(skin.id) }
  }

  fun cycleNoirAccent(): NoirAccent {
    val next = _uiState.value.noirAccent.next()
    selectNoirAccent(next)
    return next
  }

  fun selectNoirAccent(accent: NoirAccent) {
    _uiState.update { it.copy(noirAccent = accent) }
    viewModelScope.launch { prefs.setStudioNoirAccentHex(accent.hex) }
  }

  fun togglePlayPause() {
    mediaController?.let { if (it.isPlaying) it.pause() else it.play() }
  }

  fun seekTo(ms: Long) {
    mediaController?.seekTo(ms.coerceAtLeast(0L))
    _uiState.update { it.copy(positionMs = ms.coerceAtLeast(0L)) }
  }

  fun next() {
    mediaController?.seekToNextMediaItem()
  }

  fun previous() {
    mediaController?.seekToPreviousMediaItem()
  }

  fun toggleShuffle() {
    mediaController?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled }
  }

  fun toggleRepeat() {
    mediaController?.let { controller ->
      controller.repeatMode =
        if (controller.repeatMode == Player.REPEAT_MODE_OFF) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
    }
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.75f, 1.5f)
    mediaController?.setPlaybackSpeed(clamped)
    _uiState.update { it.copy(playbackSpeed = clamped) }
  }

  override fun onCleared() {
    mediaController?.removeListener(playerListener)
    controllerFuture?.let { MediaController.releaseFuture(it) }
    super.onCleared()
  }
}
