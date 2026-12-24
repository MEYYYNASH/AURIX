package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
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
import coil.compose.AsyncImage
import com.example.R
import com.example.model.APP_ICON_ARTWORK
import com.example.model.Song
import com.example.recommendation.*
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton

@Composable
fun ContinueListeningBanner(
  entry: RecentPlayEntry,
  isCurrent: Boolean,
  isPlaying: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  onResumeClick: () -> Unit
) {
  val (artPrimary, artSecondary) = rememberArtworkColors(entry.song.artworkUrl, entry.song.title)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(24.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = artPrimary,
        cornerRadiusHint = 24.dp,
        pressedScale = 0.98f,
        hoveredScale = 1.01f,
        onClick = onResumeClick
      )
      .testTag("home_continue_listening_banner")
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.horizontalGradient(
            colors = listOf(
              artPrimary.copy(alpha = if (darkTheme) 0.16f else 0.08f),
              artSecondary.copy(alpha = if (darkTheme) 0.08f else 0.04f),
              Color.Transparent
            )
          )
        )
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SongArtwork(
            song = entry.song,
            modifier = Modifier
              .size(56.dp)
              .border(1.dp, Color.White.copy(alpha = if (darkTheme) 0.24f else 0.80f), RoundedCornerShape(16.dp)),
            cornerRadius = 16.dp
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = stringResource(id = R.string.home_continue_listening).uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 10.sp,
                  letterSpacing = 0.6.sp
                ),
                color = MaterialTheme.colorScheme.primary
              )
              Text(
                text = "· ${entry.timeAgoLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Text(
              text = entry.song.title,
              style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = entry.song.artist,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                tone = AurixCrystalTone.MILKY_PEARL,
                pressedScale = 0.92f,
                onClick = onResumeClick
              )
              .testTag("home_continue_resume_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              if (isCurrent && isPlaying) {
                EqualizerBars(
                  isPlaying = true,
                  color = Color(0xFF0F172A),
                  reducedMotion = reducedMotion,
                  barWidth = 2.dp,
                  maxHeight = 11.dp
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(id = R.string.home_resume_now),
                  tint = Color(0xFF0F172A),
                  modifier = Modifier.size(16.dp)
                )
              }
              Text(
                text = stringResource(id = R.string.home_resume_now),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                color = Color(0xFF0F172A)
              )
            }
          }
        }
        if (entry.completedPercent > 0.02f) {
          LinearProgressIndicator(
            progress = { entry.completedPercent.coerceIn(0.05f, 1f) },
            modifier = Modifier
              .fillMaxWidth()
              .height(3.5.dp)
              .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
          )
        }
      }
    }
  }
}

@Composable
fun StartListeningHeroCard(
  heroSong: Song?,
  darkTheme: Boolean,
  onPlayClick: () -> Unit,
  onExploreMixesClick: () -> Unit
) {
  val accent = MaterialTheme.colorScheme.primary
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(24.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = accent,
        cornerRadiusHint = 24.dp,
        pressedScale = 0.98f,
        onClick = if (heroSong != null) onPlayClick else onExploreMixesClick
      )
      .testTag("home_start_listening_hero")
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      if (heroSong != null) {
        SongArtwork(
          song = heroSong,
          modifier = Modifier
            .size(54.dp)
            .border(1.dp, Color.White.copy(alpha = if (darkTheme) 0.24f else 0.80f), RoundedCornerShape(16.dp)),
          cornerRadius = 16.dp
        )
      } else {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.20f))
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(26.dp)
          )
        }
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = stringResource(id = R.string.home_continue_explore).uppercase(),
          style = MaterialTheme.typography.labelSmall.copy(
            fontWeight = FontWeight.ExtraBold,
            fontSize = 10.sp,
            letterSpacing = 0.6.sp
          ),
          color = accent
        )
        Text(
          text = heroSong?.title ?: stringResource(id = R.string.home_daily_discovery_title),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = heroSong?.artist ?: stringResource(id = R.string.home_continue_explore_sub),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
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
            tone = AurixCrystalTone.MILKY_PEARL,
            pressedScale = 0.92f,
            onClick = if (heroSong != null) onPlayClick else onExploreMixesClick
          )
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(id = R.string.home_play_now),
            tint = Color(0xFF0F172A),
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(id = R.string.home_play_now),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color(0xFF0F172A)
          )
        }
      }
    }
  }
}

@Composable
fun ArtistMixCard(
  mix: ArtistMix,
  darkTheme: Boolean,
  onOpenMix: () -> Unit,
  onPlayMix: () -> Unit,
  onShuffleMix: () -> Unit
) {
  val (c1, c2) = rememberArtworkColors(mix.artworkUrl, mix.artistName)
  Box(
    modifier = Modifier
      .width(168.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(22.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = c1,
        cornerRadiusHint = 22.dp,
        pressedScale = 0.96f,
        hoveredScale = 1.02f,
        onClick = onOpenMix
      )
      .testTag("artist_mix_card_${mix.id}")
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(126.dp),
        contentAlignment = Alignment.Center
      ) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(16.dp))
            .background(
              Brush.linearGradient(
                colors = listOf(c1.copy(alpha = 0.72f), c2.copy(alpha = 0.85f))
              )
            )
        )
        val fallbackSong = mix.tracks.firstOrNull()
        Box(
          modifier = Modifier
            .size(86.dp)
            .clip(CircleShape)
            .border(2.dp, Color.White.copy(alpha = 0.55f), CircleShape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
          contentAlignment = Alignment.Center
        ) {
          if (mix.artworkUrl.isNotBlank() && mix.artworkUrl != APP_ICON_ARTWORK) {
            val mixArtistReq = com.example.ui.image.rememberCrispArtworkRequest(model = mix.artworkUrl)
            AsyncImage(
              model = mixArtistReq,
              contentDescription = mix.artistName,
              contentScale = ContentScale.Crop,
              filterQuality = com.example.ui.image.AurixImagePipeline.ARTWORK_FILTER_QUALITY,
              modifier = Modifier.fillMaxSize()
            )
          } else if (fallbackSong != null) {
            SongArtwork(song = fallbackSong, modifier = Modifier.fillMaxSize(), cornerRadius = 43.dp)
          } else {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = mix.artistName,
              tint = Color.White,
              modifier = Modifier.size(34.dp)
            )
          }
        }
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.58f),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
        ) {
          Text(
            text = mix.genreTag.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
          )
        }
        IconButton(
          onClick = onPlayMix,
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .minimumInteractiveComponentSize()
            .testTag("artist_mix_play_${mix.id}")
        ) {
          Surface(
            shape = CircleShape,
            color = AurixTealAccent,
            modifier = Modifier.size(36.dp)
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = stringResource(id = R.string.album_action_play),
                tint = Color(0xFF06201C),
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = mix.artistName,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = mix.subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = stringResource(id = R.string.mix_tracks_count, mix.tracks.size),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = AurixTealAccent
        )
        IconButton(
          onClick = onShuffleMix,
          modifier = Modifier.testTag("artist_mix_shuffle_${mix.id}")
        ) {
          Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = stringResource(id = R.string.mix_shuffle),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
          )
        }
      }
    }
  }
}

@Composable
fun PersonalMixCard(
  mix: PersonalMix,
  darkTheme: Boolean,
  onOpenMix: () -> Unit,
  onPlayMix: () -> Unit,
  onShuffleMix: () -> Unit,
  onSaveMix: () -> Unit,
  onShareMix: () -> Unit
) {
  val accentColor = parseHexColor(mix.accentHex, darkTheme)
  Box(
    modifier = Modifier
      .width(178.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(22.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = accentColor,
        cornerRadiusHint = 22.dp,
        pressedScale = 0.96f,
        hoveredScale = 1.02f,
        onClick = onOpenMix
      )
      .testTag("personal_mix_card_${mix.id}")
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(114.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(accentColor.copy(alpha = 0.85f), accentColor.copy(alpha = 0.38f))
            )
          )
      ) {
        val coverTrack = mix.tracks.firstOrNull()
        val collageUrls = mix.tracks.mapNotNull { t ->
          t.artworkUrl.takeIf { it.isNotBlank() && it != APP_ICON_ARTWORK }
        }.distinct().take(4)
        if (mix.artworkUrl.isNotBlank() && mix.artworkUrl != APP_ICON_ARTWORK) {
          val mixCoverReq = com.example.ui.image.rememberCrispArtworkRequest(model = mix.artworkUrl)
          AsyncImage(
            model = mixCoverReq,
            contentDescription = mix.title,
            contentScale = ContentScale.Crop,
            filterQuality = com.example.ui.image.AurixImagePipeline.ARTWORK_FILTER_QUALITY,
            modifier = Modifier.fillMaxSize()
          )
        } else if (collageUrls.size >= 2) {
          MixMosaicArtwork(
            artworkUrls = collageUrls,
            title = mix.title,
            icon = Icons.Rounded.QueueMusic,
            accentColor = accentColor,
            darkTheme = darkTheme,
            modifier = Modifier.fillMaxSize()
          )
        } else if (coverTrack != null) {
          SongArtwork(song = coverTrack, modifier = Modifier.fillMaxSize(), cornerRadius = 16.dp)
        }
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                colors = listOf(Color.Black.copy(alpha = 0.16f), Color.Black.copy(alpha = 0.72f))
              )
            )
        )
        Surface(
          shape = CircleShape,
          color = accentColor.copy(alpha = 0.90f),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(8.dp)
        ) {
          Text(
            text = mix.badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 9.sp,
              letterSpacing = 0.5.sp
            ),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
        Row(
          modifier = Modifier
            .align(Alignment.BottomStart)
            .fillMaxWidth()
            .padding(8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = mix.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          IconButton(
            onClick = onPlayMix,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("personal_mix_play_${mix.id}")
          ) {
            Surface(
              shape = CircleShape,
              color = Color.White,
              modifier = Modifier.size(34.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = stringResource(id = R.string.album_action_play),
                  tint = Color(0xFF0A0E1A),
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
      }

      Text(
        text = mix.subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        minLines = 2
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Text(
          text = stringResource(id = R.string.mix_tracks_count, mix.tracks.size),
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
          color = accentColor
        )
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
          IconButton(onClick = onShuffleMix) {
            Icon(
              imageVector = Icons.Rounded.Shuffle,
              contentDescription = stringResource(id = R.string.mix_shuffle),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp)
            )
          }
          IconButton(onClick = onSaveMix) {
            Icon(
              imageVector = Icons.Rounded.BookmarkAdd,
              contentDescription = stringResource(id = R.string.mix_save_to_library),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp)
            )
          }
          IconButton(onClick = onShareMix) {
            Icon(
              imageVector = Icons.Rounded.Share,
              contentDescription = stringResource(id = R.string.mix_share),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(15.dp)
            )
          }
        }
      }
    }
  }
}

@Composable
fun NewForYouCard(
  item: NewForYouItem,
  darkTheme: Boolean,
  onClick: () -> Unit
) {
  val (c1, c2) = rememberArtworkColors(item.artworkUrl, item.title)
  Box(
    modifier = Modifier
      .width(156.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(20.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = c1,
        cornerRadiusHint = 20.dp,
        pressedScale = 0.96f,
        hoveredScale = 1.02f,
        onClick = onClick
      )
      .testTag("new_for_you_card_${item.id}")
  ) {
    Column(
      modifier = Modifier.padding(10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(128.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.7f), c2.copy(alpha = 0.85f))))
      ) {
        if (item.artworkUrl.isNotBlank() && item.artworkUrl != APP_ICON_ARTWORK) {
          val newForYouReq = com.example.ui.image.rememberCrispArtworkRequest(model = item.artworkUrl)
          AsyncImage(
            model = newForYouReq,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            filterQuality = com.example.ui.image.AurixImagePipeline.ARTWORK_FILTER_QUALITY,
            modifier = Modifier.fillMaxSize()
          )
        } else if (item.song != null) {
          SongArtwork(song = item.song, modifier = Modifier.fillMaxSize(), cornerRadius = 14.dp)
        } else {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (item.album != null) Icons.Rounded.Album else Icons.Rounded.MusicNote,
              contentDescription = item.title,
              tint = Color.White,
              modifier = Modifier.size(32.dp)
            )
          }
        }

        Surface(
          shape = CircleShape,
          color = if (item.isFromFavoriteArtist) AurixTealAccent else Color.Black.copy(alpha = 0.62f),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(6.dp)
        ) {
          Text(
            text = item.badgeLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = if (item.isFromFavoriteArtist) Color(0xFF06201C) else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
          )
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = item.artist,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = item.releaseDateLabel,
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
          color = AurixTealAccent,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
fun RecentPlayHistoryCard(
  entry: RecentPlayEntry,
  isCurrent: Boolean,
  isPlaying: Boolean,
  hasLyrics: Boolean,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit,
  onRemoveClick: () -> Unit
) {
  GlassCard(
    darkTheme = darkTheme,
    cornerRadius = 20.dp,
    modifier = Modifier
      .width(142.dp)
      .then(
        if (isCurrent) {
          Modifier.border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.78f), RoundedCornerShape(20.dp))
        } else Modifier
      )
      .clickable { onClick() }
      .testTag("recent_play_card_${entry.song.id}")
  ) {
    Column(
      modifier = Modifier.padding(9.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box {
        SongArtwork(
          song = entry.song,
          modifier = Modifier
            .fillMaxWidth()
            .height(106.dp),
          cornerRadius = 14.dp,
          iconSize = 26.dp
        )
        Surface(
          shape = CircleShape,
          color = Color.Black.copy(alpha = 0.62f),
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(5.dp)
        ) {
          Text(
            text = entry.timeAgoLabel,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold),
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
        val removeInteraction = remember { MutableInteractionSource() }
        val removePressed by removeInteraction.collectIsPressedAsState()
        val removeScale by animateFloatAsState(
          targetValue = if (removePressed) 0.86f else 1f,
          animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.72f, stiffness = 500f),
          label = "recent_remove_scale"
        )
        Box(
          modifier = Modifier
            .align(Alignment.TopEnd)
            .minimumInteractiveComponentSize()
            .clickable(
              interactionSource = removeInteraction,
              indication = null,
              role = Role.Button,
              onClickLabel = stringResource(id = R.string.mix_remove_recent_cd),
              onClick = onRemoveClick
            )
            .padding(top = 5.dp, end = 5.dp)
            .testTag("recent_play_remove_${entry.song.id}"),
          contentAlignment = Alignment.TopEnd
        ) {
          Box(
            modifier = Modifier
              .size(22.dp)
              .scale(removeScale)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.62f))
              .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.mix_remove_recent_cd),
              tint = Color.White,
              modifier = Modifier.size(12.dp)
            )
          }
        }
        if (isCurrent) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.68f))
              .padding(horizontal = 6.dp, vertical = 4.dp)
          ) {
            EqualizerBars(
              isPlaying = isPlaying,
              color = AurixTealAccent,
              reducedMotion = reducedMotion,
              barWidth = 2.5.dp,
              maxHeight = 10.dp
            )
          }
        } else if (hasLyrics) {
          LyricsTag(
            visible = true,
            size = LyricsTagSize.Mini,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
          )
        }
      }

      if (entry.completedPercent > 0.02f) {
        LinearProgressIndicator(
          progress = { entry.completedPercent.coerceIn(0.05f, 1f) },
          modifier = Modifier
            .fillMaxWidth()
            .height(2.5.dp)
            .clip(CircleShape),
          color = AurixTealAccent,
          trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = entry.song.title,
          style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
          color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = entry.song.artist,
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
fun MadeForYouMiniCard(
  title: String,
  subtitle: String,
  badge: String,
  icon: ImageVector,
  accentColor: Color,
  darkTheme: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  Box(
    modifier = Modifier
      .width(196.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(22.dp),
        darkTheme = darkTheme,
        tone = AurixCrystalTone.TINTED,
        tintColor = accentColor,
        cornerRadiusHint = 22.dp,
        pressedScale = 0.96f,
        onClick = onClick
      )
      .testTag(testTag)
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(accentColor.copy(alpha = 0.18f)),
          contentAlignment = Alignment.Center
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
          )
        }
        Surface(
          shape = CircleShape,
          color = accentColor.copy(alpha = 0.14f),
          border = BorderStroke(0.5.dp, accentColor.copy(alpha = 0.35f))
        ) {
          Text(
            text = badge.uppercase(),
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
            color = accentColor,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
          )
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        minLines = 2
      )
    }
  }
}
