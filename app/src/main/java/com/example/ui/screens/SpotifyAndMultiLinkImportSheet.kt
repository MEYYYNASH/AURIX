package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MusicImportPlatform
import com.example.data.UniversalMusicLinkImporter

val SpotifyBrandGreen = Color(0xFF1DB954)
val YoutubeBrandRed = Color(0xFFEF4444)
val AppleMusicBrandPink = Color(0xFFFA243C)
val DeezerBrandPurple = Color(0xFFA238FF)
val SoundCloudBrandOrange = Color(0xFFFF5500)
val TikTokBrandCyan = Color(0xFF00D4C8)

data class QuickSpotifyPreset(
  val title: String,
  val subtitle: String,
  val url: String,
  val badge: String,
  val accentColor: Color
)

val CuratedSpotifyAndMusicPresets = listOf(
  QuickSpotifyPreset(
    title = "Today's Top Hits",
    subtitle = "Spotify Official Playlist",
    url = "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M",
    badge = "SPOTIFY",
    accentColor = SpotifyBrandGreen
  ),
  QuickSpotifyPreset(
    title = "Lo-Fi Beats",
    subtitle = "Spotify Chill & Study List",
    url = "https://open.spotify.com/playlist/37i9dQZF1DWWQRwui0ExPn",
    badge = "SPOTIFY",
    accentColor = SpotifyBrandGreen
  ),
  QuickSpotifyPreset(
    title = "Viral Hits Global",
    subtitle = "Spotify Trending Music List",
    url = "https://open.spotify.com/playlist/37i9dQZF1DX2L0iB23Enbq",
    badge = "SPOTIFY",
    accentColor = SpotifyBrandGreen
  ),
  QuickSpotifyPreset(
    title = "Chill Hits",
    subtitle = "Spotify Acoustic & Pop Mix",
    url = "https://open.spotify.com/playlist/37i9dQZF1DX4WYpdgoIcn6",
    badge = "SPOTIFY",
    accentColor = SpotifyBrandGreen
  )
)

@Composable
fun UniversalLinkPlatformBadgesRow(
  currentInput: String,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  onOpenBulkTracklistModal: () -> Unit,
  modifier: Modifier = Modifier
) {
  val detectedPlatform = remember(currentInput) {
    UniversalMusicLinkImporter.detectPlatform(currentInput)
  }
  val isKhmer = LocalConfiguration.current.locales[0]?.language == "km"

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // Platform Chips Row
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      PlatformSupportBadgeChip(
        label = "Spotify",
        accentColor = SpotifyBrandGreen,
        isActive = detectedPlatform == MusicImportPlatform.SPOTIFY,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
      PlatformSupportBadgeChip(
        label = "YouTube / YT Music",
        accentColor = YoutubeBrandRed,
        isActive = detectedPlatform == MusicImportPlatform.YOUTUBE,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
      PlatformSupportBadgeChip(
        label = "Apple Music",
        accentColor = AppleMusicBrandPink,
        isActive = detectedPlatform == MusicImportPlatform.APPLE_MUSIC,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
      PlatformSupportBadgeChip(
        label = "Deezer",
        accentColor = DeezerBrandPurple,
        isActive = detectedPlatform == MusicImportPlatform.DEEZER,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
      PlatformSupportBadgeChip(
        label = "SoundCloud",
        accentColor = SoundCloudBrandOrange,
        isActive = detectedPlatform == MusicImportPlatform.SOUNDCLOUD,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
      PlatformSupportBadgeChip(
        label = "TikTok",
        accentColor = TikTokBrandCyan,
        isActive = detectedPlatform == MusicImportPlatform.TIKTOK,
        darkTheme = darkTheme,
        reducedMotion = reducedMotion
      )
    }

    // 1-Tap Action Row: Open Bulk Tracklist / CSV / M3U File Importer
    Surface(
      onClick = onOpenBulkTracklistModal,
      shape = RoundedCornerShape(16.dp),
      color = if (darkTheme) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.80f),
      border = BorderStroke(
        width = 1.dp,
        color = SpotifyBrandGreen.copy(alpha = if (darkTheme) 0.36f else 0.45f)
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("open_bulk_tracklist_importer_button")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(SpotifyBrandGreen.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
            contentDescription = null,
            tint = SpotifyBrandGreen,
            modifier = Modifier.size(19.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isKhmer) {
              "នាំចូលបញ្ជីបទចម្រៀង Spotify / CSV / M3U ឬបញ្ជីអត្ថបទ"
            } else {
              "Import Tracklist Text, Spotify CSV, or .M3U File"
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = if (isKhmer) {
              "បិទភ្ជាប់ឈ្មោះបទចម្រៀងច្រើនបទ ឬជ្រើសរើសឯកសារ .csv / .m3u / .txt"
            } else {
              "Paste multiple song names or pick an Exportify .csv / .m3u playlist file"
            },
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        Icon(
          imageVector = Icons.Rounded.UploadFile,
          contentDescription = null,
          tint = SpotifyBrandGreen,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
private fun PlatformSupportBadgeChip(
  label: String,
  accentColor: Color,
  isActive: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean
) {
  val bg by animateColorAsState(
    targetValue = if (isActive) {
      accentColor.copy(alpha = if (darkTheme) 0.26f else 0.18f)
    } else {
      if (darkTheme) Color.White.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.78f)
    },
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "platform_chip_bg_$label"
  )
  val border by animateColorAsState(
    targetValue = if (isActive) {
      accentColor
    } else {
      accentColor.copy(alpha = if (darkTheme) 0.28f else 0.35f)
    },
    animationSpec = if (reducedMotion) snap() else tween(180),
    label = "platform_chip_border_$label"
  )

  Row(
    modifier = Modifier
      .clip(CircleShape)
      .background(bg)
      .border(width = if (isActive) 1.3.dp else 0.8.dp, color = border, shape = CircleShape)
      .padding(horizontal = 11.dp, vertical = 5.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Box(
      modifier = Modifier
        .size(7.dp)
        .clip(CircleShape)
        .background(accentColor)
    )
    Text(
      text = if (isActive) "$label • Detected" else label,
      style = MaterialTheme.typography.labelSmall.copy(
        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
        fontSize = 11.sp
      ),
      color = if (isActive) accentColor else MaterialTheme.colorScheme.onSurface
    )
  }
}

@Composable
fun CuratedSpotifyPlaylistsQuickRow(
  darkTheme: Boolean,
  onSelectPresetUrl: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val isKhmer = LocalConfiguration.current.locales[0]?.language == "km"

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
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
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = SpotifyBrandGreen,
          modifier = Modifier.size(16.dp)
        )
        Text(
          text = if (isKhmer) {
            "បញ្ជីបទចម្រៀង Spotify រហ័ស (ចុចដើម្បីនាំចូលភ្លាម)"
          } else {
            "1-Tap Spotify Playlist Imports"
          },
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      CuratedSpotifyAndMusicPresets.forEach { preset ->
        Surface(
          onClick = { onSelectPresetUrl(preset.url) },
          shape = RoundedCornerShape(18.dp),
          color = if (darkTheme) Color(0xFF151E32).copy(alpha = 0.85f) else Color.White.copy(alpha = 0.90f),
          border = BorderStroke(1.dp, preset.accentColor.copy(alpha = 0.35f)),
          modifier = Modifier
            .width(195.dp)
            .testTag("spotify_preset_${preset.title.lowercase().replace(" ", "_")}")
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(preset.accentColor.copy(alpha = 0.18f))
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = preset.badge,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 9.sp
                  ),
                  color = preset.accentColor
                )
              }
              Spacer(modifier = Modifier.weight(1f))
              Icon(
                imageVector = Icons.Rounded.NorthEast,
                contentDescription = null,
                tint = preset.accentColor,
                modifier = Modifier.size(14.dp)
              )
            }
            Text(
              text = preset.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = preset.subtitle,
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TracklistAndFileImportModalSheet(
  darkTheme: Boolean,
  onImportTracklistOrUrl: (rawText: String, customTitle: String?) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val isKhmer = LocalConfiguration.current.locales[0]?.language == "km"
  var playlistTitle by rememberSaveable { mutableStateOf("") }
  var rawInputText by rememberSaveable { mutableStateOf("") }

  val filePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.GetContent()
  ) { uri: Uri? ->
    if (uri == null) return@rememberLauncherForActivityResult
    runCatching {
      val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
      if (content.isNotBlank()) {
        rawInputText = content
        if (playlistTitle.isBlank()) {
          val seg = uri.lastPathSegment?.substringAfterLast('/')?.substringBeforeLast('.').orEmpty()
          if (seg.isNotBlank()) {
            playlistTitle = seg.replace('_', ' ')
          }
        }
      } else {
        Toast.makeText(context, "Selected file is empty.", Toast.LENGTH_SHORT).show()
      }
    }.onFailure {
      Toast.makeText(context, "Unable to read the selected file.", Toast.LENGTH_SHORT).show()
    }
  }

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .windowInsetsPadding(WindowInsets.navigationBars),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              Brush.linearGradient(
                colors = listOf(
                  SpotifyBrandGreen.copy(alpha = 0.25f),
                  MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                )
              )
            ),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
            contentDescription = null,
            tint = SpotifyBrandGreen,
            modifier = Modifier.size(24.dp)
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (isKhmer) "នាំចូលបទចម្រៀង និងបញ្ជី Spotify / ឯកសារ" else "Import Spotify List, Tracklist, or File",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = if (isKhmer) {
              "គាំទ្រ Spotify Link, YouTube, TikTok, Apple Music, Deezer, បញ្ជីឈ្មោះបទ ឬឯកសារ .CSV / .M3U"
            } else {
              "Paste a Spotify / TikTok / Apple Music / Deezer link, multi-line song list, or import a .CSV / .M3U file"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close",
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // 1-Tap File Picker (.csv / .m3u / .m3u8 / .txt)
      OutlinedButton(
        onClick = { filePickerLauncher.launch("*/*") },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SpotifyBrandGreen.copy(alpha = 0.5f)),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("pick_playlist_file_button")
      ) {
        Icon(
          imageVector = Icons.Rounded.UploadFile,
          contentDescription = null,
          tint = SpotifyBrandGreen,
          modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = if (isKhmer) {
            "ជ្រើសរើសឯកសារពីឧបករណ៍ (.CSV / .M3U / .TXT)"
          } else {
            "Choose Playlist File (.CSV / .M3U / .M3U8 / .TXT)"
          },
          fontWeight = FontWeight.Bold,
          color = SpotifyBrandGreen
        )
      }

      OutlinedTextField(
        value = playlistTitle,
        onValueChange = { playlistTitle = it },
        label = {
          Text(if (isKhmer) "ឈ្មោះបញ្ជីបទចម្រៀង (ស្រេចចិត្ត)" else "Custom Playlist Name (Optional)")
        },
        placeholder = {
          Text("My Spotify Favorites")
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
      )

      OutlinedTextField(
        value = rawInputText,
        onValueChange = { rawInputText = it },
        label = {
          Text(
            if (isKhmer) {
              "បិទភ្ជាប់តំណ Spotify ឬបញ្ជីបទចម្រៀង (១ បទក្នុង ១ បន្ទាត់)"
            } else {
              "Paste Spotify Link or Multi-Line Tracklist (1 song per line)"
            }
          )
        },
        placeholder = {
          Text(
            "https://open.spotify.com/playlist/...\n— OR —\nThe Weeknd - Blinding Lights\nDaft Punk - Instant Crush\nJoji - Glimpse of Us"
          )
        },
        minLines = 5,
        maxLines = 9,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("bulk_tracklist_input_field")
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = {
            rawInputText =
              "The Weeknd - Starboy\nDaft Punk - Get Lucky\nDua Lipa - Levitating\nPost Malone - Circles\nColdplay - Viva La Vida\nImagine Dragons - Believer"
            if (playlistTitle.isBlank()) {
              playlistTitle = "Spotify Hit Mix"
            }
          },
          shape = CircleShape,
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
        ) {
          Text(
            text = if (isKhmer) "សាកល្បងគំរូ" else "Sample Tracklist",
            fontWeight = FontWeight.SemiBold
          )
        }

        Button(
          onClick = {
            val cleaned = rawInputText.trim()
            if (cleaned.isNotBlank()) {
              onImportTracklistOrUrl(cleaned, playlistTitle.trim().takeIf { it.isNotBlank() })
              onDismiss()
            }
          },
          enabled = rawInputText.isNotBlank(),
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(containerColor = SpotifyBrandGreen),
          modifier = Modifier
            .weight(1.25f)
            .height(48.dp)
            .testTag("submit_bulk_tracklist_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.DownloadDone,
            contentDescription = null,
            tint = Color.Black,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (isKhmer) "នាំចូលឥឡូវនេះ" else "Import Music List",
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black
          )
        }
      }
    }
  }
}
