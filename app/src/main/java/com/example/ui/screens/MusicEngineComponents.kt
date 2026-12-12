package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.Song
import com.example.recommendation.*
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

private enum class EngineRecommendationTab(val label: String, val icon: ImageVector) {
  HISTORY("History", Icons.Rounded.History),
  SIMILAR("Similar", Icons.Rounded.AutoAwesome),
  TRENDING("Trending", Icons.Rounded.TrendingUp),
  PLAYLISTS("Playlists", Icons.Rounded.QueueMusic)
}

internal fun formatEngineTimestamp(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format(Locale.US, "%d:%02d", mins, secs)
}

/**
 * Unified Music Engine Hub on Home:
 * 1. Now Playing (Current Song, Artist Name, live 2:15 / 4:02 scrubber, Play/Pause, Next, Open Player)
 * 2. Recommended for you (Listening History, Similar Artists & Genres, Trending Music, Personalized Playlists)
 * 3. Auto Music (Automatically play next song, Discover similar songs, Avoid repeating recent tracks, Generate continuous music queue)
 */
@Composable
fun MusicEngineDashboardCard(
  currentSong: Song?,
  isPlaying: Boolean,
  positionFlow: StateFlow<Long>?,
  durationMs: Long,
  darkTheme: Boolean,
  autoMusicEnabled: Boolean,
  autoMusicStatus: String,
  isGeneratingAutoQueue: Boolean,
  queueRemainingCount: Int,
  recentlyPlayed: List<Song>,
  smartRecommendations: List<RecommendedTrack>,
  similarTracks: List<SimilarTrack>,
  trendingSongs: List<Song>,
  discoverWeekly: DiscoverWeeklyPlaylist?,
  dailyDiscovery: PersonalMix?,
  favoritesMix: PersonalMix?,
  smartPlaylists: List<SmartPlaylist>,
  onPlayPause: () -> Unit,
  onNextTrack: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onOpenNowPlaying: () -> Unit,
  onToggleAutoMusic: (Boolean) -> Unit,
  onGenerateContinuousQueue: () -> Unit,
  onSongClick: (Song, List<Song>) -> Unit,
  onOpenDiscoverWeekly: () -> Unit,
  onOpenDailyDiscovery: () -> Unit,
  onOpenFavoritesMix: () -> Unit,
  onOpenSmartPlaylist: (SmartPlaylist) -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary
  val livePositionMs = if (positionFlow != null) {
    positionFlow.collectAsStateWithLifecycle().value
  } else {
    0L
  }
  val effectiveDurationMs = remember(durationMs, currentSong?.durationSeconds) {
    when {
      durationMs > 0L -> durationMs
      (currentSong?.durationSeconds ?: 0L) > 0L -> (currentSong?.durationSeconds ?: 0L) * 1000L
      else -> 0L
    }
  }
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFraction by remember { mutableFloatStateOf(0f) }
  val liveFraction = if (effectiveDurationMs > 0L) {
    (livePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }
  val displayedFraction = if (isScrubbing) scrubFraction else liveFraction
  val displayedPositionMs = if (isScrubbing && effectiveDurationMs > 0L) {
    (scrubFraction * effectiveDurationMs).toLong()
  } else {
    livePositionMs
  }

  var selectedRecTab by rememberSaveable { mutableStateOf(EngineRecommendationTab.HISTORY) }

  val cardBg = if (darkTheme) Color(0xFF121824).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f)
  val subCardBg = if (darkTheme) Color(0xFF1A2232).copy(alpha = 0.88f) else Color(0xFFF3F6FB)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
  val primaryText = MaterialTheme.colorScheme.onSurface
  val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

  Surface(
    shape = RoundedCornerShape(26.dp),
    color = cardBg,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (darkTheme) 8.dp else 4.dp,
    modifier = modifier
      .fillMaxWidth()
      .testTag("music_engine_dashboard_card")
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Box(
            modifier = Modifier
              .size(30.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(
                Brush.linearGradient(
                  listOf(accent.copy(alpha = 0.24f), accent.copy(alpha = 0.10f))
                )
              ),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(18.dp)
            )
          }
          Column {
            Text(
              text = "Music Engine",
              style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp
              ),
              color = primaryText
            )
            Text(
              text = if (autoMusicEnabled) "Continuous smart radio active" else "Manual queue playback",
              style = MaterialTheme.typography.labelSmall,
              color = secondaryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = if (autoMusicEnabled) accent.copy(alpha = 0.16f) else subCardBg,
          border = BorderStroke(
            1.dp,
            if (autoMusicEnabled) accent.copy(alpha = 0.35f) else borderColor
          )
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Box(
              modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (autoMusicEnabled) Color(0xFF22C55E) else secondaryText.copy(alpha = 0.5f))
            )
            Text(
              text = if (autoMusicEnabled) "AUTO ON" else "AUTO OFF",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 0.4.sp
              ),
              color = if (autoMusicEnabled) accent else secondaryText
            )
          }
        }
      }

      // =====================================================================
      // 1. NOW PLAYING SECTION
      // =====================================================================
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = subCardBg,
        border = BorderStroke(1.dp, if (currentSong != null) accent.copy(alpha = 0.22f) else borderColor),
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(20.dp))
          .clickable(enabled = currentSong != null) { onOpenNowPlaying() }
          .testTag("music_engine_now_playing_box")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            EngineSongArtwork(
              song = currentSong,
              cornerRadius = 14.dp,
              modifier = Modifier.size(52.dp)
            )
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = "NOW PLAYING",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.sp,
                  letterSpacing = 0.7.sp
                ),
                color = accent
              )
              Text(
                text = currentSong?.title ?: "Ready to play",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("music_engine_current_song_title")
              )
              Text(
                text = currentSong?.artist ?: "Pick a track below or tap Generate Queue",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("music_engine_current_song_artist")
              )
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              FilledIconButton(
                onClick = {
                  if (currentSong != null) onPlayPause()
                  else {
                    val starter = recentlyPlayed.firstOrNull() ?: trendingSongs.firstOrNull()
                    if (starter != null) onSongClick(starter, trendingSongs.ifEmpty { listOf(starter) })
                  }
                },
                colors = IconButtonDefaults.filledIconButtonColors(
                  containerColor = accent,
                  contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                  .size(44.dp)
                  .testTag("music_engine_play_pause_button")
              ) {
                Icon(
                  imageVector = if (isPlaying && currentSong != null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  modifier = Modifier.size(22.dp)
                )
              }
              IconButton(
                onClick = onNextTrack,
                enabled = currentSong != null,
                modifier = Modifier
                  .size(44.dp)
                  .testTag("music_engine_next_button")
              ) {
                Icon(
                  imageVector = Icons.Rounded.SkipNext,
                  contentDescription = "Next song",
                  tint = if (currentSong != null) primaryText else secondaryText.copy(alpha = 0.4f),
                  modifier = Modifier.size(22.dp)
                )
              }
            }
          }

          // Live Scrubber + 2:15 / 4:02 Timestamp
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Slider(
              value = displayedFraction,
              onValueChange = { frac ->
                if (currentSong != null && effectiveDurationMs > 0L) {
                  isScrubbing = true
                  scrubFraction = frac
                }
              },
              onValueChangeFinished = {
                if (isScrubbing && effectiveDurationMs > 0L) {
                  onSeekTo((scrubFraction * effectiveDurationMs).toLong())
                }
                isScrubbing = false
              },
              enabled = currentSong != null && effectiveDurationMs > 0L,
              colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = primaryText.copy(alpha = 0.14f)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .testTag("music_engine_progress_slider")
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = "${formatEngineTimestamp(displayedPositionMs)} / ${formatEngineTimestamp(effectiveDurationMs)}",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  fontFeatureSettings = "tnum"
                ),
                color = secondaryText,
                modifier = Modifier.testTag("music_engine_timestamp")
              )
              Text(
                text = if (queueRemainingCount > 0) "$queueRemainingCount up next" else "Queue auto-fills",
                style = MaterialTheme.typography.labelSmall,
                color = accent.copy(alpha = 0.9f)
              )
            }
          }
        }
      }

      // =====================================================================
      // 2. RECOMMENDED FOR YOU SECTION
      // =====================================================================
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Recommended for you",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = primaryText
          )
          Text(
            text = when (selectedRecTab) {
              EngineRecommendationTab.HISTORY -> "Based on listening history"
              EngineRecommendationTab.SIMILAR -> "Similar artists & genres"
              EngineRecommendationTab.TRENDING -> "Trending music"
              EngineRecommendationTab.PLAYLISTS -> "Personalized playlists"
            },
            style = MaterialTheme.typography.labelSmall,
            color = secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        // 4 Filter Pills
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          EngineRecommendationTab.entries.forEach { tab ->
            val selected = selectedRecTab == tab
            val pillBg by animateColorAsState(
              targetValue = if (selected) accent else subCardBg,
              animationSpec = tween(180),
              label = "rec_tab_bg"
            )
            val pillText by animateColorAsState(
              targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else primaryText,
              animationSpec = tween(180),
              label = "rec_tab_fg"
            )
            Surface(
              onClick = { selectedRecTab = tab },
              shape = CircleShape,
              color = pillBg,
              border = if (selected) null else BorderStroke(1.dp, borderColor),
              modifier = Modifier
                .defaultMinSize(minHeight = 36.dp)
                .testTag("music_engine_tab_${tab.name.lowercase(Locale.ROOT)}")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = null,
                  tint = pillText,
                  modifier = Modifier.size(15.dp)
                )
                Text(
                  text = tab.label,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = pillText,
                  maxLines = 1
                )
              }
            }
          }
        }

        // Tab Body
        AnimatedContent(
          targetState = selectedRecTab,
          transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(130)) },
          label = "music_engine_rec_content"
        ) { tab ->
          when (tab) {
            EngineRecommendationTab.HISTORY -> {
              val historyPool = remember(smartRecommendations, recentlyPlayed, trendingSongs) {
                (smartRecommendations.map { it.song } + recentlyPlayed + trendingSongs)
                  .distinctBy { it.id }
                  .take(4)
              }
              EngineTrackMiniList(
                tracks = historyPool,
                currentSongId = currentSong?.id,
                badgeFor = { idx, song ->
                  smartRecommendations.firstOrNull { it.song.id == song.id }?.reason
                    ?: if (idx == 0) "Listening history" else "For you"
                },
                subCardBg = subCardBg,
                borderColor = borderColor,
                accent = accent,
                onSongClick = { song -> onSongClick(song, historyPool) }
              )
            }

            EngineRecommendationTab.SIMILAR -> {
              val similarPool = remember(similarTracks, smartRecommendations, trendingSongs) {
                val base = similarTracks.map { it.song }
                (base + smartRecommendations.map { it.song } + trendingSongs)
                  .distinctBy { it.id }
                  .take(4)
              }
              EngineTrackMiniList(
                tracks = similarPool,
                currentSongId = currentSong?.id,
                badgeFor = { _, song ->
                  similarTracks.firstOrNull { it.song.id == song.id }?.reason
                    ?: song.genre.ifBlank { "Similar vibe" }
                },
                subCardBg = subCardBg,
                borderColor = borderColor,
                accent = accent,
                onSongClick = { song -> onSongClick(song, similarPool) }
              )
            }

            EngineRecommendationTab.TRENDING -> {
              val hotPool = remember(trendingSongs) {
                trendingSongs.distinctBy { it.id }.take(4)
              }
              EngineTrackMiniList(
                tracks = hotPool,
                currentSongId = currentSong?.id,
                badgeFor = { idx, _ -> "Trending #${idx + 1}" },
                subCardBg = subCardBg,
                borderColor = borderColor,
                accent = accent,
                onSongClick = { song -> onSongClick(song, hotPool) }
              )
            }

            EngineRecommendationTab.PLAYLISTS -> {
              EnginePersonalizedPlaylistsRow(
                discoverWeekly = discoverWeekly,
                dailyDiscovery = dailyDiscovery,
                favoritesMix = favoritesMix,
                smartPlaylists = smartPlaylists,
                subCardBg = subCardBg,
                borderColor = borderColor,
                accent = accent,
                onOpenDiscoverWeekly = onOpenDiscoverWeekly,
                onOpenDailyDiscovery = onOpenDailyDiscovery,
                onOpenFavoritesMix = onOpenFavoritesMix,
                onOpenSmartPlaylist = onOpenSmartPlaylist
              )
            }
          }
        }
      }

      // =====================================================================
      // 3. AUTO MUSIC SECTION
      // =====================================================================
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = subCardBg,
        border = BorderStroke(1.dp, if (autoMusicEnabled) accent.copy(alpha = 0.25f) else borderColor),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("music_engine_auto_music_section")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.AllInclusive,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = "Auto Music",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = primaryText
                )
              }
              Text(
                text = autoMusicStatus.ifBlank {
                  if (autoMusicEnabled) "Automatically plays similar songs without repeating recent tracks"
                  else "Turn on to auto-generate a continuous non-repeating queue"
                },
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
              checked = autoMusicEnabled,
              onCheckedChange = onToggleAutoMusic,
              modifier = Modifier.testTag("music_engine_auto_music_switch")
            )
          }

          // 4 Auto Music Feature Chips (2x2 clean grid)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              AutoMusicFeatureBadge(
                icon = Icons.Rounded.SkipNext,
                label = "Auto play next",
                active = autoMusicEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
              )
              AutoMusicFeatureBadge(
                icon = Icons.Rounded.Explore,
                label = "Discover similar",
                active = autoMusicEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
              )
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              AutoMusicFeatureBadge(
                icon = Icons.Rounded.Block,
                label = "No recent repeats",
                active = autoMusicEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
              )
              AutoMusicFeatureBadge(
                icon = Icons.Rounded.QueueMusic,
                label = "Continuous queue",
                active = autoMusicEnabled,
                accent = accent,
                modifier = Modifier.weight(1f)
              )
            }
          }

          Button(
            onClick = onGenerateContinuousQueue,
            enabled = !isGeneratingAutoQueue,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = accent,
              contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
              .fillMaxWidth()
              .height(46.dp)
              .testTag("music_engine_generate_queue_button")
          ) {
            if (isGeneratingAutoQueue) {
              CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Generating continuous queue…",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Generate Continuous Music Queue",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun EngineTrackMiniList(
  tracks: List<Song>,
  currentSongId: String?,
  badgeFor: (Int, Song) -> String,
  subCardBg: Color,
  borderColor: Color,
  accent: Color,
  onSongClick: (Song) -> Unit
) {
  if (tracks.isEmpty()) {
    Surface(
      shape = RoundedCornerShape(16.dp),
      color = subCardBg,
      border = BorderStroke(1.dp, borderColor),
      modifier = Modifier.fillMaxWidth()
    ) {
      Text(
        text = "Play a track or refresh to build recommendations.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(14.dp)
      )
    }
    return
  }

  Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
    tracks.forEachIndexed { idx, song ->
      val isCurrent = song.id == currentSongId
      Surface(
        onClick = { onSongClick(song) },
        shape = RoundedCornerShape(14.dp),
        color = if (isCurrent) accent.copy(alpha = 0.14f) else subCardBg,
        border = BorderStroke(1.dp, if (isCurrent) accent.copy(alpha = 0.36f) else borderColor),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("music_engine_rec_track_$idx")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          SongArtwork(
            song = song,
            cornerRadius = 10.dp,
            iconSize = 18.dp,
            modifier = Modifier.size(40.dp)
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
          ) {
            Text(
              text = song.title,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = "${song.artist} · ${badgeFor(idx, song)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Icon(
            imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
            contentDescription = "Play ${song.title}",
            tint = if (isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun EnginePersonalizedPlaylistsRow(
  discoverWeekly: DiscoverWeeklyPlaylist?,
  dailyDiscovery: PersonalMix?,
  favoritesMix: PersonalMix?,
  smartPlaylists: List<SmartPlaylist>,
  subCardBg: Color,
  borderColor: Color,
  accent: Color,
  onOpenDiscoverWeekly: () -> Unit,
  onOpenDailyDiscovery: () -> Unit,
  onOpenFavoritesMix: () -> Unit,
  onOpenSmartPlaylist: (SmartPlaylist) -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .horizontalScroll(rememberScrollState()),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    PlaylistMiniCard(
      title = "Discover Weekly",
      subtitle = "${discoverWeekly?.tracks?.size ?: 0} curated tracks",
      icon = Icons.Rounded.AutoAwesome,
      accent = accent,
      subCardBg = subCardBg,
      borderColor = borderColor,
      onClick = onOpenDiscoverWeekly
    )
    PlaylistMiniCard(
      title = dailyDiscovery?.title ?: "Daily Discovery",
      subtitle = "${dailyDiscovery?.tracks?.size ?: 0} fresh picks",
      icon = Icons.Rounded.WbSunny,
      accent = Color(0xFF0EA5E9),
      subCardBg = subCardBg,
      borderColor = borderColor,
      onClick = onOpenDailyDiscovery
    )
    PlaylistMiniCard(
      title = favoritesMix?.title ?: "Favorites Mix",
      subtitle = "${favoritesMix?.tracks?.size ?: 0} top songs",
      icon = Icons.Rounded.Favorite,
      accent = Color(0xFFEC4899),
      subCardBg = subCardBg,
      borderColor = borderColor,
      onClick = onOpenFavoritesMix
    )
    smartPlaylists.take(3).forEach { sp ->
      PlaylistMiniCard(
        title = sp.title,
        subtitle = "${sp.tracks.size} tracks",
        icon = Icons.Rounded.QueueMusic,
        accent = Color(0xFF8B5CF6),
        subCardBg = subCardBg,
        borderColor = borderColor,
        onClick = { onOpenSmartPlaylist(sp) }
      )
    }
  }
}

@Composable
private fun PlaylistMiniCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  subCardBg: Color,
  borderColor: Color,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = subCardBg,
    border = BorderStroke(1.dp, borderColor),
    modifier = Modifier.width(148.dp)
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .size(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(18.dp)
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun AutoMusicFeatureBadge(
  icon: ImageVector,
  label: String,
  active: Boolean,
  accent: Color,
  modifier: Modifier = Modifier
) {
  Row(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .background(
        if (active) accent.copy(alpha = 0.10f)
        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
      )
      .padding(horizontal = 9.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
      modifier = Modifier.size(14.dp)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp
      ),
      color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}

@Composable
internal fun EngineSongArtwork(
  song: Song?,
  cornerRadius: androidx.compose.ui.unit.Dp,
  modifier: Modifier = Modifier
) {
  if (song != null) {
    SongArtwork(
      song = song,
      cornerRadius = cornerRadius,
      iconSize = 18.dp,
      modifier = modifier
    )
  } else {
    Box(
      modifier = modifier
        .clip(RoundedCornerShape(cornerRadius))
        .background(
          Brush.linearGradient(
            listOf(
              MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
              MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            )
          )
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}
