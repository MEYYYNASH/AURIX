package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.Song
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
  val inactiveBg = if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
  val inactiveBorder = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.09f)

  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    listOf("For You", "Community & Mixes").forEachIndexed { index, label ->
      val selected = selectedTab == index
      val bg by animateColorAsState(
        targetValue = if (selected) accent else inactiveBg,
        animationSpec = tween(220),
        label = "home_pill_bg_$index"
      )
      val contentColor = if (selected) {
        if (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f > 0.62f) Color(0xFF0B0D12) else Color.White
      } else {
        MaterialTheme.colorScheme.onSurface
      }
      Surface(
        onClick = { onSelectTab(index) },
        shape = RoundedCornerShape(14.dp),
        color = bg,
        border = if (selected) null else BorderStroke(1.dp, inactiveBorder),
        modifier = Modifier
          .weight(1f)
          .height(42.dp)
          .testTag("home_video_tab_$index")
      ) {
        Box(contentAlignment = Alignment.Center) {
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
  val cardBg = if (darkTheme) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.92f)
  val cardBorder = if (darkTheme) Color.White.copy(alpha = 0.11f) else Color.Black.copy(alpha = 0.07f)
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
        cardBg = cardBg,
        cardBorder = cardBorder,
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
        cardBg = cardBg,
        cardBorder = cardBorder,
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
        cardBg = cardBg,
        cardBorder = cardBorder,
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
        cardBg = cardBg,
        cardBorder = cardBorder,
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
  cardBg: Color,
  cardBorder: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  leadingIcon: @Composable () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(15.dp),
    color = cardBg,
    border = BorderStroke(1.dp, cardBorder),
    modifier = modifier.height(60.dp)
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
  val stripBg = if (darkTheme) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.85f)
  val stripBorder = if (darkTheme) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)

  Surface(
    shape = RoundedCornerShape(18.dp),
    color = stripBg,
    border = BorderStroke(1.dp, stripBorder),
    modifier = modifier.fillMaxWidth()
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
              text = "6 Themes · ${activeSkin.title}",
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
        Surface(
          onClick = onOpenPlayerSkinPicker,
          shape = CircleShape,
          color = accent.copy(alpha = 0.16f),
          modifier = Modifier.testTag("home_open_skin_picker_chip")
        ) {
          Text(
            text = "All 6",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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
          Surface(
            onClick = { onApplyPreset(preset) },
            shape = CircleShape,
            color = if (isSelected) accent.copy(alpha = 0.18f) else Color.Transparent,
            border = BorderStroke(
              width = if (isSelected) 1.4.dp else 1.dp,
              color = if (isSelected) accent else stripBorder
            ),
            modifier = Modifier.testTag("home_theme_preset_${preset.id}")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
          val activeTextColor = if (accent.red * 0.299f + accent.green * 0.587f + accent.blue * 0.114f > 0.62f) {
            Color(0xFF0B0D12)
          } else {
            Color.White
          }
          Surface(
            onClick = { onSelectFeed(cat) },
            shape = CircleShape,
            color = if (active) accent else chipInactiveBg,
            modifier = Modifier.testTag("home_trending_period_${label.lowercase()}")
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (active) activeTextColor else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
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
          Surface(
            onClick = { onSongClick(song, songs) },
            shape = RoundedCornerShape(15.dp),
            color = if (isActive) {
              accent.copy(alpha = if (darkTheme) 0.16f else 0.12f)
            } else {
              Color.Transparent
            },
            modifier = Modifier
              .fillMaxWidth()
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

              IconButton(
                onClick = { onFavoriteClick(song) },
                modifier = Modifier.size(38.dp)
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
