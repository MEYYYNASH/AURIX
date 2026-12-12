package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.Song
import com.example.recommendation.*
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.theme.HeartRed
import com.example.viewmodel.DailyFeedCategory
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.Calendar

private enum class DailyCardState { LOADING, ERROR, LOADED }

@Composable
fun HomeScreen(
  featuredTracks: List<Song>,
  isLoadingFeatured: Boolean,
  featuredError: String?,
  popularYoutubeSongs: List<Song> = emptyList(),
  tiktokViralChartSongs: List<Song> = emptyList(),
  isLoadingTiktokViralChart: Boolean = false,
  selectedFeed: DailyFeedCategory,
  dailyUpdatedLabel: String,
  dailyUpdatedJustNow: Boolean = false,
  favoritesCount: Int,
  localSongsCount: Int,
  recentlyPlayed: List<Song>,
  currentSong: Song?,
  isPlaying: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  verifiedLyricsIds: Set<String> = emptySet(),
  resolvingSongId: String? = null,
  downloadedSongIds: Set<String> = emptySet(),
  songDownloadProgress: Map<String, Float> = emptyMap(),
  onCheckLyrics: (Song) -> Unit = {},
  onSelectFeed: (DailyFeedCategory) -> Unit,
  onRefreshDailyFeed: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenLibraryTab: (Int) -> Unit,
  onOpenAlbum: () -> Unit = {},
  onOpenAllTiktokViral: () -> Unit = {},
  onRefreshTiktokViral: () -> Unit = {},
  onYoutubeSongDownloadClick: (Song) -> Unit = {},
  smartRecommendations: List<RecommendedTrack> = emptyList(),
  discoverWeekly: DiscoverWeeklyPlaylist? = null,
  moodPlaylists: List<MoodPlaylist> = emptyList(),
  musicDna: MusicDnaProfile? = null,
  artistMixes: List<ArtistMix> = emptyList(),
  myMixes: List<PersonalMix> = emptyList(),
  dailyDiscovery: PersonalMix? = null,
  favoritesMix: PersonalMix? = null,
  newForYouItems: List<NewForYouItem> = emptyList(),
  recentPlayEntries: List<RecentPlayEntry> = emptyList(),
  recentlyAddedCount: Int = 0,
  onOpenInsights: () -> Unit = {},
  onOpenDiscoverWeekly: () -> Unit = {},
  onOpenMoodPlaylist: (MoodCategory) -> Unit = {},
  onOpenArtistMix: (ArtistMix) -> Unit = {},
  onOpenPersonalMix: (PersonalMix) -> Unit = {},
  onPlayTracks: (List<Song>) -> Unit = {},
  onShuffleTracks: (List<Song>) -> Unit = {},
  onSaveMix: (String, List<Song>) -> Unit = { _, _ -> },
  onShareMix: (String, String, List<Song>) -> Unit = { _, _, _ -> },
  onRefreshMixes: () -> Unit = {},
  onOpenNewForYouItem: (NewForYouItem) -> Unit = {},
  onRemoveRecentSong: (Song) -> Unit = {},
  onOpenDailyDiscovery: () -> Unit = {},
  onOpenFavoritesMix: () -> Unit = {},
  onOpenRecentlyAdded: () -> Unit = {},
  orbiMood: OrbiMood = OrbiMood.CLASSIC_IDLE,
  orbiTheme: OrbiCompanionTheme = OrbiCompanionTheme.CLASSIC,
  orbiBeatEnergy: Float = 0f,
  spectrumBarsFlow: StateFlow<FloatArray>? = null,
  onOpenOrbiCompanion: () -> Unit = {},
  smartPlaylists: List<SmartPlaylist> = emptyList(),
  djAutoMixEnabled: Boolean = false,
  onToggleDjAutoMix: (Boolean) -> Unit = {},
  onOpenSmartPlaylist: (SmartPlaylist) -> Unit = {},
  onStartDjMix: (SmartPlaylist) -> Unit = {},
  activePlayerSkinId: String = AurixPlayerSkin.POP.id,
  onSelectPlayerSkin: (String) -> Unit = {},
  onApplyVideoThemePreset: (VideoThemePreset) -> Unit = {},
  positionFlow: StateFlow<Long>? = null,
  durationMs: Long = 0L,
  autoMusicEnabled: Boolean = true,
  autoMusicStatus: String = "",
  isGeneratingAutoQueue: Boolean = false,
  queueRemainingCount: Int = 0,
  similarTracks: List<SimilarTrack> = emptyList(),
  onPlayPause: () -> Unit = {},
  onNextTrack: () -> Unit = {},
  onSeekTo: (Long) -> Unit = {},
  onOpenNowPlaying: () -> Unit = {},
  onToggleAutoMusic: (Boolean) -> Unit = {},
  onGenerateContinuousQueue: () -> Unit = {},
  onSongClick: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit
) {
  var homeVideoTab by rememberSaveable { mutableStateOf(0) }
  var showHomeSkinPicker by remember { mutableStateOf(false) }
  var selectedNewFilter by rememberSaveable { mutableStateOf(NewForYouFilter.ALL) }
  var showQuickAccessSection by rememberSaveable { mutableStateOf(true) }
  var showArtistMixesSection by rememberSaveable { mutableStateOf(true) }
  var showMyMixSection by rememberSaveable { mutableStateOf(true) }
  var showNewForYouSection by rememberSaveable { mutableStateOf(true) }
  var showRecentPlaySection by rememberSaveable { mutableStateOf(true) }
  var showMoodsSection by rememberSaveable { mutableStateOf(true) }
  var showMadeForYouSection by rememberSaveable { mutableStateOf(true) }
  var showBecauseSection by rememberSaveable { mutableStateOf(true) }
  var showTrendingSection by rememberSaveable { mutableStateOf(true) }

  val sectionEnter = remember(reducedMotion) {
    if (reducedMotion) fadeIn(snap()) else expandVertically(tween(240)) + fadeIn(tween(200))
  }
  val sectionExit = remember(reducedMotion) {
    if (reducedMotion) fadeOut(snap()) else shrinkVertically(tween(200)) + fadeOut(tween(150))
  }

  val greetingRes = remember {
    when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
      in 5..11 -> R.string.home_greeting_morning
      in 12..16 -> R.string.home_greeting_afternoon
      in 17..21 -> R.string.home_greeting_evening
      else -> R.string.home_greeting_night
    }
  }

  val filteredNewItems = remember(newForYouItems, selectedNewFilter) {
    when (selectedNewFilter) {
      NewForYouFilter.ALL -> newForYouItems
      NewForYouFilter.SONGS -> newForYouItems.filter { it.song != null }
      NewForYouFilter.ALBUMS -> newForYouItems.filter { it.album != null }
      NewForYouFilter.ARTIST_RELEASES -> newForYouItems.filter { it.isFromFavoriteArtist }
    }
  }

  val trendingSongs = remember(featuredTracks, tiktokViralChartSongs, selectedFeed) {
    if (selectedFeed == DailyFeedCategory.TIKTOK_VIRAL && tiktokViralChartSongs.isNotEmpty()) {
      (tiktokViralChartSongs + featuredTracks).distinctBy { it.id }
    } else {
      featuredTracks
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .windowInsetsPadding(WindowInsets.statusBars)
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
      contentPadding = PaddingValues(
        top = 14.dp,
        bottom = if (currentSong != null) 205.dp else 135.dp
      )
    ) {
      // 0. Editorial Header with Personalized Time-of-Day Greeting + Actions
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            HomeLiveOrbiAvatar(
              mood = orbiMood,
              theme = orbiTheme,
              isPlaying = isPlaying,
              reducedMotion = reducedMotion,
              fallbackBeatEnergy = orbiBeatEnergy,
              spectrumBarsFlow = spectrumBarsFlow,
              onClick = onOpenOrbiCompanion,
              modifier = Modifier.testTag("home_orbi_avatar")
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(id = greetingRes),
                style = MaterialTheme.typography.titleLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 22.sp,
                  letterSpacing = 0.2.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("home_greeting_title")
              )
              val statusText = if (dailyUpdatedJustNow) {
                stringResource(id = R.string.home_updated_just_now)
              } else {
                dailyUpdatedLabel
              }
              Text(
                text = "AURIX · $statusText",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = AurixTealAccent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("home_header_status_label")
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val iconBg = if (darkTheme) Color(0xFF151F30) else Color.White.copy(alpha = 0.88f)
            val iconBorder = if (darkTheme) Color(0xFF273348) else Color.Black.copy(alpha = 0.08f)

            IconButton(
              onClick = { showHomeSkinPicker = true },
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .background(iconBg)
                .border(1.dp, iconBorder, CircleShape)
                .testTag("home_skin_picker_header_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Palette,
                contentDescription = "Pick Player Skin",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
            }

            IconButton(
              onClick = {
                if (!isLoadingFeatured) {
                  onRefreshDailyFeed()
                }
              },
              enabled = !isLoadingFeatured,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .background(iconBg)
                .border(1.dp, iconBorder, CircleShape)
                .testTag("home_refresh_feed_button")
            ) {
              if (isLoadingFeatured) {
                OrbiView(
                  state = OrbiState.Scanning,
                  size = 30.dp,
                  runner = OrbiRunner.Refresh,
                  reducedMotion = reducedMotion
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = stringResource(id = R.string.home_refresh_cd),
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(20.dp)
                )
              }
            }

            IconButton(
              onClick = onOpenSearch,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(44.dp)
                .clip(CircleShape)
                .background(iconBg)
                .border(1.dp, iconBorder, CircleShape)
                .testTag("home_open_search_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(id = R.string.home_search_cd),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      // Clean 2-Pill Home Switcher ("For You" | "Community & Mixes" — Video 00:01–00:04)
      item {
        VideoHomeTabPills(
          selectedTab = homeVideoTab,
          darkTheme = darkTheme,
          onSelectTab = { homeVideoTab = it }
        )
      }

      // Unified Music Engine Hub (Now Playing, Recommended for you, Auto Music)
      item(key = "home_music_engine_hub") {
        MusicEngineDashboardCard(
          currentSong = currentSong,
          isPlaying = isPlaying,
          positionFlow = positionFlow,
          durationMs = durationMs,
          darkTheme = darkTheme,
          autoMusicEnabled = autoMusicEnabled,
          autoMusicStatus = autoMusicStatus,
          isGeneratingAutoQueue = isGeneratingAutoQueue,
          queueRemainingCount = queueRemainingCount,
          recentlyPlayed = recentlyPlayed,
          smartRecommendations = smartRecommendations,
          similarTracks = similarTracks,
          trendingSongs = remember(trendingSongs, popularYoutubeSongs) {
            (trendingSongs + popularYoutubeSongs).distinctBy { it.id }
          },
          discoverWeekly = discoverWeekly,
          dailyDiscovery = dailyDiscovery,
          favoritesMix = favoritesMix,
          smartPlaylists = smartPlaylists,
          onPlayPause = onPlayPause,
          onNextTrack = onNextTrack,
          onSeekTo = onSeekTo,
          onOpenNowPlaying = onOpenNowPlaying,
          onToggleAutoMusic = onToggleAutoMusic,
          onGenerateContinuousQueue = onGenerateContinuousQueue,
          onSongClick = onSongClick,
          onOpenDiscoverWeekly = onOpenDiscoverWeekly,
          onOpenDailyDiscovery = onOpenDailyDiscovery,
          onOpenFavoritesMix = onOpenFavoritesMix,
          onOpenSmartPlaylist = onOpenSmartPlaylist
        )
      }

      // Clean 2x2 Quick Playlist Grid (Liked Songs, My Songs, Recently Played, + Create playlist — Video 00:01–00:04)
      item {
        VideoHomeQuickPlaylistGrid(
          favoritesCount = favoritesCount,
          localSongsCount = localSongsCount,
          recentArtworkUrl = recentlyPlayed.firstOrNull()?.artworkUrl,
          darkTheme = darkTheme,
          onOpenLikedSongs = { onOpenLibraryTab(1) },
          onOpenMySongs = { onOpenLibraryTab(0) },
          onOpenRecent = { onOpenLibraryTab(2) },
          onCreateOrImportPlaylist = onOpenAlbum
        )
      }

      // Live 1-Tap "Every Theme · Pick Your Player" Bar (Pop Cream, Violet Dark, Neon Lime, Glass Blue)
      item {
        VideoThemeAndSkinQuickStrip(
          activePlayerSkinId = activePlayerSkinId,
          darkTheme = darkTheme,
          onApplyPreset = onApplyVideoThemePreset,
          onOpenPlayerSkinPicker = { showHomeSkinPicker = true }
        )
      }

      if (homeVideoTab == 0) {
        // Ranked Trending Chart immediately visible on For You (Video 00:01–00:04)
        item {
          VideoRankedTrendingChartSection(
            songs = trendingSongs,
            isLoading = isLoadingFeatured,
            selectedFeed = selectedFeed,
            currentSongId = currentSong?.id,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            onSelectFeed = onSelectFeed,
            onRefresh = onRefreshDailyFeed,
            onSongClick = onSongClick,
            onFavoriteClick = onFavoriteClick
          )
        }
      } else {
      // Continue Listening Instant Resume Banner (shown in Community & Mixes tab)
      val latestPlay = recentPlayEntries.firstOrNull()
      if (latestPlay != null) {
        item {
          ContinueListeningBanner(
            entry = latestPlay,
            isCurrent = currentSong?.id == latestPlay.song.id,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            onResumeClick = {
              onSongClick(latestPlay.song, recentlyPlayed.ifEmpty { listOf(latestPlay.song) })
            }
          )
        }
      }

      // Smart Playlists & DJ Auto-Mix Shelf (Mood, BPM & Artist)
      if (smartPlaylists.isNotEmpty()) {
        item {
          SmartPlaylistsSection(
            playlists = smartPlaylists,
            djAutoMixEnabled = djAutoMixEnabled,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            onToggleDjAutoMix = onToggleDjAutoMix,
            onOpenPlaylist = onOpenSmartPlaylist,
            onStartDjMix = onStartDjMix
          )
        }
      }

      // Compact Library & Music DNA Quick Access
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          val quickAccessTitle = stringResource(id = R.string.home_quick_access_title)
          CleanSectionHeader(
            title = quickAccessTitle,
            isOpen = showQuickAccessSection,
            onToggle = { showQuickAccessSection = !showQuickAccessSection },
            toggleTestTag = "home_toggle_quick_access_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showQuickAccessSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                HomeLibraryPill(
                  title = stringResource(id = R.string.my_songs),
                  countLabel = "$localSongsCount",
                  icon = Icons.Rounded.FolderOpen,
                  iconTint = MaterialTheme.colorScheme.primary,
                  darkTheme = darkTheme,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("home_library_local_tile"),
                  onClick = { onOpenLibraryTab(0) }
                )
                HomeLibraryPill(
                  title = stringResource(id = R.string.home_favorites),
                  countLabel = "$favoritesCount",
                  icon = Icons.Rounded.Favorite,
                  iconTint = HeartRed,
                  darkTheme = darkTheme,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("home_library_favorites_tile"),
                  onClick = { onOpenLibraryTab(1) }
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                HomeLibraryPill(
                  title = stringResource(id = R.string.library_tab_albums),
                  countLabel = stringResource(id = R.string.album_nav_label),
                  icon = Icons.Rounded.Album,
                  iconTint = Color(0xFFC4B5FF),
                  darkTheme = darkTheme,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("home_album_tile"),
                  onClick = onOpenAlbum
                )
                HomeLibraryPill(
                  title = stringResource(id = R.string.insights_pill_title),
                  countLabel = musicDna?.takeIf { it.hasEnoughHistory }?.let { "${it.totalQualifiedPlays}" }
                    ?: stringResource(id = R.string.insights_pill_sub),
                  icon = Icons.Rounded.GraphicEq,
                  iconTint = AurixTealAccent,
                  darkTheme = darkTheme,
                  modifier = Modifier
                    .weight(1f)
                    .testTag("home_insights_tile"),
                  onClick = onOpenInsights
                )
              }
            }
          }
        }
      }

      // 1. ARTIST MIXES FOR YOU
      item {
        val isPersonalized = artistMixes.any { it.isPersonalized }
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_artist_mixes_section"),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CleanSectionHeader(
            title = stringResource(id = R.string.home_artist_mixes_title),
            subtitle = stringResource(
              id = if (isPersonalized) R.string.home_artist_mixes_sub else R.string.home_artist_mixes_starter_sub
            ),
            badgeText = if (artistMixes.isNotEmpty()) {
              stringResource(id = if (isPersonalized) R.string.mix_personalized_badge else R.string.mix_starter_badge)
            } else null,
            isOpen = showArtistMixesSection,
            onToggle = { showArtistMixesSection = !showArtistMixesSection },
            toggleTestTag = "home_toggle_artist_mixes_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showArtistMixesSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            if (artistMixes.isEmpty()) {
              EmptyMixPlaceholderCard(
                message = stringResource(id = R.string.mix_empty_loading),
                darkTheme = darkTheme
              )
            } else {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                artistMixes.forEach { mix ->
                  ArtistMixCard(
                    mix = mix,
                    darkTheme = darkTheme,
                    onOpenMix = { onOpenArtistMix(mix) },
                    onPlayMix = { onPlayTracks(mix.tracks) },
                    onShuffleMix = { onShuffleTracks(mix.tracks) }
                  )
                }
              }
            }
          }
        }
      }

      // 2. MY MIX (My Mix 1 .. My Mix 4)
      item {
        val isPersonalized = myMixes.any { it.isPersonalized }
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_my_mix_section"),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CleanSectionHeader(
            title = stringResource(id = R.string.home_my_mix_title),
            subtitle = stringResource(
              id = if (isPersonalized) R.string.home_my_mix_sub else R.string.home_my_mix_starter_sub
            ),
            actionLabel = if (myMixes.isNotEmpty()) stringResource(id = R.string.mix_refresh) else null,
            onActionClick = onRefreshMixes,
            actionTestTag = "home_refresh_my_mix_button",
            isOpen = showMyMixSection,
            onToggle = { showMyMixSection = !showMyMixSection },
            toggleTestTag = "home_toggle_my_mix_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showMyMixSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            if (myMixes.isEmpty()) {
              EmptyMixPlaceholderCard(
                message = stringResource(id = R.string.mix_empty_loading),
                darkTheme = darkTheme
              )
            } else {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                myMixes.forEach { mix ->
                  PersonalMixCard(
                    mix = mix,
                    darkTheme = darkTheme,
                    onOpenMix = { onOpenPersonalMix(mix) },
                    onPlayMix = { onPlayTracks(mix.tracks) },
                    onShuffleMix = { onShuffleTracks(mix.tracks) },
                    onSaveMix = { onSaveMix(mix.title, mix.tracks) },
                    onShareMix = { onShareMix(mix.title, mix.subtitle, mix.tracks) }
                  )
                }
              }
            }
          }
        }
      }

      // 3. NEW FOR YOU (All | Songs | Albums | Artists)
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_new_for_you_section"),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CleanSectionHeader(
            title = stringResource(id = R.string.home_new_for_you_title),
            subtitle = stringResource(id = R.string.home_new_for_you_sub),
            isOpen = showNewForYouSection,
            onToggle = { showNewForYouSection = !showNewForYouSection },
            toggleTestTag = "home_toggle_new_for_you_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showNewForYouSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              val hazeState = LocalAurixHazeState.current
              val filterOptions = listOf(
                SegOption(
                  label = stringResource(id = R.string.nfy_filter_all),
                  testTag = "nfy_filter_chip_${NewForYouFilter.ALL.name.lowercase()}"
                ),
                SegOption(
                  label = stringResource(id = R.string.nfy_filter_songs),
                  testTag = "nfy_filter_chip_${NewForYouFilter.SONGS.name.lowercase()}"
                ),
                SegOption(
                  label = stringResource(id = R.string.nfy_filter_albums),
                  testTag = "nfy_filter_chip_${NewForYouFilter.ALBUMS.name.lowercase()}"
                ),
                SegOption(
                  label = stringResource(id = R.string.nfy_filter_artists),
                  testTag = "nfy_filter_chip_${NewForYouFilter.ARTIST_RELEASES.name.lowercase()}"
                )
              )
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState())
              ) {
                val glassHazeStyle = aurixGlassHazeStyle(
                  darkTheme = darkTheme,
                  backgroundColor = MaterialTheme.colorScheme.background
                )
                GlassSegmented(
                  options = filterOptions,
                  selectedIndex = NewForYouFilter.entries.indexOf(selectedNewFilter).coerceAtLeast(0),
                  onSelect = { idx ->
                    NewForYouFilter.entries.getOrNull(idx)?.let { selectedNewFilter = it }
                  },
                  fillWidth = false,
                  darkTheme = darkTheme,
                  backdrop = if (hazeState != null) {
                    Modifier.hazeChild(state = hazeState, style = glassHazeStyle)
                  } else {
                    Modifier
                  }
                )
              }

              if (filteredNewItems.isEmpty()) {
                EmptyMixPlaceholderCard(
                  message = stringResource(id = R.string.nfy_empty_filter),
                  darkTheme = darkTheme
                )
              } else {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                  horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  filteredNewItems.forEach { item ->
                    NewForYouCard(
                      item = item,
                      darkTheme = darkTheme,
                      onClick = { onOpenNewForYouItem(item) }
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. RECENT PLAY (Chronological Shelf with Timestamps & Instant Resume)
      if (recentPlayEntries.isNotEmpty() || recentlyPlayed.isNotEmpty()) {
        item {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .testTag("home_recent_play_section"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CleanSectionHeader(
              title = stringResource(id = R.string.home_recent_play_title),
              subtitle = stringResource(id = R.string.home_recent_play_sub),
              actionLabel = stringResource(id = R.string.home_history),
              onActionClick = { onOpenLibraryTab(2) },
              actionTestTag = "home_recent_history_link",
              isOpen = showRecentPlaySection,
              onToggle = { showRecentPlaySection = !showRecentPlaySection },
              toggleTestTag = "home_toggle_recent_button",
              darkTheme = darkTheme,
              reducedMotion = reducedMotion
            )
            AnimatedVisibility(
              visible = showRecentPlaySection,
              enter = sectionEnter,
              exit = sectionExit
            ) {
              val entriesToShow = if (recentPlayEntries.isNotEmpty()) {
                recentPlayEntries
              } else {
                recentlyPlayed.take(10).map {
                  RecentPlayEntry(it, System.currentTimeMillis(), "Recent", 0f)
                }
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                entriesToShow.forEach { entry ->
                  LaunchedEffect(entry.song.id) {
                    onCheckLyrics(entry.song)
                  }
                  RecentPlayHistoryCard(
                    entry = entry,
                    isCurrent = currentSong?.id == entry.song.id,
                    isPlaying = isPlaying,
                    hasLyrics = entry.song.id in verifiedLyricsIds,
                    darkTheme = darkTheme,
                    reducedMotion = reducedMotion,
                    onClick = { onSongClick(entry.song, recentlyPlayed.ifEmpty { listOf(entry.song) }) },
                    onRemoveClick = { onRemoveRecentSong(entry.song) }
                  )
                }
              }
            }
          }
        }
      }

      // MOOD MIX (Chill, Focus, Sleep, Happy, Sad, Romantic, Workout, Party, Night Drive, Rainy Day)
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          CleanSectionHeader(
            title = stringResource(id = R.string.home_mood_mix_title),
            isOpen = showMoodsSection,
            onToggle = { showMoodsSection = !showMoodsSection },
            toggleTestTag = "home_toggle_discover_moods_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showMoodsSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            val playlistsToShow = if (moodPlaylists.isNotEmpty()) {
              moodPlaylists
            } else {
              MoodCategory.entries.map { MoodPlaylist(it, emptyList()) }
            }
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              playlistsToShow.forEach { playlist ->
                val mood = playlist.mood
                GlassCard(
                  darkTheme = darkTheme,
                  cornerRadius = 18.dp,
                  modifier = Modifier
                    .width(148.dp)
                    .clickable { onOpenMoodPlaylist(mood) }
                    .testTag("home_mood_card_${mood.id}")
                ) {
                  Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Row(
                      modifier = Modifier.fillMaxWidth(),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = mood.displayName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                      )
                      Text(
                        text = "${playlist.tracks.size}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = AurixTealAccent
                      )
                    }
                    Text(
                      text = "${mood.bpmRange.first}–${mood.bpmRange.last} BPM",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                  }
                }
              }
            }
          }
        }
      }

      // MADE FOR YOU (Daily Discovery, Discover Weekly, Favorites Mix, Recently Added)
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          CleanSectionHeader(
            title = stringResource(id = R.string.home_made_for_you_title),
            isOpen = showMadeForYouSection,
            onToggle = { showMadeForYouSection = !showMadeForYouSection },
            toggleTestTag = "home_toggle_made_for_you_button",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )
          AnimatedVisibility(
            visible = showMadeForYouSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              MadeForYouMiniCard(
                title = stringResource(id = R.string.home_daily_discovery_title),
                subtitle = dailyDiscovery?.subtitle ?: stringResource(id = R.string.mix_empty_loading),
                badge = dailyDiscovery?.badgeLabel ?: "DISCOVERY",
                icon = Icons.Rounded.Explore,
                accentColor = AurixTealAccent,
                darkTheme = darkTheme,
                testTag = "home_daily_discovery_card",
                onClick = onOpenDailyDiscovery
              )
              MadeForYouMiniCard(
                title = stringResource(id = R.string.home_discover_weekly_title),
                subtitle = if (discoverWeekly != null && discoverWeekly.tracks.isNotEmpty()) {
                  stringResource(
                    id = R.string.home_discover_weekly_ready,
                    discoverWeekly.tracks.size,
                    discoverWeekly.matchCount,
                    discoverWeekly.discoveryCount
                  )
                } else {
                  stringResource(id = R.string.home_discover_weekly_empty)
                },
                badge = discoverWeekly?.weekKey ?: "WEEKLY",
                icon = Icons.Rounded.AutoAwesome,
                accentColor = MaterialTheme.colorScheme.primary,
                darkTheme = darkTheme,
                testTag = "home_discover_weekly_card",
                onClick = onOpenDiscoverWeekly
              )
              if (favoritesMix != null) {
                MadeForYouMiniCard(
                  title = stringResource(id = R.string.home_favorites_mix_title),
                  subtitle = favoritesMix.subtitle,
                  badge = favoritesMix.badgeLabel,
                  icon = Icons.Rounded.Favorite,
                  accentColor = HeartRed,
                  darkTheme = darkTheme,
                  testTag = "home_favorites_mix_card",
                  onClick = onOpenFavoritesMix
                )
              }
              if (recentlyAddedCount > 0) {
                MadeForYouMiniCard(
                  title = stringResource(id = R.string.home_recently_added_title),
                  subtitle = stringResource(id = R.string.home_recently_added_sub, recentlyAddedCount),
                  badge = "LIBRARY",
                  icon = Icons.Rounded.LibraryMusic,
                  accentColor = Color(0xFF9F7AEA),
                  darkTheme = darkTheme,
                  testTag = "home_recently_added_card",
                  onClick = onOpenRecentlyAdded
                )
              }
            }
          }
        }
      }

      // BECAUSE YOU LISTEN (Smart Recommendations)
      if (smartRecommendations.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CleanSectionHeader(
              title = stringResource(id = R.string.home_smart_recs_title),
              isOpen = showBecauseSection,
              onToggle = { showBecauseSection = !showBecauseSection },
              toggleTestTag = "home_toggle_smart_recs_button",
              darkTheme = darkTheme,
              reducedMotion = reducedMotion
            )
            AnimatedVisibility(
              visible = showBecauseSection,
              enter = sectionEnter,
              exit = sectionExit
            ) {
              val recQueue = smartRecommendations.map { it.song }
              val previewRecs = smartRecommendations.take(4)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("home_smart_recommendations_card"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                previewRecs.forEach { rec ->
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SongRow(
                      song = rec.song,
                      isPlaying = isPlaying,
                      isCurrent = currentSong?.id == rec.song.id,
                      reducedMotion = reducedMotion,
                      darkTheme = darkTheme,
                      hasLyrics = rec.song.id in verifiedLyricsIds,
                      showSourceBadge = false,
                      onCheckLyrics = onCheckLyrics,
                      onSongClick = { onSongClick(rec.song, recQueue) },
                      onFavoriteClick = { onFavoriteClick(rec.song) }
                    )
                    Text(
                      text = rec.reason,
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = AurixTealAccent,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.padding(horizontal = 14.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }

      // UNIFIED TRENDING MUSIC & REGIONAL CHARTS (Zero Duplicate Headers)
      item {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .testTag("home_trending_music_section"),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          TrendingMusicHeader(
            title = stringResource(id = R.string.home_trending_music_title),
            selectedFeed = selectedFeed,
            subtitle = feedLocalizedSubtitle(selectedFeed),
            actionLabel = if (tiktokViralChartSongs.isNotEmpty()) stringResource(id = R.string.home_see_all) else null,
            onActionClick = onOpenAllTiktokViral,
            actionTestTag = "home_tiktok_viral_see_all",
            darkTheme = darkTheme,
            reducedMotion = reducedMotion
          )

          AnimatedVisibility(
            visible = showTrendingSection,
            enter = sectionEnter,
            exit = sectionExit
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
              TrendingCategoryFilterBar(
                selectedFeed = selectedFeed,
                onSelectFeed = onSelectFeed,
                darkTheme = darkTheme,
                reducedMotion = reducedMotion
              )

              val cardBgColor = if (darkTheme) Color(0xFF151F30) else Color.White.copy(alpha = 0.92f)
              val cardBorderColor = if (darkTheme) Color(0xFF273348) else Color.White
              val cardShape = RoundedCornerShape(24.dp)
              val cardState = when {
                isLoadingFeatured && trendingSongs.isEmpty() -> DailyCardState.LOADING
                trendingSongs.isEmpty() -> DailyCardState.ERROR
                else -> DailyCardState.LOADED
              }

              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .semantics { liveRegion = LiveRegionMode.Polite }
                  .testTag("home_daily_feed_card")
              ) {
                AnimatedContent(
                  targetState = Pair(cardState, selectedFeed),
                  modifier = Modifier.fillMaxWidth(),
                  transitionSpec = {
                    if (reducedMotion) {
                      fadeIn(snap()) togetherWith fadeOut(snap())
                    } else if (initialState.first == DailyCardState.LOADED && targetState.first == DailyCardState.LOADED && initialState.second != targetState.second) {
                      val direction = if (targetState.second.ordinal >= initialState.second.ordinal) 1 else -1
                      (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                        slideInHorizontally(
                          animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                          )
                        ) { fullWidth -> direction * (fullWidth / 7) }) togetherWith
                        (fadeOut(tween(180)) +
                          slideOutHorizontally(tween(200)) { fullWidth -> -direction * (fullWidth / 9) })
                    } else if (targetState.first == DailyCardState.LOADED) {
                      (fadeIn(tween(320)) + slideInVertically(tween(320)) { it / 16 }) togetherWith fadeOut(tween(180))
                    } else {
                      fadeIn(tween(220)) togetherWith fadeOut(tween(160))
                    }
                  },
                  label = "daily_card_state_transition"
                ) { (state, activeFeed) ->
                  when (state) {
                    DailyCardState.ERROR -> {
                      Column(
                        modifier = Modifier
                          .fillMaxWidth()
                          .height(220.dp)
                          .clip(cardShape)
                          .background(cardBgColor)
                          .border(1.dp, cardBorderColor, cardShape)
                          .padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.MusicNote,
                          contentDescription = null,
                          tint = AurixTealAccent,
                          modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                          text = featuredError ?: stringResource(id = R.string.home_refresh_error),
                          style = MaterialTheme.typography.bodyMedium,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(
                          onClick = {
                            if (!isLoadingFeatured) onRefreshDailyFeed()
                            if (!isLoadingTiktokViralChart) onRefreshTiktokViral()
                          },
                          shape = CircleShape,
                          colors = ButtonDefaults.buttonColors(
                            containerColor = AurixTealAccent,
                            contentColor = Color(0xFF06201C)
                          ),
                          modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("home_daily_retry_button")
                        ) {
                          Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                          Spacer(modifier = Modifier.width(6.dp))
                          Text(stringResource(id = R.string.home_retry), fontWeight = FontWeight.Bold)
                        }
                      }
                    }

                    DailyCardState.LOADING -> {
                      Box(
                        modifier = Modifier
                          .fillMaxWidth()
                          .testTag("home_daily_orbit_loader")
                      ) {
                        OrbiDataLoadingScreen(
                          statusText = stringResource(id = R.string.home_refreshing_title),
                          runner = OrbiRunner.Refresh,
                          outcome = OrbiStatusOutcome.Loading,
                          reducedMotion = reducedMotion
                        )
                      }
                    }

                    DailyCardState.LOADED -> {
                      val displayTracks = trendingSongs.take(8)
                      Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                      ) {
                        displayTracks.forEachIndexed { idx, song ->
                          TrendingStaggeredTrackItem(
                            index = idx,
                            feedKey = activeFeed.id,
                            songKey = song.id,
                            reducedMotion = reducedMotion
                          ) {
                            if (song.id.startsWith("yt_")) {
                              SongDownloadRow(
                                song = song,
                                index = idx + 1,
                                isPlaying = isPlaying,
                                isCurrent = currentSong?.id == song.id,
                                isResolving = resolvingSongId == song.id,
                                reducedMotion = reducedMotion,
                                darkTheme = darkTheme,
                                hasLyrics = song.id in verifiedLyricsIds,
                                downloadProgress = songDownloadProgress[song.id],
                                isDownloaded = song.id in downloadedSongIds,
                                onCheckLyrics = onCheckLyrics,
                                onSongClick = { onSongClick(song, trendingSongs) },
                                onFavoriteClick = { onFavoriteClick(song) },
                                onDownloadClick = { onYoutubeSongDownloadClick(song) },
                                modifier = Modifier.testTag("home_yt_song_row_${song.id}")
                              )
                            } else {
                              SongRow(
                                song = song,
                                isPlaying = isPlaying,
                                isCurrent = currentSong?.id == song.id,
                                reducedMotion = reducedMotion,
                                darkTheme = darkTheme,
                                hasLyrics = song.id in verifiedLyricsIds,
                                rank = idx + 1,
                                showSourceBadge = false,
                                onCheckLyrics = onCheckLyrics,
                                onSongClick = { onSongClick(song, trendingSongs) },
                                onFavoriteClick = { onFavoriteClick(song) }
                              )
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
      } // end Community & Mixes tab branch
    }

    if (showHomeSkinPicker) {
      PlayerSkinPickerBottomSheet(
        currentSkin = AurixPlayerSkin.fromId(activePlayerSkinId),
        darkTheme = darkTheme,
        onSelectSkin = { chosen -> onSelectPlayerSkin(chosen.id) },
        onDismiss = { showHomeSkinPicker = false }
      )
    }
  }
}

@Composable
private fun TrendingMusicHeader(
  title: String,
  selectedFeed: DailyFeedCategory,
  subtitle: String,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  actionTestTag: String? = null,
  darkTheme: Boolean,
  reducedMotion: Boolean
) {
  val infiniteTransition = rememberInfiniteTransition(label = "trending_pulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = if (reducedMotion) 0.45f else 1f,
    animationSpec = infiniteRepeatable(
      animation = tween(1400, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "trending_badge_pulse"
  )

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Row(
      modifier = Modifier
        .weight(1f)
        .padding(end = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Animated Category Accent Badge
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                AurixTealAccent.copy(alpha = if (darkTheme) 0.22f else 0.16f),
                Color(0xFF38BDF8).copy(alpha = if (darkTheme) 0.12f else 0.08f)
              )
            )
          )
          .border(
            width = 1.dp,
            color = AurixTealAccent.copy(alpha = 0.28f * pulseAlpha),
            shape = RoundedCornerShape(13.dp)
          ),
        contentAlignment = Alignment.Center
      ) {
        AnimatedContent(
          targetState = selectedFeed,
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              (fadeIn(tween(220)) + scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy))) togetherWith
                (fadeOut(tween(140)) + scaleOut(targetScale = 0.72f, animationSpec = tween(140)))
            }
          },
          label = "trending_header_icon"
        ) { feed ->
          Icon(
            imageVector = feedCategoryIcon(feed),
            contentDescription = null,
            tint = AurixTealAccent,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      Column(
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 19.sp,
              lineHeight = 24.sp,
              letterSpacing = (-0.3).sp
            ),
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          // Subtle live pulse dot
          Box(
            modifier = Modifier
              .size(6.dp)
              .graphicsLayer { alpha = pulseAlpha }
              .clip(CircleShape)
              .background(AurixTealAccent)
          )
        }

        AnimatedContent(
          targetState = subtitle,
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 2 })
            }
          },
          label = "trending_subtitle_anim"
        ) { targetSubtitle ->
          Text(
            text = targetSubtitle,
            style = MaterialTheme.typography.bodySmall.copy(
              fontSize = 12.5.sp,
              fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    if (!actionLabel.isNullOrBlank() && onActionClick != null) {
      val seeAllInteraction = remember { MutableInteractionSource() }
      val isPressed by seeAllInteraction.collectIsPressedAsState()
      val seeAllScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = if (reducedMotion) snap() else spring(stiffness = Spring.StiffnessMediumLow),
        label = "see_all_scale"
      )
      val pillBg = if (darkTheme) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.05f)
      val pillBorder = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
          .graphicsLayer {
            scaleX = seeAllScale
            scaleY = seeAllScale
          }
          .heightIn(min = 34.dp)
          .clip(CircleShape)
          .background(pillBg)
          .border(1.dp, pillBorder, CircleShape)
          .clickable(
            interactionSource = seeAllInteraction,
            indication = null,
            onClick = onActionClick
          )
          .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
          .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
      ) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelMedium.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp
          ),
          color = AurixTealAccent
        )
        Icon(
          imageVector = Icons.Rounded.ChevronRight,
          contentDescription = null,
          tint = AurixTealAccent,
          modifier = Modifier.size(15.dp)
        )
      }
    }
  }
}

@Composable
private fun TrendingCategoryFilterBar(
  selectedFeed: DailyFeedCategory,
  onSelectFeed: (DailyFeedCategory) -> Unit,
  darkTheme: Boolean,
  reducedMotion: Boolean
) {
  val railBg = if (darkTheme) Color(0xFF111927).copy(alpha = 0.78f) else Color.White.copy(alpha = 0.75f)
  val railBorder = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(18.dp))
      .background(railBg)
      .border(1.dp, railBorder, RoundedCornerShape(18.dp))
      .padding(horizontal = 5.dp, vertical = 5.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      DailyFeedCategory.entries.forEach { category ->
        val selected = category == selectedFeed
        val chipInteraction = remember { MutableInteractionSource() }
        val isPressed by chipInteraction.collectIsPressedAsState()

        val chipScale by animateFloatAsState(
          targetValue = when {
            isPressed -> 0.94f
            selected -> 1.0f
            else -> 0.98f
          },
          animationSpec = if (reducedMotion) {
            snap()
          } else {
            spring(
              dampingRatio = Spring.DampingRatioMediumBouncy,
              stiffness = Spring.StiffnessMedium
            )
          },
          label = "chip_scale_${category.id}"
        )

        val iconScale by animateFloatAsState(
          targetValue = if (selected) 1.12f else 1f,
          animationSpec = if (reducedMotion) {
            snap()
          } else {
            spring(
              dampingRatio = Spring.DampingRatioMediumBouncy,
              stiffness = Spring.StiffnessMediumLow
            )
          },
          label = "chip_icon_scale_${category.id}"
        )

        val chipBg by animateColorAsState(
          targetValue = when {
            selected -> AurixTealAccent
            darkTheme -> Color.White.copy(alpha = 0.04f)
            else -> Color.Black.copy(alpha = 0.04f)
          },
          animationSpec = if (reducedMotion) snap() else tween(220),
          label = "chip_bg_${category.id}"
        )

        val chipBorder by animateColorAsState(
          targetValue = when {
            selected -> Color.White.copy(alpha = 0.32f)
            darkTheme -> Color.White.copy(alpha = 0.07f)
            else -> Color.Black.copy(alpha = 0.06f)
          },
          animationSpec = if (reducedMotion) snap() else tween(220),
          label = "chip_border_${category.id}"
        )

        val chipTextColor by animateColorAsState(
          targetValue = when {
            selected -> Color(0xFF041E1A)
            darkTheme -> Color.White.copy(alpha = 0.86f)
            else -> Color(0xFF1E293B)
          },
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "chip_text_${category.id}"
        )

        val iconTint by animateColorAsState(
          targetValue = if (selected) Color(0xFF041E1A) else AurixTealAccent,
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "chip_icon_tint_${category.id}"
        )

        val chipShape = RoundedCornerShape(13.dp)

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .graphicsLayer {
              scaleX = chipScale
              scaleY = chipScale
            }
            .heightIn(min = 36.dp)
            .clip(chipShape)
            .background(chipBg)
            .border(1.dp, chipBorder, chipShape)
            .clickable(
              interactionSource = chipInteraction,
              indication = null
            ) { onSelectFeed(category) }
            .testTag("home_feed_chip_${category.id}")
            .padding(horizontal = 13.dp, vertical = 7.dp)
        ) {
          Icon(
            imageVector = feedCategoryIcon(category),
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
              .size(14.dp)
              .graphicsLayer {
                scaleX = iconScale
                scaleY = iconScale
              }
          )
          Text(
            text = feedLocalizedLabel(category),
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
              fontSize = 12.5.sp,
              lineHeight = 16.sp,
              letterSpacing = if (selected) (-0.1).sp else 0.sp
            ),
            color = chipTextColor,
            maxLines = 1
          )
        }
      }
    }
  }
}

@Composable
private fun TrendingStaggeredTrackItem(
  index: Int,
  feedKey: String,
  songKey: String,
  reducedMotion: Boolean,
  content: @Composable () -> Unit
) {
  val animProgress = remember(feedKey, songKey) {
    Animatable(if (reducedMotion) 1f else 0f)
  }

  LaunchedEffect(feedKey, songKey, reducedMotion) {
    if (reducedMotion) {
      animProgress.snapTo(1f)
    } else {
      animProgress.snapTo(0f)
      delay((index.coerceAtMost(7) * 32L))
      animProgress.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = Spring.DampingRatioNoBouncy,
          stiffness = Spring.StiffnessMediumLow
        )
      )
    }
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        val p = animProgress.value
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 20f
      }
  ) {
    content()
  }
}

@Composable
private fun CleanSectionHeader(
  title: String,
  subtitle: String? = null,
  badgeText: String? = null,
  actionLabel: String? = null,
  onActionClick: (() -> Unit)? = null,
  actionTestTag: String? = null,
  isOpen: Boolean,
  onToggle: () -> Unit,
  toggleTestTag: String,
  darkTheme: Boolean,
  reducedMotion: Boolean
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically
  ) {
    Column(
      modifier = Modifier
        .weight(1f)
        .padding(end = 8.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 18.sp,
            lineHeight = 26.sp
          ),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        if (!badgeText.isNullOrBlank()) {
          Surface(
            shape = CircleShape,
            color = AurixTealAccent.copy(alpha = 0.14f)
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
              color = AurixTealAccent,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
            )
          }
        }
      }
      if (!subtitle.isNullOrBlank()) {
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      if (!actionLabel.isNullOrBlank() && onActionClick != null) {
        Text(
          text = actionLabel,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = AurixTealAccent,
          modifier = Modifier
            .clip(CircleShape)
            .clickable { onActionClick() }
            .then(if (actionTestTag != null) Modifier.testTag(actionTestTag) else Modifier)
            .padding(horizontal = 8.dp, vertical = 6.dp)
        )
      }
    }
  }
}

@Composable
private fun EmptyMixPlaceholderCard(
  message: String,
  darkTheme: Boolean
) {
  GlassCard(
    darkTheme = darkTheme,
    cornerRadius = 18.dp,
    modifier = Modifier.fillMaxWidth()
  ) {
    Text(
      text = message,
      style = MaterialTheme.typography.bodySmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
    )
  }
}



@Composable
private fun HomeLibraryPill(
  title: String,
  countLabel: String,
  icon: ImageVector,
  iconTint: Color,
  darkTheme: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  GlassCard(
    darkTheme = darkTheme,
    cornerRadius = 20.dp,
    modifier = modifier.clickable { onClick() }
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(iconTint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = iconTint,
          modifier = Modifier.size(17.dp)
        )
      }
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Text(
        text = countLabel,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurfaceVariant
      )
    }
  }
}

private fun feedCategoryIcon(category: DailyFeedCategory): ImageVector {
  return when (category) {
    DailyFeedCategory.TIKTOK_VIRAL -> Icons.Rounded.Whatshot
    DailyFeedCategory.DAILY_CHARTS -> Icons.Rounded.Public
    DailyFeedCategory.PHONK_EDITS -> Icons.Rounded.Bolt
    DailyFeedCategory.KHMER_ASIA -> Icons.Rounded.GraphicEq
  }
}

@Composable
private fun feedLocalizedLabel(category: DailyFeedCategory): String {
  return when (category) {
    DailyFeedCategory.TIKTOK_VIRAL -> stringResource(id = R.string.home_feed_tiktok)
    DailyFeedCategory.DAILY_CHARTS -> stringResource(id = R.string.home_feed_charts)
    DailyFeedCategory.PHONK_EDITS -> stringResource(id = R.string.home_feed_phonk)
    DailyFeedCategory.KHMER_ASIA -> stringResource(id = R.string.home_feed_khmer)
  }
}

@Composable
private fun feedLocalizedSubtitle(category: DailyFeedCategory): String {
  return when (category) {
    DailyFeedCategory.TIKTOK_VIRAL -> stringResource(id = R.string.home_feed_tiktok_sub)
    DailyFeedCategory.DAILY_CHARTS -> stringResource(id = R.string.home_feed_charts_sub)
    DailyFeedCategory.PHONK_EDITS -> stringResource(id = R.string.home_feed_phonk_sub)
    DailyFeedCategory.KHMER_ASIA -> stringResource(id = R.string.home_feed_khmer_sub)
  }
}

@Composable
private fun HomeLiveOrbiAvatar(
  mood: OrbiMood,
  theme: OrbiCompanionTheme,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  fallbackBeatEnergy: Float,
  spectrumBarsFlow: StateFlow<FloatArray>?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val liveBarsState = spectrumBarsFlow?.collectAsStateWithLifecycle()
  val beatEnergy = if (liveBarsState != null) {
    computeOrbiBeatEnergy(liveBarsState.value, isPlaying, reducedMotion)
  } else {
    fallbackBeatEnergy
  }
  OrbiCompanionAvatar(
    mood = mood,
    theme = theme,
    isPlaying = isPlaying,
    reducedMotion = reducedMotion,
    beatEnergy = beatEnergy,
    size = 44.dp,
    onClick = onClick,
    modifier = modifier
  )
}

