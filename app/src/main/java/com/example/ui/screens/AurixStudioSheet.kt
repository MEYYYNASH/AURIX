package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Song
import com.example.ui.glass.LocalAurixLiquidGlass

/**
 * ============================================================================
 * AURIX CREATIVE STUDIO HUB
 * ============================================================================
 * Unifies all creative tools in one Liquid Glass launchpad:
 *  - Lyrics Sync Studio (unlocked for everyone, no Developer Mode gate)
 *  - Lyric Video & Story Card Maker (9:16 TikTok/Reels export)
 *  - Cover Art Studio (custom album covers & studio typography)
 *  - Widget Studio (live home-screen widget customizer)
 *  - Monthly Recap & Insights
 *  - Audio Pro Equalizer
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AurixStudioHubSheet(
  currentSong: Song?,
  customLyricsCount: Int,
  albumsCount: Int,
  onOpenLyricsSyncStudio: () -> Unit,
  onOpenLyricVideoMaker: () -> Unit,
  onOpenCoverArtStudio: () -> Unit,
  onOpenWidgetStudio: () -> Unit,
  onOpenMonthlyRecap: () -> Unit,
  onOpenInsights: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onDismiss: () -> Unit
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val bgColor = MaterialTheme.colorScheme.background
  val isDark = surfaceColor.luminance() < 0.5f
  val isAmoled = isDark && bgColor == Color.Black
  val liquidGlass = LocalAurixLiquidGlass.current
  val accent = MaterialTheme.colorScheme.primary
  val secondaryAccent = MaterialTheme.colorScheme.secondary

  val sheetShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val sheetFill = when {
    isAmoled -> Color(0xFF07060D).copy(alpha = androidx.compose.ui.util.lerp(0.70f, 0.97f, glassFraction))
    isDark -> Color(0xFF0C0B16).copy(alpha = androidx.compose.ui.util.lerp(0.68f, 0.96f, glassFraction))
    else -> surfaceColor.copy(alpha = androidx.compose.ui.util.lerp(0.80f, 0.97f, glassFraction))
  }
  val topBorderBrush = Brush.verticalGradient(
    colors = if (isDark) {
      listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.08f))
    } else {
      listOf(Color.White.copy(alpha = 0.96f), Color.Black.copy(alpha = 0.08f))
    }
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    scrimColor = Color.Black.copy(alpha = 0.58f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .clip(sheetShape)
        .background(sheetFill)
        .background(
          Brush.radialGradient(
            colors = listOf(
              accent.copy(alpha = if (isDark) 0.22f else 0.11f),
              Color.Transparent
            ),
            center = Offset(180f, 90f),
            radius = 640f
          )
        )
        .background(
          Brush.radialGradient(
            colors = listOf(
              secondaryAccent.copy(alpha = if (isDark) 0.16f else 0.08f),
              Color.Transparent
            ),
            center = Offset(860f, 420f),
            radius = 580f
          )
        )
        .border(1.dp, topBorderBrush, sheetShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 10.dp, bottom = 24.dp)
          .testTag("aurix_studio_hub_sheet"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Grab handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(40.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        )

        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(30.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(
                    Brush.linearGradient(listOf(accent, secondaryAccent))
                  ),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(17.dp)
                )
              }
              Text(
                text = stringResource(id = R.string.studio_hub_title),
                style = MaterialTheme.typography.titleLarge.copy(
                  fontSize = 21.sp,
                  fontWeight = FontWeight.ExtraBold
                ),
                color = MaterialTheme.colorScheme.onSurface
              )
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = stringResource(id = R.string.studio_hub_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("studio_hub_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.cd_close_sheet),
              tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        // Active Song Context Strip
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = if (isDark) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.04f),
          border = BorderStroke(
            1.dp,
            if (isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.07f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (currentSong != null) {
              SongArtwork(
                song = currentSong,
                modifier = Modifier.size(40.dp),
                cornerRadius = 10.dp,
                iconSize = 18.dp
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.studio_active_track_label),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = if (isDark) Color(0xFF22D3EE) else accent
                )
                Text(
                  text = "${currentSong.title} • ${currentSong.artist}",
                  style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            } else {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
              )
              Text(
                text = stringResource(id = R.string.studio_no_active_track_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        // 2x2 Primary Creative Studio Tiles
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_lyrics_title),
            subtitle = if (customLyricsCount > 0) {
              stringResource(id = R.string.studio_tile_lyrics_count, customLyricsCount)
            } else {
              stringResource(id = R.string.studio_tile_lyrics_sub)
            },
            icon = Icons.Rounded.Lyrics,
            gradientColors = listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)),
            isDark = isDark,
            enabled = currentSong != null,
            badgeText = if (currentSong == null) stringResource(id = R.string.studio_play_song_badge) else null,
            testTag = "studio_tile_lyrics_sync",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenLyricsSyncStudio()
            }
          )
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_video_title),
            subtitle = stringResource(id = R.string.studio_tile_video_sub),
            icon = Icons.Rounded.Movie,
            gradientColors = listOf(Color(0xFFEC4899), Color(0xFF8B5CF6)),
            isDark = isDark,
            enabled = currentSong != null,
            badgeText = if (currentSong == null) stringResource(id = R.string.studio_play_song_badge) else "9:16",
            testTag = "studio_tile_lyric_video",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenLyricVideoMaker()
            }
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_cover_title),
            subtitle = if (albumsCount > 0) {
              stringResource(id = R.string.studio_tile_cover_count, albumsCount)
            } else {
              stringResource(id = R.string.studio_tile_cover_sub)
            },
            icon = Icons.Rounded.Palette,
            gradientColors = listOf(Color(0xFF06B6D4), Color(0xFF3B82F6)),
            isDark = isDark,
            enabled = true,
            testTag = "studio_tile_cover_art",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenCoverArtStudio()
            }
          )
          StudioFeatureTile(
            title = stringResource(id = R.string.studio_tile_widgets_title),
            subtitle = stringResource(id = R.string.studio_tile_widgets_sub),
            icon = Icons.Rounded.Widgets,
            gradientColors = listOf(Color(0xFFF59E0B), Color(0xFFEF4444)),
            isDark = isDark,
            enabled = true,
            testTag = "studio_tile_widget_studio",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenWidgetStudio()
            }
          )
        }

        // Secondary Studio Row: Monthly Recap, Insights, Equalizer
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_recap),
            icon = Icons.Rounded.AutoStories,
            tint = if (isDark) Color(0xFFA855F7) else Color(0xFF7C3AED),
            isDark = isDark,
            testTag = "studio_pill_recap",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenMonthlyRecap()
            }
          )
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_insights),
            icon = Icons.Rounded.Insights,
            tint = if (isDark) Color(0xFF22D3EE) else Color(0xFF0284C7),
            isDark = isDark,
            testTag = "studio_pill_insights",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenInsights()
            }
          )
          StudioQuickPill(
            label = stringResource(id = R.string.studio_pill_eq),
            icon = Icons.Rounded.GraphicEq,
            tint = accent,
            isDark = isDark,
            testTag = "studio_pill_eq",
            modifier = Modifier.weight(1f),
            onClick = {
              onDismiss()
              onOpenEqualizer()
            }
          )
        }
      }
    }
  }
}

@Composable
private fun StudioFeatureTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  gradientColors: List<Color>,
  isDark: Boolean,
  enabled: Boolean,
  badgeText: String? = null,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val shape = RoundedCornerShape(22.dp)
  val surfaceFill = if (isDark) {
    Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = if (enabled) 0.13f else 0.05f),
        Color.White.copy(alpha = if (enabled) 0.04f else 0.02f)
      )
    )
  } else {
    Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = if (enabled) 0.94f else 0.55f),
        Color(0xFFF1F5F9).copy(alpha = if (enabled) 0.88f else 0.50f)
      )
    )
  }
  val borderColor = if (isDark) {
    Color.White.copy(alpha = if (enabled) 0.18f else 0.07f)
  } else {
    Color.Black.copy(alpha = if (enabled) 0.09f else 0.05f)
  }

  Box(
    modifier = modifier
      .heightIn(min = 128.dp)
      .clip(shape)
      .background(surfaceFill)
      .border(1.dp, borderColor, shape)
      .clickable(enabled = enabled, onClick = onClick)
      .padding(14.dp)
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier.fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(
              Brush.linearGradient(
                colors = if (enabled) gradientColors else gradientColors.map { it.copy(alpha = 0.35f) }
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (enabled) 1f else 0.6f),
            modifier = Modifier.size(21.dp)
          )
        }
        if (!badgeText.isNullOrBlank()) {
          Surface(
            shape = CircleShape,
            color = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.06f)
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
          }
        }
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 14.5.sp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (enabled) 1f else 0.50f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (enabled) 0.90f else 0.50f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun StudioQuickPill(
  label: String,
  icon: ImageVector,
  tint: Color,
  isDark: Boolean,
  testTag: String,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.045f),
    border = BorderStroke(
      1.dp,
      if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
    ),
    modifier = modifier
      .defaultMinSize(minHeight = 48.dp)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
