package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ArtistDiscographyRelease
import com.example.data.ArtistPageUiState
import com.example.model.Song
import com.example.ui.image.rememberCrispArtworkRequest

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailScreen(
  state: ArtistPageUiState,
  currentSongId: String?,
  isPlaying: Boolean,
  previewingSongId: String?,
  darkTheme: Boolean,
  favoriteIds: Set<String>,
  onBack: () -> Unit,
  onPlaySong: (Song, List<Song>) -> Unit,
  onTogglePreview: (Song) -> Unit,
  onFavoriteClick: (Song) -> Unit,
  onDownloadClick: (Song) -> Unit,
  onOpenRelease: (ArtistDiscographyRelease) -> Unit,
  onDismissReleaseSheet: () -> Unit,
  onOpenSimilarArtist: (String) -> Unit
) {
  BackHandler(onBack = onBack)

  val accent = MaterialTheme.colorScheme.primary
  val bgColor = MaterialTheme.colorScheme.background
  val playableQueue = state.topTracks.ifEmpty { state.localTracks }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgColor)
      .testTag("artist_detail_screen")
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(bottom = 176.dp)
    ) {
      // Hero Artist Banner
      item(key = "artist_hero") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(312.dp)
        ) {
          if (state.avatarUrl.isNotBlank()) {
            val bgReq = rememberCrispArtworkRequest(model = state.avatarUrl)
            AsyncImage(
              model = bgReq,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .fillMaxSize()
                .blur(26.dp)
            )
          }
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.verticalGradient(
                  colors = listOf(
                    bgColor.copy(alpha = if (darkTheme) 0.48f else 0.35f),
                    bgColor.copy(alpha = if (darkTheme) 0.78f else 0.72f),
                    bgColor
                  )
                )
              )
          )

          Column(
            modifier = Modifier
              .fillMaxSize()
              .statusBarsPadding()
              .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              IconButton(
                onClick = onBack,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                  .testTag("artist_page_back_button")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = stringResource(id = R.string.cd_navigate_back),
                  tint = MaterialTheme.colorScheme.onSurface
                )
              }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Circular Artist Portrait
            Surface(
              shape = CircleShape,
              color = accent.copy(alpha = 0.16f),
              border = BorderStroke(2.dp, accent.copy(alpha = 0.55f)),
              shadowElevation = 10.dp,
              modifier = Modifier.size(104.dp)
            ) {
              if (state.avatarUrl.isNotBlank()) {
                val avatarReq = rememberCrispArtworkRequest(model = state.avatarUrl)
                AsyncImage(
                  model = avatarReq,
                  contentDescription = state.artistName,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
                )
              } else {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = state.artistName,
                    tint = accent,
                    modifier = Modifier.size(44.dp)
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = state.artistName.ifBlank { stringResource(id = R.string.artist_page_title) },
              style = MaterialTheme.typography.headlineSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.3).sp
              ),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              textAlign = TextAlign.Center,
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
            )

            val releaseCount = state.albums.size + state.singles.size
            Text(
              text = stringResource(
                id = R.string.artist_page_stats,
                state.localTracks.size,
                releaseCount,
                state.totalPlayCount
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Play All & Shuffle CTAs (>=48dp height)
            Row(
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Button(
                onClick = {
                  playableQueue.firstOrNull()?.let { first ->
                    onPlaySong(first, playableQueue)
                  }
                },
                enabled = playableQueue.isNotEmpty(),
                shape = CircleShape,
                contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("artist_play_all_button")
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(id = R.string.play_all_label),
                  fontWeight = FontWeight.Bold
                )
              }

              OutlinedButton(
                onClick = {
                  val shuffled = playableQueue.shuffled()
                  shuffled.firstOrNull()?.let { first ->
                    onPlaySong(first, shuffled)
                  }
                },
                enabled = playableQueue.isNotEmpty(),
                shape = CircleShape,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("artist_shuffle_button")
              ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = stringResource(id = R.string.album_shuffle_button),
                  fontWeight = FontWeight.SemiBold
                )
              }
            }
          }
        }
      }

      // Top Tracks Section
      item(key = "artist_top_tracks_header") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = stringResource(id = R.string.artist_top_tracks),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          if (state.isLoadingOnline) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = accent
            )
          }
        }
      }

      if (state.topTracks.isEmpty() && !state.isLoadingOnline) {
        item(key = "artist_no_tracks") {
          Text(
            text = stringResource(id = R.string.artist_no_tracks),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
          )
        }
      } else {
        itemsIndexed(state.topTracks.take(10), key = { idx, s -> "artist_top_${idx}_${s.id}" }) { idx, song ->
          ArtistTrackRow(
            rank = idx + 1,
            song = song,
            isActive = song.id == currentSongId,
            isPlaying = isPlaying,
            isPreviewing = previewingSongId == song.id,
            isFavorite = song.id in favoriteIds || song.isFavorite,
            darkTheme = darkTheme,
            onClick = { onPlaySong(song, state.topTracks) },
            onTogglePreview = { onTogglePreview(song) },
            onFavoriteClick = { onFavoriteClick(song) },
            onDownloadClick = { onDownloadClick(song) }
          )
        }
      }

      // Discography: Albums
      if (state.albums.isNotEmpty()) {
        item(key = "artist_albums_header") {
          Text(
            text = stringResource(id = R.string.artist_discography_albums),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
          )
        }
        item(key = "artist_albums_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("artist_discography_albums_row")
          ) {
            items(state.albums, key = { it.id }) { release ->
              ArtistReleaseCard(
                release = release,
                darkTheme = darkTheme,
                onClick = { onOpenRelease(release) }
              )
            }
          }
        }
      }

      // Discography: Singles & EPs
      if (state.singles.isNotEmpty()) {
        item(key = "artist_singles_header") {
          Text(
            text = stringResource(id = R.string.artist_discography_singles),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 10.dp)
          )
        }
        item(key = "artist_singles_row") {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("artist_discography_singles_row")
          ) {
            items(state.singles, key = { it.id }) { release ->
              ArtistReleaseCard(
                release = release,
                darkTheme = darkTheme,
                onClick = { onOpenRelease(release) }
              )
            }
          }
        }
      }

      // In Your Library
      if (state.localTracks.isNotEmpty()) {
        item(key = "artist_library_header") {
          Text(
            text = stringResource(id = R.string.artist_in_your_library, state.localTracks.size),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 8.dp)
          )
        }
        itemsIndexed(state.localTracks.take(15), key = { idx, s -> "artist_lib_${idx}_${s.id}" }) { idx, song ->
          ArtistTrackRow(
            rank = idx + 1,
            song = song,
            isActive = song.id == currentSongId,
            isPlaying = isPlaying,
            isPreviewing = previewingSongId == song.id,
            isFavorite = song.id in favoriteIds || song.isFavorite,
            darkTheme = darkTheme,
            onClick = { onPlaySong(song, state.localTracks) },
            onTogglePreview = { onTogglePreview(song) },
            onFavoriteClick = { onFavoriteClick(song) },
            onDownloadClick = { onDownloadClick(song) }
          )
        }
      }

      // Similar Artists
      if (state.similarArtists.isNotEmpty()) {
        item(key = "artist_similar_section") {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 18.dp)
          ) {
            Text(
              text = stringResource(id = R.string.artist_similar_artists),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              state.similarArtists.forEach { similar ->
                Surface(
                  onClick = { onOpenSimilarArtist(similar) },
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (darkTheme) 0.5f else 0.7f),
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                  modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("similar_artist_chip_$similar")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Person,
                      contentDescription = null,
                      tint = accent,
                      modifier = Modifier.size(16.dp)
                    )
                    Text(
                      text = similar,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // Online Discography Release Tracklist Bottom Sheet
    val activeRelease = state.selectedRelease
    if (activeRelease != null) {
      ModalBottomSheet(
        onDismissRequest = onDismissReleaseSheet,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
            .padding(bottom = 24.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            if (activeRelease.artworkUrl.isNotBlank()) {
              val coverReq = rememberCrispArtworkRequest(model = activeRelease.artworkUrl)
              AsyncImage(
                model = coverReq,
                contentDescription = activeRelease.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(64.dp)
                  .clip(RoundedCornerShape(14.dp))
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = activeRelease.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
              val meta = buildString {
                if (activeRelease.year > 0) append("${activeRelease.year} · ")
                append(stringResource(id = R.string.library_group_track_count, activeRelease.trackCount))
              }
              Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            if (state.selectedReleaseTracks.isNotEmpty()) {
              FilledTonalButton(
                onClick = {
                  onPlaySong(state.selectedReleaseTracks.first(), state.selectedReleaseTracks)
                  onDismissReleaseSheet()
                },
                shape = CircleShape,
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("artist_release_play_all")
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(id = R.string.play_all_label))
              }
            }
          }

          Spacer(modifier = Modifier.height(14.dp))

          if (state.isLoadingReleaseTracks) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
              contentAlignment = Alignment.Center
            ) {
              CircularProgressIndicator(color = accent)
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 360.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              itemsIndexed(state.selectedReleaseTracks, key = { idx, t -> "rel_track_${idx}_${t.id}" }) { idx, track ->
                ArtistTrackRow(
                  rank = track.trackNumber.takeIf { it > 0 } ?: (idx + 1),
                  song = track,
                  isActive = track.id == currentSongId,
                  isPlaying = isPlaying,
                  isPreviewing = previewingSongId == track.id,
                  isFavorite = track.id in favoriteIds || track.isFavorite,
                  darkTheme = darkTheme,
                  onClick = {
                    onPlaySong(track, state.selectedReleaseTracks)
                    onDismissReleaseSheet()
                  },
                  onTogglePreview = { onTogglePreview(track) },
                  onFavoriteClick = { onFavoriteClick(track) },
                  onDownloadClick = { onDownloadClick(track) }
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ArtistTrackRow(
  rank: Int,
  song: Song,
  isActive: Boolean,
  isPlaying: Boolean,
  isPreviewing: Boolean,
  isFavorite: Boolean,
  darkTheme: Boolean,
  onClick: () -> Unit,
  onTogglePreview: () -> Unit,
  onFavoriteClick: () -> Unit,
  onDownloadClick: () -> Unit
) {
  val accent = MaterialTheme.colorScheme.primary
  val isLocal = song.streamUrl.startsWith("file://") || song.streamUrl.startsWith("content://")
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 12.dp, vertical = 3.dp)
      .clip(RoundedCornerShape(16.dp))
      .background(
        if (isActive) accent.copy(alpha = if (darkTheme) 0.16f else 0.10f) else Color.Transparent
      )
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag("artist_track_row_${song.id}"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Text(
      text = "$rank",
      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
      color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
      textAlign = TextAlign.Center,
      modifier = Modifier.width(22.dp)
    )
    SongArtwork(
      song = song,
      modifier = Modifier
        .size(46.dp)
        .clip(RoundedCornerShape(10.dp)),
      cornerRadius = 10.dp,
      iconSize = 20.dp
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
      val sub = buildString {
        if (song.album.isNotBlank()) {
          append(song.album)
          append(" · ")
        }
        append(formatArtistTrackDuration(song.durationSeconds))
      }
      Text(
        text = sub,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    IconButton(
      onClick = onTogglePreview,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("artist_preview_track_${song.id}")
    ) {
      Icon(
        imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.Hearing,
        contentDescription = stringResource(id = R.string.fast_preview_action),
        tint = if (isPreviewing) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp)
      )
    }
    if (!isLocal) {
      IconButton(
        onClick = onDownloadClick,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .testTag("artist_download_track_${song.id}")
      ) {
        Icon(
          imageVector = Icons.Rounded.Download,
          contentDescription = stringResource(id = R.string.cd_download_track),
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
      }
    }
    IconButton(
      onClick = onFavoriteClick,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .testTag("artist_fav_track_${song.id}")
    ) {
      Icon(
        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = stringResource(id = R.string.album_track_favorite),
        tint = if (isFavorite) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

@Composable
private fun ArtistReleaseCard(
  release: ArtistDiscographyRelease,
  darkTheme: Boolean,
  onClick: () -> Unit
) {
  val accent = MaterialTheme.colorScheme.primary
  GlassCard(
    darkTheme = darkTheme,
    cornerRadius = 18.dp,
    modifier = Modifier
      .width(148.dp)
      .clickable(onClick = onClick)
      .testTag("artist_release_card_${release.id}")
  ) {
    Column(modifier = Modifier.padding(8.dp)) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1f)
          .clip(RoundedCornerShape(12.dp))
          .background(accent.copy(alpha = 0.12f)),
        contentAlignment = Alignment.Center
      ) {
        if (release.artworkUrl.isNotBlank()) {
          val req = rememberCrispArtworkRequest(model = release.artworkUrl)
          AsyncImage(
            model = req,
            contentDescription = release.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        } else {
          Icon(
            imageVector = Icons.Rounded.Album,
            contentDescription = release.title,
            tint = accent,
            modifier = Modifier.size(36.dp)
          )
        }
        if (release.localAlbumId != null) {
          Surface(
            shape = CircleShape,
            color = accent,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(6.dp)
          ) {
            Text(
              text = stringResource(id = R.string.artist_release_in_library),
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
          }
        }
      }
      Spacer(modifier = Modifier.height(8.dp))
      Text(
        text = release.title,
        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      val sub = buildString {
        if (release.year > 0) append("${release.year} · ")
        append(stringResource(id = R.string.library_group_track_count, release.trackCount))
      }
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

private fun formatArtistTrackDuration(seconds: Long): String {
  if (seconds <= 0L) return "0:00"
  val m = seconds / 60L
  val s = seconds % 60L
  return String.format(java.util.Locale.US, "%d:%02d", m, s)
}
