package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LocaleHelper
import com.example.R
import com.example.data.UpdateStage
import com.example.model.YoutubeFormatSheetState
import com.example.recommendation.MoodCategory
import com.example.ui.glass.AurixLiquidGlassConfig
import com.example.ui.glass.LocalAurixCrystalShimmerPhase
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixOverlayHazeState
import com.example.ui.glass.LocalAurixReducedMotion
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.theme.*
import com.example.viewmodel.AurixViewModel
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.LocalHazeStyle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import dev.chrisbanes.haze.haze

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
  object Home : Screen("home", "Home", Icons.Outlined.Home)
  object Search : Screen("search", "Search", Icons.Outlined.Search)
  object Library : Screen("library", "Library", Icons.Outlined.Folder)
  object Settings : Screen("settings", "Settings", Icons.Outlined.Settings)
  object Album : Screen("album", "Album", Icons.Outlined.Folder)
  object Insights : Screen("insights", "Insights", Icons.Outlined.Home)
  data class PlaylistDetail(val key: String) : Screen("playlist_$key", "Playlist", Icons.Outlined.Home)
  data class ArtistDetail(val artistName: String) : Screen("artist_$artistName", "Artist", Icons.Outlined.Home)
}

private val AurixEase = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f)

@Composable
fun AurixApp(viewModel: AurixViewModel) {
  val currentLanguage by viewModel.language.collectAsStateWithLifecycle()
  val baseContext = LocalContext.current
  val baseConfig = LocalConfiguration.current
  val localizedConfig = remember(baseConfig, baseConfig.uiMode, currentLanguage) {
    LocaleHelper.localizedConfiguration(baseConfig, currentLanguage)
  }
  val localizedContext = remember(baseContext, localizedConfig, baseConfig.uiMode, currentLanguage) {
    LocaleHelper.wrapActivityContext(baseContext, localizedConfig, currentLanguage)
  }

  CompositionLocalProvider(
    LocalConfiguration provides localizedConfig,
    LocalContext provides localizedContext
  ) {
    AurixAppContent(viewModel = viewModel, currentLanguage = currentLanguage)
  }
}

@Composable
private fun AurixAppContent(
  viewModel: AurixViewModel,
  currentLanguage: String
) {
  val isAppInitialized by viewModel.isAppInitialized.collectAsStateWithLifecycle()
  val launchSplashDismissed by viewModel.launchSplashDismissed.collectAsStateWithLifecycle()
  val onboardingCompleted by viewModel.onboardingCompleted.collectAsStateWithLifecycle()

  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val accentHex by viewModel.accentColorHex.collectAsStateWithLifecycle()
  val dynamicAlbumTheme by viewModel.dynamicAlbumTheme.collectAsStateWithLifecycle()
  val currentSongForTheme by viewModel.currentSong.collectAsStateWithLifecycle()
  val dynamicBg by viewModel.dynamicBg.collectAsStateWithLifecycle()
  val reducedMotion by viewModel.reducedMotion.collectAsStateWithLifecycle()
  val appError by viewModel.appError.collectAsStateWithLifecycle()
  val hostContext = LocalContext.current

  val systemDark = isSystemInDarkTheme()
  val amoledTheme = themeMode == "amoled"
  val darkTheme = when (themeMode) {
    "light" -> false
    "dark", "amoled" -> true
    else -> systemDark
  }
  val view = LocalView.current
  if (!view.isInEditMode) {
    SideEffect {
      runCatching {
        var ctx: Context? = view.context
        var activity: Activity? = null
        while (ctx is ContextWrapper) {
          if (ctx is Activity) {
            activity = ctx
            break
          }
          ctx = ctx.baseContext
        }
        val window = activity?.window
        if (window != null) {
          val controller = WindowCompat.getInsetsController(window, view)
          controller.isAppearanceLightStatusBars = !darkTheme
          controller.isAppearanceLightNavigationBars = !darkTheme
        }
      }
    }
  }
  val accentColor = parseHexColor(accentHex, darkTheme)
  val albumDynamicPalette = rememberAlbumDynamicPalette(
    song = currentSongForTheme,
    enabled = dynamicAlbumTheme,
    fallbackAccent = accentColor
  )
  val activeDynamicPalette = if (dynamicAlbumTheme && currentSongForTheme != null) albumDynamicPalette else null

  AurixTheme(
    darkTheme = darkTheme,
    amoledTheme = amoledTheme,
    accentColor = accentColor,
    dynamicPalette = activeDynamicPalette,
    reducedMotion = reducedMotion
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
    ) {
      var onboardingSessionActive by remember { mutableStateOf(false) }
      var onboardingGateEvaluated by remember { mutableStateOf(false) }
      var onboardingRevealingHome by remember { mutableStateOf(false) }
      LaunchedEffect(isAppInitialized) {
        if (isAppInitialized && !onboardingGateEvaluated) {
          onboardingGateEvaluated = true
          if (!onboardingCompleted) {
            onboardingSessionActive = true
          }
        }
      }

      val showOnboardingOverlay = isAppInitialized && (onboardingSessionActive || !onboardingCompleted)
      val showMainShell = isAppInitialized && (!showOnboardingOverlay || onboardingRevealingHome)
      val homeRevealVisible = !showOnboardingOverlay || onboardingRevealingHome
      val homeRevealScaleState = animateFloatAsState(
        targetValue = if (homeRevealVisible) 1f else 0.965f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 480, easing = AurixEase),
        label = "home_reveal_scale"
      )
      val homeRevealAlphaState = animateFloatAsState(
        targetValue = if (homeRevealVisible) 1f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 440, easing = AurixEase),
        label = "home_reveal_alpha"
      )
      val homeRevealOffsetYState = animateFloatAsState(
        targetValue = if (homeRevealVisible) 0f else 18f,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 480, easing = AurixEase),
        label = "home_reveal_offset_y"
      )

      if (!isAppInitialized) {
        Box(modifier = Modifier.fillMaxSize())
      } else {
        if (showMainShell) {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .graphicsLayer {
                val s = homeRevealScaleState.value
                scaleX = s
                scaleY = s
                alpha = homeRevealAlphaState.value
                translationY = homeRevealOffsetYState.value * density
              }
          ) {
            AurixMainShell(
              viewModel = viewModel,
              currentLanguage = currentLanguage,
              launchSplashDismissed = launchSplashDismissed,
              dynamicBg = dynamicBg,
              reducedMotion = reducedMotion,
              darkTheme = darkTheme,
              amoledTheme = amoledTheme,
              dynamicAlbumTheme = dynamicAlbumTheme,
              albumDynamicPalette = activeDynamicPalette
            )
          }
        }

        if (showOnboardingOverlay) {
          val onboardingDim by viewModel.dynamicBgDim.collectAsStateWithLifecycle()
          val onboardingLocalSongs by viewModel.localSongs.collectAsStateWithLifecycle()
          val onboardingFavorites by viewModel.favorites.collectAsStateWithLifecycle()
          val onboardingFavoriteIds = remember(onboardingFavorites) { onboardingFavorites.map { it.id }.toSet() }
          val onboardingLyrics by viewModel.lyrics.collectAsStateWithLifecycle()
          OnboardingScreen(
            currentLanguage = currentLanguage,
            initialAccentHex = accentHex,
            initialDynamicBg = dynamicBg,
            initialDynamicBgDim = onboardingDim,
            localSongs = onboardingLocalSongs,
            favoriteIds = onboardingFavoriteIds,
            liveLyricsResult = onboardingLyrics,
            reducedMotion = reducedMotion,
            onLanguageChanged = { viewModel.setLanguage(it) },
            onAccentColorChanged = { viewModel.setAccentColor(it) },
            onBackdropChanged = { preset ->
              viewModel.setDynamicBg(preset.dynamicBgEnabled)
              viewModel.setDynamicBgBlur(preset.blurDp)
              viewModel.setDynamicBgDim(preset.dimLevel)
            },
            onSetFavorite = { song, loved -> viewModel.setFavorite(song, loved) },
            onToggleFavorite = { song -> viewModel.toggleFavorite(song) },
            onRevealAppUnderneath = { onboardingRevealingHome = true },
            onFinished = {
              viewModel.setOnboardingCompleted(true)
              onboardingSessionActive = false
              onboardingRevealingHome = false
            }
          )
        }
      }

      if (!launchSplashDismissed) {
        AurixLaunchOverlay(
          isAppInitialized = isAppInitialized,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          onDismissed = { viewModel.markLaunchSplashShown() }
        )
      }

      val activeError = appError
      if (activeError != null) {
        AlertDialog(
          onDismissRequest = { viewModel.dismissAppError() },
          modifier = Modifier.testTag("app_error_dialog"),
          icon = {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.error
            )
          },
          title = {
            Text(activeError.title.ifBlank { stringResource(R.string.error_dialog_default_title) })
          },
          text = {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 260.dp)
                .verticalScroll(rememberScrollState()),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = activeError.message,
                style = MaterialTheme.typography.bodyMedium
              )
              val detailsText = activeError.details
              if (!detailsText.isNullOrBlank()) {
                Surface(
                  color = MaterialTheme.colorScheme.surfaceVariant,
                  shape = RoundedCornerShape(10.dp)
                ) {
                  SelectionContainer {
                    Text(
                      text = detailsText,
                      style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                      ),
                      modifier = Modifier.padding(10.dp)
                    )
                  }
                }
              }
            }
          },
          dismissButton = {
            val detailsText = activeError.details
            if (!detailsText.isNullOrBlank()) {
              TextButton(
                onClick = {
                  runCatching {
                    val clipboard = hostContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val copyPayload = "${activeError.title}\n${activeError.message}\n$detailsText"
                    clipboard?.setPrimaryClip(ClipData.newPlainText("AURIX Error", copyPayload))
                    Toast.makeText(
                      hostContext,
                      hostContext.getString(R.string.error_dialog_copied),
                      Toast.LENGTH_SHORT
                    ).show()
                  }
                },
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("app_error_copy_button")
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.error_dialog_copy))
              }
            }
          },
          confirmButton = {
            Button(
              onClick = { viewModel.dismissAppError() },
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("app_error_dismiss_button")
            ) {
              Text(stringResource(R.string.error_dialog_dismiss))
            }
          }
        )
      }
    }
  }
}

@Composable
private fun AurixMainShell(
  viewModel: AurixViewModel,
  currentLanguage: String,
  launchSplashDismissed: Boolean,
  dynamicBg: Boolean,
  reducedMotion: Boolean,
  darkTheme: Boolean,
  amoledTheme: Boolean,
  dynamicAlbumTheme: Boolean,
  albumDynamicPalette: AlbumDynamicPalette?
) {
  var currentScreen by remember { mutableStateOf<Screen>(Screen.Home) }
  var libraryTab by remember { mutableIntStateOf(0) }
  var showNowPlaying by remember { mutableStateOf(false) }
  var nowPlayingInitialShowLyrics by remember { mutableStateOf(false) }
  var nowPlayingOpenViewTrigger by remember { mutableIntStateOf(0) }
  val context = LocalContext.current

  val searchMode by viewModel.searchMode.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val youtubeUrl by viewModel.youtubeUrl.collectAsStateWithLifecycle()
  val youtubeAnalysis by viewModel.youtubeAnalysis.collectAsStateWithLifecycle()
  val youtubePlaylist by viewModel.youtubePlaylist.collectAsStateWithLifecycle()
  val selectedYoutubeFormatId by viewModel.selectedYoutubeFormatId.collectAsStateWithLifecycle()
  val youtubeDownloadState by viewModel.youtubeDownloadState.collectAsStateWithLifecycle()
  val isAnalyzingYoutube by viewModel.isAnalyzingYoutube.collectAsStateWithLifecycle()
  val youtubeError by viewModel.youtubeError.collectAsStateWithLifecycle()
  val resolvingSongId by viewModel.resolvingSongId.collectAsStateWithLifecycle()
  val formatSheetState by viewModel.formatSheetState.collectAsStateWithLifecycle()

  val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
  val logoState by viewModel.logoState.collectAsStateWithLifecycle()
  val showWhatsNewSheet by viewModel.showWhatsNewSheet.collectAsStateWithLifecycle()
  val songDownloadProgress by viewModel.songDownloadProgress.collectAsStateWithLifecycle()
  val downloadedSongIds by viewModel.downloadedSongIds.collectAsStateWithLifecycle()
  val githubOwner by viewModel.githubOwner.collectAsStateWithLifecycle()
  val githubRepo by viewModel.githubRepo.collectAsStateWithLifecycle()
  val lyricsAnimId by viewModel.lyricsAnim.collectAsStateWithLifecycle()
  val lyricsWidgetAnimId by viewModel.lyricsWidgetAnim.collectAsStateWithLifecycle()
  val khmerLyricsFontId by viewModel.khmerLyricsFont.collectAsStateWithLifecycle()
  val appLyricsAnimStyle = remember(lyricsAnimId) {
    com.example.lyrics.LyricsAnimationStyle.fromId(lyricsAnimId)
  }
  val widgetLyricsAnimStyle = remember(lyricsWidgetAnimId) {
    com.example.lyrics.LyricsAnimationStyle.fromId(lyricsWidgetAnimId)
  }
  val khmerLyricsFont = remember(khmerLyricsFontId) {
    com.example.ui.theme.KhmerLyricsFont.fromId(khmerLyricsFontId)
  }
  val lyricsKhmerTranslationState by viewModel.lyricsKhmerTranslationState.collectAsStateWithLifecycle()

  val featuredTracks by viewModel.featuredTracks.collectAsStateWithLifecycle()
  val isLoadingFeatured by viewModel.isLoadingFeatured.collectAsStateWithLifecycle()
  val featuredError by viewModel.featuredError.collectAsStateWithLifecycle()
  val popularYoutubeSongs by viewModel.popularYoutubeSongs.collectAsStateWithLifecycle()
  val tiktokViralNewPipeSongs by viewModel.tiktokViralNewPipeSongs.collectAsStateWithLifecycle()
  val isLoadingTiktokViralNewPipe by viewModel.isLoadingTiktokViralNewPipe.collectAsStateWithLifecycle()
  val selectedDailyFeed by viewModel.selectedDailyFeed.collectAsStateWithLifecycle()
  val dailyUpdatedLabel by viewModel.dailyUpdatedLabel.collectAsStateWithLifecycle()
  val dailyUpdatedJustNow by viewModel.dailyUpdatedJustNow.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
  val searchError by viewModel.searchError.collectAsStateWithLifecycle()
  val searchUiState by viewModel.searchUiState.collectAsStateWithLifecycle()

  val localSongs by viewModel.localSongs.collectAsStateWithLifecycle()
  val favorites by viewModel.favorites.collectAsStateWithLifecycle()
  val recentlyPlayed by viewModel.recentlyPlayed.collectAsStateWithLifecycle()
  val currentSong by viewModel.currentSong.collectAsStateWithLifecycle()
  val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
  val durationMs by viewModel.durationMs.collectAsStateWithLifecycle()
  val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
  val lyricOffsetMs by viewModel.lyricOffsetMs.collectAsStateWithLifecycle()
  val shuffleEnabled by viewModel.shuffleEnabled.collectAsStateWithLifecycle()
  val repeatEnabled by viewModel.repeatEnabled.collectAsStateWithLifecycle()
  val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
  val sleepMinutes by viewModel.sleepMinutes.collectAsStateWithLifecycle()
  val sleepRemainingSeconds by viewModel.sleepRemainingSeconds.collectAsStateWithLifecycle()
  val sleepEndOfTrack by viewModel.sleepEndOfTrack.collectAsStateWithLifecycle()
  val queue by viewModel.queue.collectAsStateWithLifecycle()

  val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
  val accentHex by viewModel.accentColorHex.collectAsStateWithLifecycle()
  val verifiedLyricsIds by viewModel.verifiedLyricsIds.collectAsStateWithLifecycle()
  val isFindingLocalCovers by viewModel.isFindingLocalCovers.collectAsStateWithLifecycle()
  val localCoverSearchProgress by viewModel.localCoverSearchProgress.collectAsStateWithLifecycle()
  val isBatchDownloadingLyrics by viewModel.isBatchDownloadingLyrics.collectAsStateWithLifecycle()
  val batchLyricsProgress by viewModel.batchLyricsProgress.collectAsStateWithLifecycle()
  val equalizerState by viewModel.equalizerState.collectAsStateWithLifecycle()
  val crossfadeSettings by viewModel.crossfadeSettings.collectAsStateWithLifecycle()
  val fastPreviewState by viewModel.fastPreviewState.collectAsStateWithLifecycle()
  val hiddenSongIds by viewModel.hiddenSongIds.collectAsStateWithLifecycle()
  val blockedArtists by viewModel.blockedArtists.collectAsStateWithLifecycle()
  val albumTracks by viewModel.albumTracks.collectAsStateWithLifecycle()
  val activeAlbumInfo by viewModel.activeAlbumInfo.collectAsStateWithLifecycle()
  val libraryAlbums by viewModel.libraryAlbums.collectAsStateWithLifecycle()
  val allSongsForAlbumPicker by viewModel.allSongsForAlbumPicker.collectAsStateWithLifecycle()
  val isAlbumAddedToLibrary by viewModel.isAlbumAddedToLibrary.collectAsStateWithLifecycle()
  val isAlbumDownloaded by viewModel.isAlbumDownloaded.collectAsStateWithLifecycle()
  var albumDetailSong by remember { mutableStateOf<com.example.model.Song?>(null) }
  var songForAlbumPicker by remember { mutableStateOf<com.example.model.Song?>(null) }
  var showDownloadQueueSheet by remember { mutableStateOf(false) }
  var showCustomLyricsEditor by remember { mutableStateOf(false) }
  var showWidgetCustomizer by remember { mutableStateOf(false) }
  var showOrbiCompanionSheet by remember { mutableStateOf(false) }
  var showMonthlyRecapStory by remember { mutableStateOf(false) }
  var showMediaOutputSheet by remember { mutableStateOf(false) }
  var showEqualizerFromIsland by remember { mutableStateOf(false) }
  var showStudioHub by remember { mutableStateOf(false) }
  var showShareLyricsFromStudio by remember { mutableStateOf(false) }
  var pcDesktopModeOverride by remember { mutableStateOf<Boolean?>(null) }
  var editingTrackInfoSong by remember { mutableStateOf<com.example.model.Song?>(null) }
  var showOfficialCoverFinderSheet by remember { mutableStateOf(false) }
  var officialCoverFinderSingleSong by remember { mutableStateOf<com.example.model.Song?>(null) }
  var officialCoverFinderPreselectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  val performanceMode by viewModel.performanceMode.collectAsStateWithLifecycle()
  val miniPlayerFreeScrollEnabled by viewModel.miniPlayerFreeScrollEnabled.collectAsStateWithLifecycle()
  val dismissedPlayerSnapshot by viewModel.dismissedPlayerSnapshot.collectAsStateWithLifecycle()
  LaunchedEffect(dismissedPlayerSnapshot?.song?.id) {
    if (dismissedPlayerSnapshot != null) {
      delay(4200L)
      viewModel.clearDismissedPlayerBanner()
    }
  }
  val abLoopState by viewModel.abLoopState.collectAsStateWithLifecycle()
  val monthlyRecap by viewModel.monthlyRecap.collectAsStateWithLifecycle()
  val audioOutputInfo by viewModel.audioOutputInfo.collectAsStateWithLifecycle()
  val connectedAudioDevices by viewModel.connectedAudioDevices.collectAsStateWithLifecycle()
  val sleepTimerFadeOut by viewModel.sleepTimerFadeOut.collectAsStateWithLifecycle()
  val downloadWifiOnly by viewModel.downloadWifiOnly.collectAsStateWithLifecycle()
  val downloadStorageCapMb by viewModel.downloadStorageCapMb.collectAsStateWithLifecycle()
  val trackOverrides by viewModel.trackOverrides.collectAsStateWithLifecycle()
  val smartPlaylists by viewModel.smartPlaylists.collectAsStateWithLifecycle()
  val artistPageState by viewModel.artistPageState.collectAsStateWithLifecycle()
  val pinnedAlbumIds by viewModel.pinnedAlbumIds.collectAsStateWithLifecycle()
  val pinnedSmartPlaylistIds by viewModel.pinnedSmartPlaylistIds.collectAsStateWithLifecycle()
  val libraryTrackSortOrder by viewModel.libraryTrackSortOrder.collectAsStateWithLifecycle()
  val libraryAlbumSortOrder by viewModel.libraryAlbumSortOrder.collectAsStateWithLifecycle()
  val playCountBySongId by viewModel.playCountBySongId.collectAsStateWithLifecycle()
  val batchTagProgress by viewModel.batchTagProgress.collectAsStateWithLifecycle()
  var batchTagSongs by remember { mutableStateOf<List<com.example.model.Song>?>(null) }
  var showSmartRuleBuilder by remember { mutableStateOf(false) }
  var orbiMoodOverride by remember { mutableStateOf<OrbiMood?>(null) }
  var isLibraryCreateAlbumOpen by remember { mutableStateOf(false) }
  val developerModeUnlocked by viewModel.developerModeUnlocked.collectAsStateWithLifecycle()
  val developerModeEnabled by viewModel.developerModeEnabled.collectAsStateWithLifecycle()
  val widgetCustomizerConfig by viewModel.widgetCustomizerConfig.collectAsStateWithLifecycle()
  val orbiThemeId by viewModel.orbiCompanionTheme.collectAsStateWithLifecycle()
  val autoMusicEnabled by viewModel.autoMusicEnabled.collectAsStateWithLifecycle()
  val autoMusicStatus by viewModel.autoMusicStatus.collectAsStateWithLifecycle()
  val isGeneratingAutoQueue by viewModel.isGeneratingAutoQueue.collectAsStateWithLifecycle()
  val widgetStyleId by viewModel.widgetStyle.collectAsStateWithLifecycle()
  val nowPlayingWidgetStyleId by viewModel.nowPlayingWidgetStyle.collectAsStateWithLifecycle()
  val widgetMatchSystemTheme by viewModel.widgetMatchSystemTheme.collectAsStateWithLifecycle()
  val widgetShowLikeButton by viewModel.widgetShowLikeButton.collectAsStateWithLifecycle()
  val widgetShowLyrics by viewModel.widgetShowLyrics.collectAsStateWithLifecycle()
  val autoPlayOnHeadphoneConnect by viewModel.autoPlayOnHeadphoneConnect.collectAsStateWithLifecycle()
  val floatingMiniLyricsEnabled by viewModel.floatingMiniLyricsEnabled.collectAsStateWithLifecycle()
  val autoLibraryCleanerEnabled by viewModel.autoLibraryCleanerEnabled.collectAsStateWithLifecycle()
  val playerSkinId by viewModel.playerSkin.collectAsStateWithLifecycle()
  val playerSkinSyncApp by viewModel.playerSkinSyncApp.collectAsStateWithLifecycle()
  val activeWidgetStyle = remember(widgetStyleId) { com.example.widget.WidgetStyle.fromId(widgetStyleId) }
  val activeNowPlayingWidgetStyle = remember(nowPlayingWidgetStyleId) {
    com.example.widget.NowPlayingWidgetStyle.fromId(nowPlayingWidgetStyleId)
  }
  val allCustomLyrics by viewModel.allCustomLyrics.collectAsStateWithLifecycle()
  val customLyricsDraftCount by viewModel.customLyricsDraftCount.collectAsStateWithLifecycle()
  val downloadQueueItems by viewModel.downloadQueueItems.collectAsStateWithLifecycle()
  val playlistSelectionMode by viewModel.playlistSelectionMode.collectAsStateWithLifecycle()
  val selectedPlaylistTrackIds by viewModel.selectedPlaylistTrackIds.collectAsStateWithLifecycle()
  val autoCleanYoutubeTitles by viewModel.autoCleanYoutubeTitles.collectAsStateWithLifecycle()
  val nowPlayingVisualizerEnabled by viewModel.nowPlayingVisualizerEnabled.collectAsStateWithLifecycle()
  val navGlassTheme by viewModel.navGlassTheme.collectAsStateWithLifecycle()
  val navGlassBlur by viewModel.navGlassBlur.collectAsStateWithLifecycle()
  val glassSurfaceOpacity by viewModel.glassSurfaceOpacity.collectAsStateWithLifecycle()
  val glassStyle by viewModel.glassStyle.collectAsStateWithLifecycle()
  val glassTint by viewModel.glassTint.collectAsStateWithLifecycle()
  val smartRecommendations by viewModel.smartRecommendations.collectAsStateWithLifecycle()
  val moodFlowEnabled by viewModel.moodFlowEnabled.collectAsStateWithLifecycle()
  val moodFlowCurrentPick by viewModel.moodFlowCurrentPick.collectAsStateWithLifecycle()
  val discoverWeekly by viewModel.discoverWeekly.collectAsStateWithLifecycle()
  val moodPlaylists by viewModel.moodPlaylists.collectAsStateWithLifecycle()
  val musicDna by viewModel.musicDna.collectAsStateWithLifecycle()
  val mostPlayedFilter by viewModel.mostPlayedFilter.collectAsStateWithLifecycle()
  val mostPlayed by viewModel.mostPlayed.collectAsStateWithLifecycle()
  val trendingTracks by viewModel.trendingTracks.collectAsStateWithLifecycle()
  val risingArtists by viewModel.risingArtists.collectAsStateWithLifecycle()
  val artistMixes by viewModel.artistMixes.collectAsStateWithLifecycle()
  val myMixes by viewModel.myMixes.collectAsStateWithLifecycle()
  val dailyDiscovery by viewModel.dailyDiscovery.collectAsStateWithLifecycle()
  val favoritesMix by viewModel.favoritesMix.collectAsStateWithLifecycle()
  val newForYouItems by viewModel.newForYouItems.collectAsStateWithLifecycle()
  val recentPlayEntries by viewModel.recentPlayEntries.collectAsStateWithLifecycle()
  val recentlyAddedSongs by viewModel.recentlyAddedSongs.collectAsStateWithLifecycle()
  val dynamicBgDim by viewModel.dynamicBgDim.collectAsStateWithLifecycle()
  val dynamicBgGlass by viewModel.dynamicBgGlass.collectAsStateWithLifecycle()
  val dynamicBgBlur by viewModel.dynamicBgBlur.collectAsStateWithLifecycle()
  val libraryRecentSearches by viewModel.libraryRecentSearches.collectAsStateWithLifecycle()

  val isNowPlayingOpen = showNowPlaying && currentSong != null
  val pendingNotificationNav by viewModel.pendingNotificationNav.collectAsStateWithLifecycle()

  val activeOrbiTheme = remember(orbiThemeId) { OrbiCompanionTheme.fromId(orbiThemeId) }
  val autoOrbiMood = remember(currentSong, isPlaying, sleepMinutes, sleepEndOfTrack) {
    resolveOrbiMood(
      song = currentSong,
      isPlaying = isPlaying,
      sleepTimerActive = sleepMinutes > 0 || sleepEndOfTrack
    )
  }
  val effectiveOrbiMood = orbiMoodOverride ?: autoOrbiMood
  val orbiTotalPlays = remember(musicDna, recentPlayEntries, recentlyPlayed) {
    maxOf(musicDna.totalQualifiedPlays, recentPlayEntries.size, recentlyPlayed.size)
  }
  val orbiTopVibeLabel = remember(musicDna) {
    musicDna.moodDistribution.firstOrNull()?.mood
      ?: musicDna.topGenres.firstOrNull()?.genre
      ?: "AURIX"
  }
  val orbiMilestoneBadges = remember(musicDna, favorites, recentlyPlayed, recentPlayEntries, orbiTotalPlays) {
    val uniqueArtists = maxOf(
      musicDna.favoriteArtists.size,
      (recentlyPlayed + favorites)
        .map { it.artist.trim().lowercase() }
        .filter { it.isNotBlank() }
        .distinct()
        .size
    )
    val dominantSignal = musicDna.moodDistribution.firstOrNull()?.mood
      ?: musicDna.topGenres.firstOrNull()?.genre
      ?: ""
    computeOrbiMilestoneBadges(
      totalPlays = orbiTotalPlays,
      favoritesCount = favorites.size,
      uniqueArtistsCount = uniqueArtists,
      dominantMoodOrGenre = dominantSignal
    )
  }

  LaunchedEffect(pendingNotificationNav, currentSong) {
    val nav = pendingNotificationNav ?: return@LaunchedEffect
    when (nav.screenRoute) {
      com.example.data.AppNotificationHelper.SCREEN_SETTINGS -> {
        currentScreen = Screen.Settings
        showNowPlaying = false
      }
      com.example.data.AppNotificationHelper.SCREEN_LIBRARY -> {
        libraryTab = nav.libraryTab
        currentScreen = Screen.Library
        showNowPlaying = false
      }
      com.example.data.AppNotificationHelper.SCREEN_NOW_PLAYING_PLAYER -> {
        nowPlayingInitialShowLyrics = false
        nowPlayingOpenViewTrigger++
        if (currentSong != null) {
          showNowPlaying = true
        }
      }
      com.example.data.AppNotificationHelper.SCREEN_NOW_PLAYING_LYRICS -> {
        nowPlayingInitialShowLyrics = true
        nowPlayingOpenViewTrigger++
        if (currentSong != null) {
          showNowPlaying = true
        }
      }
      com.example.data.AppNotificationHelper.SCREEN_WIDGET_CUSTOMIZER -> {
        currentScreen = Screen.Settings
        showNowPlaying = false
        showWidgetCustomizer = true
      }
      "search_link_import" -> {
        currentScreen = Screen.Search
        showNowPlaying = false
      }
      else -> {
        showNowPlaying = false
      }
    }
    viewModel.consumeNotificationNav()
  }

  // Request runtime notification permission once on Android 13+ so update alerts & background downloads show notifications
  var askedNotificationPermission by remember { mutableStateOf(false) }
  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { }
  LaunchedEffect(launchSplashDismissed, currentSong != null, songDownloadProgress.isNotEmpty()) {
    if (
      (launchSplashDismissed || currentSong != null || songDownloadProgress.isNotEmpty()) &&
      !askedNotificationPermission &&
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    ) {
      askedNotificationPermission = true
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  // Automatically refresh recommendations on new day and notify UpdateManager on resume
  val lifecycleOwner = LocalLifecycleOwner.current
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDailyFeedIfNewDay()
        viewModel.onUpdateHostResumed()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  var albumReturnScreen by remember { mutableStateOf<Screen>(Screen.Library) }
  var artistReturnScreen by remember { mutableStateOf<Screen>(Screen.Library) }
  val openArtistPage: (String) -> Unit = { rawName ->
    val cleaned = rawName.trim()
    if (cleaned.isNotEmpty()) {
      if (currentScreen !is Screen.ArtistDetail) {
        artistReturnScreen = currentScreen
      }
      viewModel.openArtistPage(cleaned)
      currentScreen = Screen.ArtistDetail(cleaned)
    }
  }

  // System Back returns cleanly to Home (or previous origin screen from Album / Artist)
  BackHandler(enabled = currentScreen != Screen.Home && !isNowPlayingOpen) {
    currentScreen = when (currentScreen) {
      is Screen.Album -> albumReturnScreen
      is Screen.ArtistDetail -> artistReturnScreen
      else -> Screen.Home
    }
  }

  // Keep transition animation states un-delegated and read ONLY inside graphicsLayer
  // so opening/closing NowPlayingSheet causes 0 root recompositions at 120Hz.
  val miniExpandDragProgressState = remember { mutableFloatStateOf(0f) }
  val pageScaleState = animateFloatAsState(
    targetValue = if (isNowPlayingOpen) 0.94f else 1.0f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 380f),
    label = "page_scale"
  )
  val pageAlphaState = animateFloatAsState(
    targetValue = if (isNowPlayingOpen) 0.50f else 1.0f,
    animationSpec = if (reducedMotion) snap() else tween(260, easing = AurixEase),
    label = "page_alpha"
  )
  val pageCornerRadiusState = animateDpAsState(
    targetValue = if (isNowPlayingOpen) 28.dp else 0.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 380f),
    label = "page_corner"
  )

  var retainedSheetSong by remember { mutableStateOf(currentSong) }
  if (currentSong != null) {
    retainedSheetSong = currentSong
  }

  val dynamicBgCustomization = remember(dynamicBgDim, dynamicBgGlass, dynamicBgBlur) {
    DynamicBgCustomization(
      dimLevel = dynamicBgDim,
      glassLevel = dynamicBgGlass,
      blurRadiusDp = dynamicBgBlur
    )
  }

  val effectiveReducedMotion = reducedMotion || performanceMode
  var miniArtworkRect by remember { mutableStateOf<Rect?>(null) }
  val coverMorphProgress = remember { Animatable(if (isNowPlayingOpen) 1f else 0f) }
  var coverMorphActive by remember { mutableStateOf(false) }
  var previousOpenForMorph by remember { mutableStateOf(isNowPlayingOpen) }
  LaunchedEffect(isNowPlayingOpen, effectiveReducedMotion) {
    if (isNowPlayingOpen != previousOpenForMorph) {
      previousOpenForMorph = isNowPlayingOpen
      if (effectiveReducedMotion) {
        coverMorphActive = false
        coverMorphProgress.snapTo(if (isNowPlayingOpen) 1f else 0f)
      } else {
        coverMorphActive = true
        try {
          coverMorphProgress.animateTo(
            targetValue = if (isNowPlayingOpen) 1f else 0f,
            animationSpec = if (isNowPlayingOpen) {
              spring(dampingRatio = 0.84f, stiffness = 380f)
            } else {
              spring(dampingRatio = 0.88f, stiffness = 420f)
            }
          )
        } finally {
          coverMorphActive = false
        }
      }
    }
  }
  val effectiveGlassBlur = if (performanceMode) 0f else navGlassBlur
  val effectiveGlassOpacity = if (performanceMode) glassSurfaceOpacity.coerceAtLeast(0.46f) else glassSurfaceOpacity

  val dockHazeState = remember { HazeState() }
  val hazeBgColor = if (amoledTheme) Color.Black else MaterialTheme.colorScheme.background
  val liquidGlassConfig = remember(effectiveGlassBlur, effectiveGlassOpacity, glassStyle, glassTint) {
    AurixLiquidGlassConfig(
      blurRadiusDp = effectiveGlassBlur,
      surfaceOpacity = effectiveGlassOpacity,
      glassStyleId = glassStyle,
      glassTintId = glassTint
    )
  }
  val appHazeStyle = remember(darkTheme, hazeBgColor, effectiveGlassBlur) {
    aurixGlassHazeStyle(
      darkTheme = darkTheme,
      backgroundColor = hazeBgColor,
      blurRadiusDp = effectiveGlassBlur
    )
  }
  val crystalShimmerPhaseState: State<Float> = if (effectiveReducedMotion) {
    remember { mutableFloatStateOf(0.32f) }
  } else {
    val shimmerTransition = rememberInfiniteTransition(label = "aurix_crystal_shimmer")
    shimmerTransition.animateFloat(
      initialValue = -0.35f,
      targetValue = 1.35f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 4200, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "aurix_crystal_shimmer_phase"
    )
  }

  CompositionLocalProvider(
    LocalDynamicBgCustomization provides dynamicBgCustomization,
    LocalAurixHazeState provides null,
    LocalAurixOverlayHazeState provides dockHazeState,
    LocalHazeStyle provides appHazeStyle,
    LocalAurixReducedMotion provides effectiveReducedMotion,
    LocalAurixLiquidGlass provides liquidGlassConfig,
    LocalAurixCrystalShimmerPhase provides crystalShimmerPhaseState
  ) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black)
  ) {
      // Main App Shell (GPU graphicsLayer reads animated states without recomposing root at 120Hz)
      BoxWithConstraints(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer {
            val dragExpand = if (isNowPlayingOpen || effectiveReducedMotion) 0f else miniExpandDragProgressState.floatValue
            val s = (pageScaleState.value - dragExpand * 0.032f).coerceIn(0.92f, 1.0f)
            scaleX = s
            scaleY = s
            alpha = (pageAlphaState.value - dragExpand * 0.14f).coerceIn(0.40f, 1.0f)
            val corner = pageCornerRadiusState.value + (dragExpand * 22f).dp
            if (corner > 0.5.dp) {
              shape = RoundedCornerShape(corner)
              clip = true
            }
          }
          .background(MaterialTheme.colorScheme.background)
      ) {
        val isPcDesktopMode = pcDesktopModeOverride ?: (maxWidth >= 700.dp)
        var pcStagePadding by remember {
          mutableStateOf(PaddingValues(start = 188.dp, top = 70.dp, end = 294.dp, bottom = 96.dp))
        }
        val topTabs = remember { listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Settings) }

        // Single Haze source capturing backdrop + live scrolling screens for floating dock/mini-player refraction
        // (eliminates redundant nested Haze full-screen offscreen render pass every frame)
        Box(
          modifier = Modifier
            .matchParentSize()
            .haze(state = dockHazeState)
        ) {
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(MaterialTheme.colorScheme.background)
          ) {
            DynamicArtworkBackdrop(
              song = currentSong,
              enabled = dynamicBg && !amoledTheme,
              darkTheme = darkTheme,
              reducedMotion = reducedMotion
            )
          }

          val stageBorderColor = if (darkTheme) {
            Color.White.copy(alpha = 0.11f)
          } else {
            Color.Black.copy(alpha = 0.08f)
          }
          val stageSurfaceTint = if (darkTheme) {
            Color(0xFF0B101B).copy(alpha = 0.56f)
          } else {
            Color.White.copy(alpha = 0.68f)
          }

          // CRITICAL (Android 12+): Null out Haze states inside .haze(state = dockHazeState) so no screen
          // overlay (Library Filter/Select, Create Album, Home sticky header) can ever attach a
          // hazeChild(dockHazeState) inside its own Haze source and trigger a RenderNode cycle crash.
          CompositionLocalProvider(
            LocalAurixDesktopStageActive provides isPcDesktopMode,
            LocalAurixHazeState provides null,
            LocalAurixOverlayHazeState provides null
          ) {
          AnimatedContent(
          targetState = currentScreen,
          modifier = if (isPcDesktopMode) {
            Modifier
              .fillMaxSize()
              .padding(pcStagePadding)
              .consumeWindowInsets(WindowInsets.statusBars)
              .graphicsLayer {
                clip = true
                shape = RoundedCornerShape(22.dp)
              }
              .background(stageSurfaceTint, RoundedCornerShape(22.dp))
              .border(1.dp, stageBorderColor, RoundedCornerShape(22.dp))
          } else {
            Modifier.fillMaxSize()
          },
          transitionSpec = {
            if (effectiveReducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              val initialTabIdx = topTabs.indexOf(initialState)
              val targetTabIdx = topTabs.indexOf(targetState)
              val isEnteringDetail = initialTabIdx >= 0 && targetTabIdx < 0
              val isExitingDetail = initialTabIdx < 0 && targetTabIdx >= 0
              when {
                isEnteringDetail -> {
                  (fadeIn(tween(170, easing = AurixEase)) +
                    slideInHorizontally(spring(dampingRatio = 0.90f, stiffness = 480f)) { it / 7 }) togetherWith
                    (fadeOut(tween(110, easing = AurixEase)) +
                      slideOutHorizontally(tween(150, easing = AurixEase)) { -it / 14 })
                }
                isExitingDetail -> {
                  (fadeIn(tween(170, easing = AurixEase)) +
                    slideInHorizontally(spring(dampingRatio = 0.90f, stiffness = 480f)) { -it / 12 }) togetherWith
                    (fadeOut(tween(110, easing = AurixEase)) +
                      slideOutHorizontally(tween(150, easing = AurixEase)) { it / 7 })
                }
                initialTabIdx >= 0 && targetTabIdx >= 0 && initialTabIdx != targetTabIdx -> {
                  val direction = if (targetTabIdx > initialTabIdx) 1 else -1
                  // Crisp, zero-ghosting top-level tab switch: outgoing fades cleanly before incoming settles
                  (fadeIn(tween(145, delayMillis = 35, easing = AurixEase)) +
                    slideInHorizontally(
                      animationSpec = spring(dampingRatio = 0.92f, stiffness = 560f)
                    ) { fullW -> direction * (fullW / 32) }) togetherWith
                    fadeOut(tween(80, easing = AurixEase))
                }
                else -> {
                  (fadeIn(tween(170, easing = AurixEase)) +
                    slideInVertically(tween(180, easing = AurixEase)) { it / 28 }) togetherWith
                    fadeOut(tween(90, easing = AurixEase))
                }
              }.using(SizeTransform(clip = false))
            }
          },
          contentKey = { it.route },
          label = "tab_content"
        ) { screen ->
          when (screen) {
            is Screen.Home -> HomeScreen(
              featuredTracks = featuredTracks,
              isLoadingFeatured = isLoadingFeatured,
              featuredError = featuredError,
              popularYoutubeSongs = popularYoutubeSongs,
              tiktokViralChartSongs = tiktokViralNewPipeSongs,
              isLoadingTiktokViralChart = isLoadingTiktokViralNewPipe,
              selectedFeed = selectedDailyFeed,
              dailyUpdatedLabel = dailyUpdatedLabel,
              dailyUpdatedJustNow = dailyUpdatedJustNow,
              favoritesCount = favorites.size,
              localSongsCount = localSongs.size,
              recentlyPlayed = recentlyPlayed,
              currentSong = currentSong,
              isPlaying = isPlaying,
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              verifiedLyricsIds = verifiedLyricsIds,
              resolvingSongId = resolvingSongId,
              downloadedSongIds = downloadedSongIds,
              songDownloadProgress = songDownloadProgress,
              onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
              onSelectFeed = { viewModel.selectDailyFeed(it) },
              onRefreshDailyFeed = { viewModel.loadDailyRecommendations(selectedDailyFeed, forceRefresh = true) },
              onOpenSearch = {
                viewModel.setSearchMode("youtube_search")
                currentScreen = Screen.Search
              },
              onOpenLibraryTab = { tab ->
                libraryTab = tab
                currentScreen = Screen.Library
              },
              onOpenAlbum = {
                viewModel.openAlbum(null)
                albumReturnScreen = Screen.Home
                currentScreen = Screen.Album
              },
              onOpenAllTiktokViral = { currentScreen = Screen.PlaylistDetail("tiktok_viral_charts") },
              onRefreshTiktokViral = { viewModel.loadTiktokViralNewPipeSongs(forceRefresh = true) },
              onYoutubeSongDownloadClick = { viewModel.openYoutubeFormatSheet(it) },
              smartRecommendations = smartRecommendations,
              discoverWeekly = discoverWeekly,
              moodPlaylists = moodPlaylists,
              musicDna = musicDna,
              artistMixes = artistMixes,
              myMixes = myMixes,
              dailyDiscovery = dailyDiscovery,
              favoritesMix = favoritesMix,
              newForYouItems = newForYouItems,
              recentPlayEntries = recentPlayEntries,
              recentlyAddedCount = recentlyAddedSongs.size,
              onOpenInsights = { currentScreen = Screen.Insights },
              onOpenDiscoverWeekly = { currentScreen = Screen.PlaylistDetail("discover_weekly") },
              onOpenMoodPlaylist = { mood -> currentScreen = Screen.PlaylistDetail("mood_${mood.id}") },
              onOpenArtistMix = { mix -> currentScreen = Screen.PlaylistDetail(mix.id) },
              onOpenPersonalMix = { mix -> currentScreen = Screen.PlaylistDetail(mix.id) },
              onPlayTracks = { tracks -> viewModel.playPlaylist(tracks) },
              onShuffleTracks = { tracks -> viewModel.shuffleAlbum(tracks) },
              onSaveMix = { title, tracks -> viewModel.saveMixAsPlaylist(title, tracks) },
              onShareMix = { title, subtitle, tracks -> viewModel.shareMix(context, title, subtitle, tracks) },
              onRefreshMixes = { viewModel.refreshPersonalMixes() },
              onOpenNewForYouItem = { item ->
                val itemAlbum = item.album
                val itemSong = item.song
                if (itemAlbum != null) {
                  viewModel.openFeaturedAlbum(itemAlbum)
                  albumReturnScreen = Screen.Home
                  currentScreen = Screen.Album
                } else if (itemSong != null) {
                  val queue = newForYouItems.mapNotNull { it.song }.ifEmpty { listOf(itemSong) }
                  viewModel.playSong(itemSong, queue)
                }
              },
              onRemoveRecentSong = { viewModel.removeFromHistory(it) },
              onOpenDailyDiscovery = { currentScreen = Screen.PlaylistDetail("daily_discovery") },
              onOpenFavoritesMix = { currentScreen = Screen.PlaylistDetail("favorites_mix") },
              onOpenRecentlyAdded = { currentScreen = Screen.PlaylistDetail("recently_added") },
              orbiMood = effectiveOrbiMood,
              orbiTheme = activeOrbiTheme,
              spectrumBarsFlow = viewModel.spectrumBars,
              onOpenOrbiCompanion = { showOrbiCompanionSheet = true },
              smartPlaylists = smartPlaylists,
              djAutoMixEnabled = crossfadeSettings.djAutoMixEnabled,
              onToggleDjAutoMix = { enabled -> viewModel.setDjAutoMixEnabled(enabled) },
              onOpenSmartPlaylist = { sp -> currentScreen = Screen.PlaylistDetail(sp.id) },
              onStartDjMix = { sp -> viewModel.playSmartPlaylist(sp, enableDjMix = true) },
              onCreateSmartRule = { showSmartRuleBuilder = true },
              onDeleteCustomSmartRule = { ruleId -> viewModel.deleteCustomSmartPlaylistRule(ruleId) },
              pinnedSmartPlaylistIds = pinnedSmartPlaylistIds,
              onTogglePinSmartPlaylist = { id -> viewModel.togglePinSmartPlaylist(id) },
              activePlayerSkinId = playerSkinId,
              onSelectPlayerSkin = { viewModel.setPlayerSkin(it) },
              onApplyVideoThemePreset = { preset ->
                viewModel.setDynamicAlbumTheme(preset.supportsDynamicBg)
                viewModel.setDynamicBg(preset.supportsAmbientGlow)
                viewModel.setThemeMode(preset.themeMode)
                viewModel.setAccentColor(preset.accentHex)
                viewModel.setPlayerSkin(preset.playerSkinId)
              },
              fastPreviewState = fastPreviewState,
              onPreviewClick = { viewModel.toggleSongPreview(it) },
              onPrefetchPreviews = { viewModel.prefetchSongPreviews(it) },
              onSongClick = { song, queue -> viewModel.playSong(song, queue) },
              onFavoriteClick = { viewModel.toggleFavorite(it) }
            )
            is Screen.Insights -> {
              MusicInsightsScreen(
                musicDna = musicDna,
                mostPlayedFilter = mostPlayedFilter,
                mostPlayed = mostPlayed,
                trendingTracks = trendingTracks,
                risingArtists = risingArtists,
                currentSong = currentSong,
                isPlaying = isPlaying,
                darkTheme = darkTheme,
                reducedMotion = reducedMotion,
                verifiedLyricsIds = verifiedLyricsIds,
                orbiMood = effectiveOrbiMood,
                orbiMoodOverride = orbiMoodOverride,
                orbiTheme = activeOrbiTheme,
                orbiBadges = orbiMilestoneBadges,
                spectrumBarsFlow = viewModel.spectrumBars,
                orbiTotalPlays = orbiTotalPlays,
                orbiFavoritesCount = favorites.size,
                orbiTopVibeLabel = orbiTopVibeLabel,
                onSelectOrbiTheme = { theme -> viewModel.setOrbiCompanionTheme(theme.id) },
                onSelectOrbiMoodOverride = { overrideMood -> orbiMoodOverride = overrideMood },
                monthlyRecap = monthlyRecap,
                onOpenMonthlyRecap = { showMonthlyRecapStory = true },
                onBack = { currentScreen = Screen.Home },
                onSelectMostPlayedFilter = { viewModel.setMostPlayedFilter(it) },
                onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                onFavoriteClick = { viewModel.toggleFavorite(it) }
              )
            }
            is Screen.PlaylistDetail -> {
              when {
                screen.key == "tiktok_viral_charts" -> {
                  PlaylistDetailScreen(
                    title = stringResource(id = R.string.home_tiktok_viral_charts_title),
                    subtitle = stringResource(id = R.string.home_tiktok_viral_charts_sub),
                    badgeLabel = stringResource(id = R.string.home_tiktok_newpipe_badge),
                    tracks = tiktokViralNewPipeSongs,
                    emptyMessage = stringResource(id = R.string.home_tiktok_viral_empty),
                    showRefreshButton = true,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    resolvingSongId = resolvingSongId,
                    downloadedSongIds = downloadedSongIds,
                    songDownloadProgress = songDownloadProgress,
                    onBack = { currentScreen = Screen.Home },
                    onRefresh = { viewModel.loadTiktokViralNewPipeSongs(forceRefresh = true) },
                    onPlayAll = { viewModel.playPlaylist(tiktokViralNewPipeSongs) },
                    onShuffleAll = { viewModel.shuffleAlbum(tiktokViralNewPipeSongs) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onYoutubeSongDownloadClick = { viewModel.openYoutubeFormatSheet(it) },
                    onDownloadAll = if (tiktokViralNewPipeSongs.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "Viral Charts", tiktokViralNewPipeSongs) }
                    } else null
                  )
                }
                screen.key == "discover_weekly" -> {
                  val dw = discoverWeekly
                  val dwTracks = dw?.tracks.orEmpty()
                  val dwSubtitle = if (dw != null && dwTracks.isNotEmpty()) {
                    stringResource(
                      id = R.string.home_discover_weekly_ready,
                      dwTracks.size,
                      dw.matchCount,
                      dw.discoveryCount
                    )
                  } else {
                    stringResource(id = R.string.home_discover_weekly_empty)
                  }
                  PlaylistDetailScreen(
                    title = stringResource(id = R.string.home_discover_weekly_title),
                    subtitle = dwSubtitle,
                    badgeLabel = dw?.weekKey ?: "WEEKLY MIX",
                    tracks = dwTracks,
                    emptyMessage = stringResource(id = R.string.home_discover_weekly_empty),
                    showRefreshButton = dwTracks.isNotEmpty(),
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onRefresh = { viewModel.refreshDiscoverWeekly() },
                    onPlayAll = { viewModel.playPlaylist(dwTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(dwTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (dwTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "Discover Weekly", dwTracks) }
                    } else null,
                    onSaveMix = if (dwTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist("Discover Weekly", dwTracks) }
                    } else null,
                    onShareMix = if (dwTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, "Discover Weekly", dwSubtitle, dwTracks) }
                    } else null
                  )
                }
                screen.key.startsWith("artist_mix_") -> {
                  val matchedMix = artistMixes.firstOrNull { it.id == screen.key }
                  val mixTitle = matchedMix?.artistName ?: stringResource(id = R.string.home_artist_mixes_title)
                  val mixSub = matchedMix?.subtitle ?: stringResource(id = R.string.mix_empty_loading)
                  val mixTracks = matchedMix?.tracks.orEmpty()
                  PlaylistDetailScreen(
                    title = mixTitle,
                    subtitle = mixSub,
                    badgeLabel = matchedMix?.genreTag?.ifBlank { "ARTIST MIX" } ?: "ARTIST MIX",
                    tracks = mixTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = false,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onPlayAll = { viewModel.playPlaylist(mixTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(mixTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (mixTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "$mixTitle Mix", mixTracks) }
                    } else null,
                    onSaveMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist("$mixTitle Mix", mixTracks) }
                    } else null,
                    onShareMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, "$mixTitle Mix", mixSub, mixTracks) }
                    } else null
                  )
                }
                screen.key.startsWith("smart_") -> {
                  val matchedSmart = smartPlaylists.firstOrNull { it.id == screen.key }
                  val spTracks = matchedSmart?.tracks.orEmpty()
                  val spTitle = matchedSmart?.title ?: stringResource(id = R.string.smart_playlists_title)
                  val spSub = matchedSmart?.let { "${it.subtitle} · ${it.bpmRangeLabel}" }
                    ?: stringResource(id = R.string.smart_playlists_subtitle)
                  PlaylistDetailScreen(
                    title = spTitle,
                    subtitle = spSub,
                    badgeLabel = matchedSmart?.badgeLabel ?: "SMART DJ",
                    tracks = spTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = false,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onPlayAll = {
                      if (matchedSmart != null) viewModel.playSmartPlaylist(matchedSmart, enableDjMix = true)
                      else viewModel.playPlaylist(spTracks)
                    },
                    onShuffleAll = { viewModel.shuffleAlbum(spTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, q -> viewModel.playSong(song, q) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (spTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, spTitle, spTracks) }
                    } else null,
                    onSaveMix = if (spTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist(spTitle, spTracks) }
                    } else null,
                    onShareMix = if (spTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, spTitle, spSub, spTracks) }
                    } else null
                  )
                }
                screen.key.startsWith("my_mix_") -> {
                  val matchedMix = myMixes.firstOrNull { it.id == screen.key }
                  val mixTitle = matchedMix?.title ?: stringResource(id = R.string.home_my_mix_title)
                  val mixSub = matchedMix?.subtitle ?: stringResource(id = R.string.mix_empty_loading)
                  val mixTracks = matchedMix?.tracks.orEmpty()
                  PlaylistDetailScreen(
                    title = mixTitle,
                    subtitle = mixSub,
                    badgeLabel = matchedMix?.badgeLabel ?: "MY MIX",
                    tracks = mixTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = true,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onRefresh = { viewModel.refreshPersonalMixes() },
                    onPlayAll = { viewModel.playPlaylist(mixTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(mixTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (mixTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, mixTitle, mixTracks) }
                    } else null,
                    onSaveMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist(mixTitle, mixTracks) }
                    } else null,
                    onShareMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, mixTitle, mixSub, mixTracks) }
                    } else null
                  )
                }
                screen.key == "daily_discovery" -> {
                  val mix = dailyDiscovery
                  val mixTracks = mix?.tracks.orEmpty()
                  val mixSub = mix?.subtitle ?: stringResource(id = R.string.mix_empty_loading)
                  PlaylistDetailScreen(
                    title = stringResource(id = R.string.home_daily_discovery_title),
                    subtitle = mixSub,
                    badgeLabel = mix?.badgeLabel ?: "DISCOVERY",
                    tracks = mixTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = true,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onRefresh = { viewModel.refreshPersonalMixes() },
                    onPlayAll = { viewModel.playPlaylist(mixTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(mixTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (mixTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "Daily Discovery", mixTracks) }
                    } else null,
                    onSaveMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist("Daily Discovery", mixTracks) }
                    } else null,
                    onShareMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, "Daily Discovery", mixSub, mixTracks) }
                    } else null
                  )
                }
                screen.key == "favorites_mix" -> {
                  val mix = favoritesMix
                  val mixTracks = mix?.tracks.orEmpty()
                  val mixSub = mix?.subtitle ?: stringResource(id = R.string.home_favorites)
                  PlaylistDetailScreen(
                    title = stringResource(id = R.string.home_favorites_mix_title),
                    subtitle = mixSub,
                    badgeLabel = mix?.badgeLabel ?: "FAVORITES MIX",
                    tracks = mixTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = false,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onPlayAll = { viewModel.playPlaylist(mixTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(mixTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (mixTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "Favorites Mix", mixTracks) }
                    } else null,
                    onSaveMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist("Favorites Mix", mixTracks) }
                    } else null,
                    onShareMix = if (mixTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, "Favorites Mix", mixSub, mixTracks) }
                    } else null
                  )
                }
                screen.key == "recently_added" -> {
                  val recentTracks = recentlyAddedSongs
                  val sub = stringResource(id = R.string.home_recently_added_sub, recentTracks.size)
                  PlaylistDetailScreen(
                    title = stringResource(id = R.string.home_recently_added_title),
                    subtitle = sub,
                    badgeLabel = "LIBRARY",
                    tracks = recentTracks,
                    emptyMessage = stringResource(id = R.string.mix_empty_loading),
                    showRefreshButton = false,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onPlayAll = { viewModel.playPlaylist(recentTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(recentTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) }
                  )
                }
                else -> {
                  val moodId = screen.key.removePrefix("mood_")
                  val matchedMood = MoodCategory.entries.firstOrNull { it.id == moodId } ?: MoodCategory.CHILL
                  val moodPlaylist = moodPlaylists.firstOrNull { it.mood == matchedMood }
                  val moodTracks = moodPlaylist?.tracks.orEmpty()
                  val moodSub = "${matchedMood.description} · ${matchedMood.bpmRange.first}–${matchedMood.bpmRange.last} BPM"
                  PlaylistDetailScreen(
                    title = "${matchedMood.displayName} Mix",
                    subtitle = moodSub,
                    badgeLabel = stringResource(id = R.string.home_mood_mix_title),
                    tracks = moodTracks,
                    emptyMessage = stringResource(id = R.string.playlist_mood_empty),
                    showRefreshButton = false,
                    currentSong = currentSong,
                    isPlaying = isPlaying,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    verifiedLyricsIds = verifiedLyricsIds,
                    onBack = { currentScreen = Screen.Home },
                    onPlayAll = { viewModel.playPlaylist(moodTracks) },
                    onShuffleAll = { viewModel.shuffleAlbum(moodTracks) },
                    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
                    onFavoriteClick = { viewModel.toggleFavorite(it) },
                    onDownloadAll = if (moodTracks.isNotEmpty()) {
                      { viewModel.downloadPlaylist(context, "${matchedMood.displayName} Mix", moodTracks) }
                    } else null,
                    onSaveMix = if (moodTracks.isNotEmpty()) {
                      { viewModel.saveMixAsPlaylist("${matchedMood.displayName} Mix", moodTracks) }
                    } else null,
                    onShareMix = if (moodTracks.isNotEmpty()) {
                      { viewModel.shareMix(context, "${matchedMood.displayName} Mix", moodSub, moodTracks) }
                    } else null
                  )
                }
              }
            }
            is Screen.Album -> AlbumTrackListSection(
              albumTitle = activeAlbumInfo.title,
              artistName = activeAlbumInfo.artist,
              albumYear = activeAlbumInfo.year,
              coverUrl = activeAlbumInfo.coverUrl,
              albumInfo = activeAlbumInfo,
              tracks = activeAlbumInfo.tracks,
              currentSong = currentSong,
              isPlaying = isPlaying,
              isShuffleEnabled = shuffleEnabled,
              isAddedToLibrary = isAlbumAddedToLibrary,
              isAlbumDownloaded = isAlbumDownloaded,
              hasCurrentSong = currentSong != null,
              verifiedLyricsIds = verifiedLyricsIds,
              onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
              reducedMotion = reducedMotion,
              onAddToLibraryClick = {
                viewModel.toggleAlbumInLibrary(activeAlbumInfo.tracks, activeAlbumInfo.title)
              },
              onDownloadAlbumClick = { viewModel.downloadAlbum(context, activeAlbumInfo.tracks) },
              onPlayClick = { viewModel.playAlbumFromStart(activeAlbumInfo.tracks) },
              onShuffleClick = { viewModel.shuffleAlbum(activeAlbumInfo.tracks) },
              onTrackClick = { song -> viewModel.onAlbumTrackClick(song, activeAlbumInfo.tracks) },
              onTrackFavoriteClick = { song -> viewModel.toggleFavorite(song) },
              onTrackDownloadClick = { song -> viewModel.downloadSong(context, song) },
              onTrackDetailsClick = { song -> albumDetailSong = song },
              onImportAudioFiles = { uris -> viewModel.importLocalSongs(uris, activeAlbumInfo) },
              availableSongsToAdd = allSongsForAlbumPicker,
              onAddSongsToAlbum = { songs -> viewModel.addSongsToAlbum(activeAlbumInfo.albumId, songs) },
              onRemoveTrackFromAlbum = { song -> viewModel.removeSongFromAlbum(activeAlbumInfo, song) },
              onDeleteAlbum = { alsoDeleteLocal ->
                viewModel.deleteAlbum(activeAlbumInfo, alsoDeleteLocal)
                libraryTab = 3
                currentScreen = Screen.Library
              },
              onSaveCoverPhoto = { uri, ox, oy, zoom ->
                viewModel.saveAlbumCoverPhoto(activeAlbumInfo.albumId, uri, ox, oy, zoom)
              },
              onSaveCoverMix = { sources ->
                viewModel.saveAlbumCoverMix(activeAlbumInfo.albumId, sources)
              },
              onSaveCoverStudio = { title, subtitle, paletteId, layoutId, backdropSource, blurAmount ->
                viewModel.saveAlbumCoverStudio(
                  albumId = activeAlbumInfo.albumId,
                  title = title,
                  subtitle = subtitle,
                  paletteId = paletteId,
                  layoutId = layoutId,
                  backdropSource = backdropSource,
                  blurAmount = blurAmount
                )
              },
              onSaveCoverAppIcon = { viewModel.saveAlbumCoverAppIcon(activeAlbumInfo.albumId) },
              onResetCover = { viewModel.resetAlbumCover(activeAlbumInfo.albumId) },
              onExportM3u = { uri, title, songs -> viewModel.exportSongsToM3uUri(uri, title, songs) },
              onBackClick = { currentScreen = albumReturnScreen }
            )
            is Screen.ArtistDetail -> ArtistDetailScreen(
              state = artistPageState,
              currentSongId = currentSong?.id,
              isPlaying = isPlaying,
              previewingSongId = fastPreviewState.songId,
              darkTheme = darkTheme,
              favoriteIds = remember(favorites) { favorites.map { it.id }.toSet() },
              onBack = { currentScreen = artistReturnScreen },
              onPlaySong = { picked, queue ->
                viewModel.playSong(picked, queue.ifEmpty { listOf(picked) })
              },
              onTogglePreview = { viewModel.toggleSongPreview(it) },
              onFavoriteClick = { viewModel.toggleFavorite(it) },
              onDownloadClick = { song ->
                if (song.id.startsWith("yt_") || song.streamUrl.contains("youtube.com", ignoreCase = true) || song.streamUrl.contains("youtu.be", ignoreCase = true)) {
                  viewModel.openYoutubeFormatSheet(song)
                } else {
                  viewModel.downloadSong(context, song)
                }
              },
              onOpenRelease = { release ->
                viewModel.openArtistDiscographyRelease(release) {
                  albumReturnScreen = currentScreen
                  currentScreen = Screen.Album
                }
              },
              onDismissReleaseSheet = { viewModel.dismissArtistReleaseSheet() },
              onOpenSimilarArtist = { similarName -> openArtistPage(similarName) }
            )
            is Screen.Search -> AurixSearchScreenDestination(
              viewModel = viewModel,
              context = context,
              currentSong = currentSong,
              isPlaying = isPlaying,
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              songDownloadProgress = songDownloadProgress,
              downloadedSongIds = downloadedSongIds,
              resolvingSongId = resolvingSongId,
              formatSheetState = formatSheetState,
              verifiedLyricsIds = verifiedLyricsIds,
              downloadQueueItems = downloadQueueItems,
              onOpenMySongs = {
                libraryTab = 0
                currentScreen = Screen.Library
              },
              onOpenSavedPlaylistAlbum = { albumId ->
                viewModel.openAlbum(albumId)
                albumReturnScreen = Screen.Search
                currentScreen = Screen.Album
              },
              onOpenDownloadQueue = { showDownloadQueueSheet = true }
            )
            is Screen.Library -> LibraryScreen(
              localSongs = localSongs,
              favorites = favorites,
              recentlyPlayed = recentlyPlayed,
              albums = libraryAlbums,
              allAvailableSongs = allSongsForAlbumPicker,
              currentSong = currentSong,
              isPlaying = isPlaying,
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              verifiedLyricsIds = verifiedLyricsIds,
              selectedTab = libraryTab,
              onTabSelected = { libraryTab = it },
              onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
              onAddLocalSong = { viewModel.addLocalSong(it) },
              onAddLocalSongs = { viewModel.importLocalSongs(it) },
              onCustomizeSongPhoto = { songId, imageUri -> viewModel.updateLocalSongArtwork(songId, imageUri) },
              onDeleteLocalSong = { viewModel.deleteLocalSong(it) },
              onRemoveRecentSong = { viewModel.removeFromHistory(it) },
              onClearRecentHistory = { viewModel.clearHistory() },
              onOpenInsights = { currentScreen = Screen.Insights },
              onAlbumClick = { album ->
                viewModel.openAlbum(album.albumId)
                albumReturnScreen = Screen.Library
                currentScreen = Screen.Album
              },
              onCreateAlbum = { title, artist, year ->
                viewModel.createAlbum(title, artist, year)
              },
              onAddSongsToAlbum = { album, songs ->
                viewModel.addSongsToAlbum(album.albumId, songs)
              },
              onImportAudioToAlbum = { uris, album ->
                viewModel.importLocalSongs(uris, album)
              },
              onDeleteAlbum = { album, alsoDeleteLocal ->
                viewModel.deleteAlbum(album, alsoDeleteLocal)
              },
              onAddSongToAlbumClick = { song -> songForAlbumPicker = song },
              onCreateSheetVisibilityChanged = { isLibraryCreateAlbumOpen = it },
              recentSearches = libraryRecentSearches,
              onRecordRecentSearch = { viewModel.recordLibraryRecentSearch(it) },
              onRemoveRecentSearch = { viewModel.removeLibraryRecentSearch(it) },
              onClearRecentSearches = { viewModel.clearLibraryRecentSearches() },
              autoLibraryCleanerEnabled = autoLibraryCleanerEnabled,
              onToggleAutoLibraryCleaner = { viewModel.setAutoLibraryCleanerEnabled(it) },
              onRunLibraryCleaner = { viewModel.cleanLibraryFromReport(it) },
              onOpenSpotifyOrLinkImporter = {
                viewModel.setSearchMode("youtube_url")
                currentScreen = Screen.Search
              },
              onOpenStudioHub = { showStudioHub = true },
              isFindingLocalCovers = isFindingLocalCovers,
              localCoverSearchProgress = localCoverSearchProgress,
              onFindMissingLocalCovers = { viewModel.findMissingLocalSongCovers() },
              onOpenOfficialCoverFinder = { preSelected ->
                officialCoverFinderSingleSong = null
                officialCoverFinderPreselectedIds = preSelected
                showOfficialCoverFinderSheet = true
              },
              isBatchDownloadingLyrics = isBatchDownloadingLyrics,
              batchLyricsProgress = batchLyricsProgress,
              onDownloadAllLyricsOffline = { viewModel.downloadAllLibraryLyricsOffline() },
              onImportM3uPlaylist = { uri -> viewModel.importM3uPlaylistFromUri(uri) },
              onExportSongsToM3u = { uri, title, songs -> viewModel.exportSongsToM3uUri(uri, title, songs) },
              onPlaySongWithQueue = { picked, customQueue ->
                viewModel.playSong(picked, customQueue.ifEmpty { listOf(picked) })
              },
              onPlayNextBatch = { songs -> viewModel.playNextBatch(songs) },
              onFavoriteBatch = { songs -> viewModel.favoriteBatch(songs) },
              onRemoveBatch = { songs -> viewModel.removeSongsBatch(songs) },
              onBatchEditTags = { songs -> batchTagSongs = songs },
              smartPlaylists = smartPlaylists,
              onOpenSmartPlaylist = { sp -> currentScreen = Screen.PlaylistDetail(sp.id) },
              onCreateSmartRule = { showSmartRuleBuilder = true },
              pinnedAlbumIds = pinnedAlbumIds,
              pinnedSmartPlaylistIds = pinnedSmartPlaylistIds,
              trackSortOrder = libraryTrackSortOrder,
              albumSortOrder = libraryAlbumSortOrder,
              playCountBySongId = playCountBySongId,
              onTogglePinAlbum = { albumId -> viewModel.togglePinAlbum(albumId) },
              onTogglePinSmartPlaylist = { id -> viewModel.togglePinSmartPlaylist(id) },
              onTrackSortOrderChanged = { order -> viewModel.setLibraryTrackSortOrder(order) },
              onAlbumSortOrderChanged = { order -> viewModel.setLibraryAlbumSortOrder(order) },
              onOpenArtistPage = { artistName -> openArtistPage(artistName) },
              onSongClick = { song ->
                val listQueue = when (libraryTab) {
                  0 -> localSongs
                  1 -> favorites
                  else -> recentlyPlayed
                }
                viewModel.playSong(song, listQueue.ifEmpty { listOf(song) })
              },
              onFavoriteClick = { viewModel.toggleFavorite(it) }
            )
            is Screen.Settings -> AurixSettingsScreenDestination(
              viewModel = viewModel,
              currentTheme = themeMode,
              currentAccentHex = accentHex,
              currentLanguage = currentLanguage,
              dynamicBg = dynamicBg,
              reducedMotion = reducedMotion,
              darkTheme = darkTheme,
              currentSong = currentSong,
              isPlaying = isPlaying,
              updateUiState = updateUiState,
              equalizerState = equalizerState,
              crossfadeSettings = crossfadeSettings,
              hiddenSongsCount = hiddenSongIds.size,
              blockedArtistsCount = blockedArtists.size,
              appLyricsAnimStyle = appLyricsAnimStyle,
              widgetLyricsAnimStyle = widgetLyricsAnimStyle,
              khmerLyricsFont = khmerLyricsFont,
              activeWidgetStyle = activeWidgetStyle,
              activeNowPlayingWidgetStyle = activeNowPlayingWidgetStyle,
              dynamicAlbumTheme = dynamicAlbumTheme,
              albumDynamicPalette = albumDynamicPalette,
              onOpenWidgetCustomizer = { showWidgetCustomizer = true },
              onOpenStudioHub = { showStudioHub = true },
              isDesktopMode = isPcDesktopMode,
              onToggleDesktopMode = { pcDesktopModeOverride = !isPcDesktopMode },
              autoMusicEnabled = autoMusicEnabled,
              onAutoMusicEnabledChanged = { viewModel.setAutoMusicEnabled(it) },
              onOpenDownloads = { showDownloadQueueSheet = true },
              onOpenMonthlyRecap = { showMonthlyRecapStory = true },
              onOpenCurrentSongLyricsEditor = {
                if (currentSong != null) {
                  showCustomLyricsEditor = true
                }
              },
              isBatchDownloadingLyrics = isBatchDownloadingLyrics,
              batchLyricsProgress = batchLyricsProgress,
              localSongsCount = localSongs.size,
              onDownloadAllLyricsOffline = { viewModel.downloadAllLibraryLyricsOffline() }
            )
          }
        }
        }
        }

        // Bottom Floating MiniPlayer + Liquid Glass Navigation Bar (hidden when Create Album sheet is open or in PC Studio Mode)
        val screens = remember { listOf(Screen.Home, Screen.Search, Screen.Library, Screen.Settings) }
        val navTabs = listOf(
          TabItem(
            label = stringResource(id = R.string.nav_home),
            icon = Icons.Rounded.Home,
            inactiveIcon = Icons.Outlined.Home
          ),
          TabItem(
            label = stringResource(id = R.string.nav_search),
            icon = Icons.Rounded.Search,
            inactiveIcon = Icons.Outlined.Search
          ),
          TabItem(
            label = stringResource(id = R.string.nav_library),
            icon = Icons.Rounded.Folder,
            inactiveIcon = Icons.Outlined.Folder
          ),
          TabItem(
            label = stringResource(id = R.string.nav_settings),
            icon = Icons.Rounded.Settings,
            inactiveIcon = Icons.Outlined.Settings
          )
        )
        val selectedIndex = screens.indexOf(currentScreen).coerceAtLeast(0)
        val sampledSongArtColors = rememberArtworkColors(
          artworkUrl = (currentSong ?: retainedSheetSong)?.artworkUrl.orEmpty(),
          fallbackTitle = (currentSong ?: retainedSheetSong)?.title.orEmpty()
        )
        val songArtColors = if ((currentSong ?: retainedSheetSong) != null) sampledSongArtColors else null
        val tabBarAmbient = if ((dynamicBg || dynamicAlbumTheme) && !amoledTheme) songArtColors else null

        if (isPcDesktopMode) {
          AurixPcDesktopStudioShell(
            tabs = navTabs,
            selectedIndex = selectedIndex,
            onSelectTab = { index -> currentScreen = screens[index] },
            currentSong = currentSong ?: retainedSheetSong,
            isPlaying = isPlaying,
            shuffleEnabled = shuffleEnabled,
            repeatEnabled = repeatEnabled,
            positionFlow = viewModel.currentPosition,
            durationMs = durationMs,
            lyricsResult = lyrics,
            lyricOffsetMs = lyricOffsetMs,
            ambientColors = tabBarAmbient,
            darkTheme = darkTheme,
            glassThemeId = navGlassTheme,
            glassBlurPx = navGlassBlur,
            reducedMotion = reducedMotion,
            queue = queue,
            recommendedSongs = remember(smartRecommendations, trendingTracks, popularYoutubeSongs) {
              (smartRecommendations.map { it.song } + trendingTracks.map { it.song } + popularYoutubeSongs)
                .distinctBy { it.id }
                .take(15)
            },
            autoMusicEnabled = autoMusicEnabled,
            autoMusicStatus = autoMusicStatus,
            isGeneratingAutoQueue = isGeneratingAutoQueue,
            onToggleAutoMusic = { viewModel.setAutoMusicEnabled(it) },
            onGenerateContinuousQueue = { viewModel.generateContinuousMusicQueue() },
            onSelectQueueSong = { song, list -> viewModel.playSong(song, list) },
            onPlayPause = { viewModel.togglePlayPause() },
            onNext = { viewModel.nextTrack() },
            onPrevious = { viewModel.previousTrack() },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onToggleRepeat = { viewModel.toggleRepeat() },
            onFavoriteClick = { (currentSong ?: retainedSheetSong)?.let { viewModel.toggleFavorite(it) } },
            onSeekTo = { targetMs -> viewModel.seekTo(targetMs) },
            onOpenFullNowPlaying = {
              if ((currentSong ?: retainedSheetSong) != null) {
                showNowPlaying = true
              }
            },
            onOpenEqualizer = { showEqualizerFromIsland = true },
            onExitPcMode = { pcDesktopModeOverride = false },
            onCenterStagePaddingChanged = { pcStagePadding = it }
          )
        }

        val hideBottomDockForSheet = (currentScreen is Screen.Library && isLibraryCreateAlbumOpen) || isPcDesktopMode

        // Subtle atmospheric gradient scrim so scrolling list rows fade gracefully behind the floating dock
        val targetScrimBase = if (currentScreen is Screen.Album) {
          androidx.compose.ui.graphics.lerp(
            AlbumDesignTokens.Background,
            MaterialTheme.colorScheme.primary,
            0.14f
          )
        } else {
          MaterialTheme.colorScheme.background
        }
        val dockScrimBase by animateColorAsState(
          targetValue = targetScrimBase,
          animationSpec = if (reducedMotion) snap() else tween(280, easing = AurixEase),
          label = "dock_scrim_base"
        )
        val dockScrimScaleYState = animateFloatAsState(
          targetValue = if (currentSong != null) 1f else 0.65f,
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 380f),
          label = "dock_scrim_scale_y"
        )
        if (!hideBottomDockForSheet) {
          // Whisper-light bottom vignette so scrolling artwork glides visibly through the Liquid Glass blur
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .height(104.dp)
              .graphicsLayer {
                scaleY = dockScrimScaleYState.value
                transformOrigin = TransformOrigin(0.5f, 1f)
              }
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    Color.Transparent,
                    dockScrimBase.copy(alpha = if (darkTheme) 0.16f else 0.08f),
                    dockScrimBase.copy(alpha = if (darkTheme) 0.36f else 0.20f)
                  )
                )
              )
          )
        }

        AnimatedVisibility(
          visible = !hideBottomDockForSheet,
          modifier = Modifier.align(Alignment.BottomCenter),
          enter = if (reducedMotion) fadeIn(snap()) else slideInVertically(tween(240, easing = AurixEase)) { it } + fadeIn(tween(180)),
          exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically(tween(200, easing = AurixEase)) { it } + fadeOut(tween(150))
        ) {
          Column(
            modifier = Modifier
              .navigationBarsPadding()
              .padding(bottom = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            val showPreviewBanner = fastPreviewState.songId != null &&
              (fastPreviewState.isPlaying || fastPreviewState.isLoading)
            AnimatedVisibility(
              visible = showPreviewBanner,
              enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
              exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 }
            ) {
              Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (darkTheme) 0.94f else 0.96f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                  .padding(horizontal = 24.dp, vertical = 6.dp)
                  .testTag("fast_preview_banner")
              ) {
                Row(
                  modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  if (fastPreviewState.isLoading) {
                    CircularProgressIndicator(
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.primary
                    )
                  } else {
                    CircularProgressIndicator(
                      progress = { fastPreviewState.progress.coerceIn(0.04f, 1f) },
                      modifier = Modifier.size(18.dp),
                      strokeWidth = 2.dp,
                      color = MaterialTheme.colorScheme.primary,
                      trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                    )
                  }
                  Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                      text = stringResource(id = R.string.preview_active_badge),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 10.sp),
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1
                    )
                    Text(
                      text = "${fastPreviewState.title} · ${fastPreviewState.artist}",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(
                    onClick = { viewModel.stopSongPreview() },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("fast_preview_banner_stop")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Stop,
                      contentDescription = stringResource(id = R.string.preview_song_stop_cd),
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
            val showTopFloatingMiniPlayer = currentSong != null

            // Pure GPU-composited slide-up + scale-in (no expandVertically/shrinkVertically layout thrash at 120Hz)
            AnimatedVisibility(
              visible = showTopFloatingMiniPlayer,
              enter = if (reducedMotion) {
                fadeIn(snap())
              } else {
                slideInVertically(
                  animationSpec = spring(
                    dampingRatio = MINI_PLAYER_SLIDE_UP_DAMPING,
                    stiffness = MINI_PLAYER_SLIDE_UP_STIFFNESS
                  )
                ) { fullHeight -> (fullHeight * 0.95f).roundToInt() } +
                  scaleIn(
                    initialScale = 0.94f,
                    transformOrigin = TransformOrigin(0.5f, 1f),
                    animationSpec = spring(
                      dampingRatio = MINI_PLAYER_SLIDE_UP_DAMPING,
                      stiffness = MINI_PLAYER_SLIDE_UP_STIFFNESS
                    )
                  ) +
                  fadeIn(tween(200, easing = AurixEase))
              },
              exit = if (reducedMotion) {
                fadeOut(snap())
              } else {
                slideOutVertically(
                  animationSpec = tween(220, easing = AurixEase)
                ) { fullHeight -> (fullHeight * 0.95f).roundToInt() } +
                  scaleOut(
                    targetScale = 0.94f,
                    transformOrigin = TransformOrigin(0.5f, 1f),
                    animationSpec = tween(180, easing = AurixEase)
                  ) +
                  fadeOut(tween(160))
              }
            ) {
              val miniSong = currentSong ?: retainedSheetSong
              val effectiveDockBlurDp = navGlassBlur.coerceIn(0f, 40f).dp
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                MiniPlayer(
                  song = miniSong,
                  isPlaying = isPlaying,
                  positionFlow = viewModel.currentPosition,
                  durationMs = durationMs,
                  darkTheme = darkTheme,
                  reducedMotion = reducedMotion,
                  isExpandingToFullPlayer = isNowPlayingOpen,
                  hasLyrics = miniSong?.id?.let { it in verifiedLyricsIds } == true,
                  audioOutputInfo = audioOutputInfo,
                  blurDp = effectiveDockBlurDp,
                  glassOpacity = glassSurfaceOpacity,
                  hazeStateOverride = dockHazeState,
                  onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
                  onPlayPauseClick = { viewModel.togglePlayPause() },
                  onFavoriteClick = { miniSong?.let { viewModel.toggleFavorite(it) } },
                  onSwipeNext = { viewModel.nextTrack() },
                  onSwipePrevious = { viewModel.previousTrack() },
                  onExpandDragProgress = { miniExpandDragProgressState.floatValue = it },
                  onArtworkBoundsChanged = { miniArtworkRect = it },
                  onSwipeUpExpand = {
                    miniExpandDragProgressState.floatValue = 0f
                    showNowPlaying = true
                  },
                  onSwipeDownDismiss = {
                    miniExpandDragProgressState.floatValue = 0f
                    viewModel.dismissMiniPlayer()
                  },
                  freeScrollEnabled = miniPlayerFreeScrollEnabled,
                  onClick = { showNowPlaying = true }
                )
                Spacer(modifier = Modifier.height(8.dp))
              }
            }

            AnimatedVisibility(
              visible = currentSong == null && dismissedPlayerSnapshot != null,
              enter = if (reducedMotion) fadeIn(snap()) else slideInVertically { it / 2 } + fadeIn(tween(200)),
              exit = if (reducedMotion) fadeOut(snap()) else slideOutVertically { it / 2 } + fadeOut(tween(160))
            ) {
              val dismissed = dismissedPlayerSnapshot
              if (dismissed != null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Row(
                    modifier = Modifier
                      .padding(horizontal = 20.dp)
                      .widthIn(max = 380.dp)
                      .aurixCrystalGlass(
                        shape = RoundedCornerShape(999.dp),
                        darkTheme = darkTheme,
                        hazeStateOverride = dockHazeState,
                        isOverlay = true
                      )
                      .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
                      .testTag("mini_player_restore_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Text(
                      text = stringResource(id = R.string.mini_player_dismissed_label, dismissed.song.title),
                      style = MaterialTheme.typography.bodySmall,
                      maxLines = 1,
                      overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                      color = if (darkTheme) Color.White.copy(alpha = 0.90f) else Color(0xFF0F172A),
                      modifier = Modifier.weight(1f, fill = false)
                    )
                    TextButton(
                      onClick = { viewModel.restoreDismissedMiniPlayer() },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_player_restore_button"),
                      contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                      )
                      Spacer(modifier = Modifier.width(4.dp))
                      Text(
                        text = stringResource(id = R.string.mini_player_restore_action),
                        style = MaterialTheme.typography.labelMedium
                      )
                    }
                    IconButton(
                      onClick = { viewModel.clearDismissedPlayerBanner() },
                      modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Dismiss",
                        tint = if (darkTheme) Color.White.copy(alpha = 0.65f) else Color(0xFF475569),
                        modifier = Modifier.size(16.dp)
                      )
                    }
                  }
                  Spacer(modifier = Modifier.height(8.dp))
                }
              }
            }

            val quickAutoMixLabel = stringResource(id = R.string.dock_quick_auto_mix)
            val quickRecapLabel = stringResource(id = R.string.dock_quick_recap)
            val quickOrbiLabel = stringResource(id = R.string.dock_quick_orbi)
            val quickOutputLabel = stringResource(id = R.string.dock_quick_output)
            val quickEqLabel = stringResource(id = R.string.dock_quick_eq)
            val quickDownloadsLabel = stringResource(id = R.string.dock_quick_downloads)
            val quickPlayerLabel = stringResource(id = R.string.dock_quick_now_playing)
            val quickWidgetsLabel = stringResource(id = R.string.dock_quick_widgets)
            val quickDesktopLabel = stringResource(id = R.string.dock_quick_desktop)
            val dockQuickActions = remember(
              currentSong != null,
              isPcDesktopMode,
              quickAutoMixLabel,
              quickRecapLabel,
              quickOrbiLabel,
              quickOutputLabel,
              quickEqLabel,
              quickDownloadsLabel,
              quickPlayerLabel,
              quickWidgetsLabel,
              quickDesktopLabel
            ) {
              mapOf(
                0 to listOf(
                  DockQuickAction(
                    id = "auto_mix",
                    label = quickAutoMixLabel,
                    icon = Icons.Rounded.AutoAwesome,
                    onClick = { viewModel.generateContinuousMusicQueue() }
                  ),
                  DockQuickAction(
                    id = "recap",
                    label = quickRecapLabel,
                    icon = Icons.Rounded.Insights,
                    onClick = { showMonthlyRecapStory = true }
                  ),
                  DockQuickAction(
                    id = "orbi",
                    label = quickOrbiLabel,
                    icon = Icons.Rounded.MusicNote,
                    onClick = { showOrbiCompanionSheet = true }
                  )
                ),
                1 to listOf(
                  DockQuickAction(
                    id = "output",
                    label = quickOutputLabel,
                    icon = Icons.Rounded.Headphones,
                    onClick = { showMediaOutputSheet = true }
                  ),
                  DockQuickAction(
                    id = "eq",
                    label = quickEqLabel,
                    icon = Icons.Rounded.GraphicEq,
                    onClick = { showEqualizerFromIsland = true }
                  )
                ),
                2 to buildList {
                  add(
                    DockQuickAction(
                      id = "studio",
                      label = "Studio",
                      icon = Icons.Rounded.AutoAwesome,
                      onClick = { showStudioHub = true }
                    )
                  )
                  add(
                    DockQuickAction(
                      id = "downloads",
                      label = quickDownloadsLabel,
                      icon = Icons.Rounded.DownloadForOffline,
                      onClick = { showDownloadQueueSheet = true }
                    )
                  )
                  if (currentSong != null) {
                    add(
                      DockQuickAction(
                        id = "player",
                        label = quickPlayerLabel,
                        icon = Icons.Rounded.MusicNote,
                        onClick = { showNowPlaying = true }
                      )
                    )
                  }
                },
                3 to listOf(
                  DockQuickAction(
                    id = "eq_settings",
                    label = quickEqLabel,
                    icon = Icons.Rounded.GraphicEq,
                    onClick = { showEqualizerFromIsland = true }
                  ),
                  DockQuickAction(
                    id = "widgets",
                    label = quickWidgetsLabel,
                    icon = Icons.Rounded.Widgets,
                    onClick = { showWidgetCustomizer = true }
                  ),
                  DockQuickAction(
                    id = "desktop",
                    label = quickDesktopLabel,
                    icon = Icons.Rounded.DesktopWindows,
                    onClick = { pcDesktopModeOverride = !isPcDesktopMode }
                  )
                )
              )
            }

            AurixCleanDock(
              tabs = navTabs,
              selectedIndex = selectedIndex,
              onSelect = { index -> currentScreen = screens[index] },
              darkTheme = darkTheme,
              amoledTheme = amoledTheme,
              reducedMotion = effectiveReducedMotion,
              blurDp = effectiveGlassBlur.coerceIn(0f, 40f).dp,
              glassOpacity = effectiveGlassOpacity,
              hazeStateOverride = dockHazeState,
              quickActionsByTab = dockQuickActions
            )
          }
        }
      }

      // Now Playing Full-Screen Sheet (120Hz GPU spring-coupled rise from Mini-Player)
      AnimatedVisibility(
        visible = isNowPlayingOpen,
        enter = if (effectiveReducedMotion) {
          fadeIn(snap())
        } else {
          slideInVertically(
            animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
          ) { (it * 0.48f).roundToInt() } +
            scaleIn(
              initialScale = 0.95f,
              transformOrigin = TransformOrigin(0.5f, 0.92f),
              animationSpec = spring(dampingRatio = 0.88f, stiffness = 420f)
            ) +
            fadeIn(tween(150, easing = AurixEase))
        },
        exit = if (effectiveReducedMotion) {
          fadeOut(snap())
        } else {
          slideOutVertically(
            animationSpec = spring(dampingRatio = 0.92f, stiffness = 480f)
          ) { (it * 0.58f).roundToInt() } +
            scaleOut(
              targetScale = 0.95f,
              transformOrigin = TransformOrigin(0.5f, 0.92f),
              animationSpec = tween(180, easing = AurixEase)
            ) +
            fadeOut(tween(140, easing = AurixEase))
        }
      ) {
        retainedSheetSong?.let { song ->
          val isStudioFourSkin = playerSkinId == AurixPlayerSkin.NOIR_POSTER.id ||
            playerSkinId == AurixPlayerSkin.LIQUID_GLASS.id ||
            playerSkinId == AurixPlayerSkin.CASSETTE.id ||
            playerSkinId == AurixPlayerSkin.SWISS_EDITORIAL.id
          val isSelfClockedSkin = isStudioFourSkin ||
            playerSkinId == AurixPlayerSkin.CINEMATIC_BLUE.id ||
            playerSkinId == AurixPlayerSkin.THEATER_CINEMA.id ||
            playerSkinId == AurixPlayerSkin.REELS_VERTICAL.id ||
            playerSkinId == AurixPlayerSkin.EDITORIAL.id ||
            playerSkinId == AurixPlayerSkin.RADIAL.id
          val needsSpectrumBars = playerSkinId == AurixPlayerSkin.CLASSIC.id ||
            playerSkinId == AurixPlayerSkin.CINEMATIC_BLUE.id
          val nowPlayingPosition = if (isSelfClockedSkin) {
            0L
          } else {
            val pos by viewModel.currentPosition.collectAsStateWithLifecycle()
            pos
          }
          val nowPlayingSpectrum = if (!needsSpectrumBars) {
            FloatArray(0)
          } else {
            val spec by viewModel.spectrumBars.collectAsStateWithLifecycle()
            spec
          }
          val nowPlayingBeatEnergy = if (!needsSpectrumBars) {
            0f
          } else {
            remember(nowPlayingSpectrum, isPlaying, reducedMotion) {
              computeOrbiBeatEnergy(nowPlayingSpectrum, isPlaying, reducedMotion)
            }
          }
          NowPlayingSheet(
            song = song,
            isPlaying = isPlaying,
            currentPositionMs = nowPlayingPosition,
            positionProvider = { viewModel.getLivePlaybackPositionMs() },
            durationMs = durationMs,
            lyricsResult = lyrics,
            lyricOffsetMs = lyricOffsetMs,
            dynamicBg = dynamicBg,
            reducedMotion = reducedMotion,
            shuffleEnabled = shuffleEnabled,
            repeatEnabled = repeatEnabled,
            playbackSpeed = playbackSpeed,
            sleepMinutes = sleepMinutes,
            sleepRemainingSeconds = sleepRemainingSeconds,
            sleepEndOfTrack = sleepEndOfTrack,
            sleepFadeOutEnabled = sleepTimerFadeOut,
            onPlayPause = { viewModel.togglePlayPause() },
            onNext = { viewModel.nextTrack() },
            onPrevious = { viewModel.previousTrack() },
            onToggleShuffle = { viewModel.toggleShuffle() },
            onToggleRepeat = { viewModel.toggleRepeat() },
            onCycleSpeed = { viewModel.cyclePlaybackSpeed() },
            onSetPlaybackSpeed = { viewModel.setPlaybackSpeed(it) },
            onCycleSleep = { viewModel.cycleSleepTimer() },
            onSetSleepMinutes = { viewModel.setSleepTimerMinutes(it) },
            onSetSleepEndOfTrack = { viewModel.setSleepEndOfTrack() },
            onCancelSleep = { viewModel.cancelSleepTimer() },
            onToggleSleepFadeOut = { viewModel.setSleepTimerFadeOut(it) },
            onSeek = { viewModel.seekTo(it) },
            onFavorite = { viewModel.toggleFavorite(song) },
            onClose = { showNowPlaying = false },
            onLineClick = { viewModel.seekTo(it) },
            onAlignLine = { viewModel.alignLyricsToTimestamp(it) },
            onAdjustOffset = { viewModel.adjustLyricOffset(it) },
            onResetOffset = { viewModel.resetLyricOffset() },
            onRetryLyrics = { viewModel.retryLyrics() },
            hasLyrics = song.id in verifiedLyricsIds,
            equalizerState = equalizerState,
            audioOutputInfo = audioOutputInfo,
            connectedAudioDevices = connectedAudioDevices,
            onToggleEqualizer = { viewModel.setEqualizerEnabled(it) },
            onSelectEqPreset = { viewModel.selectEqualizerPreset(it) },
            onEqBandLevelChanged = { idx, level -> viewModel.setEqualizerBandLevel(idx, level) },
            onEqBassBoostChanged = { viewModel.setBassBoostStrength(it) },
            onEqVirtualizerChanged = { viewModel.setVirtualizerStrength(it) },
            onResetEq = { viewModel.resetEqualizer() },
            onToggleLoudnessNorm = { viewModel.setLoudnessNormEnabled(it) },
            onLoudnessTargetGainChanged = { viewModel.setLoudnessTargetGainMb(it) },
            onReplayGainModeChanged = { viewModel.setReplayGainMode(it) },
            onReplayGainPreampChanged = { viewModel.setReplayGainPreampDb(it) },
            onReplayGainPreventClippingChanged = { viewModel.setReplayGainPreventClipping(it) },
            onToggleAutoBtEq = { viewModel.setAutoSwitchBluetoothEq(it) },
            onSelectRoutePreset = { route, preset -> viewModel.setEqRoutePreset(route, preset) },
            onEqBandModeChanged = { viewModel.setEqBandMode(it) },
            onSelectAudioFxPreset = { viewModel.selectAudioFxPreset(it) },
            onFxSpeedChanged = { viewModel.setFxSpeed(it) },
            onPitchSemitonesChanged = { viewModel.setPitchSemitones(it) },
            onReverbPresetChanged = { viewModel.setReverbPreset(it) },
            queue = queue,
            djAutoMixEnabled = crossfadeSettings.djAutoMixEnabled,
            beatfadeSeconds = crossfadeSettings.effectiveDurationSeconds.coerceAtLeast(4),
            bpmMatchPercent = crossfadeSettings.activeBpmMatchPercent.takeIf { it > 0 } ?: 92,
            onToggleDjAutoMix = { enabled -> viewModel.setDjAutoMixEnabled(enabled) },
            onOptimizeQueueForDj = { viewModel.optimizeUpcomingQueueForDj() },
            onJumpToQueueIndex = { viewModel.jumpToQueueIndex(it) },
            onMoveQueueItem = { from, to -> viewModel.moveQueueItem(from, to) },
            onRemoveQueueItem = { viewModel.removeQueueItem(it) },
            onClearUpcomingQueue = { viewModel.clearUpcomingQueue() },
            onPlayNextSong = { viewModel.playNext(it) },
            onAddToQueueSong = { viewModel.addToQueue(it) },
            onHideSong = { viewModel.hideSong(song) },
            onBlockArtist = { viewModel.blockArtist(song.artist) },
            onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
            onDeleteSong = if (
              localSongs.any { it.id == song.id } ||
              song.source == "Local" ||
              song.source == "Downloaded" ||
              song.streamUrl.startsWith("file://") ||
              song.streamUrl.startsWith("content://")
            ) {
              {
                viewModel.deleteLocalSong(song)
                showNowPlaying = false
              }
              } else {
                null
              },
            onAddToAlbum = { targetSong -> songForAlbumPicker = targetSong },
            similarSongsProvider = { target -> viewModel.getSimilarSongs(target) },
            onPlaySimilarSong = { similar ->
              val queue = listOf(similar) + viewModel.getSimilarSongs(similar).map { it.song }
              viewModel.playSong(similar, queue)
            },
            moodFlowEnabled = moodFlowEnabled,
            moodFlowPick = moodFlowCurrentPick,
            onToggleMoodFlow = { viewModel.toggleMoodFlow() },
            visualizerEnabled = nowPlayingVisualizerEnabled && !performanceMode,
            onToggleVisualizer = { viewModel.setNowPlayingVisualizerEnabled(it) },
            spectrumBars = nowPlayingSpectrum,
            initialShowLyrics = nowPlayingInitialShowLyrics,
            openViewRequestTrigger = nowPlayingOpenViewTrigger,
            lyricsAnimationStyle = appLyricsAnimStyle,
            developerModeEnabled = developerModeEnabled,
            onOpenLyricsEditor = { showCustomLyricsEditor = true },
            onEditTrackInfo = { target -> editingTrackInfoSong = target },
            orbiMood = effectiveOrbiMood,
            orbiTheme = activeOrbiTheme,
            orbiBeatEnergy = nowPlayingBeatEnergy,
            onOpenOrbiCompanion = { showOrbiCompanionSheet = true },
            widgetCustomizerConfig = widgetCustomizerConfig,
            khmerLyricsFont = khmerLyricsFont,
            autoPlayOnHeadphoneConnect = autoPlayOnHeadphoneConnect,
            onToggleAutoPlayOnHeadphoneConnect = { viewModel.setAutoPlayOnHeadphoneConnect(it) },
            floatingMiniLyricsEnabled = floatingMiniLyricsEnabled,
            onToggleFloatingMiniLyrics = { viewModel.setFloatingMiniLyricsEnabled(it) },
            playerSkinId = playerSkinId,
            onSelectPlayerSkin = { viewModel.setPlayerSkin(it) },
            onApplyPlayerTheme = { chosen ->
              viewModel.setDynamicAlbumTheme(chosen.supportsDynamicBg)
              viewModel.setDynamicBg(chosen.supportsAmbientGlow)
              viewModel.setThemeMode(chosen.themeMode)
              viewModel.setAccentColor(chosen.accentHex)
              viewModel.setPlayerSkin(chosen.id)
            },
            playerSkinSyncApp = playerSkinSyncApp,
            onPlayerSkinSyncAppChanged = { viewModel.setPlayerSkinSyncApp(it) },
            abLoopState = abLoopState,
            onSetAbLoopA = { viewModel.setAbLoopPointA() },
            onSetAbLoopB = { viewModel.setAbLoopPointB() },
            onToggleAbLoopQuick = { viewModel.toggleAbLoopQuick() },
            onNudgeAbLoopA = { viewModel.nudgeAbLoopA(it) },
            onNudgeAbLoopB = { viewModel.nudgeAbLoopB(it) },
            onClearAbLoop = { viewModel.clearAbLoop() },
            khmerTranslationState = lyricsKhmerTranslationState,
            onToggleKhmerTranslation = { viewModel.toggleLyricsKhmerTranslation() },
            onRetryKhmerTranslation = { viewModel.retryLyricsKhmerTranslation() },
            currentLanguage = currentLanguage,
            onSetLanguage = { viewModel.setLanguage(it) },
            freeScrollCollapseEnabled = miniPlayerFreeScrollEnabled
          )
        }
      }

      // GPU Shared Cover Art Morph Ghost Layer (MiniPlayer thumbnail <-> Full Player stage)
      val morphSong = retainedSheetSong
      if (coverMorphActive && !effectiveReducedMotion && morphSong != null) {
        BoxWithConstraints(modifier = Modifier.matchParentSize()) {
          val morphDensity = LocalDensity.current
          val rootWidthPx = with(morphDensity) { maxWidth.toPx() }
          val rootHeightPx = with(morphDensity) { maxHeight.toPx() }
          val targetCoverSize = minOf(maxWidth * 0.74f, 300.dp)
          val targetCoverSizePx = with(morphDensity) { targetCoverSize.toPx() }
          val startBounds = miniArtworkRect
          val startSizePx = startBounds?.width?.takeIf { it > 4f }
            ?: with(morphDensity) { 46.dp.toPx() }
          val startLeftPx = startBounds?.left ?: with(morphDensity) { 26.dp.toPx() }
          val startTopPx = startBounds?.top ?: (rootHeightPx - with(morphDensity) { 172.dp.toPx() })
          val targetLeftPx = (rootWidthPx - targetCoverSizePx) * 0.5f
          val targetTopPx = (rootHeightPx * 0.165f).coerceAtLeast(with(morphDensity) { 96.dp.toPx() })

          Box(
            modifier = Modifier
              .size(targetCoverSize)
              .graphicsLayer {
                val p = coverMorphProgress.value.coerceIn(0f, 1.04f)
                val clamped = p.coerceIn(0f, 1f)
                val minScale = (startSizePx / targetCoverSizePx).coerceIn(0.1f, 1f)
                val scale = lerp(minScale, 1f, p)
                val startCenterX = startLeftPx + startSizePx * 0.5f
                val startCenterY = startTopPx + startSizePx * 0.5f
                val targetCenterX = targetLeftPx + targetCoverSizePx * 0.5f
                val targetCenterY = targetTopPx + targetCoverSizePx * 0.5f
                val curCenterX = lerp(startCenterX, targetCenterX, p)
                val curCenterY = lerp(startCenterY, targetCenterY, p)
                translationX = curCenterX - targetCoverSizePx * 0.5f
                translationY = curCenterY - targetCoverSizePx * 0.5f
                scaleX = scale
                scaleY = scale
                alpha = kotlin.math.sin(clamped * kotlin.math.PI).toFloat().coerceIn(0f, 1f) * 0.92f
                val corner = lerp(23.dp.toPx() / minScale.coerceAtLeast(0.15f), 26.dp.toPx(), clamped)
                shape = RoundedCornerShape(corner.coerceAtLeast(0f))
                clip = true
              }
          ) {
            SongArtwork(
              song = morphSong,
              modifier = Modifier.fillMaxSize(),
              cornerRadius = 26.dp,
              iconSize = 48.dp
            )
          }
        }
      }

      // Floating Mini Lyrics Overlay (In-App PiP Pill) while browsing Home, Search, Library, Album, or Insights
      if (
        launchSplashDismissed &&
        floatingMiniLyricsEnabled &&
        currentSong != null &&
        !isNowPlayingOpen &&
        !showMonthlyRecapStory
      ) {
        FloatingMiniLyricsOverlay(
          visible = true,
          song = currentSong,
          isPlaying = isPlaying,
          positionFlow = viewModel.currentPosition,
          lyricsResult = lyrics,
          lyricOffsetMs = lyricOffsetMs,
          khmerLyricsFont = khmerLyricsFont,
          accentColor = MaterialTheme.colorScheme.primary,
          reducedMotion = reducedMotion,
          onOpenFullLyrics = {
            nowPlayingInitialShowLyrics = true
            nowPlayingOpenViewTrigger++
            showNowPlaying = true
          },
          onTogglePlayPause = { viewModel.togglePlayPause() },
          onClosePip = { viewModel.setFloatingMiniLyricsEnabled(false) }
        )
      }

      if (showMediaOutputSheet) {
        MediaOutputSheet(
          outputInfo = audioOutputInfo,
          connectedDevices = connectedAudioDevices,
          equalizerState = equalizerState,
          accentColor = MaterialTheme.colorScheme.primary,
          onToggleAutoRouteEq = { viewModel.setAutoSwitchBluetoothEq(it) },
          onSelectRoutePreset = { route, preset -> viewModel.setEqRoutePreset(route, preset) },
          onOpenEqualizer = { showEqualizerFromIsland = true },
          onDismiss = { showMediaOutputSheet = false },
          autoPlayOnConnect = autoPlayOnHeadphoneConnect,
          onToggleAutoPlayOnConnect = { viewModel.setAutoPlayOnHeadphoneConnect(it) },
          floatingMiniLyricsEnabled = floatingMiniLyricsEnabled,
          onToggleFloatingMiniLyrics = { viewModel.setFloatingMiniLyricsEnabled(it) }
        )
      }

      if (showEqualizerFromIsland) {
        EqualizerSheet(
          state = equalizerState,
          onToggleEnabled = { viewModel.setEqualizerEnabled(it) },
          onSelectPreset = { viewModel.selectEqualizerPreset(it) },
          onBandLevelChanged = { idx, level -> viewModel.setEqualizerBandLevel(idx, level) },
          onBassBoostChanged = { viewModel.setBassBoostStrength(it) },
          onVirtualizerChanged = { viewModel.setVirtualizerStrength(it) },
          onToggleLoudnessNorm = { viewModel.setLoudnessNormEnabled(it) },
          onLoudnessTargetGainChanged = { viewModel.setLoudnessTargetGainMb(it) },
          onReplayGainModeChanged = { viewModel.setReplayGainMode(it) },
          onReplayGainPreampChanged = { viewModel.setReplayGainPreampDb(it) },
          onReplayGainPreventClippingChanged = { viewModel.setReplayGainPreventClipping(it) },
          onToggleAutoBtEq = { viewModel.setAutoSwitchBluetoothEq(it) },
          onSelectRoutePreset = { route, preset -> viewModel.setEqRoutePreset(route, preset) },
          onEqBandModeChanged = { viewModel.setEqBandMode(it) },
          onSelectAudioFxPreset = { viewModel.selectAudioFxPreset(it) },
          onFxSpeedChanged = { viewModel.setFxSpeed(it) },
          onPitchSemitonesChanged = { viewModel.setPitchSemitones(it) },
          onReverbPresetChanged = { viewModel.setReverbPreset(it) },
          onReset = { viewModel.resetEqualizer() },
          onDismiss = { showEqualizerFromIsland = false }
        )
      }

      if (showOrbiCompanionSheet) {
        val sheetSpectrum by viewModel.spectrumBars.collectAsStateWithLifecycle()
        val sheetBeatEnergy = remember(sheetSpectrum, isPlaying, reducedMotion) {
          computeOrbiBeatEnergy(sheetSpectrum, isPlaying, reducedMotion)
        }
        OrbiCompanionSheet(
          mood = effectiveOrbiMood,
          moodOverride = orbiMoodOverride,
          selectedTheme = activeOrbiTheme,
          badges = orbiMilestoneBadges,
          isPlaying = isPlaying,
          reducedMotion = reducedMotion,
          darkTheme = darkTheme,
          beatEnergy = sheetBeatEnergy,
          totalPlays = orbiTotalPlays,
          favoritesCount = favorites.size,
          topVibeLabel = orbiTopVibeLabel,
          onSelectTheme = { theme -> viewModel.setOrbiCompanionTheme(theme.id) },
          onSelectMoodOverride = { overrideMood -> orbiMoodOverride = overrideMood },
          onOpenInsights = {
            showOrbiCompanionSheet = false
            currentScreen = Screen.Insights
          },
          onDismiss = { showOrbiCompanionSheet = false }
        )
      }

      if (showWidgetCustomizer) {
        val customizerPosition by viewModel.currentPosition.collectAsStateWithLifecycle()
        val previewLyricSnap = remember(lyrics, customizerPosition, lyricOffsetMs) {
          com.example.widget.AurixWidgetController.resolveSyncedLyricLines(
            syncedLines = lyrics?.synced,
            plainLyrics = lyrics?.plain,
            positionMs = customizerPosition,
            lyricOffsetMs = lyricOffsetMs,
            noLyricsLabel = ""
          )
        }
        WidgetCustomizerScreen(
          initialConfig = widgetCustomizerConfig,
          artworkUrl = currentSong?.artworkUrl,
          songTitle = currentSong?.title.orEmpty(),
          songArtist = currentSong?.artist.orEmpty(),
          currentLyricLine = if (previewLyricSnap.hasLyrics) previewLyricSnap.currentLine else "",
          nextLyricLine = if (previewLyricSnap.hasLyrics) previewLyricSnap.nextLine else "",
          hasLyrics = previewLyricSnap.hasLyrics,
          reducedMotion = reducedMotion,
          developerModeEnabled = developerModeEnabled,
          onSaveConfig = { viewModel.saveWidgetCustomizerConfig(it) },
          onResetConfig = { viewModel.resetWidgetCustomizerConfig() },
          onRebuildWidgetBitmap = { viewModel.rebuildWidgetBitmapNow() },
          onClose = { showWidgetCustomizer = false }
        )
      }

      val editorSong = currentSong
      if (showCustomLyricsEditor && editorSong != null) {
        CustomLyricsEditorScreen(
          song = editorSong,
          currentLyrics = lyrics,
          initialGlobalOffsetMs = lyricOffsetMs,
          isPlaying = isPlaying,
          playbackSpeed = playbackSpeed,
          positionProvider = { viewModel.getLivePlaybackPositionMs() },
          lyricsAnimationStyle = appLyricsAnimStyle,
          reducedMotion = reducedMotion,
          loadInitialCustomLrc = { viewModel.getCustomLyricsEntity(editorSong.id)?.lrcText },
          loadDraft = { viewModel.getLyricsEditorDraft(editorSong.id) },
          onAutoSaveDraft = { draft -> viewModel.saveLyricsEditorDraft(editorSong.id, draft) },
          onClearDraft = { viewModel.clearLyricsEditorDraft(editorSong.id) },
          onPlayPause = { viewModel.togglePlayPause() },
          onSeekTo = { viewModel.seekTo(it) },
          onSetPlaybackSpeed = { viewModel.setPlaybackSpeed(it) },
          onSaveCustomLyrics = { lrcText, offsetMs ->
            viewModel.saveCustomLyrics(editorSong, lrcText, offsetMs)
          },
          onDeleteCustomLyrics = {
            viewModel.deleteCustomLyrics(editorSong.id, editorSong)
          },
          onClose = { showCustomLyricsEditor = false }
        )
      }

      if (showStudioHub) {
        AurixStudioHubSheet(
          currentSong = currentSong,
          customLyricsCount = allCustomLyrics.size,
          albumsCount = libraryAlbums.size,
          onOpenLyricsSyncStudio = {
            if (currentSong != null) {
              showCustomLyricsEditor = true
            }
          },
          onOpenLyricVideoMaker = {
            if (currentSong != null) {
              showShareLyricsFromStudio = true
            }
          },
          onOpenCoverArtStudio = {
            val firstAlbum = libraryAlbums.firstOrNull()
            if (firstAlbum != null) {
              viewModel.openAlbum(firstAlbum.albumId)
              albumReturnScreen = currentScreen
              currentScreen = Screen.Album
            } else {
              libraryTab = 3
              currentScreen = Screen.Library
            }
          },
          onOpenWidgetStudio = { showWidgetCustomizer = true },
          onOpenMonthlyRecap = { showMonthlyRecapStory = true },
          onOpenInsights = { currentScreen = Screen.Insights },
          onOpenEqualizer = { showEqualizerFromIsland = true },
          onDismiss = { showStudioHub = false }
        )
      }

      if (showShareLyricsFromStudio && currentSong != null) {
        ShareLyricsSheet(
          song = currentSong!!,
          lyricsResult = lyrics,
          currentPositionMs = viewModel.getLivePlaybackPositionMs(),
          positionProvider = { viewModel.getLivePlaybackPositionMs() },
          isPlaying = isPlaying,
          lyricsAnimationStyle = appLyricsAnimStyle,
          lyricOffsetMs = lyricOffsetMs,
          reducedMotion = effectiveReducedMotion,
          onDismiss = { showShareLyricsFromStudio = false }
        )
      }

      albumDetailSong?.let { detailTarget ->
        SongDetailsSheet(
          song = detailTarget,
          hasLyrics = detailTarget.id in verifiedLyricsIds,
          isPlaying = currentSong?.id == detailTarget.id && isPlaying,
          reducedMotion = reducedMotion,
          similarSongs = remember(detailTarget) { viewModel.getSimilarSongs(detailTarget) },
          onSelectSimilarSong = { similar ->
            albumDetailSong = null
            val queue = listOf(similar) + viewModel.getSimilarSongs(similar).map { it.song }
            viewModel.playSong(similar, queue)
          },
          onDismiss = { albumDetailSong = null },
          onPlay = {
            albumDetailSong = null
            viewModel.playSong(detailTarget, albumTracks)
          },
          onFavorite = { viewModel.toggleFavorite(detailTarget) },
          onShare = {
            albumDetailSong = null
            val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
              type = "text/plain"
              putExtra(android.content.Intent.EXTRA_TEXT, "${detailTarget.title} — ${detailTarget.artist}")
            }
            runCatching {
              context.startActivity(android.content.Intent.createChooser(shareIntent, null))
            }.onFailure { err ->
              viewModel.reportError("Unable to Share Track", err)
            }
          },
          onHideSong = {
            albumDetailSong = null
            viewModel.hideSong(detailTarget)
          },
          onBlockArtist = {
            albumDetailSong = null
            viewModel.blockArtist(detailTarget.artist)
          },
          onAddToAlbum = {
            albumDetailSong = null
            songForAlbumPicker = detailTarget
          },
          onPlayNext = { viewModel.playNext(detailTarget) },
          onAddToQueue = { viewModel.addToQueue(detailTarget) },
          onEditTrackInfo = { editingTrackInfoSong = detailTarget },
          onOpenArtist = {
            albumDetailSong = null
            openArtistPage(detailTarget.artist)
          }
        )
      }

      songForAlbumPicker?.let { pickerSong ->
        AddSongToAlbumSheet(
          song = pickerSong,
          albums = libraryAlbums,
          onDismiss = { songForAlbumPicker = null },
          onSelectAlbum = { album -> viewModel.addSongToAlbum(album.albumId, pickerSong) },
          onCreateAlbumWithSong = { title, artist, year ->
            viewModel.createAlbumWithSong(title, artist, year, pickerSong)
          }
        )
      }

      // YouTube Format Picker Sheet when invoked from Home or Popular YouTube Detail
      if (currentScreen !is Screen.Search && formatSheetState !is YoutubeFormatSheetState.Closed) {
        YoutubeFormatPickerSheet(
          state = formatSheetState,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          onDismiss = { viewModel.closeYoutubeFormatSheet() },
          onSelectFormat = { viewModel.selectFormatSheetOption(it) },
          onPlayNow = { viewModel.playFromFormatSheet() },
          onDownload = { viewModel.downloadFromFormatSheet(context) },
          onRetry = {
            val errState = formatSheetState as? YoutubeFormatSheetState.Error
            if (errState != null) {
              viewModel.openYoutubeFormatSheet(errState.song)
            }
          },
          onOpenMySongs = {
            viewModel.closeYoutubeFormatSheet()
            libraryTab = 0
            currentScreen = Screen.Library
          }
        )
      }

      // One-time What's New bottom sheet on Home after first launch on new version
      if (launchSplashDismissed && showWhatsNewSheet && currentScreen is Screen.Home && !isNowPlayingOpen) {
        WhatsNewBottomSheet(
          reducedMotion = reducedMotion,
          onOpenUpdatesTab = { currentScreen = Screen.Settings },
          onDismiss = { viewModel.dismissWhatsNewSheet() }
        )
      }

      if (showDownloadQueueSheet) {
        val usedStorageMb = remember(downloadQueueItems, downloadedSongIds) {
          com.example.data.BackgroundDownloadRegistry.computeOfflineStorageMb(context)
        }
        DownloadQueueSheet(
          items = downloadQueueItems,
          darkTheme = darkTheme,
          onDismiss = { showDownloadQueueSheet = false },
          onCancelItem = { viewModel.cancelDownloadItem(it) },
          onRetryItem = { viewModel.retryDownloadItem(context, it) },
          onCancelAll = { viewModel.cancelAllDownloads() },
          onRetryAllFailed = { viewModel.retryAllFailedDownloads(context) },
          onClearFinished = { viewModel.clearFinishedDownloads() },
          wifiOnly = downloadWifiOnly,
          storageCapMb = downloadStorageCapMb,
          usedStorageMb = usedStorageMb,
          onToggleWifiOnly = { viewModel.setDownloadWifiOnly(it) },
          onSelectStorageCapMb = { viewModel.setDownloadStorageCapMb(it) }
        )
      }

      if (showMonthlyRecapStory) {
        MonthlyRecapStoryOverlay(
          recap = monthlyRecap,
          accentColor = MaterialTheme.colorScheme.primary,
          reducedMotion = reducedMotion,
          onClose = { showMonthlyRecapStory = false }
        )
      }

      editingTrackInfoSong?.let { editTarget ->
        EditTrackInfoSheet(
          song = editTarget,
          existingOverride = trackOverrides[editTarget.id],
          onSave = { override ->
            viewModel.saveTrackMetadataOverride(override, embedIntoFile = false, targetSong = editTarget)
            editingTrackInfoSong = null
          },
          onSaveWithEmbed = { override, embedIntoFile ->
            viewModel.saveTrackMetadataOverride(override, embedIntoFile = embedIntoFile, targetSong = editTarget)
            editingTrackInfoSong = null
          },
          reducedMotion = reducedMotion,
          onReset = {
            viewModel.clearTrackMetadataOverride(editTarget.id)
            editingTrackInfoSong = null
          },
          onFindOfficialCover = { editedTitle, editedArtist ->
            viewModel.findOfficialCoverForTrackPreview(editedTitle, editedArtist, editTarget)
          },
          onBrowseOfficialCovers = { editedTitle, editedArtist ->
            officialCoverFinderSingleSong = editTarget.copy(
              title = editedTitle.trim().ifBlank { editTarget.title },
              artist = editedArtist.trim().ifBlank { editTarget.artist }
            )
            officialCoverFinderPreselectedIds = emptySet()
            editingTrackInfoSong = null
            showOfficialCoverFinderSheet = true
          },
          onDismiss = { editingTrackInfoSong = null }
        )
      }

      batchTagSongs?.let { targetSongs ->
        BatchTagEditorSheet(
          songs = targetSongs,
          batchTagProgress = batchTagProgress,
          reducedMotion = reducedMotion,
          onApplyBatchTags = { songs, req -> viewModel.applyBatchTagOverrides(songs, req) },
          onDismiss = { batchTagSongs = null }
        )
      }

      if (showSmartRuleBuilder) {
        SmartRuleBuilderDialog(
          reducedMotion = reducedMotion,
          onSaveRule = { rule -> viewModel.addCustomSmartPlaylistRule(rule) },
          onDismiss = { showSmartRuleBuilder = false }
        )
      }

      if (showOfficialCoverFinderSheet) {
        val finderSongs = remember(localSongs, favorites, recentlyPlayed) {
          (localSongs + favorites + recentlyPlayed).distinctBy { it.id }
        }
        OfficialCoverFinderSheet(
          songs = finderSongs,
          initialSingleSong = officialCoverFinderSingleSong,
          initialSelectedIds = officialCoverFinderPreselectedIds,
          isBatchFinding = isFindingLocalCovers,
          batchProgress = localCoverSearchProgress,
          onBatchFindCovers = { targetSongs, includeExisting, quality ->
            viewModel.findLocalSongCovers(
              songs = targetSongs,
              includeSongsWithExistingCovers = includeExisting,
              quality = quality,
              allowCatalogFallback = true,
              notifyWhenNoneFound = true,
              embedIntoAudioFiles = true
            )
          },
          onBatchFindCoversWithEmbed = { targetSongs, includeExisting, quality, embedIntoAudio ->
            viewModel.findLocalSongCovers(
              songs = targetSongs,
              includeSongsWithExistingCovers = includeExisting,
              quality = quality,
              allowCatalogFallback = true,
              notifyWhenNoneFound = true,
              embedIntoAudioFiles = embedIntoAudio
            )
          },
          onSearchCandidates = { target, customTitle, customArtist, quality ->
            viewModel.searchOfficialCoverCandidatesForSong(
              song = target,
              customTitle = customTitle,
              customArtist = customArtist,
              quality = quality
            )
          },
          onApplyCandidate = { target, candidate, quality, lyrics ->
            viewModel.applySelectedOfficialCoverCandidate(
              song = target,
              candidate = candidate,
              quality = quality,
              verifiedLyrics = lyrics,
              embedIntoAudioFile = true
            )
          },
          onApplyCandidateWithEmbed = { target, candidate, quality, lyrics, embedIntoAudio ->
            viewModel.applySelectedOfficialCoverCandidate(
              song = target,
              candidate = candidate,
              quality = quality,
              verifiedLyrics = lyrics,
              embedIntoAudioFile = embedIntoAudio
            )
          },
          reducedMotion = reducedMotion,
          onDismiss = {
            showOfficialCoverFinderSheet = false
            officialCoverFinderSingleSong = null
            officialCoverFinderPreselectedIds = emptySet()
          }
        )
      }

      // Optional Mandatory Critical Update Dialog
      val mandatoryRelease = updateUiState.latestRelease?.takeIf {
        it.isMandatory &&
          com.example.data.UpdateManager.isReleaseNewerThanInstalled(updateUiState.installed, it) &&
          updateUiState.stage != UpdateStage.Idle &&
          updateUiState.stage != UpdateStage.Done
      }
      if (mandatoryRelease != null) {
        val isDownloading = updateUiState.stage == UpdateStage.Downloading && !updateUiState.isPaused
        val isValidated = updateUiState.isValidatedReady
        var mandatoryCooldownSec by remember(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
          mutableIntStateOf(
            if (updateUiState.stage == UpdateStage.Error) updateUiState.retryCooldownSeconds else 0
          )
        }
        LaunchedEffect(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
          if (updateUiState.stage == UpdateStage.Error && updateUiState.retryCooldownSeconds > 0) {
            mandatoryCooldownSec = updateUiState.retryCooldownSeconds
            while (mandatoryCooldownSec > 0) {
              kotlinx.coroutines.delay(1000L)
              mandatoryCooldownSec = (mandatoryCooldownSec - 1).coerceAtLeast(0)
            }
          } else {
            mandatoryCooldownSec = 0
          }
        }
        val isMandatoryCoolingDown = updateUiState.stage == UpdateStage.Error && mandatoryCooldownSec > 0
        val localizedDialogError = when (updateUiState.errorKind) {
          com.example.data.UpdateDownloadErrorKind.Http404ReleaseBuilding -> stringResource(id = R.string.update_error_404_building)
          com.example.data.UpdateDownloadErrorKind.NoInternet -> stringResource(id = R.string.update_error_no_internet)
          com.example.data.UpdateDownloadErrorKind.Timeout -> stringResource(id = R.string.update_error_timeout)
          com.example.data.UpdateDownloadErrorKind.Server5xx -> stringResource(id = R.string.update_error_server_5xx)
          com.example.data.UpdateDownloadErrorKind.Generic -> stringResource(id = R.string.update_error_generic)
          com.example.data.UpdateDownloadErrorKind.None,
          com.example.data.UpdateDownloadErrorKind.Custom -> updateUiState.errorMessage
        }
        AlertDialog(
          onDismissRequest = {},
          properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
          title = { Text("Critical Update Required (${mandatoryRelease.tagName})") },
          text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                "Installed: v${updateUiState.installed.versionName} (code ${updateUiState.installed.versionCode})\n" +
                  "Latest: ${mandatoryRelease.tagName} (code ${mandatoryRelease.versionCode})"
              )
              if (mandatoryRelease.formattedNotes.isNotBlank()) {
                Text(mandatoryRelease.formattedNotes, style = MaterialTheme.typography.bodySmall)
              }
              if (isDownloading) {
                LinearProgressIndicator(
                  progress = { if (updateUiState.progress >= 0f) updateUiState.progress else 0.35f },
                  modifier = Modifier.fillMaxWidth()
                )
              }
              if (updateUiState.stage == UpdateStage.Error && !localizedDialogError.isNullOrBlank()) {
                Text(
                  text = localizedDialogError,
                  color = MaterialTheme.colorScheme.error,
                  style = MaterialTheme.typography.bodySmall
                )
              }
            }
          },
          confirmButton = {
            Button(
              enabled = !isDownloading && !isMandatoryCoolingDown,
              onClick = {
                if (isValidated) viewModel.installDownloadedApk(context)
                else viewModel.downloadAndInstallUpdate(context)
              }
            ) {
              Text(
                when {
                  isDownloading -> "Downloading..."
                  isValidated -> "Install Update"
                  updateUiState.stage == UpdateStage.Error -> if (isMandatoryCoolingDown) {
                    stringResource(id = R.string.update_retry_countdown, mandatoryCooldownSec)
                  } else {
                    stringResource(id = R.string.update_retry_button)
                  }
                  else -> "Download & Install"
                }
              )
            }
          }
        )
      }
    }
  }
}

fun parseHexColor(hex: String, darkTheme: Boolean = false): Color {
  if (hex.equals("#007AFF", ignoreCase = true) || hex.equals("#3B77F5", ignoreCase = true) || hex.equals("#0A84FF", ignoreCase = true)) {
    return if (darkTheme) AccentBlueDark else AccentBlue
  }
  return try {
    Color(android.graphics.Color.parseColor(hex))
  } catch (e: Exception) {
    if (darkTheme) AccentBlueDark else AccentBlue
  }
}

@Composable
private fun AurixSearchScreenDestination(
  viewModel: AurixViewModel,
  context: android.content.Context,
  currentSong: com.example.model.Song?,
  isPlaying: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  songDownloadProgress: Map<String, Float>,
  downloadedSongIds: Set<String>,
  resolvingSongId: String?,
  formatSheetState: YoutubeFormatSheetState,
  verifiedLyricsIds: Set<String>,
  downloadQueueItems: List<com.example.data.DownloadQueueItem>,
  onOpenMySongs: () -> Unit,
  onOpenSavedPlaylistAlbum: (String) -> Unit,
  onOpenDownloadQueue: () -> Unit
) {
  val searchMode by viewModel.searchMode.collectAsStateWithLifecycle()
  val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
  val searchResults by viewModel.searchResults.collectAsStateWithLifecycle()
  val isSearching by viewModel.isSearching.collectAsStateWithLifecycle()
  val searchError by viewModel.searchError.collectAsStateWithLifecycle()
  val searchUiState by viewModel.searchUiState.collectAsStateWithLifecycle()
  val youtubeUrl by viewModel.youtubeUrl.collectAsStateWithLifecycle()
  val youtubeAnalysis by viewModel.youtubeAnalysis.collectAsStateWithLifecycle()
  val youtubePlaylist by viewModel.youtubePlaylist.collectAsStateWithLifecycle()
  val selectedYoutubeFormatId by viewModel.selectedYoutubeFormatId.collectAsStateWithLifecycle()
  val youtubeDownloadState by viewModel.youtubeDownloadState.collectAsStateWithLifecycle()
  val isAnalyzingYoutube by viewModel.isAnalyzingYoutube.collectAsStateWithLifecycle()
  val youtubeError by viewModel.youtubeError.collectAsStateWithLifecycle()
  val playlistSelectionMode by viewModel.playlistSelectionMode.collectAsStateWithLifecycle()
  val selectedPlaylistTrackIds by viewModel.selectedPlaylistTrackIds.collectAsStateWithLifecycle()

  SearchScreen(
    searchMode = searchMode,
    searchQuery = searchQuery,
    searchResults = searchResults,
    isSearching = isSearching,
    searchError = searchError,
    youtubeUrl = youtubeUrl,
    youtubeAnalysis = youtubeAnalysis,
    selectedYoutubeFormatId = selectedYoutubeFormatId,
    youtubeDownloadState = youtubeDownloadState,
    isAnalyzingYoutube = isAnalyzingYoutube,
    youtubeError = youtubeError,
    currentSong = currentSong,
    isPlaying = isPlaying,
    darkTheme = darkTheme,
    reducedMotion = reducedMotion,
    songDownloadProgress = songDownloadProgress,
    downloadedSongIds = downloadedSongIds,
    resolvingSongId = resolvingSongId,
    formatSheetState = formatSheetState,
    verifiedLyricsIds = verifiedLyricsIds,
    onCheckLyrics = { viewModel.ensureLyricsVerified(it) },
    onSearchModeChanged = { viewModel.setSearchMode(it) },
    onSearchQueryChanged = { viewModel.search(it) },
    onYoutubeUrlChanged = { viewModel.setYoutubeUrl(it) },
    onAnalyzeYoutube = { viewModel.analyzeYoutubeUrl() },
    onSelectYoutubeFormat = { viewModel.selectYoutubeFormat(it) },
    onDownloadYoutube = { viewModel.downloadAnalyzedTrack(context) },
    onPlayAnalyzedYoutube = { viewModel.playAnalyzedYoutubeTrack() },
    onOpenMySongs = onOpenMySongs,
    onSongClick = { song, queue -> viewModel.playSong(song, queue) },
    onFavoriteClick = { viewModel.toggleFavorite(it) },
    onDownloadClick = { viewModel.downloadSong(context, it) },
    onYoutubeSongDownloadClick = { viewModel.openYoutubeFormatSheet(it) },
    onCloseFormatSheet = { viewModel.closeYoutubeFormatSheet() },
    onSelectFormatSheetOption = { viewModel.selectFormatSheetOption(it) },
    onPlayFromFormatSheet = { viewModel.playFromFormatSheet() },
    onDownloadFromFormatSheet = { viewModel.downloadFromFormatSheet(context) },
    onRetryFormatSheet = {
      val errState = formatSheetState as? YoutubeFormatSheetState.Error
      if (errState != null) {
        viewModel.openYoutubeFormatSheet(errState.song)
      }
    },
    searchUiState = searchUiState,
    onClearSearch = { viewModel.clearSearch() },
    onRetrySearch = { viewModel.retrySearch() },
    onImmediateSearch = { viewModel.search(it, immediate = true) },
    onReportError = { title, err -> viewModel.reportError(title, err) },
    youtubePlaylist = youtubePlaylist,
    onPlayPlaylist = { shuffle -> viewModel.playLoadedPlaylist(shuffle) },
    onDownloadPlaylist = { viewModel.downloadLoadedPlaylist(context) },
    onSavePlaylist = { viewModel.saveLoadedPlaylist() },
    onOpenSavedPlaylistAlbum = onOpenSavedPlaylistAlbum,
    onOpenPlaylistUrl = { url -> viewModel.openPlaylistFromUrl(url) },
    onClearYoutubeResult = { viewModel.clearYoutubeLinkResult() },
    downloadQueueItems = downloadQueueItems,
    onOpenDownloadQueue = onOpenDownloadQueue,
    playlistSelectionMode = playlistSelectionMode,
    selectedPlaylistTrackIds = selectedPlaylistTrackIds,
    onTogglePlaylistSelectionMode = { viewModel.togglePlaylistSelectionMode() },
    onTogglePlaylistTrackSelection = { viewModel.togglePlaylistTrackSelection(it) },
    onSelectAllPlaylistTracks = { viewModel.selectAllPlaylistTracks() },
    onClearPlaylistTrackSelection = { viewModel.clearPlaylistTrackSelection() },
    onDownloadSelectedPlaylistTracks = { viewModel.downloadSelectedPlaylistTracks(context) },
    onSaveSelectedPlaylistTracks = { viewModel.saveSelectedPlaylistTracks() },
    onCancelPlaylistDownloads = { viewModel.cancelLoadedPlaylistDownloads(context) },
    onImportTracklistOrCsvContent = { rawText, customTitle ->
      viewModel.importTracklistOrCsvContent(rawText, customTitle)
    }
  )
}

@Composable
private fun AurixSettingsScreenDestination(
  viewModel: AurixViewModel,
  currentTheme: String,
  currentAccentHex: String,
  currentLanguage: String,
  dynamicBg: Boolean,
  reducedMotion: Boolean,
  darkTheme: Boolean,
  currentSong: com.example.model.Song?,
  isPlaying: Boolean,
  updateUiState: com.example.data.UpdateUiState,
  equalizerState: com.example.playback.EqualizerUiState,
  crossfadeSettings: com.example.playback.CrossfadeSettings,
  hiddenSongsCount: Int,
  blockedArtistsCount: Int,
  appLyricsAnimStyle: com.example.lyrics.LyricsAnimationStyle,
  widgetLyricsAnimStyle: com.example.lyrics.LyricsAnimationStyle,
  khmerLyricsFont: com.example.ui.theme.KhmerLyricsFont,
  activeWidgetStyle: com.example.widget.WidgetStyle,
  activeNowPlayingWidgetStyle: com.example.widget.NowPlayingWidgetStyle,
  dynamicAlbumTheme: Boolean,
  albumDynamicPalette: com.example.ui.theme.AlbumDynamicPalette?,
  onOpenWidgetCustomizer: () -> Unit,
  onOpenStudioHub: () -> Unit,
  isDesktopMode: Boolean,
  onToggleDesktopMode: () -> Unit,
  autoMusicEnabled: Boolean,
  onAutoMusicEnabledChanged: (Boolean) -> Unit,
  onOpenDownloads: () -> Unit,
  onOpenMonthlyRecap: () -> Unit,
  onOpenCurrentSongLyricsEditor: () -> Unit,
  isBatchDownloadingLyrics: Boolean = false,
  batchLyricsProgress: Pair<Int, Int>? = null,
  localSongsCount: Int = 0,
  onDownloadAllLyricsOffline: () -> Unit = {}
) {
  val githubOwner by viewModel.githubOwner.collectAsStateWithLifecycle()
  val githubRepo by viewModel.githubRepo.collectAsStateWithLifecycle()
  val logoState by viewModel.logoState.collectAsStateWithLifecycle()
  val nowPlayingVisualizerEnabled by viewModel.nowPlayingVisualizerEnabled.collectAsStateWithLifecycle()
  val autoCleanYoutubeTitles by viewModel.autoCleanYoutubeTitles.collectAsStateWithLifecycle()
  val dynamicBgDim by viewModel.dynamicBgDim.collectAsStateWithLifecycle()
  val dynamicBgGlass by viewModel.dynamicBgGlass.collectAsStateWithLifecycle()
  val dynamicBgBlur by viewModel.dynamicBgBlur.collectAsStateWithLifecycle()
  val developerModeUnlocked by viewModel.developerModeUnlocked.collectAsStateWithLifecycle()
  val developerModeEnabled by viewModel.developerModeEnabled.collectAsStateWithLifecycle()
  val allCustomLyrics by viewModel.allCustomLyrics.collectAsStateWithLifecycle()
  val customLyricsDraftCount by viewModel.customLyricsDraftCount.collectAsStateWithLifecycle()
  val widgetCustomizerConfig by viewModel.widgetCustomizerConfig.collectAsStateWithLifecycle()
  val widgetMatchSystemTheme by viewModel.widgetMatchSystemTheme.collectAsStateWithLifecycle()
  val widgetShowLikeButton by viewModel.widgetShowLikeButton.collectAsStateWithLifecycle()
  val widgetShowLyrics by viewModel.widgetShowLyrics.collectAsStateWithLifecycle()
  val playerSkinId by viewModel.playerSkin.collectAsStateWithLifecycle()
  val playerSkinSyncApp by viewModel.playerSkinSyncApp.collectAsStateWithLifecycle()
  val glassBlurRadiusDp by viewModel.navGlassBlur.collectAsStateWithLifecycle()
  val glassSurfaceOpacity by viewModel.glassSurfaceOpacity.collectAsStateWithLifecycle()
  val glassStyle by viewModel.glassStyle.collectAsStateWithLifecycle()
  val glassTint by viewModel.glassTint.collectAsStateWithLifecycle()
  val performanceMode by viewModel.performanceMode.collectAsStateWithLifecycle()
  val lyricsKhmerTranslationEnabled by viewModel.lyricsKhmerTranslationEnabled.collectAsStateWithLifecycle()
  val miniPlayerFreeScrollEnabled by viewModel.miniPlayerFreeScrollEnabled.collectAsStateWithLifecycle()
  val backupBusy by viewModel.backupBusy.collectAsStateWithLifecycle()
  val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()

  SettingsScreen(
    currentTheme = currentTheme,
    currentAccentHex = currentAccentHex,
    currentLanguage = currentLanguage,
    dynamicBg = dynamicBg,
    reducedMotion = reducedMotion,
    darkTheme = darkTheme,
    hasCurrentSong = currentSong != null,
    githubOwner = githubOwner,
    githubRepo = githubRepo,
    updateUiState = updateUiState,
    onGithubOwnerChanged = { viewModel.setGithubOwner(it) },
    onGithubRepoChanged = { viewModel.setGithubRepo(it) },
    onCheckUpdate = { viewModel.checkForUpdates(it) },
    onDownloadOrInstallUpdate = { viewModel.downloadAndInstallUpdate(it) },
    onPauseDownload = { viewModel.pauseUpdateDownload() },
    onCancelDownload = { viewModel.cancelUpdateDownload() },
    onRetryUpdate = { viewModel.retryUpdateAction() },
    onOpenInstallSettings = { viewModel.openUnknownAppsSettings() },
    onRestartApp = { viewModel.restartApp(it) },
    onOpenGitHubRepo = { viewModel.openGitHubRepo(it) },
    onThemeChanged = { viewModel.setThemeMode(it) },
    onAccentChanged = { viewModel.setAccentColor(it) },
    onLanguageChanged = { viewModel.setLanguage(it) },
    onDynamicBgChanged = { viewModel.setDynamicBg(it) },
    onReducedMotionChanged = { viewModel.setReducedMotion(it) },
    equalizerState = equalizerState,
    onToggleEqualizer = { viewModel.setEqualizerEnabled(it) },
    onSelectEqPreset = { viewModel.selectEqualizerPreset(it) },
    onEqBandLevelChanged = { idx, level -> viewModel.setEqualizerBandLevel(idx, level) },
    onEqBassBoostChanged = { viewModel.setBassBoostStrength(it) },
    onEqVirtualizerChanged = { viewModel.setVirtualizerStrength(it) },
    onResetEq = { viewModel.resetEqualizer() },
    onToggleLoudnessNorm = { viewModel.setLoudnessNormEnabled(it) },
    onLoudnessTargetGainChanged = { viewModel.setLoudnessTargetGainMb(it) },
    onReplayGainModeChanged = { viewModel.setReplayGainMode(it) },
    onReplayGainPreampChanged = { viewModel.setReplayGainPreampDb(it) },
    onReplayGainPreventClippingChanged = { viewModel.setReplayGainPreventClipping(it) },
    onToggleAutoBtEq = { viewModel.setAutoSwitchBluetoothEq(it) },
    onSelectRoutePreset = { route, preset -> viewModel.setEqRoutePreset(route, preset) },
    onEqBandModeChanged = { viewModel.setEqBandMode(it) },
    onSelectAudioFxPreset = { viewModel.selectAudioFxPreset(it) },
    onFxSpeedChanged = { viewModel.setFxSpeed(it) },
    onPitchSemitonesChanged = { viewModel.setPitchSemitones(it) },
    onReverbPresetChanged = { viewModel.setReverbPreset(it) },
    crossfadeSettings = crossfadeSettings,
    onCrossfadeSecondsChanged = { viewModel.setCrossfadeSeconds(it) },
    onCrossfadeManualSkipChanged = { viewModel.setCrossfadeManualSkip(it) },
    onGaplessPlaybackChanged = { viewModel.setGaplessPlaybackEnabled(it) },
    onSkipSilenceChanged = { viewModel.setSkipSilenceEnabled(it) },
    hiddenSongsCount = hiddenSongsCount,
    blockedArtistsCount = blockedArtistsCount,
    onClearHiddenAndBlocked = { viewModel.clearHiddenAndBlocked() },
    logoState = logoState,
    onStartUpdateLogoIntro = { viewModel.startUpdateLogoIntro() },
    nowPlayingVisualizerEnabled = nowPlayingVisualizerEnabled,
    onNowPlayingVisualizerChanged = { viewModel.setNowPlayingVisualizerEnabled(it) },
    autoCleanYoutubeTitles = autoCleanYoutubeTitles,
    onAutoCleanYoutubeTitlesChanged = { viewModel.setAutoCleanYoutubeTitles(it) },
    dynamicBgDim = dynamicBgDim,
    dynamicBgGlass = dynamicBgGlass,
    dynamicBgBlur = dynamicBgBlur,
    onDynamicBgDimChanged = { viewModel.setDynamicBgDim(it) },
    onDynamicBgGlassChanged = { viewModel.setDynamicBgGlass(it) },
    onDynamicBgBlurChanged = { viewModel.setDynamicBgBlur(it) },
    onDynamicBgSliderReleased = { viewModel.onDynamicBgSliderReleased() },
    onResetDynamicBgCustomization = { viewModel.resetDynamicBgCustomization() },
    appLyricsAnim = appLyricsAnimStyle,
    widgetLyricsAnim = widgetLyricsAnimStyle,
    khmerLyricsFont = khmerLyricsFont,
    onSelectLyricsAnimBoth = { viewModel.setLyricsAnimBoth(it) },
    onSelectLyricsAnimApp = { viewModel.setLyricsAnimApp(it) },
    onSelectLyricsAnimWidget = { viewModel.setLyricsAnimWidget(it) },
    onSelectKhmerLyricsFont = { viewModel.setKhmerLyricsFont(it) },
    lyricsKhmerTranslationEnabled = lyricsKhmerTranslationEnabled,
    onLyricsKhmerTranslationChanged = { viewModel.setLyricsKhmerTranslationEnabled(it) },
    developerModeUnlocked = developerModeUnlocked,
    developerModeEnabled = developerModeEnabled,
    customLyricsList = allCustomLyrics,
    customLyricsDraftCount = customLyricsDraftCount,
    currentSongTitle = currentSong?.title,
    currentSongArtist = currentSong?.artist,
    currentSongArtworkUrl = currentSong?.artworkUrl,
    isPlaying = isPlaying,
    widgetCustomizerConfig = widgetCustomizerConfig,
    widgetStyle = activeWidgetStyle,
    onSelectWidgetStyle = { viewModel.setWidgetStyle(it.id) },
    onOpenWidgetCustomizer = onOpenWidgetCustomizer,
    nowPlayingWidgetStyle = activeNowPlayingWidgetStyle,
    widgetMatchSystemTheme = widgetMatchSystemTheme,
    widgetShowLikeButton = widgetShowLikeButton,
    widgetShowLyrics = widgetShowLyrics,
    onSelectNowPlayingWidgetStyle = { viewModel.setNowPlayingWidgetStyle(it) },
    onWidgetMatchSystemThemeChanged = { viewModel.setWidgetMatchSystemTheme(it) },
    onWidgetShowLikeButtonChanged = { viewModel.setWidgetShowLikeButton(it) },
    onWidgetShowLyricsChanged = { viewModel.setWidgetShowLyrics(it) },
    onApplyGlassStyleToAll = { viewModel.applyGlassStyleToAllWidgets(it) },
    isDesktopMode = isDesktopMode,
    onToggleDesktopMode = onToggleDesktopMode,
    autoMusicEnabled = autoMusicEnabled,
    onAutoMusicEnabledChanged = onAutoMusicEnabledChanged,
    onOpenDownloads = onOpenDownloads,
    onOpenMonthlyRecap = onOpenMonthlyRecap,
    onUnlockDeveloperMode = { viewModel.unlockDeveloperMode() },
    onDeveloperModeEnabledChanged = { viewModel.setDeveloperModeEnabled(it) },
    onOpenCurrentSongLyricsEditor = onOpenCurrentSongLyricsEditor,
    onDeleteCustomLyrics = { songId -> viewModel.deleteCustomLyrics(songId) },
    dynamicAlbumTheme = dynamicAlbumTheme,
    onDynamicAlbumThemeChanged = { viewModel.setDynamicAlbumTheme(it) },
    albumDynamicPalette = albumDynamicPalette,
    playerSkinId = playerSkinId,
    onSelectPlayerSkin = { viewModel.setPlayerSkin(it) },
    onApplyPlayerTheme = { chosen ->
      viewModel.setDynamicAlbumTheme(chosen.supportsDynamicBg)
      viewModel.setDynamicBg(chosen.supportsAmbientGlow)
      viewModel.setThemeMode(chosen.themeMode)
      viewModel.setAccentColor(chosen.accentHex)
      viewModel.setPlayerSkin(chosen.id)
    },
    playerSkinSyncApp = playerSkinSyncApp,
    onPlayerSkinSyncAppChanged = { viewModel.setPlayerSkinSyncApp(it) },
    glassBlurRadiusDp = glassBlurRadiusDp,
    glassSurfaceOpacity = glassSurfaceOpacity,
    onGlassBlurRadiusChanged = { viewModel.setNavGlassBlur(it) },
    onGlassSurfaceOpacityChanged = { viewModel.setGlassSurfaceOpacity(it) },
    onResetLiquidGlass = { viewModel.resetLiquidGlassSurface() },
    glassStyle = glassStyle,
    glassTint = glassTint,
    onGlassStyleChanged = { viewModel.setGlassStyle(it) },
    onGlassTintChanged = { viewModel.setGlassTint(it) },
    performanceMode = performanceMode,
    onPerformanceModeChanged = { viewModel.setPerformanceMode(it) },
    onOpenStudioHub = onOpenStudioHub,
    backupBusy = backupBusy,
    backupStatusMessage = backupStatusMessage,
    onExportBackupUri = { viewModel.exportBackupToUri(it) },
    onImportBackupUri = { viewModel.importBackupFromUri(it) },
    isBatchDownloadingLyrics = isBatchDownloadingLyrics,
    batchLyricsProgress = batchLyricsProgress,
    localSongsCount = localSongsCount,
    onDownloadAllLyricsOffline = onDownloadAllLyricsOffline,
    miniPlayerFreeScrollEnabled = miniPlayerFreeScrollEnabled,
    onMiniPlayerFreeScrollChanged = { viewModel.setMiniPlayerFreeScrollEnabled(it) }
  )
}
