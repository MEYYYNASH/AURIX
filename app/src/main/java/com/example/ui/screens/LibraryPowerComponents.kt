package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Song
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.aurixCrystalGlass
import kotlinx.coroutines.launch

data class LibraryArtistGroup(
  val name: String,
  val tracks: List<Song>,
  val coverSong: Song
)

data class LibraryFolderGroup(
  val folderKey: String,
  val displayName: String,
  val pathSubtitle: String,
  val tracks: List<Song>,
  val isLocalStorage: Boolean
)

fun buildLibraryArtistGroups(songs: List<Song>): List<LibraryArtistGroup> {
  return songs
    .groupBy { it.artist.trim().ifBlank { "Unknown Artist" }.lowercase() }
    .values
    .map { group ->
      val canonicalName = group.first().artist.trim().ifBlank { "Unknown Artist" }
      LibraryArtistGroup(
        name = canonicalName,
        tracks = group,
        coverSong = group.firstOrNull { it.artworkUrl.isNotBlank() } ?: group.first()
      )
    }
    .sortedByDescending { it.tracks.size }
}

fun buildLibraryFolderGroups(songs: List<Song>): List<LibraryFolderGroup> {
  return songs
    .groupBy { extractFolderInfo(it).first }
    .map { (folderKey, group) ->
      val info = extractFolderInfo(group.first())
      LibraryFolderGroup(
        folderKey = folderKey,
        displayName = info.second,
        pathSubtitle = info.third,
        tracks = group,
        isLocalStorage = group.any { !it.source.equals("YouTube", ignoreCase = true) }
      )
    }
    .sortedByDescending { it.tracks.size }
}

private fun extractFolderInfo(song: Song): Triple<String, String, String> {
  val raw = song.streamUrl.trim()
  if (raw.isEmpty() || raw.startsWith("http://", true) || raw.startsWith("https://", true)) {
    return if (song.source.equals("Downloaded", ignoreCase = true)) {
      Triple("aurix_downloads", "AURIX Downloads", "Offline Saved Audio")
    } else {
      Triple("youtube_stream", "Streamed Tracks", "Online / Cached Library")
    }
  }
  val decoded = runCatching { Uri.decode(raw) }.getOrDefault(raw)
  val cleanedPath = when {
    decoded.startsWith("file://") -> decoded.removePrefix("file://")
    decoded.contains("primary:") -> "/storage/emulated/0/" + decoded.substringAfter("primary:")
    decoded.contains("/storage/") -> "/" + decoded.substringAfter("/")
    else -> decoded
  }
  val lastSlash = cleanedPath.lastIndexOf('/')
  if (lastSlash > 0) {
    val parentDir = cleanedPath.substring(0, lastSlash)
    val folderName = parentDir.substringAfterLast('/').ifBlank { "Device Storage" }
    val friendlySub = parentDir
      .removePrefix("/storage/emulated/0/")
      .ifBlank { "Internal Storage" }
    return Triple(parentDir.lowercase(), folderName, friendlySub)
  }
  return if (song.source.equals("Local", ignoreCase = true)) {
    Triple("device_music", "Device Music", "Local Audio Files")
  } else {
    Triple("aurix_downloads", "AURIX Downloads", "Offline Saved Audio")
  }
}

@Composable
fun LibraryArtistsBrowser(
  songs: List<Song>,
  currentSongId: String?,
  isPlaying: Boolean,
  darkTheme: Boolean,
  onPlaySong: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit,
  onMoreClick: (Song) -> Unit,
  modifier: Modifier = Modifier
) {
  val groups = remember(songs) { buildLibraryArtistGroups(songs) }
  var selectedArtistKey by remember { mutableStateOf<String?>(null) }
  val selectedGroup = remember(groups, selectedArtistKey) {
    groups.firstOrNull { it.name.equals(selectedArtistKey, ignoreCase = true) }
  }

  if (selectedGroup != null) {
    Column(modifier = modifier.fillMaxSize()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        IconButton(
          onClick = { selectedArtistKey = null },
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .testTag("artist_detail_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(id = R.string.cd_navigate_back),
            tint = MaterialTheme.colorScheme.onSurface
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = selectedGroup.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = stringResource(id = R.string.library_group_track_count, selectedGroup.tracks.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        FilledTonalButton(
          onClick = {
            selectedGroup.tracks.firstOrNull()?.let { first ->
              onPlaySong(first, selectedGroup.tracks)
            }
          },
          shape = CircleShape,
          modifier = Modifier.testTag("artist_detail_play_all")
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(id = R.string.play_all_label), fontWeight = FontWeight.SemiBold)
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        items(selectedGroup.tracks, key = { "artist_song_${it.id}" }) { song ->
          CompactGroupSongRow(
            song = song,
            isActive = song.id == currentSongId,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            onClick = { onPlaySong(song, selectedGroup.tracks) },
            onFavoriteClick = { onFavoriteClick(song) },
            onMoreClick = { onMoreClick(song) }
          )
        }
      }
    }
  } else if (groups.isEmpty()) {
    EmptyLibraryGroupCard(
      icon = Icons.Rounded.Person,
      title = stringResource(id = R.string.library_artists_empty_title),
      subtitle = stringResource(id = R.string.library_artists_empty_sub),
      darkTheme = darkTheme,
      modifier = modifier
    )
  } else {
    LazyColumn(
      modifier = modifier
        .fillMaxSize()
        .testTag("library_artists_list"),
      contentPadding = PaddingValues(bottom = 160.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(groups, key = { "artist_${it.name.lowercase()}" }) { group ->
        GlassCard(
          darkTheme = darkTheme,
          cornerRadius = 20.dp,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { selectedArtistKey = group.name }
            .testTag("artist_group_${group.name}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            SongArtwork(
              song = group.coverSong,
              modifier = Modifier
                .size(50.dp)
                .clip(CircleShape),
              cornerRadius = 25.dp,
              iconSize = 22.dp
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = group.name,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = stringResource(id = R.string.library_group_track_count, group.tracks.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            IconButton(
              onClick = {
                group.tracks.firstOrNull()?.let { first -> onPlaySong(first, group.tracks) }
              },
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayCircle,
                contentDescription = stringResource(id = R.string.play_all_label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
fun LibraryFoldersBrowser(
  songs: List<Song>,
  currentSongId: String?,
  isPlaying: Boolean,
  darkTheme: Boolean,
  onPlaySong: (Song, List<Song>) -> Unit,
  onFavoriteClick: (Song) -> Unit,
  onMoreClick: (Song) -> Unit,
  modifier: Modifier = Modifier
) {
  val folders = remember(songs) { buildLibraryFolderGroups(songs) }
  var selectedFolderKey by remember { mutableStateOf<String?>(null) }
  val selectedFolder = remember(folders, selectedFolderKey) {
    folders.firstOrNull { it.folderKey == selectedFolderKey }
  }

  if (selectedFolder != null) {
    Column(modifier = modifier.fillMaxSize()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        IconButton(
          onClick = { selectedFolderKey = null },
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            .testTag("folder_detail_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(id = R.string.cd_navigate_back),
            tint = MaterialTheme.colorScheme.onSurface
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = selectedFolder.displayName,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = "${selectedFolder.pathSubtitle} • ${stringResource(id = R.string.library_group_track_count, selectedFolder.tracks.size)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        FilledTonalButton(
          onClick = {
            selectedFolder.tracks.firstOrNull()?.let { first ->
              onPlaySong(first, selectedFolder.tracks)
            }
          },
          shape = CircleShape,
          modifier = Modifier.testTag("folder_detail_play_all")
        ) {
          Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(modifier = Modifier.width(4.dp))
          Text(stringResource(id = R.string.play_all_label), fontWeight = FontWeight.SemiBold)
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 160.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        items(selectedFolder.tracks, key = { "folder_song_${it.id}" }) { song ->
          CompactGroupSongRow(
            song = song,
            isActive = song.id == currentSongId,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            onClick = { onPlaySong(song, selectedFolder.tracks) },
            onFavoriteClick = { onFavoriteClick(song) },
            onMoreClick = { onMoreClick(song) }
          )
        }
      }
    }
  } else if (folders.isEmpty()) {
    EmptyLibraryGroupCard(
      icon = Icons.Rounded.FolderOpen,
      title = stringResource(id = R.string.library_folders_empty_title),
      subtitle = stringResource(id = R.string.library_folders_empty_sub),
      darkTheme = darkTheme,
      modifier = modifier
    )
  } else {
    LazyColumn(
      modifier = modifier
        .fillMaxSize()
        .testTag("library_folders_list"),
      contentPadding = PaddingValues(bottom = 160.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      items(folders, key = { "folder_${it.folderKey}" }) { folder ->
        GlassCard(
          darkTheme = darkTheme,
          cornerRadius = 20.dp,
          modifier = Modifier
            .fillMaxWidth()
            .clickable { selectedFolderKey = folder.folderKey }
            .testTag("folder_group_${folder.displayName}")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                  Brush.linearGradient(
                    if (folder.isLocalStorage) {
                      listOf(Color(0xFF8B5CF6), Color(0xFF22D3EE))
                    } else {
                      listOf(Color(0xFF3B82F6), Color(0xFF6366F1))
                    }
                  )
                ),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (folder.isLocalStorage) Icons.Rounded.Folder else Icons.Rounded.CloudQueue,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(23.dp)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = folder.displayName,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = "${folder.pathSubtitle} • ${stringResource(id = R.string.library_group_track_count, folder.tracks.size)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            IconButton(
              onClick = {
                folder.tracks.firstOrNull()?.let { first -> onPlaySong(first, folder.tracks) }
              },
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayCircle,
                contentDescription = stringResource(id = R.string.play_all_label),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CompactGroupSongRow(
  song: Song,
  isActive: Boolean,
  isPlaying: Boolean,
  darkTheme: Boolean,
  onClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onMoreClick: () -> Unit
) {
  val accent = MaterialTheme.colorScheme.primary
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(16.dp),
    color = when {
      isActive -> accent.copy(alpha = if (darkTheme) 0.18f else 0.11f)
      darkTheme -> Color.White.copy(alpha = 0.05f)
      else -> Color.Black.copy(alpha = 0.035f)
    },
    border = BorderStroke(
      1.dp,
      if (isActive) accent.copy(alpha = 0.45f)
      else if (darkTheme) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    ),
    modifier = Modifier.fillMaxWidth()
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
        modifier = Modifier.size(44.dp),
        cornerRadius = 11.dp,
        iconSize = 18.dp
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = song.title,
          style = MaterialTheme.typography.bodyMedium.copy(
            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold
          ),
          color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = if (isActive && isPlaying) "${song.artist} • Playing" else song.artist,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      IconButton(
        onClick = onFavoriteClick
      ) {
        Icon(
          imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = stringResource(id = R.string.cd_favorite_song),
          tint = if (song.isFavorite) Color(0xFFFB7185) else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp)
        )
      }
      IconButton(
        onClick = onMoreClick
      ) {
        Icon(
          imageVector = Icons.Rounded.MoreVert,
          contentDescription = stringResource(id = R.string.cd_more_options),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(19.dp)
        )
      }
    }
  }
}

@Composable
private fun EmptyLibraryGroupCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  title: String,
  subtitle: String,
  darkTheme: Boolean,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .padding(bottom = 110.dp),
    contentAlignment = Alignment.Center
  ) {
    GlassCard(
      darkTheme = darkTheme,
      cornerRadius = 24.dp,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(32.dp)
        )
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

/**
 * Floating Liquid Glass batch action bar for Library Multi-Select mode.
 */
@Composable
fun LibraryMultiSelectActionBar(
  visible: Boolean,
  selectedCount: Int,
  totalCount: Int,
  darkTheme: Boolean,
  onSelectAllToggle: () -> Unit,
  onPlayNextBatch: () -> Unit,
  onFavoriteBatch: () -> Unit,
  onAddToAlbumBatch: () -> Unit,
  onRemoveBatch: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically(animationSpec = tween(380, easing = ease)) { it / 2 } + fadeIn(tween(320, easing = ease)),
    exit = slideOutVertically(animationSpec = tween(320, easing = ease)) { it / 2 } + fadeOut(tween(260, easing = ease)),
    modifier = modifier
  ) {
    val shape = RoundedCornerShape(28.dp)
    val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
    val glassGradient = if (darkTheme) {
      val baseAlpha = androidx.compose.ui.util.lerp(0.42f, 0.90f, glassFraction)
      Brush.linearGradient(
        colors = listOf(
          Color(0xFF281D46).copy(alpha = baseAlpha),
          Color(0xFF150E2A).copy(alpha = baseAlpha),
          Color(0xFF1F163B).copy(alpha = baseAlpha)
        )
      )
    } else {
      val baseAlpha = androidx.compose.ui.util.lerp(0.58f, 0.96f, glassFraction)
      Brush.linearGradient(
        colors = listOf(
          Color.White.copy(alpha = baseAlpha),
          Color(0xFFF3F5FF).copy(alpha = (baseAlpha - 0.04f).coerceAtLeast(0.48f))
        )
      )
    }
    val highlightBorder = if (darkTheme) {
      Brush.linearGradient(
        colors = listOf(
          Color.White.copy(alpha = 0.36f),
          Color.White.copy(alpha = 0.08f),
          Color.White.copy(alpha = 0.18f)
        )
      )
    } else {
      Brush.linearGradient(
        colors = listOf(
          Color.White,
          Color.Black.copy(alpha = 0.10f)
        )
      )
    }

    val periwinkle = Color(0xFF7B8CFF)
    val orangeAccent = Color(0xFFFFB27A)
    val pinkAccent = Color(0xFFFF7EB6)
    val violetAccent = Color(0xFFA47BFF)
    val redAccent = Color(0xFFFF7B8A)

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .aurixCrystalGlass(
          shape = shape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          cornerRadiusHint = 28.dp
        )
        .background(glassGradient)
        .border(1.dp, highlightBorder, shape)
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("library_multiselect_bar"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = stringResource(id = R.string.library_multiselect_count, selectedCount),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = if (darkTheme) periwinkle else MaterialTheme.colorScheme.primary
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          val allSelected = selectedCount >= totalCount && totalCount > 0
          Surface(
            onClick = onSelectAllToggle,
            shape = CircleShape,
            color = orangeAccent.copy(alpha = if (darkTheme) 0.22f else 0.24f),
            border = BorderStroke(1.dp, orangeAccent.copy(alpha = 0.38f)),
            modifier = Modifier
              .defaultMinSize(minWidth = 84.dp, minHeight = 36.dp)
              .testTag("multiselect_select_all")
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
              Text(
                text = if (allSelected) {
                  stringResource(id = R.string.library_multiselect_clear_all)
                } else {
                  stringResource(id = R.string.library_multiselect_select_all)
                },
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = if (darkTheme) orangeAccent else Color(0xFFC2410C),
                maxLines = 1,
                softWrap = false
              )
            }
          }
          IconButton(
            onClick = onCancel,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("multiselect_cancel")
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(
                  if (darkTheme) Color.White.copy(alpha = 0.12f)
                  else Color.Black.copy(alpha = 0.06f)
                )
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.cd_close_sheet),
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        MultiSelectChipAction(
          icon = Icons.Rounded.QueuePlayNext,
          label = stringResource(id = R.string.library_batch_queue),
          enabled = selectedCount > 0,
          tint = if (darkTheme) periwinkle else Color(0xFF4F46E5),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_play_next"),
          onClick = onPlayNextBatch
        )
        MultiSelectChipAction(
          icon = Icons.Rounded.Favorite,
          label = stringResource(id = R.string.library_batch_like),
          enabled = selectedCount > 0,
          tint = if (darkTheme) pinkAccent else Color(0xFFDB2777),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_favorite"),
          onClick = onFavoriteBatch
        )
        MultiSelectChipAction(
          icon = Icons.Rounded.LibraryAdd,
          label = stringResource(id = R.string.library_batch_album),
          enabled = selectedCount > 0,
          tint = if (darkTheme) violetAccent else Color(0xFF7C3AED),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_add_album"),
          onClick = onAddToAlbumBatch
        )
        MultiSelectChipAction(
          icon = Icons.Rounded.DeleteOutline,
          label = stringResource(id = R.string.library_batch_remove),
          enabled = selectedCount > 0,
          tint = if (darkTheme) redAccent else Color(0xFFDC2626),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_remove"),
          onClick = onRemoveBatch
        )
      }
    }
  }
}

@Composable
private fun MultiSelectChipAction(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  enabled: Boolean,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  darkTheme: Boolean = true,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val bgAlpha = if (enabled) (if (darkTheme) 0.16f else 0.12f) else 0.04f
  Surface(
    onClick = onClick,
    enabled = enabled,
    shape = RoundedCornerShape(20.dp),
    color = tint.copy(alpha = bgAlpha),
    modifier = modifier.defaultMinSize(minHeight = 52.dp)
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = tint.copy(alpha = if (enabled) 1f else 0.36f),
        modifier = Modifier.size(19.dp)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
        color = tint.copy(alpha = if (enabled) 0.96f else 0.36f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * Slim vertical A-Z fast-scroller rail for long song lists with haptic feedback
 * and a floating Liquid Glass letter indicator bubble.
 */
@Composable
fun LibraryAlphabetFastScroller(
  songs: List<Song>,
  listState: LazyListState,
  darkTheme: Boolean,
  modifier: Modifier = Modifier
) {
  val haptics = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val indexMap = remember(songs) {
    val map = LinkedHashMap<String, Int>()
    songs.forEachIndexed { idx, song ->
      val firstChar = song.title.trim().firstOrNull()?.uppercaseChar()
      val key = when {
        firstChar == null -> "#"
        firstChar in 'A'..'Z' -> firstChar.toString()
        else -> "#"
      }
      if (!map.containsKey(key)) {
        map[key] = idx
      }
    }
    map
  }
  val letters = remember(indexMap) { indexMap.keys.toList() }
  if (letters.size < 4 || songs.size < 12) return

  var railHeightPx by remember { mutableIntStateOf(1) }
  var activeLetter by remember { mutableStateOf<String?>(null) }

  Box(
    modifier = modifier,
    contentAlignment = Alignment.CenterEnd
  ) {
    // Floating preview bubble when dragging
    AnimatedVisibility(
      visible = activeLetter != null,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.padding(end = 34.dp)
    ) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .size(46.dp)
          .aurixCrystalGlass(
            shape = CircleShape,
            darkTheme = darkTheme,
            tone = AurixCrystalTone.TINTED,
            cornerRadiusHint = 23.dp
          )
      ) {
        Text(
          text = activeLetter.orEmpty(),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
          color = if (darkTheme) Color.White else MaterialTheme.colorScheme.onSurface
        )
      }
    }

    Column(
      modifier = Modifier
        .width(24.dp)
        .aurixCrystalGlass(
          shape = CircleShape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          cornerRadiusHint = 12.dp,
          enableShimmer = false
        )
        .padding(vertical = 6.dp)
        .onSizeChanged { railHeightPx = it.height.coerceAtLeast(1) }
        .pointerInput(letters) {
          detectVerticalDragGestures(
            onDragStart = { offset ->
              val idx = ((offset.y / railHeightPx.toFloat()) * letters.size)
                .toInt()
                .coerceIn(0, letters.lastIndex)
              val letter = letters[idx]
              activeLetter = letter
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              indexMap[letter]?.let { targetIdx ->
                scope.launch { listState.scrollToItem(targetIdx) }
              }
            },
            onVerticalDrag = { change, _ ->
              change.consume()
              val idx = ((change.position.y / railHeightPx.toFloat()) * letters.size)
                .toInt()
                .coerceIn(0, letters.lastIndex)
              val letter = letters[idx]
              if (letter != activeLetter) {
                activeLetter = letter
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                indexMap[letter]?.let { targetIdx ->
                  scope.launch { listState.scrollToItem(targetIdx) }
                }
              }
            },
            onDragEnd = { activeLetter = null },
            onDragCancel = { activeLetter = null }
          )
        }
        .testTag("library_alphabet_scroller"),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
      letters.forEach { letter ->
        val isHighlighted = activeLetter == letter
        Text(
          text = letter,
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 9.5.sp,
            fontWeight = if (isHighlighted) FontWeight.ExtraBold else FontWeight.SemiBold,
            lineHeight = 12.sp
          ),
          color = if (isHighlighted) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
          },
          modifier = Modifier.clickable {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            indexMap[letter]?.let { targetIdx ->
              scope.launch { listState.animateScrollToItem(targetIdx) }
            }
          }
        )
      }
    }
  }
}
