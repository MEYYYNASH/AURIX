package com.example.ui.screens

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AudioTagWriter
import com.example.data.TrackMetadataOverride
import com.example.data.TrackMetadataOverrideStore
import com.example.data.YoutubeTitleCleaner
import com.example.model.Song
import com.example.ui.motion.aurixSpringSheetEntrance
import kotlinx.coroutines.launch

data class BatchTagRequest(
  val applyArtist: Boolean = false,
  val artist: String = "",
  val applyAlbum: Boolean = false,
  val album: String = "",
  val applyYear: Boolean = false,
  val year: String = "",
  val applyGenre: Boolean = false,
  val genre: String = "",
  val cleanYoutubeTitles: Boolean = false,
  val applyArtwork: Boolean = false,
  val artworkPath: String? = null,
  val embedIntoLocalFiles: Boolean = true
) {
  val hasAnyChange: Boolean
    get() = (applyArtist && artist.isNotBlank()) ||
      (applyAlbum && album.isNotBlank()) ||
      (applyYear && year.isNotBlank()) ||
      (applyGenre && genre.isNotBlank()) ||
      cleanYoutubeTitles ||
      (applyArtwork && !artworkPath.isNullOrBlank())
}

data class BatchTagProgress(
  val completed: Int,
  val total: Int,
  val currentTitle: String
)

object BatchTagHelper {
  fun buildOverrideForSong(
    song: Song,
    existing: TrackMetadataOverride?,
    request: BatchTagRequest
  ): TrackMetadataOverride {
    val baseTitle = existing?.title ?: song.title
    val nextTitle = if (request.cleanYoutubeTitles) {
      YoutubeTitleCleaner.stripNoiseTags(baseTitle, enabled = true)
    } else {
      existing?.title
    }
    val nextArtist = if (request.applyArtist && request.artist.isNotBlank()) {
      request.artist.trim()
    } else {
      existing?.artist
    }
    val nextAlbum = if (request.applyAlbum && request.album.isNotBlank()) {
      request.album.trim()
    } else {
      existing?.album
    }
    val nextYear = if (request.applyYear && request.year.isNotBlank()) {
      request.year.trim()
    } else {
      existing?.year
    }
    val nextGenre = if (request.applyGenre && request.genre.isNotBlank()) {
      request.genre.trim()
    } else {
      existing?.genre
    }
    val nextArt = if (request.applyArtwork && !request.artworkPath.isNullOrBlank()) {
      request.artworkPath
    } else {
      existing?.artworkPath
    }
    return TrackMetadataOverride(
      songId = song.id,
      title = nextTitle,
      artist = nextArtist,
      album = nextAlbum,
      year = nextYear,
      genre = nextGenre,
      artworkPath = nextArt
    )
  }
}

private val BATCH_QUICK_GENRES = listOf(
  "Pop", "R&B", "Lo-fi", "Hip-Hop", "Khmer", "Acoustic", "Indie", "Electronic", "Phonk"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchTagEditorSheet(
  songs: List<Song>,
  batchTagProgress: BatchTagProgress?,
  reducedMotion: Boolean = false,
  onApplyBatchTags: (List<Song>, BatchTagRequest) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val accent = MaterialTheme.colorScheme.primary

  val localEditableCount = remember(songs) {
    songs.count { AudioTagWriter.isLocalEditableSong(it) }
  }

  var applyArtist by remember { mutableStateOf(false) }
  var artist by remember { mutableStateOf("") }
  var applyAlbum by remember { mutableStateOf(false) }
  var album by remember { mutableStateOf("") }
  var applyYear by remember { mutableStateOf(false) }
  var year by remember { mutableStateOf("") }
  var applyGenre by remember { mutableStateOf(false) }
  var genre by remember { mutableStateOf("") }
  var cleanTitles by remember { mutableStateOf(false) }
  var applyArtwork by remember { mutableStateOf(false) }
  var artworkPath by remember { mutableStateOf<String?>(null) }
  var isImportingCover by remember { mutableStateOf(false) }
  var embedIntoLocalFiles by remember(localEditableCount) { mutableStateOf(localEditableCount > 0) }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri: Uri? ->
    if (uri != null) {
      isImportingCover = true
      scope.launch {
        val saved = TrackMetadataOverrideStore.importTrackCoverFromUri(
          context = context,
          songId = "batch_${System.currentTimeMillis()}",
          sourceUri = uri
        )
        isImportingCover = false
        if (saved != null) {
          artworkPath = saved
          applyArtwork = true
        } else {
          Toast.makeText(context, "Could not load selected photo", Toast.LENGTH_SHORT).show()
        }
      }
    }
  }

  val request = BatchTagRequest(
    applyArtist = applyArtist,
    artist = artist,
    applyAlbum = applyAlbum,
    album = album,
    applyYear = applyYear,
    year = year,
    applyGenre = applyGenre,
    genre = genre,
    cleanYoutubeTitles = cleanTitles,
    applyArtwork = applyArtwork,
    artworkPath = artworkPath,
    embedIntoLocalFiles = embedIntoLocalFiles
  )

  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  val sheetFill = if (isDark) Color(0xFF0E1424).copy(alpha = 0.97f) else MaterialTheme.colorScheme.surface

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    scrimColor = Color.Black.copy(alpha = 0.56f),
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance(reducedMotion = reducedMotion)
        .clip(sheetShape)
        .background(sheetFill)
        .border(
          1.dp,
          Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (isDark) 0.22f else 0.7f), Color.Transparent)
          ),
          sheetShape
        )
        .testTag("batch_tag_editor_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(Icons.Rounded.EditNote, contentDescription = null, tint = accent)
            }
            Column {
              Text(
                text = stringResource(id = R.string.batch_tag_title, songs.size),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
              )
              Text(
                text = stringResource(id = R.string.batch_tag_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Icon(Icons.Rounded.Close, contentDescription = stringResource(id = R.string.cd_close_sheet))
          }
        }

        if (batchTagProgress != null) {
          val fraction = (batchTagProgress.completed.toFloat() / batchTagProgress.total.coerceAtLeast(1).toFloat())
            .coerceIn(0f, 1f)
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(
              modifier = Modifier.padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = stringResource(
                  id = R.string.batch_tag_progress_label,
                  batchTagProgress.completed,
                  batchTagProgress.total
                ),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = accent
              )
              LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape)
              )
            }
          }
        }

        BatchFieldToggleRow(
          checked = applyArtist,
          onCheckedChange = { applyArtist = it },
          label = stringResource(id = R.string.edit_track_field_artist),
          value = artist,
          onValueChange = {
            artist = it
            if (it.isNotBlank()) applyArtist = true
          },
          testTag = "batch_tag_artist_input"
        )

        BatchFieldToggleRow(
          checked = applyAlbum,
          onCheckedChange = { applyAlbum = it },
          label = stringResource(id = R.string.edit_track_field_album),
          value = album,
          onValueChange = {
            album = it
            if (it.isNotBlank()) applyAlbum = true
          },
          testTag = "batch_tag_album_input"
        )

        BatchFieldToggleRow(
          checked = applyYear,
          onCheckedChange = { applyYear = it },
          label = stringResource(id = R.string.edit_track_field_year),
          value = year,
          onValueChange = {
            year = it
            if (it.isNotBlank()) applyYear = true
          },
          testTag = "batch_tag_year_input"
        )

        BatchFieldToggleRow(
          checked = applyGenre,
          onCheckedChange = { applyGenre = it },
          label = stringResource(id = R.string.edit_track_field_genre),
          value = genre,
          onValueChange = {
            genre = it
            if (it.isNotBlank()) applyGenre = true
          },
          testTag = "batch_tag_genre_input"
        )

        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          BATCH_QUICK_GENRES.forEach { preset ->
            FilterChip(
              selected = applyGenre && genre.equals(preset, ignoreCase = true),
              onClick = {
                genre = preset
                applyGenre = true
              },
              label = { Text(preset) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
          }
        }

        // Clean titles toggle
        Surface(
          onClick = { cleanTitles = !cleanTitles },
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
          modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("batch_tag_clean_titles_toggle")
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Checkbox(checked = cleanTitles, onCheckedChange = { cleanTitles = it })
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.batch_tag_clean_titles_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
              )
              Text(
                text = stringResource(id = R.string.batch_tag_clean_titles_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        // Batch Artwork Photo Picker
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(accent.copy(alpha = 0.14f)),
              contentAlignment = Alignment.Center
            ) {
              if (!artworkPath.isNullOrBlank()) {
                AsyncImage(
                  model = artworkPath,
                  contentDescription = null,
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
                )
              } else {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, tint = accent)
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.batch_tag_cover_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
              )
              Text(
                text = if (applyArtwork && !artworkPath.isNullOrBlank()) {
                  stringResource(id = R.string.batch_tag_cover_ready)
                } else {
                  stringResource(id = R.string.batch_tag_cover_sub)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            OutlinedButton(
              onClick = {
                photoPickerLauncher.launch(
                  PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
              },
              enabled = !isImportingCover,
              shape = CircleShape,
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("batch_tag_pick_cover_button")
            ) {
              Text(stringResource(id = R.string.batch_tag_pick_cover_action))
            }
          }
        }

        if (localEditableCount > 0) {
          Surface(
            onClick = { embedIntoLocalFiles = !embedIntoLocalFiles },
            shape = RoundedCornerShape(16.dp),
            color = accent.copy(alpha = if (embedIntoLocalFiles) 0.14f else 0.06f),
            border = BorderStroke(
              1.dp,
              if (embedIntoLocalFiles) accent.copy(alpha = 0.45f) else Color.Transparent
            ),
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .testTag("batch_tag_embed_toggle")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Checkbox(checked = embedIntoLocalFiles, onCheckedChange = { embedIntoLocalFiles = it })
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.batch_tag_embed_title, localEditableCount),
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                  text = stringResource(id = R.string.edit_track_embed_file_sub),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }

        Button(
          onClick = {
            onApplyBatchTags(songs, request)
            onDismiss()
          },
          enabled = request.hasAnyChange && batchTagProgress == null,
          shape = CircleShape,
          modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("batch_tag_apply_button")
        ) {
          Text(
            text = stringResource(id = R.string.batch_tag_apply_action, songs.size),
            fontWeight = FontWeight.Bold
          )
        }
      }
    }
  }
}

@Composable
private fun BatchFieldToggleRow(
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  label: String,
  value: String,
  onValueChange: (String) -> Unit,
  testTag: String
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Checkbox(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.minimumInteractiveComponentSize()
    )
    OutlinedTextField(
      value = value,
      onValueChange = onValueChange,
      label = { Text(label) },
      singleLine = true,
      shape = RoundedCornerShape(14.dp),
      modifier = Modifier
        .weight(1f)
        .testTag(testTag)
    )
  }
}
