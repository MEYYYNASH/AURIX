package com.example.ui.screens

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.OfficialArtworkCandidate
import com.example.data.OfficialCoverLookupOutcome
import com.example.data.OfficialCoverQuality
import com.example.data.OfficialCoverSearchResult
import com.example.data.OfficialLocalCoverMatcher
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.motion.aurixSpringSheetEntrance
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfficialCoverFinderSheet(
  songs: List<Song>,
  initialSingleSong: Song? = null,
  initialSelectedIds: Set<String> = emptySet(),
  isBatchFinding: Boolean,
  batchProgress: Pair<Int, Int>?,
  onBatchFindCovers: (
    targetSongs: List<Song>,
    includeExistingCovers: Boolean,
    quality: OfficialCoverQuality
  ) -> Unit,
  onSearchCandidates: suspend (
    song: Song,
    customTitle: String?,
    customArtist: String?,
    quality: OfficialCoverQuality
  ) -> OfficialCoverSearchResult,
  onApplyCandidate: suspend (
    song: Song,
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality,
    verifiedLyrics: LyricsResult?
  ) -> OfficialCoverLookupOutcome,
  onBatchFindCoversWithEmbed: ((
    targetSongs: List<Song>,
    includeExistingCovers: Boolean,
    quality: OfficialCoverQuality,
    embedIntoAudio: Boolean
  ) -> Unit)? = null,
  onApplyCandidateWithEmbed: (suspend (
    song: Song,
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality,
    verifiedLyrics: LyricsResult?,
    embedIntoAudio: Boolean
  ) -> OfficialCoverLookupOutcome)? = null,
  reducedMotion: Boolean = false,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val scope = rememberCoroutineScope()
  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val accent = MaterialTheme.colorScheme.primary

  val missingCount = remember(songs) {
    songs.count { OfficialLocalCoverMatcher.needsOfficialArtwork(it.artworkUrl) }
  }

  var selectedQuality by remember { mutableStateOf(OfficialCoverQuality.ULTRA_3000) }
  var filterMode by remember(songs.size, missingCount) {
    mutableStateOf(if (missingCount > 0 && initialSelectedIds.isEmpty()) "all" else "all")
  }
  var includeExistingInBatch by remember { mutableStateOf(true) }
  var embedCoversIntoAudio by remember { mutableStateOf(true) }
  var songFilterQuery by remember { mutableStateOf("") }
  var selectedIds by remember(initialSelectedIds) {
    mutableStateOf(initialSelectedIds)
  }

  // Focused song for Cover Candidate Picker view (null = song list / batch view)
  var focusedSong by remember(initialSingleSong?.id) { mutableStateOf(initialSingleSong) }

  // Candidate Picker state
  var editTitle by remember(focusedSong?.id) {
    mutableStateOf(
      focusedSong?.let { OfficialLocalCoverMatcher.buildVerificationProbeSong(it).title }.orEmpty()
    )
  }
  var editArtist by remember(focusedSong?.id) {
    mutableStateOf(
      focusedSong?.let { OfficialLocalCoverMatcher.buildVerificationProbeSong(it).artist }.orEmpty()
    )
  }
  var isSearchingCandidates by remember { mutableStateOf(false) }
  var searchResult by remember(focusedSong?.id) { mutableStateOf<OfficialCoverSearchResult?>(null) }
  var applyingCandidateKey by remember { mutableStateOf<String?>(null) }
  var appliedCandidateKey by remember { mutableStateOf<String?>(null) }
  var lastAppliedPreviewUri by remember(focusedSong?.id) { mutableStateOf<String?>(null) }
  var searchGeneration by remember { mutableIntStateOf(0) }

  fun triggerCandidateSearch(
    target: Song,
    customTitle: String? = null,
    customArtist: String? = null,
    quality: OfficialCoverQuality = selectedQuality
  ) {
    searchGeneration += 1
    val gen = searchGeneration
    isSearchingCandidates = true
    appliedCandidateKey = null
    scope.launch {
      val result = runCatching {
        onSearchCandidates(target, customTitle, customArtist, quality)
      }.getOrElse {
        OfficialCoverSearchResult(
          candidates = emptyList(),
          verifiedLyrics = null,
          queryUsed = "",
          resolvedTitle = target.title,
          resolvedArtist = target.artist
        )
      }
      if (searchGeneration == gen) {
        searchResult = result
        isSearchingCandidates = false
      }
    }
  }

  LaunchedEffect(focusedSong?.id) {
    val active = focusedSong ?: return@LaunchedEffect
    triggerCandidateSearch(active, customTitle = null, customArtist = null, quality = selectedQuality)
  }

  BackHandler {
    if (focusedSong != null && initialSingleSong == null) {
      focusedSong = null
    } else {
      onDismiss()
    }
  }

  val visibleSongs = remember(songs, filterMode, songFilterQuery) {
    val base = if (filterMode == "missing") {
      songs.filter { OfficialLocalCoverMatcher.needsOfficialArtwork(it.artworkUrl) }
    } else {
      songs
    }
    val q = songFilterQuery.trim()
    if (q.isBlank()) base
    else base.filter {
      it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true)
    }
  }

  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  val sheetFill = if (isDark) Color(0xFF0E1424).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surface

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
        .fillMaxHeight(0.92f)
        .aurixSpringSheetEntrance(reducedMotion = reducedMotion)
        .clip(sheetShape)
        .background(sheetFill)
        .border(
          1.dp,
          Brush.verticalGradient(
            listOf(Color.White.copy(alpha = if (isDark) 0.22f else 0.72f), Color.Transparent)
          ),
          sheetShape
        )
        .testTag("official_cover_finder_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxSize()
          .navigationBarsPadding()
          .imePadding()
          .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Drag handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
        )

        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (focusedSong != null && initialSingleSong == null) {
              IconButton(
                onClick = { focusedSong = null },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("cover_finder_back_button")
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                  contentDescription = stringResource(id = R.string.insights_back_cd),
                  tint = MaterialTheme.colorScheme.onSurface
                )
              }
            } else {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.ImageSearch,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(
                  id = if (focusedSong != null) R.string.cover_finder_pick_title
                  else R.string.cover_finder_title
                ),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Text(
                text = stringResource(
                  id = if (focusedSong != null) R.string.cover_finder_pick_subtitle
                  else R.string.cover_finder_subtitle
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("cover_finder_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.cd_close_sheet),
              tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }

        // Quality Selector Pills (600px / HD 1200px / Ultra 3000px)
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Icon(
            imageVector = Icons.Rounded.HighQuality,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.cover_finder_quality_label),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
          OfficialCoverQuality.entries.forEach { quality ->
            val selected = selectedQuality == quality
            val label = when (quality) {
              OfficialCoverQuality.STANDARD_600 -> stringResource(id = R.string.cover_quality_standard)
              OfficialCoverQuality.HD_1200 -> stringResource(id = R.string.cover_quality_hd)
              OfficialCoverQuality.ULTRA_3000 -> stringResource(id = R.string.cover_quality_ultra)
            }
            Surface(
              onClick = { selectedQuality = quality },
              shape = CircleShape,
              color = if (selected) accent.copy(alpha = 0.22f)
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (selected) accent.copy(alpha = 0.78f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)
              ),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_quality_${quality.id}")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                if (selected) {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(15.dp)
                  )
                }
                Text(
                  text = label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (selected) accent else MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }
        }

        // Batch Progress Banner if running
        if (isBatchFinding && batchProgress != null) {
          val (done, total) = batchProgress
          val fraction = if (total > 0) (done.toFloat() / total.toFloat()).coerceIn(0.03f, 1f) else 0.05f
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(accent.copy(alpha = if (isDark) 0.16f else 0.10f))
              .border(1.dp, accent.copy(alpha = 0.34f), RoundedCornerShape(16.dp))
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag("cover_finder_batch_progress"),
            verticalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                CircularProgressIndicator(strokeWidth = 2.dp, color = accent, modifier = Modifier.size(16.dp))
                Text(
                  text = stringResource(id = R.string.library_find_covers_searching, done, total),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
              Text(
                text = "$done/$total",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = accent
              )
            }
            LinearProgressIndicator(
              progress = { fraction },
              modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape),
              color = accent,
              trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            )
          }
        }

        val activeFocusedSong = focusedSong
        if (activeFocusedSong == null) {
          // VIEW 1: Song Selection + Find All / Find Selected
          val latestSongMap = remember(songs) { songs.associateBy { it.id } }

          // Scope Filter Row + Replace Existing toggle
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            val scopeAllSelected = filterMode == "all"
            Surface(
              onClick = { filterMode = "all" },
              shape = CircleShape,
              color = if (scopeAllSelected) accent.copy(alpha = 0.22f)
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (scopeAllSelected) accent.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
              ),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_filter_all")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              ) {
                Text(
                  text = stringResource(id = R.string.cover_finder_filter_all, songs.size),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (scopeAllSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (scopeAllSelected) accent else MaterialTheme.colorScheme.onSurface
                )
              }
            }

            val scopeMissingSelected = filterMode == "missing"
            Surface(
              onClick = { filterMode = "missing" },
              shape = CircleShape,
              color = if (scopeMissingSelected) accent.copy(alpha = 0.22f)
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (scopeMissingSelected) accent.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
              ),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_filter_missing")
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
              ) {
                Text(
                  text = stringResource(id = R.string.cover_finder_filter_missing, missingCount),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (scopeMissingSelected) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (scopeMissingSelected) accent else MaterialTheme.colorScheme.onSurface
                )
              }
            }

            Surface(
              onClick = { includeExistingInBatch = !includeExistingInBatch },
              shape = CircleShape,
              color = if (includeExistingInBatch) accent.copy(alpha = 0.18f)
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (includeExistingInBatch) accent.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
              ),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_include_existing_toggle")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = if (includeExistingInBatch) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = if (includeExistingInBatch) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = stringResource(id = R.string.cover_finder_include_existing),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (includeExistingInBatch) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (includeExistingInBatch) accent else MaterialTheme.colorScheme.onSurface
                )
              }
            }

            Surface(
              onClick = { embedCoversIntoAudio = !embedCoversIntoAudio },
              shape = CircleShape,
              color = if (embedCoversIntoAudio) accent.copy(alpha = 0.18f)
              else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
              border = BorderStroke(
                1.dp,
                if (embedCoversIntoAudio) accent.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
              ),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_embed_toggle")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = if (embedCoversIntoAudio) Icons.Rounded.CheckCircle else Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = if (embedCoversIntoAudio) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  text = stringResource(id = R.string.cover_finder_embed_files),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (embedCoversIntoAudio) FontWeight.Bold else FontWeight.Medium
                  ),
                  color = if (embedCoversIntoAudio) accent else MaterialTheme.colorScheme.onSurface
                )
              }
            }
          }

          // Search Songs Field
          OutlinedTextField(
            value = songFilterQuery,
            onValueChange = { songFilterQuery = it },
            placeholder = { Text(stringResource(id = R.string.cover_finder_search_songs_hint)) },
            leadingIcon = {
              Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = {
              if (songFilterQuery.isNotEmpty()) {
                IconButton(onClick = { songFilterQuery = "" }) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.library_search_clear_cd)
                  )
                }
              }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("cover_finder_song_search_input")
          )

          // Batch Action Bar (Select All + Find Selected + Find All)
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            val allVisibleSelected = visibleSongs.isNotEmpty() && visibleSongs.all { it.id in selectedIds }
            OutlinedButton(
              onClick = {
                selectedIds = if (allVisibleSelected) {
                  selectedIds - visibleSongs.map { it.id }.toSet()
                } else {
                  selectedIds + visibleSongs.map { it.id }.toSet()
                }
              },
              enabled = visibleSongs.isNotEmpty(),
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_select_all_button")
            ) {
              Text(
                text = if (allVisibleSelected) {
                  stringResource(id = R.string.cover_finder_clear_selection)
                } else {
                  stringResource(id = R.string.playlist_select_all)
                },
                maxLines = 1
              )
            }

            val selectedSongsList = remember(songs, selectedIds) {
              songs.filter { it.id in selectedIds }
            }
            Button(
              onClick = {
                if (selectedSongsList.isNotEmpty()) {
                  val embedHandler = onBatchFindCoversWithEmbed
                  if (embedHandler != null) {
                    embedHandler(selectedSongsList, includeExistingInBatch, selectedQuality, embedCoversIntoAudio)
                  } else {
                    onBatchFindCovers(selectedSongsList, includeExistingInBatch, selectedQuality)
                  }
                }
              },
              enabled = selectedSongsList.isNotEmpty() && !isBatchFinding,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_find_selected_button")
            ) {
              Text(
                text = stringResource(id = R.string.cover_finder_find_selected, selectedSongsList.size),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }

            FilledTonalButton(
              onClick = {
                val targets = if (filterMode == "missing") visibleSongs else songs
                if (targets.isNotEmpty()) {
                  val embedHandler = onBatchFindCoversWithEmbed
                  if (embedHandler != null) {
                    embedHandler(targets, includeExistingInBatch, selectedQuality, embedCoversIntoAudio)
                  } else {
                    onBatchFindCovers(targets, includeExistingInBatch, selectedQuality)
                  }
                }
              },
              enabled = songs.isNotEmpty() && !isBatchFinding,
              shape = RoundedCornerShape(14.dp),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_find_all_button")
            ) {
              Text(
                text = stringResource(id = R.string.cover_finder_find_all),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          // Song List
          if (visibleSongs.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = stringResource(id = R.string.cover_finder_no_songs),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          } else {
            LazyColumn(
              modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .testTag("cover_finder_song_list"),
              verticalArrangement = Arrangement.spacedBy(8.dp),
              contentPadding = PaddingValues(bottom = 12.dp)
            ) {
              items(visibleSongs, key = { it.id }) { rawSong ->
                val song = latestSongMap[rawSong.id] ?: rawSong
                val isSelected = song.id in selectedIds
                val hasCover = !OfficialLocalCoverMatcher.needsOfficialArtwork(song.artworkUrl)
                Surface(
                  onClick = { focusedSong = song },
                  shape = RoundedCornerShape(18.dp),
                  color = if (isSelected) accent.copy(alpha = if (isDark) 0.16f else 0.10f)
                  else MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.06f else 0.04f),
                  border = BorderStroke(
                    1.dp,
                    if (isSelected) accent.copy(alpha = 0.56f)
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
                  ),
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 64.dp)
                    .testTag("cover_finder_song_row_${song.id}")
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                  ) {
                    Checkbox(
                      checked = isSelected,
                      onCheckedChange = { checked ->
                        selectedIds = if (checked) selectedIds + song.id else selectedIds - song.id
                      },
                      modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("cover_finder_song_checkbox_${song.id}")
                    )

                    Box(
                      modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.14f)),
                      contentAlignment = Alignment.Center
                    ) {
                      SongArtwork(
                        song = song,
                        modifier = Modifier.fillMaxSize(),
                        cornerRadius = 12.dp,
                        iconSize = 22.dp
                      )
                    }

                    Column(
                      modifier = Modifier.weight(1f),
                      verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                      Text(
                        text = song.title,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                      ) {
                        Text(
                          text = song.artist,
                          style = MaterialTheme.typography.bodySmall,
                          color = MaterialTheme.colorScheme.onSurfaceVariant,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                          modifier = Modifier.weight(1f, fill = false)
                        )
                        Box(
                          modifier = Modifier
                            .clip(CircleShape)
                            .background(
                              if (hasCover) Color(0xFF10B981).copy(alpha = 0.18f)
                              else Color(0xFFF59E0B).copy(alpha = 0.18f)
                            )
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                          Text(
                            text = stringResource(
                              id = if (hasCover) R.string.cover_finder_badge_has_cover
                              else R.string.cover_finder_badge_missing
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(
                              fontSize = 10.sp,
                              fontWeight = FontWeight.SemiBold
                            ),
                            color = if (hasCover) Color(0xFF10B981) else Color(0xFFF59E0B),
                            maxLines = 1
                          )
                        }
                      }
                    }

                    Surface(
                      onClick = { focusedSong = song },
                      shape = CircleShape,
                      color = accent.copy(alpha = if (isDark) 0.22f else 0.14f),
                      border = BorderStroke(1.dp, accent.copy(alpha = 0.40f)),
                      modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("cover_finder_browse_song_${song.id}")
                    ) {
                      Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                      ) {
                        Text(
                          text = stringResource(id = R.string.cover_finder_pick_btn),
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          color = accent,
                          maxLines = 1
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          // VIEW 2: High-Quality Cover Candidate Picker for a Single Song
          val currentArtwork = lastAppliedPreviewUri ?: activeFocusedSong.artworkUrl
          val songWithLatestCover = remember(activeFocusedSong, currentArtwork) {
            activeFocusedSong.copy(artworkUrl = currentArtwork)
          }

          // Current Song + Editable Query Inputs
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.06f else 0.04f))
              .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f), RoundedCornerShape(18.dp))
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(60.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
              ) {
                SongArtwork(
                  song = songWithLatestCover,
                  modifier = Modifier.fillMaxSize(),
                  cornerRadius = 14.dp,
                  iconSize = 26.dp
                )
              }
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = activeFocusedSong.title,
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = activeFocusedSong.artist,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = stringResource(
                    id = if (OfficialLocalCoverMatcher.needsOfficialArtwork(currentArtwork))
                      R.string.cover_finder_current_none
                    else R.string.cover_finder_current_has_cover
                  ),
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = accent
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              OutlinedTextField(
                value = editTitle,
                onValueChange = { editTitle = it },
                label = { Text(stringResource(id = R.string.edit_track_field_title)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                modifier = Modifier
                  .weight(1f)
                  .testTag("cover_finder_query_title_input")
              )
              OutlinedTextField(
                value = editArtist,
                onValueChange = { editArtist = it },
                label = { Text(stringResource(id = R.string.edit_track_field_artist)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                  onSearch = {
                    focusManager.clearFocus()
                    triggerCandidateSearch(
                      target = activeFocusedSong,
                      customTitle = editTitle,
                      customArtist = editArtist,
                      quality = selectedQuality
                    )
                  }
                ),
                modifier = Modifier
                  .weight(1f)
                  .testTag("cover_finder_query_artist_input")
              )
            }

            Button(
              onClick = {
                focusManager.clearFocus()
                triggerCandidateSearch(
                  target = activeFocusedSong,
                  customTitle = editTitle,
                  customArtist = editArtist,
                  quality = selectedQuality
                )
              },
              enabled = !isSearchingCandidates && editTitle.isNotBlank(),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("cover_finder_search_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(id = R.string.cover_finder_search_candidates),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
              )
            }
          }

          // Candidates Grid
          val result = searchResult
          when {
            isSearchingCandidates -> {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f),
                contentAlignment = Alignment.Center
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                  CircularProgressIndicator(color = accent)
                  Text(
                    text = stringResource(id = R.string.cover_finder_searching_candidates),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }

            result == null || result.candidates.isEmpty() -> {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = stringResource(id = R.string.cover_finder_no_candidates),
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            else -> {
              val rows = remember(result.candidates) { result.candidates.chunked(2) }
              LazyColumn(
                modifier = Modifier
                  .fillMaxWidth()
                  .weight(1f)
                  .testTag("cover_finder_candidates_list"),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 16.dp)
              ) {
                itemsIndexed(rows) { rowIndex, rowItems ->
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                  ) {
                    rowItems.forEachIndexed { colIndex, scored ->
                      val candidate = scored.candidate
                      val candKey = "${candidate.provider}:${candidate.artworkUrl}"
                      val isApplying = applyingCandidateKey == candKey
                      val isApplied = appliedCandidateKey == candKey
                      val previewUrls = OfficialLocalCoverMatcher.resolveCandidateArtworkUrls(candidate, selectedQuality)
                      val previewUrl = previewUrls.firstOrNull() ?: candidate.artworkUrl
                      val resPx = OfficialLocalCoverMatcher.resolveCandidateDisplayResolution(candidate, selectedQuality)

                      Surface(
                        onClick = {
                          if (applyingCandidateKey == null) {
                            applyingCandidateKey = candKey
                            scope.launch {
                              val embedApply = onApplyCandidateWithEmbed
                              val outcome = if (embedApply != null) {
                                embedApply(
                                  activeFocusedSong,
                                  candidate,
                                  selectedQuality,
                                  result.verifiedLyrics,
                                  embedCoversIntoAudio
                                )
                              } else {
                                onApplyCandidate(
                                  activeFocusedSong,
                                  candidate,
                                  selectedQuality,
                                  result.verifiedLyrics
                                )
                              }
                              applyingCandidateKey = null
                              if (outcome is OfficialCoverLookupOutcome.Found) {
                                appliedCandidateKey = candKey
                                lastAppliedPreviewUri = outcome.localArtworkUri
                                focusedSong = activeFocusedSong.copy(artworkUrl = outcome.localArtworkUri)
                                Toast.makeText(
                                  context,
                                  context.getString(R.string.cover_finder_applied_toast, "${resPx}px"),
                                  Toast.LENGTH_SHORT
                                ).show()
                              } else {
                                Toast.makeText(
                                  context,
                                  context.getString(R.string.edit_track_find_cover_not_found),
                                  Toast.LENGTH_SHORT
                                ).show()
                              }
                            }
                          }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (isDark) 0.06f else 0.04f),
                        border = BorderStroke(
                          if (isApplied) 2.dp else 1.dp,
                          if (isApplied) Color(0xFF10B981)
                          else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier
                          .weight(1f)
                          .testTag("cover_finder_candidate_card_${rowIndex}_$colIndex")
                      ) {
                        Column(
                          modifier = Modifier.padding(8.dp),
                          verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                          Box(
                            modifier = Modifier
                              .fillMaxWidth()
                              .aspectRatio(1f)
                              .clip(RoundedCornerShape(12.dp))
                              .background(accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                          ) {
                            AsyncImage(
                              model = previewUrl,
                              contentDescription = candidate.title,
                              contentScale = ContentScale.Crop,
                              modifier = Modifier.fillMaxSize()
                            )

                            // Provider pill top-left
                            Box(
                              modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.66f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                              Text(
                                text = candidate.provider,
                                style = MaterialTheme.typography.labelSmall.copy(
                                  fontSize = 10.sp,
                                  fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                              )
                            }

                            // Quality badge top-right
                            Box(
                              modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.90f))
                                .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                              Text(
                                text = "${resPx}px",
                                style = MaterialTheme.typography.labelSmall.copy(
                                  fontSize = 10.sp,
                                  fontWeight = FontWeight.Bold
                                ),
                                color = Color.White
                              )
                            }

                            if (isApplying) {
                              Box(
                                modifier = Modifier
                                  .fillMaxSize()
                                  .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center
                              ) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp, modifier = Modifier.size(28.dp))
                              }
                            } else if (isApplied) {
                              Box(
                                modifier = Modifier
                                  .align(Alignment.BottomEnd)
                                  .padding(6.dp)
                                  .clip(CircleShape)
                                  .background(Color(0xFF10B981))
                                  .padding(horizontal = 8.dp, vertical = 4.dp)
                              ) {
                                Text(
                                  text = stringResource(id = R.string.cover_finder_applied_badge),
                                  style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                  ),
                                  color = Color.White
                                )
                              }
                            }
                          }

                          Text(
                            text = candidate.title.ifBlank { activeFocusedSong.title },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                          )
                          Text(
                            text = buildString {
                              append(candidate.artist.ifBlank { activeFocusedSong.artist })
                              if (candidate.album.isNotBlank()) {
                                append(" · ")
                                append(candidate.album)
                              }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                          )
                        }
                      }
                    }
                    if (rowItems.size == 1) {
                      Spacer(modifier = Modifier.weight(1f))
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}
