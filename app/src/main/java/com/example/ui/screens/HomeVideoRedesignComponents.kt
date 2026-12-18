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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import coil.compose.AsyncImage
import com.example.model.Song
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixLiquidTouch
import com.example.viewmodel.DailyFeedCategory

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
  )
)

/**
 * Clean 2-pill tab bar (`For You` | `Discover`) matching the top of the video (00:01–00:04).
 */
@Composable
fun VideoHomeTabPills(
  selectedTab: Int,
  darkTheme: Boolean,
  onSelectTab: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    listOf("For You", "Discover & Mixes").forEachIndexed { index, label ->
      val selected = selectedTab == index
      val contentColor = if (selected) {
        if (darkTheme) Color.White else Color(0xFF0F172A)
      } else {
        MaterialTheme.colorScheme.onSurface
      }
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .weight(1f)
          .minimumInteractiveComponentSize()
          .height(44.dp)
          .aurixCrystalGlassButton(
            shape = CircleShape,
            darkTheme = darkTheme,
            tone = if (selected) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
            tintColor = accent,
            isFocused = selected,
            pressedScale = 0.94f,
            role = Role.Tab,
            onClick = { onSelectTab(index) }
          )
          .testTag("home_video_tab_$index")
      ) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = contentColor,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

/**
 * Clean 2×2 Quick Playlist Grid matching 00:01–00:04 of the video:
 *  - Liked Songs | My Songs
 *  - Recently Played | + Create playlist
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
 * Compact 1-Tap "Every Theme · Pick Your Player" switcher strip directly on Home
 * so the user immediately sees and can test the Pop Cream, Violet Dark, Neon Lime,
 * and Player Skin transformations from the video!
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
 * Clean Ranked Trending Chart List (exact video frames 00:01–00:04):
 * Header with `Trending` + filter pills (`Week` | `Month` | `Year`) + numbered rows `1`, `2`, `3`...
 */
@Composable
fun VideoRankedTrendingChartSection(
  songs: List<Song>,
  isLoading: Boolean,
  selectedFeed: DailyFeedCategory,
  currentSongId: String?,
  isPlaying: Boolean,
  darkTheme: Boolean,
  onSelectFeed: (DailyFeedCategory) -> Unit,
  onRefresh: () -> Unit,
  onSongClick: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary
  val chipInactiveBg = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)

  Column(
    modifier = modifier.fillMaxWidth().testTag("home_video_ranked_trending"),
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
          style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 21.sp),
          color = MaterialTheme.colorScheme.onBackground
        )
        Icon(
          imageVector = Icons.Rounded.TrendingUp,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp)
        )
      }

      // Period / Feed Filter Pills (Week / Month / Year style from video)
      val feedOptions = listOf(
        DailyFeedCategory.TIKTOK_VIRAL to "Week",
        DailyFeedCategory.DAILY_CHARTS to "Month",
        DailyFeedCategory.PHONK_EDITS to "Year"
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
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
      Surface(
        onClick = onRefresh,
        shape = RoundedCornerShape(16.dp),
        color = chipInactiveBg,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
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
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val displayList = songs.take(10)
        displayList.forEachIndexed { idx, song ->
          val isActive = currentSongId == song.id
          val rowInteraction = remember(song.id) { MutableInteractionSource() }
          Surface(
            onClick = { onSongClick(song, songs) },
            interactionSource = rowInteraction,
            shape = RoundedCornerShape(15.dp),
            color = if (isActive) {
              accent.copy(alpha = if (darkTheme) 0.16f else 0.12f)
            } else {
              Color.Transparent
            },
            modifier = Modifier
              .fillMaxWidth()
              .aurixLiquidTouch(
                interactionSource = rowInteraction,
                pressedScale = 0.974f,
                hoveredScale = 1.012f,
                glowShape = RoundedCornerShape(15.dp),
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
              // Crisp Rank Number ("1", "2", "3"...)
              Text(
                text = "${idx + 1}",
                style = MaterialTheme.typography.titleMedium.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 15.sp
                ),
                color = if (idx < 3 || isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(22.dp)
              )

              // Clean Rounded Square Artwork
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(RoundedCornerShape(11.dp))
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

              // Track Title & Artist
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
                Text(
                  text = song.artist,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              val favInteraction = remember(song.id) { MutableInteractionSource() }
              IconButton(
                onClick = { onFavoriteClick(song) },
                interactionSource = favInteraction,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(38.dp)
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
