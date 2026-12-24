package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import coil.compose.AsyncImage
import com.example.R
import com.example.model.APP_ICON_ARTWORK
import com.example.model.Song
import com.example.playback.FastPreviewState
import com.example.recommendation.DiscoverWeeklyPlaylist
import com.example.recommendation.MusicDnaProfile
import com.example.recommendation.PersonalMix
import com.example.recommendation.SmartPlaylist
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.glass.aurixLiquidTouch
import com.example.ui.theme.HeartRed
import com.example.viewmodel.DailyFeedCategory
import dev.chrisbanes.haze.hazeChild

/**
 * Unified 6 AURIX Theme Presets matching all 6 Now Playing Player Skins.
 * Each preset coordinates themeMode ("light"/"dark"/"amoled"), accentHex, playerSkinId,
 * and explicit Dynamic Background + Ambient Glow (app & home screen widgets) compatibility.
 */
data class VideoThemePreset(
  val id: String,
  val label: String,
  val themeMode: String,
  val accentHex: String,
  val playerSkinId: String,
  val previewBg: Color,
  val previewAccent: Color,
  val supportsDynamicBg: Boolean = true,
  val supportsAmbientGlow: Boolean = true
)

val AurixVideoThemePresets: List<VideoThemePreset> = listOf(
  VideoThemePreset(
    id = "noir_poster",
    label = "Noir Poster",
    themeMode = AurixPlayerSkin.NOIR_POSTER.themeMode,
    accentHex = AurixPlayerSkin.NOIR_POSTER.accentHex,
    playerSkinId = AurixPlayerSkin.NOIR_POSTER.id,
    previewBg = Color(0xFF08080A),
    previewAccent = Color(0xFFFF3B2F),
    supportsDynamicBg = false,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "liquid_glass",
    label = "Liquid Glass",
    themeMode = AurixPlayerSkin.LIQUID_GLASS.themeMode,
    accentHex = AurixPlayerSkin.LIQUID_GLASS.accentHex,
    playerSkinId = AurixPlayerSkin.LIQUID_GLASS.id,
    previewBg = Color(0xFF0E1324),
    previewAccent = Color(0xFF19C3FF),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "cassette_retro",
    label = "Cassette",
    themeMode = AurixPlayerSkin.CASSETTE.themeMode,
    accentHex = AurixPlayerSkin.CASSETTE.accentHex,
    playerSkinId = AurixPlayerSkin.CASSETTE.id,
    previewBg = Color(0xFFF3ECE0),
    previewAccent = Color(0xFFD9481F),
    supportsDynamicBg = false,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "swiss_editorial",
    label = "Swiss Editorial",
    themeMode = AurixPlayerSkin.SWISS_EDITORIAL.themeMode,
    accentHex = AurixPlayerSkin.SWISS_EDITORIAL.accentHex,
    playerSkinId = AurixPlayerSkin.SWISS_EDITORIAL.id,
    previewBg = Color(0xFFF2EFE8),
    previewAccent = Color(0xFFFF3D00),
    supportsDynamicBg = false,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "classic_glass",
    label = "Classic Glass",
    themeMode = AurixPlayerSkin.CLASSIC.themeMode,
    accentHex = AurixPlayerSkin.CLASSIC.accentHex,
    playerSkinId = AurixPlayerSkin.CLASSIC.id,
    previewBg = Color(0xFF0E1729),
    previewAccent = Color(0xFF38BDF8),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "pop_cream",
    label = "Pop Sticker",
    themeMode = AurixPlayerSkin.POP.themeMode,
    accentHex = AurixPlayerSkin.POP.accentHex,
    playerSkinId = AurixPlayerSkin.POP.id,
    previewBg = Color(0xFFF3EFE8),
    previewAccent = Color(0xFF8B5CF6),
    supportsDynamicBg = false,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "midnight_violet",
    label = "Full-Bleed",
    themeMode = AurixPlayerSkin.IMMERSIVE.themeMode,
    accentHex = AurixPlayerSkin.IMMERSIVE.accentHex,
    playerSkinId = AurixPlayerSkin.IMMERSIVE.id,
    previewBg = Color(0xFF141024),
    previewAccent = Color(0xFF9D7BFF),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "emerald_neon",
    label = "Arc Halo",
    themeMode = AurixPlayerSkin.ARC.themeMode,
    accentHex = AurixPlayerSkin.ARC.accentHex,
    playerSkinId = AurixPlayerSkin.ARC.id,
    previewBg = Color(0xFF091411),
    previewAccent = Color(0xFF34D399),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "vinyl_analog",
    label = "Vinyl Studio",
    themeMode = AurixPlayerSkin.VINYL.themeMode,
    accentHex = AurixPlayerSkin.VINYL.accentHex,
    playerSkinId = AurixPlayerSkin.VINYL.id,
    previewBg = Color(0xFF1D150E),
    previewAccent = Color(0xFFF59E0B),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "editorial_mono",
    label = "Editorial Mono",
    themeMode = AurixPlayerSkin.EDITORIAL.themeMode,
    accentHex = AurixPlayerSkin.EDITORIAL.accentHex,
    playerSkinId = AurixPlayerSkin.EDITORIAL.id,
    previewBg = Color(0xFF0B0C10),
    previewAccent = Color(0xFFE5E7EB),
    supportsDynamicBg = false,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "radial_arc",
    label = "Radial Arc",
    themeMode = AurixPlayerSkin.RADIAL.themeMode,
    accentHex = AurixPlayerSkin.RADIAL.accentHex,
    playerSkinId = AurixPlayerSkin.RADIAL.id,
    previewBg = Color(0xFF1F2D3D),
    previewAccent = Color(0xFF67E8F9),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "cinematic_blue",
    label = "Cinematic Blue",
    themeMode = AurixPlayerSkin.CINEMATIC_BLUE.themeMode,
    accentHex = AurixPlayerSkin.CINEMATIC_BLUE.accentHex,
    playerSkinId = AurixPlayerSkin.CINEMATIC_BLUE.id,
    previewBg = Color(0xFF0A142B),
    previewAccent = Color(0xFF7B95D6),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "theater_cinema",
    label = "Theater Cinema",
    themeMode = AurixPlayerSkin.THEATER_CINEMA.themeMode,
    accentHex = AurixPlayerSkin.THEATER_CINEMA.accentHex,
    playerSkinId = AurixPlayerSkin.THEATER_CINEMA.id,
    previewBg = Color(0xFF04060B),
    previewAccent = Color(0xFF60A5FA),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  ),
  VideoThemePreset(
    id = "reels_vertical",
    label = "Reels Stage",
    themeMode = AurixPlayerSkin.REELS_VERTICAL.themeMode,
    accentHex = AurixPlayerSkin.REELS_VERTICAL.accentHex,
    playerSkinId = AurixPlayerSkin.REELS_VERTICAL.id,
    previewBg = Color(0xFF140B1C),
    previewAccent = Color(0xFFFF4D6D),
    supportsDynamicBg = true,
    supportsAmbientGlow = true
  )
)

/**
 * Sliding Liquid Glass 2-pill tab bar (`For You` | `Discover & Mixes`) unified with Library & Search.
 */
@Composable
fun VideoHomeTabPills(
  selectedTab: Int,
  darkTheme: Boolean,
  onSelectTab: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  GlassSegmented(
    options = listOf(
      SegOption(
        label = stringResource(id = R.string.home_tab_for_you),
        icon = Icons.Rounded.Home,
        testTag = "home_video_tab_0"
      ),
      SegOption(
        label = stringResource(id = R.string.home_tab_discover),
        icon = Icons.Rounded.AutoAwesome,
        testTag = "home_video_tab_1"
      )
    ),
    selectedIndex = selectedTab.coerceIn(0, 1),
    onSelect = onSelectTab,
    fillWidth = true,
    darkTheme = darkTheme,
    backdrop = Modifier,
    modifier = modifier
  )
}

/**
 * Liquid Glass "Your Mixes" shelf on Home (replaces duplicated 2x2 Library shortcut grid).
 */
@Composable
fun HomeLiquidMixesStrip(
  dailyDiscovery: PersonalMix?,
  discoverWeekly: DiscoverWeeklyPlaylist?,
  favoritesMix: PersonalMix?,
  myMixes: List<PersonalMix>,
  smartPlaylists: List<SmartPlaylist>,
  musicDna: MusicDnaProfile?,
  fastPreviewState: FastPreviewState = FastPreviewState(),
  darkTheme: Boolean,
  onOpenDailyDiscovery: () -> Unit,
  onOpenDiscoverWeekly: () -> Unit,
  onOpenFavoritesMix: () -> Unit,
  onOpenPersonalMix: (PersonalMix) -> Unit,
  onOpenSmartPlaylist: (SmartPlaylist) -> Unit,
  onOpenInsights: () -> Unit,
  onPlayTracks: (List<Song>) -> Unit,
  onPreviewSong: (Song) -> Unit = {},
  onSeeAllMixes: () -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("home_quick_mixes_section"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(id = R.string.home_quick_mixes_title),
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.ExtraBold,
          fontSize = 18.sp
        ),
        color = MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f)
      )
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .aurixCrystalGlassButton(
            shape = CircleShape,
            darkTheme = darkTheme,
            tone = AurixCrystalTone.NEUTRAL,
            pressedScale = 0.94f,
            onClick = onSeeAllMixes
          )
          .testTag("home_see_all_mixes_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = stringResource(id = R.string.home_see_all_mixes),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = accent
          )
          Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(15.dp)
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      val dailyTracks = dailyDiscovery?.tracks.orEmpty()
      val dailyLead = dailyTracks.firstOrNull()
      HomeCompactMixGlassTile(
        title = stringResource(id = R.string.home_daily_discovery_title),
        subtitle = if (dailyTracks.isNotEmpty()) {
          formatMixSummary(dailyTracks, dailyDiscovery?.badgeLabel)
        } else {
          dailyDiscovery?.subtitle ?: stringResource(id = R.string.mix_empty_loading)
        },
        icon = Icons.Rounded.Explore,
        accentColor = accent,
        artworkUrls = distinctMixArtworks(dailyTracks),
        darkTheme = darkTheme,
        canQuickPlay = dailyTracks.isNotEmpty(),
        isPreviewing = dailyLead != null && fastPreviewState.songId == dailyLead.id &&
          (fastPreviewState.isPlaying || fastPreviewState.isLoading),
        isPreviewLoading = dailyLead != null && fastPreviewState.songId == dailyLead.id && fastPreviewState.isLoading,
        onQuickPreview = dailyLead?.let { lead -> { onPreviewSong(lead) } },
        onQuickPlay = { if (dailyTracks.isNotEmpty()) onPlayTracks(dailyTracks) },
        onClick = onOpenDailyDiscovery,
        modifier = Modifier.testTag("home_mix_pill_daily")
      )

      val dwTracks = discoverWeekly?.tracks.orEmpty()
      val dwLead = dwTracks.firstOrNull()
      HomeCompactMixGlassTile(
        title = stringResource(id = R.string.home_discover_weekly_title),
        subtitle = if (discoverWeekly != null && dwTracks.isNotEmpty()) {
          "${dwTracks.size} picks · ${discoverWeekly.weekKey}"
        } else {
          stringResource(id = R.string.home_discover_weekly_empty)
        },
        icon = Icons.Rounded.AutoAwesome,
        accentColor = Color(0xFFA47BFF),
        artworkUrls = distinctMixArtworks(dwTracks),
        darkTheme = darkTheme,
        canQuickPlay = dwTracks.isNotEmpty(),
        isPreviewing = dwLead != null && fastPreviewState.songId == dwLead.id &&
          (fastPreviewState.isPlaying || fastPreviewState.isLoading),
        isPreviewLoading = dwLead != null && fastPreviewState.songId == dwLead.id && fastPreviewState.isLoading,
        onQuickPreview = dwLead?.let { lead -> { onPreviewSong(lead) } },
        onQuickPlay = { if (dwTracks.isNotEmpty()) onPlayTracks(dwTracks) },
        onClick = onOpenDiscoverWeekly,
        modifier = Modifier.testTag("home_mix_pill_weekly")
      )

      if (favoritesMix != null && favoritesMix.tracks.isNotEmpty()) {
        val favLead = favoritesMix.tracks.firstOrNull()
        HomeCompactMixGlassTile(
          title = stringResource(id = R.string.home_favorites_mix_title),
          subtitle = formatMixSummary(favoritesMix.tracks, stringResource(id = R.string.home_favorites)),
          icon = Icons.Rounded.Favorite,
          accentColor = HeartRed,
          artworkUrls = distinctMixArtworks(favoritesMix.tracks),
          darkTheme = darkTheme,
          canQuickPlay = true,
          isPreviewing = favLead != null && fastPreviewState.songId == favLead.id &&
            (fastPreviewState.isPlaying || fastPreviewState.isLoading),
          isPreviewLoading = favLead != null && fastPreviewState.songId == favLead.id && fastPreviewState.isLoading,
          onQuickPreview = favLead?.let { lead -> { onPreviewSong(lead) } },
          onQuickPlay = { onPlayTracks(favoritesMix.tracks) },
          onClick = onOpenFavoritesMix,
          modifier = Modifier.testTag("home_mix_pill_favorites")
        )
      }

      myMixes.take(3).forEach { mix ->
        val mixTint = parseHexColor(mix.accentHex, darkTheme)
        val mixLead = mix.tracks.firstOrNull()
        val artworks = if (mix.artworkUrl.isNotBlank() && mix.artworkUrl != APP_ICON_ARTWORK) {
          (listOf(mix.artworkUrl) + distinctMixArtworks(mix.tracks)).distinct().take(4)
        } else {
          distinctMixArtworks(mix.tracks)
        }
        HomeCompactMixGlassTile(
          title = mix.title,
          subtitle = formatMixSummary(mix.tracks, mix.badgeLabel),
          icon = Icons.Rounded.QueueMusic,
          accentColor = mixTint,
          artworkUrls = artworks,
          darkTheme = darkTheme,
          canQuickPlay = mix.tracks.isNotEmpty(),
          isPreviewing = mixLead != null && fastPreviewState.songId == mixLead.id &&
            (fastPreviewState.isPlaying || fastPreviewState.isLoading),
          isPreviewLoading = mixLead != null && fastPreviewState.songId == mixLead.id && fastPreviewState.isLoading,
          onQuickPreview = mixLead?.let { lead -> { onPreviewSong(lead) } },
          onQuickPlay = { onPlayTracks(mix.tracks) },
          onClick = { onOpenPersonalMix(mix) },
          modifier = Modifier.testTag("home_mix_pill_${mix.id}")
        )
      }

      // Always surface top smart playlists on Home alongside personal mixes
      smartPlaylists.take(3).forEach { sp ->
        val spLead = sp.tracks.firstOrNull()
        HomeCompactMixGlassTile(
          title = sp.title,
          subtitle = "${sp.tracks.size} · ${sp.bpmRangeLabel}",
          icon = Icons.Rounded.GraphicEq,
          accentColor = AurixTealAccent,
          artworkUrls = distinctMixArtworks(sp.tracks),
          darkTheme = darkTheme,
          canQuickPlay = sp.tracks.isNotEmpty(),
          isPreviewing = spLead != null && fastPreviewState.songId == spLead.id &&
            (fastPreviewState.isPlaying || fastPreviewState.isLoading),
          isPreviewLoading = spLead != null && fastPreviewState.songId == spLead.id && fastPreviewState.isLoading,
          onQuickPreview = spLead?.let { lead -> { onPreviewSong(lead) } },
          onQuickPlay = { onPlayTracks(sp.tracks) },
          onClick = { onOpenSmartPlaylist(sp) },
          modifier = Modifier.testTag("home_smart_pill_${sp.id}")
        )
      }

      HomeCompactMixGlassTile(
        title = stringResource(id = R.string.insights_pill_title),
        subtitle = musicDna?.takeIf { it.hasEnoughHistory }?.let { "${it.totalQualifiedPlays} plays" }
          ?: stringResource(id = R.string.insights_pill_sub),
        icon = Icons.Rounded.Insights,
        accentColor = MaterialTheme.colorScheme.secondary,
        artworkUrls = emptyList(),
        darkTheme = darkTheme,
        canQuickPlay = false,
        isPreviewing = false,
        isPreviewLoading = false,
        onQuickPreview = null,
        onQuickPlay = {},
        onClick = onOpenInsights,
        modifier = Modifier.testTag("home_mix_pill_insights")
      )
    }
  }
}

private fun distinctMixArtworks(tracks: List<Song>): List<String> {
  return tracks.mapNotNull { t ->
    t.artworkUrl.takeIf { it.isNotBlank() && it != APP_ICON_ARTWORK }
  }.distinct().take(4)
}

private fun formatMixSummary(tracks: List<Song>, tag: String?): String {
  val totalMin = (tracks.sumOf { it.durationSeconds.coerceAtLeast(0L) } / 60L).toInt()
  val durPart = if (totalMin > 0) " · ${totalMin}m" else ""
  val tagPart = tag?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""
  return "${tracks.size} tracks$durPart$tagPart"
}

@Composable
internal fun MixMosaicArtwork(
  artworkUrls: List<String>,
  title: String,
  icon: ImageVector,
  accentColor: Color,
  darkTheme: Boolean,
  modifier: Modifier = Modifier
) {
  val borderColor = Color.White.copy(alpha = if (darkTheme) 0.24f else 0.72f)
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .clip(RoundedCornerShape(13.dp))
      .background(
        Brush.linearGradient(
          listOf(accentColor.copy(alpha = 0.38f), accentColor.copy(alpha = 0.14f))
        )
      )
      .border(0.75.dp, borderColor, RoundedCornerShape(13.dp))
  ) {
    when {
      artworkUrls.size >= 4 -> {
        Column(modifier = Modifier.fillMaxSize()) {
          Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AsyncImage(
              model = artworkUrls[0],
              contentDescription = title,
              contentScale = ContentScale.Crop,
              modifier = Modifier.weight(1f).fillMaxHeight()
            )
            AsyncImage(
              model = artworkUrls[1],
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.weight(1f).fillMaxHeight()
            )
          }
          Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            AsyncImage(
              model = artworkUrls[2],
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.weight(1f).fillMaxHeight()
            )
            AsyncImage(
              model = artworkUrls[3],
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.weight(1f).fillMaxHeight()
            )
          }
        }
      }
      artworkUrls.size >= 2 -> {
        Row(modifier = Modifier.fillMaxSize()) {
          AsyncImage(
            model = artworkUrls[0],
            contentDescription = title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).fillMaxHeight()
          )
          AsyncImage(
            model = artworkUrls[1],
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.weight(1f).fillMaxHeight()
          )
        }
      }
      artworkUrls.isNotEmpty() -> {
        AsyncImage(
          model = artworkUrls.first(),
          contentDescription = title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      }
      else -> {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (darkTheme) Color.White else accentColor,
          modifier = Modifier.size(20.dp)
        )
      }
    }
  }
}

@Composable
private fun HomeCompactMixGlassTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  artworkUrls: List<String>,
  darkTheme: Boolean,
  canQuickPlay: Boolean,
  isPreviewing: Boolean,
  isPreviewLoading: Boolean,
  onQuickPreview: (() -> Unit)?,
  onQuickPlay: () -> Unit,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .width(176.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(20.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = accentColor,
        cornerRadiusHint = 20.dp,
        pressedScale = 0.96f,
        hoveredScale = 1.02f,
        onClick = onClick
      )
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(11.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        MixMosaicArtwork(
          artworkUrls = artworkUrls,
          title = title,
          icon = icon,
          accentColor = accentColor,
          darkTheme = darkTheme,
          modifier = Modifier.size(46.dp)
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(0.dp)
        ) {
          if (onQuickPreview != null) {
            IconButton(
              onClick = onQuickPreview,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("home_mix_preview_btn_${title.lowercase().replace(" ", "_")}")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(30.dp)
                  .clip(CircleShape)
                  .background(
                    if (isPreviewing) accentColor else Color.Transparent
                  )
                  .border(
                    0.75.dp,
                    accentColor.copy(alpha = if (isPreviewing) 0.9f else 0.35f),
                    CircleShape
                  )
              ) {
                if (isPreviewLoading) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = Color.White
                  )
                } else {
                  Icon(
                    imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.Hearing,
                    contentDescription = stringResource(id = R.string.preview_song_cd),
                    tint = if (isPreviewing) Color.White else if (darkTheme) Color.White else accentColor,
                    modifier = Modifier.size(15.dp)
                  )
                }
              }
            }
          }

          if (canQuickPlay) {
            IconButton(
              onClick = onQuickPlay,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("home_mix_play_btn_${title.lowercase().replace(" ", "_")}")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .size(32.dp)
                  .clip(CircleShape)
                  .background(accentColor.copy(alpha = if (darkTheme) 0.28f else 0.16f))
                  .border(0.75.dp, accentColor.copy(alpha = 0.45f), CircleShape)
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(id = R.string.album_action_play),
                  tint = if (darkTheme) Color.White else accentColor,
                  modifier = Modifier.size(17.dp)
                )
              }
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 13.5.sp
          ),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

/**
 * Clean 2×2 Quick Playlist Grid (retained for optional reuse).
 */
@Composable
fun VideoHomeQuickPlaylistGrid(
  favoritesCount: Int,
  localSongsCount: Int,
  recentArtworkUrl: String?,
  darkTheme: Boolean,
  onOpenLikedSongs: () -> Unit,
  onOpenMySongs: () -> Unit,
  onOpenRecent: () -> Unit,
  onCreateOrImportPlaylist: () -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      VideoQuickGridTile(
        title = "Liked Songs",
        subtitle = "$favoritesCount tracks",
        darkTheme = darkTheme,
        onClick = onOpenLikedSongs,
        modifier = Modifier.weight(1f).testTag("home_video_liked_tile"),
        leadingIcon = {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(11.dp))
              .background(
                Brush.linearGradient(listOf(accent, Color(0xFF6366F1)))
              )
          ) {
            Icon(
              imageVector = Icons.Rounded.Favorite,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(21.dp)
            )
          }
        }
      )

      VideoQuickGridTile(
        title = "My Songs",
        subtitle = "$localSongsCount offline",
        darkTheme = darkTheme,
        onClick = onOpenMySongs,
        modifier = Modifier.weight(1f).testTag("home_video_mysongs_tile"),
        leadingIcon = {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(11.dp))
              .background(
                if (darkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFEDE9F8)
              )
          ) {
            Icon(
              imageVector = Icons.Rounded.LibraryMusic,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(21.dp)
            )
          }
        }
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      VideoQuickGridTile(
        title = "Recently Played",
        subtitle = "Jump back in",
        darkTheme = darkTheme,
        onClick = onOpenRecent,
        modifier = Modifier.weight(1f).testTag("home_video_recent_tile"),
        leadingIcon = {
          if (!recentArtworkUrl.isNullOrBlank()) {
            AsyncImage(
              model = recentArtworkUrl,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
            )
          } else {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(if (darkTheme) Color(0xFF1F273B) else Color(0xFFE7EEF9))
            ) {
              Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(21.dp)
              )
            }
          }
        }
      )

      VideoQuickGridTile(
        title = "Create playlist",
        subtitle = "Or import link",
        darkTheme = darkTheme,
        onClick = onCreateOrImportPlaylist,
        modifier = Modifier.weight(1f).testTag("home_video_create_playlist_tile"),
        leadingIcon = {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(44.dp)
              .clip(RoundedCornerShape(11.dp))
              .background(if (darkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFF1A1D24))
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(22.dp)
            )
          }
        }
      )
    }
  }
}

@Composable
private fun VideoQuickGridTile(
  title: String,
  subtitle: String,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: @Composable () -> Unit
) {
  Box(
    modifier = modifier
      .height(62.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(18.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.NEUTRAL,
        cornerRadiusHint = 18.dp,
        pressedScale = 0.96f,
        hoveredScale = 1.02f,
        touchGlowAlpha = 0.14f,
        onClick = onClick
      )
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      leadingIcon()
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(1.dp)
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

/**
 * Compact 1-Tap "Every Theme · Pick Your Player" switcher strip.
 */
@Composable
fun VideoThemeAndSkinQuickStrip(
  activePlayerSkinId: String,
  darkTheme: Boolean,
  onApplyPreset: (VideoThemePreset) -> Unit,
  onOpenPlayerSkinPicker: () -> Unit,
  modifier: Modifier = Modifier
) {
  val activeSkin = remember(activePlayerSkinId) { AurixPlayerSkin.fromId(activePlayerSkinId) }
  val accent = MaterialTheme.colorScheme.primary

  Box(
    modifier = modifier
      .fillMaxWidth()
      .aurixCrystalGlass(
        shape = RoundedCornerShape(22.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.NEUTRAL,
        cornerRadiusHint = 22.dp
      )
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = accent,
              modifier = Modifier.size(15.dp)
            )
            Text(
              text = "Player Themes · ${activeSkin.title}",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Text(
            text = activeSkin.glowSupportBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = if (activeSkin.supportsDynamicBg) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .aurixCrystalGlassButton(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = AurixCrystalTone.TINTED,
              tintColor = accent,
              pressedScale = 0.92f,
              onClick = onOpenPlayerSkinPicker
            )
            .testTag("home_open_skin_picker_chip")
        ) {
          Text(
            text = "All ${AurixPlayerSkin.entries.size}",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        AurixVideoThemePresets.forEach { preset ->
          val isSelected = activePlayerSkinId == preset.playerSkinId
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = if (isSelected) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                tintColor = accent,
                isFocused = isSelected,
                pressedScale = 0.93f,
                onClick = { onApplyPreset(preset) }
              )
              .testTag("home_theme_preset_${preset.id}")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(preset.previewBg)
                  .border(2.dp, preset.previewAccent, CircleShape)
              )
              Text(
                text = preset.label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Liquid Glass Ranked Trending Chart List with feed filter pills & ranked song cards.
 */
@Composable
fun VideoRankedTrendingChartSection(
  songs: List<Song>,
  isLoading: Boolean,
  selectedFeed: DailyFeedCategory,
  currentSongId: String?,
  isPlaying: Boolean,
  fastPreviewState: FastPreviewState = FastPreviewState(),
  darkTheme: Boolean,
  onSelectFeed: (DailyFeedCategory) -> Unit,
  onRefresh: () -> Unit,
  onSongClick: (Song, List<Song>) -> Unit,
  onPreviewClick: (Song) -> Unit = {},
  onFavoriteClick: (Song) -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary
  val chipInactiveBg = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("home_video_ranked_trending"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = "Trending",
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
          color = MaterialTheme.colorScheme.onBackground
        )
        Icon(
          imageVector = Icons.Rounded.TrendingUp,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp)
        )
      }

      val feedOptions = listOf(
        DailyFeedCategory.TIKTOK_VIRAL to "Week",
        DailyFeedCategory.DAILY_CHARTS to "Month",
        DailyFeedCategory.PHONK_EDITS to "Year",
        DailyFeedCategory.KHMER_ASIA to "Khmer"
      )
      Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        feedOptions.forEach { (cat, label) ->
          val active = selectedFeed == cat
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = if (active) AurixCrystalTone.MILKY_PEARL else AurixCrystalTone.NEUTRAL,
                pressedScale = 0.92f,
                role = Role.Tab,
                onClick = { onSelectFeed(cat) }
              )
              .testTag("home_trending_period_${label.lowercase()}")
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (active) Color(0xFF0F172A) else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
            )
          }
        }
      }
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixCrystalGlass(
          shape = RoundedCornerShape(24.dp),
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          cornerRadiusHint = 24.dp
        )
        .padding(horizontal = 10.dp, vertical = 10.dp)
    ) {
      if (isLoading && songs.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
          contentAlignment = Alignment.Center
        ) {
          CircularProgressIndicator(color = accent, strokeWidth = 2.5.dp)
        }
      } else if (songs.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .aurixCrystalGlassButton(
              shape = RoundedCornerShape(16.dp),
              darkTheme = darkTheme,
              tone = AurixCrystalTone.TINTED,
              tintColor = accent,
              cornerRadiusHint = 16.dp,
              pressedScale = 0.97f,
              onClick = onRefresh
            )
            .testTag("home_trending_refresh_card")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
              text = "Tap to load Trending charts",
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface
            )
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          val displayList = songs.take(10)
          displayList.forEachIndexed { idx, song ->
            val isActive = currentSongId == song.id
            val rowInteraction = remember(song.id) { MutableInteractionSource() }
            Surface(
              onClick = { onSongClick(song, songs) },
              interactionSource = rowInteraction,
              shape = RoundedCornerShape(16.dp),
              color = if (isActive) {
                accent.copy(alpha = if (darkTheme) 0.18f else 0.12f)
              } else {
                Color.Transparent
              },
              modifier = Modifier
                .fillMaxWidth()
                .aurixLiquidTouch(
                  interactionSource = rowInteraction,
                  pressedScale = 0.974f,
                  hoveredScale = 1.012f,
                  glowShape = RoundedCornerShape(16.dp),
                  touchGlowAlpha = 0.11f
                )
                .testTag("home_ranked_song_row_${idx + 1}")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Text(
                  text = "${idx + 1}",
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                  ),
                  color = if (idx < 3 || isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.width(22.dp)
                )

                Box(
                  modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(chipInactiveBg)
                ) {
                  AsyncImage(
                    model = song.artworkUrl,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                  )
                  if (isActive && isPlaying) {
                    Box(
                      contentAlignment = Alignment.Center,
                      modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Playing",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                      )
                    }
                  }
                }

                Column(
                  modifier = Modifier.weight(1f),
                  verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                  Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 14.5.sp
                    ),
                    color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  val metaSuffix = buildString {
                    if (song.genre.isNotBlank()) append(" · ${song.genre}")
                    if (song.durationSeconds > 0L) {
                      val mins = song.durationSeconds / 60L
                      val secs = song.durationSeconds % 60L
                      append(" · %d:%02d".format(mins, secs))
                    }
                  }
                  Text(
                    text = "${song.artist}$metaSuffix",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                val isThisPreview = fastPreviewState.songId == song.id &&
                  (fastPreviewState.isPlaying || fastPreviewState.isLoading)
                val previewInteraction = remember(song.id) { MutableInteractionSource() }
                IconButton(
                  onClick = { onPreviewClick(song) },
                  interactionSource = previewInteraction,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .aurixLiquidTouch(
                      interactionSource = previewInteraction,
                      pressedScale = 0.86f,
                      glowShape = CircleShape
                    )
                    .testTag("home_trending_preview_${idx + 1}")
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(30.dp)
                  ) {
                    if (isThisPreview) {
                      CircularProgressIndicator(
                        progress = {
                          if (fastPreviewState.isLoading) 0.35f
                          else fastPreviewState.progress.coerceIn(0.05f, 1f)
                        },
                        modifier = Modifier.size(28.dp),
                        strokeWidth = 2.dp,
                        color = accent,
                        trackColor = accent.copy(alpha = 0.22f)
                      )
                    }
                    Icon(
                      imageVector = if (isThisPreview) Icons.Rounded.Stop else Icons.Rounded.Hearing,
                      contentDescription = stringResource(id = R.string.preview_song_cd),
                      tint = if (isThisPreview) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(17.dp)
                    )
                  }
                }

                val favInteraction = remember(song.id) { MutableInteractionSource() }
                IconButton(
                  onClick = { onFavoriteClick(song) },
                  interactionSource = favInteraction,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .aurixLiquidTouch(
                      interactionSource = favInteraction,
                      pressedScale = 0.86f,
                      glowShape = CircleShape
                    )
                ) {
                  Icon(
                    imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (song.isFavorite) Color(0xFFFF3B5C) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(19.dp)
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
