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
  onSongClick: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit
) {
  var homeVideoTab by rememberSaveable { mutableStateOf(0) }
  var showHomeSkinPicker by remember { mutableStateOf(false) }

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
                color = MaterialTheme.colorScheme.primary,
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

      if (homeVideoTab == 0) {
        // Optional Continue Listening strip right above Trending when a recent track exists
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

        // Ranked Trending Chart immediately visible on For You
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
              onStartDjMix = onStartDjMix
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
                GlassCard(
                  darkTheme = darkTheme,
                  cornerRadius = 18.dp,
                  modifier = Modifier
                    .width(146.dp)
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

    if (showHomeSkinPicker) {
      PlayerSkinPickerBottomSheet(
        currentSkin = AurixPlayerSkin.fromId(activePlayerSkinId),
        darkTheme = darkTheme,
        onSelectSkin = { chosen -> onSelectPlayerSkin(chosen.id) },
        onApplyFullTheme = { chosen ->
          val preset = AurixVideoThemePresets.firstOrNull { it.playerSkinId == chosen.id }
          if (preset != null) {
            onApplyVideoThemePreset(preset)
          } else {
            onSelectPlayerSkin(chosen.id)
          }
        },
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

