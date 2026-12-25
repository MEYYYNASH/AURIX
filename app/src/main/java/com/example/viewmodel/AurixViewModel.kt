package com.example.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.provider.OpenableColumns
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.room.Room
import com.example.BuildConfig
import com.example.LocaleHelper
import com.example.R
import com.example.data.*
import com.example.lyrics.LrcParser
import com.example.lyrics.LyricsMatchOutcome
import com.example.lyrics.LyricsMatcher
import com.example.model.*
import com.example.playback.AudioEqualizerController
import com.example.playback.AudioOutputRoute
import com.example.playback.AudioOutputRouteInfo
import com.example.playback.AudioOutputRouter
import com.example.playback.AudioSpectrumBus
import com.example.playback.CrossfadeController
import com.example.playback.CrossfadeSettings
import com.example.playback.EqPreset
import com.example.playback.EqualizerUiState
import com.example.playback.FastPreviewController
import com.example.playback.FastPreviewState
import com.example.playback.PlaybackService
import com.example.recommendation.*
import com.example.ui.screens.BatchTagHelper
import com.example.ui.screens.BatchTagProgress
import com.example.ui.screens.BatchTagRequest
import com.example.ui.screens.UpdateLogoState
import com.example.widget.AurixWidgetController
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext

enum class DailyFeedCategory(
  val id: String,
  val label: String,
  val badgeText: String,
  val subtitle: String
) {
  TIKTOK_VIRAL("tiktok", "Today's Hits", "Today's Hits", "Trending hits & viral tracks today"),
  DAILY_CHARTS("charts", "Daily Top", "Daily Chart", "Global top songs on YouTube"),
  PHONK_EDITS("phonk", "Phonk & Edits", "Viral Edits", "Phonk & montage tracks from YouTube"),
  KHMER_ASIA("khmer", "Khmer & Asia", "Regional Hits", "Popular Khmer & Asian hits on YouTube")
}

data class NotificationNavTarget(
  val screenRoute: String,
  val libraryTab: Int = 0
)

data class AppErrorNotice(
  val id: Long = System.nanoTime(),
  val title: String,
  val message: String,
  val details: String? = null
)

data class DismissedPlayerSnapshot(
  val song: Song,
  val queue: List<Song>,
  val positionMs: Long
)

private data class PendingPlayRequest(
  val song: Song,
  val queue: List<Song>,
  val startPositionMs: Long = 0L
)

object AlbumGroupingPolicy {
  fun shouldIncludeAlbumGroup(
    albumTitle: String,
    autoTracks: List<Song>,
    hasCustomAlbum: Boolean,
    hasExplicitAlbumTracks: Boolean
  ): Boolean {
    if (hasCustomAlbum || hasExplicitAlbumTracks) return true
    if (autoTracks.isEmpty()) return false
    val cleanTitle = albumTitle.trim()
    if (cleanTitle.isBlank() || cleanTitle.equals("Unknown Album", ignoreCase = true)) {
      return false
    }
    if (autoTracks.size == 1 && autoTracks.all { it.source.equals("Downloaded", ignoreCase = true) }) {
      return false
    }
    return true
  }
}

class AurixViewModel(application: Application) : AndroidViewModel(application) {
  private val prefsManager = PreferencesManager(application)
  private val database = AurixDatabase.getInstance(application)
  private val dao = database.aurixDao()
  private val customLyricsRepository = CustomLyricsRepository(dao)
  private val analyticsRepository = ListeningAnalyticsRepository(dao)
  private val playSessionTracker = PlaySessionTracker()

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var mediaController: MediaController? = null
  private var pendingPlayRequest: PendingPlayRequest? = null

  private val _appError = MutableStateFlow<AppErrorNotice?>(null)
  val appError: StateFlow<AppErrorNotice?> = _appError.asStateFlow()

  private val vmExceptionHandler = CoroutineExceptionHandler { _, throwable ->
    if (throwable !is CancellationException) {
      reportError("Unexpected Error", throwable)
    }
  }

  fun reportError(
    title: String,
    throwable: Throwable? = null,
    fallbackMessage: String = "Something went wrong, but AURIX stayed open safely."
  ) {
    if (throwable is CancellationException) return
    if (throwable != null) {
      Log.e("AurixViewModel", title, throwable)
    }
    val rawMsg = throwable?.localizedMessage?.trim()?.takeIf { it.isNotBlank() }
    val displayMsg = rawMsg ?: fallbackMessage
    val detailsText = throwable?.let { err ->
      val type = err::class.java.simpleName.ifBlank { "Error" }
      val causeInfo = err.cause?.let { c ->
        " -> ${c::class.java.simpleName}: ${c.localizedMessage.orEmpty()}"
      }.orEmpty()
      "$type: ${err.localizedMessage ?: "No details"}$causeInfo"
    }
    _appError.value = AppErrorNotice(
      title = title.ifBlank { "Error" },
      message = displayMsg,
      details = detailsText
    )
  }

  fun dismissAppError() {
    _appError.value = null
  }

  private fun safeLaunch(
    context: CoroutineContext = EmptyCoroutineContext,
    errorTitle: String? = null,
    notifyUser: Boolean = true,
    block: suspend CoroutineScope.() -> Unit
  ): Job {
    return viewModelScope.launch(context + vmExceptionHandler) {
      try {
        block()
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        if (notifyUser && errorTitle != null) {
          reportError(errorTitle, t)
        } else {
          Log.e("AurixViewModel", errorTitle ?: "Background task error", t)
        }
      }
    }
  }

  private fun <T> Flow<T>.catchSafe(fallback: T, title: String? = null): Flow<T> =
    catch { err ->
      if (err is CancellationException) throw err
      Log.e("AurixViewModel", title ?: "Flow stream error", err)
      if (title != null && _appError.value == null) {
        reportError(title, err)
      }
      emit(fallback)
    }

  // Preferences States
  val themeMode = prefsManager.themeMode.stateIn(viewModelScope, SharingStarted.Lazily, "system")
  val accentColorHex = prefsManager.accentColor.stateIn(viewModelScope, SharingStarted.Lazily, "#007AFF")
  val dynamicAlbumTheme = prefsManager.dynamicAlbumTheme.stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val language = prefsManager.language.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    LocaleHelper.getPersistedLanguage(application)
  )
  val dynamicBg = prefsManager.dynamicBg.stateIn(viewModelScope, SharingStarted.Lazily, true)
  val dynamicBgDim: StateFlow<Float> = prefsManager.dynamicBgDim.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    PreferencesManager.DEFAULT_DYNAMIC_BG_DIM
  )
  val dynamicBgGlass: StateFlow<Float> = prefsManager.dynamicBgGlass.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    PreferencesManager.DEFAULT_DYNAMIC_BG_GLASS
  )
  val dynamicBgBlur: StateFlow<Float> = prefsManager.dynamicBgBlur.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    PreferencesManager.DEFAULT_DYNAMIC_BG_BLUR
  )
  val libraryRecentSearches: StateFlow<List<String>> = prefsManager.libraryRecentSearches.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    emptyList()
  )
  val lyricsAnim: StateFlow<String> = prefsManager.lyricsAnim.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    com.example.lyrics.LyricsAnimationStyle.DEFAULT_ID
  )
  val lyricsWidgetAnim: StateFlow<String> = prefsManager.lyricsWidgetAnim.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    com.example.lyrics.LyricsAnimationStyle.DEFAULT_ID
  )
  val khmerLyricsFont: StateFlow<String> = prefsManager.khmerLyricsFont.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    com.example.ui.theme.KhmerLyricsFont.DEFAULT_ID
  )
  val lyricsKhmerTranslationEnabled: StateFlow<Boolean> = prefsManager.lyricsKhmerTranslationEnabled.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    false
  )
  private val khmerLyricsTranslator: com.example.data.KhmerLyricsTranslatorRepository =
    com.example.data.MultiLanguageKhmerLyricsTranslator(
      cacheDir = java.io.File(getApplication<Application>().cacheDir, "khmer_lyrics_cache")
    )
  private val khmerTranslationCache =
    java.util.concurrent.ConcurrentHashMap<String, com.example.data.KhmerTranslationBatchResult>()
  private val khmerTranslationRetryTrigger = MutableStateFlow(0)
  private val _lyricsKhmerTranslationState = MutableStateFlow(LyricsKhmerTranslationState())
  val lyricsKhmerTranslationState: StateFlow<LyricsKhmerTranslationState> =
    _lyricsKhmerTranslationState.asStateFlow()
  val playerSkin: StateFlow<String> = prefsManager.playerSkin.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    "pop"
  )
  val playerSkinSyncApp: StateFlow<Boolean> = prefsManager.playerSkinSyncApp.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    true
  )
  val performanceMode: StateFlow<Boolean> = prefsManager.performanceMode.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    false
  )
  val miniPlayerFreeScrollEnabled: StateFlow<Boolean> = prefsManager.miniPlayerFreeScrollEnabled.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    true
  )
  private val _dismissedPlayerSnapshot = MutableStateFlow<DismissedPlayerSnapshot?>(null)
  val dismissedPlayerSnapshot: StateFlow<DismissedPlayerSnapshot?> = _dismissedPlayerSnapshot.asStateFlow()
  private val _abLoopState = MutableStateFlow(AbLoopState())
  val abLoopState: StateFlow<AbLoopState> = _abLoopState.asStateFlow()

  private val _backupBusy = MutableStateFlow(false)
  val backupBusy: StateFlow<Boolean> = _backupBusy.asStateFlow()

  private val _backupStatusMessage = MutableStateFlow<String?>(null)
  val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()
  val developerModeUnlocked: StateFlow<Boolean> = prefsManager.developerModeUnlocked.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    false
  )
  val developerModeEnabled: StateFlow<Boolean> = prefsManager.developerModeEnabled.stateIn(
    viewModelScope,
    SharingStarted.Eagerly,
    false
  )
  val allCustomLyrics: StateFlow<List<CustomLyricsEntity>> = customLyricsRepository.allCustomLyrics
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
  val customLyricsDraftCount: StateFlow<Int> = customLyricsRepository.draftCount
    .catchSafe(0)
    .stateIn(viewModelScope, SharingStarted.Eagerly, 0)
  val widgetCustomizerConfig: StateFlow<com.example.widget.WidgetCustomizerConfig> =
    prefsManager.widgetCustomizerConfig.stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      com.example.widget.WidgetCustomizerConfig.DEFAULT
    )
  val reducedMotion = prefsManager.reducedMotion.stateIn(viewModelScope, SharingStarted.Lazily, false)
  private val _onboardingCompleted = MutableStateFlow(prefsManager.isOnboardingCompletedSync())
  val onboardingCompleted: StateFlow<Boolean> = _onboardingCompleted.asStateFlow()
  val githubOwner = prefsManager.githubOwner.stateIn(viewModelScope, SharingStarted.Lazily, "MEYYYNASH")
  val githubRepo = prefsManager.githubRepo.stateIn(viewModelScope, SharingStarted.Lazily, "AURIX")
  val moodFlowEnabled: StateFlow<Boolean> = prefsManager.moodFlowEnabled
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val navStyle: StateFlow<String> = prefsManager.navStyle
    .stateIn(viewModelScope, SharingStarted.Eagerly, "split_search_orb")
  val navGlassTheme: StateFlow<String> = prefsManager.navGlassTheme
    .stateIn(viewModelScope, SharingStarted.Eagerly, "system")
  val navGlassBlur: StateFlow<Float> = prefsManager.navGlassBlur
    .stateIn(viewModelScope, SharingStarted.Eagerly, PreferencesManager.DEFAULT_GLASS_BLUR_DP)
  val glassSurfaceOpacity: StateFlow<Float> = prefsManager.glassSurfaceOpacity
    .stateIn(viewModelScope, SharingStarted.Eagerly, PreferencesManager.DEFAULT_GLASS_SURFACE_OPACITY)
  val glassStyle: StateFlow<String> = prefsManager.glassStyle
    .stateIn(viewModelScope, SharingStarted.Eagerly, PreferencesManager.DEFAULT_GLASS_STYLE)
  val glassTint: StateFlow<String> = prefsManager.glassTint
    .stateIn(viewModelScope, SharingStarted.Eagerly, PreferencesManager.DEFAULT_GLASS_TINT)
  val autoCleanYoutubeTitles: StateFlow<Boolean> = prefsManager.autoCleanYoutubeTitles
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val nowPlayingVisualizerEnabled: StateFlow<Boolean> = prefsManager.nowPlayingVisualizerEnabled
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val orbiCompanionTheme: StateFlow<String> = prefsManager.orbiCompanionTheme
    .stateIn(viewModelScope, SharingStarted.Eagerly, "aurora")
  val autoMusicEnabled: StateFlow<Boolean> = prefsManager.autoMusicEnabled
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  private val _autoMusicStatus = MutableStateFlow("Continuous smart queue ready")
  val autoMusicStatus: StateFlow<String> = _autoMusicStatus.asStateFlow()
  private val _isGeneratingAutoQueue = MutableStateFlow(false)
  val isGeneratingAutoQueue: StateFlow<Boolean> = _isGeneratingAutoQueue.asStateFlow()
  private val sessionRecentTrackIds = ArrayDeque<String>()
  private var autoQueueOnlineJob: Job? = null
  val widgetStyle: StateFlow<String> = prefsManager.widgetStyle
    .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.widget.WidgetStyle.DEFAULT_ID)
  val nowPlayingWidgetStyle: StateFlow<String> = prefsManager.nowPlayingWidgetStyle
    .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.widget.NowPlayingWidgetStyle.DEFAULT_ID)
  val widgetMatchSystemTheme: StateFlow<Boolean> = prefsManager.widgetMatchSystemTheme
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)
  val widgetShowLikeButton: StateFlow<Boolean> = prefsManager.widgetShowLikeButton
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val widgetShowLyrics: StateFlow<Boolean> = prefsManager.widgetShowLyrics
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  val autoPlayOnHeadphoneConnect: StateFlow<Boolean> = prefsManager.autoPlayOnHeadphoneConnect
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)
  val floatingMiniLyricsEnabled: StateFlow<Boolean> = prefsManager.floatingMiniLyricsEnabled
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)
  val autoLibraryCleanerEnabled: StateFlow<Boolean> = prefsManager.autoLibraryCleanerEnabled
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)
  @Volatile
  private var lastObservedAudioRoute: com.example.playback.AudioOutputRoute? = null
  val spectrumBars: StateFlow<FloatArray> = AudioSpectrumBus.bars

  // Search-Only Mode & YouTube Analyze/Download States
  private val _searchMode = MutableStateFlow("youtube_search") // "youtube_search" | "youtube"
  val searchMode: StateFlow<String> = _searchMode

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery

  private val _youtubeUrl = MutableStateFlow("")
  val youtubeUrl: StateFlow<String> = _youtubeUrl

  private val _youtubeAnalysis = MutableStateFlow<YoutubeAnalysisResult?>(null)
  val youtubeAnalysis: StateFlow<YoutubeAnalysisResult?> = _youtubeAnalysis

  private val _rawYoutubePlaylist = MutableStateFlow<YoutubePlaylistResult?>(null)

  private val _selectedYoutubeFormatId = MutableStateFlow<String?>(null)
  val selectedYoutubeFormatId: StateFlow<String?> = _selectedYoutubeFormatId

  private val _youtubeDownloadState = MutableStateFlow<YoutubeDownloadState>(YoutubeDownloadState.Idle)
  val youtubeDownloadState: StateFlow<YoutubeDownloadState> = _youtubeDownloadState

  private val _isAnalyzingYoutube = MutableStateFlow(false)
  val isAnalyzingYoutube: StateFlow<Boolean> = _isAnalyzingYoutube

  private val _youtubeError = MutableStateFlow<String?>(null)
  val youtubeError: StateFlow<String?> = _youtubeError

  private val _resolvingSongId = MutableStateFlow<String?>(null)
  val resolvingSongId: StateFlow<String?> = _resolvingSongId

  private val _formatSheetState = MutableStateFlow<YoutubeFormatSheetState>(YoutubeFormatSheetState.Closed)
  val formatSheetState: StateFlow<YoutubeFormatSheetState> = _formatSheetState

  private val youtubeExtractCache = ConcurrentHashMap<String, Pair<Long, ExtractedYoutubeData>>()
  private val retriedPlaybackIds = ConcurrentHashMap.newKeySet<String>()
  private var playResolveJob: Job? = null
  private var preResolveUpcomingJob: Job? = null
  private var formatSheetJob: Job? = null
  private var youtubeAnalyzeJob: Job? = null

  // OTA Update Engine (shared app-wide instance so BackgroundDownloadService stays synced)
  private val updateManager = UpdateManagerHolder.getInstance(application)
  val updateUiState: StateFlow<UpdateUiState> = updateManager.uiState

  private val _pendingNotificationNav = MutableStateFlow<NotificationNavTarget?>(null)
  val pendingNotificationNav: StateFlow<NotificationNavTarget?> = _pendingNotificationNav.asStateFlow()

  private val _logoIntroActive = MutableStateFlow(false)
  private var logoIntroPlayed = false
  private var logoTransitionJob: Job? = null

  val logoState: StateFlow<UpdateLogoState> = combine(
    _logoIntroActive,
    updateManager.uiState
  ) { introActive, state ->
    when (state.stage) {
      UpdateStage.Checking -> UpdateLogoState.Checking
      UpdateStage.Available -> UpdateLogoState.Available
      UpdateStage.Downloading -> if (state.isPaused) UpdateLogoState.Available else UpdateLogoState.Downloading
      UpdateStage.Verifying, UpdateStage.Installing -> UpdateLogoState.Installing
      UpdateStage.Done -> UpdateLogoState.Done
      UpdateStage.Error -> UpdateLogoState.Error
      UpdateStage.Idle, UpdateStage.UpToDate -> if (introActive) UpdateLogoState.Intro else UpdateLogoState.Idle
    }
  }.stateIn(viewModelScope, SharingStarted.Eagerly, UpdateLogoState.Idle)

  private val _showWhatsNewSheet = MutableStateFlow(false)
  val showWhatsNewSheet: StateFlow<Boolean> = _showWhatsNewSheet.asStateFlow()

  // Song Download States (mirrored from BackgroundDownloadRegistry so background transfers stay live)
  val songDownloadProgress: StateFlow<Map<String, Float>> = BackgroundDownloadRegistry.songDownloadProgress
  val downloadQueueItems: StateFlow<List<DownloadQueueItem>> = BackgroundDownloadRegistry.queueItems

  private val _playlistSelectionMode = MutableStateFlow(false)
  val playlistSelectionMode: StateFlow<Boolean> = _playlistSelectionMode.asStateFlow()

  private val _selectedPlaylistTrackIds = MutableStateFlow<Set<String>>(emptySet())
  val selectedPlaylistTrackIds: StateFlow<Set<String>> = _selectedPlaylistTrackIds.asStateFlow()

  private val _localDeletedOrAddedIds = MutableStateFlow<Set<String>>(emptySet())
  val downloadedSongIds: StateFlow<Set<String>> = combine(
    BackgroundDownloadRegistry.downloadedSongIds,
    _localDeletedOrAddedIds
  ) { registryIds, extraIds ->
    registryIds + extraIds
  }.stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  // Daily Chart & Viral Recommendations (auto-updates daily, TikTok Viral powered by iTunes)
  private val _selectedDailyFeed = MutableStateFlow(DailyFeedCategory.TIKTOK_VIRAL)
  val selectedDailyFeed: StateFlow<DailyFeedCategory> = _selectedDailyFeed

  private val _dailyUpdatedLabel = MutableStateFlow(formatTodayBadge())
  val dailyUpdatedLabel: StateFlow<String> = _dailyUpdatedLabel

  private val _dailyUpdatedJustNow = MutableStateFlow(false)
  val dailyUpdatedJustNow: StateFlow<Boolean> = _dailyUpdatedJustNow

  private val dailyFeedCache = mutableMapOf<Pair<String, DailyFeedCategory>, List<Song>>()
  private var lastFeedDateKey: String = todayDateKey()
  private var feedJob: Job? = null

  private val _rawFeatured = MutableStateFlow<List<Song>>(emptyList())
  private val _isLoadingFeatured = MutableStateFlow(false)
  val isLoadingFeatured: StateFlow<Boolean> = _isLoadingFeatured

  private val _featuredError = MutableStateFlow<String?>(null)
  val featuredError: StateFlow<String?> = _featuredError

  // Popular Songs from YouTube ("Song List" on Home)
  private val _rawPopularYoutube = MutableStateFlow<List<Song>>(emptyList())
  private val _isLoadingPopularYoutube = MutableStateFlow(false)
  val isLoadingPopularYoutube: StateFlow<Boolean> = _isLoadingPopularYoutube.asStateFlow()

  // TikTok Viral Chart Songs fetched via NewPipeExtractor ("TikTok Viral" on Home)
  private val _rawTiktokViralNewPipe = MutableStateFlow<List<Song>>(emptyList())
  private val _isLoadingTiktokViralNewPipe = MutableStateFlow(false)
  val isLoadingTiktokViralNewPipe: StateFlow<Boolean> = _isLoadingTiktokViralNewPipe.asStateFlow()

  // New Albums from Apple Charts / iTunes ("New Albums" on Home)
  private val _rawNewAlbums = MutableStateFlow<List<FeaturedAlbumItem>>(emptyList())
  private val _isLoadingNewAlbums = MutableStateFlow(false)
  val isLoadingNewAlbums: StateFlow<Boolean> = _isLoadingNewAlbums.asStateFlow()

  private val _remoteAlbumInfo = MutableStateFlow<AlbumInfo?>(null)
  private val _isShowingRemoteAlbum = MutableStateFlow(false)
  private var remoteAlbumJob: Job? = null

  private val _rawSearchResults = MutableStateFlow<List<Song>>(emptyList())
  private val _isSearching = MutableStateFlow(false)
  val isSearching: StateFlow<Boolean> = _isSearching

  private val _searchError = MutableStateFlow<String?>(null)
  val searchError: StateFlow<String?> = _searchError

  private data class SearchDispatch(
    val query: String,
    val mode: SearchMode,
    val debounceMs: Long,
    val nonce: Long
  )

  private val _searchModeEnum = MutableStateFlow(SearchMode.YouTubeSearch)
  private val _searchDispatch = MutableSharedFlow<SearchDispatch>(
    extraBufferCapacity = 16,
    onBufferOverflow = BufferOverflow.DROP_OLDEST
  )
  private var searchDispatchNonce = 0L
  private val _searchUiState = MutableStateFlow<SearchUiState>(SearchUiState.Idle)

  val hiddenSongIds: StateFlow<Set<String>> = prefsManager.hiddenSongIds
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())
  val blockedArtists: StateFlow<Set<String>> = prefsManager.blockedArtists
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  private fun normalizeArtistKey(artist: String): String {
    return artist.trim().lowercase(Locale.ROOT)
  }

  private fun isTrackVisible(
    song: Song,
    hiddenIds: Set<String>,
    blocked: Set<String>
  ): Boolean {
    return song.id !in hiddenIds &&
      normalizeArtistKey(song.artist) !in blocked
  }

  private val albumCoverEntities: StateFlow<Map<String, AlbumCoverEntity>> = dao.observeAlbumCovers()
    .map { list -> list.associateBy { it.albumId } }
    .catch { emit(emptyMap()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  private val customAlbumEntities: StateFlow<List<CustomAlbumEntity>> = dao.observeCustomAlbums()
    .catch { emit(emptyList()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val customAlbumTrackEntities: StateFlow<List<AlbumTrackEntity>> = dao.observeAllAlbumTracks()
    .catch { emit(emptyList()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val deletedAlbumIds: StateFlow<Set<String>> = dao.observeDeletedAlbumIds()
    .map { it.toSet() }
    .catch { emit(emptySet()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  private val _selectedAlbumId = MutableStateFlow<String?>(null)

  private val _isFindingLocalCovers = MutableStateFlow(false)
  val isFindingLocalCovers: StateFlow<Boolean> = _isFindingLocalCovers.asStateFlow()

  private val _localCoverSearchProgress = MutableStateFlow<Pair<Int, Int>?>(null)
  val localCoverSearchProgress: StateFlow<Pair<Int, Int>?> = _localCoverSearchProgress.asStateFlow()

  private val localCoverSearchSemaphore = Semaphore(3)
  private val localCoverSearchActiveIds = ConcurrentHashMap.newKeySet<String>()

  private val _isBatchDownloadingLyrics = MutableStateFlow(false)
  val isBatchDownloadingLyrics: StateFlow<Boolean> = _isBatchDownloadingLyrics.asStateFlow()

  private val _batchLyricsProgress = MutableStateFlow<Pair<Int, Int>?>(null)
  val batchLyricsProgress: StateFlow<Pair<Int, Int>?> = _batchLyricsProgress.asStateFlow()

  private val batchLyricsSemaphore = Semaphore(4)

  private fun effectiveArtworkForSong(song: Song, covers: Map<String, AlbumCoverEntity>): Song {
    val albumName = song.album.ifBlank { "Unknown Album" }
    val artistName = song.artist.ifBlank { "Unknown Artist" }
    val albumId = computeAlbumId(albumName, artistName)
    val custom = covers[albumId]
    if (custom != null && custom.coverPath.isNotBlank()) {
      return song.copy(artworkUrl = custom.coverPath)
    }
    if (song.id.startsWith("album_track_")) {
      val placeholderAlbumId = computeAlbumId("Album Title", "Artist Name")
      val placeholderCustom = covers[placeholderAlbumId]
      if (placeholderCustom != null && placeholderCustom.coverPath.isNotBlank()) {
        return song.copy(artworkUrl = placeholderCustom.coverPath)
      }
    }
    return song
  }

  private val rawFavorites: StateFlow<List<Song>> = combine(
    dao.getFavorites().catch { emit(emptyList()) },
    albumCoverEntities
  ) { list, covers ->
    list.map {
      val base = Song(
        id = it.id,
        title = it.title,
        artist = it.artist,
        artworkUrl = it.artworkUrl,
        durationSeconds = it.durationSeconds,
        streamUrl = it.streamUrl,
        source = it.source,
        isFavorite = true,
        addedAtMs = it.timestamp
      )
      TrackMetadataClassifier.enrich(effectiveArtworkForSong(base, covers))
    }
  }
    .catchSafe(emptyList(), "Favorites Error")
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val favoriteIds: StateFlow<Set<String>> = rawFavorites.map { list ->
    list.map { it.id }.toSet()
  }
    .catchSafe(emptySet())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val youtubePlaylist: StateFlow<YoutubePlaylistResult?> = combine(
    _rawYoutubePlaylist,
    favoriteIds,
    hiddenSongIds,
    blockedArtists,
    customAlbumEntities
  ) { playlist, favs, hidden, blocked, customAlbums ->
    playlist?.let { pl ->
      val visibleTracks = pl.tracks
        .filter { isTrackVisible(it, hidden, blocked) }
        .map { it.copy(isFavorite = it.id in favs) }
      val expectedAlbumId = "yt_playlist_${pl.playlistId}"
      val isSaved = customAlbums.any { it.albumId == expectedAlbumId }
      pl.copy(
        tracks = visibleTracks,
        savedAlbumId = if (isSaved) expectedAlbumId else null
      )
    }
  }
    .catchSafe(null)
    .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val favorites: StateFlow<List<Song>> = combine(
    rawFavorites,
    hiddenSongIds,
    blockedArtists
  ) { list, hidden, blocked ->
    list.filter { isTrackVisible(it, hidden, blocked) }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val featuredTracks: StateFlow<List<Song>> = combine(
    _rawFeatured,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { tracks, favs, hidden, blocked ->
    tracks
      .filter { isTrackVisible(it, hidden, blocked) }
      .map { it.copy(isFavorite = it.id in favs) }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val searchResults: StateFlow<List<Song>> = combine(
    _rawSearchResults,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { tracks, favs, hidden, blocked ->
    tracks
      .filter { isTrackVisible(it, hidden, blocked) }
      .map { it.copy(isFavorite = it.id in favs) }
  }
    .catchSafe(emptyList(), "Search Filter Error")
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val searchUiState: StateFlow<SearchUiState> = combine(
    _searchUiState,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { state, favs, hidden, blocked ->
    if (state is SearchUiState.Results) {
      val visible = state.items
        .filter { isTrackVisible(it, hidden, blocked) }
        .map { it.copy(isFavorite = it.id in favs) }
      if (visible.isEmpty()) SearchUiState.Empty else SearchUiState.Results(visible)
    } else {
      state
    }
  }
    .catchSafe(SearchUiState.Idle, "Search State Error")
    .stateIn(viewModelScope, SharingStarted.Eagerly, SearchUiState.Idle)

  private val rawLocalSongs: StateFlow<List<Song>> = combine(
    dao.getLocalSongs().catch { emit(emptyList()) },
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { list, favs, hidden, blocked ->
    list.map {
      TrackMetadataClassifier.enrich(
        Song(
          id = it.id,
          title = it.title,
          artist = it.artist.ifBlank { "Unknown Artist" },
          artworkUrl = if (it.artworkUrl == APP_ICON_ARTWORK) "" else it.artworkUrl,
          durationSeconds = it.durationSeconds,
          streamUrl = it.streamUrl,
          source = it.source,
          isFavorite = it.id in favs,
          album = it.album.trim().takeUnless { alb -> alb.equals("Unknown Album", ignoreCase = true) }.orEmpty(),
          trackNumber = it.trackNumber,
          year = it.year,
          addedAtMs = it.addedAt
        )
      )
    }.filter { isTrackVisible(it, hidden, blocked) }
  }
    .catchSafe(emptyList(), "Local Songs Error")
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val _trackOverrides = MutableStateFlow<Map<String, TrackMetadataOverride>>(emptyMap())
  val trackOverrides: StateFlow<Map<String, TrackMetadataOverride>> = _trackOverrides.asStateFlow()

  val localSongs: StateFlow<List<Song>> = combine(
    rawLocalSongs,
    albumCoverEntities,
    _trackOverrides
  ) { list, covers, overrides ->
    list.map { raw ->
      val withOverride = overrides[raw.id]?.applyTo(raw) ?: raw
      effectiveArtworkForSong(withOverride, covers)
    }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  // Qualified play logs (only plays >= 30 seconds of active playback) filtered by visibility
  val qualifiedPlayLogs: StateFlow<List<PlayLogRecord>> = combine(
    analyticsRepository.observeQualifiedPlayLogs().catch { emit(emptyList()) },
    favoriteIds,
    hiddenSongIds,
    blockedArtists,
    albumCoverEntities
  ) { logs, favs, hidden, blocked, covers ->
    logs
      .filter { isTrackVisible(it.song, hidden, blocked) }
      .map { record ->
        val updatedSong = effectiveArtworkForSong(record.song, covers).copy(
          isFavorite = record.song.id in favs
        )
        record.copy(song = updatedSong)
      }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  // Last 20 unique songs, newest first, sourced strictly from qualified 30s+ play logs
  val recentlyPlayed: StateFlow<List<Song>> = qualifiedPlayLogs.map { logs ->
    RecommendationEngine.recentlyPlayed(logs, limit = 20)
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val rawDiscoverWeekly: StateFlow<DiscoverWeeklyPlaylist?> =
    analyticsRepository.observeDiscoverWeekly()
      .catch { emit(null) }
      .stateIn(viewModelScope, SharingStarted.Eagerly, null)

  val discoverWeekly: StateFlow<DiscoverWeeklyPlaylist?> = combine(
    rawDiscoverWeekly,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { playlist, favs, hidden, blocked ->
    playlist?.let { dw ->
      val visible = dw.tracks
        .filter { isTrackVisible(it, hidden, blocked) }
        .map { it.copy(isFavorite = it.id in favs) }
      if (visible.isEmpty()) null else dw.copy(tracks = visible)
    }
  }
    .catchSafe(null)
    .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val popularYoutubeSongs: StateFlow<List<Song>> = combine(
    _rawPopularYoutube,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { tracks, favs, hidden, blocked ->
    tracks
      .filter { isTrackVisible(it, hidden, blocked) }
      .map { it.copy(isFavorite = it.id in favs) }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val tiktokViralNewPipeSongs: StateFlow<List<Song>> = combine(
    _rawTiktokViralNewPipe,
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { tracks, favs, hidden, blocked ->
    tracks
      .filter { isTrackVisible(it, hidden, blocked) }
      .map { it.copy(isFavorite = it.id in favs) }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val storedCatalogSongs: StateFlow<List<Song>> = analyticsRepository.observeStoredCatalogSongs()
    .catch { emit(emptyList()) }
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val richPlayHistory: StateFlow<List<RichPlayRecord>> = combine(
    analyticsRepository.observeRichPlayHistory().catch { emit(emptyList()) },
    favoriteIds,
    hiddenSongIds,
    blockedArtists
  ) { logs, favs, hidden, blocked ->
    logs
      .filter { it.song.id !in hidden && normalizeArtistKey(it.song.artist) !in blocked }
      .map { rec -> rec.copy(song = rec.song.copy(isFavorite = rec.song.id in favs)) }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val catalogTracks: StateFlow<List<Song>> = combine(
    featuredTracks,
    popularYoutubeSongs,
    tiktokViralNewPipeSongs,
    localSongs,
    combine(favorites, storedCatalogSongs) { favs, stored -> favs + stored }
  ) { featured, popularYt, tiktokCharts, local, extra ->
    (popularYt + tiktokCharts + featured + local + extra)
      .distinctBy { it.id }
      .map { TrackMetadataClassifier.enrich(it) }
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val _moodFlowCurrentPick = MutableStateFlow<MoodFlowPick?>(null)
  val moodFlowCurrentPick: StateFlow<MoodFlowPick?> = _moodFlowCurrentPick.asStateFlow()

  val smartRecommendations: StateFlow<List<RecommendedTrack>> = combine(
    qualifiedPlayLogs,
    catalogTracks
  ) { logs, catalog ->
    RecommendationEngine.smartRecommendations(logs, catalog, limit = 12)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val _mostPlayedFilter = MutableStateFlow(MostPlayedFilter.WEEK)
  val mostPlayedFilter: StateFlow<MostPlayedFilter> = _mostPlayedFilter

  val mostPlayed: StateFlow<List<RankedTrack>> = combine(
    qualifiedPlayLogs,
    _mostPlayedFilter
  ) { logs, filter ->
    RecommendationEngine.mostPlayed(logs, filter, limit = 25)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val moodPlaylists: StateFlow<List<MoodPlaylist>> = catalogTracks.map { catalog ->
    RecommendationEngine.buildMoodPlaylists(catalog)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val musicDna: StateFlow<MusicDnaProfile> = qualifiedPlayLogs.map { logs ->
    RecommendationEngine.buildMusicDna(logs)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(RecommendationEngine.buildMusicDna(emptyList()))
    .stateIn(
      viewModelScope,
      SharingStarted.Lazily,
      RecommendationEngine.buildMusicDna(emptyList())
    )

  val monthlyRecap: StateFlow<MonthlyRecapSummary> = combine(
    qualifiedPlayLogs,
    richPlayHistory,
    musicDna,
    favorites
  ) { logs, rich, dna, favs ->
    MonthlyRecapCalculator.buildRecap(
      playLogs = logs,
      richHistory = rich,
      musicDna = dna,
      favorites = favs
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(
      MonthlyRecapCalculator.buildRecap(
        playLogs = emptyList(),
        richHistory = emptyList(),
        musicDna = RecommendationEngine.buildMusicDna(emptyList()),
        favorites = emptyList()
      )
    )
    .stateIn(
      viewModelScope,
      SharingStarted.Lazily,
      MonthlyRecapCalculator.buildRecap(
        playLogs = emptyList(),
        richHistory = emptyList(),
        musicDna = RecommendationEngine.buildMusicDna(emptyList()),
        favorites = emptyList()
      )
    )

  val trendingTracks: StateFlow<List<RankedTrack>> = qualifiedPlayLogs.map { logs ->
    RecommendationEngine.trendingTracks(logs, limit = 15)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val risingArtists: StateFlow<List<RisingArtist>> = qualifiedPlayLogs.map { logs ->
    RecommendationEngine.risingArtists(logs, limit = 10)
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private val songFeedback: StateFlow<Map<String, Boolean>> = analyticsRepository.observeSongFeedback()
    .catch { emit(emptyMap()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

  private val _mixRefreshSalt = MutableStateFlow(0)

  val artistMixes: StateFlow<List<ArtistMix>> = combine(
    qualifiedPlayLogs,
    richPlayHistory,
    favorites,
    songFeedback,
    catalogTracks
  ) { logs, rich, favs, fb, catalog ->
    RecommendationEngine.buildArtistMixes(
      playLogs = logs,
      richHistory = rich,
      favorites = favs,
      feedback = fb,
      catalog = catalog,
      limit = 6
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val myMixes: StateFlow<List<PersonalMix>> = combine(
    qualifiedPlayLogs,
    richPlayHistory,
    favorites,
    songFeedback,
    combine(catalogTracks, _mixRefreshSalt) { catalog, salt -> catalog to salt }
  ) { logs, rich, favs, fb, (catalog, salt) ->
    RecommendationEngine.buildMyMixes(
      playLogs = logs,
      richHistory = rich,
      favorites = favs,
      feedback = fb,
      catalog = catalog,
      refreshSalt = salt,
      maxMixes = 4
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val dailyDiscovery: StateFlow<PersonalMix?> = combine(
    qualifiedPlayLogs,
    richPlayHistory,
    favorites,
    songFeedback,
    combine(catalogTracks, _mixRefreshSalt) { catalog, salt -> catalog to salt }
  ) { logs, rich, favs, fb, (catalog, salt) ->
    RecommendationEngine.buildDailyDiscovery(
      playLogs = logs,
      richHistory = rich,
      favorites = favs,
      feedback = fb,
      catalog = catalog,
      refreshSalt = salt,
      limit = 20
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(null)
    .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val favoritesMix: StateFlow<PersonalMix?> = combine(
    favorites,
    catalogTracks,
    songFeedback
  ) { favs, catalog, fb ->
    RecommendationEngine.buildFavoritesMix(
      favorites = favs,
      catalog = catalog,
      feedback = fb,
      limit = 24
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(null)
    .stateIn(viewModelScope, SharingStarted.Lazily, null)

  val recentPlayEntries: StateFlow<List<RecentPlayEntry>> = combine(
    qualifiedPlayLogs,
    richPlayHistory
  ) { logs, rich ->
    RecommendationEngine.buildRecentPlayEntries(
      playLogs = logs,
      richHistory = rich,
      limit = 12
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val recentlyAddedSongs: StateFlow<List<Song>> = localSongs.map { list ->
    list.take(16)
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private fun buildDefaultExampleAlbum(
    featured: List<Song>,
    favs: Set<String>,
    hidden: Set<String>,
    covers: Map<String, AlbumCoverEntity>
  ): AlbumInfo {
    val defaultDurations = listOf(192L, 218L, 174L, 245L, 203L)
    val baseTracks = (0 until 5).mapNotNull { idx ->
      val id = "album_track_${idx + 1}"
      if (id in hidden) return@mapNotNull null
      val backing = featured.getOrNull(idx)
      val duration = backing?.fullDurationSeconds?.takeIf { it > 0L }
        ?: backing?.durationSeconds?.takeIf { it > 0L }
        ?: defaultDurations[idx]
      Song(
        id = id,
        title = "Track Title ${idx + 1}",
        artist = "Artist Name",
        artworkUrl = "",
        durationSeconds = duration,
        streamUrl = backing?.streamUrl.orEmpty(),
        source = backing?.source ?: "Album",
        isFavorite = id in favs,
        fullDurationSeconds = duration,
        album = "Album Title",
        trackNumber = idx + 1,
        year = ""
      )
    }
    val rawInfo = AudioMetadataReader.deriveAlbumHeaderFromTracks(
      tracks = baseTracks,
      customCovers = covers,
      fallbackTitle = "Album Title",
      fallbackArtist = "Artist Name"
    )
    val effectiveTracks = rawInfo.tracks.map { effectiveArtworkForSong(it, covers) }
    return rawInfo.copy(tracks = effectiveTracks)
  }

  val allSongsForAlbumPicker: StateFlow<List<Song>> = combine(
    localSongs,
    favorites,
    recentlyPlayed,
    featuredTracks,
    combine(popularYoutubeSongs, tiktokViralNewPipeSongs, searchResults) { popYt, tiktokCharts, search ->
      popYt + tiktokCharts + search
    }
  ) { local, favs, recent, featured, ytAndSearch ->
    (local + favs + recent + featured + ytAndSearch).distinctBy { it.id }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val albumMetaFlow = combine(
    customAlbumEntities,
    customAlbumTrackEntities,
    deletedAlbumIds,
    blockedArtists
  ) { customAlbums, albumTracks, deletedIds, blocked ->
    AlbumMetaSnapshot(customAlbums, albumTracks, deletedIds, blocked)
  }

  private data class AlbumMetaSnapshot(
    val customAlbums: List<CustomAlbumEntity>,
    val albumTracks: List<AlbumTrackEntity>,
    val deletedIds: Set<String>,
    val blockedArtists: Set<String>
  )

  val libraryAlbums: StateFlow<List<AlbumInfo>> = combine(
    rawLocalSongs,
    featuredTracks,
    favoriteIds,
    hiddenSongIds,
    albumCoverEntities
  ) { local, featured, favs, hidden, covers ->
    RawAlbumInputs(local, featured, favs, hidden, covers)
  }.combine(albumMetaFlow) { raw, meta ->
    val local = raw.local
    val featured = raw.featured
    val favs = raw.favs
    val hidden = raw.hidden
    val covers = raw.covers

    val customById = meta.customAlbums.associateBy { it.albumId }
    val customTracksByAlbumId = meta.albumTracks
      .groupBy { it.albumId }
      .mapValues { (albumId, entities) ->
        entities.mapNotNull { entity ->
          val song = TrackMetadataClassifier.enrich(
            Song(
              id = entity.songId,
              title = entity.title,
              artist = entity.artist.ifBlank { "Unknown Artist" },
              artworkUrl = entity.artworkUrl,
              durationSeconds = entity.durationSeconds,
              streamUrl = entity.streamUrl,
              source = entity.source,
              isFavorite = entity.songId in favs,
              genre = entity.genre,
              bpm = entity.bpm,
              mood = entity.mood,
              album = entity.albumName.ifBlank { customById[albumId]?.title.orEmpty() },
              trackNumber = entity.trackNumber,
              year = entity.year
            )
          )
          if (!isTrackVisible(song, hidden, meta.blockedArtists)) return@mapNotNull null
          val albumCover = covers[albumId]?.coverPath?.takeIf { it.isNotBlank() }
          if (albumCover != null) song.copy(artworkUrl = albumCover)
          else effectiveArtworkForSong(song, covers)
        }
      }

    val autoGroups: Map<String, List<Song>> = if (local.isEmpty()) {
      emptyMap()
    } else {
      local
        .filter { song ->
          val cleanAlbum = song.album.trim()
          cleanAlbum.isNotEmpty() && !cleanAlbum.equals("Unknown Album", ignoreCase = true)
        }
        .groupBy { song ->
          computeAlbumId(
            albumName = song.album.trim(),
            artistName = song.artist.ifBlank { "Unknown Artist" }
          )
        }
    }

    val orderedIds = LinkedHashSet<String>().apply {
      meta.customAlbums.forEach { add(it.albumId) }
      autoGroups.keys.forEach { add(it) }
      customTracksByAlbumId.keys.forEach { add(it) }
    }.filterNot { it in meta.deletedIds }

    val built = orderedIds.mapNotNull { albumId ->
      val customMeta = customById[albumId]
      val autoTracks = autoGroups[albumId].orEmpty().sortedWith(
        compareBy<Song> { if (it.trackNumber > 0) it.trackNumber else Int.MAX_VALUE }
          .thenBy { it.title.lowercase(Locale.ROOT) }
      )
      val explicitTracks = customTracksByAlbumId[albumId].orEmpty()
      val mergedTracks = (autoTracks + explicitTracks).distinctBy { it.id }

      val resolvedAlbumTitleForPolicy = customMeta?.title?.trim().takeUnless { it.isNullOrEmpty() }
        ?: autoTracks.firstOrNull()?.album?.trim().orEmpty()
      if (!AlbumGroupingPolicy.shouldIncludeAlbumGroup(
          albumTitle = resolvedAlbumTitleForPolicy,
          autoTracks = autoTracks,
          hasCustomAlbum = customMeta != null,
          hasExplicitAlbumTracks = explicitTracks.isNotEmpty()
        )
      ) {
        return@mapNotNull null
      }

      if (customMeta == null && mergedTracks.isEmpty()) return@mapNotNull null

      val header = AudioMetadataReader.deriveAlbumHeaderFromTracks(
        tracks = mergedTracks,
        customCovers = covers,
        fallbackTitle = customMeta?.title ?: "Unknown Album",
        fallbackArtist = customMeta?.artist?.ifBlank { "Unknown Artist" } ?: "Unknown Artist"
      )
      val resolvedTitle = customMeta?.title?.ifBlank { header.title } ?: header.title
      val resolvedArtist = customMeta?.artist?.takeIf { it.isNotBlank() } ?: header.artist
      val resolvedYear = customMeta?.year?.takeIf { it.isNotBlank() } ?: header.year
      val customCover = covers[albumId]?.coverPath?.takeIf { it.isNotBlank() }
      val finalTracks = mergedTracks.map { track ->
        if (customCover != null) track.copy(artworkUrl = customCover)
        else effectiveArtworkForSong(track, covers)
      }
      header.copy(
        albumId = albumId,
        title = resolvedTitle,
        artist = resolvedArtist,
        year = resolvedYear,
        tracks = finalTracks
      )
    }

    val defaultExampleId = computeAlbumId("Album Title", "Artist Name")
    if (built.isEmpty() && local.isEmpty() && defaultExampleId !in meta.deletedIds) {
      listOf(buildDefaultExampleAlbum(featured, favs, hidden, covers))
    } else {
      built
    }
  }
    .catchSafe(emptyList(), "Albums Load Error")
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private data class RawAlbumInputs(
    val local: List<Song>,
    val featured: List<Song>,
    val favs: Set<String>,
    val hidden: Set<String>,
    val covers: Map<String, AlbumCoverEntity>
  )

  val newAlbums: StateFlow<List<FeaturedAlbumItem>> = combine(
    _rawNewAlbums,
    libraryAlbums,
    blockedArtists
  ) { remote, local, blocked ->
    val remoteFiltered = remote.filter { normalizeArtistKey(it.artist) !in blocked }
    if (remoteFiltered.isNotEmpty()) {
      remoteFiltered
    } else {
      local.map { alb ->
        FeaturedAlbumItem(
          id = alb.albumId,
          collectionId = "",
          title = alb.title,
          artist = alb.artist,
          artworkUrl = alb.coverUrl ?: alb.automaticCoverUrl.orEmpty(),
          year = alb.year,
          source = "Library",
          localAlbumId = alb.albumId
        )
      }
    }
  }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val newForYouItems: StateFlow<List<NewForYouItem>> = combine(
    qualifiedPlayLogs,
    favorites,
    catalogTracks,
    newAlbums
  ) { logs, favs, catalog, albums ->
    RecommendationEngine.buildNewForYou(
      playLogs = logs,
      favorites = favs,
      catalog = catalog,
      newAlbums = albums,
      limit = 18
    )
  }
    .flowOn(Dispatchers.Default)
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  val activeAlbumInfo: StateFlow<AlbumInfo> = combine(
    libraryAlbums,
    _selectedAlbumId,
    _isShowingRemoteAlbum,
    _remoteAlbumInfo,
    favoriteIds
  ) { albums, selectedId, showingRemote, remoteAlbum, favs ->
    if (showingRemote && remoteAlbum != null) {
      remoteAlbum.copy(tracks = remoteAlbum.tracks.map { it.copy(isFavorite = it.id in favs) })
    } else {
      val fallback = albums.firstOrNull() ?: AlbumInfo(
        albumId = computeAlbumId("Album Title", "Artist Name"),
        title = "Album Title",
        artist = "Artist Name",
        year = "",
        coverUrl = null,
        automaticCoverUrl = null,
        tracks = emptyList()
      )
      if (selectedId != null) {
        albums.firstOrNull { it.albumId == selectedId } ?: fallback
      } else {
        fallback
      }
    }
  }
    .catchSafe(
      AlbumInfo(
        albumId = computeAlbumId("Album Title", "Artist Name"),
        title = "Album Title",
        artist = "Artist Name",
        year = "",
        coverUrl = null,
        automaticCoverUrl = null,
        tracks = emptyList()
      )
    )
    .stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      AlbumInfo(
        albumId = computeAlbumId("Album Title", "Artist Name"),
        title = "Album Title",
        artist = "Artist Name",
        year = "",
        coverUrl = null,
        automaticCoverUrl = null,
        tracks = emptyList()
      )
    )

  val albumTracks: StateFlow<List<Song>> = activeAlbumInfo
    .map { it.tracks }
    .catchSafe(emptyList())
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  val isAlbumAddedToLibrary: StateFlow<Boolean> = combine(
    albumTracks,
    favoriteIds
  ) { tracks, favs ->
    tracks.isNotEmpty() && tracks.all { it.id in favs }
  }
    .catchSafe(false)
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val isAlbumDownloaded: StateFlow<Boolean> = combine(
    albumTracks,
    downloadedSongIds
  ) { tracks, downloaded ->
    tracks.isNotEmpty() && tracks.all { it.id in downloaded }
  }
    .catchSafe(false)
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  private val _rawCurrentSong = MutableStateFlow<Song?>(null)
  val currentSong: StateFlow<Song?> = combine(
    _rawCurrentSong,
    favoriteIds,
    albumCoverEntities,
    _trackOverrides
  ) { song, favs, covers, overrides ->
    song?.let {
      val withOverride = overrides[it.id]?.applyTo(it) ?: it
      val withAlbumArt = effectiveArtworkForSong(withOverride, covers)
      withAlbumArt.copy(isFavorite = withAlbumArt.id in favs)
    }
  }
    .catchSafe(null)
    .stateIn(viewModelScope, SharingStarted.Lazily, null)

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying

  private val _currentPosition = MutableStateFlow(0L)
  val currentPosition: StateFlow<Long> = _currentPosition

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs

  private val _queue = MutableStateFlow<List<Song>>(emptyList())
  val queue: StateFlow<List<Song>> = _queue

  private val _shuffleEnabled = MutableStateFlow(false)
  val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled

  private val _repeatEnabled = MutableStateFlow(false)
  val repeatEnabled: StateFlow<Boolean> = _repeatEnabled

  private val _playbackSpeed = MutableStateFlow(1.0f)
  val playbackSpeed: StateFlow<Float> = _playbackSpeed

  private val _sleepMinutes = MutableStateFlow(0)
  val sleepMinutes: StateFlow<Int> = _sleepMinutes

  private val _sleepRemainingSeconds = MutableStateFlow(0L)
  val sleepRemainingSeconds: StateFlow<Long> = _sleepRemainingSeconds

  private val _sleepEndOfTrack = MutableStateFlow(false)
  val sleepEndOfTrack: StateFlow<Boolean> = _sleepEndOfTrack

  private val _lyrics = MutableStateFlow<LyricsResult?>(null)
  val lyrics: StateFlow<LyricsResult?> = _lyrics

  private val _lyricOffsetMs = MutableStateFlow(0L)
  val lyricOffsetMs: StateFlow<Long> = _lyricOffsetMs

  val verifiedLyricsIds: StateFlow<Set<String>> = combine(
    dao.observeVerifiedLyricsSongIds().catch { emit(emptyList()) },
    customLyricsRepository.customLyricsSongIds.catch { emit(emptyList()) }
  ) { cachedIds, customIds ->
    (cachedIds + customIds).toSet()
  }
    .catch { emit(emptySet()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val equalizerState: StateFlow<EqualizerUiState> = AudioEqualizerController.state
  val audioOutputInfo: StateFlow<AudioOutputRouteInfo> = AudioOutputRouter.outputInfo
  val connectedAudioDevices: StateFlow<List<com.example.playback.AudioOutputDeviceItem>> = AudioOutputRouter.connectedDevices
  val crossfadeSettings: StateFlow<CrossfadeSettings> = CrossfadeController.state

  private val fastPreviewController = FastPreviewController(
    context = getApplication(),
    scope = viewModelScope,
    onRequestPauseMain = {
      val ctrl = mediaController
      if (ctrl != null && ctrl.isPlaying) {
        runCatching { ctrl.pause() }
        true
      } else {
        false
      }
    },
    onRequestResumeMain = {
      val ctrl = mediaController
      if (ctrl != null && !ctrl.isPlaying && ctrl.mediaItemCount > 0) {
        runCatching { ctrl.play() }
      }
    }
  )
  val fastPreviewState: StateFlow<FastPreviewState> = fastPreviewController.state

  fun toggleSongPreview(song: Song) {
    fastPreviewController.togglePreview(song)
  }

  fun stopSongPreview() {
    fastPreviewController.stop(restoreMain = true)
  }

  fun prefetchSongPreviews(songs: List<Song>) {
    fastPreviewController.prefetch(songs)
  }

  val sleepTimerFadeOut: StateFlow<Boolean> = prefsManager.sleepTimerFadeOut
    .catch { emit(true) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, true)

  val downloadWifiOnly: StateFlow<Boolean> = prefsManager.downloadWifiOnly
    .catch { emit(false) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, false)

  val downloadStorageCapMb: StateFlow<Int> = prefsManager.downloadStorageCapMb
    .catch { emit(0) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

  val customSmartRules: StateFlow<List<CustomSmartPlaylistRule>> = prefsManager.customSmartRulesJson
    .map { json -> SmartPlaylistEngine.decodeCustomRules(json) }
    .catch { emit(emptyList()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

  private val librarySmartPoolFlow: Flow<List<Song>> = combine(
    localSongs,
    favorites,
    featuredTracks,
    recentlyPlayed
  ) { local, favs, featured, recent ->
    (local + favs + recent + featured).distinctBy { it.id }
  }

  val pinnedAlbumIds: StateFlow<Set<String>> = prefsManager.pinnedAlbumIds
    .catch { emit(emptySet()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val pinnedSmartPlaylistIds: StateFlow<Set<String>> = prefsManager.pinnedSmartPlaylistIds
    .catch { emit(emptySet()) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

  val libraryTrackSortOrder: StateFlow<com.example.model.LibraryTrackSortOrder> = prefsManager.libraryTrackSortOrder
    .map { com.example.model.LibraryTrackSortOrder.fromId(it) }
    .catch { emit(com.example.model.LibraryTrackSortOrder.RECENT) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.model.LibraryTrackSortOrder.RECENT)

  val libraryAlbumSortOrder: StateFlow<com.example.model.LibraryAlbumSortOrder> = prefsManager.libraryAlbumSortOrder
    .map { com.example.model.LibraryAlbumSortOrder.fromId(it) }
    .catch { emit(com.example.model.LibraryAlbumSortOrder.RECENT) }
    .stateIn(viewModelScope, SharingStarted.Eagerly, com.example.model.LibraryAlbumSortOrder.RECENT)

  val playCountBySongId: StateFlow<Map<String, Int>> = dao.observePlayLogs()
    .map { logs -> logs.groupingBy { it.songId }.eachCount() }
    .catch { emit(emptyMap()) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

  val smartPlaylists: StateFlow<List<SmartPlaylist>> = combine(
    librarySmartPoolFlow,
    dao.observePlayLogs().catch { emit(emptyList()) },
    customSmartRules,
    pinnedSmartPlaylistIds
  ) { pool, logs, customRules, pinnedIds ->
    val generated = SmartPlaylistEngine.generateSmartPlaylists(
      songs = pool,
      playLogs = logs,
      customRules = customRules
    )
    com.example.model.LibrarySortAndPinHelper.sortPinnedFirst(generated, pinnedIds) { it.id }
  }
    .flowOn(Dispatchers.Default)
    .catch { emit(emptyList()) }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  fun togglePinAlbum(albumId: String) {
    safeLaunch(notifyUser = false) { prefsManager.togglePinnedAlbumId(albumId) }
  }

  fun togglePinSmartPlaylist(playlistId: String) {
    safeLaunch(notifyUser = false) { prefsManager.togglePinnedSmartPlaylistId(playlistId) }
  }

  fun setLibraryTrackSortOrder(order: com.example.model.LibraryTrackSortOrder) {
    safeLaunch(notifyUser = false) { prefsManager.setLibraryTrackSortOrder(order.id) }
  }

  fun setLibraryAlbumSortOrder(order: com.example.model.LibraryAlbumSortOrder) {
    safeLaunch(notifyUser = false) { prefsManager.setLibraryAlbumSortOrder(order.id) }
  }

  private val _artistPageState = MutableStateFlow(com.example.data.ArtistPageUiState())
  val artistPageState: StateFlow<com.example.data.ArtistPageUiState> = _artistPageState.asStateFlow()
  private var artistPageLoadJob: Job? = null
  private var artistReleaseLoadJob: Job? = null

  fun openArtistPage(rawArtistName: String) {
    val cleanName = rawArtistName.trim()
    if (cleanName.isBlank()) return
    artistPageLoadJob?.cancel()
    artistReleaseLoadJob?.cancel()

    val pool = (localSongs.value + favorites.value + recentlyPlayed.value + featuredTracks.value).distinctBy { it.id }
    val snapshot = com.example.data.ArtistPageRepository.buildLocalSnapshot(
      artistName = cleanName,
      allLibrarySongs = pool,
      localAlbums = libraryAlbums.value,
      playCountBySongId = playCountBySongId.value
    )
    _artistPageState.value = snapshot

    artistPageLoadJob = viewModelScope.launch {
      val enriched = runCatching {
        com.example.data.ArtistPageRepository.enrichOnlineCatalog(snapshot)
      }.getOrElse { snapshot.copy(isLoadingOnline = false) }
      if (_artistPageState.value.artistName.equals(cleanName, ignoreCase = true)) {
        _artistPageState.value = enriched
      }
    }
  }

  fun openArtistDiscographyRelease(
    release: com.example.data.ArtistDiscographyRelease,
    onOpenLocalAlbum: (String) -> Unit
  ) {
    if (!release.localAlbumId.isNullOrBlank()) {
      openAlbum(release.localAlbumId)
      onOpenLocalAlbum(release.localAlbumId)
      return
    }
    if (release.tracks.isNotEmpty()) {
      _artistPageState.update {
        it.copy(
          selectedRelease = release,
          selectedReleaseTracks = release.tracks,
          isLoadingReleaseTracks = false
        )
      }
      return
    }
    val collectionId = release.itunesCollectionId ?: return
    artistReleaseLoadJob?.cancel()
    _artistPageState.update {
      it.copy(
        selectedRelease = release,
        selectedReleaseTracks = emptyList(),
        isLoadingReleaseTracks = true
      )
    }
    artistReleaseLoadJob = viewModelScope.launch {
      val fetched = runCatching {
        com.example.data.ArtistPageRepository.fetchReleaseTracks(collectionId)
      }.getOrDefault(emptyList())
      _artistPageState.update {
        if (it.selectedRelease?.id == release.id) {
          it.copy(selectedReleaseTracks = fetched, isLoadingReleaseTracks = false)
        } else {
          it
        }
      }
    }
  }

  fun dismissArtistReleaseSheet() {
    artistReleaseLoadJob?.cancel()
    _artistPageState.update {
      it.copy(selectedRelease = null, selectedReleaseTracks = emptyList(), isLoadingReleaseTracks = false)
    }
  }

  fun addCustomSmartPlaylistRule(rule: CustomSmartPlaylistRule) {
    val updated = (listOf(rule) + customSmartRules.value.filterNot { it.id == rule.id }).take(20)
    safeLaunch(notifyUser = false) {
      prefsManager.setCustomSmartRulesJson(SmartPlaylistEngine.encodeCustomRules(updated))
    }
  }

  fun deleteCustomSmartPlaylistRule(ruleId: String) {
    val cleanId = ruleId.removePrefix("smart_custom_")
    val updated = customSmartRules.value.filterNot { it.id == cleanId || it.id == ruleId }
    safeLaunch(notifyUser = false) {
      prefsManager.setCustomSmartRulesJson(SmartPlaylistEngine.encodeCustomRules(updated))
    }
  }

  private val _batchTagProgress = MutableStateFlow<BatchTagProgress?>(null)
  val batchTagProgress: StateFlow<BatchTagProgress?> = _batchTagProgress.asStateFlow()

  private val _isAppInitialized = MutableStateFlow(true)
  val isAppInitialized: StateFlow<Boolean> = _isAppInitialized

  private val _launchSplashDismissed = MutableStateFlow(false)
  val launchSplashDismissed: StateFlow<Boolean> = _launchSplashDismissed

  fun markLaunchSplashShown() {
    _launchSplashDismissed.value = true
  }

  private val lyricsCheckSemaphore = Semaphore(3)
  private val inFlightLyricsChecks = ConcurrentHashMap<String, Job>()

  private var sleepTimerJob: Job? = null
  private var searchJob: Job? = null
  private var lyricsJob: Job? = null

  private val playerListener = object : Player.Listener {
    override fun onIsPlayingChanged(isPlayingVal: Boolean) {
      runCatching {
        _isPlaying.value = isPlayingVal
        mediaController?.let { _currentPosition.value = it.currentPosition.coerceAtLeast(0L) }
        if (!isPlayingVal) {
          flushActivePlaySessionDuration()
        }
      }
    }

    override fun onPositionDiscontinuity(
      oldPosition: Player.PositionInfo,
      newPosition: Player.PositionInfo,
      reason: Int
    ) {
      _currentPosition.value = newPosition.positionMs.coerceAtLeast(0L)
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      runCatching {
        val id = mediaItem?.mediaId ?: return
        val transitionedSong = _queue.value.firstOrNull { it.id == id } ?: return
        if (_sleepEndOfTrack.value && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
          _sleepEndOfTrack.value = false
          mediaController?.let { ctrl ->
            ctrl.pause()
            ctrl.volume = 1f
          }
          _isPlaying.value = false
          return
        }
        if (_rawCurrentSong.value?.id != transitionedSong.id) {
          onTrackActivated(transitionedSong)
        }
      }
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      runCatching {
        val controller = mediaController ?: return
        if (playbackState == Player.STATE_READY && controller.duration > 0L) {
          val realDurMs = controller.duration
          _durationMs.value = realDurMs
          val realDurSec = realDurMs / 1000L
          val cur = _rawCurrentSong.value
          val activeMediaId = controller.currentMediaItem?.mediaId
          if (cur != null && activeMediaId == cur.id && realDurSec > 35L) {
            val prevFull = cur.fullDurationSeconds.coerceAtLeast(cur.durationSeconds)
            val lyricsMissing = _lyrics.value?.let { it.synced.isNullOrEmpty() && it.plain.isNullOrBlank() } ?: true
            if (cur.durationSeconds <= 35L || kotlin.math.abs(prevFull - realDurSec) >= 5L) {
              val updated = cur.copy(
                durationSeconds = realDurSec,
                fullDurationSeconds = realDurSec
              )
              _rawCurrentSong.value = updated
              if (lyricsMissing || kotlin.math.abs(prevFull - realDurSec) >= 5L) {
                fetchLyrics(updated, forceRetry = lyricsMissing)
              }
            }
          }
        } else if (playbackState == Player.STATE_ENDED && _sleepEndOfTrack.value) {
          _sleepEndOfTrack.value = false
          controller.pause()
          controller.volume = 1f
          _isPlaying.value = false
        } else if (
          playbackState == Player.STATE_ENDED &&
          controller.mediaItemCount <= 1 &&
          _queue.value.size > 1 &&
          !_repeatEnabled.value &&
          _resolvingSongId.value == null
        ) {
          recordActiveSessionOutcome(skipped = false)
          nextTrack(fromNaturalEnd = true)
        }
        _currentPosition.value = controller.currentPosition.coerceAtLeast(0L)
      }
    }

    override fun onPlayerError(error: PlaybackException) {
      _isPlaying.value = false
      flushActivePlaySessionDuration()
      val failing = _rawCurrentSong.value
      if (failing != null && failing.id.startsWith("yt_") && retriedPlaybackIds.add(failing.id)) {
        val videoId = failing.id.removePrefix("yt_")
        youtubeExtractCache.remove(videoId)
        val fallbackQueue = _queue.value
        playResolveJob?.cancel()
        playResolveJob = viewModelScope.launch {
          try {
            _resolvingSongId.value = failing.id
            val extracted = getOrExtractYoutubeData(videoId, forceRefresh = true)
            val bestFmt = pickBestPlayableFormat(extracted?.audioFormats.orEmpty())
            _resolvingSongId.value = null
            if (bestFmt != null) {
              StreamHeaderRegistry.register(bestFmt.streamUrl, bestFmt.requiredUserAgent)
              val refreshedSong = failing.copy(streamUrl = bestFmt.streamUrl)
              val updatedQueue = fallbackQueue.map { if (it.id == refreshedSong.id) refreshedSong else it }
              playSong(refreshedSong, updatedQueue)
            } else {
              reportError(
                title = "Stream Unavailable",
                fallbackMessage = "Unable to stream \"${failing.title}\". Try downloading a format or picking another track."
              )
            }
          } catch (ce: CancellationException) {
            _resolvingSongId.value = null
            throw ce
          } catch (t: Throwable) {
            _resolvingSongId.value = null
            reportError(
              title = "Stream Error",
              throwable = t,
              fallbackMessage = "Unable to stream \"${failing.title}\". Try downloading a format."
            )
          }
        }
      } else if (failing != null && failing.id.startsWith("yt_")) {
        reportError(
          title = "Playback Error",
          throwable = error,
          fallbackMessage = "Stream failed for \"${failing.title}\". Try another track or format."
        )
      }
    }
  }

  init {
    // Resolve synchronous onboarding state and mark app initialized immediately so the UI shell never blocks on disk I/O
    runCatching {
      _onboardingCompleted.value = prefsManager.isOnboardingCompletedSync()
    }
    _isAppInitialized.value = true
    runCatching {
      android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
        _isAppInitialized.value = true
        _launchSplashDismissed.value = true
      }, 1350L)
    }

    viewModelScope.launch(Dispatchers.IO) {
      try {
        val dsOnboardingCompleted = runCatching {
          kotlinx.coroutines.withTimeoutOrNull(1200L) { prefsManager.onboardingCompleted.first() }
        }.getOrNull() ?: false
        val lastSeenVersionCode = runCatching {
          kotlinx.coroutines.withTimeoutOrNull(1200L) { prefsManager.lastSeenVersionCode.first() }
        }.getOrNull() ?: 0L
        val resolvedOnboardingCompleted = dsOnboardingCompleted ||
          prefsManager.isOnboardingCompletedSync() ||
          lastSeenVersionCode > 0L
        if (resolvedOnboardingCompleted) {
          prefsManager.setOnboardingCompletedSync(true)
          if (!dsOnboardingCompleted) {
            runCatching { prefsManager.setOnboardingCompleted(true) }
          }
        }
        _onboardingCompleted.value = resolvedOnboardingCompleted
        if (lastSeenVersionCode < BuildConfig.VERSION_CODE.toLong()) {
          _showWhatsNewSheet.value = true
        }

        val savedLang = runCatching {
          kotlinx.coroutines.withTimeoutOrNull(1000L) { prefsManager.language.first() }
        }.getOrNull() ?: "en"
        runCatching { LocaleHelper.saveLanguageSync(application, savedLang) }

        runCatching {
          _trackOverrides.value = TrackMetadataOverrideStore.loadAllSync(application)
        }

        runCatching {
          AudioOutputRouter.start(application) { routeInfo ->
            AudioEqualizerController.onAudioOutputRouteChanged(routeInfo)
            val prevRoute = lastObservedAudioRoute
            lastObservedAudioRoute = routeInfo.route
            val connectedHeadphones = routeInfo.route == com.example.playback.AudioOutputRoute.BLUETOOTH ||
              routeInfo.route == com.example.playback.AudioOutputRoute.HEADPHONES
            if (
              prevRoute != null &&
              prevRoute == com.example.playback.AudioOutputRoute.SPEAKER &&
              connectedHeadphones &&
              autoPlayOnHeadphoneConnect.value &&
              !_isPlaying.value
            ) {
              viewModelScope.launch(Dispatchers.Main) {
                autoResumeOnHeadphoneConnected()
              }
            }
          }
        }

        val eqEnabled = runCatching { prefsManager.eqEnabled.first() }.getOrDefault(false)
        val eqPreset = runCatching { prefsManager.eqPreset.first() }.getOrDefault("flat")
        val eqBands = runCatching { prefsManager.eqBands.first() }.getOrDefault(emptyList())
        val eqBass = runCatching { prefsManager.eqBassBoost.first() }.getOrDefault(0)
        val eqVirtualizer = runCatching { prefsManager.eqVirtualizer.first() }.getOrDefault(0)
        val eqAutoBt = runCatching { prefsManager.eqAutoBtSwitch.first() }.getOrDefault(false)
        val eqBtPreset = runCatching { prefsManager.eqBtPreset.first() }.getOrDefault("bass_boost")
        val eqHpPreset = runCatching { prefsManager.eqHeadphonesPreset.first() }.getOrDefault("pop")
        val eqSpkPreset = runCatching { prefsManager.eqSpeakerPreset.first() }.getOrDefault("vocal")
        val loudnessNorm = runCatching { prefsManager.loudnessNormEnabled.first() }.getOrDefault(false)
        val loudnessGainMb = runCatching { prefsManager.loudnessTargetGainMb.first() }.getOrDefault(350)
        val rgMode = runCatching {
          com.example.playback.ReplayGainMode.fromId(prefsManager.replayGainMode.first())
        }.getOrDefault(com.example.playback.ReplayGainMode.OFF)
        val rgPreamp = runCatching { prefsManager.replayGainPreampDb.first() }.getOrDefault(0f)
        val rgClipProtect = runCatching { prefsManager.replayGainPreventClipping.first() }.getOrDefault(true)
        val eqBandMode = runCatching {
          com.example.playback.EqBandMode.fromId(prefsManager.eqBandMode.first())
        }.getOrDefault(com.example.playback.EqBandMode.FIVE_BAND)
        val audioFxPreset = runCatching {
          com.example.playback.AudioFxPreset.fromId(prefsManager.audioFxPreset.first())
        }.getOrDefault(com.example.playback.AudioFxPreset.OFF)
        val audioFxSpeed = runCatching { prefsManager.audioFxSpeed.first() }.getOrDefault(1.0f)
        val audioFxPitch = runCatching { prefsManager.audioFxPitchSemitones.first() }.getOrDefault(0f)
        val audioFxReverb = runCatching {
          com.example.playback.ReverbPreset.fromId(prefsManager.audioFxReverbPreset.first())
        }.getOrDefault(com.example.playback.ReverbPreset.NONE)
        runCatching {
          AudioEqualizerController.restoreSettings(
            enabled = eqEnabled,
            presetId = eqPreset,
            bandLevelsMb = eqBands,
            bassBoostStrength = eqBass,
            virtualizerStrength = eqVirtualizer,
            bandMode = eqBandMode
          )
          AudioEqualizerController.restoreAudioProSettings(
            loudnessNormEnabled = loudnessNorm,
            loudnessTargetGainMb = loudnessGainMb,
            autoSwitchBluetoothEq = eqAutoBt,
            bluetoothEqPresetId = eqBtPreset,
            headphonesEqPresetId = eqHpPreset,
            speakerEqPresetId = eqSpkPreset,
            replayGainMode = rgMode,
            replayGainPreampDb = rgPreamp,
            replayGainPreventClipping = rgClipProtect
          )
          AudioEqualizerController.restoreAudioFxSettings(
            eqBandMode = eqBandMode,
            audioFxPreset = audioFxPreset,
            fxSpeed = audioFxSpeed,
            pitchSemitones = audioFxPitch,
            reverbPreset = audioFxReverb
          )
          _playbackSpeed.value = audioFxSpeed
        }
        val crossfadeSec = runCatching { prefsManager.crossfadeSeconds.first() }.getOrDefault(0)
        val crossfadeManualSkip = runCatching { prefsManager.crossfadeManualSkip.first() }.getOrDefault(true)
        val djAutoMix = runCatching { prefsManager.djAutoMixEnabled.first() }.getOrDefault(false)
        val gaplessEnabled = runCatching { prefsManager.gaplessPlaybackEnabled.first() }.getOrDefault(true)
        val skipSilence = runCatching { prefsManager.skipSilenceEnabled.first() }.getOrDefault(false)
        runCatching {
          CrossfadeController.restoreSettings(
            durationSeconds = crossfadeSec,
            fadeOnManualSkip = crossfadeManualSkip,
            djAutoMixEnabled = djAutoMix,
            gaplessPlaybackEnabled = gaplessEnabled,
            skipSilenceEnabled = skipSilence
          )
        }
        runCatching { dao.clearAllBadLyrics() }
        runCatching { dao.clearReportedLyricsCache() }
      } catch (_: Throwable) {
        // Ensure startup continues even if legacy persisted data fails to read
      } finally {
        _isAppInitialized.value = true
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        val autoCleanOn = kotlinx.coroutines.withTimeoutOrNull(1500L) {
          prefsManager.autoLibraryCleanerEnabled.first()
        } ?: true
        if (autoCleanOn) {
          runStartupAutoLibraryClean()
        }
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      runCatching {
        if (prefsManager.getLyricsMatcherCacheVersion() < 2) {
          dao.clearNegativeLyricsCache()
          prefsManager.setLyricsMatcherCacheVersion(2)
        }
      }
    }
    observeDjTransitionMetrics()
    observeSearchRequests()
    observeDiscoverWeeklyUpdates()
    observeCatalogMetadataSync()
    observeBackgroundDownloads()
    observeWidgetStateSync()
    connectPlaybackController(application)
    loadDailyRecommendations(DailyFeedCategory.TIKTOK_VIRAL)
    loadPopularYoutubeSongs()
    loadTiktokViralNewPipeSongs()
    startPositionTicker()
    runCatching { AppNotificationHelper.ensureChannels(application) }
    UpdateCheckScheduler.schedulePeriodicChecks(application)
    if (updateManager.uiState.value.stage == UpdateStage.Idle) {
      checkForUpdates(application, silent = true)
    }
  }

  private fun observeWidgetStateSync() {
    val appCtx = getApplication<Application>()
    viewModelScope.launch {
      combine(
        currentSong,
        isPlaying,
        lyrics,
        lyricOffsetMs
      ) { song, playing, lyr, offset ->
        QuadWidgetPlayerState(song, playing, lyr, offset)
      }.collectLatest { state ->
        runCatching {
          AurixWidgetController.syncTrackAndLyricsState(
            context = appCtx,
            song = state.song,
            isPlaying = state.isPlaying,
            positionMs = _currentPosition.value,
            durationMs = _durationMs.value,
            lyricsResult = state.lyrics,
            lyricOffsetMs = state.lyricOffsetMs
          )
        }
      }
    }
    viewModelScope.launch {
      combine(
        themeMode,
        language,
        dynamicBg,
        reducedMotion,
        lyricsWidgetAnim
      ) { theme, lang, glowEnabled, reduced, widgetAnim ->
        PentaWidgetSettingsState(theme, lang, glowEnabled, reduced, widgetAnim)
      }.collectLatest { settings ->
        runCatching {
          AurixWidgetController.syncAmbientGlowAndSettings(
            context = appCtx,
            ambientGlowEnabled = settings.glowEnabled,
            dimLevel = dynamicBgDim.value,
            glassLevel = dynamicBgGlass.value,
            blurLevel = dynamicBgBlur.value,
            themeMode = settings.theme,
            language = settings.lang,
            reducedMotion = settings.reducedMotion,
            lyricsWidgetAnimStyle = settings.widgetAnim,
            khmerLyricsFont = khmerLyricsFont.value,
            refreshWidgetsNow = true
          )
        }
      }
    }
    viewModelScope.launch {
      khmerLyricsFont.collectLatest { fontId ->
        runCatching {
          AurixWidgetController.syncAmbientGlowAndSettings(
            context = appCtx,
            khmerLyricsFont = fontId,
            refreshWidgetsNow = true
          )
        }
      }
    }
    viewModelScope.launch {
      combine(
        lyricsKhmerTranslationEnabled,
        _lyrics,
        currentSong,
        khmerTranslationRetryTrigger
      ) { enabled, lyricsRes, song, retryCount ->
        Pair(Pair(enabled, lyricsRes), Pair(song, retryCount))
      }.collectLatest { (firstPair, secondPair) ->
        val (enabled, lyricsRes) = firstPair
        val (song, _) = secondPair
        if (!enabled) {
          _lyricsKhmerTranslationState.value = LyricsKhmerTranslationState(enabled = false)
          return@collectLatest
        }
        val rawText = lyricsRes?.rawLrc?.takeIf { it.isNotBlank() }
          ?: lyricsRes?.plain?.takeIf { it.isNotBlank() }
        val syncedFallbackLines = lyricsRes?.synced.orEmpty()
        val lineTexts: List<String> = when {
          !rawText.isNullOrBlank() -> com.example.lyrics.LrcParser.parse(rawText).lines.map { it.text }
          syncedFallbackLines.isNotEmpty() -> syncedFallbackLines.map { it.text }
          else -> emptyList()
        }
        if (lineTexts.isEmpty()) {
          _lyricsKhmerTranslationState.value = LyricsKhmerTranslationState(
            enabled = true,
            isLoading = false,
            showFirebaseNotice = khmerLyricsTranslator.requiresFirebaseAiNotice
          )
          return@collectLatest
        }
        val cacheKey = "${song?.id.orEmpty()}|${(rawText ?: lineTexts.joinToString("\n")).hashCode()}"
        fun buildTextLookup(byIndex: Map<Int, String>): Map<String, String> {
          if (byIndex.isEmpty()) return emptyMap()
          val out = HashMap<String, String>(byIndex.size)
          for ((idx, translated) in byIndex) {
            val orig = lineTexts.getOrNull(idx)?.trim()
            if (!orig.isNullOrBlank() && translated.isNotBlank()) {
              out[orig] = translated
            }
          }
          return out
        }
        val cached = khmerTranslationCache[cacheKey]
        if (cached != null && !cached.networkFailed) {
          _lyricsKhmerTranslationState.value = LyricsKhmerTranslationState(
            enabled = true,
            isLoading = false,
            translationsByLineIndex = cached.translationsByLineIndex,
            translationsByOriginalLine = buildTextLookup(cached.translationsByLineIndex),
            showFirebaseNotice = cached.isPlaceholder && cached.translatedCount > 0,
            allLinesAlreadyKhmer = cached.translatedCount == 0 && cached.alreadyKhmerCount > 0,
            translationFailed = false
          )
          return@collectLatest
        }
        _lyricsKhmerTranslationState.value = LyricsKhmerTranslationState(
          enabled = true,
          isLoading = true,
          showFirebaseNotice = khmerLyricsTranslator.requiresFirebaseAiNotice
        )
        val result = runCatching {
          khmerLyricsTranslator.translateLinesToKhmer(
            songTitle = song?.title.orEmpty(),
            artist = song?.artist.orEmpty(),
            lines = lineTexts
          )
        }.getOrElse {
          com.example.data.KhmerTranslationBatchResult(
            isPlaceholder = khmerLyricsTranslator.requiresFirebaseAiNotice,
            networkFailed = true
          )
        }
        if (!result.networkFailed) {
          khmerTranslationCache[cacheKey] = result
        }
        _lyricsKhmerTranslationState.value = LyricsKhmerTranslationState(
          enabled = true,
          isLoading = false,
          translationsByLineIndex = result.translationsByLineIndex,
          translationsByOriginalLine = buildTextLookup(result.translationsByLineIndex),
          showFirebaseNotice = result.isPlaceholder && result.translatedCount > 0,
          allLinesAlreadyKhmer = result.translatedCount == 0 && result.alreadyKhmerCount > 0,
          translationFailed = result.networkFailed
        )
      }
    }
    viewModelScope.launch {
      widgetCustomizerConfig.collectLatest { config ->
        runCatching {
          AurixWidgetController.syncWidgetCustomizerConfig(
            context = appCtx,
            config = config,
            refreshWidgetsNow = true
          )
        }
      }
    }
    viewModelScope.launch {
      widgetStyle.collectLatest { styleId ->
        runCatching {
          AurixWidgetController.syncWidgetStyle(
            context = appCtx,
            styleId = styleId,
            refreshWidgetsNow = true
          )
        }
      }
    }
    viewModelScope.launch {
      combine(
        nowPlayingWidgetStyle,
        widgetMatchSystemTheme,
        widgetShowLikeButton,
        widgetShowLyrics
      ) { npStyle, matchSys, showLike, showLyrics ->
        QuadNowPlayingWidgetState(npStyle, matchSys, showLike, showLyrics)
      }.collectLatest { state ->
        runCatching {
          AurixWidgetController.syncNowPlayingWidgetSettings(
            context = appCtx,
            styleId = state.styleId,
            matchSystemTheme = state.matchSystemTheme,
            showLikeButton = state.showLikeButton,
            showLyrics = state.showLyrics,
            refreshWidgetsNow = true
          )
        }
      }
    }
  }

  fun saveWidgetCustomizerConfig(config: com.example.widget.WidgetCustomizerConfig) {
    viewModelScope.launch {
      val norm = config.normalized()
      prefsManager.saveWidgetCustomizerConfig(norm)
      AurixWidgetController.syncWidgetCustomizerConfig(
        context = getApplication(),
        config = norm,
        refreshWidgetsNow = true
      )
    }
  }

  fun resetWidgetCustomizerConfig() {
    viewModelScope.launch {
      prefsManager.resetWidgetCustomizerConfig()
      val defaultCfg = com.example.widget.WidgetCustomizerConfig.DEFAULT.copy(
        photoRevision = System.currentTimeMillis()
      )
      AurixWidgetController.syncWidgetCustomizerConfig(
        context = getApplication(),
        config = defaultCfg,
        refreshWidgetsNow = true
      )
    }
  }

  suspend fun rebuildWidgetBitmapNow(): Long {
    return AurixWidgetController.rebuildLyricsWidgetBitmapNow(getApplication())
  }

  private data class PentaWidgetSettingsState(
    val theme: String,
    val lang: String,
    val glowEnabled: Boolean,
    val reducedMotion: Boolean,
    val widgetAnim: String
  )

  private data class QuadWidgetPlayerState(
    val song: Song?,
    val isPlaying: Boolean,
    val lyrics: LyricsResult?,
    val lyricOffsetMs: Long
  )

  private data class QuadNowPlayingWidgetState(
    val styleId: String,
    val matchSystemTheme: Boolean,
    val showLikeButton: Boolean,
    val showLyrics: Boolean
  )

  private fun observeBackgroundDownloads() {
    viewModelScope.launch {
      BackgroundDownloadRegistry.videoDownloadStates.collect { videoMap ->
        val currentAnalysisId = _youtubeAnalysis.value?.videoId
        if (currentAnalysisId != null) {
          val stateForPane = videoMap[currentAnalysisId]
          if (stateForPane != null) {
            _youtubeDownloadState.value = stateForPane
          }
        }
        val currentSheet = _formatSheetState.value
        if (currentSheet is YoutubeFormatSheetState.Ready) {
          val stateForSheet = videoMap[currentSheet.analysis.videoId]
          if (stateForSheet != null && currentSheet.downloadState != stateForSheet) {
            _formatSheetState.value = currentSheet.copy(downloadState = stateForSheet)
          }
        }
      }
    }
    viewModelScope.launch {
      BackgroundDownloadRegistry.feedbackEvents.collect { event ->
        runCatching {
          Toast.makeText(getApplication(), event.message, Toast.LENGTH_LONG).show()
        }
      }
    }
  }

  fun handleNotificationIntent(intent: Intent?) {
    if (intent == null) return
    try {
      if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
        if (sharedText.isNotBlank()) {
          intent.removeExtra(Intent.EXTRA_TEXT)
          importExternalLinkOrText(sharedText, switchToLinkMode = true)
          _pendingNotificationNav.value = NotificationNavTarget(
            screenRoute = "search_link_import",
            libraryTab = 0
          )
          return
        }
      }
      if (intent.action == Intent.ACTION_VIEW) {
        val dataUrl = intent.dataString?.trim().orEmpty()
        if (dataUrl.isNotBlank() && UniversalMusicLinkImporter.detectPlatform(dataUrl) != null) {
          importExternalLinkOrText(dataUrl, switchToLinkMode = true)
          _pendingNotificationNav.value = NotificationNavTarget(
            screenRoute = "search_link_import",
            libraryTab = 0
          )
          return
        }
      }

      val openScreen = intent.getStringExtra(AppNotificationHelper.EXTRA_OPEN_SCREEN)
      val updateAction = intent.getStringExtra(AppNotificationHelper.EXTRA_UPDATE_ACTION)
      val libraryTab = intent.getIntExtra(AppNotificationHelper.EXTRA_OPEN_LIBRARY_TAB, 0)

      if (!openScreen.isNullOrBlank()) {
        _pendingNotificationNav.value = NotificationNavTarget(
          screenRoute = openScreen,
          libraryTab = libraryTab
        )
        intent.removeExtra(AppNotificationHelper.EXTRA_OPEN_SCREEN)
      }
      if (!updateAction.isNullOrBlank()) {
        intent.removeExtra(AppNotificationHelper.EXTRA_UPDATE_ACTION)
        when (updateAction) {
          AppNotificationHelper.ACTION_DOWNLOAD_UPDATE -> updateManager.startOrResumeDownload()
          AppNotificationHelper.ACTION_INSTALL_UPDATE -> updateManager.launchSystemInstaller()
          AppNotificationHelper.ACTION_RETRY_UPDATE -> updateManager.retryFailedAction()
          AppNotificationHelper.ACTION_VIEW_UPDATE -> {
            if (updateManager.uiState.value.stage == UpdateStage.Idle) {
              checkForUpdates(getApplication(), silent = false)
            }
          }
        }
      }
    } catch (t: Throwable) {
      reportError("Notification Action Error", t)
    }
  }

  fun consumeNotificationNav() {
    _pendingNotificationNav.value = null
  }

  private fun observeCatalogMetadataSync() {
    viewModelScope.launch {
      combine(
        featuredTracks,
        popularYoutubeSongs,
        tiktokViralNewPipeSongs,
        localSongs
      ) { f, p, t, l ->
        (p + t + f + l).distinctBy { it.id }
      }
        .debounce(1_000L)
        .flowOn(Dispatchers.Default)
        .catch { }
        .collectLatest { tracks ->
          if (tracks.isNotEmpty()) {
            withContext(Dispatchers.IO) {
              runCatching { analyticsRepository.upsertCatalogMetadata(tracks.take(120)) }
            }
          }
        }
    }
  }

  private fun observeDiscoverWeeklyUpdates() {
    viewModelScope.launch {
      combine(qualifiedPlayLogs, catalogTracks) { logs, catalog -> logs to catalog }
        .catch { }
        .collectLatest { (logs, catalog) ->
          if (logs.isNotEmpty() && catalog.isNotEmpty()) {
            withContext(Dispatchers.Default) {
              runCatching {
                analyticsRepository.ensureDiscoverWeekly(
                  playLogs = logs,
                  catalog = catalog,
                  existingSnapshot = rawDiscoverWeekly.value,
                  forceRefresh = false
                )
              }
            }
          }
        }
    }
  }

  private fun connectPlaybackController(application: Application) {
    runCatching {
      val sessionToken = SessionToken(application, ComponentName(application, PlaybackService::class.java))
      val future = MediaController.Builder(application, sessionToken).buildAsync()
      controllerFuture = future
      future.addListener({
        try {
          val controller = future.get()
          mediaController = controller
          controller.addListener(playerListener)
          _isPlaying.value = controller.isPlaying
          controller.currentMediaItem?.mediaId?.let { activeId ->
            _queue.value.firstOrNull { it.id == activeId }?.let { _rawCurrentSong.value = it }
          }
          val pending = pendingPlayRequest
          if (pending != null) {
            pendingPlayRequest = null
            startQueueOnController(controller, pending.song, pending.queue, pending.startPositionMs)
          }
        } catch (_: Throwable) {
          // Session service connection failed gracefully
        }
      }, ContextCompat.getMainExecutor(application))
    }
  }

  private fun startPositionTicker() {
    viewModelScope.launch {
      var lastElapsedMs = SystemClock.elapsedRealtime()
      while (isActive) {
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val deltaMs = (nowElapsedMs - lastElapsedMs).coerceIn(0L, 1_000L)
        lastElapsedMs = nowElapsedMs

        val controller = mediaController
        if (controller != null && (controller.isPlaying || controller.playbackState == Player.STATE_READY)) {
          val livePos = controller.currentPosition.coerceAtLeast(0L)
          _currentPosition.value = livePos
          val playerDur = controller.duration
          if (playerDur > 0L) {
            _durationMs.value = playerDur
          }
          val activeId = controller.currentMediaItem?.mediaId ?: _rawCurrentSong.value?.id
          val loop = _abLoopState.value
          if (loop.songId != null && activeId != null && loop.songId != activeId) {
            _abLoopState.value = AbLoopState()
          } else if (loop.active && loop.startMs != null && loop.endMs != null && loop.endMs > loop.startMs + 250L) {
            if (livePos >= loop.endMs) {
              controller.seekTo(loop.startMs)
              _currentPosition.value = loop.startMs
            }
          }
          if (controller.isPlaying && activeId != null) {
            handleActivePlayTick(activeId, deltaMs)
          }
        }
        // 50ms cadence keeps synced lyrics tightly locked to ExoPlayer's audio clock
        delay(if (_isPlaying.value) 50L else 250L)
      }
    }
  }

  private fun handleActivePlayTick(activeSongId: String, deltaMs: Long) {
    when (val action = playSessionTracker.onActivePlaybackDelta(activeSongId, deltaMs)) {
      is PlaySessionAction.LogQualifiedPlay -> {
        safeLaunch(notifyUser = false) {
          val rowId = analyticsRepository.logQualifiedPlay(
            song = action.song,
            playedAtMs = action.startedAtMs,
            listenedDurationMs = action.listenedDurationMs
          )
          val extraDuration = playSessionTracker.attachPersistedRowId(
            songId = action.song.id,
            startedAt = action.startedAtMs,
            rowId = rowId
          )
          if (extraDuration != null) {
            analyticsRepository.updatePlayLogDuration(rowId, extraDuration)
          }
        }
      }
      is PlaySessionAction.UpdateListenedDuration -> {
        safeLaunch(notifyUser = false) {
          analyticsRepository.updatePlayLogDuration(action.playLogId, action.listenedDurationMs)
        }
      }
      null -> Unit
    }
  }

  private fun flushActivePlaySessionDuration() {
    val action = playSessionTracker.flushPendingDuration() ?: return
    safeLaunch(notifyUser = false) {
      analyticsRepository.updatePlayLogDuration(action.playLogId, action.listenedDurationMs)
    }
  }

  private fun recordActiveSessionOutcome(skipped: Boolean) {
    val snapshot = playSessionTracker.currentSessionSnapshot() ?: return
    val song = snapshot.song
    val listened = snapshot.listenedDurationMs
    if (listened < 1_500L) return
    val totalDur = _durationMs.value.coerceAtLeast(song.durationSeconds * 1000L).coerceAtLeast(1L)
    val rowId = snapshot.persistedRowId
    val alreadyPlayed = richPlayHistory.value.any { it.song.id == song.id }

    safeLaunch(notifyUser = false) {
      if (rowId != null && rowId > 0L) {
        analyticsRepository.updatePlayOutcome(
          playLogId = rowId,
          song = song,
          listenedDurationMs = listened,
          totalDurationMs = totalDur,
          skipped = skipped,
          replayed = alreadyPlayed && !skipped
        )
      } else if (skipped) {
        analyticsRepository.recordEarlySkip(
          song = song,
          playedAtMs = snapshot.startedAtMs,
          listenedDurationMs = listened,
          durationMs = totalDur
        )
      }
    }
  }

  private fun onTrackActivated(song: Song) {
    val enriched = TrackMetadataClassifier.enrich(song)
    val previousSong = _rawCurrentSong.value
    if (previousSong != null && previousSong.id != enriched.id) {
      val prevSnap = playSessionTracker.currentSessionSnapshot()
      if (prevSnap != null && prevSnap.song.id == previousSong.id) {
        val totalDur = _durationMs.value.coerceAtLeast(previousSong.durationSeconds * 1000L).coerceAtLeast(1L)
        val pct = prevSnap.listenedDurationMs.toFloat() / totalDur.toFloat()
        if (pct >= 0.78f) {
          recordActiveSessionOutcome(skipped = false)
        }
      }
    }

    _rawCurrentSong.value = enriched
    _currentPosition.value = 0L
    _durationMs.value = (enriched.durationSeconds * 1000L).coerceAtLeast(1000L)
    _lyricOffsetMs.value = 0L
    runCatching {
      val isLocalTrack = enriched.id.startsWith("local_") ||
        enriched.streamUrl.startsWith("content://", ignoreCase = true) ||
        enriched.streamUrl.startsWith("file://", ignoreCase = true)
      val rgCached = com.example.playback.ReplayGainEngine.getCachedMetadata(enriched.id)
      val withRg = com.example.playback.ReplayGainEngine.enrichSong(enriched, rgCached)
      AudioEqualizerController.applyTrackLoudnessCompensation(isLocalTrack, withRg)
      if (isLocalTrack && rgCached == null && withRg.replayGainTrackDb == null && withRg.replayGainAlbumDb == null) {
        safeLaunch(Dispatchers.IO, notifyUser = false) {
          val parsed = runCatching {
            com.example.playback.ReplayGainEngine.parseFromUri(
              getApplication(),
              Uri.parse(withRg.streamUrl),
              withRg.id
            )
          }.getOrNull()
          if (parsed != null && parsed.hasAnyTag && _rawCurrentSong.value?.id == withRg.id) {
            val refreshed = com.example.playback.ReplayGainEngine.enrichSong(withRg, parsed)
            AudioEqualizerController.applyTrackLoudnessCompensation(true, refreshed)
          }
        }
      }
    }
    if (crossfadeSettings.value.gaplessPlaybackEnabled || crossfadeSettings.value.djAutoMixEnabled) {
      preResolveUpcomingQueueTracks(enriched)
    }

    // Update MoodFlow live match readout for the newly active track
    if (moodFlowEnabled.value && (_moodFlowCurrentPick.value?.song?.id != enriched.id)) {
      runCatching {
        val profile = MoodFlowEngine.buildCurrentMoodProfile(
          currentSong = previousSong ?: enriched,
          previousSongs = recentlyPlayed.value.filter { it.id != enriched.id }.take(2)
        )
        val (_, pct) = MoodFlowEngine.computeAdjustedScore(
          profile = profile,
          candidate = enriched,
          playHistory = richPlayHistory.value
        )
        _moodFlowCurrentPick.value = MoodFlowPick(
          song = enriched,
          matchPercent = pct,
          score = pct / 100.0,
          bucket = if (_shuffleEnabled.value) MoodFlowBucket.SAME_MOOD else MoodFlowBucket.RANDOM_FALLBACK,
          reason = "MoodFlow · $pct% match"
        )
      }
    }

    val flushPrevious = playSessionTracker.startNewSession(enriched)
    safeLaunch(notifyUser = false) {
      if (flushPrevious != null) {
        analyticsRepository.updatePlayLogDuration(flushPrevious.playLogId, flushPrevious.listenedDurationMs)
      }
      _lyricOffsetMs.value = dao.getLyricOffset(enriched.id) ?: 0L
    }
    fetchLyrics(enriched)
  }

  private fun preResolveUpcomingQueueTracks(current: Song) {
    preResolveUpcomingJob?.cancel()
    preResolveUpcomingJob = viewModelScope.launch {
      val q = _queue.value
      val curIdx = q.indexOfFirst { it.id == current.id }
      if (curIdx < 0) return@launch
      val upcoming = q.drop(curIdx + 1).take(2)
      for (candidate in upcoming) {
        if (!isUnresolvedYoutubeWatchUrl(candidate)) {
          val controller = mediaController ?: continue
          val alreadyInTimeline = (0 until controller.mediaItemCount).any {
            controller.getMediaItemAt(it).mediaId == candidate.id
          }
          if (!alreadyInTimeline && candidate.streamUrl.isNotBlank()) {
            val insertAt = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(insertAt, buildMediaItem(candidate))
          }
          continue
        }
        val resolved = withContext(Dispatchers.IO) {
          runCatching {
            val vid = resolveSongYoutubeVideoId(candidate) ?: return@runCatching null
            val extracted = getOrExtractYoutubeData(vid) ?: return@runCatching null
            val bestFmt = pickBestPlayableFormat(extracted.audioFormats) ?: return@runCatching null
            StreamHeaderRegistry.register(bestFmt.streamUrl, bestFmt.requiredUserAgent)
            val resolvedDur = extracted.durationSeconds.takeIf { it > 0L }
              ?: bestFmt.durationSeconds.takeIf { it > 0L }
              ?: candidate.durationSeconds
            candidate.copy(
              streamUrl = bestFmt.streamUrl,
              durationSeconds = resolvedDur,
              fullDurationSeconds = resolvedDur
            )
          }.getOrNull()
        } ?: continue
        _queue.update { list ->
          list.map { item -> if (item.id == resolved.id) resolved else item }
        }
        val controller = mediaController ?: continue
        val alreadyInTimeline = (0 until controller.mediaItemCount).any {
          controller.getMediaItemAt(it).mediaId == resolved.id
        }
        if (!alreadyInTimeline) {
          val activeCtrlIdx = controller.currentMediaItemIndex.coerceAtLeast(0)
          val offsetInQueue = (_queue.value.indexOfFirst { it.id == resolved.id } -
            _queue.value.indexOfFirst { it.id == (_rawCurrentSong.value?.id ?: current.id) }).coerceAtLeast(1)
          val insertAt = (activeCtrlIdx + offsetInQueue).coerceIn(0, controller.mediaItemCount)
          controller.addMediaItem(insertAt, buildMediaItem(resolved))
        }
      }
    }
  }

  private fun buildMediaItem(song: Song): MediaItem {
    val pkg = getApplication<Application>().packageName
    val fallbackBrandUri = runCatching {
      Uri.parse("android.resource://$pkg/${com.example.R.drawable.aurix_clean_logo_1794625921343}")
    }.getOrNull()
    val resolvedArtworkUri = when {
      song.artworkUrl == APP_ICON_ARTWORK ||
        (song.artworkUrl.isBlank() && (song.source == "Local" || song.source == "Imported")) -> {
        fallbackBrandUri
      }
      song.artworkUrl.isNotBlank() -> runCatching { Uri.parse(song.artworkUrl) }.getOrNull() ?: fallbackBrandUri
      else -> fallbackBrandUri
    }
    val albumTitle = song.source.takeIf { it.isNotBlank() && it != "YouTube" }
      ?.let { "AURIX · $it" }
      ?: "AURIX Music"
    val metadata = MediaMetadata.Builder()
      .setTitle(song.title)
      .setDisplayTitle(song.title)
      .setArtist(song.artist)
      .setAlbumArtist(song.artist)
      .setAlbumTitle(albumTitle)
      .setSubtitle(song.artist)
      .setIsPlayable(true)
      .setIsBrowsable(false)
      .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
      .apply {
        if (resolvedArtworkUri != null) {
          setArtworkUri(resolvedArtworkUri)
        }
      }
      .build()

    val streamUri = runCatching { Uri.parse(song.streamUrl) }.getOrDefault(Uri.EMPTY)
    return MediaItem.Builder()
      .setMediaId(song.id)
      .setUri(streamUri)
      .setMediaMetadata(metadata)
      .build()
  }

  private fun startQueueOnController(
    controller: MediaController,
    song: Song,
    resolvedQueue: List<Song>,
    startPositionMs: Long = 0L
  ) {
    val basePlayable = resolvedQueue
      .filter { it.streamUrl.isNotBlank() && (!isUnresolvedYoutubeWatchUrl(it) || it.id == song.id) }
      .ifEmpty { listOf(song) }

    val useMoodFlowOrder = _shuffleEnabled.value && moodFlowEnabled.value && basePlayable.size > 1
    val orderedQueue = if (useMoodFlowOrder) {
      val remaining = basePlayable.filter { it.id != song.id }
      val nextPick = MoodFlowEngine.pickNextSong(
        currentSong = song,
        allSongs = remaining,
        playHistory = richPlayHistory.value,
        favoriteIds = favoriteIds.value,
        recentPlayedSongs = recentlyPlayed.value
      )
      if (nextPick != null) {
        val rest = remaining.filter { it.id != nextPick.song.id }
        listOf(song, nextPick.song) + rest
      } else {
        basePlayable
      }
    } else {
      basePlayable
    }

    val startIndex = orderedQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
    val mediaItems = orderedQueue.map { buildMediaItem(it) }

    controller.stop()
    controller.volume = AudioEqualizerController.targetPlayerVolume.value.coerceIn(0.08f, 1f)
    controller.setMediaItems(mediaItems, startIndex, startPositionMs.coerceAtLeast(0L))
    val activePitch = AudioEqualizerController.state.value.pitchMultiplier
    controller.playbackParameters = PlaybackParameters(_playbackSpeed.value, activePitch)
    // When MoodFlow is enabled, Aurix orders and selects transitions instead of raw uniform ExoPlayer shuffle
    controller.shuffleModeEnabled = _shuffleEnabled.value && !moodFlowEnabled.value
    controller.repeatMode = if (_repeatEnabled.value) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL
    controller.prepare()
    controller.play()
  }

  fun setSearchMode(mode: String) {
    val normalizedMode = when (mode) {
      "youtube" -> "youtube"
      else -> "youtube_search"
    }
    val nextEnum = when (normalizedMode) {
      "youtube" -> SearchMode.YouTubeLink
      else -> SearchMode.YouTubeSearch
    }
    val changed = _searchMode.value != normalizedMode
    _searchMode.value = normalizedMode
    _searchModeEnum.value = nextEnum
    if (changed) {
      val currentQ = if (nextEnum == SearchMode.YouTubeLink) _youtubeUrl.value else _searchQuery.value
      if (currentQ.isBlank()) {
        _searchDispatch.tryEmit(SearchDispatch("", nextEnum, 0L, ++searchDispatchNonce))
      } else if (nextEnum == SearchMode.YouTubeSearch) {
        _searchDispatch.tryEmit(SearchDispatch(currentQ, nextEnum, 0L, ++searchDispatchNonce))
      } else if (_youtubeAnalysis.value == null && _rawYoutubePlaylist.value == null && !_isAnalyzingYoutube.value) {
        analyzeYoutubeUrl()
      }
    }
  }

  fun setYoutubeUrl(url: String) {
    _youtubeUrl.value = url
    _youtubeError.value = null
  }

  fun clearYoutubeLinkResult() {
    youtubeAnalyzeJob?.cancel()
    _isAnalyzingYoutube.value = false
    _youtubeAnalysis.value = null
    _rawYoutubePlaylist.value = null
    _playlistSelectionMode.value = false
    _selectedPlaylistTrackIds.value = emptySet()
    _selectedYoutubeFormatId.value = null
    _youtubeDownloadState.value = YoutubeDownloadState.Idle
    _youtubeError.value = null
  }

  fun selectYoutubeFormat(formatId: String) {
    _selectedYoutubeFormatId.value = formatId
    if (_youtubeDownloadState.value is YoutubeDownloadState.Error) {
      _youtubeDownloadState.value = YoutubeDownloadState.Idle
    }
  }

  private fun cleanChannelAuthor(rawAuthor: String): String {
    return YoutubeTitleCleaner.cleanChannelAuthor(rawAuthor)
  }

  private fun stripYoutubeNoiseTags(rawTitle: String): String {
    return YoutubeTitleCleaner.stripNoiseTags(rawTitle, enabled = autoCleanYoutubeTitles.value)
  }

  private fun parseYoutubeTitleAndArtist(rawTitle: String, rawAuthor: String): Pair<String, String> {
    return YoutubeTitleCleaner.parseTitleAndArtist(
      rawTitle = rawTitle,
      rawAuthor = rawAuthor,
      cleanEnabled = autoCleanYoutubeTitles.value
    )
  }

  private var playlistBackgroundResolveJob: Job? = null

  fun analyzeYoutubeUrl() {
    val rawInput = _youtubeUrl.value.trim()
    if (rawInput.isBlank()) {
      _youtubeError.value = "Paste a Spotify, YouTube, TikTok, Apple Music, Deezer, SoundCloud link or song list first."
      return
    }
    val cleanedInput = UniversalMusicLinkImporter.extractCleanInputOrUrl(rawInput)
    val platform = UniversalMusicLinkImporter.detectPlatform(cleanedInput)

    // If it's not a YouTube link, route to UniversalMusicLinkImporter (Spotify, Deezer, Apple Music, SoundCloud, Direct Audio, or multi-line Tracklist/CSV/M3U)
    if (platform != MusicImportPlatform.YOUTUBE) {
      analyzeUniversalLinkOrTracklist(cleanedInput)
      return
    }

    val rawUrl = cleanedInput.replace("music.youtube.com", "www.youtube.com", ignoreCase = true)
    if (YoutubeExtractor.isDirectPlaylistUrl(rawUrl)) {
      analyzeYoutubePlaylistUrl(rawUrl)
      return
    }

    youtubeAnalyzeJob?.cancel()
    youtubeAnalyzeJob = viewModelScope.launch {
      _isAnalyzingYoutube.value = true
      _youtubeError.value = null
      _youtubeAnalysis.value = null
      _rawYoutubePlaylist.value = null
      _selectedYoutubeFormatId.value = null
      _youtubeDownloadState.value = YoutubeDownloadState.Idle

      try {
        val videoId = YoutubeExtractor.extractVideoId(rawUrl)
        if (videoId.isNullOrBlank()) {
          val fallbackPlaylistId = YoutubeExtractor.extractPlaylistId(rawUrl)
          if (!fallbackPlaylistId.isNullOrBlank()) {
            _isAnalyzingYoutube.value = false
            analyzeYoutubePlaylistUrl("https://www.youtube.com/playlist?list=$fallbackPlaylistId")
            return@launch
          }
          _youtubeError.value = "Could not find a valid YouTube video or playlist ID in this link."
          return@launch
        }

        val associatedPlaylistUrl = YoutubeExtractor.extractPlaylistId(rawUrl)?.let { listId ->
          "https://www.youtube.com/playlist?list=$listId"
        }

        val oembedDeferred = async {
          runCatching { NetworkClient.youtubeOEmbedApi.getVideoInfo(rawUrl) }.getOrNull()
        }
        val extractedDeferred = async {
          YoutubeExtractor.extractFullAudio(videoId)
        }

        val extracted = extractedDeferred.await()
        val info = oembedDeferred.await()

        val rawTitle = extracted?.title?.takeIf { it.isNotBlank() }
          ?: info?.title?.trim()?.takeIf { it.isNotBlank() }
          .orEmpty()
        val rawAuthor = extracted?.author?.takeIf { it.isNotBlank() }
          ?: info?.authorName?.trim()?.takeIf { it.isNotBlank() }
          .orEmpty()
        val thumbnailUrl = extracted?.thumbnailUrl?.takeIf { it.isNotBlank() }
          ?: info?.thumbnailUrl?.trim()?.takeIf { it.isNotBlank() }
          ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

        if (rawTitle.isBlank()) {
          _youtubeError.value = "Unable to load video info from this YouTube link."
          return@launch
        }

        val fullFormats = extracted?.audioFormats.orEmpty()
        if (fullFormats.isEmpty()) {
          val reason = extracted?.extractorError?.takeIf { it.isNotBlank() }
          _youtubeError.value = if (reason != null) {
            "Could not extract full YouTube audio ($reason)."
          } else {
            "Could not extract full-length audio stream for this video. Please try another link or retry."
          }
          return@launch
        }

        val (parsedTitle, parsedArtist) = parseYoutubeTitleAndArtist(rawTitle, rawAuthor)

        val videoDurSec = extracted?.durationSeconds?.takeIf { it > 0L }
          ?: fullFormats.firstOrNull()?.durationSeconds
          ?: 0L

        val trackTitle = parsedTitle.ifBlank { rawTitle }
        val trackArtist = parsedArtist.ifBlank { "YouTube Audio" }
        val displayThumb = thumbnailUrl

        val analysis = YoutubeAnalysisResult(
          videoId = videoId,
          originalUrl = rawUrl,
          videoTitle = rawTitle,
          channelName = rawAuthor.ifBlank { trackArtist },
          thumbnailUrl = displayThumb,
          matchedTrackTitle = trackTitle,
          matchedArtist = trackArtist,
          durationSeconds = videoDurSec,
          formats = fullFormats,
          associatedPlaylistUrl = associatedPlaylistUrl
        )
        extracted?.let { youtubeExtractCache[videoId] = System.currentTimeMillis() to it }
        _youtubeAnalysis.value = analysis
        _selectedYoutubeFormatId.value = fullFormats.first().id
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        val message = "Unable to analyze YouTube link. Check your network connection."
        _youtubeError.value = message
        reportError("YouTube Analyze Failed", t, message)
      } finally {
        _isAnalyzingYoutube.value = false
      }
    }
  }

  fun importExternalLinkOrText(input: String, switchToLinkMode: Boolean = true) {
    val clean = input.trim()
    if (clean.isBlank()) return
    if (switchToLinkMode) {
      setSearchMode("youtube_url")
    }
    _youtubeUrl.value = clean
    analyzeYoutubeUrl()
  }

  private fun analyzeUniversalLinkOrTracklist(rawInput: String, customTitle: String? = null) {
    youtubeAnalyzeJob?.cancel()
    playlistBackgroundResolveJob?.cancel()
    youtubeAnalyzeJob = viewModelScope.launch {
      _isAnalyzingYoutube.value = true
      _youtubeError.value = null
      _youtubeAnalysis.value = null
      _rawYoutubePlaylist.value = null
      _playlistSelectionMode.value = false
      _selectedPlaylistTrackIds.value = emptySet()
      _selectedYoutubeFormatId.value = null
      _youtubeDownloadState.value = YoutubeDownloadState.Idle

      try {
        val outcome = if (!customTitle.isNullOrBlank() && UniversalMusicLinkImporter.isMultiLineTracklistOrCsvOrM3u(rawInput)) {
          UniversalMusicLinkImporter.importTracklistText(rawInput, customTitle)
        } else {
          UniversalMusicLinkImporter.importFromInput(rawInput)
        }

        when (outcome) {
          is UniversalImportOutcome.SingleTrack -> {
            _youtubeAnalysis.value = outcome.analysis
            _selectedYoutubeFormatId.value = outcome.analysis.formats.firstOrNull()?.id
          }
          is UniversalImportOutcome.PlaylistOrAlbum -> {
            _rawYoutubePlaylist.value = outcome.playlist
            startBackgroundResolveForImportedPlaylist(outcome.playlist)
          }
          is UniversalImportOutcome.Error -> {
            _youtubeError.value = outcome.message
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        val msg = "Unable to import from this link. Check your network connection and verify the link is public."
        _youtubeError.value = msg
        reportError("Music Link Import Failed", t, msg)
      } finally {
        _isAnalyzingYoutube.value = false
      }
    }
  }

  fun importTracklistOrCsvContent(rawContent: String, customPlaylistTitle: String? = null) {
    val clean = rawContent.trim()
    if (clean.isBlank()) return
    setSearchMode("youtube_url")
    _youtubeUrl.value = customPlaylistTitle?.takeIf { it.isNotBlank() } ?: "Imported Music List"
    analyzeUniversalLinkOrTracklist(clean, customPlaylistTitle)
  }

  private fun startBackgroundResolveForImportedPlaylist(initialPlaylist: YoutubePlaylistResult) {
    playlistBackgroundResolveJob?.cancel()
    val unresolvedIndices = initialPlaylist.tracks.mapIndexedNotNull { index, song ->
      if (UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) index else null
    }
    if (unresolvedIndices.isEmpty()) return

    playlistBackgroundResolveJob = viewModelScope.launch(Dispatchers.IO) {
      for (idx in unresolvedIndices) {
        val currentPl = _rawYoutubePlaylist.value ?: break
        if (currentPl.playlistId != initialPlaylist.playlistId) break
        val targetSong = currentPl.tracks.getOrNull(idx) ?: continue
        if (!UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(targetSong.streamUrl)) continue

        val matched = runCatching {
          UniversalMusicLinkImporter.resolveBestYoutubeVideoForTrack(
            title = targetSong.title,
            artist = targetSong.artist,
            targetDurationSec = targetSong.durationSeconds
          )
        }.getOrNull() ?: continue

        val updatedSong = targetSong.copy(
          streamUrl = "https://www.youtube.com/watch?v=${matched.videoId}",
          artworkUrl = targetSong.artworkUrl.ifBlank { matched.thumbnailUrl },
          durationSeconds = targetSong.durationSeconds.takeIf { it > 0L } ?: matched.durationSeconds,
          fullDurationSeconds = targetSong.fullDurationSeconds.takeIf { it > 0L } ?: matched.durationSeconds
        )
        _rawYoutubePlaylist.update { pl ->
          if (pl == null || pl.playlistId != initialPlaylist.playlistId) pl
          else {
            val nextTracks = pl.tracks.toMutableList()
            if (idx in nextTracks.indices) {
              nextTracks[idx] = updatedSong
            }
            pl.copy(tracks = nextTracks)
          }
        }
      }
    }
  }

  fun openPlaylistFromUrl(playlistUrl: String) {
    val cleanUrl = playlistUrl.trim()
    if (cleanUrl.isBlank()) return
    _youtubeUrl.value = cleanUrl
    analyzeYoutubeUrl()
  }

  private fun analyzeYoutubePlaylistUrl(rawUrl: String) {
    youtubeAnalyzeJob?.cancel()
    youtubeAnalyzeJob = viewModelScope.launch {
      _isAnalyzingYoutube.value = true
      _youtubeError.value = null
      _youtubeAnalysis.value = null
      _rawYoutubePlaylist.value = null
      _playlistSelectionMode.value = false
      _selectedPlaylistTrackIds.value = emptySet()
      _selectedYoutubeFormatId.value = null
      _youtubeDownloadState.value = YoutubeDownloadState.Idle

      try {
        val extracted = YoutubeExtractor.extractPlaylist(rawUrl, limit = 100)
        if (extracted == null || extracted.tracks.isEmpty()) {
          _youtubeError.value = "Unable to load songs from this playlist. Make sure the playlist is public or unlisted."
          return@launch
        }

        val songs = extracted.tracks.mapIndexed { idx, item ->
          mapYoutubeSearchItem(
            item = item,
            sourceTag = "YouTube"
          ).copy(
            album = extracted.title,
            trackNumber = idx + 1
          )
        }

        _rawYoutubePlaylist.value = YoutubePlaylistResult(
          playlistId = extracted.playlistId,
          originalUrl = extracted.originalUrl,
          title = extracted.title,
          author = extracted.author,
          thumbnailUrl = extracted.thumbnailUrl,
          totalCount = extracted.totalCount.toInt().coerceAtLeast(songs.size),
          tracks = songs
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        val message = "Unable to load YouTube playlist. Check your network connection."
        _youtubeError.value = message
        reportError("Playlist Load Failed", t, message)
      } finally {
        _isAnalyzingYoutube.value = false
      }
    }
  }

  fun playLoadedPlaylist(shuffle: Boolean = false) {
    val tracks = youtubePlaylist.value?.tracks.orEmpty()
    if (tracks.isEmpty()) return
    if (shuffle) {
      shuffleAlbum(tracks)
    } else {
      playAlbumFromStart(tracks)
    }
  }

  private fun playlistBatchId(playlistId: String): String = "playlist_$playlistId"

  private var closeSelectionClearJob: Job? = null

  fun togglePlaylistSelectionMode() {
    val next = !_playlistSelectionMode.value
    closeSelectionClearJob?.cancel()
    _playlistSelectionMode.value = next
    if (next) {
      _selectedPlaylistTrackIds.value = emptySet()
    } else {
      closeSelectionClearJob = viewModelScope.launch {
        delay(com.example.ui.screens.SELECT_CLOSE_CLEAR_DELAY_MS)
        if (!_playlistSelectionMode.value) {
          _selectedPlaylistTrackIds.value = emptySet()
        }
      }
    }
  }

  fun togglePlaylistTrackSelection(trackId: String) {
    closeSelectionClearJob?.cancel()
    if (!_playlistSelectionMode.value) {
      _playlistSelectionMode.value = true
    }
    _selectedPlaylistTrackIds.update { current ->
      if (trackId in current) current - trackId else current + trackId
    }
  }

  fun selectAllPlaylistTracks() {
    val tracks = youtubePlaylist.value?.tracks.orEmpty()
    if (tracks.isEmpty()) return
    closeSelectionClearJob?.cancel()
    _playlistSelectionMode.value = true
    _selectedPlaylistTrackIds.value = tracks.map { it.id }.toSet()
  }

  fun clearPlaylistTrackSelection() {
    closeSelectionClearJob?.cancel()
    _selectedPlaylistTrackIds.value = emptySet()
  }

  fun downloadLoadedPlaylist(context: Context, onlyTrackIds: Set<String>? = null) {
    val playlist = youtubePlaylist.value ?: return
    val baseTracks = if (onlyTrackIds != null) {
      playlist.tracks.filter { it.id in onlyTrackIds }
    } else {
      playlist.tracks
    }
    if (baseTracks.isEmpty()) return
    val pending = baseTracks.filter {
      it.streamUrl.isNotBlank() &&
        it.id !in downloadedSongIds.value &&
        !songDownloadProgress.value.containsKey(it.id)
    }
    if (pending.isEmpty()) {
      Toast.makeText(
        context,
        context.getString(R.string.playlist_all_downloaded_toast),
        Toast.LENGTH_SHORT
      ).show()
      return
    }
    val batchId = playlistBatchId(playlist.playlistId)
    Toast.makeText(
      context,
      context.getString(R.string.playlist_downloading_count_toast, pending.size),
      Toast.LENGTH_SHORT
    ).show()
    pending.forEachIndexed { idx, song ->
      BackgroundDownloadRegistry.enqueueSongDownload(
        context = context,
        song = song,
        silentToast = idx > 0,
        batchId = batchId
      )
    }
    if (onlyTrackIds != null) {
      _playlistSelectionMode.value = false
      _selectedPlaylistTrackIds.value = emptySet()
    }
  }

  fun downloadSelectedPlaylistTracks(context: Context) {
    val selected = _selectedPlaylistTrackIds.value
    if (selected.isEmpty()) return
    downloadLoadedPlaylist(context = context, onlyTrackIds = selected)
  }

  fun cancelLoadedPlaylistDownloads(context: Context) {
    val playlist = youtubePlaylist.value ?: return
    val batchId = playlistBatchId(playlist.playlistId)
    var stopped = BackgroundDownloadRegistry.cancelBatch(batchId, silentToast = true)
    // Fallback for any playlist tracks started individually
    playlist.tracks.forEach { song ->
      if (songDownloadProgress.value.containsKey(song.id) &&
        BackgroundDownloadRegistry.cancelDownload(song.id, silentToast = true)
      ) {
        stopped++
      }
    }
    val msg = if (stopped > 0) {
      context.getString(R.string.playlist_download_stopped_toast, stopped)
    } else {
      context.getString(R.string.playlist_no_active_downloads_toast)
    }
    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
  }

  fun cancelDownloadItem(key: String) {
    BackgroundDownloadRegistry.cancelDownload(key)
  }

  fun cancelAllDownloads() {
    BackgroundDownloadRegistry.cancelAll()
  }

  fun retryDownloadItem(context: Context, key: String) {
    BackgroundDownloadRegistry.retryDownload(
      context = context,
      key = key,
      isFavoriteProvider = { id -> id in favoriteIds.value }
    )
  }

  fun retryAllFailedDownloads(context: Context) {
    BackgroundDownloadRegistry.retryAllFailed(
      context = context,
      isFavoriteProvider = { id -> id in favoriteIds.value }
    )
  }

  fun clearFinishedDownloads() {
    BackgroundDownloadRegistry.clearFinished()
  }

  fun saveLoadedPlaylist(onlyTrackIds: Set<String>? = null): String? {
    val playlist = youtubePlaylist.value ?: return null
    val tracksSnapshot = if (onlyTrackIds != null) {
      playlist.tracks.filter { it.id in onlyTrackIds }
    } else {
      playlist.tracks
    }
    if (tracksSnapshot.isEmpty()) return null
    val appContext = getApplication<Application>()
    val albumId = "yt_playlist_${playlist.playlistId}"
    val cleanTitle = playlist.title.trim().ifBlank { "YouTube Playlist" }
    val cleanArtist = playlist.author.trim().ifBlank { "YouTube" }

    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.unmarkAlbumDeleted(albumId)
        dao.upsertCustomAlbum(
          CustomAlbumEntity(
            albumId = albumId,
            title = cleanTitle,
            artist = cleanArtist,
            year = ""
          )
        )
        val baseTime = System.currentTimeMillis()
        val entries = tracksSnapshot.mapIndexed { idx, song ->
          AlbumTrackEntity(
            albumId = albumId,
            songId = song.id,
            title = song.title,
            artist = song.artist.ifBlank { cleanArtist },
            artworkUrl = song.artworkUrl,
            durationSeconds = song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
            streamUrl = song.streamUrl,
            source = song.source,
            genre = song.genre,
            bpm = song.bpm,
            mood = song.mood,
            albumName = cleanTitle,
            trackNumber = idx + 1,
            year = song.year,
            addedAt = baseTime + idx
          )
        }
        dao.insertAlbumTracks(entries)

        if (playlist.thumbnailUrl.isNotBlank() && dao.getAlbumCover(albumId) == null) {
          runCatching {
            val savedCover = AlbumCoverStorage.renderAndSavePhotoCover(
              context = appContext,
              albumId = albumId,
              imageSource = playlist.thumbnailUrl
            ).getOrNull()
            if (!savedCover.isNullOrBlank()) {
              dao.upsertAlbumCover(
                AlbumCoverEntity(
                  albumId = albumId,
                  coverPath = savedCover,
                  mode = CustomCoverMode.PHOTO.id,
                  sourceUris = playlist.thumbnailUrl
                )
              )
            }
          }
        }
      }
      Toast.makeText(
        appContext,
        appContext.getString(R.string.playlist_saved_toast, cleanTitle),
        Toast.LENGTH_SHORT
      ).show()
    }
    if (onlyTrackIds != null) {
      _playlistSelectionMode.value = false
      _selectedPlaylistTrackIds.value = emptySet()
    }
    return albumId
  }

  fun saveSelectedPlaylistTracks(): String? {
    val selected = _selectedPlaylistTrackIds.value
    if (selected.isEmpty()) return null
    return saveLoadedPlaylist(onlyTrackIds = selected)
  }

  fun playAnalyzedYoutubeTrack() {
    val analysis = _youtubeAnalysis.value ?: return
    val selectedId = _selectedYoutubeFormatId.value
    val selectedFmt = analysis.formats.firstOrNull { it.id == selectedId }
    val playableFmt = selectedFmt?.takeIf {
      it.extension.equals("m4a", ignoreCase = true) ||
        it.extension.equals("mp4", ignoreCase = true) ||
        it.extension.equals("mp3", ignoreCase = true) ||
        it.extension.equals("aac", ignoreCase = true) ||
        it.extension.equals("flac", ignoreCase = true) ||
        it.extension.equals("ogg", ignoreCase = true) ||
        it.extension.equals("wav", ignoreCase = true)
    } ?: pickBestPlayableFormat(analysis.formats)
      ?: selectedFmt
      ?: return
    StreamHeaderRegistry.register(playableFmt.streamUrl, playableFmt.requiredUserAgent)
    val isTikTok = analysis.videoId.startsWith("tt_", ignoreCase = true) ||
      analysis.originalUrl.contains("tiktok.com", ignoreCase = true)
    val song = TrackMetadataClassifier.enrich(
      Song(
        id = "yt_${analysis.videoId}",
        title = analysis.matchedTrackTitle,
        artist = analysis.matchedArtist,
        artworkUrl = analysis.thumbnailUrl,
        durationSeconds = analysis.durationSeconds,
        streamUrl = playableFmt.streamUrl,
        source = if (isTikTok) "TikTok" else "YouTube",
        isFavorite = "yt_${analysis.videoId}" in favoriteIds.value,
        fullDurationSeconds = analysis.durationSeconds
      )
    )
    playSong(song, listOf(song))
  }

  private fun isUnresolvedYoutubeWatchUrl(song: Song): Boolean {
    if (UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) return true
    return (song.id.startsWith("yt_") || song.streamUrl.contains("youtube.com/watch", ignoreCase = true)) &&
      (song.streamUrl.contains("youtube.com/watch", ignoreCase = true) ||
        song.streamUrl.contains("youtu.be/", ignoreCase = true))
  }

  private fun pickBestPlayableFormat(formats: List<AudioFormatOption>): AudioFormatOption? {
    if (formats.isEmpty()) return null
    val mp3 = formats.filter { it.extension.equals("mp3", ignoreCase = true) }
    if (mp3.isNotEmpty()) return mp3.first()
    val m4a = formats.filter { it.extension.equals("m4a", ignoreCase = true) }
    if (m4a.isNotEmpty()) return m4a.first()
    val mp4 = formats.filter { it.extension.equals("mp4", ignoreCase = true) }
    if (mp4.isNotEmpty()) return mp4.first()
    return formats.first()
  }

  private suspend fun getOrExtractYoutubeData(
    videoId: String,
    forceRefresh: Boolean = false
  ): ExtractedYoutubeData? {
    val now = System.currentTimeMillis()
    if (!forceRefresh) {
      val cached = youtubeExtractCache[videoId]
      if (cached != null && now - cached.first < 15 * 60_000L && cached.second.audioFormats.isNotEmpty()) {
        return cached.second
      }
    }
    val extracted = YoutubeExtractor.extractFullAudio(videoId)
    if (extracted != null && extracted.audioFormats.isNotEmpty()) {
      youtubeExtractCache[videoId] = now to extracted
    }
    return extracted
  }

  private suspend fun resolveSongYoutubeVideoId(song: Song): String? {
    if (UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) {
      return UniversalMusicLinkImporter.resolveBestYoutubeVideoForTrack(
        title = song.title,
        artist = song.artist,
        targetDurationSec = song.durationSeconds
      )?.videoId
    }
    val fromStream = YoutubeExtractor.extractVideoId(song.streamUrl)
    if (!fromStream.isNullOrBlank()) return fromStream
    if (song.id.startsWith("yt_") && !song.id.startsWith("yt_sp_")) {
      return song.id.removePrefix("yt_")
    }
    return null
  }

  fun openYoutubeFormatSheet(song: Song) {
    val immediateVideoId = if (!UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) {
      YoutubeExtractor.extractVideoId(song.streamUrl)
        ?: song.id.takeIf { it.startsWith("yt_") && !it.startsWith("yt_sp_") }?.removePrefix("yt_")
    } else null

    if (immediateVideoId.isNullOrBlank() && !UniversalMusicLinkImporter.isUnresolvedSearchStreamUrl(song.streamUrl)) {
      downloadSong(getApplication(), song)
      return
    }

    formatSheetJob?.cancel()
    _formatSheetState.value = YoutubeFormatSheetState.Loading(song = song, videoId = immediateVideoId ?: song.id)
    formatSheetJob = viewModelScope.launch {
      try {
        val videoId = immediateVideoId ?: resolveSongYoutubeVideoId(song)
        if (videoId.isNullOrBlank()) {
          _formatSheetState.value = YoutubeFormatSheetState.Error(
            song = song,
            videoId = song.id,
            message = "Could not find a matching audio stream for \"${song.title}\"."
          )
          return@launch
        }
        val extracted = getOrExtractYoutubeData(videoId)
        val formats = extracted?.audioFormats.orEmpty()
        if (extracted == null || formats.isEmpty()) {
          val reason = extracted?.extractorError?.takeIf { it.isNotBlank() }
          _formatSheetState.value = YoutubeFormatSheetState.Error(
            song = song,
            videoId = videoId,
            message = reason ?: "Could not load audio formats for this track."
          )
          return@launch
        }
        val durSec = extracted.durationSeconds.takeIf { it > 0L } ?: song.durationSeconds
        val analysis = YoutubeAnalysisResult(
          videoId = videoId,
          originalUrl = "https://www.youtube.com/watch?v=$videoId",
          videoTitle = extracted.title.ifBlank { song.title },
          channelName = extracted.author.ifBlank { song.artist },
          thumbnailUrl = extracted.thumbnailUrl.ifBlank { song.artworkUrl },
          matchedTrackTitle = song.title,
          matchedArtist = song.artist,
          durationSeconds = durSec,
          formats = formats
        )
        _formatSheetState.value = YoutubeFormatSheetState.Ready(
          song = song.copy(durationSeconds = durSec, fullDurationSeconds = durSec),
          analysis = analysis,
          selectedFormatId = formats.first().id,
          downloadState = YoutubeDownloadState.Idle
        )
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
        _formatSheetState.value = YoutubeFormatSheetState.Error(
          song = song,
          videoId = immediateVideoId ?: song.id,
          message = "Unable to load formats. Check your connection."
        )
      }
    }
  }

  fun closeYoutubeFormatSheet() {
    val current = _formatSheetState.value
    if (current is YoutubeFormatSheetState.Ready && current.downloadState is YoutubeDownloadState.Downloading) {
      // Allow closing only if not actively downloading, or keep closing safe without losing state
      formatSheetJob?.cancel()
    } else {
      formatSheetJob?.cancel()
    }
    _formatSheetState.value = YoutubeFormatSheetState.Closed
  }

  fun selectFormatSheetOption(formatId: String) {
    val current = _formatSheetState.value
    if (current is YoutubeFormatSheetState.Ready && current.downloadState !is YoutubeDownloadState.Downloading) {
      _formatSheetState.value = current.copy(
        selectedFormatId = formatId,
        downloadState = if (current.downloadState is YoutubeDownloadState.Error) {
          YoutubeDownloadState.Idle
        } else {
          current.downloadState
        }
      )
    }
  }

  fun playFromFormatSheet() {
    val current = _formatSheetState.value
    if (current is YoutubeFormatSheetState.Ready) {
      val dl = current.downloadState
      if (dl is YoutubeDownloadState.Saved) {
        playSong(dl.song, listOf(dl.song))
        return
      }
      val selected = current.analysis.formats.firstOrNull { it.id == current.selectedFormatId }
      val fmt = selected?.takeIf { it.extension.equals("m4a", ignoreCase = true) || it.extension.equals("mp4", ignoreCase = true) }
        ?: pickBestPlayableFormat(current.analysis.formats)
        ?: selected
      if (fmt != null) {
        StreamHeaderRegistry.register(fmt.streamUrl, fmt.requiredUserAgent)
        val playable = current.song.copy(
          streamUrl = fmt.streamUrl,
          durationSeconds = current.analysis.durationSeconds.takeIf { it > 0L } ?: current.song.durationSeconds,
          fullDurationSeconds = current.analysis.durationSeconds.takeIf { it > 0L } ?: current.song.fullDurationSeconds
        )
        playSong(playable, listOf(playable))
      }
    } else if (current is YoutubeFormatSheetState.Loading) {
      playSong(current.song, listOf(current.song))
    }
  }

  fun downloadFromFormatSheet(context: Context) {
    val current = _formatSheetState.value
    if (current !is YoutubeFormatSheetState.Ready) return
    if (current.downloadState is YoutubeDownloadState.Downloading) return

    val analysis = current.analysis
    val format = analysis.formats.firstOrNull { it.id == current.selectedFormatId }
      ?: analysis.formats.firstOrNull()
      ?: return

    BackgroundDownloadRegistry.enqueueFormatDownload(
      context = context,
      songIdForBadge = current.song.id,
      analysis = analysis,
      initialFormat = format,
      isFavoriteProvider = { id -> id in favoriteIds.value }
    )
  }

  fun downloadAnalyzedTrack(context: Context) {
    val analysis = _youtubeAnalysis.value ?: return
    val selectedId = _selectedYoutubeFormatId.value
    val format = analysis.formats.firstOrNull { it.id == selectedId } ?: analysis.formats.firstOrNull() ?: return
    if (_youtubeDownloadState.value is YoutubeDownloadState.Downloading) return

    BackgroundDownloadRegistry.enqueueFormatDownload(
      context = context,
      songIdForBadge = "yt_${analysis.videoId}",
      analysis = analysis,
      initialFormat = format,
      isFavoriteProvider = { id -> id in favoriteIds.value }
    )
  }

  fun startUpdateLogoIntro() {
    if (logoIntroPlayed) return
    val currentStage = updateManager.uiState.value.stage
    if (currentStage != UpdateStage.Idle && currentStage != UpdateStage.UpToDate) return
    logoIntroPlayed = true
    logoTransitionJob?.cancel()
    _logoIntroActive.value = true
    logoTransitionJob = viewModelScope.launch {
      delay(1700L)
      _logoIntroActive.value = false
    }
  }

  fun dismissWhatsNewSheet() {
    _showWhatsNewSheet.value = false
    viewModelScope.launch {
      prefsManager.setLastSeenVersionCode(BuildConfig.VERSION_CODE.toLong())
    }
  }

  fun checkForUpdates(context: Context = getApplication(), silent: Boolean = false) {
    val owner = githubOwner.value.trim().ifBlank { "MEYYYNASH" }
    val repo = githubRepo.value.trim().ifBlank { "AURIX" }
    updateManager.checkForUpdates(githubOwner = owner, githubRepo = repo, silent = silent)
  }

  fun downloadAndInstallUpdate(context: Context = getApplication()) {
    updateManager.startOrResumeDownload()
  }

  fun pauseUpdateDownload() {
    updateManager.pauseDownload()
  }

  fun cancelUpdateDownload() {
    updateManager.cancelDownload()
  }

  fun retryUpdateAction() {
    updateManager.retryFailedAction()
  }

  fun installDownloadedApk(context: Context = getApplication()) {
    updateManager.launchSystemInstaller()
  }

  fun openUnknownAppsSettings() {
    updateManager.openUnknownSourcesSettings()
  }

  fun onUpdateHostResumed() {
    updateManager.onHostResumed()
  }

  fun openGitHubRepo(context: Context = getApplication()) {
    updateManager.openReleasePage(context)
  }

  fun restartApp(context: Context = getApplication()) {
    updateManager.restartApp(context)
  }

  fun downloadSong(context: Context, song: Song) {
    BackgroundDownloadRegistry.enqueueSongDownload(
      context = context,
      song = song,
      wifiOnly = downloadWifiOnly.value,
      storageCapMb = downloadStorageCapMb.value
    )
  }

  fun downloadPlaylist(context: Context, playlistTitle: String, tracks: List<Song>) {
    BackgroundDownloadRegistry.enqueuePlaylistDownload(
      context = context,
      playlistTitle = playlistTitle,
      tracks = tracks,
      wifiOnly = downloadWifiOnly.value,
      storageCapMb = downloadStorageCapMb.value
    )
  }

  fun setDownloadWifiOnly(wifiOnly: Boolean) {
    safeLaunch(notifyUser = false) { prefsManager.setDownloadWifiOnly(wifiOnly) }
  }

  fun setDownloadStorageCapMb(capMb: Int) {
    safeLaunch(notifyUser = false) { prefsManager.setDownloadStorageCapMb(capMb) }
  }

  fun saveTrackMetadataOverride(
    override: TrackMetadataOverride,
    embedIntoFile: Boolean = false,
    targetSong: Song? = null
  ) {
    val updatedMap = _trackOverrides.value + (override.songId to override)
    _trackOverrides.value = updatedMap
    safeLaunch(notifyUser = false) {
      TrackMetadataOverrideStore.saveAll(getApplication(), updatedMap)
      if (embedIntoFile && targetSong != null && AudioTagWriter.isLocalEditableSong(targetSong)) {
        val localized = localizedAppContext()
        val effectiveSong = override.applyTo(targetSong)
        val result = AudioTagWriter.embedMetadataIntoSongFile(
          context = localized,
          song = targetSong,
          title = override.title ?: effectiveSong.title,
          artist = override.artist ?: effectiveSong.artist,
          album = override.album ?: effectiveSong.album,
          year = override.year ?: effectiveSong.year,
          genre = override.genre ?: effectiveSong.genre,
          artworkSource = override.artworkPath ?: effectiveSong.artworkUrl
        )
        withContext(Dispatchers.Main.immediate) {
          when (result) {
            is AudioTagEmbedResult.Success -> {
              val msg = if (result.embeddedCover) {
                localized.getString(R.string.edit_track_embed_success, result.format.displayLabel)
              } else {
                localized.getString(R.string.edit_track_embed_tags_only, result.format.displayLabel)
              }
              Toast.makeText(localized, msg, Toast.LENGTH_SHORT).show()
            }
            AudioTagEmbedResult.ReadOnlyOrUnavailable -> {
              Toast.makeText(localized, localized.getString(R.string.edit_track_embed_readonly), Toast.LENGTH_SHORT).show()
            }
            AudioTagEmbedResult.UnsupportedFormat -> {
              Toast.makeText(localized, localized.getString(R.string.edit_track_embed_unsupported), Toast.LENGTH_SHORT).show()
            }
            else -> Unit
          }
        }
      }
    }
    _rawCurrentSong.value?.let { cur ->
      if (cur.id == override.songId) {
        _rawCurrentSong.value = override.applyTo(cur)
      }
    }
    _queue.update { q ->
      q.map { item -> if (item.id == override.songId) override.applyTo(item) else item }
    }
  }

  fun clearTrackMetadataOverride(songId: String) {
    val updatedMap = _trackOverrides.value - songId
    _trackOverrides.value = updatedMap
    safeLaunch(notifyUser = false) {
      TrackMetadataOverrideStore.saveAll(getApplication(), updatedMap)
    }
  }

  fun applyBatchTagOverrides(songs: List<Song>, request: BatchTagRequest) {
    if (songs.isEmpty() || !request.hasAnyChange) return
    safeLaunch(notifyUser = false) {
      val currentMap = _trackOverrides.value.toMutableMap()
      val newOverrides = mutableMapOf<String, TrackMetadataOverride>()
      songs.forEach { song ->
        val nextOverride = BatchTagHelper.buildOverrideForSong(
          song = song,
          existing = currentMap[song.id],
          request = request
        )
        currentMap[song.id] = nextOverride
        newOverrides[song.id] = nextOverride
      }
      _trackOverrides.value = currentMap
      TrackMetadataOverrideStore.saveAll(getApplication(), currentMap)

      _rawCurrentSong.value?.let { cur ->
        newOverrides[cur.id]?.let { _rawCurrentSong.value = it.applyTo(cur) }
      }
      _queue.update { q ->
        q.map { item -> newOverrides[item.id]?.applyTo(item) ?: item }
      }

      var embeddedCount = 0
      val embedTargets = if (request.embedIntoLocalFiles) {
        songs.filter { AudioTagWriter.isLocalEditableSong(it) }
      } else {
        emptyList()
      }
      val localized = localizedAppContext()
      if (embedTargets.isNotEmpty()) {
        embedTargets.forEachIndexed { idx, song ->
          _batchTagProgress.value = BatchTagProgress(
            completed = idx,
            total = embedTargets.size,
            currentTitle = song.title
          )
          val ov = newOverrides[song.id]
          val effective = ov?.applyTo(song) ?: song
          val res = AudioTagWriter.embedMetadataIntoSongFile(
            context = localized,
            song = song,
            title = ov?.title ?: effective.title,
            artist = ov?.artist ?: effective.artist,
            album = ov?.album ?: effective.album,
            year = ov?.year ?: effective.year,
            genre = ov?.genre ?: effective.genre,
            artworkSource = ov?.artworkPath ?: effective.artworkUrl
          )
          if (res is AudioTagEmbedResult.Success) embeddedCount++
        }
      }
      _batchTagProgress.value = null

      withContext(Dispatchers.Main.immediate) {
        val msg = if (embeddedCount > 0) {
          localized.getString(R.string.batch_tag_done_embedded, songs.size, embeddedCount)
        } else {
          localized.getString(R.string.batch_tag_done_saved, songs.size)
        }
        Toast.makeText(localized, msg, Toast.LENGTH_SHORT).show()
      }
    }
  }

  private fun todayDateKey(): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
  }

  private fun formatTodayBadge(): String {
    return "Updated Today • ${SimpleDateFormat("MMM d", Locale.US).format(Date())}"
  }

  private fun isQualityViralTrack(title: String?, artist: String?): Boolean {
    val t = title.orEmpty().lowercase(Locale.US)
    val a = artist.orEmpty().lowercase(Locale.US)
    if (t.isBlank()) return false
    val combined = "$t $a"
    val blocked = listOf(
      "workout mix",
      "power music",
      "mixxc",
      "karaoke",
      "ringtone",
      "lullaby",
      "originally performed",
      "made famous by",
      "tribute to",
      "8d audio",
      "sleep music",
      "baby sleep",
      "bpm)",
      "ai cover",
      "ai version",
      "ai song",
      "ai music",
      "ai sound",
      "ai generated",
      "ai voice",
      "ai remix",
      "made with ai",
      "suno",
      "udio",
      "tiktok sound",
      "viral sound",
      "meme sound",
      "sound effect",
      "sfx",
      "sped up",
      "slowed",
      "reverb",
      "nightcore",
      "type beat",
      "instrumental"
    )
    if (blocked.any { kw -> combined.contains(kw) }) return false
    if (Regex("""\b(ai|a\.i\.)\b""").containsMatchIn(combined)) return false
    return true
  }

  private fun isSingleQualityYoutubeSong(item: YoutubeSearchItem, parsedTitle: String, parsedArtist: String): Boolean {
    if (item.videoId.isBlank() || parsedTitle.isBlank()) return false
    if (!isQualityViralTrack(parsedTitle, parsedArtist)) return false
    val combined = "${item.rawTitle} ${item.author}".lowercase(Locale.US)
    val compilationKeywords = listOf(
      "#shorts", "shorts", "playlist", "1 hour", "2 hours", "hour mix", "megamix", "full album",
      "top 50", "top 40", "top 20", "nonstop", "compilation", "study with me"
    )
    if (compilationKeywords.any { combined.contains(it) }) return false
    // Require full-length YouTube songs (60s..600s); reject shorts/snippets and long mixes
    if (item.durationSeconds < 60L || item.durationSeconds > 600L) return false
    return true
  }

  private fun mapYoutubeSearchItem(
    item: YoutubeSearchItem,
    sourceTag: String = "YouTube",
    moodHint: String = "",
    genreHint: String? = null
  ): Song {
    val (parsedTitle, parsedArtist) = parseYoutubeTitleAndArtist(item.rawTitle, item.author)
    val resolvedTitle = parsedTitle.ifBlank { item.rawTitle }
    val resolvedArtist = parsedArtist.ifBlank { item.author.ifBlank { "YouTube" } }
    return TrackMetadataClassifier.enrich(
      Song(
        id = "yt_${item.videoId}",
        title = resolvedTitle,
        artist = resolvedArtist,
        artworkUrl = item.thumbnailUrl,
        durationSeconds = item.durationSeconds,
        streamUrl = "https://www.youtube.com/watch?v=${item.videoId}",
        source = sourceTag,
        fullDurationSeconds = item.durationSeconds,
        mood = moodHint,
        genre = genreHint.orEmpty()
      ),
      genreHint = genreHint
    )
  }

  private suspend fun fetchYoutubeFeedTracks(
    queries: List<String>,
    sourceTag: String = "YouTube",
    limitPerQuery: Int = 20,
    moodHint: String = "",
    genreHint: String? = null
  ): List<Song> = withContext(Dispatchers.IO) {
    val collected = LinkedHashMap<String, Song>()
    val seenKeys = HashSet<String>()
    for (q in queries) {
      val results = runCatching { YoutubeExtractor.searchSongs(query = q, limit = limitPerQuery) }.getOrNull().orEmpty()
      for (item in results) {
        val (parsedTitle, parsedArtist) = parseYoutubeTitleAndArtist(item.rawTitle, item.author)
        if (!isSingleQualityYoutubeSong(item, parsedTitle, parsedArtist)) continue
        val song = mapYoutubeSearchItem(
          item = item,
          sourceTag = sourceTag,
          moodHint = moodHint,
          genreHint = genreHint
        )
        val dedupeKey = "${normalizeForMatch(song.title)}::${normalizeArtistKey(song.artist)}"
        if (song.id !in collected && dedupeKey !in seenKeys) {
          collected[song.id] = song
          seenKeys.add(dedupeKey)
        }
      }
      if (collected.size >= 24) break
    }
    collected.values.toList()
  }

  private fun mapItunesTracks(
    results: List<ItunesTrack>,
    sourceTag: String = "iTunes 30s",
    albumOverride: String? = null
  ): List<Song> {
    return results.mapNotNull { track ->
      val preview = track.previewUrl?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val title = track.trackName?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val artist = track.artistName?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
      if (!isQualityViralTrack(title, artist)) return@mapNotNull null
      val artworkRaw = track.artworkUrl100?.takeIf { it.isNotBlank() }
        ?: track.artworkUrl60?.takeIf { it.isNotBlank() }
        ?: ""
      val artwork = artworkRaw
        .replace("100x100bb", "600x600bb")
        .replace("60x60bb", "600x600bb")
      val durationSec = ((track.trackTimeMillis ?: 30_000L) / 1000L).coerceAtLeast(1L)
      val year = track.releaseDate?.take(4).orEmpty()
      TrackMetadataClassifier.enrich(
        Song(
          id = "itunes_${track.trackId}",
          title = title,
          artist = artist,
          artworkUrl = artwork,
          durationSeconds = durationSec,
          streamUrl = preview,
          source = sourceTag,
          fullDurationSeconds = durationSec,
          genre = track.primaryGenreName.orEmpty(),
          album = albumOverride ?: track.collectionName.orEmpty(),
          year = year
        ),
        genreHint = track.primaryGenreName
      )
    }
  }

  private suspend fun fetchItunesFeedTracks(
    queries: List<String>,
    sourceTag: String = "iTunes 30s",
    countries: List<String> = listOf("US", "GB"),
    targetCount: Int = 24
  ): List<Song> = withContext(Dispatchers.IO) {
    val collected = LinkedHashMap<String, Song>()
    val seenKeys = HashSet<String>()
    for (country in countries) {
      for (q in queries) {
        val resp = runCatching {
          NetworkClient.itunesApi.searchTracks(term = q, limit = 25, country = country)
        }.getOrNull()
        val mapped = mapItunesTracks(resp?.results.orEmpty(), sourceTag = sourceTag)
        for (song in mapped) {
          val dedupeKey = "${normalizeForMatch(song.title)}::${normalizeArtistKey(song.artist)}"
          if (song.id !in collected && dedupeKey !in seenKeys) {
            collected[song.id] = song
            seenKeys.add(dedupeKey)
          }
        }
        if (collected.size >= targetCount) break
      }
      if (collected.size >= targetCount) break
    }
    collected.values.toList()
  }

  private suspend fun fetchAppleDailyChartTracks(
    sourceTag: String = "iTunes 30s",
    countries: List<String> = listOf("us"),
    fallbackQueries: List<String> = listOf("billboard hot 100", "today's hits", "pop hits 2026")
  ): List<Song> = withContext(Dispatchers.IO) {
    val chartEntries = mutableListOf<AppleChartEntry>()
    val seenChartKeys = HashSet<String>()
    for (country in countries) {
      val entries = runCatching {
        NetworkClient.appleChartsApi.getTopSongs(country).feed?.results.orEmpty()
      }.getOrNull().orEmpty()
      for (entry in entries) {
        val title = entry.name?.trim().orEmpty()
        val artist = entry.artistName?.trim().orEmpty()
        if (title.isBlank() || artist.isBlank()) continue
        if (!isQualityViralTrack(title, artist)) continue
        val key = "${normalizeForMatch(title)}::${normalizeArtistKey(artist)}"
        if (seenChartKeys.add(key)) {
          chartEntries.add(entry)
        }
        if (chartEntries.size >= 24) break
      }
      if (chartEntries.size >= 24) break
    }

    val resolved = mutableListOf<Song>()
    if (chartEntries.isNotEmpty()) {
      val semaphore = Semaphore(4)
      val pairs = coroutineScope {
        chartEntries.map { entry ->
          async {
            semaphore.withPermit {
              val title = entry.name?.trim().orEmpty()
              val artist = entry.artistName?.trim().orEmpty()
              val search = runCatching {
                NetworkClient.itunesApi.searchTracks(term = "$title $artist", limit = 4, country = "US")
              }.getOrNull()
              val mapped = mapItunesTracks(search?.results.orEmpty(), sourceTag = sourceTag)
              val exact = mapped.firstOrNull {
                normalizeForMatch(it.title).contains(normalizeForMatch(title)) ||
                  normalizeArtistKey(it.artist).contains(normalizeArtistKey(artist))
              } ?: mapped.firstOrNull()
              exact?.let { matched ->
                val hiArt = entry.artworkUrl100
                  ?.replace("100x100bb", "600x600bb")
                  ?.takeIf { it.isNotBlank() }
                if (hiArt != null && matched.artworkUrl.isBlank()) matched.copy(artworkUrl = hiArt) else matched
              }
            }
          }
        }.awaitAll()
      }
      val seen = HashSet<String>()
      for (song in pairs) {
        if (song != null) {
          val key = "${normalizeForMatch(song.title)}::${normalizeArtistKey(song.artist)}"
          if (seen.add(key)) resolved.add(song)
        }
      }
    }

    if (resolved.size < 12) {
      val extra = fetchItunesFeedTracks(
        queries = fallbackQueries,
        sourceTag = sourceTag,
        targetCount = 24
      )
      val seenIds = resolved.mapTo(HashSet()) { it.id }
      for (s in extra) {
        if (seenIds.add(s.id)) resolved.add(s)
        if (resolved.size >= 24) break
      }
    }
    resolved
  }

  private fun interleaveTracks(
    first: List<Song>,
    second: List<Song>,
    limit: Int = 24
  ): List<Song> {
    val result = ArrayList<Song>(minOf(first.size + second.size, limit))
    val seenIds = HashSet<String>()
    val maxLen = maxOf(first.size, second.size)
    for (i in 0 until maxLen) {
      if (i < first.size) {
        val track = first[i]
        if (seenIds.add(track.id)) result.add(track)
      }
      if (result.size >= limit) break
      if (i < second.size) {
        val track = second[i]
        if (seenIds.add(track.id)) result.add(track)
      }
      if (result.size >= limit) break
    }
    return result
  }

  fun loadPopularYoutubeSongs(forceRefresh: Boolean = false) {
    if (!forceRefresh && _rawPopularYoutube.value.isNotEmpty()) return
    if (_isLoadingPopularYoutube.value) return
    viewModelScope.launch {
      _isLoadingPopularYoutube.value = true
      try {
        val tracks = fetchYoutubeFeedTracks(
          queries = listOf(
            "top popular songs 2026 official audio",
            "trending music hits 2026 official audio",
            "billboard hot hits pop r&b official audio"
          ),
          sourceTag = "YouTube",
          limitPerQuery = 22
        )
        if (tracks.isNotEmpty()) {
          _rawPopularYoutube.value = tracks
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
      } finally {
        _isLoadingPopularYoutube.value = false
      }
    }
  }

  fun loadTiktokViralNewPipeSongs(forceRefresh: Boolean = false) {
    if (!forceRefresh && _rawTiktokViralNewPipe.value.isNotEmpty()) return
    if (_isLoadingTiktokViralNewPipe.value) return
    viewModelScope.launch {
      _isLoadingTiktokViralNewPipe.value = true
      try {
        val tracks = withContext(Dispatchers.IO) {
          val rawItems = runCatching { YoutubeExtractor.fetchTikTokViralChartTracks(limit = 32) }
            .getOrNull()
            .orEmpty()
          val collected = LinkedHashMap<String, Song>()
          val seenKeys = HashSet<String>()
          for (item in rawItems) {
            val (parsedTitle, parsedArtist) = parseYoutubeTitleAndArtist(item.rawTitle, item.author)
            if (!isSingleQualityYoutubeSong(item, parsedTitle, parsedArtist)) continue
            val song = mapYoutubeSearchItem(
              item = item,
              sourceTag = "YouTube",
              genreHint = "Pop"
            )
            val dedupeKey = "${normalizeForMatch(song.title)}::${normalizeArtistKey(song.artist)}"
            if (song.id !in collected && dedupeKey !in seenKeys) {
              collected[song.id] = song
              seenKeys.add(dedupeKey)
            }
          }
          collected.values.toList()
        }
        if (tracks.isNotEmpty()) {
          _rawTiktokViralNewPipe.value = tracks
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
      } finally {
        _isLoadingTiktokViralNewPipe.value = false
      }
    }
  }

  fun loadNewAlbums(forceRefresh: Boolean = false) {
    if (!forceRefresh && _rawNewAlbums.value.isNotEmpty()) return
    if (_isLoadingNewAlbums.value) return
    viewModelScope.launch {
      _isLoadingNewAlbums.value = true
      try {
        val loaded = withContext(Dispatchers.IO) {
          val chartAlbums = runCatching {
            NetworkClient.appleChartsApi.getTopAlbums("us").feed?.results.orEmpty()
          }.getOrNull().orEmpty()

          val fromCharts = chartAlbums.mapNotNull { entry ->
            val colId = entry.id?.trim().orEmpty()
            val title = entry.name?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val artist = entry.artistName?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val art = entry.artworkUrl100
              ?.replace("100x100bb", "600x600bb")
              ?.replace("100x100", "600x600")
              .orEmpty()
            FeaturedAlbumItem(
              id = "itunes_album_${colId.ifBlank { computeAlbumId(title, artist) }}",
              collectionId = colId,
              title = title,
              artist = artist,
              artworkUrl = art,
              year = entry.releaseDate?.take(4).orEmpty(),
              source = "iTunes"
            )
          }

          if (fromCharts.isNotEmpty()) {
            fromCharts
          } else {
            val fallbackSearch = runCatching {
              NetworkClient.itunesApi.searchTracks(term = "new album hits 2026", limit = 25, country = "US")
            }.getOrNull()?.results.orEmpty()
            val seenCollections = HashSet<String>()
            fallbackSearch.mapNotNull { tr ->
              val colId = tr.collectionId?.toString().orEmpty()
              val colTitle = tr.collectionName?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
              val artist = tr.artistName?.trim()?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
              val key = colId.ifBlank { computeAlbumId(colTitle, artist) }
              if (!seenCollections.add(key)) return@mapNotNull null
              val art = tr.artworkUrl100
                ?.replace("100x100bb", "600x600bb")
                .orEmpty()
              FeaturedAlbumItem(
                id = "itunes_album_$key",
                collectionId = colId,
                title = colTitle,
                artist = artist,
                artworkUrl = art,
                year = tr.releaseDate?.take(4).orEmpty(),
                source = "iTunes"
              )
            }
          }
        }
        if (loaded.isNotEmpty()) {
          _rawNewAlbums.value = loaded
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
      } finally {
        _isLoadingNewAlbums.value = false
      }
    }
  }

  fun selectDailyFeed(category: DailyFeedCategory) {
    _selectedDailyFeed.value = category
    loadDailyRecommendations(category = category, forceRefresh = false)
  }

  fun refreshDailyFeedIfNewDay() {
    val today = todayDateKey()
    if (today != lastFeedDateKey) {
      lastFeedDateKey = today
      dailyFeedCache.clear()
      _dailyUpdatedLabel.value = formatTodayBadge()
      loadDailyRecommendations(category = _selectedDailyFeed.value, forceRefresh = true)
      loadPopularYoutubeSongs(forceRefresh = true)
      loadTiktokViralNewPipeSongs(forceRefresh = true)
    }
  }

  fun loadDailyRecommendations(
    category: DailyFeedCategory = _selectedDailyFeed.value,
    forceRefresh: Boolean = false
  ) {
    if (forceRefresh && _isLoadingFeatured.value) {
      return
    }
    if (forceRefresh) {
      loadPopularYoutubeSongs(forceRefresh = true)
      loadTiktokViralNewPipeSongs(forceRefresh = true)
    }
    val today = todayDateKey()
    if (today != lastFeedDateKey) {
      lastFeedDateKey = today
      dailyFeedCache.clear()
    }
    if (!forceRefresh) {
      _dailyUpdatedJustNow.value = false
    }
    _dailyUpdatedLabel.value = formatTodayBadge()

    val cacheKey = today to category
    if (!forceRefresh) {
      dailyFeedCache[cacheKey]?.takeIf { it.isNotEmpty() }?.let { cached ->
        _rawFeatured.value = cached
        _featuredError.value = null
        _isLoadingFeatured.value = false
        return
      }
    }

    feedJob?.cancel()
    feedJob = viewModelScope.launch {
      _isLoadingFeatured.value = true
      _featuredError.value = null
      try {
        val loaded: List<Song> = when (category) {
          DailyFeedCategory.TIKTOK_VIRAL -> {
            // Strictly from real iTunes / Apple Music viral & top chart tracks (no AI uploads)
            val chartHits = fetchAppleDailyChartTracks(
              sourceTag = "iTunes 30s",
              countries = listOf("us", "gb"),
              fallbackQueries = listOf("billboard hot 100", "today's hits", "pop hits 2026", "r&b hits")
            )
            if (chartHits.size >= 16) {
              chartHits
            } else {
              val extraHits = fetchItunesFeedTracks(
                queries = listOf("pop hits 2026", "billboard hot 100", "dance pop hits", "hip hop hits"),
                sourceTag = "iTunes 30s",
                countries = listOf("US", "GB"),
                targetCount = 24
              )
              (chartHits + extraHits).distinctBy { it.id }.take(24)
            }
          }
          DailyFeedCategory.DAILY_CHARTS -> {
            // Daily Top combined from iTunes + YouTube
            coroutineScope {
              val itunesDeferred = async {
                fetchAppleDailyChartTracks(
                  sourceTag = "iTunes 30s",
                  countries = listOf("us")
                )
              }
              val ytDeferred = async {
                fetchYoutubeFeedTracks(
                  queries = listOf(
                    "top global songs 2026 official audio",
                    "billboard hot 100 hits official audio"
                  ),
                  sourceTag = "YouTube",
                  limitPerQuery = 16
                )
              }
              interleaveTracks(itunesDeferred.await(), ytDeferred.await(), limit = 24)
            }
          }
          DailyFeedCategory.PHONK_EDITS -> {
            // Phonk strictly from full-length YouTube tracks
            fetchYoutubeFeedTracks(
              queries = listOf(
                "brazilian phonk official audio",
                "montagem phonk viral official audio",
                "drift phonk song official audio",
                "phonk house trending music"
              ),
              sourceTag = "YouTube",
              limitPerQuery = 18,
              genreHint = "Phonk"
            )
          }
          DailyFeedCategory.KHMER_ASIA -> {
            // Khmer & Asia combined from iTunes and YouTube
            coroutineScope {
              val itunesDeferred = async {
                fetchItunesFeedTracks(
                  queries = listOf("vannda", "suly pheng", "tena", "khmer pop", "asian pop hits"),
                  sourceTag = "iTunes 30s",
                  countries = listOf("US", "SG"),
                  targetCount = 14
                )
              }
              val ytDeferred = async {
                fetchYoutubeFeedTracks(
                  queries = listOf(
                    "vannda official audio",
                    "suly pheng new song official",
                    "khmer new song 2026 official audio",
                    "asian pop trending song official audio"
                  ),
                  sourceTag = "YouTube",
                  limitPerQuery = 14,
                  genreHint = "Pop"
                )
              }
              interleaveTracks(itunesDeferred.await(), ytDeferred.await(), limit = 24)
            }
          }
        }

        if (loaded.isNotEmpty()) {
          dailyFeedCache[cacheKey] = loaded
          _rawFeatured.value = loaded
          _featuredError.value = null
          if (forceRefresh) {
            _dailyUpdatedJustNow.value = true
          }
        } else {
          _rawFeatured.value = emptyList()
          _featuredError.value = getApplication<Application>().getString(R.string.home_refresh_error)
          _dailyUpdatedJustNow.value = false
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
        _rawFeatured.value = emptyList()
        _featuredError.value = getApplication<Application>().getString(R.string.home_refresh_error)
        _dailyUpdatedJustNow.value = false
      } finally {
        _isLoadingFeatured.value = false
      }
    }
  }

  private fun observeSearchRequests() {
    viewModelScope.launch {
      _searchDispatch.collectLatest { dispatch ->
        val trimmed = dispatch.query.trim()
        if (trimmed.isEmpty()) {
          _rawSearchResults.value = emptyList()
          _searchError.value = null
          _isSearching.value = false
          _searchUiState.value = SearchUiState.Idle
          return@collectLatest
        }

        if (dispatch.debounceMs > 0L) {
          delay(dispatch.debounceMs)
        }
        currentCoroutineContext().ensureActive()

        _isSearching.value = true
        _searchError.value = null
        _searchUiState.value = SearchUiState.Loading(mode = dispatch.mode, query = trimmed)
        try {
          when (dispatch.mode) {
            SearchMode.YouTubeSearch -> {
              val isLink = (trimmed.contains("youtube.com", ignoreCase = true) || trimmed.contains("youtu.be", ignoreCase = true))
              val pastedVideoId = if (isLink) YoutubeExtractor.extractVideoId(trimmed) else null
              val mapped = if (!pastedVideoId.isNullOrBlank()) {
                val extracted = getOrExtractYoutubeData(pastedVideoId)
                currentCoroutineContext().ensureActive()
                val bestFmt = pickBestPlayableFormat(extracted?.audioFormats.orEmpty())
                if (extracted != null && bestFmt != null) {
                  val (parsedTitle, parsedArtist) = parseYoutubeTitleAndArtist(extracted.title, extracted.author)
                  StreamHeaderRegistry.register(bestFmt.streamUrl, bestFmt.requiredUserAgent)
                  listOf(
                    TrackMetadataClassifier.enrich(
                      Song(
                        id = "yt_$pastedVideoId",
                        title = parsedTitle.ifBlank { extracted.title },
                        artist = parsedArtist.ifBlank { extracted.author.ifBlank { "YouTube" } },
                        artworkUrl = extracted.thumbnailUrl,
                        durationSeconds = extracted.durationSeconds,
                        streamUrl = bestFmt.streamUrl,
                        source = "YouTube",
                        fullDurationSeconds = extracted.durationSeconds
                      )
                    )
                  )
                } else {
                  emptyList()
                }
              } else {
                val rawItems = YoutubeExtractor.searchSongs(query = trimmed, limit = 25)
                currentCoroutineContext().ensureActive()
                withContext(Dispatchers.Default) {
                  rawItems.mapNotNull { item ->
                    runCatching { mapYoutubeSearchItem(item = item, sourceTag = "YouTube") }.getOrNull()
                  }
                }
              }
              currentCoroutineContext().ensureActive()
              _rawSearchResults.value = mapped
              val visible = mapped
                .filter { isTrackVisible(it, hiddenSongIds.value, blockedArtists.value) }
                .map { it.copy(isFavorite = it.id in favoriteIds.value) }
              _searchUiState.value = if (visible.isEmpty()) {
                SearchUiState.Empty
              } else {
                SearchUiState.Results(visible)
              }
            }
            SearchMode.YouTubeLink -> {
              val ytErr = _youtubeError.value
              val analysis = _youtubeAnalysis.value
              if (analysis != null) {
                val track = Song(
                  id = "yt_${analysis.videoId}",
                  title = analysis.matchedTrackTitle,
                  artist = analysis.matchedArtist,
                  artworkUrl = analysis.thumbnailUrl,
                  durationSeconds = analysis.durationSeconds,
                  streamUrl = analysis.originalUrl,
                  source = "Downloaded",
                  fullDurationSeconds = analysis.durationSeconds
                )
                _searchUiState.value = SearchUiState.Results(listOf(track))
              } else if (!ytErr.isNullOrBlank()) {
                _searchUiState.value = SearchUiState.Error("Search failed. Check your connection.")
              } else {
                _searchUiState.value = SearchUiState.Empty
              }
            }
          }
        } catch (ce: CancellationException) {
          throw ce
        } catch (t: Throwable) {
          _rawSearchResults.value = emptyList()
          val message = "Search failed. Check your connection."
          _searchError.value = message
          _searchUiState.value = SearchUiState.Error(message)
          reportError("Search Failed", t, message)
        } finally {
          _isSearching.value = false
        }
      }
    }
  }

  fun search(query: String, immediate: Boolean = false) {
    _searchQuery.value = query
    searchJob?.cancel()
    if (query.isBlank()) {
      _rawSearchResults.value = emptyList()
      _searchError.value = null
      _isSearching.value = false
      _searchUiState.value = SearchUiState.Idle
      _searchDispatch.tryEmit(SearchDispatch("", _searchModeEnum.value, 0L, ++searchDispatchNonce))
      return
    }
    _searchDispatch.tryEmit(
      SearchDispatch(
        query = query,
        mode = _searchModeEnum.value,
        debounceMs = if (immediate) 0L else 420L,
        nonce = ++searchDispatchNonce
      )
    )
  }

  fun retrySearch() {
    val q = _searchQuery.value
    if (q.isBlank()) {
      _searchUiState.value = SearchUiState.Idle
      return
    }
    search(q, immediate = true)
  }

  fun clearSearch() {
    search("")
  }

  fun playSong(
    song: Song,
    newQueue: List<Song> = _rawFeatured.value.ifEmpty { listOf(song) },
    startPositionMs: Long = 0L
  ) {
    fastPreviewController.stopForMainPlayback()
    _dismissedPlayerSnapshot.value = null
    if (song.streamUrl.isBlank()) {
      runCatching {
        Toast.makeText(getApplication(), "No playable stream URL for this track.", Toast.LENGTH_SHORT).show()
      }
      return
    }

    val resolvedQueue = if (newQueue.any { it.id == song.id }) newQueue else listOf(song) + newQueue
    _queue.value = resolvedQueue
    recordSessionPlayedTrack(song)
    replenishAutoMusicQueueIfNeeded(seedSong = song)

    if (isUnresolvedYoutubeWatchUrl(song)) {
      playResolveJob?.cancel()
      _rawCurrentSong.value = song
      _resolvingSongId.value = song.id
      playResolveJob = viewModelScope.launch {
        try {
          val videoId = resolveSongYoutubeVideoId(song)
          val extracted = if (!videoId.isNullOrBlank()) getOrExtractYoutubeData(videoId) else null
          val bestFmt = pickBestPlayableFormat(extracted?.audioFormats.orEmpty())
          if (bestFmt == null) {
            _resolvingSongId.value = null
            runCatching {
              Toast.makeText(getApplication(), "Could not load YouTube audio stream. Try downloading a format.", Toast.LENGTH_SHORT).show()
            }
            return@launch
          }
          StreamHeaderRegistry.register(bestFmt.streamUrl, bestFmt.requiredUserAgent)
          val resolvedDur = extracted?.durationSeconds?.takeIf { it > 0L }
            ?: bestFmt.durationSeconds.takeIf { it > 0L }
            ?: song.durationSeconds
          val resolvedSong = song.copy(
            streamUrl = bestFmt.streamUrl,
            durationSeconds = resolvedDur,
            fullDurationSeconds = resolvedDur
          )
          val updatedQueue = _queue.value.map { if (it.id == resolvedSong.id) resolvedSong else it }
          _queue.value = updatedQueue
          _resolvingSongId.value = null
          retriedPlaybackIds.remove(resolvedSong.id)
          onTrackActivated(resolvedSong)

          val controller = mediaController
          if (controller == null) {
            pendingPlayRequest = PendingPlayRequest(resolvedSong, updatedQueue, startPositionMs)
          } else {
            startQueueOnController(controller, resolvedSong, updatedQueue, startPositionMs)
          }
        } catch (ce: CancellationException) {
          _resolvingSongId.value = null
          throw ce
        } catch (_: Throwable) {
          _resolvingSongId.value = null
          runCatching {
            Toast.makeText(getApplication(), "Unable to stream this track right now.", Toast.LENGTH_SHORT).show()
          }
        }
      }
      return
    }

    playResolveJob?.cancel()
    _resolvingSongId.value = null
    retriedPlaybackIds.remove(song.id)
    onTrackActivated(song)

    val controller = mediaController
    if (controller == null) {
      pendingPlayRequest = PendingPlayRequest(song, resolvedQueue, startPositionMs)
      return
    }

    try {
      startQueueOnController(controller, song, _queue.value.ifEmpty { resolvedQueue }, startPositionMs)
    } catch (t: Throwable) {
      reportError("Playback Error", t, "Unable to play \"${song.title}\".")
    }
  }

  private fun recordSessionPlayedTrack(song: Song) {
    sessionRecentTrackIds.remove(song.id)
    sessionRecentTrackIds.addLast(song.id)
    while (sessionRecentTrackIds.size > 30) {
      sessionRecentTrackIds.removeFirst()
    }
  }

  private fun buildAutoMusicCandidatePool(): List<Song> {
    return (
      catalogTracks.value +
      popularYoutubeSongs.value +
      smartRecommendations.value.map { it.song } +
      trendingTracks.value.map { it.song } +
      favorites.value +
      localSongs.value
    ).distinctBy { it.id }
  }

  private fun replenishAutoMusicQueueIfNeeded(seedSong: Song?) {
    if (!autoMusicEnabled.value) return
    val q = _queue.value
    val curIdx = q.indexOfFirst { it.id == seedSong?.id }.coerceAtLeast(0)
    val remainingAfterCurrent = if (q.isEmpty()) 0 else (q.size - 1 - curIdx).coerceAtLeast(0)
    if (remainingAfterCurrent >= 3) return

    val plan = AutoMusicQueueEngine.generateContinuousQueue(
      seedSong = seedSong,
      currentQueue = q,
      candidatePool = buildAutoMusicCandidatePool(),
      recentTrackIds = sessionRecentTrackIds,
      recentSongs = recentlyPlayed.value,
      favoriteIds = favoriteIds.value,
      desiredAdditions = 6
    )
    if (plan.addedTracks.isNotEmpty()) {
      _queue.value = q + plan.addedTracks
      _autoMusicStatus.value = plan.reasonSummary
    }
    if (plan.needsOnlineDiscovery) {
      fetchOnlineAutoMusicTracks(seedSong = seedSong, playFirstIfIdle = false)
    }
  }

  fun generateContinuousMusicQueue(seedSong: Song? = _rawCurrentSong.value, playImmediately: Boolean = false) {
    val activeSeed = seedSong ?: _rawCurrentSong.value ?: recentlyPlayed.value.firstOrNull()
    val currentQueue = _queue.value
    val keptPrefix = if (activeSeed != null && !playImmediately) {
      val idx = currentQueue.indexOfFirst { it.id == activeSeed.id }
      if (idx >= 0) currentQueue.take(idx + 1) else listOf(activeSeed)
    } else {
      activeSeed?.let { listOf(it) } ?: emptyList()
    }

    val plan = AutoMusicQueueEngine.generateContinuousQueue(
      seedSong = activeSeed,
      currentQueue = keptPrefix,
      candidatePool = buildAutoMusicCandidatePool(),
      recentTrackIds = sessionRecentTrackIds,
      recentSongs = recentlyPlayed.value,
      favoriteIds = favoriteIds.value,
      desiredAdditions = 10
    )

    val newQueue = (keptPrefix + plan.addedTracks).distinctBy { it.id }
    if (newQueue.isNotEmpty()) {
      _queue.value = newQueue
      _autoMusicStatus.value = plan.reasonSummary
      if (playImmediately || _rawCurrentSong.value == null) {
        val startTrack = plan.addedTracks.firstOrNull() ?: newQueue.first()
        playSong(startTrack, newQueue)
      }
    }

    if (plan.needsOnlineDiscovery || plan.addedTracks.size < 4) {
      fetchOnlineAutoMusicTracks(seedSong = activeSeed, playFirstIfIdle = _rawCurrentSong.value == null)
    } else {
      runCatching {
        Toast.makeText(getApplication(), plan.reasonSummary, Toast.LENGTH_SHORT).show()
      }
    }
  }

  private fun fetchOnlineAutoMusicTracks(seedSong: Song?, playFirstIfIdle: Boolean) {
    if (autoQueueOnlineJob?.isActive == true) return
    autoQueueOnlineJob = viewModelScope.launch {
      _isGeneratingAutoQueue.value = true
      try {
        val query = AutoMusicQueueEngine.buildOnlineDiscoveryQuery(seedSong, recentlyPlayed.value)
        val rawItems = runCatching { YoutubeExtractor.searchSongs(query = query, limit = 16) }.getOrNull().orEmpty()
        val discovered = rawItems.mapNotNull { item ->
          runCatching { mapYoutubeSearchItem(item = item, sourceTag = "YouTube") }.getOrNull()
        }
        if (discovered.isNotEmpty()) {
          val q = _queue.value
          val plan = AutoMusicQueueEngine.generateContinuousQueue(
            seedSong = seedSong,
            currentQueue = q,
            candidatePool = discovered,
            recentTrackIds = sessionRecentTrackIds,
            recentSongs = recentlyPlayed.value,
            favoriteIds = favoriteIds.value,
            desiredAdditions = 8
          )
          if (plan.addedTracks.isNotEmpty()) {
            val merged = (q + plan.addedTracks).distinctBy { it.id }
            _queue.value = merged
            _autoMusicStatus.value = "Discovered ${plan.addedTracks.size} similar tracks online · No repeats"
            if (playFirstIfIdle && _rawCurrentSong.value == null) {
              playSong(plan.addedTracks.first(), merged)
            }
          }
        }
      } finally {
        _isGeneratingAutoQueue.value = false
      }
    }
  }

  fun nextTrack(fromNaturalEnd: Boolean = false) {
    try {
      val current = _rawCurrentSong.value
      if (!fromNaturalEnd && current != null) {
        val snap = playSessionTracker.currentSessionSnapshot()
        val totalDur = _durationMs.value.coerceAtLeast(current.durationSeconds * 1000L).coerceAtLeast(1L)
        val pct = (snap?.listenedDurationMs ?: 0L).toFloat() / totalDur.toFloat()
        if (pct < 0.50f) {
          recordActiveSessionOutcome(skipped = true)
        } else if (pct >= 0.78f) {
          recordActiveSessionOutcome(skipped = false)
        }
      }

      if (autoMusicEnabled.value && current != null) {
        replenishAutoMusicQueueIfNeeded(seedSong = current)
      }

      val q = _queue.value.ifEmpty { catalogTracks.value }
      if (_shuffleEnabled.value && moodFlowEnabled.value && current != null && q.isNotEmpty()) {
        val candidatePool = if (q.size > 1) q else catalogTracks.value.ifEmpty { q }
        val pick = MoodFlowEngine.pickNextSong(
          currentSong = current,
          allSongs = candidatePool,
          playHistory = richPlayHistory.value,
          favoriteIds = favoriteIds.value,
          recentPlayedSongs = recentlyPlayed.value
        )
        if (pick != null) {
          _moodFlowCurrentPick.value = pick
          val nextQueue = if (q.any { it.id == pick.song.id }) q else q + pick.song
          playSong(pick.song, nextQueue)
          return
        }
      }

      val curIdx = q.indexOfFirst { it.id == current?.id }.coerceAtLeast(0)
      val nextQueueSong = if (_shuffleEnabled.value && q.size > 1) {
        val nonRecentIndices = q.indices.filter { idx -> idx != curIdx && q[idx].id !in sessionRecentTrackIds }
        val pickIdx = (nonRecentIndices.ifEmpty { q.indices.filter { it != curIdx } }).random()
        q[pickIdx]
      } else {
        q.getOrNull(curIdx + 1)
      }

      if (nextQueueSong != null) {
        if (isUnresolvedYoutubeWatchUrl(nextQueueSong)) {
          playSong(nextQueueSong, q)
          return
        }
        val controller = mediaController
        if (controller != null && controller.hasNextMediaItem() && !_shuffleEnabled.value) {
          recordSessionPlayedTrack(nextQueueSong)
          controller.seekToNextMediaItem()
          if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
          }
          controller.play()
          replenishAutoMusicQueueIfNeeded(seedSong = nextQueueSong)
          return
        }
        playSong(nextQueueSong, q)
        return
      }

      // Queue reached the end: Auto Music discovers & plays a fresh similar non-repeating song
      if (autoMusicEnabled.value) {
        val autoPick = AutoMusicQueueEngine.pickNextTrack(
          currentSong = current,
          currentQueue = q,
          candidatePool = buildAutoMusicCandidatePool(),
          recentTrackIds = sessionRecentTrackIds,
          recentSongs = recentlyPlayed.value,
          favoriteIds = favoriteIds.value
        )
        if (autoPick != null) {
          val extended = q + autoPick
          _autoMusicStatus.value = "Auto-playing similar track: ${autoPick.title}"
          playSong(autoPick, extended)
          return
        }
        fetchOnlineAutoMusicTracks(seedSong = current, playFirstIfIdle = false)
      }

      if (q.isEmpty()) return
      val nextIdx = if (_shuffleEnabled.value && q.size > 1) {
        q.indices.filter { it != curIdx }.random()
      } else {
        (curIdx + 1) % q.size
      }
      playSong(q[nextIdx], q)
    } catch (t: Throwable) {
      reportError("Next Track Error", t)
    }
  }

  fun previousTrack() {
    try {
      val controller = mediaController
      if (controller != null && controller.currentPosition > 3000L) {
        controller.seekTo(0L)
        _currentPosition.value = 0L
        return
      }
      if (controller != null && controller.hasPreviousMediaItem()) {
        controller.seekToPreviousMediaItem()
        if (controller.playbackState == Player.STATE_IDLE) {
          controller.prepare()
        }
        controller.play()
        return
      }
      val q = _queue.value
      if (q.isEmpty()) return
      val current = _rawCurrentSong.value
      val curIdx = q.indexOfFirst { it.id == current?.id }.coerceAtLeast(0)
      val prevIdx = (curIdx - 1 + q.size) % q.size
      playSong(q[prevIdx], q)
    } catch (t: Throwable) {
      reportError("Previous Track Error", t)
    }
  }

  fun toggleShuffle() {
    val next = !_shuffleEnabled.value
    _shuffleEnabled.value = next
    runCatching { mediaController?.shuffleModeEnabled = next && !moodFlowEnabled.value }
  }

  fun toggleMoodFlow() {
    val next = !moodFlowEnabled.value
    safeLaunch(notifyUser = false) {
      prefsManager.setMoodFlowEnabled(next)
    }
    if (next) {
      _shuffleEnabled.value = true
      runCatching { mediaController?.shuffleModeEnabled = false }
      val cur = _rawCurrentSong.value
      val pool = _queue.value.ifEmpty { catalogTracks.value }
      if (cur != null && pool.size > 1) {
        runCatching {
          val pick = MoodFlowEngine.pickNextSong(
            currentSong = cur,
            allSongs = pool,
            playHistory = richPlayHistory.value,
            favoriteIds = favoriteIds.value,
            recentPlayedSongs = recentlyPlayed.value
          )
          if (pick != null) {
            _moodFlowCurrentPick.value = pick
          }
        }
      }
    } else {
      runCatching { mediaController?.shuffleModeEnabled = _shuffleEnabled.value }
    }
  }

  fun toggleRepeat() {
    val next = !_repeatEnabled.value
    _repeatEnabled.value = next
    runCatching { mediaController?.repeatMode = if (next) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_ALL }
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    _playbackSpeed.value = clamped
    val updated = AudioEqualizerController.setFxSpeed(clamped)
    runCatching { mediaController?.playbackParameters = PlaybackParameters(updated.fxSpeed, updated.pitchMultiplier) }
    persistAudioFxState(updated)
  }

  fun cyclePlaybackSpeed() {
    val nextSpeed = when {
      _playbackSpeed.value < 0.85f -> 0.9f
      _playbackSpeed.value < 0.95f -> 1.0f
      _playbackSpeed.value < 1.1f -> 1.15f
      _playbackSpeed.value < 1.2f -> 1.25f
      _playbackSpeed.value < 1.4f -> 1.5f
      else -> 0.75f
    }
    setPlaybackSpeed(nextSpeed)
  }

  fun cycleSleepTimer() {
    val nextMin = when {
      _sleepEndOfTrack.value -> 0
      _sleepMinutes.value == 0 -> 15
      _sleepMinutes.value == 15 -> 30
      _sleepMinutes.value == 30 -> 45
      _sleepMinutes.value == 45 -> 60
      else -> 0
    }
    setSleepTimerMinutes(nextMin)
  }

  fun setSleepTimerMinutes(minutes: Int) {
    sleepTimerJob?.cancel()
    _sleepEndOfTrack.value = false
    if (minutes <= 0) {
      _sleepMinutes.value = 0
      _sleepRemainingSeconds.value = 0L
      runCatching { mediaController?.volume = 1f }
      return
    }
    _sleepMinutes.value = minutes
    val totalSeconds = minutes * 60L
    _sleepRemainingSeconds.value = totalSeconds
    runCatching { mediaController?.volume = 1f }
    sleepTimerJob = safeLaunch(notifyUser = false) {
      var remaining = totalSeconds
      while (remaining > 0L) {
        delay(1_000L)
        remaining -= 1L
        _sleepRemainingSeconds.value = remaining
        val fadeWindowSec = if (sleepTimerFadeOut.value) 15L else 0L
        if (fadeWindowSec > 0L && remaining in 1L..fadeWindowSec) {
          val linear = remaining.toFloat() / fadeWindowSec.toFloat()
          val easeOutVol = (linear * linear).coerceIn(0.04f, 1f)
          runCatching { mediaController?.volume = easeOutVol }
        }
      }
      runCatching {
        mediaController?.let { controller ->
          controller.pause()
          controller.volume = 1f
        }
      }
      _sleepMinutes.value = 0
      _sleepRemainingSeconds.value = 0L
    }
  }

  fun setSleepTimerFadeOut(enabled: Boolean) {
    safeLaunch(notifyUser = false) { prefsManager.setSleepTimerFadeOut(enabled) }
  }

  fun setSleepEndOfTrack() {
    sleepTimerJob?.cancel()
    _sleepMinutes.value = 0
    _sleepRemainingSeconds.value = 0L
    _sleepEndOfTrack.value = true
    runCatching { mediaController?.volume = 1f }
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    _sleepMinutes.value = 0
    _sleepRemainingSeconds.value = 0L
    _sleepEndOfTrack.value = false
    runCatching { mediaController?.volume = 1f }
  }

  fun playNext(song: Song) {
    try {
      if (song.streamUrl.isBlank()) {
        runCatching { Toast.makeText(getApplication(), "No playable stream URL for this track.", Toast.LENGTH_SHORT).show() }
        return
      }
      val active = _rawCurrentSong.value
      val currentQueue = _queue.value
      if (active == null || currentQueue.isEmpty()) {
        playSong(song, listOf(song))
        return
      }
      if (active.id == song.id) {
        val appCtx = localizedAppContext()
        runCatching { Toast.makeText(appCtx, appCtx.getString(R.string.queue_added_next_toast, song.title), Toast.LENGTH_SHORT).show() }
        return
      }
      val cleaned = currentQueue.filterNot { it.id == song.id }
      val activeIdx = cleaned.indexOfFirst { it.id == active.id }.coerceAtLeast(0)
      val insertIdx = (activeIdx + 1).coerceAtMost(cleaned.size)
      val updated = cleaned.toMutableList().apply { add(insertIdx, song) }
      _queue.value = updated

      if (!isUnresolvedYoutubeWatchUrl(song)) {
        runCatching {
          mediaController?.let { controller ->
            for (i in controller.mediaItemCount - 1 downTo 0) {
              if (controller.getMediaItemAt(i).mediaId == song.id && i != controller.currentMediaItemIndex) {
                controller.removeMediaItem(i)
              }
            }
            val targetControllerIdx = (controller.currentMediaItemIndex + 1).coerceIn(0, controller.mediaItemCount)
            controller.addMediaItem(targetControllerIdx, buildMediaItem(song))
          }
        }
      }
      val appCtx = localizedAppContext()
      runCatching { Toast.makeText(appCtx, appCtx.getString(R.string.queue_added_next_toast, song.title), Toast.LENGTH_SHORT).show() }
    } catch (t: Throwable) {
      reportError("Queue Error", t)
    }
  }

  fun addToQueue(song: Song) {
    try {
      if (song.streamUrl.isBlank()) {
        runCatching { Toast.makeText(getApplication(), "No playable stream URL for this track.", Toast.LENGTH_SHORT).show() }
        return
      }
      val active = _rawCurrentSong.value
      val currentQueue = _queue.value
      if (active == null || currentQueue.isEmpty()) {
        playSong(song, listOf(song))
        return
      }
      val cleaned = if (active.id == song.id) currentQueue else currentQueue.filterNot { it.id == song.id }
      val updated = if (active.id == song.id) cleaned else cleaned + song
      _queue.value = updated

      if (active.id != song.id && !isUnresolvedYoutubeWatchUrl(song)) {
        runCatching {
          mediaController?.let { controller ->
            for (i in controller.mediaItemCount - 1 downTo 0) {
              if (controller.getMediaItemAt(i).mediaId == song.id && i != controller.currentMediaItemIndex) {
                controller.removeMediaItem(i)
              }
            }
            controller.addMediaItem(buildMediaItem(song))
          }
        }
      }
      val appCtx = localizedAppContext()
      runCatching { Toast.makeText(appCtx, appCtx.getString(R.string.queue_added_end_toast, song.title), Toast.LENGTH_SHORT).show() }
    } catch (t: Throwable) {
      reportError("Queue Error", t)
    }
  }

  fun jumpToQueueIndex(index: Int) {
    try {
      val currentQueue = _queue.value
      val target = currentQueue.getOrNull(index) ?: return
      val controller = mediaController
      if (controller != null && !isUnresolvedYoutubeWatchUrl(target)) {
        var controllerIdx = -1
        for (i in 0 until controller.mediaItemCount) {
          if (controller.getMediaItemAt(i).mediaId == target.id) {
            controllerIdx = i
            break
          }
        }
        if (controllerIdx >= 0) {
          controller.volume = 1f
          controller.seekTo(controllerIdx, 0L)
          if (controller.playbackState == Player.STATE_IDLE) {
            controller.prepare()
          }
          controller.play()
          return
        }
      }
      playSong(target, currentQueue)
    } catch (t: Throwable) {
      reportError("Queue Playback Error", t)
    }
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    runCatching {
      val currentQueue = _queue.value.toMutableList()
      if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
      val fromSong = currentQueue[fromIndex]
      val toSong = currentQueue[toIndex]
      val item = currentQueue.removeAt(fromIndex)
      currentQueue.add(toIndex, item)
      _queue.value = currentQueue

      mediaController?.let { controller ->
        if (controller.mediaItemCount > fromIndex &&
          controller.mediaItemCount > toIndex &&
          controller.getMediaItemAt(fromIndex).mediaId == fromSong.id &&
          controller.getMediaItemAt(toIndex).mediaId == toSong.id
        ) {
          controller.moveMediaItem(fromIndex, toIndex)
        } else {
          var cFrom = -1
          var cTo = -1
          for (i in 0 until controller.mediaItemCount) {
            val mid = controller.getMediaItemAt(i).mediaId
            if (mid == fromSong.id && cFrom < 0) cFrom = i
            if (mid == toSong.id && cTo < 0) cTo = i
          }
          if (cFrom >= 0 && cTo >= 0 && cFrom != cTo) {
            controller.moveMediaItem(cFrom, cTo)
          }
        }
      }
    }.onFailure { reportError("Reorder Queue Failed", it) }
  }

  fun removeQueueItem(index: Int) {
    runCatching {
      val currentQueue = _queue.value
      val target = currentQueue.getOrNull(index) ?: return
      if (target.id == _rawCurrentSong.value?.id) return
      val updated = currentQueue.toMutableList().apply { removeAt(index) }
      _queue.value = updated
      mediaController?.let { controller ->
        for (i in controller.mediaItemCount - 1 downTo 0) {
          if (controller.getMediaItemAt(i).mediaId == target.id) {
            controller.removeMediaItem(i)
          }
        }
      }
    }.onFailure { reportError("Remove Queue Item Failed", it) }
  }

  fun clearUpcomingQueue() {
    runCatching {
      val currentQueue = _queue.value
      val active = _rawCurrentSong.value ?: return
      val activeIdx = currentQueue.indexOfFirst { it.id == active.id }.coerceAtLeast(0)
      val updated = currentQueue.take(activeIdx + 1)
      _queue.value = updated
      mediaController?.let { controller ->
        val currentControllerIdx = controller.currentMediaItemIndex
        for (i in controller.mediaItemCount - 1 downTo (currentControllerIdx + 1).coerceAtLeast(0)) {
          controller.removeMediaItem(i)
        }
      }
    }.onFailure { reportError("Clear Queue Failed", it) }
  }

  fun togglePlayPause() {
    try {
      val controller = mediaController ?: return
      if (controller.isPlaying) {
        controller.pause()
      } else {
        fastPreviewController.stopForMainPlayback()
        if (_sleepRemainingSeconds.value == 0L || _sleepRemainingSeconds.value > 8L) {
          controller.volume = 1f
        }
        if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
          controller.prepare()
        } else if (controller.playbackState == Player.STATE_ENDED) {
          controller.seekTo(0L)
        }
        controller.play()
      }
    } catch (t: Throwable) {
      reportError("Playback Control Error", t)
    }
  }

  fun setMiniPlayerFreeScrollEnabled(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setMiniPlayerFreeScrollEnabled(enabled)
    }
  }

  fun dismissMiniPlayer() {
    val active = currentSong.value ?: _rawCurrentSong.value ?: return
    val activeQueue = _queue.value.ifEmpty { listOf(active) }
    val posMs = (mediaController?.currentPosition ?: _currentPosition.value).coerceAtLeast(0L)
    _dismissedPlayerSnapshot.value = DismissedPlayerSnapshot(
      song = active,
      queue = activeQueue,
      positionMs = posMs
    )
    playResolveJob?.cancel()
    _resolvingSongId.value = null
    flushActivePlaySessionDuration()
    runCatching {
      mediaController?.pause()
      mediaController?.stop()
      mediaController?.clearMediaItems()
    }
    _rawCurrentSong.value = null
    _isPlaying.value = false
    _currentPosition.value = 0L
    _durationMs.value = 0L
  }

  fun restoreDismissedMiniPlayer() {
    val snapshot = _dismissedPlayerSnapshot.value ?: return
    _dismissedPlayerSnapshot.value = null
    playSong(
      song = snapshot.song,
      newQueue = snapshot.queue,
      startPositionMs = snapshot.positionMs
    )
  }

  fun clearDismissedPlayerBanner() {
    _dismissedPlayerSnapshot.value = null
  }

  fun onAlbumTrackClick(track: Song, tracks: List<Song>) {
    if (_rawCurrentSong.value?.id == track.id) {
      togglePlayPause()
    } else {
      playSong(track, tracks)
    }
  }

  fun playAlbumFromStart(tracks: List<Song>) {
    val first = tracks.firstOrNull() ?: return
    _shuffleEnabled.value = false
    mediaController?.shuffleModeEnabled = false
    playSong(first, tracks)
  }

  fun shuffleAlbum(tracks: List<Song>) {
    if (tracks.isEmpty()) return
    _shuffleEnabled.value = true
    mediaController?.shuffleModeEnabled = !moodFlowEnabled.value
    val activeSong = _rawCurrentSong.value
    val starter = if (moodFlowEnabled.value && activeSong != null && tracks.size > 1) {
      val pick = MoodFlowEngine.pickNextSong(
        currentSong = activeSong,
        allSongs = tracks,
        playHistory = richPlayHistory.value,
        favoriteIds = favoriteIds.value,
        recentPlayedSongs = recentlyPlayed.value
      )
      if (pick != null) {
        _moodFlowCurrentPick.value = pick
        pick.song
      } else {
        tracks.random()
      }
    } else {
      tracks.random()
    }
    playSong(starter, tracks)
  }

  fun openAlbum(albumId: String? = null) {
    remoteAlbumJob?.cancel()
    _isShowingRemoteAlbum.value = false
    _remoteAlbumInfo.value = null
    _selectedAlbumId.value = albumId
  }

  fun openFeaturedAlbum(item: FeaturedAlbumItem) {
    if (item.localAlbumId != null) {
      openAlbum(item.localAlbumId)
      return
    }
    remoteAlbumJob?.cancel()
    _isShowingRemoteAlbum.value = true
    _remoteAlbumInfo.value = AlbumInfo(
      albumId = item.id,
      title = item.title,
      artist = item.artist,
      year = item.year,
      coverUrl = item.artworkUrl.ifBlank { null },
      automaticCoverUrl = item.artworkUrl.ifBlank { null },
      tracks = emptyList()
    )
    remoteAlbumJob = viewModelScope.launch {
      try {
        val tracks = withContext(Dispatchers.IO) {
          val byLookup = if (item.collectionId.isNotBlank()) {
            runCatching {
              NetworkClient.itunesApi.lookupAlbumTracks(collectionId = item.collectionId, limit = 25)
            }.getOrNull()?.results.orEmpty()
          } else emptyList()
          val mapped = mapItunesTracks(byLookup, sourceTag = "iTunes 30s", albumOverride = item.title)
          if (mapped.isNotEmpty()) {
            mapped
          } else {
            val bySearch = runCatching {
              NetworkClient.itunesApi.searchTracks(term = "${item.artist} ${item.title}", limit = 15)
            }.getOrNull()?.results.orEmpty()
            mapItunesTracks(bySearch, sourceTag = "iTunes 30s", albumOverride = item.title)
          }
        }
        _remoteAlbumInfo.value = _remoteAlbumInfo.value?.copy(tracks = tracks)
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
      }
    }
  }

  fun createAlbum(title: String, artist: String = "", year: String = ""): String? {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return null
    val cleanArtist = artist.trim().ifBlank { "Unknown Artist" }
    val cleanYear = year.trim()
    val albumId = computeAlbumId(cleanTitle, cleanArtist)
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.unmarkAlbumDeleted(albumId)
        dao.upsertCustomAlbum(
          CustomAlbumEntity(
            albumId = albumId,
            title = cleanTitle,
            artist = cleanArtist,
            year = cleanYear
          )
        )
      }
      _selectedAlbumId.value = albumId
      Toast.makeText(appContext, "Created album \"$cleanTitle\"", Toast.LENGTH_SHORT).show()
    }
    return albumId
  }

  fun createAlbumWithSong(title: String, artist: String = "", year: String = "", song: Song): String? {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank()) return null
    val cleanArtist = artist.trim().ifBlank { song.artist.ifBlank { "Unknown Artist" } }
    val cleanYear = year.trim()
    val albumId = computeAlbumId(cleanTitle, cleanArtist)
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.unmarkAlbumDeleted(albumId)
        dao.upsertCustomAlbum(
          CustomAlbumEntity(
            albumId = albumId,
            title = cleanTitle,
            artist = cleanArtist,
            year = cleanYear
          )
        )
        dao.insertAlbumTracks(
          listOf(
            AlbumTrackEntity(
              albumId = albumId,
              songId = song.id,
              title = song.title,
              artist = song.artist.ifBlank { cleanArtist },
              artworkUrl = song.artworkUrl,
              durationSeconds = song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
              streamUrl = song.streamUrl,
              source = song.source,
              genre = song.genre,
              bpm = song.bpm,
              mood = song.mood,
              albumName = cleanTitle,
              trackNumber = song.trackNumber,
              year = cleanYear.ifBlank { song.year }
            )
          )
        )
      }
      Toast.makeText(appContext, "Added \"${song.title}\" to \"$cleanTitle\"", Toast.LENGTH_SHORT).show()
    }
    return albumId
  }

  fun addSongToAlbum(albumId: String, song: Song) {
    addSongsToAlbum(albumId, listOf(song))
  }

  fun addSongsToAlbum(albumId: String, songs: List<Song>) {
    if (songs.isEmpty()) return
    val appContext = getApplication<Application>()
    val albumTitle = libraryAlbums.value.firstOrNull { it.albumId == albumId }?.title
      ?: songs.firstOrNull()?.album?.ifBlank { "Album" }
      ?: "Album"
    val albumArtist = libraryAlbums.value.firstOrNull { it.albumId == albumId }?.artist
      ?: songs.firstOrNull()?.artist?.ifBlank { "Unknown Artist" }
      ?: "Unknown Artist"
    val albumYear = libraryAlbums.value.firstOrNull { it.albumId == albumId }?.year.orEmpty()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.unmarkAlbumDeleted(albumId)
        if (dao.getCustomAlbum(albumId) == null) {
          dao.upsertCustomAlbum(
            CustomAlbumEntity(
              albumId = albumId,
              title = albumTitle,
              artist = albumArtist,
              year = albumYear
            )
          )
        }
        val baseTime = System.currentTimeMillis()
        val entries = songs.mapIndexed { idx, song ->
          AlbumTrackEntity(
            albumId = albumId,
            songId = song.id,
            title = song.title,
            artist = song.artist.ifBlank { "Unknown Artist" },
            artworkUrl = song.artworkUrl,
            durationSeconds = song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
            streamUrl = song.streamUrl,
            source = song.source,
            genre = song.genre,
            bpm = song.bpm,
            mood = song.mood,
            albumName = albumTitle,
            trackNumber = song.trackNumber,
            year = song.year,
            addedAt = baseTime + idx
          )
        }
        dao.insertAlbumTracks(entries)
      }
      val msg = if (songs.size == 1) {
        "Added \"${songs.first().title}\" to \"$albumTitle\""
      } else {
        "Added ${songs.size} songs to \"$albumTitle\""
      }
      Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
    }
  }

  fun importM3uPlaylistFromUri(uri: Uri) {
    val localized = localizedAppContext()
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      try {
        val (displayName, rawContent) = withContext(Dispatchers.IO) {
          var resolvedName = ""
          appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) {
                resolvedName = cursor.getString(idx).orEmpty()
              }
            }
          }
          val text = appContext.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
          }.orEmpty()
          resolvedName to text
        }

        if (rawContent.isBlank()) {
          Toast.makeText(localized, localized.getString(R.string.m3u_import_empty_toast), Toast.LENGTH_SHORT).show()
          return@launch
        }

        val fallbackTitle = displayName
          .substringBeforeLast('.')
          .trim()
          .ifBlank { "Imported Playlist" }
        val parsed = withContext(Dispatchers.Default) {
          M3uPlaylistCodec.parseM3u(rawContent, fallbackPlaylistName = fallbackTitle)
        }
        val pool = (localSongs.value + favorites.value + recentlyPlayed.value + featuredTracks.value)
          .distinctBy { it.id }
        val resolution = withContext(Dispatchers.Default) {
          M3uPlaylistCodec.matchTracksToLibrary(parsed, pool)
        }

        if (resolution.resolvedSongs.isEmpty()) {
          Toast.makeText(localized, localized.getString(R.string.m3u_import_empty_toast), Toast.LENGTH_SHORT).show()
          return@launch
        }

        val albumArtist = "M3U Playlist"
        val albumTitle = resolution.playlistTitle.trim().ifBlank { "Imported Playlist" }
        val albumId = computeAlbumId(albumTitle, albumArtist)

        withContext(Dispatchers.IO) {
          dao.unmarkAlbumDeleted(albumId)
          if (dao.getCustomAlbum(albumId) == null) {
            dao.upsertCustomAlbum(
              CustomAlbumEntity(
                albumId = albumId,
                title = albumTitle,
                artist = albumArtist,
                year = ""
              )
            )
          }
          val baseTime = System.currentTimeMillis()
          val entries = resolution.resolvedSongs.mapIndexed { idx, song ->
            AlbumTrackEntity(
              albumId = albumId,
              songId = song.id,
              title = song.title,
              artist = song.artist.ifBlank { "Unknown Artist" },
              artworkUrl = song.artworkUrl,
              durationSeconds = song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
              streamUrl = song.streamUrl,
              source = song.source,
              genre = song.genre,
              bpm = song.bpm,
              mood = song.mood,
              albumName = albumTitle,
              trackNumber = idx + 1,
              year = song.year,
              addedAt = baseTime + idx
            )
          }
          dao.insertAlbumTracks(entries)
        }

        _selectedAlbumId.value = albumId
        val msg = if (resolution.unmatchedCount > 0) {
          localized.getString(
            R.string.m3u_import_partial_toast,
            resolution.resolvedSongs.size,
            albumTitle,
            resolution.unmatchedCount
          )
        } else {
          localized.getString(
            R.string.m3u_import_success_toast,
            resolution.resolvedSongs.size,
            albumTitle
          )
        }
        Toast.makeText(localized, msg, Toast.LENGTH_LONG).show()
      } catch (_: Throwable) {
        Toast.makeText(localized, localized.getString(R.string.m3u_import_error_toast), Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun exportSongsToM3uUri(uri: Uri, playlistTitle: String, songs: List<Song>) {
    val localized = localizedAppContext()
    val appContext = getApplication<Application>()
    if (songs.isEmpty()) {
      Toast.makeText(localized, localized.getString(R.string.m3u_export_empty_toast), Toast.LENGTH_SHORT).show()
      return
    }
    viewModelScope.launch {
      try {
        val cleanTitle = playlistTitle.trim().ifBlank { "AURIX Playlist" }
        val payload = withContext(Dispatchers.Default) {
          M3uPlaylistCodec.serializeToM3u8(cleanTitle, songs)
        }
        val wrote = withContext(Dispatchers.IO) {
          appContext.contentResolver.openOutputStream(uri, "wt")?.use { stream ->
            stream.write(payload.toByteArray(Charsets.UTF_8))
            stream.flush()
            true
          } ?: false
        }
        if (wrote) {
          val fileName = M3uPlaylistCodec.suggestedM3uFileName(cleanTitle)
          Toast.makeText(
            localized,
            localized.getString(R.string.m3u_export_success_toast, songs.size, fileName),
            Toast.LENGTH_LONG
          ).show()
        } else {
          Toast.makeText(localized, localized.getString(R.string.m3u_export_error_toast), Toast.LENGTH_SHORT).show()
        }
      } catch (_: Throwable) {
        Toast.makeText(localized, localized.getString(R.string.m3u_export_error_toast), Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun removeSongFromAlbum(album: AlbumInfo, song: Song) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.deleteAlbumTrack(album.albumId, song.id)
        val local = dao.getLocalSongById(song.id)
        if (local != null) {
          val localAlbumId = computeAlbumId(
            albumName = local.album.ifBlank { "Unknown Album" },
            artistName = local.artist.ifBlank { "Unknown Artist" }
          )
          if (localAlbumId == album.albumId) {
            dao.updateLocalSongMetadata(
              songId = local.id,
              title = local.title,
              artist = local.artist,
              album = "",
              trackNumber = local.trackNumber,
              year = local.year,
              artworkUrl = local.artworkUrl,
              durationSeconds = local.durationSeconds
            )
          }
        }
      }
      Toast.makeText(appContext, "Removed \"${song.title}\" from \"${album.title}\"", Toast.LENGTH_SHORT).show()
    }
  }

  fun deleteAlbum(album: AlbumInfo, alsoDeleteLocalSongs: Boolean = false) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        val prevCover = dao.getAlbumCover(album.albumId)
        AlbumCoverStorage.deleteManagedAlbumCover(appContext, prevCover?.coverPath)
        dao.deleteAlbumCover(album.albumId)
        dao.deleteTracksForAlbum(album.albumId)
        dao.deleteCustomAlbum(album.albumId)
        dao.markAlbumDeleted(DeletedAlbumEntity(albumId = album.albumId))

        if (alsoDeleteLocalSongs) {
          album.tracks.forEach { song ->
            val local = dao.getLocalSongById(song.id)
            if (local != null) {
              SongDownloader.deleteAppManagedFileIfOwned(appContext, song.streamUrl)
              SongDownloader.deleteAppManagedFileIfOwned(appContext, song.artworkUrl)
              dao.deleteLocalSong(song.id)
              dao.deleteAlbumTracksForSong(song.id)
              dao.deleteHistoryBySongId(song.id)
              dao.deletePlayLogsBySongId(song.id)
              dao.deleteFavorite(song.id)
              dao.deleteLyricOffset(song.id)
            }
          }
        }
      }
      AlbumBannerCache.clear()
      if (_selectedAlbumId.value == album.albumId) {
        _selectedAlbumId.value = null
      }
      Toast.makeText(appContext, "Deleted \"${album.title}\"", Toast.LENGTH_SHORT).show()
    }
  }

  fun saveAlbumCoverPhoto(
    albumId: String,
    imageSource: String,
    offsetXFraction: Float = 0f,
    offsetYFraction: Float = 0f,
    zoom: Float = 1f
  ) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val prev = dao.getAlbumCover(albumId)
      val result = AlbumCoverStorage.renderAndSavePhotoCover(
        context = appContext,
        albumId = albumId,
        imageSource = imageSource,
        offsetXFraction = offsetXFraction,
        offsetYFraction = offsetYFraction,
        zoom = zoom
      )
      result.onSuccess { savedPath ->
        AlbumCoverStorage.deleteManagedAlbumCover(appContext, prev?.coverPath)
        AlbumBannerCache.clear()
        dao.upsertAlbumCover(
          AlbumCoverEntity(
            albumId = albumId,
            coverPath = savedPath,
            mode = CustomCoverMode.PHOTO.id,
            sourceUris = imageSource
          )
        )
        Toast.makeText(appContext, "Album cover saved", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(appContext, "Unable to save album cover", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun saveAlbumCoverMix(albumId: String, imageSources: List<String>) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val prev = dao.getAlbumCover(albumId)
      val clean = imageSources.filter { it.isNotBlank() }.take(4)
      val result = AlbumCoverStorage.renderAndSaveMixCover(
        context = appContext,
        albumId = albumId,
        imageSources = clean
      )
      result.onSuccess { savedPath ->
        AlbumCoverStorage.deleteManagedAlbumCover(appContext, prev?.coverPath)
        AlbumBannerCache.clear()
        dao.upsertAlbumCover(
          AlbumCoverEntity(
            albumId = albumId,
            coverPath = savedPath,
            mode = CustomCoverMode.MIX.id,
            sourceUris = clean.joinToString("\n")
          )
        )
        Toast.makeText(appContext, "Mix cover saved", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(appContext, "Unable to save mix cover", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun saveAlbumCoverAppIcon(albumId: String) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val prev = dao.getAlbumCover(albumId)
      val result = AlbumCoverStorage.renderAndSaveAppIconCover(
        context = appContext,
        albumId = albumId
      )
      result.onSuccess { savedPath ->
        AlbumCoverStorage.deleteManagedAlbumCover(appContext, prev?.coverPath)
        AlbumBannerCache.clear()
        dao.upsertAlbumCover(
          AlbumCoverEntity(
            albumId = albumId,
            coverPath = savedPath,
            mode = CustomCoverMode.APP_ICON.id,
            sourceUris = ""
          )
        )
        Toast.makeText(appContext, "App icon cover saved", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(appContext, "Unable to save app icon cover", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun saveAlbumCoverStudio(
    albumId: String,
    title: String,
    subtitle: String,
    paletteId: String,
    layoutId: String,
    backdropSource: String?,
    blurAmount: Float
  ) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val prev = dao.getAlbumCover(albumId)
      val result = AlbumCoverStorage.renderAndSaveStudioCover(
        context = appContext,
        albumId = albumId,
        title = title,
        subtitle = subtitle,
        paletteId = paletteId,
        layoutId = layoutId,
        backdropSource = backdropSource,
        blurAmount = blurAmount
      )
      result.onSuccess { savedPath ->
        AlbumCoverStorage.deleteManagedAlbumCover(appContext, prev?.coverPath)
        AlbumBannerCache.clear()
        dao.upsertAlbumCover(
          AlbumCoverEntity(
            albumId = albumId,
            coverPath = savedPath,
            mode = CustomCoverMode.STUDIO.id,
            sourceUris = listOfNotNull(paletteId, layoutId, backdropSource).joinToString("\n")
          )
        )
        Toast.makeText(
          appContext,
          appContext.getString(R.string.edit_cover_studio_saved),
          Toast.LENGTH_SHORT
        ).show()
      }.onFailure {
        Toast.makeText(appContext, "Unable to save studio cover", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun resetAlbumCover(albumId: String) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val prev = dao.getAlbumCover(albumId)
      AlbumCoverStorage.deleteManagedAlbumCover(appContext, prev?.coverPath)
      dao.deleteAlbumCover(albumId)
      AlbumBannerCache.clear()
      Toast.makeText(appContext, "Album cover reset", Toast.LENGTH_SHORT).show()
    }
  }

  fun toggleAlbumInLibrary(tracks: List<Song>, albumTitle: String = "Album") {
    if (tracks.isEmpty()) return
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val currentFavs = favoriteIds.value
      val allAdded = tracks.all { it.id in currentFavs }
      if (allAdded) {
        tracks.forEach { dao.deleteFavorite(it.id) }
        Toast.makeText(appContext, "Removed \"$albumTitle\" from library", Toast.LENGTH_SHORT).show()
      } else {
        tracks.forEach { song ->
          dao.insertFavorite(
            FavoriteSongEntity(
              id = song.id,
              title = song.title,
              artist = song.artist,
              artworkUrl = song.artworkUrl,
              durationSeconds = song.durationSeconds,
              streamUrl = song.streamUrl,
              source = song.source
            )
          )
        }
        Toast.makeText(appContext, "Added \"$albumTitle\" to library", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun downloadAlbum(context: Context, tracks: List<Song>) {
    val pending = tracks.filter {
      it.streamUrl.isNotBlank() &&
        it.id !in downloadedSongIds.value &&
        !songDownloadProgress.value.containsKey(it.id)
    }
    if (pending.isEmpty()) {
      val msg = if (tracks.any { it.streamUrl.isNotBlank() }) {
        "Album tracks are already saved"
      } else {
        "No downloadable audio stream available yet"
      }
      Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
      return
    }
    pending.forEach { song -> downloadSong(context, song) }
  }

  fun setMostPlayedFilter(filter: MostPlayedFilter) {
    _mostPlayedFilter.value = filter
  }

  fun refreshDiscoverWeekly() {
    viewModelScope.launch {
      analyticsRepository.ensureDiscoverWeekly(
        playLogs = qualifiedPlayLogs.value,
        catalog = catalogTracks.value,
        existingSnapshot = rawDiscoverWeekly.value,
        forceRefresh = true
      )
    }
  }

  fun getSimilarSongs(song: Song): List<SimilarTrack> {
    return RecommendationEngine.similarSongs(
      target = song,
      catalog = catalogTracks.value,
      limit = 6
    )
  }

  fun playPlaylist(tracks: List<Song>, startIndex: Int = 0) {
    val target = tracks.getOrNull(startIndex) ?: tracks.firstOrNull() ?: return
    playSong(target, tracks)
  }

  fun refreshPersonalMixes() {
    _mixRefreshSalt.value++
    val appContext = getApplication<Application>()
    Toast.makeText(appContext, appContext.getString(R.string.mix_refreshed_toast), Toast.LENGTH_SHORT).show()
  }

  fun saveMixAsPlaylist(title: String, tracks: List<Song>) {
    val cleanTitle = title.trim()
    if (cleanTitle.isBlank() || tracks.isEmpty()) return
    val appContext = getApplication<Application>()
    val albumId = computeAlbumId(cleanTitle, "AURIX Mix")
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.unmarkAlbumDeleted(albumId)
        dao.upsertCustomAlbum(
          CustomAlbumEntity(
            albumId = albumId,
            title = cleanTitle,
            artist = tracks.map { it.artist }.filter { it.isNotBlank() }.distinct().take(2)
              .joinToString(", ").ifBlank { "AURIX Mix" },
            year = ""
          )
        )
        val baseTime = System.currentTimeMillis()
        val entries = tracks.mapIndexed { idx, song ->
          AlbumTrackEntity(
            albumId = albumId,
            songId = song.id,
            title = song.title,
            artist = song.artist.ifBlank { "Unknown Artist" },
            artworkUrl = song.artworkUrl,
            durationSeconds = song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds,
            streamUrl = song.streamUrl,
            source = song.source,
            genre = song.genre,
            bpm = song.bpm,
            mood = song.mood,
            albumName = cleanTitle,
            trackNumber = idx + 1,
            year = song.year,
            addedAt = baseTime + idx
          )
        }
        dao.insertAlbumTracks(entries)
      }
      Toast.makeText(
        appContext,
        appContext.getString(R.string.mix_saved_toast, cleanTitle),
        Toast.LENGTH_SHORT
      ).show()
    }
  }

  fun shareMix(context: Context, title: String, subtitle: String, tracks: List<Song>) {
    if (tracks.isEmpty()) return
    val preview = tracks.take(8).mapIndexed { idx, s ->
      "${idx + 1}. ${s.title} — ${s.artist}"
    }.joinToString("\n")
    val shareBody = buildString {
      appendLine(title)
      if (subtitle.isNotBlank()) appendLine(subtitle)
      appendLine()
      append(preview)
      if (tracks.size > 8) {
        append("\n+${tracks.size - 8} more on AURIX")
      }
    }
    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, title)
      putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    val chooser = Intent.createChooser(sendIntent, title).apply {
      if (context !is android.app.Activity) {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }
    runCatching { context.startActivity(chooser) }
  }

  fun getLivePlaybackPositionMs(): Long {
    return mediaController?.currentPosition?.coerceAtLeast(0L) ?: _currentPosition.value
  }

  fun seekTo(positionMs: Long) {
    mediaController?.seekTo(positionMs)
    _currentPosition.value = positionMs
  }

  fun toggleFavorite(song: Song) {
    viewModelScope.launch {
      val existing = dao.getFavoriteById(song.id)
      val nowFavorite = if (existing != null) {
        dao.deleteFavorite(song.id)
        false
      } else {
        dao.insertFavorite(
          FavoriteSongEntity(
            id = song.id,
            title = song.title,
            artist = song.artist,
            artworkUrl = song.artworkUrl,
            durationSeconds = song.durationSeconds,
            streamUrl = song.streamUrl,
            source = song.source
          )
        )
        true
      }
      val appCtx = getApplication<Application>()
      AurixWidgetController.syncFavoriteState(appCtx, song.id, nowFavorite)
      PlaybackService.notifyFavoriteStateChanged(appCtx, song.id, nowFavorite)
    }
  }

  fun setFavorite(song: Song, isFavorite: Boolean) {
    viewModelScope.launch {
      if (isFavorite) {
        dao.insertFavorite(
          FavoriteSongEntity(
            id = song.id,
            title = song.title,
            artist = song.artist,
            artworkUrl = song.artworkUrl,
            durationSeconds = song.durationSeconds,
            streamUrl = song.streamUrl,
            source = song.source
          )
        )
      } else {
        dao.deleteFavorite(song.id)
      }
      val appCtx = getApplication<Application>()
      AurixWidgetController.syncFavoriteState(appCtx, song.id, isFavorite)
      PlaybackService.notifyFavoriteStateChanged(appCtx, song.id, isFavorite)
    }
  }

  fun addLocalSong(uri: Uri) {
    importLocalSongs(listOf(uri))
  }

  fun importLocalSongs(uris: List<Uri>, targetAlbum: AlbumInfo? = null) {
    if (uris.isEmpty()) return
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      var addedCount = 0
      var linkedToTargetCount = 0
      var firstAddedTitle: String? = null
      var firstAlbumId: String? = null
      val coverlessImportedSongs = mutableListOf<Song>()

      withContext(Dispatchers.IO) {
        if (targetAlbum != null) {
          dao.unmarkAlbumDeleted(targetAlbum.albumId)
          if (dao.getCustomAlbum(targetAlbum.albumId) == null) {
            dao.upsertCustomAlbum(
              CustomAlbumEntity(
                albumId = targetAlbum.albumId,
                title = targetAlbum.title,
                artist = targetAlbum.artist,
                year = targetAlbum.year
              )
            )
          }
        }

        for (uri in uris) {
          try {
            appContext.contentResolver.takePersistableUriPermission(
              uri,
              Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
          } catch (_: Exception) { }

          val existing = dao.getLocalSongById(uri.toString())
          val entity = if (existing != null) {
            existing
          } else {
            val meta = AudioMetadataReader.extractFromUri(
              context = appContext,
              uri = uri,
              songId = uri.toString()
            )
            val resolvedImportAlbum = targetAlbum?.title ?: meta.album.trim()
              .takeUnless { it.equals("Unknown Album", ignoreCase = true) }
              .orEmpty()
            val created = LocalSongEntity(
              id = uri.toString(),
              title = meta.title,
              artist = meta.artist,
              artworkUrl = meta.embeddedArtworkUri,
              durationSeconds = meta.durationSeconds,
              streamUrl = uri.toString(),
              source = "Local",
              album = resolvedImportAlbum,
              trackNumber = meta.trackNumber,
              year = meta.year.ifBlank { targetAlbum?.year.orEmpty() }
            )
            dao.insertLocalSong(created)
            if (resolvedImportAlbum.isNotBlank()) {
              dao.unmarkAlbumDeleted(computeAlbumId(resolvedImportAlbum, created.artist))
            }
            addedCount++
            if (firstAddedTitle == null) {
              firstAddedTitle = created.title
              firstAlbumId = targetAlbum?.albumId ?: if (resolvedImportAlbum.isNotBlank()) {
                computeAlbumId(resolvedImportAlbum, created.artist)
              } else {
                null
              }
            }
            created
          }

          if (OfficialLocalCoverMatcher.needsOfficialArtwork(entity.artworkUrl)) {
            coverlessImportedSongs.add(
              Song(
                id = entity.id,
                title = entity.title,
                artist = entity.artist.ifBlank { "Unknown Artist" },
                artworkUrl = if (entity.artworkUrl == APP_ICON_ARTWORK) "" else entity.artworkUrl,
                durationSeconds = entity.durationSeconds,
                streamUrl = entity.streamUrl,
                source = entity.source,
                album = entity.album,
                trackNumber = entity.trackNumber,
                year = entity.year
              )
            )
          }

          if (targetAlbum != null) {
            dao.insertAlbumTracks(
              listOf(
                AlbumTrackEntity(
                  albumId = targetAlbum.albumId,
                  songId = entity.id,
                  title = entity.title,
                  artist = entity.artist.ifBlank { "Unknown Artist" },
                  artworkUrl = entity.artworkUrl,
                  durationSeconds = entity.durationSeconds,
                  streamUrl = entity.streamUrl,
                  source = entity.source,
                  albumName = targetAlbum.title,
                  trackNumber = entity.trackNumber,
                  year = entity.year
                )
              )
            )
            linkedToTargetCount++
          }
        }
      }

      if (targetAlbum != null && linkedToTargetCount > 0) {
        Toast.makeText(
          appContext,
          "Added $linkedToTargetCount song${if (linkedToTargetCount == 1) "" else "s"} to \"${targetAlbum.title}\"",
          Toast.LENGTH_SHORT
        ).show()
      } else if (addedCount > 0) {
        if (_selectedAlbumId.value == null && firstAlbumId != null) {
          _selectedAlbumId.value = firstAlbumId
        }
        val msg = if (addedCount == 1) {
          "Imported \"$firstAddedTitle\" to My songs"
        } else {
          "Imported $addedCount audio files"
        }
        Toast.makeText(appContext, msg, Toast.LENGTH_SHORT).show()
      } else {
        Toast.makeText(appContext, "Song is already in My songs", Toast.LENGTH_SHORT).show()
      }

      if (coverlessImportedSongs.isNotEmpty()) {
        enrichLocalSongsWithOfficialCovers(
          songs = coverlessImportedSongs,
          notifyWhenNoneFound = false
        )
      }
    }
  }

  fun findMissingLocalSongCovers(notifyWhenNoneFound: Boolean = true) {
    findLocalSongCovers(
      songs = null,
      includeSongsWithExistingCovers = false,
      quality = OfficialCoverQuality.HD_1200,
      allowCatalogFallback = false,
      notifyWhenNoneFound = notifyWhenNoneFound
    )
  }

  fun findLocalSongCovers(
    songs: List<Song>? = null,
    includeSongsWithExistingCovers: Boolean = true,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000,
    allowCatalogFallback: Boolean = true,
    notifyWhenNoneFound: Boolean = true,
    embedIntoAudioFiles: Boolean = true
  ) {
    val localized = localizedAppContext()
    val pool = songs ?: localSongs.value
    val targets = pool.filter {
      it.title.isNotBlank() &&
        (includeSongsWithExistingCovers || OfficialLocalCoverMatcher.needsOfficialArtwork(it.artworkUrl))
    }
    if (targets.isEmpty()) {
      if (notifyWhenNoneFound) {
        Toast.makeText(
          localized,
          localized.getString(R.string.library_find_covers_already_done_toast),
          Toast.LENGTH_SHORT
        ).show()
      }
      return
    }
    enrichLocalSongsWithOfficialCovers(
      songs = targets,
      forceWhenArtworkExists = includeSongsWithExistingCovers,
      quality = quality,
      allowCatalogFallback = allowCatalogFallback,
      notifyWhenNoneFound = notifyWhenNoneFound,
      embedIntoAudioFiles = embedIntoAudioFiles
    )
  }

  suspend fun searchOfficialCoverCandidatesForSong(
    song: Song,
    customTitle: String? = null,
    customArtist: String? = null,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000
  ): OfficialCoverSearchResult {
    val appContext = getApplication<Application>()
    val cachedLyrics = withContext(Dispatchers.IO) {
      val songKey = LyricsMatcher.songIdentityKey(song)
      val cachedEntity = runCatching { dao.getLyricsCache(song.id) }.getOrNull()
        ?: runCatching { dao.getLyricsCacheByKey(songKey) }.getOrNull()
      cachedEntity
        ?.takeIf { it.hasLyrics && !it.isReportedBad }
        ?.let { entity ->
          val doc = entity.rawLrc?.takeIf { it.isNotBlank() }?.let { LrcParser.parse(it) }
          LyricsResult(
            synced = doc?.takeIf { it.isSynced && it.lines.isNotEmpty() }
              ?.lines?.map { LyricLine(it.timestampMs, it.text) },
            plain = entity.plainLyrics,
            matchedTitle = entity.matchedTitle ?: song.title,
            matchedArtist = entity.matchedArtist ?: song.artist,
            rawLrc = entity.rawLrc
          )
        }
    }
    val hasCustomQuery = !customTitle.isNullOrBlank() || !customArtist.isNullOrBlank()
    return OfficialLocalCoverMatcher.searchOfficialCoverCandidates(
      context = appContext,
      song = song,
      customTitle = customTitle,
      customArtist = customArtist,
      quality = quality,
      verifyLyricsFirst = !hasCustomQuery,
      allowCatalogFallbackWhenNoLyrics = true,
      relaxedManualMode = true,
      cachedLyrics = cachedLyrics
    )
  }

  suspend fun applySelectedOfficialCoverCandidate(
    song: Song,
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000,
    verifiedLyrics: LyricsResult? = null,
    embedIntoAudioFile: Boolean = true
  ): OfficialCoverLookupOutcome {
    val appContext = getApplication<Application>()
    val outcome = OfficialLocalCoverMatcher.downloadAndApplyOfficialCandidate(
      context = appContext,
      song = song,
      candidate = candidate,
      quality = quality,
      verifiedLyrics = verifiedLyrics
    )
    if (outcome is OfficialCoverLookupOutcome.Found) {
      applyOfficialCoverAndLyrics(
        song = song,
        outcome = outcome,
        songKey = LyricsMatcher.songIdentityKey(song),
        forceReplaceExisting = true,
        embedIntoAudioFile = embedIntoAudioFile
      )
    }
    return outcome
  }

  suspend fun findOfficialCoverForTrackPreview(
    title: String,
    artist: String,
    song: Song,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000
  ): OfficialCoverLookupOutcome {
    val appContext = getApplication<Application>()
    val probe = song.copy(
      title = title.trim().ifBlank { song.title },
      artist = artist.trim().ifBlank { song.artist }
    )
    val outcome = OfficialLocalCoverMatcher.findAndDownloadOfficialCover(
      context = appContext,
      song = probe,
      forceWhenArtworkExists = true,
      quality = quality,
      allowCatalogFallback = true
    )
    if (outcome is OfficialCoverLookupOutcome.Found) {
      val hasLyrics = !outcome.lyricsResult.rawLrc.isNullOrBlank() ||
        !outcome.lyricsResult.plain.isNullOrBlank() ||
        !outcome.lyricsResult.synced.isNullOrEmpty()
      if (hasLyrics) {
        val songKey = LyricsMatcher.songIdentityKey(probe)
        runCatching {
          val existing = dao.getLyricsCache(song.id)
          if (existing == null || !existing.hasLyrics) {
            dao.insertLyricsCache(
              LyricsCacheEntity(
                songId = song.id,
                songKey = songKey,
                hasLyrics = true,
                rawLrc = outcome.lyricsResult.rawLrc,
                plainLyrics = outcome.lyricsResult.plain,
                matchedTitle = outcome.lyricsResult.matchedTitle,
                matchedArtist = outcome.lyricsResult.matchedArtist,
                isReportedBad = false
              )
            )
          }
        }
      }
    }
    return outcome
  }

  private fun enrichLocalSongsWithOfficialCovers(
    songs: List<Song>,
    forceWhenArtworkExists: Boolean = false,
    quality: OfficialCoverQuality = OfficialCoverQuality.HD_1200,
    allowCatalogFallback: Boolean = false,
    notifyWhenNoneFound: Boolean,
    embedIntoAudioFiles: Boolean = false
  ) {
    val targets = songs
      .distinctBy { it.id }
      .filter { song ->
        song.title.isNotBlank() &&
          (forceWhenArtworkExists || OfficialLocalCoverMatcher.needsOfficialArtwork(song.artworkUrl)) &&
          localCoverSearchActiveIds.add(song.id)
      }
    if (targets.isEmpty()) return

    val appContext = localizedAppContext()
    viewModelScope.launch {
      _isFindingLocalCovers.value = true
      _localCoverSearchProgress.value = 0 to targets.size
      var completed = 0
      var foundCount = 0
      var embeddedCount = 0

      try {
        withContext(Dispatchers.IO) {
          coroutineScope {
            targets.map { song ->
              async {
                try {
                  localCoverSearchSemaphore.withPermit {
                    currentCoroutineContext().ensureActive()
                    val songKey = LyricsMatcher.songIdentityKey(song)
                    val cachedEntity = runCatching { dao.getLyricsCache(song.id) }.getOrNull()
                      ?: runCatching { dao.getLyricsCacheByKey(songKey) }.getOrNull()
                    val cachedLyrics = cachedEntity
                      ?.takeIf { it.hasLyrics && !it.isReportedBad }
                      ?.let { entity ->
                        val doc = entity.rawLrc?.takeIf { it.isNotBlank() }?.let { LrcParser.parse(it) }
                        LyricsResult(
                          synced = doc?.takeIf { it.isSynced && it.lines.isNotEmpty() }
                            ?.lines?.map { LyricLine(it.timestampMs, it.text) },
                          plain = entity.plainLyrics,
                          matchedTitle = entity.matchedTitle ?: song.title,
                          matchedArtist = entity.matchedArtist ?: song.artist,
                          rawLrc = entity.rawLrc
                        )
                      }

                    val outcome = OfficialLocalCoverMatcher.findAndDownloadOfficialCover(
                      context = appContext,
                      song = song,
                      forceWhenArtworkExists = forceWhenArtworkExists,
                      quality = quality,
                      allowCatalogFallback = allowCatalogFallback,
                      cachedLyrics = cachedLyrics
                    )
                    if (outcome is OfficialCoverLookupOutcome.Found) {
                      val wasEmbedded = applyOfficialCoverAndLyrics(
                        song = song,
                        outcome = outcome,
                        songKey = songKey,
                        forceReplaceExisting = forceWhenArtworkExists,
                        embedIntoAudioFile = embedIntoAudioFiles
                      )
                      synchronized(this@coroutineScope) {
                        foundCount++
                        if (wasEmbedded) embeddedCount++
                      }
                    }
                  }
                } catch (ce: CancellationException) {
                  throw ce
                } catch (_: Throwable) {
                } finally {
                  localCoverSearchActiveIds.remove(song.id)
                  synchronized(this@coroutineScope) {
                    completed++
                    _localCoverSearchProgress.value = completed to targets.size
                  }
                }
              }
            }.awaitAll()
          }
        }

        if (foundCount > 0) {
          val toastMsg = if (embedIntoAudioFiles && embeddedCount > 0) {
            appContext.getString(R.string.cover_finder_embed_batch_toast, foundCount, embeddedCount)
          } else {
            appContext.getString(R.string.library_find_covers_found_toast, foundCount)
          }
          Toast.makeText(appContext, toastMsg, Toast.LENGTH_SHORT).show()
        } else if (notifyWhenNoneFound) {
          Toast.makeText(
            appContext,
            appContext.getString(R.string.library_find_covers_none_toast),
            Toast.LENGTH_SHORT
          ).show()
        }
      } finally {
        targets.forEach { localCoverSearchActiveIds.remove(it.id) }
        _isFindingLocalCovers.value = false
        _localCoverSearchProgress.value = null
      }
    }
  }

  private suspend fun applyOfficialCoverAndLyrics(
    song: Song,
    outcome: OfficialCoverLookupOutcome.Found,
    songKey: String = LyricsMatcher.songIdentityKey(song),
    forceReplaceExisting: Boolean = false,
    embedIntoAudioFile: Boolean = false
  ): Boolean {
    val savedCoverUri = outcome.localArtworkUri
    dao.updateLocalSongArtwork(song.id, savedCoverUri)
    dao.updateAlbumTrackArtwork(song.id, savedCoverUri)
    dao.updateFavoriteArtwork(song.id, savedCoverUri)
    dao.updateHistoryArtwork(song.id, savedCoverUri)
    dao.updatePlayLogArtwork(song.id, savedCoverUri)

    val existingOverride = _trackOverrides.value[song.id]
    if (existingOverride != null) {
      val updatedOverride = existingOverride.copy(
        artworkPath = savedCoverUri,
        updatedAtMs = System.currentTimeMillis()
      )
      val updatedMap = _trackOverrides.value + (song.id to updatedOverride)
      _trackOverrides.value = updatedMap
      runCatching {
        TrackMetadataOverrideStore.saveAll(getApplication(), updatedMap)
      }
    }

    val hasVerifiedLyrics = !outcome.lyricsResult.rawLrc.isNullOrBlank() ||
      !outcome.lyricsResult.plain.isNullOrBlank() ||
      !outcome.lyricsResult.synced.isNullOrEmpty()
    if (hasVerifiedLyrics) {
      runCatching {
        val existing = dao.getLyricsCache(song.id)
        if (existing == null || (!existing.hasLyrics && !existing.isReportedBad)) {
          dao.insertLyricsCache(
            LyricsCacheEntity(
              songId = song.id,
              songKey = songKey,
              hasLyrics = true,
              rawLrc = outcome.lyricsResult.rawLrc,
              plainLyrics = outcome.lyricsResult.plain,
              matchedTitle = outcome.lyricsResult.matchedTitle,
              matchedArtist = outcome.lyricsResult.matchedArtist,
              isReportedBad = false
            )
          )
        }
      }
    }

    var embeddedSuccessfully = false
    if (embedIntoAudioFile && AudioTagWriter.isLocalEditableSong(song)) {
      val appContext = getApplication<Application>()
      val embedTitle = outcome.officialTitle.takeIf { it.isNotBlank() && !LyricsMatcher.isGenericArtistName(it) }
        ?: song.title.takeIf { it.isNotBlank() }
      val embedArtist = outcome.officialArtist.takeIf { it.isNotBlank() && !LyricsMatcher.isGenericArtistName(it) }
        ?: song.artist.takeIf { it.isNotBlank() && !LyricsMatcher.isGenericArtistName(it) }
      val embedAlbum = outcome.officialAlbum.takeIf { it.isNotBlank() } ?: song.album.takeIf { it.isNotBlank() }
      val embedResult = AudioTagWriter.embedMetadataIntoSongFile(
        context = appContext,
        song = song,
        title = embedTitle,
        artist = embedArtist,
        album = embedAlbum,
        year = song.year.takeIf { it.isNotBlank() },
        genre = song.genre.takeIf { it.isNotBlank() },
        artworkSource = savedCoverUri
      )
      embeddedSuccessfully = embedResult is AudioTagEmbedResult.Success && embedResult.embeddedCover
    }

    withContext(Dispatchers.Main.immediate) {
      if (_rawCurrentSong.value?.id == song.id &&
        (forceReplaceExisting || OfficialLocalCoverMatcher.needsOfficialArtwork(_rawCurrentSong.value?.artworkUrl))
      ) {
        _rawCurrentSong.value = _rawCurrentSong.value?.copy(artworkUrl = savedCoverUri)
      }
      _queue.value = _queue.value.map { item ->
        if (item.id == song.id &&
          (forceReplaceExisting || OfficialLocalCoverMatcher.needsOfficialArtwork(item.artworkUrl))
        ) {
          item.copy(artworkUrl = savedCoverUri)
        } else {
          item
        }
      }
      val dlState = _youtubeDownloadState.value
      if (dlState is YoutubeDownloadState.Saved && dlState.song.id == song.id &&
        (forceReplaceExisting || OfficialLocalCoverMatcher.needsOfficialArtwork(dlState.song.artworkUrl))
      ) {
        _youtubeDownloadState.value = YoutubeDownloadState.Saved(dlState.song.copy(artworkUrl = savedCoverUri))
      }
    }
    return embeddedSuccessfully
  }

  fun updateLocalSongArtwork(songId: String, imageUri: Uri) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      val result = SongDownloader.saveCustomCoverImage(appContext, songId, imageUri)
      result.onSuccess { savedCoverUri ->
        dao.updateLocalSongArtwork(songId, savedCoverUri)
        dao.updateFavoriteArtwork(songId, savedCoverUri)
        dao.updateHistoryArtwork(songId, savedCoverUri)
        dao.updatePlayLogArtwork(songId, savedCoverUri)

        if (_rawCurrentSong.value?.id == songId) {
          _rawCurrentSong.value = _rawCurrentSong.value?.copy(artworkUrl = savedCoverUri)
        }
        _queue.value = _queue.value.map {
          if (it.id == songId) it.copy(artworkUrl = savedCoverUri) else it
        }
        val dlState = _youtubeDownloadState.value
        if (dlState is YoutubeDownloadState.Saved && dlState.song.id == songId) {
          _youtubeDownloadState.value = YoutubeDownloadState.Saved(dlState.song.copy(artworkUrl = savedCoverUri))
        }
        Toast.makeText(appContext, "Custom cover photo saved", Toast.LENGTH_SHORT).show()
      }.onFailure {
        Toast.makeText(appContext, "Unable to update cover photo", Toast.LENGTH_SHORT).show()
      }
    }
  }

  fun deleteLocalSong(song: Song) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        SongDownloader.deleteAppManagedFileIfOwned(appContext, song.streamUrl)
        SongDownloader.deleteAppManagedFileIfOwned(appContext, song.artworkUrl)
        dao.deleteLocalSong(song.id)
        dao.deleteAlbumTracksForSong(song.id)
        dao.deleteHistoryBySongId(song.id)
        dao.deletePlayLogsBySongId(song.id)
        dao.deleteFavorite(song.id)
        dao.deleteLyricOffset(song.id)
      }

      _localDeletedOrAddedIds.value = _localDeletedOrAddedIds.value - song.id
      val dlState = _youtubeDownloadState.value
      if (dlState is YoutubeDownloadState.Saved && dlState.song.id == song.id) {
        _youtubeDownloadState.value = YoutubeDownloadState.Idle
        BackgroundDownloadRegistry.clearVideoDownloadState(song.id)
      }

      val currentQueue = _queue.value
      val wasCurrent = _rawCurrentSong.value?.id == song.id
      val updatedQueue = currentQueue.filterNot { it.id == song.id }
      _queue.value = updatedQueue

      if (wasCurrent) {
        if (updatedQueue.isNotEmpty()) {
          val oldIdx = currentQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
          val nextSong = updatedQueue[oldIdx.coerceAtMost(updatedQueue.lastIndex)]
          playSong(nextSong, updatedQueue)
        } else {
          playSessionTracker.clearSession()
          mediaController?.stop()
          mediaController?.clearMediaItems()
          _rawCurrentSong.value = null
          _isPlaying.value = false
          _currentPosition.value = 0L
          _durationMs.value = 0L
          _lyrics.value = null
        }
      } else {
        val controller = mediaController
        if (controller != null) {
          for (i in controller.mediaItemCount - 1 downTo 0) {
            if (controller.getMediaItemAt(i).mediaId == song.id) {
              controller.removeMediaItem(i)
            }
          }
        }
      }

      Toast.makeText(appContext, "Deleted \"${song.title}\"", Toast.LENGTH_SHORT).show()
    }
  }

  fun removeFromHistory(song: Song) {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.deleteHistoryBySongId(song.id)
        dao.deletePlayLogsBySongId(song.id)
      }
      Toast.makeText(appContext, "Removed \"${song.title}\" from Recent", Toast.LENGTH_SHORT).show()
    }
  }

  fun clearHistory() {
    val appContext = getApplication<Application>()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        dao.clearPlayHistory()
        dao.clearPlayLogs()
        dao.clearDiscoverWeekly()
      }
      Toast.makeText(appContext, "Cleared recent play history", Toast.LENGTH_SHORT).show()
    }
  }

  fun adjustLyricOffset(deltaMs: Long) {
    val songId = _rawCurrentSong.value?.id ?: return
    val nextOffset = (_lyricOffsetMs.value + deltaMs).coerceIn(-300_000L, 300_000L)
    _lyricOffsetMs.value = nextOffset
    viewModelScope.launch {
      dao.saveLyricOffset(LyricOffsetEntity(songId = songId, offsetMs = nextOffset))
    }
  }

  fun alignLyricsToTimestamp(targetLineTimestampMs: Long) {
    val songId = _rawCurrentSong.value?.id ?: return
    val playerPos = mediaController?.currentPosition?.coerceAtLeast(0L) ?: _currentPosition.value
    val nextOffset = (targetLineTimestampMs - playerPos).coerceIn(-300_000L, 300_000L)
    _lyricOffsetMs.value = nextOffset
    viewModelScope.launch {
      dao.saveLyricOffset(LyricOffsetEntity(songId = songId, offsetMs = nextOffset))
    }
  }

  fun resetLyricOffset() {
    val songId = _rawCurrentSong.value?.id ?: return
    _lyricOffsetMs.value = 0L
    viewModelScope.launch {
      dao.deleteLyricOffset(songId)
    }
  }

  fun setSongLyricOffset(songId: String, offsetMs: Long) {
    val clamped = offsetMs.coerceIn(
      com.example.lyrics.LrcCodec.MIN_GLOBAL_OFFSET_MS,
      com.example.lyrics.LrcCodec.MAX_GLOBAL_OFFSET_MS
    )
    if (_rawCurrentSong.value?.id == songId) {
      _lyricOffsetMs.value = clamped
    }
    viewModelScope.launch(Dispatchers.IO) {
      customLyricsRepository.saveGlobalOffsetMs(songId, clamped)
    }
  }

  fun unlockDeveloperMode() {
    safeLaunch(errorTitle = "Developer Mode Error", notifyUser = false) {
      prefsManager.unlockDeveloperMode()
    }
  }

  /**
   * Toggles Developer mode UI visibility without deleting any saved custom lyrics,
   * drafts, offsets, or unlock status. Re-enabling shows everything intact.
   */
  fun setDeveloperModeEnabled(enabled: Boolean) {
    safeLaunch(errorTitle = "Developer Mode Error", notifyUser = false) {
      prefsManager.setDeveloperModeEnabled(enabled)
    }
  }

  suspend fun getCustomLyricsEntity(songId: String): CustomLyricsEntity? =
    withContext(Dispatchers.IO) { customLyricsRepository.getCustomLyrics(songId) }

  suspend fun getLyricsEditorDraft(songId: String): Pair<com.example.lyrics.LyricsEditorDraft, Long>? =
    withContext(Dispatchers.IO) { customLyricsRepository.getDraft(songId) }

  suspend fun getSongGlobalOffsetMs(songId: String): Long =
    withContext(Dispatchers.IO) { customLyricsRepository.getGlobalOffsetMs(songId) }

  fun saveLyricsEditorDraft(songId: String, draft: com.example.lyrics.LyricsEditorDraft) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { customLyricsRepository.saveDraft(songId, draft) }
    }
  }

  fun clearLyricsEditorDraft(songId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      runCatching { customLyricsRepository.clearDraft(songId) }
    }
  }

  fun saveCustomLyrics(
    song: Song,
    lrcText: String,
    globalOffsetMs: Long
  ) {
    val appContext = localizedAppContext()
    val trimmed = lrcText.trim()
    if (trimmed.isEmpty()) return
    val clampedOffset = globalOffsetMs.coerceIn(
      com.example.lyrics.LrcCodec.MIN_GLOBAL_OFFSET_MS,
      com.example.lyrics.LrcCodec.MAX_GLOBAL_OFFSET_MS
    )
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        customLyricsRepository.saveCustomLyrics(
          songId = song.id,
          lrcText = trimmed,
          title = song.title,
          artist = song.artist,
          globalOffsetMs = clampedOffset
        )
      }
      if (_rawCurrentSong.value?.id == song.id) {
        _lyricOffsetMs.value = clampedOffset
        _lyrics.value = buildLyricsResultFromCustom(trimmed, song)
      }
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.lyrics_editor_saved_toast),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  fun deleteCustomLyrics(songId: String, fallbackSong: Song? = null) {
    val appContext = localizedAppContext()
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        customLyricsRepository.deleteCustomLyrics(songId)
      }
      val activeSong = _rawCurrentSong.value
      if (activeSong != null && activeSong.id == songId) {
        fetchLyrics(activeSong, forceRetry = false)
      } else if (fallbackSong != null && activeSong?.id == fallbackSong.id) {
        fetchLyrics(fallbackSong, forceRetry = false)
      }
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.lyrics_editor_deleted_toast),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  private fun buildLyricsResultFromCustom(rawLrc: String, song: Song): LyricsResult {
    val doc = LrcParser.parse(rawLrc)
    val syncedLines = if (doc.isSynced) {
      doc.lines.map { LyricLine(it.timestampMs, it.text) }
    } else {
      null
    }
    val plainText = doc.lines.joinToString("\n") { it.text }.ifBlank { rawLrc }
    return LyricsResult(
      synced = syncedLines,
      plain = plainText,
      matchedTitle = song.title,
      matchedArtist = song.artist,
      rawLrc = rawLrc,
      isCustom = true
    )
  }

  fun retryLyrics() {
    _rawCurrentSong.value?.let { fetchLyrics(it, forceRetry = true) }
  }

  fun ensureLyricsVerified(song: Song) {
    if (song.id.isBlank() || song.title.isBlank()) return
    if (song.id in verifiedLyricsIds.value) return
    val existingJob = inFlightLyricsChecks[song.id]
    if (existingJob != null && existingJob.isActive) return
    if (inFlightLyricsChecks.size >= 40) return

    val negativeTtlMs = 6L * 60L * 60L * 1000L
    val job = viewModelScope.launch(Dispatchers.IO, start = CoroutineStart.LAZY) {
      try {
        currentCoroutineContext().ensureActive()
        val songKey = LyricsMatcher.songIdentityKey(song)

        val cached = runCatching { dao.getLyricsCache(song.id) }.getOrNull()
          ?: runCatching { dao.getLyricsCacheByKey(songKey) }.getOrNull()?.also { keyHit ->
            if (!keyHit.isReportedBad && keyHit.songId != song.id) {
              runCatching { dao.insertLyricsCache(keyHit.copy(songId = song.id)) }
            }
          }
        val cacheExpired = cached != null && !cached.hasLyrics &&
          (System.currentTimeMillis() - cached.updatedAt) > negativeTtlMs
        if (cached != null && !cached.isReportedBad && !cacheExpired) {
          return@launch
        }

        lyricsCheckSemaphore.withPermit {
          currentCoroutineContext().ensureActive()
          val latestCached = runCatching { dao.getLyricsCache(song.id) }.getOrNull()
          val latestExpired = latestCached != null && !latestCached.hasLyrics &&
            (System.currentTimeMillis() - latestCached.updatedAt) > negativeTtlMs
          if (latestCached != null && !latestCached.isReportedBad && !latestExpired) {
            return@withPermit
          }
          val outcome = try {
            LyricsMatcher.matchWithOutcome(
              song = song,
              context = getApplication()
            )
          } catch (ce: CancellationException) {
            throw ce
          } catch (_: Throwable) {
            LyricsMatchOutcome.NetworkError
          }

          when (outcome) {
            is LyricsMatchOutcome.Verified -> {
              runCatching {
                dao.insertLyricsCache(
                  LyricsCacheEntity(
                    songId = song.id,
                    songKey = songKey,
                    hasLyrics = true,
                    rawLrc = outcome.lyricsResult.rawLrc,
                    plainLyrics = outcome.lyricsResult.plain,
                    matchedTitle = outcome.lyricsResult.matchedTitle,
                    matchedArtist = outcome.lyricsResult.matchedArtist,
                    isReportedBad = false
                  )
                )
              }
            }
            LyricsMatchOutcome.NoLyrics -> {
              runCatching {
                dao.insertLyricsCache(
                  LyricsCacheEntity(
                    songId = song.id,
                    songKey = songKey,
                    hasLyrics = false,
                    isReportedBad = false
                  )
                )
              }
            }
            LyricsMatchOutcome.NetworkError -> {
              // Do NOT cache network errors so they retry later
            }
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
        // Suppress any background room/network error during verification
      } finally {
        inFlightLyricsChecks.remove(song.id)
      }
    }
    val previous = inFlightLyricsChecks.putIfAbsent(song.id, job)
    if (previous != null && previous.isActive) {
      job.cancel()
    } else {
      if (previous != null) {
        inFlightLyricsChecks[song.id] = job
      }
      job.start()
    }
  }

  fun downloadAllLibraryLyricsOffline(
    songs: List<Song>? = null,
    onlyMissing: Boolean = true
  ) {
    if (_isBatchDownloadingLyrics.value) return
    val localized = localizedAppContext()
    val appContext = getApplication<Application>()
    val pool = (songs ?: (localSongs.value + favorites.value))
      .distinctBy { it.id }
      .filter { it.title.isNotBlank() }

    if (pool.isEmpty()) {
      Toast.makeText(localized, localized.getString(R.string.batch_lyrics_none_toast), Toast.LENGTH_SHORT).show()
      return
    }

    viewModelScope.launch {
      _isBatchDownloadingLyrics.value = true
      var savedCount = 0
      try {
        val verifiedSnapshot = verifiedLyricsIds.value
        val targets = withContext(Dispatchers.IO) {
          pool.filter { song ->
            if (!onlyMissing) return@filter true
            if (song.id in verifiedSnapshot) return@filter false
            val cachedById = runCatching { dao.getLyricsCache(song.id) }.getOrNull()
            if (cachedById != null && cachedById.hasLyrics && !cachedById.isReportedBad) {
              return@filter false
            }
            val key = LyricsMatcher.songIdentityKey(song)
            val cachedByKey = runCatching { dao.getLyricsCacheByKey(key) }.getOrNull()
            !(cachedByKey != null && cachedByKey.hasLyrics && !cachedByKey.isReportedBad)
          }
        }

        if (targets.isEmpty()) {
          withContext(Dispatchers.Main) {
            Toast.makeText(
              localized,
              localized.getString(R.string.batch_lyrics_all_cached_toast),
              Toast.LENGTH_SHORT
            ).show()
          }
          return@launch
        }

        val total = targets.size
        var completed = 0
        _batchLyricsProgress.value = 0 to total

        coroutineScope {
          targets.map { song ->
            async(Dispatchers.IO) {
              batchLyricsSemaphore.withPermit {
                currentCoroutineContext().ensureActive()
                val songKey = LyricsMatcher.songIdentityKey(song)
                val outcome = try {
                  LyricsMatcher.matchWithOutcome(song = song, context = appContext)
                } catch (ce: CancellationException) {
                  throw ce
                } catch (_: Throwable) {
                  LyricsMatchOutcome.NetworkError
                }

                val savedThisSong = when (outcome) {
                  is LyricsMatchOutcome.Verified -> {
                    runCatching {
                      dao.insertLyricsCache(
                        LyricsCacheEntity(
                          songId = song.id,
                          songKey = songKey,
                          hasLyrics = true,
                          rawLrc = outcome.lyricsResult.rawLrc,
                          plainLyrics = outcome.lyricsResult.plain,
                          matchedTitle = outcome.lyricsResult.matchedTitle,
                          matchedArtist = outcome.lyricsResult.matchedArtist,
                          isReportedBad = false
                        )
                      )
                    }.isSuccess
                  }
                  LyricsMatchOutcome.NoLyrics -> {
                    runCatching {
                      dao.insertLyricsCache(
                        LyricsCacheEntity(
                          songId = song.id,
                          songKey = songKey,
                          hasLyrics = false,
                          isReportedBad = false
                        )
                      )
                    }
                    false
                  }
                  LyricsMatchOutcome.NetworkError -> false
                }

                synchronized(this@AurixViewModel) {
                  completed += 1
                  if (savedThisSong) savedCount += 1
                  _batchLyricsProgress.value = completed to total
                }
              }
            }
          }.awaitAll()
        }

        withContext(Dispatchers.Main) {
          val msg = if (savedCount > 0) {
            localized.getString(R.string.batch_lyrics_done_toast, savedCount)
          } else {
            localized.getString(R.string.batch_lyrics_none_toast)
          }
          Toast.makeText(localized, msg, Toast.LENGTH_LONG).show()
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
        withContext(Dispatchers.Main) {
          Toast.makeText(localized, localized.getString(R.string.batch_lyrics_none_toast), Toast.LENGTH_SHORT).show()
        }
      } finally {
        _isBatchDownloadingLyrics.value = false
        _batchLyricsProgress.value = null
      }
    }
  }

  private fun cleanTrackTitle(raw: String): String {
    return LyricsMatcher.cleanForApiQuery(raw)
  }

  private fun normalizeForMatch(raw: String?): String {
    return LyricsMatcher.normalizeText(raw)
  }

  private fun buildLyricsResultFromCache(cached: LyricsCacheEntity, song: Song): LyricsResult? {
    val rawLrc = cached.rawLrc?.takeIf { it.isNotBlank() }
    val plain = cached.plainLyrics?.takeIf { it.isNotBlank() }
    if (rawLrc != null) {
      val parsed = parseSyncedLyrics(rawLrc)
      if (parsed.isNotEmpty()) {
        return LyricsResult(
          synced = parsed,
          plain = plain,
          matchedTitle = cached.matchedTitle ?: song.title,
          matchedArtist = cached.matchedArtist ?: song.artist,
          rawLrc = rawLrc
        )
      }
    }
    if (plain != null) {
      return LyricsResult(
        synced = null,
        plain = plain,
        matchedTitle = cached.matchedTitle ?: song.title,
        matchedArtist = cached.matchedArtist ?: song.artist,
        rawLrc = rawLrc ?: plain
      )
    }
    return null
  }

  private fun fetchLyrics(song: Song, forceRetry: Boolean = false) {
    lyricsJob?.cancel()
    _lyrics.value = null
    lyricsJob = viewModelScope.launch {
      val appContext = getApplication<Application>()
      val songKey = LyricsMatcher.songIdentityKey(song)
      val negativeTtlMs = 6L * 60L * 60L * 1000L

      try {
        // 1. Custom offline lyrics stored in Room ALWAYS take priority over LRCLIB
        val customEntity = withContext(Dispatchers.IO) {
          customLyricsRepository.getCustomLyrics(song.id)
        }
        val customRaw = customEntity?.lrcText?.takeIf { it.isNotBlank() }
        if (customRaw != null) {
          _lyrics.value = buildLyricsResultFromCustom(customRaw, song)
          return@launch
        }

        val activeControllerDurSec = mediaController
          ?.takeIf { it.currentMediaItem?.mediaId == song.id && it.duration > 0L }
          ?.duration?.div(1000L) ?: 0L

        // 2. Serve verified cache if available (reusing exact same result as LyricsTag)
        val cached = withContext(Dispatchers.IO) {
          dao.getLyricsCache(song.id) ?: dao.getLyricsCacheByKey(songKey)
        }
        if (cached != null && !cached.isReportedBad) {
          if (cached.hasLyrics) {
            val fromCache = buildLyricsResultFromCache(cached, song)
            if (fromCache != null) {
              _lyrics.value = fromCache
              if (cached.songId != song.id) {
                withContext(Dispatchers.IO) { dao.insertLyricsCache(cached.copy(songId = song.id)) }
              }
              return@launch
            }
          } else {
            val negativeExpired = (System.currentTimeMillis() - cached.updatedAt) > negativeTtlMs
            if (!forceRetry && !negativeExpired && activeControllerDurSec <= 35L) {
              _lyrics.value = LyricsResult(synced = null, plain = null, rawLrc = null)
              return@launch
            }
          }
        }

        // 3. Query local files, LRCLIB & fallback sources via LyricsMatcher
        val overrideDurSec = activeControllerDurSec.takeIf { it > 35L }?.toDouble()
        val outcome = LyricsMatcher.matchWithOutcome(
          song = song,
          context = appContext,
          overrideDurationSec = overrideDurSec
        )

        when (outcome) {
          is LyricsMatchOutcome.Verified -> {
            withContext(Dispatchers.IO) {
              dao.insertLyricsCache(
                LyricsCacheEntity(
                  songId = song.id,
                  songKey = songKey,
                  hasLyrics = true,
                  rawLrc = outcome.lyricsResult.rawLrc,
                  plainLyrics = outcome.lyricsResult.plain,
                  matchedTitle = outcome.lyricsResult.matchedTitle,
                  matchedArtist = outcome.lyricsResult.matchedArtist,
                  isReportedBad = false
                )
              )
            }
            _lyrics.value = outcome.lyricsResult
          }
          LyricsMatchOutcome.NoLyrics -> {
            withContext(Dispatchers.IO) {
              dao.insertLyricsCache(
                LyricsCacheEntity(
                  songId = song.id,
                  songKey = songKey,
                  hasLyrics = false,
                  isReportedBad = false
                )
              )
            }
            _lyrics.value = LyricsResult(synced = null, plain = null, rawLrc = null)
          }
          LyricsMatchOutcome.NetworkError -> {
            // Do NOT cache network errors so they retry later
            _lyrics.value = LyricsResult(synced = null, plain = null, rawLrc = null)
          }
        }
      } catch (ce: CancellationException) {
        throw ce
      } catch (_: Throwable) {
        _lyrics.value = LyricsResult(synced = null, plain = null, rawLrc = null)
      }
    }
  }

  private fun parseSyncedLyrics(raw: String): List<LyricLine> {
    return LrcParser.parse(raw).let { doc ->
      if (!doc.isSynced) emptyList()
      else doc.lines.map { LyricLine(it.timestampMs, it.text) }
    }
  }

  private fun localizedAppContext(): Context {
    return LocaleHelper.wrapBaseContext(getApplication(), language.value)
  }

  fun hideSong(song: Song) {
    val appContext = localizedAppContext()
    safeLaunch(errorTitle = "Hide Song Failed") {
      prefsManager.addHiddenSongId(song.id)
      prunePlaybackQueue { it.id == song.id }
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.toast_song_hidden, song.title),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  fun blockArtist(artist: String) {
    val normalized = normalizeArtistKey(artist)
    if (normalized.isBlank()) return
    val appContext = localizedAppContext()
    safeLaunch(errorTitle = "Block Artist Failed") {
      prefsManager.addBlockedArtist(normalized)
      prunePlaybackQueue { normalizeArtistKey(it.artist) == normalized }
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.toast_artist_blocked, artist),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  fun clearHiddenAndBlocked() {
    val appContext = localizedAppContext()
    safeLaunch(errorTitle = "Restore Hidden Tracks Failed") {
      prefsManager.clearHiddenAndBlocked()
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.toast_hidden_cleared),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  private fun prunePlaybackQueue(shouldRemove: (Song) -> Boolean) {
    runCatching {
      val currentQueue = _queue.value
      val activeSong = _rawCurrentSong.value
      val currentRemoved = activeSong != null && shouldRemove(activeSong)
      val oldIdx = if (activeSong != null) {
        currentQueue.indexOfFirst { it.id == activeSong.id }.coerceAtLeast(0)
      } else 0
      val updatedQueue = currentQueue.filterNot(shouldRemove)
      _queue.value = updatedQueue

      if (currentRemoved) {
        if (updatedQueue.isNotEmpty()) {
          val nextSong = updatedQueue[oldIdx.coerceAtMost(updatedQueue.lastIndex)]
          playSong(nextSong, updatedQueue)
        } else {
          runCatching {
            mediaController?.stop()
            mediaController?.clearMediaItems()
          }
          _rawCurrentSong.value = null
          _isPlaying.value = false
          _currentPosition.value = 0L
          _durationMs.value = 0L
          _lyrics.value = null
        }
      } else {
        val controller = mediaController
        if (controller != null) {
          val removedIds = currentQueue.filter(shouldRemove).map { it.id }.toSet()
          for (i in controller.mediaItemCount - 1 downTo 0) {
            if (controller.getMediaItemAt(i).mediaId in removedIds) {
              controller.removeMediaItem(i)
            }
          }
        }
      }
    }
  }

  fun setEqualizerEnabled(enabled: Boolean) {
    val updated = AudioEqualizerController.setEnabled(enabled)
    persistEqualizerState(updated)
  }

  fun selectEqualizerPreset(preset: EqPreset) {
    val updated = AudioEqualizerController.selectPreset(preset)
    persistEqualizerState(updated)
  }

  fun setEqualizerBandLevel(bandIndex: Int, levelMb: Int) {
    val updated = AudioEqualizerController.setBandLevel(bandIndex, levelMb)
    persistEqualizerState(updated)
  }

  fun setBassBoostStrength(strength: Int) {
    val updated = AudioEqualizerController.setBassBoostStrength(strength)
    persistEqualizerState(updated)
  }

  fun setVirtualizerStrength(strength: Int) {
    val updated = AudioEqualizerController.setVirtualizerStrength(strength)
    persistEqualizerState(updated)
  }

  fun resetEqualizer() {
    val updated = AudioEqualizerController.reset()
    _playbackSpeed.value = updated.fxSpeed
    runCatching { mediaController?.playbackParameters = PlaybackParameters(updated.fxSpeed, updated.pitchMultiplier) }
    persistEqualizerState(updated)
    persistAudioFxState(updated)
  }

  fun setEqBandMode(mode: com.example.playback.EqBandMode) {
    val updated = AudioEqualizerController.setEqBandMode(mode)
    safeLaunch(notifyUser = false) { prefsManager.setEqBandMode(updated.eqBandMode.id) }
    persistEqualizerState(updated)
  }

  fun selectAudioFxPreset(preset: com.example.playback.AudioFxPreset) {
    val updated = AudioEqualizerController.selectAudioFxPreset(preset)
    _playbackSpeed.value = updated.fxSpeed
    runCatching { mediaController?.playbackParameters = PlaybackParameters(updated.fxSpeed, updated.pitchMultiplier) }
    persistAudioFxState(updated)
  }

  fun setFxSpeed(speed: Float) {
    val updated = AudioEqualizerController.setFxSpeed(speed)
    _playbackSpeed.value = updated.fxSpeed
    runCatching { mediaController?.playbackParameters = PlaybackParameters(updated.fxSpeed, updated.pitchMultiplier) }
    persistAudioFxState(updated)
  }

  fun setPitchSemitones(semitones: Float) {
    val updated = AudioEqualizerController.setPitchSemitones(semitones)
    runCatching { mediaController?.playbackParameters = PlaybackParameters(updated.fxSpeed, updated.pitchMultiplier) }
    persistAudioFxState(updated)
  }

  fun setReverbPreset(reverb: com.example.playback.ReverbPreset) {
    val updated = AudioEqualizerController.setReverbPreset(reverb)
    persistAudioFxState(updated)
  }

  private fun persistAudioFxState(eqState: EqualizerUiState) {
    safeLaunch(notifyUser = false) {
      prefsManager.saveAudioFxSettings(
        presetId = eqState.audioFxPreset.id,
        speed = eqState.fxSpeed,
        pitchSemitones = eqState.pitchSemitones,
        reverbPresetId = eqState.reverbPreset.id
      )
    }
  }

  fun setLoudnessNormEnabled(enabled: Boolean) {
    AudioEqualizerController.setLoudnessNormEnabled(enabled)
    safeLaunch(notifyUser = false) { prefsManager.setLoudnessNormEnabled(enabled) }
  }

  fun setLoudnessTargetGainMb(gainMb: Int) {
    val updated = AudioEqualizerController.setLoudnessTargetGainMb(gainMb)
    safeLaunch(notifyUser = false) {
      prefsManager.setLoudnessTargetGainMb(updated.loudnessTargetGainMb)
      prefsManager.setLoudnessNormEnabled(updated.loudnessNormEnabled)
    }
  }

  fun setReplayGainMode(mode: com.example.playback.ReplayGainMode) {
    AudioEqualizerController.setReplayGainMode(mode)
    safeLaunch(notifyUser = false) { prefsManager.setReplayGainMode(mode.id) }
  }

  fun setReplayGainPreampDb(preampDb: Float) {
    val updated = AudioEqualizerController.setReplayGainPreampDb(preampDb)
    safeLaunch(notifyUser = false) { prefsManager.setReplayGainPreampDb(updated.replayGainPreampDb) }
  }

  fun setReplayGainPreventClipping(preventClipping: Boolean) {
    AudioEqualizerController.setReplayGainPreventClipping(preventClipping)
    safeLaunch(notifyUser = false) { prefsManager.setReplayGainPreventClipping(preventClipping) }
  }

  fun setAutoSwitchBluetoothEq(enabled: Boolean) {
    val updated = AudioEqualizerController.setAutoSwitchBluetoothEq(enabled)
    safeLaunch(notifyUser = false) { prefsManager.setEqAutoBtSwitch(enabled) }
    persistEqualizerState(updated)
  }

  fun setEqRoutePreset(route: AudioOutputRoute, preset: EqPreset) {
    val updated = AudioEqualizerController.setRoutePreset(route, preset)
    safeLaunch(notifyUser = false) { prefsManager.setEqRoutePreset(route, preset.id) }
    persistEqualizerState(updated)
  }

  private fun persistEqualizerState(eqState: EqualizerUiState) {
    safeLaunch(notifyUser = false) {
      prefsManager.saveEqualizerSettings(
        enabled = eqState.enabled,
        presetId = eqState.presetId,
        bandsMb = eqState.bandLevelsMb,
        bassBoostStrength = eqState.bassBoostStrength,
        virtualizerStrength = eqState.virtualizerStrength
      )
    }
  }

  fun setCrossfadeSeconds(seconds: Int) {
    val updated = CrossfadeController.setDurationSeconds(seconds)
    persistCrossfadeSettings(updated)
  }

  fun setCrossfadeManualSkip(enabled: Boolean) {
    val updated = CrossfadeController.setFadeOnManualSkip(enabled)
    persistCrossfadeSettings(updated)
  }

  fun setGaplessPlaybackEnabled(enabled: Boolean) {
    CrossfadeController.setGaplessPlaybackEnabled(enabled)
    safeLaunch(notifyUser = false) { prefsManager.setGaplessPlaybackEnabled(enabled) }
  }

  fun setSkipSilenceEnabled(enabled: Boolean) {
    CrossfadeController.setSkipSilenceEnabled(enabled)
    safeLaunch(notifyUser = false) { prefsManager.setSkipSilenceEnabled(enabled) }
  }

  private fun persistCrossfadeSettings(settings: CrossfadeSettings) {
    safeLaunch(notifyUser = false) {
      prefsManager.saveCrossfadeSettings(
        durationSeconds = settings.durationSeconds,
        fadeOnManualSkip = settings.fadeOnManualSkip
      )
    }
  }

  private fun observeDjTransitionMetrics() {
    viewModelScope.launch {
      combine(currentSong, _queue, crossfadeSettings) { cur, q, cf ->
        Triple(cur, q, cf.djAutoMixEnabled)
      }.collect { (cur, q, djEnabled) ->
        if (!djEnabled || cur == null || q.size < 2) return@collect
        val idx = q.indexOfFirst { it.id == cur.id }
        val next = if (idx >= 0 && idx + 1 < q.size) q[idx + 1] else return@collect
        val info = SmartPlaylistEngine.describeTransition(cur, next)
        CrossfadeController.updateDjTransitionMetrics(info.fromBpm, info.toBpm)
      }
    }
  }

  fun setDjAutoMixEnabled(enabled: Boolean) {
    CrossfadeController.setDjAutoMixEnabled(enabled)
    safeLaunch(notifyUser = false) {
      prefsManager.setDjAutoMixEnabled(enabled)
    }
    if (enabled) {
      val cur = _rawCurrentSong.value
      val q = _queue.value
      val idx = if (cur != null) q.indexOfFirst { it.id == cur.id } else -1
      val next = if (idx >= 0 && idx + 1 < q.size) q[idx + 1] else null
      if (cur != null && next != null) {
        val info = SmartPlaylistEngine.describeTransition(cur, next)
        CrossfadeController.updateDjTransitionMetrics(info.fromBpm, info.toBpm)
      }
    }
  }

  fun playSmartPlaylist(playlist: SmartPlaylist, enableDjMix: Boolean = true) {
    if (playlist.tracks.isEmpty()) return
    if (enableDjMix) {
      setDjAutoMixEnabled(true)
    }
    val ordered = if (enableDjMix) {
      SmartPlaylistEngine.orderForDjAutoMix(playlist.tracks)
    } else {
      playlist.tracks
    }
    playPlaylist(ordered)
  }

  fun optimizeUpcomingQueueForDj() {
    runCatching {
      val cur = _rawCurrentSong.value ?: return
      val q = _queue.value
      val activeIdx = q.indexOfFirst { it.id == cur.id }
      if (activeIdx < 0 || activeIdx + 2 >= q.size) return
      val prefix = q.take(activeIdx + 1)
      val upcoming = q.drop(activeIdx + 1)
      val djOrdered = SmartPlaylistEngine.orderForDjAutoMix(
        tracks = listOf(cur) + upcoming,
        anchorSong = cur
      ).drop(1)
      val updatedQueue = prefix + djOrdered
      _queue.value = updatedQueue

      mediaController?.let { controller ->
        val curCtrlIdx = controller.currentMediaItemIndex
        for (i in controller.mediaItemCount - 1 downTo (curCtrlIdx + 1).coerceAtLeast(0)) {
          controller.removeMediaItem(i)
        }
        djOrdered.forEach { song ->
          if (!isUnresolvedYoutubeWatchUrl(song)) {
            controller.addMediaItem(buildMediaItem(song))
          }
        }
      }
      val next = djOrdered.firstOrNull()
      if (next != null) {
        val info = SmartPlaylistEngine.describeTransition(cur, next)
        CrossfadeController.updateDjTransitionMetrics(info.fromBpm, info.toBpm)
      }
      val appCtx = localizedAppContext()
      runCatching {
        Toast.makeText(
          appCtx,
          appCtx.getString(R.string.dj_mode_sorted_toast, djOrdered.size),
          Toast.LENGTH_SHORT
        ).show()
      }
    }.onFailure { reportError("DJ Sort Failed", it) }
  }

  fun setThemeMode(mode: String) {
    safeLaunch(notifyUser = false) {
      prefsManager.setThemeMode(mode)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        themeMode = mode,
        refreshWidgetsNow = true
      )
    }
  }
  fun setAccentColor(hex: String) { safeLaunch(notifyUser = false) { prefsManager.setAccentColor(hex) } }
  fun setDynamicAlbumTheme(enabled: Boolean) { safeLaunch(notifyUser = false) { prefsManager.setDynamicAlbumTheme(enabled) } }
  fun setLanguage(lang: String) {
    val normalized = LocaleHelper.normalizeLanguage(lang)
    runCatching { LocaleHelper.saveLanguageSync(getApplication(), normalized) }
    safeLaunch(notifyUser = false) {
      prefsManager.setLanguage(normalized)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        language = normalized,
        refreshWidgetsNow = true
      )
    }
  }
  fun setDynamicBg(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setDynamicBg(enabled)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        ambientGlowEnabled = enabled,
        refreshWidgetsNow = true
      )
    }
  }
  fun setDynamicBgDim(value: Float) {
    safeLaunch(notifyUser = false) {
      prefsManager.setDynamicBgDim(value)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        dimLevel = value,
        refreshWidgetsNow = false
      )
    }
  }
  fun setDynamicBgGlass(value: Float) {
    safeLaunch(notifyUser = false) {
      prefsManager.setDynamicBgGlass(value)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        glassLevel = value,
        refreshWidgetsNow = false
      )
    }
  }
  fun setDynamicBgBlur(value: Float) {
    safeLaunch(notifyUser = false) {
      prefsManager.setDynamicBgBlur(value)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        blurLevel = value,
        refreshWidgetsNow = false
      )
    }
  }
  fun onDynamicBgSliderReleased() {
    runCatching {
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        ambientGlowEnabled = dynamicBg.value,
        dimLevel = dynamicBgDim.value,
        glassLevel = dynamicBgGlass.value,
        blurLevel = dynamicBgBlur.value,
        refreshWidgetsNow = true
      )
    }
  }
  fun resetDynamicBgCustomization() {
    val appContext = localizedAppContext()
    safeLaunch(notifyUser = false) {
      prefsManager.resetDynamicBgCustomization()
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        dimLevel = PreferencesManager.DEFAULT_DYNAMIC_BG_DIM,
        glassLevel = PreferencesManager.DEFAULT_DYNAMIC_BG_GLASS,
        blurLevel = PreferencesManager.DEFAULT_DYNAMIC_BG_BLUR,
        refreshWidgetsNow = true
      )
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(R.string.settings_dynamic_bg_reset_toast),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }
  fun recordLibraryRecentSearch(query: String) {
    safeLaunch(notifyUser = false) { prefsManager.addLibraryRecentSearch(query) }
  }
  fun removeLibraryRecentSearch(query: String) {
    safeLaunch(notifyUser = false) { prefsManager.removeLibraryRecentSearch(query) }
  }
  fun clearLibraryRecentSearches() {
    safeLaunch(notifyUser = false) { prefsManager.clearLibraryRecentSearches() }
  }
  fun setReducedMotion(enabled: Boolean) { safeLaunch(notifyUser = false) { prefsManager.setReducedMotion(enabled) } }
  fun setLyricsAnimBoth(style: com.example.lyrics.LyricsAnimationStyle) {
    safeLaunch(notifyUser = false) {
      prefsManager.setLyricsAnimBoth(style.id)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        lyricsWidgetAnimStyle = style.id,
        refreshWidgetsNow = true
      )
    }
  }
  fun setLyricsAnimApp(style: com.example.lyrics.LyricsAnimationStyle) {
    safeLaunch(notifyUser = false) {
      prefsManager.setLyricsAnimApp(style.id)
    }
  }
  fun setLyricsAnimWidget(style: com.example.lyrics.LyricsAnimationStyle) {
    safeLaunch(notifyUser = false) {
      prefsManager.setLyricsAnimWidget(style.id)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        lyricsWidgetAnimStyle = style.id,
        refreshWidgetsNow = true
      )
    }
  }
  fun setKhmerLyricsFont(font: com.example.ui.theme.KhmerLyricsFont) {
    safeLaunch(notifyUser = false) {
      prefsManager.setKhmerLyricsFont(font.id)
      AurixWidgetController.syncAmbientGlowAndSettings(
        context = getApplication(),
        khmerLyricsFont = font.id,
        refreshWidgetsNow = true
      )
    }
  }
  fun setNavStyle(style: String) { safeLaunch(notifyUser = false) { prefsManager.setNavStyle(style) } }
  fun setNavGlassTheme(themeId: String) { safeLaunch(notifyUser = false) { prefsManager.setNavGlassTheme(themeId) } }
  fun setNavGlassBlur(blurPx: Float) { safeLaunch(notifyUser = false) { prefsManager.setNavGlassBlur(blurPx) } }
  fun setGlassSurfaceOpacity(opacity: Float) { safeLaunch(notifyUser = false) { prefsManager.setGlassSurfaceOpacity(opacity) } }
  fun setGlassStyle(styleId: String) { safeLaunch(notifyUser = false) { prefsManager.setGlassStyle(styleId) } }
  fun setGlassTint(tintId: String) { safeLaunch(notifyUser = false) { prefsManager.setGlassTint(tintId) } }
  fun resetLiquidGlassSurface() { safeLaunch(notifyUser = false) { prefsManager.resetLiquidGlassSurface() } }
  fun setAutoCleanYoutubeTitles(enabled: Boolean) { safeLaunch(notifyUser = false) { prefsManager.setAutoCleanYoutubeTitles(enabled) } }
  fun setNowPlayingVisualizerEnabled(enabled: Boolean) { safeLaunch(notifyUser = false) { prefsManager.setNowPlayingVisualizerEnabled(enabled) } }
  fun setOrbiCompanionTheme(themeId: String) { safeLaunch(notifyUser = false) { prefsManager.setOrbiCompanionTheme(themeId) } }
  fun setAutoMusicEnabled(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setAutoMusicEnabled(enabled)
      _autoMusicStatus.value = if (enabled) {
        "Auto Music active · Similar tracks, no repeats"
      } else {
        "Auto Music paused · Manual queue only"
      }
      if (enabled) {
        replenishAutoMusicQueueIfNeeded(seedSong = _rawCurrentSong.value)
      }
    }
  }
  fun setWidgetStyle(styleId: String) {
    safeLaunch(notifyUser = false) {
      val normalized = com.example.widget.WidgetStyle.fromId(styleId).id
      prefsManager.setWidgetStyle(normalized)
      AurixWidgetController.syncWidgetStyle(
        context = getApplication(),
        styleId = normalized,
        refreshWidgetsNow = true
      )
    }
  }
  fun setNowPlayingWidgetStyle(style: com.example.widget.NowPlayingWidgetStyle) {
    safeLaunch(notifyUser = false) {
      prefsManager.setNowPlayingWidgetStyle(style.id)
      AurixWidgetController.syncNowPlayingWidgetSettings(
        context = getApplication(),
        styleId = style.id,
        refreshWidgetsNow = true
      )
    }
  }
  fun setWidgetMatchSystemTheme(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setWidgetMatchSystemTheme(enabled)
      AurixWidgetController.syncNowPlayingWidgetSettings(
        context = getApplication(),
        matchSystemTheme = enabled,
        refreshWidgetsNow = true
      )
    }
  }
  fun setWidgetShowLikeButton(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setWidgetShowLikeButton(enabled)
      AurixWidgetController.syncNowPlayingWidgetSettings(
        context = getApplication(),
        showLikeButton = enabled,
        refreshWidgetsNow = true
      )
    }
  }
  fun setWidgetShowLyrics(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setWidgetShowLyrics(enabled)
      AurixWidgetController.syncNowPlayingWidgetSettings(
        context = getApplication(),
        showLyrics = enabled,
        refreshWidgetsNow = true
      )
    }
  }
  fun applyGlassStyleToAllWidgets(style: com.example.widget.WidgetGlassStyle) {
    safeLaunch(notifyUser = false) {
      val appCtx = getApplication<Application>()
      AurixWidgetController.setApplyStudioToAllWidgets(appCtx, false)
      com.example.widget.WidgetStyleStore.applyStyleToAllWidgets(appCtx, style)
      AurixWidgetController.updateWidgetPickerPreviews(appCtx, style)
      AurixWidgetController.refreshWidgetsBlocking(
        context = appCtx,
        refreshMusic = true,
        refreshLyrics = true,
        refreshCover = true,
        refreshMini = true,
        refreshNowPlaying = false,
        forceArtworkReload = false
      )
    }
  }
  fun setOnboardingCompleted(completed: Boolean) {
    _onboardingCompleted.value = completed
    prefsManager.setOnboardingCompletedSync(completed)
    safeLaunch(notifyUser = false) { prefsManager.setOnboardingCompleted(completed) }
  }
  fun setGithubOwner(owner: String) { safeLaunch(notifyUser = false) { prefsManager.setGithubOwner(owner) } }
  fun setGithubRepo(repo: String) { safeLaunch(notifyUser = false) { prefsManager.setGithubRepo(repo) } }

  fun setAutoPlayOnHeadphoneConnect(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setAutoPlayOnHeadphoneConnect(enabled)
    }
  }

  fun setFloatingMiniLyricsEnabled(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setFloatingMiniLyricsEnabled(enabled)
    }
  }

  fun setAutoLibraryCleanerEnabled(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setAutoLibraryCleanerEnabled(enabled)
    }
  }

  fun setPlayerSkin(skinId: String) {
    safeLaunch(notifyUser = false) {
      prefsManager.setPlayerSkin(skinId)
    }
  }

  fun setPlayerSkinSyncApp(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setPlayerSkinSyncApp(enabled)
    }
  }

  fun setPerformanceMode(enabled: Boolean) {
    safeLaunch(notifyUser = false) {
      prefsManager.setPerformanceMode(enabled)
    }
  }

  // ==================== A-B Loop & Vocal Practice Engine ====================

  fun setAbLoopPointA() {
    val songId = currentSong.value?.id ?: return
    val pos = getLivePlaybackPositionMs().coerceAtLeast(0L)
    val prev = _abLoopState.value
    val keepEnd = if (prev.songId == songId && prev.endMs != null && prev.endMs > pos + 500L) prev.endMs else null
    _abLoopState.value = AbLoopState(
      songId = songId,
      startMs = pos,
      endMs = keepEnd,
      active = keepEnd != null
    )
  }

  fun setAbLoopPointB() {
    val songId = currentSong.value?.id ?: return
    val pos = getLivePlaybackPositionMs().coerceAtLeast(0L)
    val prev = _abLoopState.value
    val start = if (prev.songId == songId && prev.startMs != null) prev.startMs else (pos - 5_000L).coerceAtLeast(0L)
    val end = pos.coerceAtLeast(start + 1_000L)
    _abLoopState.value = AbLoopState(
      songId = songId,
      startMs = start,
      endMs = end,
      active = true
    )
    seekTo(start)
  }

  fun toggleAbLoopQuick() {
    val songId = currentSong.value?.id ?: return
    val prev = _abLoopState.value
    when {
      prev.songId != songId || prev.startMs == null -> setAbLoopPointA()
      prev.endMs == null -> setAbLoopPointB()
      else -> clearAbLoop()
    }
  }

  fun nudgeAbLoopA(deltaMs: Long) {
    val prev = _abLoopState.value
    val start = prev.startMs ?: return
    val maxStart = (prev.endMs ?: _durationMs.value.coerceAtLeast(start + 1_000L)) - 500L
    val nextStart = (start + deltaMs).coerceIn(0L, maxStart.coerceAtLeast(0L))
    _abLoopState.value = prev.copy(startMs = nextStart)
  }

  fun nudgeAbLoopB(deltaMs: Long) {
    val prev = _abLoopState.value
    val start = prev.startMs ?: return
    val end = prev.endMs ?: return
    val total = _durationMs.value.coerceAtLeast(end + 1_000L)
    val nextEnd = (end + deltaMs).coerceIn(start + 500L, total)
    _abLoopState.value = prev.copy(endMs = nextEnd)
  }

  fun clearAbLoop() {
    _abLoopState.value = AbLoopState()
  }

  // ==================== .aurix Local Backup & Restore ====================

  fun clearBackupStatus() {
    _backupStatusMessage.value = null
  }

  fun exportBackupToUri(uri: android.net.Uri) {
    if (_backupBusy.value) return
    val appCtx = localizedAppContext()
    safeLaunch(errorTitle = "Backup Failed") {
      _backupBusy.value = true
      try {
        val summary = com.example.data.AurixBackupManager.exportToUri(
          context = appCtx,
          uri = uri,
          dao = dao,
          prefs = prefsManager
        )
        val msg = appCtx.getString(
          R.string.backup_export_success,
          summary.favoritesCount,
          summary.albumsCount,
          summary.customLyricsCount
        )
        _backupStatusMessage.value = msg
        withContext(Dispatchers.Main) {
          Toast.makeText(appCtx, msg, Toast.LENGTH_LONG).show()
        }
      } finally {
        _backupBusy.value = false
      }
    }
  }

  fun importBackupFromUri(uri: android.net.Uri) {
    if (_backupBusy.value) return
    val appCtx = localizedAppContext()
    safeLaunch(errorTitle = "Restore Failed") {
      _backupBusy.value = true
      try {
        val summary = com.example.data.AurixBackupManager.importFromUri(
          context = appCtx,
          uri = uri,
          dao = dao,
          prefs = prefsManager
        )
        val msg = appCtx.getString(
          R.string.backup_import_success,
          summary.favoritesCount,
          summary.albumsCount,
          summary.customLyricsCount
        )
        _backupStatusMessage.value = msg
        withContext(Dispatchers.Main) {
          Toast.makeText(appCtx, msg, Toast.LENGTH_LONG).show()
        }
      } finally {
        _backupBusy.value = false
      }
    }
  }

  // ==================== Library Multi-Select Batch Actions ====================

  fun playNextBatch(songs: List<Song>) {
    if (songs.isEmpty()) return
    songs.asReversed().forEach { playNext(it) }
    val appCtx = localizedAppContext()
    runCatching {
      Toast.makeText(
        appCtx,
        appCtx.getString(R.string.library_batch_queued_toast, songs.size),
        Toast.LENGTH_SHORT
      ).show()
    }
  }

  fun favoriteBatch(songs: List<Song>) {
    if (songs.isEmpty()) return
    safeLaunch(notifyUser = false) {
      val existingFavs = favorites.value.map { it.id }.toSet()
      songs.forEach { song ->
        if (song.id !in existingFavs) {
          toggleFavorite(song)
        }
      }
    }
  }

  fun removeSongsBatch(songs: List<Song>) {
    if (songs.isEmpty()) return
    songs.forEach { song ->
      if (song.source.equals("Local", true) || song.source.equals("Downloaded", true)) {
        deleteLocalSong(song)
      } else {
        hideSong(song)
      }
    }
  }

  private fun autoResumeOnHeadphoneConnected() {
    if (_isPlaying.value) return
    val current = _rawCurrentSong.value
    if (current != null && mediaController != null) {
      togglePlayPause()
      return
    }
    val fallbackQueue = when {
      recentlyPlayed.value.isNotEmpty() -> recentlyPlayed.value
      localSongs.value.isNotEmpty() -> localSongs.value
      favorites.value.isNotEmpty() -> favorites.value
      featuredTracks.value.isNotEmpty() -> featuredTracks.value
      else -> emptyList()
    }
    val targetSong = current ?: fallbackQueue.firstOrNull() ?: return
    playSong(targetSong, fallbackQueue.ifEmpty { listOf(targetSong) })
  }

  private suspend fun runStartupAutoLibraryClean() {
    kotlinx.coroutines.delay(1200L)
    val currentLocal = localSongs.value
    if (currentLocal.isEmpty()) return
    val report = com.example.data.LibraryCleanerEngine.scanLibrary(currentLocal)
    if (report.missingFileTracks.isNotEmpty()) {
      report.missingFileTracks.forEach { missingSong ->
        runCatching {
          dao.deleteLocalSong(missingSong.id)
          dao.deleteAlbumTracksForSong(missingSong.id)
        }
      }
    }
  }

  fun cleanLibraryFromReport(report: com.example.data.LibraryScanReport) {
    if (!report.hasIssues) return
    val appContext = localizedAppContext()
    val targets = (report.missingFileTracks + report.duplicateTracks).distinctBy { it.id }
    if (targets.isEmpty()) return
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        targets.forEach { song ->
          runCatching {
            SongDownloader.deleteAppManagedFileIfOwned(appContext, song.streamUrl)
            SongDownloader.deleteAppManagedFileIfOwned(appContext, song.artworkUrl)
            dao.deleteLocalSong(song.id)
            dao.deleteAlbumTracksForSong(song.id)
            dao.deleteLyricOffset(song.id)
          }
        }
      }
      val removedIds = targets.map { it.id }.toSet()
      _localDeletedOrAddedIds.value = _localDeletedOrAddedIds.value - removedIds
      _queue.value = _queue.value.filterNot { it.id in removedIds }
      runCatching {
        Toast.makeText(
          appContext,
          appContext.getString(
            R.string.library_cleaner_done_toast,
            report.duplicateTracks.size,
            report.missingFileTracks.size
          ),
          Toast.LENGTH_SHORT
        ).show()
      }
    }
  }

  fun setLyricsKhmerTranslationEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsManager.setLyricsKhmerTranslationEnabled(enabled)
    }
  }

  fun toggleLyricsKhmerTranslation() {
    setLyricsKhmerTranslationEnabled(!lyricsKhmerTranslationEnabled.value)
  }

  fun retryLyricsKhmerTranslation() {
    khmerTranslationRetryTrigger.value = khmerTranslationRetryTrigger.value + 1
  }

  override fun onCleared() {
    val flush = playSessionTracker.clearSession()
    if (flush != null) {
      runCatching {
        kotlinx.coroutines.runBlocking(Dispatchers.IO) {
          analyticsRepository.updatePlayLogDuration(flush.playLogId, flush.listenedDurationMs)
        }
      }
    }
    super.onCleared()
    runCatching { fastPreviewController.release() }
    runCatching { AudioOutputRouter.stop(getApplication()) }
    runCatching { mediaController?.removeListener(playerListener) }
    runCatching { controllerFuture?.let { MediaController.releaseFuture(it) } }
  }
}

data class LyricsKhmerTranslationState(
  val enabled: Boolean = false,
  val isLoading: Boolean = false,
  val translationsByLineIndex: Map<Int, String> = emptyMap(),
  val translationsByOriginalLine: Map<String, String> = emptyMap(),
  val showFirebaseNotice: Boolean = false,
  val allLinesAlreadyKhmer: Boolean = false,
  val translationFailed: Boolean = false
)

data class AbLoopState(
  val songId: String? = null,
  val startMs: Long? = null,
  val endMs: Long? = null,
  val active: Boolean = false
) {
  val hasStartOnly: Boolean get() = startMs != null && endMs == null
  val isLooping: Boolean get() = active && startMs != null && endMs != null && endMs > startMs
}

