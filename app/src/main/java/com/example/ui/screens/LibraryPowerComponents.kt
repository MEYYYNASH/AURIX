package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Song
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixReducedMotion
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixLiquidTouch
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
  onOpenArtistPage: ((String) -> Unit)? = null,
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
            .clickable {
              if (onOpenArtistPage != null) {
                onOpenArtistPage(group.name)
              } else {
                selectedArtistKey = group.name
              }
            }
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
  onBatchEditTags: (() -> Unit)? = null,
  onRemoveBatch: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val reducedMotion = LocalAurixReducedMotion.current
  val haptic = LocalHapticFeedback.current
  val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  var revealActionChips by remember { mutableStateOf(visible) }
  LaunchedEffect(visible, reducedMotion) {
    if (visible) {
      revealActionChips = true
    } else if (reducedMotion) {
      revealActionChips = false
    } else {
      revealActionChips = false
    }
  }
  AnimatedVisibility(
    visible = visible,
    enter = if (reducedMotion) {
      fadeIn(tween(120))
    } else {
      slideInVertically(animationSpec = tween(420, easing = ease)) { (it * 0.45f).toInt() } +
        androidx.compose.animation.scaleIn(
          initialScale = 0.96f,
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f),
          animationSpec = tween(420, easing = ease)
        ) +
        fadeIn(tween(360, easing = ease))
    },
    exit = if (reducedMotion) {
      fadeOut(tween(90))
    } else {
      slideOutVertically(animationSpec = tween(320, easing = ease)) { (it * 0.45f).toInt() } +
        androidx.compose.animation.scaleOut(
          targetScale = 0.96f,
          transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f),
          animationSpec = tween(300, easing = ease)
        ) +
        fadeOut(tween(260, easing = ease))
    },
    modifier = modifier
  ) {
    val shape = RoundedCornerShape(28.dp)
    val accentPrimary = MaterialTheme.colorScheme.primary
    val countAccent = if (darkTheme) Color(0xFF7B8CFF) else accentPrimary
    val warmOrange = Color(0xFFFFB27A)
    val opacityScale = liquidGlass.resolvedOpacityScale()
    val customTint = liquidGlass.resolveTintColor(accentPrimary)
    val hasSelection = selectedCount > 0
    val allSelected = selectedCount >= totalCount && totalCount > 0

    val pinkAccent = Color(0xFFFF7EB6)
    val violetAccent = Color(0xFFA47BFF)
    val redAccent = Color(0xFFFF7B8A)

    val subtleAmbientSheen = remember(darkTheme, customTint, opacityScale, hasSelection) {
      if (darkTheme) {
        Brush.linearGradient(
          colors = listOf(
            Color.White.copy(alpha = (0.09f * opacityScale).coerceIn(0.014f, 0.20f)),
            customTint.copy(alpha = (if (hasSelection) 0.10f else 0.03f) * opacityScale.coerceIn(0.4f, 1.4f)),
            Color.White.copy(alpha = (0.035f * opacityScale).coerceIn(0.005f, 0.09f))
          ),
          start = Offset.Zero,
          end = Offset(720f, 360f)
        )
      } else {
        Brush.linearGradient(
          colors = listOf(
            Color.White.copy(alpha = (0.28f * opacityScale).coerceIn(0.04f, 0.50f)),
            customTint.copy(alpha = (if (hasSelection) 0.08f else 0.025f) * opacityScale.coerceIn(0.4f, 1.4f)),
            Color.White.copy(alpha = (0.16f * opacityScale).coerceIn(0.02f, 0.36f))
          ),
          start = Offset.Zero,
          end = Offset(720f, 360f)
        )
      }
    }

    val countBadgeColor by animateColorAsState(
      targetValue = when {
        hasSelection -> countAccent
        darkTheme -> Color.White.copy(alpha = 0.88f)
        else -> MaterialTheme.colorScheme.onSurface
      },
      animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else tween(320, easing = ease),
      label = "multiselect_count_color"
    )
    val blockUnderlyingClicksInteraction = remember { MutableInteractionSource() }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .shadow(
          elevation = if (darkTheme) 20.dp else 12.dp,
          shape = shape,
          ambientColor = Color.Black.copy(alpha = if (darkTheme) 0.42f else 0.12f),
          spotColor = Color.Black.copy(alpha = if (darkTheme) 0.52f else 0.18f)
        )
        .aurixCrystalGlass(
          shape = shape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          tintColor = accentPrimary,
          borderWidth = 1.dp,
          isFocused = hasSelection,
          cornerRadiusHint = 28.dp,
          isOverlay = true
        )
        .background(subtleAmbientSheen)
        .drawBehind {
          if (size.width <= 2f || size.height <= 2f) return@drawBehind
          val cr = CornerRadius(28.dp.toPx(), 28.dp.toPx())
          drawRoundRect(
            brush = Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(alpha = if (darkTheme) 0.18f else 0.44f),
                Color.Transparent
              ),
              startY = 0f,
              endY = size.height * 0.24f
            ),
            cornerRadius = cr
          )
        }
        .clickable(
          interactionSource = blockUnderlyingClicksInteraction,
          indication = null,
          onClick = {}
        )
        .padding(horizontal = 14.dp, vertical = 12.dp)
        .testTag("library_multiselect_bar"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .aurixCrystalGlass(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = if (hasSelection) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
              tintColor = countAccent,
              borderWidth = 0.85.dp,
              enableBackdropBlur = false,
              cornerRadiusHint = 16.dp,
              enableShimmer = false
            )
            .padding(horizontal = 12.dp, vertical = 7.dp)
        ) {
          Box(
            modifier = Modifier
              .size(7.dp)
              .clip(CircleShape)
              .background(
                if (hasSelection) countAccent
                else if (darkTheme) Color.White.copy(alpha = 0.42f)
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
              )
          )
          Text(
            text = stringResource(id = R.string.library_multiselect_count, selectedCount),
            style = MaterialTheme.typography.titleSmall.copy(
              fontWeight = FontWeight.Bold,
              fontFeatureSettings = "tnum"
            ),
            color = countBadgeColor
          )
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .defaultMinSize(minWidth = 88.dp, minHeight = 36.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = AurixCrystalTone.TINTED,
                tintColor = warmOrange,
                enableBackdropBlur = false,
                isFocused = allSelected,
                pressedScale = 0.95f,
                cornerRadiusHint = 18.dp,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSelectAllToggle()
                }
              )
              .padding(horizontal = 14.dp, vertical = 7.dp)
              .testTag("multiselect_select_all")
          ) {
            Text(
              text = if (allSelected) {
                stringResource(id = R.string.library_multiselect_clear_all)
              } else {
                stringResource(id = R.string.library_multiselect_select_all)
              },
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (darkTheme) {
                if (allSelected) Color.White else warmOrange
              } else {
                Color(0xFFC2410C)
              },
              maxLines = 1,
              softWrap = false
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(36.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = AurixCrystalTone.NEUTRAL,
                tintColor = accentPrimary,
                enableBackdropBlur = false,
                pressedScale = 0.95f,
                cornerRadiusHint = 18.dp,
                role = Role.Button,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onCancel()
                }
              )
              .testTag("multiselect_cancel")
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

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        MultiSelectChipAction(
          icon = Icons.Rounded.QueuePlayNext,
          label = stringResource(id = R.string.library_batch_queue),
          enabled = hasSelection,
          revealed = revealActionChips,
          staggerDelayMs = 40,
          tint = Color(0xFF7B8CFF),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_play_next"),
          onClick = onPlayNextBatch
        )
        MultiSelectChipAction(
          icon = Icons.Rounded.Favorite,
          label = stringResource(id = R.string.library_batch_like),
          enabled = hasSelection,
          revealed = revealActionChips,
          staggerDelayMs = 80,
          tint = if (darkTheme) pinkAccent else Color(0xFFDB2777),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_favorite"),
          onClick = onFavoriteBatch
        )
        MultiSelectChipAction(
          icon = Icons.Rounded.LibraryAdd,
          label = stringResource(id = R.string.library_batch_album),
          enabled = hasSelection,
          revealed = revealActionChips,
          staggerDelayMs = 120,
          tint = if (darkTheme) violetAccent else Color(0xFF7C3AED),
          darkTheme = darkTheme,
          modifier = Modifier.weight(1f).testTag("multiselect_add_album"),
          onClick = onAddToAlbumBatch
        )
        if (onBatchEditTags != null) {
          MultiSelectChipAction(
            icon = Icons.Rounded.EditNote,
            label = stringResource(id = R.string.library_batch_tags),
            enabled = hasSelection,
            revealed = revealActionChips,
            staggerDelayMs = 140,
            tint = Color(0xFF14B8A6),
            darkTheme = darkTheme,
            modifier = Modifier.weight(1f).testTag("multiselect_batch_tags"),
            onClick = onBatchEditTags
          )
        }
        MultiSelectChipAction(
          icon = Icons.Rounded.DeleteOutline,
          label = stringResource(id = R.string.library_batch_remove),
          enabled = hasSelection,
          revealed = revealActionChips,
          staggerDelayMs = 160,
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
  revealed: Boolean,
  staggerDelayMs: Int,
  tint: Color = MaterialTheme.colorScheme.onSurface,
  darkTheme: Boolean = true,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val reducedMotion = LocalAurixReducedMotion.current
  val interactionSource = remember { MutableInteractionSource() }
  val haptic = LocalHapticFeedback.current
  val ease = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  val pillShape = RoundedCornerShape(22.dp)
  val revealProgress = remember { androidx.compose.animation.core.Animatable(if (reducedMotion || !revealed) 1f else 0f) }
  LaunchedEffect(revealed, reducedMotion) {
    if (!revealed) {
      revealProgress.snapTo(0f)
    } else if (reducedMotion) {
      revealProgress.snapTo(1f)
    } else {
      revealProgress.snapTo(0f)
      kotlinx.coroutines.delay(staggerDelayMs.toLong())
      revealProgress.animateTo(1f, tween(durationMillis = 360, easing = ease))
    }
  }
  val revealVal = revealProgress.value.coerceIn(0f, 1f)
  val pillAlpha = (if (enabled) 1f else 0.42f) * revealVal
  val contentTint by animateColorAsState(
    targetValue = if (enabled) {
      if (darkTheme) lerp(tint, Color.White, 0.24f) else tint
    } else {
      MaterialTheme.colorScheme.onSurface.copy(alpha = 0.68f)
    },
    animationSpec = if (reducedMotion) androidx.compose.animation.core.snap() else tween(320, easing = ease),
    label = "multiselect_action_tint"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .minimumInteractiveComponentSize()
      .defaultMinSize(minHeight = 56.dp)
      .graphicsLayer {
        alpha = pillAlpha
        if (!reducedMotion) {
          translationY = (1f - revealVal) * 28f
        }
      }
      .aurixLiquidTouch(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.95f,
        hoveredScale = 1.02f,
        glowShape = pillShape,
        touchGlowAlpha = 0.18f
      )
      .aurixCrystalGlass(
        shape = pillShape,
        darkTheme = darkTheme,
        tone = if (enabled) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
        tintColor = tint,
        borderWidth = 0.9.dp,
        enableBackdropBlur = false,
        isFocused = enabled,
        cornerRadiusHint = 22.dp,
        enableShimmer = enabled
      )
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.foundation.LocalIndication.current,
        enabled = enabled,
        role = Role.Button,
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
      )
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = contentTint,
        modifier = Modifier.size(18.dp)
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold),
        color = contentTint,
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
