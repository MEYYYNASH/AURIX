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
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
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
import com.example.playback.FastPreviewState
import com.example.recommendation.*
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.glass.aurixLiquidTouch
import com.example.ui.motion.rememberAurixElasticPullState
import com.example.ui.theme.HeartRed
import com.example.ui.theme.LocalAurixDesktopStageActive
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
  onCreateSmartRule: () -> Unit = {},
  onDeleteCustomSmartRule: (String) -> Unit = {},
  pinnedSmartPlaylistIds: Set<String> = emptySet(),
  onTogglePinSmartPlaylist: ((String) -> Unit)? = null,
  activePlayerSkinId: String = AurixPlayerSkin.POP.id,
  onSelectPlayerSkin: (String) -> Unit = {},
  onApplyVideoThemePreset: (VideoThemePreset) -> Unit = {},
  fastPreviewState: FastPreviewState = FastPreviewState(),
  onPreviewClick: (Song) -> Unit = {},
  onPrefetchPreviews: (List<Song>) -> Unit = {},
  onSongClick: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit
) {
  var homeVideoTab by rememberSaveable { mutableStateOf(0) }

  val greetingRes = remember {
    when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
      in 5..11 -> R.string.home_greeting_morning
      in 12..16 -> R.string.home_greeting_afternoon
      in 17..21 -> R.string.home_greeting_evening
      else -> R.string.home_greeting_night
    }
  }

  val trendingSongs = remember(featuredTracks, tiktokViralChartSongs, selectedFeed) {
    if (selectedFeed == DailyFeedCategory.TIKTOK_VIRAL && tiktokViralChartSongs.isNotEmpty()) {
      (tiktokViralChartSongs + featuredTracks).distinctBy { it.id }
    } else {
      featuredTracks
    }
  }

  LaunchedEffect(trendingSongs.take(8)) {
    if (trendingSongs.isNotEmpty()) {
      onPrefetchPreviews(trendingSongs.take(8))
    }
  }

  val isDesktopStage = LocalAurixDesktopStageActive.current
  val listState = rememberLazyListState()
  val elasticPull = rememberAurixElasticPullState(
    maxPullDp = 92.dp,
    reducedMotion = reducedMotion
  )
  val showStickyHeader by remember(listState) {
    derivedStateOf {
      listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 150
    }
  }
  val stickyHeaderAlpha by animateFloatAsState(
    targetValue = if (showStickyHeader) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 420f),
    label = "home_sticky_header_alpha"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .then(if (isDesktopStage) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars))
  ) {
    LazyColumn(
      state = listState,
      modifier = Modifier
        .fillMaxSize()
        .nestedScroll(elasticPull.nestedScrollConnection)
        .graphicsLayer {
          translationY = elasticPull.pullFractionProvider() * 32.dp.toPx()
        }
        .padding(horizontal = 20.dp),
      verticalArrangement = Arrangement.spacedBy(20.dp),
      contentPadding = PaddingValues(
        top = 14.dp,
        bottom = if (isDesktopStage) 24.dp else if (currentSong != null) 186.dp else 118.dp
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
              modifier = Modifier
                .graphicsLayer {
                  val pull = elasticPull.pullFractionProvider()
                  val s = 1f + pull * 0.14f
                  scaleX = s
                  scaleY = s
                }
                .testTag("home_orbi_avatar")
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(id = greetingRes),
                style = MaterialTheme.typography.titleLarge.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 25.sp,
                  letterSpacing = (-0.2).sp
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
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("home_header_status_label")
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            val searchNavInteraction = remember { MutableInteractionSource() }
            IconButton(
              onClick = onOpenSearch,
              interactionSource = searchNavInteraction,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixLiquidTouch(
                  interactionSource = searchNavInteraction,
                  pressedScale = 0.89f,
                  glowShape = CircleShape
                )
                .aurixCrystalGlass(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.NEUTRAL
                )
                .testTag("home_search_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(id = R.string.nav_search),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
              )
            }

            val refreshFeedInteraction = remember { MutableInteractionSource() }
            IconButton(
              onClick = {
                if (!isLoadingFeatured) {
                  onRefreshDailyFeed()
                }
              },
              enabled = !isLoadingFeatured,
              interactionSource = refreshFeedInteraction,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixLiquidTouch(
                  interactionSource = refreshFeedInteraction,
                  enabled = !isLoadingFeatured,
                  pressedScale = 0.89f,
                  glowShape = CircleShape
                )
                .aurixCrystalGlass(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.NEUTRAL
                )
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
          }
        }
      }

      // Clean 2-Pill Home Switcher ("For You" | "Discover & Mixes")
      item {
        VideoHomeTabPills(
          selectedTab = homeVideoTab,
          darkTheme = darkTheme,
          onSelectTab = { homeVideoTab = it }
        )
      }

      if (homeVideoTab == 0) {
        // 1. Continue Listening or Start Listening Liquid Glass Hero
        val latestPlay = recentPlayEntries.firstOrNull()
        item {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                val pull = elasticPull.pullFractionProvider()
                scaleY = 1f + pull * 0.025f
                scaleX = 1f + pull * 0.010f
                transformOrigin = TransformOrigin(0.5f, 0f)
              }
          ) {
            if (latestPlay != null) {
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
            } else {
              val heroSong = featuredTracks.firstOrNull() ?: dailyDiscovery?.tracks?.firstOrNull()
              StartListeningHeroCard(
                heroSong = heroSong,
                darkTheme = darkTheme,
                onPlayClick = {
                  if (heroSong != null) {
                    onSongClick(heroSong, featuredTracks.ifEmpty { listOf(heroSong) })
                  }
                },
                onExploreMixesClick = { homeVideoTab = 1 }
              )
            }
          }
        }

        // 2. Your Mixes Liquid Glass Shelf (replaces duplicated 2x2 Library shortcut grid)
        item {
          HomeLiquidMixesStrip(
            dailyDiscovery = dailyDiscovery,
            discoverWeekly = discoverWeekly,
            favoritesMix = favoritesMix,
            myMixes = myMixes,
            smartPlaylists = smartPlaylists,
            musicDna = musicDna,
            fastPreviewState = fastPreviewState,
            darkTheme = darkTheme,
            onOpenDailyDiscovery = onOpenDailyDiscovery,
            onOpenDiscoverWeekly = onOpenDiscoverWeekly,
            onOpenFavoritesMix = onOpenFavoritesMix,
            onOpenPersonalMix = onOpenPersonalMix,
            onOpenSmartPlaylist = onOpenSmartPlaylist,
            onOpenInsights = onOpenInsights,
            onPlayTracks = onPlayTracks,
            onPreviewSong = onPreviewClick,
            onSeeAllMixes = { homeVideoTab = 1 }
          )
        }

        // Ranked Trending Chart immediately visible on For You
        item {
          VideoRankedTrendingChartSection(
            songs = trendingSongs,
            isLoading = isLoadingFeatured,
            selectedFeed = selectedFeed,
            currentSongId = currentSong?.id,
            isPlaying = isPlaying,
            fastPreviewState = fastPreviewState,
            darkTheme = darkTheme,
            onSelectFeed = onSelectFeed,
            onRefresh = onRefreshDailyFeed,
            onSongClick = onSongClick,
            onPreviewClick = onPreviewClick,
            onFavoriteClick = onFavoriteClick
          )
        }
      } else {
        // DISCOVER TAB: 4 Clean, Zero-Duplication Editorial Shelves (no duplicate Quick Grids, no duplicate Trending, no noisy accordions)

        // 1. MADE FOR YOU (Daily Discovery, Discover Weekly, Favorites Mix, Music DNA)
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = stringResource(id = R.string.home_made_for_you_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onBackground
            )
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
                accentColor = MaterialTheme.colorScheme.primary,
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
              MadeForYouMiniCard(
                title = stringResource(id = R.string.insights_pill_title),
                subtitle = musicDna?.takeIf { it.hasEnoughHistory }?.let { "${it.totalQualifiedPlays} plays" }
                  ?: stringResource(id = R.string.insights_pill_sub),
                badge = "DNA",
                icon = Icons.Rounded.GraphicEq,
                accentColor = MaterialTheme.colorScheme.secondary,
                darkTheme = darkTheme,
                testTag = "home_insights_tile",
                onClick = onOpenInsights
              )
            }
          }
        }

        // 2. SMART PLAYLISTS & PERSONAL MIXES (Consolidated into a single calm mix shelf)
        if (smartPlaylists.isNotEmpty()) {
          item {
            SmartPlaylistsSection(
              playlists = smartPlaylists,
              djAutoMixEnabled = djAutoMixEnabled,
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              onToggleDjAutoMix = onToggleDjAutoMix,
              onOpenPlaylist = onOpenSmartPlaylist,
              onStartDjMix = onStartDjMix,
              onCreateCustomRule = onCreateSmartRule,
              onDeleteCustomRule = onDeleteCustomSmartRule,
              pinnedIds = pinnedSmartPlaylistIds,
              onTogglePin = onTogglePinSmartPlaylist
            )
          }
        }

        if (artistMixes.isNotEmpty() || myMixes.isNotEmpty()) {
          item {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .testTag("home_my_mix_section"),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Text(
                  text = stringResource(id = R.string.home_my_mix_title),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                  onClick = onRefreshMixes,
                  modifier = Modifier.testTag("home_refresh_my_mix_button")
                ) {
                  Text(
                    text = stringResource(id = R.string.mix_refresh),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                  )
                }
              }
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

        // 3. BROWSE BY MOOD (Theme-matched, clean horizontal cards)
        item {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = stringResource(id = R.string.home_mood_mix_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onBackground
            )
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
                Box(
                  modifier = Modifier
                    .width(148.dp)
                    .aurixCrystalGlassButton(
                      shape = RoundedCornerShape(20.dp),
                      darkTheme = darkTheme,
                      tone = AurixCrystalTone.TINTED,
                      tintColor = MaterialTheme.colorScheme.primary,
                      cornerRadiusHint = 20.dp,
                      pressedScale = 0.96f,
                      onClick = { onOpenMoodPlaylist(mood) }
                    )
                    .testTag("home_mood_card_${mood.id}")
                ) {
                  Column(
                    modifier = Modifier.padding(13.dp),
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
                        color = MaterialTheme.colorScheme.primary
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

        // 4. RECOMMENDED FOR YOU (Clean 4-track preview, no duplicate Trending section)
        if (smartRecommendations.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = stringResource(id = R.string.home_smart_recs_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = MaterialTheme.colorScheme.onBackground
              )
              val recQueue = smartRecommendations.map { it.song }
              val previewRecs = smartRecommendations.take(4)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("home_smart_recommendations_card"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                previewRecs.forEach { rec ->
                  Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                      color = MaterialTheme.colorScheme.primary,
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
      } // end Discover tab branch
    }

    if (stickyHeaderAlpha > 0.02f) {
      val stickyBg = MaterialTheme.colorScheme.background
      val stickyPillShape = RoundedCornerShape(24.dp)
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .graphicsLayer {
            alpha = stickyHeaderAlpha
            translationY = (1f - stickyHeaderAlpha) * (-14.dp.toPx())
          }
          .background(
            Brush.verticalGradient(
              colors = listOf(
                stickyBg.copy(alpha = 0.72f),
                stickyBg.copy(alpha = 0.30f),
                Color.Transparent
              )
            )
          )
          .padding(horizontal = 20.dp, vertical = 8.dp)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .aurixCrystalGlass(
              shape = stickyPillShape,
              darkTheme = darkTheme,
              tone = AurixCrystalTone.NEUTRAL,
              cornerRadiusHint = 24.dp,
              isOverlay = true
            )
            .testTag("home_sticky_header")
            .padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Row(
            modifier = Modifier
              .weight(1f)
              .padding(end = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            HomeLiveOrbiAvatar(
              mood = orbiMood,
              theme = orbiTheme,
              isPlaying = isPlaying,
              reducedMotion = reducedMotion,
              fallbackBeatEnergy = orbiBeatEnergy,
              spectrumBarsFlow = spectrumBarsFlow,
              onClick = onOpenOrbiCompanion,
              modifier = Modifier
                .graphicsLayer {
                  scaleX = 0.82f
                  scaleY = 0.82f
                }
                .testTag("home_sticky_orbi_avatar")
            )
            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
              Text(
                text = stringResource(id = greetingRes),
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 15.sp
                ),
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "AURIX · ${if (homeVideoTab == 0) stringResource(id = R.string.home_tab_for_you) else stringResource(id = R.string.home_tab_discover)}",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            IconButton(
              onClick = onOpenSearch,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixCrystalGlass(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.NEUTRAL
                )
                .testTag("home_sticky_search_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(id = R.string.nav_search),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
              )
            }
            IconButton(
              onClick = { if (!isLoadingFeatured) onRefreshDailyFeed() },
              enabled = !isLoadingFeatured,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixCrystalGlass(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.NEUTRAL
                )
                .testTag("home_sticky_refresh_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(id = R.string.home_refresh_cd),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }
      }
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
  val pulseAlphaState: State<Float> = if (reducedMotion) {
    remember { mutableFloatStateOf(0.65f) }
  } else {
    val infiniteTransition = rememberInfiniteTransition(label = "trending_pulse")
    infiniteTransition.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(1400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "trending_badge_pulse"
    )
  }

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
      // Animated Category Accent Badge (GPU drawBehind — 0 recompositions per frame)
      val badgeBrush = remember(darkTheme) {
        Brush.linearGradient(
          colors = listOf(
            AurixTealAccent.copy(alpha = if (darkTheme) 0.22f else 0.16f),
            Color(0xFF38BDF8).copy(alpha = if (darkTheme) 0.12f else 0.08f)
          )
        )
      }
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(13.dp))
          .background(badgeBrush)
          .drawBehind {
            val r = 13.dp.toPx()
            drawRoundRect(
              color = AurixTealAccent.copy(alpha = 0.28f * pulseAlphaState.value),
              cornerRadius = androidx.compose.ui.geometry.CornerRadius(r, r),
              style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
            )
          },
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
              .graphicsLayer { alpha = pulseAlphaState.value }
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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .heightIn(min = 36.dp)
          .aurixCrystalGlassButton(
            shape = CircleShape,
            darkTheme = darkTheme,
            tone = AurixCrystalTone.NEUTRAL,
            pressedScale = 0.93f,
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
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aurixCrystalGlass(
        shape = RoundedCornerShape(20.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.NEUTRAL,
        cornerRadiusHint = 20.dp
      )
      .padding(horizontal = 5.dp, vertical = 5.dp)
  ) {
    val haptic = LocalHapticFeedback.current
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

        val chipTextColor by animateColorAsState(
          targetValue = when {
            selected -> Color(0xFF0F172A)
            darkTheme -> Color.White.copy(alpha = 0.88f)
            else -> Color(0xFF1E293B)
          },
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "chip_text_${category.id}"
        )

        val iconTint by animateColorAsState(
          targetValue = if (selected) Color(0xFF0F172A) else AurixTealAccent,
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "chip_icon_tint_${category.id}"
        )

        val chipShape = CircleShape

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 36.dp)
            .aurixLiquidTouch(
              interactionSource = chipInteraction,
              pressedScale = 0.93f,
              glowShape = chipShape
            )
            .aurixCrystalGlass(
              shape = chipShape,
              darkTheme = darkTheme,
              tone = if (selected) AurixCrystalTone.MILKY_PEARL else AurixCrystalTone.NEUTRAL
            )
            .clickable(
              interactionSource = chipInteraction,
              indication = LocalIndication.current
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onSelectFeed(category)
            }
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

