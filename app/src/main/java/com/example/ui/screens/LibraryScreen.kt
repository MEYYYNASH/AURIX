package com.example.ui.screens

import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.*
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.theme.LocalAurixDesktopStageActive
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.glass.aurixLiquidTouch
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.chrisbanes.haze.hazeChild
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LibraryCleanerEngine
import com.example.data.LibraryScanReport
import com.example.model.APP_ICON_ARTWORK
import com.example.model.AlbumInfo
import com.example.model.Song
import com.example.model.computeAlbumId
import com.example.recommendation.TrackMetadataClassifier
import androidx.compose.material.icons.rounded.Sync
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal const val GENRE_FILTER_ALL = "ALL"

internal val CANONICAL_LIBRARY_GENRES = listOf(
  "Pop",
  "Lo-fi",
  "Phonk",
  "R&B",
  "Hip-Hop",
  "Electronic",
  "Indie",
  "Rock",
  "Instrumental"
)

internal fun resolveLibraryTrackGenre(song: Song): String {
  val raw = song.genre.trim().ifBlank { TrackMetadataClassifier.enrich(song).genre.trim() }
  val lower = raw.lowercase(Locale.ROOT)
  return when {
    lower.contains("lo-fi") || lower.contains("lofi") || lower.contains("chillhop") || lower.contains("ambient") -> "Lo-fi"
    lower.contains("phonk") || lower.contains("drift") || lower.contains("montagem") -> "Phonk"
    lower.contains("r&b") || lower.contains("rnb") || lower.contains("soul") -> "R&B"
    lower.contains("hip-hop") || lower.contains("hip hop") || lower.contains("rap") || lower.contains("drill") -> "Hip-Hop"
    lower.contains("electronic") || lower.contains("edm") || lower.contains("dance") || lower.contains("house") || lower.contains("techno") -> "Electronic"
    lower.contains("indie") || lower.contains("acoustic") || lower.contains("folk") -> "Indie"
    lower.contains("rock") || lower.contains("metal") || lower.contains("punk") || lower.contains("alternative") -> "Rock"
    lower.contains("instrumental") || lower.contains("classical") || lower.contains("jazz") || lower.contains("piano") -> "Instrumental"
    lower.contains("pop") -> "Pop"
    raw.isNotBlank() -> raw.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
    else -> "Pop"
  }
}

internal fun libraryGenreTagKey(genre: String): String {
  return genre.trim()
    .lowercase(Locale.ROOT)
    .replace(Regex("[^a-z0-9]+"), "_")
    .trim('_')
    .ifBlank { "other" }
}

internal fun libraryGenreIcon(genre: String): ImageVector {
  return when (genre.lowercase(Locale.ROOT)) {
    "all" -> Icons.Rounded.LibraryMusic
    "pop" -> Icons.Rounded.AutoAwesome
    "lo-fi", "lofi" -> Icons.Rounded.Headphones
    "phonk" -> Icons.Rounded.Bolt
    "r&b", "rnb" -> Icons.Rounded.NightlightRound
    "hip-hop", "hip hop" -> Icons.Rounded.GraphicEq
    "electronic" -> Icons.Rounded.Album
    "indie" -> Icons.Rounded.MusicNote
    "rock" -> Icons.Rounded.Whatshot
    "instrumental" -> Icons.Rounded.Piano
    else -> Icons.Rounded.MusicNote
  }
}

@Composable
fun LibraryScreen(
  localSongs: List<Song>,
  favorites: List<Song>,
  recentlyPlayed: List<Song>,
  albums: List<AlbumInfo> = emptyList(),
  allAvailableSongs: List<Song> = emptyList(),
  currentSong: Song?,
  isPlaying: Boolean,
  darkTheme: Boolean = false,
  reducedMotion: Boolean,
  verifiedLyricsIds: Set<String> = emptySet(),
  selectedTab: Int = 0,
  onTabSelected: (Int) -> Unit = {},
  onCheckLyrics: (Song) -> Unit = {},
  onAddLocalSong: (Uri) -> Unit,
  onAddLocalSongs: ((List<Uri>) -> Unit)? = null,
  onCustomizeSongPhoto: (String, Uri) -> Unit,
  onDeleteLocalSong: (Song) -> Unit = {},
  onRemoveRecentSong: (Song) -> Unit = {},
  onClearRecentHistory: () -> Unit = {},
  onOpenInsights: () -> Unit = {},
  onAlbumClick: (AlbumInfo) -> Unit = {},
  onCreateAlbum: (title: String, artist: String, year: String) -> Unit = { _, _, _ -> },
  onAddSongsToAlbum: (AlbumInfo, List<Song>) -> Unit = { _, _ -> },
  onImportAudioToAlbum: (List<Uri>, AlbumInfo) -> Unit = { _, _ -> },
  onDeleteAlbum: (AlbumInfo, Boolean) -> Unit = { _, _ -> },
  onAddSongToAlbumClick: ((Song) -> Unit)? = null,
  onCreateSheetVisibilityChanged: (Boolean) -> Unit = {},
  recentSearches: List<String> = emptyList(),
  onRecordRecentSearch: (String) -> Unit = {},
  onRemoveRecentSearch: (String) -> Unit = {},
  onClearRecentSearches: () -> Unit = {},
  autoLibraryCleanerEnabled: Boolean = true,
  onToggleAutoLibraryCleaner: (Boolean) -> Unit = {},
  onRunLibraryCleaner: (LibraryScanReport) -> Unit = {},
  onOpenSpotifyOrLinkImporter: (() -> Unit)? = null,
  onOpenStudioHub: () -> Unit = {},
  isFindingLocalCovers: Boolean = false,
  localCoverSearchProgress: Pair<Int, Int>? = null,
  onFindMissingLocalCovers: () -> Unit = {},
  onPlaySongWithQueue: ((Song, List<Song>) -> Unit)? = null,
  onPlayNextBatch: (List<Song>) -> Unit = {},
  onFavoriteBatch: (List<Song>) -> Unit = {},
  onRemoveBatch: (List<Song>) -> Unit = {},
  onSongClick: (Song) -> Unit,
  onFavoriteClick: (Song) -> Unit
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val haptic = LocalHapticFeedback.current
  val isInspection = LocalInspectionMode.current
  val systemAnimatorScale = remember(context, isInspection) {
    if (isInspection) 1f
    else runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
      )
    }.getOrDefault(1f)
  }
  val effectiveReducedMotion = reducedMotion || systemAnimatorScale <= 0f
  val coroutineScope = rememberCoroutineScope()

  var librarySearchQuery by rememberSaveable { mutableStateOf("") }
  var isSearchFocused by remember { mutableStateOf(false) }

  var pendingPhotoSongId by remember { mutableStateOf<String?>(null) }
  var songPendingDelete by remember { mutableStateOf<Song?>(null) }
  var showCreateAlbumDialog by remember { mutableStateOf(false) }
  var showLibraryCleanerSheet by remember { mutableStateOf(false) }
  var multiSelectMode by remember { mutableStateOf(false) }
  var selectedSongIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  var selectedAlbumIds by remember { mutableStateOf<Set<String>>(emptySet()) }
  var showBatchAlbumPicker by remember { mutableStateOf(false) }
  var showLibraryToolsMenu by remember { mutableStateOf(false) }
  val isDesktopStage = LocalAurixDesktopStageActive.current
  val coverlessLocalCount = remember(localSongs) {
    localSongs.count { it.artworkUrl.isBlank() || it.artworkUrl == APP_ICON_ARTWORK }
  }
  LaunchedEffect(selectedTab) {
    if (multiSelectMode) {
      multiSelectMode = false
      selectedSongIds = emptySet()
      selectedAlbumIds = emptySet()
    }
  }
  var createBackdropFactor by remember { mutableFloatStateOf(0f) }
  var flyingCoverPayload by remember { mutableStateOf<FlyingAlbumCoverPayload?>(null) }
  var pulsingAlbumId by remember { mutableStateOf<String?>(null) }
  val albumCoverBoundsMap = remember { mutableStateMapOf<String, Rect>() }

  // Orbi "Syncing your library..." & skeleton shimmer state (shown during refresh, import, and tab sync)
  var isSyncingLibrary by remember { mutableStateOf(false) }
  var syncStatusOutcome by remember { mutableStateOf<OrbiStatusOutcome?>(null) }
  var syncTriggerCounter by remember { mutableIntStateOf(0) }

  fun triggerLibrarySync(customDurationMs: Long = 680L) {
    syncTriggerCounter += 1
    val token = syncTriggerCounter
    coroutineScope.launch {
      isSyncingLibrary = true
      syncStatusOutcome = OrbiStatusOutcome.Loading
      delay(if (effectiveReducedMotion) 90L else customDurationMs)
      if (syncTriggerCounter == token) {
        isSyncingLibrary = false
        val totalTracks = localSongs.size + favorites.size
        val summaryMsg = if (albums.isNotEmpty() || totalTracks > 0) {
          "Library synced · ${albums.size} albums · ${localSongs.size} songs"
        } else {
          "Library up to date"
        }
        syncStatusOutcome = OrbiStatusOutcome.Success(summaryMsg)
        delay(if (effectiveReducedMotion) 250L else 1700L)
        if (syncTriggerCounter == token) {
          syncStatusOutcome = null
        }
      }
    }
  }

  LaunchedEffect(showCreateAlbumDialog) {
    onCreateSheetVisibilityChanged(showCreateAlbumDialog)
  }
  androidx.compose.runtime.DisposableEffect(Unit) {
    onDispose {
      onCreateSheetVisibilityChanged(false)
    }
  }

  var albumPendingHoldOptions by remember { mutableStateOf<AlbumInfo?>(null) }
  var albumPendingDelete by remember { mutableStateOf<AlbumInfo?>(null) }
  var albumPendingAddSongs by remember { mutableStateOf<AlbumInfo?>(null) }

  val animatedBackdropFactor by animateFloatAsState(
    targetValue = if (showCreateAlbumDialog) createBackdropFactor else 0f,
    animationSpec = if (effectiveReducedMotion) snap() else tween(
      durationMillis = 320,
      easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
    ),
    label = "library_backdrop_factor"
  )

  val audioLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
    if (uris.isNotEmpty()) {
      triggerLibrarySync(560L)
      val batchHandler = onAddLocalSongs
      if (batchHandler != null) {
        batchHandler(uris)
      } else {
        uris.forEach { onAddLocalSong(it) }
      }
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { imageUri ->
    val targetId = pendingPhotoSongId
    pendingPhotoSongId = null
    if (imageUri != null && targetId != null) {
      onCustomizeSongPhoto(targetId, imageUri)
    }
  }

  val backdropScale = lerp(1f, 0.93f, animatedBackdropFactor)
  val backdropCorner = lerp(0f, 26f, animatedBackdropFactor).dp
  val backdropBlur = if (!effectiveReducedMotion && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
    (animatedBackdropFactor * 10f).dp
  } else {
    0.dp
  }

  var rootTopPx by remember { mutableFloatStateOf(0f) }
  var toolsAnchorBottomPx by remember { mutableFloatStateOf(0f) }
  val quickReport: LibraryScanReport? = remember(localSongs, selectedTab) {
    if (selectedTab == 0) LibraryCleanerEngine.scanLibrary(localSongs) else null
  }
  val cleanerIssueCount = quickReport?.let { it.missingFileTracks.size + it.duplicateTracks.size } ?: 0

  Box(
    modifier = Modifier
      .fillMaxSize()
      .onGloballyPositioned { rootTopPx = it.positionInRoot().y }
  ) {
  Column(
    modifier = Modifier
      .fillMaxSize()
      .scale(backdropScale)
      .then(if (backdropCorner > 0.5.dp) Modifier.clip(RoundedCornerShape(backdropCorner)) else Modifier)
      .then(if (backdropBlur > 0.2.dp) Modifier.blur(backdropBlur) else Modifier)
      .padding(horizontal = 16.dp)
      .then(if (isDesktopStage) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars)),
  ) {
    Spacer(modifier = Modifier.height(if (isDesktopStage) 8.dp else 14.dp))
    // Tier 1: Clean Minimal Header (Title + Subtitle on left, compact Tools + Sync + Primary CTA on right — never squeezes title)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .padding(end = 8.dp)
      ) {
        Text(
          text = stringResource(id = R.string.library_title),
          style = MaterialTheme.typography.displayLarge.copy(
            fontSize = 30.sp,
            lineHeight = 34.sp,
            fontWeight = FontWeight.ExtraBold
          ),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = stringResource(id = R.string.library_subtitle),
          style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Show compact orange Done pill only while Multi-Select Mode is active (keeps header spacious otherwise)
        if (multiSelectMode && selectedTab in 0..3) {
          val orangeTint = Color(0xFFFFB27A)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .defaultMinSize(minWidth = 68.dp)
              .height(40.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = AurixCrystalTone.TINTED,
                tintColor = orangeTint,
                pressedScale = 0.95f,
                onClick = {
                  multiSelectMode = false
                  selectedSongIds = emptySet()
                  selectedAlbumIds = emptySet()
                }
              )
              .testTag("library_multiselect_toggle_button")
          ) {
            Text(
              text = stringResource(id = R.string.playlist_done_selecting),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = if (darkTheme) orangeTint else Color(0xFFC2410C),
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 12.dp)
            )
          }
        }

        // Compact Tools / Filter menu button (opens in-screen Crystal Liquid Glass Popover)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .onGloballyPositioned { coords ->
              toolsAnchorBottomPx = coords.positionInRoot().y + coords.size.height
            }
            .aurixCrystalGlassButton(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = if (showLibraryToolsMenu || cleanerIssueCount > 0 || multiSelectMode) {
                AurixCrystalTone.TINTED
              } else {
                AurixCrystalTone.NEUTRAL
              },
              pressedScale = 0.95f,
              onClick = { showLibraryToolsMenu = !showLibraryToolsMenu }
            )
            .testTag("library_tools_menu_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = "Library tools",
            tint = if (showLibraryToolsMenu || cleanerIssueCount > 0 || multiSelectMode) {
              MaterialTheme.colorScheme.primary
            } else {
              MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.size(18.dp)
          )
          if (cleanerIssueCount > 0) {
            Box(
              modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 7.dp, end = 7.dp)
                .size(7.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary)
            )
          }
        }

        // Circular Sync / Refresh button (Crystal Liquid Glass)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .aurixCrystalGlassButton(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = AurixCrystalTone.NEUTRAL,
              pressedScale = 0.90f,
              onClick = { triggerLibrarySync(720L) }
            )
            .testTag("library_sync_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Sync library",
            tint = if (isSyncingLibrary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp)
          )
        }

        // Single primary contextual action button (Milky Pearl Crystal Glass matching Library screenshot)
        when {
          selectedTab == 0 -> {
            val ctaInk = Color(0xFF0F172A)
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.MILKY_PEARL,
                  pressedScale = 0.93f,
                  onClick = { audioLauncher.launch(arrayOf("audio/*")) }
                )
                .testTag("library_add_local_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  Icons.Rounded.Add,
                  contentDescription = null,
                  tint = ctaInk,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = stringResource(id = R.string.library_add_local_short),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = ctaInk,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
          selectedTab == 3 -> {
            val ctaInk = Color(0xFF0F172A)
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.MILKY_PEARL,
                  pressedScale = 0.93f,
                  onClick = { showCreateAlbumDialog = true }
                )
                .testTag("library_create_album_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  Icons.Rounded.Add,
                  contentDescription = null,
                  tint = ctaInk,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = stringResource(id = R.string.album_new_button),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                  color = ctaInk,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
          selectedTab == 2 && recentlyPlayed.isNotEmpty() -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(40.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.TINTED,
                  tintColor = MaterialTheme.colorScheme.error,
                  pressedScale = 0.93f,
                  onClick = onClearRecentHistory
                )
                .testTag("library_clear_recent_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Icon(
                  Icons.Rounded.DeleteSweep,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(16.dp)
                )
                Text(
                  stringResource(id = R.string.library_clear),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.error,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Library Search Bar (Crystal Liquid Glass pill)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixCrystalGlass(
          shape = CircleShape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          isFocused = isSearchFocused
        )
        .testTag("library_search_bar_container")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 56.dp)
          .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(11.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Search,
          contentDescription = null,
          tint = if (isSearchFocused || librarySearchQuery.isNotBlank()) {
            MaterialTheme.colorScheme.primary
          } else {
            MaterialTheme.colorScheme.onSurfaceVariant
          },
          modifier = Modifier.size(19.dp)
        )

        Box(
          modifier = Modifier.weight(1f),
          contentAlignment = Alignment.CenterStart
        ) {
          if (librarySearchQuery.isEmpty()) {
            Text(
              text = stringResource(id = R.string.library_search_placeholder),
              style = MaterialTheme.typography.bodyMedium.copy(fontSize = 16.sp, fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          BasicTextField(
            value = librarySearchQuery,
            onValueChange = { librarySearchQuery = it },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(
              fontSize = 16.sp,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(
              onSearch = {
                val trimmed = librarySearchQuery.trim()
                if (trimmed.isNotEmpty()) {
                  onRecordRecentSearch(trimmed)
                }
                isSearchFocused = false
                focusManager.clearFocus()
              }
            ),
            modifier = Modifier
              .fillMaxWidth()
              .onFocusChanged { focusState ->
                if ( isSearchFocused && !focusState.isFocused ) {
                  val trimmed = librarySearchQuery.trim()
                  if (trimmed.isNotEmpty()) {
                    onRecordRecentSearch(trimmed)
                  }
                }
                isSearchFocused = focusState.isFocused
              }
              .testTag("library_search_input")
          )
        }

        if (librarySearchQuery.isNotEmpty() || isSearchFocused) {
          val clearSearchInteraction = remember { MutableInteractionSource() }
          IconButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              val trimmed = librarySearchQuery.trim()
              if (trimmed.isNotEmpty()) {
                librarySearchQuery = ""
              } else {
                isSearchFocused = false
                focusManager.clearFocus()
              }
            },
            interactionSource = clearSearchInteraction,
            modifier = Modifier
              .aurixLiquidTouch(
                interactionSource = clearSearchInteraction,
                pressedScale = 0.86f,
                glowShape = CircleShape
              )
              .testTag("library_search_clear_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.library_search_clear_cd),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(16.dp)
            )
          }
        }
      }
    }

    val lastFiveRecentSearches = remember(recentSearches) {
      recentSearches.take(com.example.data.PreferencesManager.MAX_LIBRARY_RECENT_SEARCHES)
    }

    AnimatedVisibility(
      visible = isSearchFocused,
      enter = if (effectiveReducedMotion) fadeIn(snap()) else expandVertically(tween(220)) + fadeIn(tween(180)),
      exit = if (effectiveReducedMotion) fadeOut(snap()) else shrinkVertically(tween(180)) + fadeOut(tween(140))
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 6.dp)
          .aurixCrystalGlass(
            shape = RoundedCornerShape(22.dp),
            darkTheme = darkTheme,
            tone = AurixCrystalTone.NEUTRAL,
            cornerRadiusHint = 22.dp
          )
          .testTag("library_recent_searches_section")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp)
              )
              Text(
                text = "${stringResource(id = R.string.library_recent_searches_title)} (${lastFiveRecentSearches.size}/5)",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
            }

            if (lastFiveRecentSearches.isNotEmpty()) {
              val clearRecentsInteraction = remember { MutableInteractionSource() }
              Text(
                text = stringResource(id = R.string.library_recent_searches_clear),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                  .aurixLiquidTouch(
                    interactionSource = clearRecentsInteraction,
                    pressedScale = 0.92f,
                    glowShape = RoundedCornerShape(8.dp)
                  )
                  .clip(RoundedCornerShape(8.dp))
                  .clickable(
                    interactionSource = clearRecentsInteraction,
                    indication = LocalIndication.current
                  ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClearRecentSearches()
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp)
                  .testTag("library_recent_searches_clear_button")
              )
            }
          }

          if (lastFiveRecentSearches.isEmpty()) {
            Text(
              text = stringResource(id = R.string.library_recent_searches_empty),
              style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier
                .padding(vertical = 4.dp, horizontal = 2.dp)
                .testTag("library_recent_searches_empty_text")
            )
          } else {
            lastFiveRecentSearches.forEachIndexed { index, recentItem ->
              val recentRowInteraction = remember(recentItem) { MutableInteractionSource() }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .aurixLiquidTouch(
                    interactionSource = recentRowInteraction,
                    pressedScale = 0.974f,
                    hoveredScale = 1.012f,
                    glowShape = RoundedCornerShape(12.dp),
                    touchGlowAlpha = 0.10f
                  )
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(
                    interactionSource = recentRowInteraction,
                    indication = LocalIndication.current
                  ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    librarySearchQuery = recentItem
                    onRecordRecentSearch(recentItem)
                    isSearchFocused = false
                    focusManager.clearFocus()
                  }
                  .padding(horizontal = 8.dp, vertical = 6.dp)
                  .testTag("library_recent_search_item_$index"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Row(
                  modifier = Modifier.weight(1f),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                  )
                  Text(
                    text = recentItem,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontSize = 13.sp,
                      fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.NorthWest,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(14.dp)
                  )
                  IconButton(
                    onClick = { onRemoveRecentSearch(recentItem) },
                    modifier = Modifier.testTag("library_recent_search_remove_$index")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(id = R.string.library_recent_search_remove_cd),
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(14.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    val liquidGlass = LocalAurixLiquidGlass.current
    val opacityScale = (liquidGlass.surfaceOpacity / 0.30f).coerceIn(0.25f, 2.2f)
    val tabOptions = listOf(
      SegOption(
        label = stringResource(id = R.string.library_tab_my_songs),
        testTag = "library_tab_songs"
      ),
      SegOption(
        label = stringResource(id = R.string.library_tab_favorites),
        testTag = "library_tab_favorites"
      ),
      SegOption(
        label = stringResource(id = R.string.library_tab_recent),
        testTag = "library_tab_recent"
      ),
      SegOption(
        label = stringResource(id = R.string.library_tab_albums),
        testTag = "library_tab_albums"
      ),
      SegOption(
        label = stringResource(id = R.string.library_tab_artists),
        testTag = "library_tab_artists"
      ),
      SegOption(
        label = stringResource(id = R.string.library_tab_folders),
        testTag = "library_tab_folders"
      )
    )
    val tabsListState = rememberLazyListState()
    LaunchedEffect(selectedTab) {
      val idx = selectedTab.coerceIn(0, tabOptions.lastIndex)
      if (!effectiveReducedMotion) {
        tabsListState.animateScrollToItem((idx - 1).coerceAtLeast(0))
      } else {
        tabsListState.scrollToItem((idx - 1).coerceAtLeast(0))
      }
    }

    val borderScale = opacityScale.coerceIn(0.55f, 1.35f)
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .aurixCrystalGlass(
          shape = CircleShape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL
        )
    ) {
      LazyRow(
        state = tabsListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        itemsIndexed(tabOptions) { idx, option ->
          val isSelected = selectedTab.coerceIn(0, tabOptions.lastIndex) == idx
          val selectionProgress by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0f,
            animationSpec = if (effectiveReducedMotion) {
              snap()
            } else {
              spring(dampingRatio = 0.68f, stiffness = 460f)
            },
            label = "library_tab_sel_progress_$idx"
          )
          val p = selectionProgress.coerceIn(0f, 1f)
          val pillBgBrush = if (p > 0.01f) {
            Brush.verticalGradient(
              colors = if (darkTheme) {
                listOf(
                  Color.White.copy(alpha = ((0.24f * opacityScale).coerceIn(0.12f, 0.48f)) * p),
                  Color.White.copy(alpha = ((0.14f * opacityScale).coerceIn(0.06f, 0.34f)) * p)
                )
              } else {
                listOf(
                  Color.White.copy(alpha = ((0.96f * borderScale).coerceIn(0.52f, 1.0f)) * p),
                  Color(0xFFEEF3FF).copy(alpha = ((0.86f * borderScale).coerceIn(0.42f, 0.96f)) * p)
                )
              }
            )
          } else {
            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
          }
          val pillBorderBrush = if (p > 0.01f) {
            Brush.verticalGradient(
              listOf(
                Color.White.copy(alpha = (((if (darkTheme) 0.50f else 1.0f) * borderScale).coerceIn(0.24f, 1.0f)) * p),
                Color.White.copy(alpha = (((if (darkTheme) 0.18f else 0.48f) * borderScale).coerceIn(0.10f, 0.72f)) * p)
              )
            )
          } else {
            Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
          }
          val tabTextColor by animateColorAsState(
            targetValue = if (isSelected) {
              MaterialTheme.colorScheme.onSurface
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (darkTheme) 0.85f else 0.90f)
            },
            animationSpec = if (effectiveReducedMotion) snap() else tween(durationMillis = 180),
            label = "library_tab_text_color_$idx"
          )
          val tabInteraction = remember(idx) { MutableInteractionSource() }

          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .fillMaxHeight()
              .aurixLiquidTouch(
                interactionSource = tabInteraction,
                pressedScale = 0.92f,
                hoveredScale = 1.03f,
                glowShape = CircleShape,
                touchGlowAlpha = 0.14f
              )
              .clip(CircleShape)
              .background(pillBgBrush)
              .border(if (p > 0.01f) 1.dp else 0.dp, pillBorderBrush, CircleShape)
              .clickable(
                interactionSource = tabInteraction,
                indication = LocalIndication.current,
                role = Role.Tab
              ) {
                if (idx != selectedTab) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onTabSelected(idx)
                }
              }
              .padding(horizontal = 15.dp)
              .then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = option.label,
              style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 13.sp,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
              ),
              color = tabTextColor,
              maxLines = 1,
              softWrap = false
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.height(10.dp))

    // Inline Orbi status row when syncing or showing completion outcome
    val activeOutcome = syncStatusOutcome
    if (!isSyncingLibrary && activeOutcome != null) {
      StatusRow(
        text = "Syncing your library",
        runner = OrbiRunner.SyncUp,
        outcome = activeOutcome,
        reducedMotion = effectiveReducedMotion,
        modifier = Modifier.padding(bottom = 6.dp)
      )
    }

    if (!isSyncingLibrary && isFindingLocalCovers) {
      val progressPair = localCoverSearchProgress
      val doneCount = progressPair?.first ?: 0
      val totalCount = (progressPair?.second ?: 1).coerceAtLeast(1)
      val fraction = (doneCount.toFloat() / totalCount.toFloat()).coerceIn(0f, 1f)
      val primaryAccent = MaterialTheme.colorScheme.primary
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(bottom = 8.dp)
          .aurixCrystalGlass(
            shape = RoundedCornerShape(18.dp),
            darkTheme = darkTheme,
            tone = AurixCrystalTone.NEUTRAL,
            cornerRadiusHint = 18.dp
          )
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("library_finding_covers_banner"),
        verticalArrangement = Arrangement.spacedBy(7.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CircularProgressIndicator(
            strokeWidth = 2.dp,
            color = primaryAccent,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(id = R.string.library_find_covers_action),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
          )
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .clip(CircleShape)
              .background(primaryAccent.copy(alpha = if (darkTheme) 0.22f else 0.14f))
              .border(0.8.dp, primaryAccent.copy(alpha = 0.36f), CircleShape)
              .padding(horizontal = 9.dp, vertical = 3.dp)
          ) {
            Text(
              text = "$doneCount/$totalCount",
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp
              ),
              color = if (darkTheme) Color.White else primaryAccent,
              maxLines = 1,
              softWrap = false
            )
          }
        }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(CircleShape)
            .background(
              if (darkTheme) Color.White.copy(alpha = 0.10f)
              else Color(0xFF0F172A).copy(alpha = 0.08f)
            )
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(fraction.coerceAtLeast(0.03f))
              .fillMaxHeight()
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(
                  listOf(
                    primaryAccent,
                    androidx.compose.ui.graphics.lerp(primaryAccent, Color.White, 0.32f)
                  )
                )
              )
          )
        }
      }
    }

    if (isSyncingLibrary) {
      // Full Orbi "Syncing your library..." + 3-column album skeleton + 4 track skeleton rows matching reference photo
      OrbiDataLoadingScreen(
        statusText = "Syncing your library",
        runner = OrbiRunner.SyncUp,
        outcome = OrbiStatusOutcome.Loading,
        showHeaderSkeleton = false,
        reducedMotion = effectiveReducedMotion,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(top = 2.dp)
      )
    } else {
      AnimatedContent(
        targetState = selectedTab,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        transitionSpec = {
          if (reducedMotion) {
            fadeIn(snap()) togetherWith fadeOut(snap())
          } else {
            val ease = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1.0f)
            val forward = targetState >= initialState
            (fadeIn(tween(240, easing = ease)) +
              slideInHorizontally(tween(260, easing = ease)) { w -> if (forward) w / 10 else -w / 10 }) togetherWith
              (fadeOut(tween(170)) +
                slideOutHorizontally(tween(220, easing = ease)) { w -> if (forward) -w / 14 else w / 14 })
          }
        },
        label = "library_tab_content"
      ) { activeTab ->
        val normalizedSearchQuery = librarySearchQuery.trim()
        val displayAlbums = remember(albums, normalizedSearchQuery) {
          if (normalizedSearchQuery.isEmpty()) {
            albums
          } else {
            albums.filter { album ->
              album.title.contains(normalizedSearchQuery, ignoreCase = true) ||
                album.artist.contains(normalizedSearchQuery, ignoreCase = true) ||
                album.year.contains(normalizedSearchQuery, ignoreCase = true) ||
                album.tracks.any { track ->
                  track.title.contains(normalizedSearchQuery, ignoreCase = true) ||
                    track.artist.contains(normalizedSearchQuery, ignoreCase = true)
                }
            }
          }
        }
        val handleAlbumClickWithSearchRecord: (AlbumInfo) -> Unit = { album ->
          if (normalizedSearchQuery.isNotEmpty()) {
            onRecordRecentSearch(normalizedSearchQuery)
          }
          onAlbumClick(album)
        }
        val handleSongClickWithSearchRecord: (Song) -> Unit = { song ->
          if (normalizedSearchQuery.isNotEmpty()) {
            onRecordRecentSearch(normalizedSearchQuery)
          }
          onSongClick(song)
        }

        val allLibraryTracks = remember(localSongs, favorites, recentlyPlayed, normalizedSearchQuery) {
          val merged = (localSongs + favorites + recentlyPlayed).distinctBy { it.id }
          if (normalizedSearchQuery.isEmpty()) merged
          else merged.filter {
            it.title.contains(normalizedSearchQuery, ignoreCase = true) ||
              it.artist.contains(normalizedSearchQuery, ignoreCase = true)
          }
        }

        if (activeTab == 4) {
          LibraryArtistsBrowser(
            songs = allLibraryTracks,
            currentSongId = currentSong?.id,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            onPlaySong = { picked, queue ->
              onPlaySongWithQueue?.invoke(picked, queue) ?: handleSongClickWithSearchRecord(picked)
            },
            onFavoriteClick = onFavoriteClick,
            onMoreClick = { picked -> onAddSongToAlbumClick?.invoke(picked) },
            modifier = Modifier.fillMaxSize()
          )
        } else if (activeTab == 5) {
          LibraryFoldersBrowser(
            songs = allLibraryTracks,
            currentSongId = currentSong?.id,
            isPlaying = isPlaying,
            darkTheme = darkTheme,
            onPlaySong = { picked, queue ->
              onPlaySongWithQueue?.invoke(picked, queue) ?: handleSongClickWithSearchRecord(picked)
            },
            onFavoriteClick = onFavoriteClick,
            onMoreClick = { picked -> onAddSongToAlbumClick?.invoke(picked) },
            modifier = Modifier.fillMaxSize()
          )
        } else if (activeTab == 3) {
          if (albums.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 110.dp),
              contentAlignment = Alignment.Center
            ) {
              GlassCard(
                darkTheme = darkTheme,
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(56.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Album,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(28.dp)
                    )
                  }
                  Text(
                    text = stringResource(id = R.string.library_empty_albums_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = stringResource(id = R.string.library_empty_albums_sub),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                  )
                  Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Button(
                      onClick = { showCreateAlbumDialog = true },
                      shape = CircleShape,
                      modifier = Modifier.testTag("empty_create_album_button")
                    ) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(id = R.string.album_new_button), fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                      onClick = { audioLauncher.launch(arrayOf("audio/*")) },
                      shape = CircleShape
                    ) {
                      Text(stringResource(id = R.string.library_add_audio_file), fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }
          } else if (displayAlbums.isEmpty() && normalizedSearchQuery.isNotEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 110.dp),
              contentAlignment = Alignment.Center
            ) {
              GlassCard(
                darkTheme = darkTheme,
                cornerRadius = 26.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("library_search_empty_card")
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                  )
                  Text(
                    text = stringResource(id = R.string.library_search_no_matches_title, normalizedSearchQuery),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                  )
                  Text(
                    text = stringResource(id = R.string.library_search_no_matches_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                  )
                }
              }
            }
          } else {
            // 3-Column Frameless Album Grid + Selection Bar + "New album" card
            val gridEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
            val toggleAlbumSelection: (AlbumInfo) -> Unit = { album ->
              selectedAlbumIds = if (album.albumId in selectedAlbumIds) {
                selectedAlbumIds - album.albumId
              } else {
                selectedAlbumIds + album.albumId
              }
            }
            val selectedAlbums = remember(displayAlbums, selectedAlbumIds) {
              displayAlbums.filter { it.albumId in selectedAlbumIds }
            }
            val selectedAlbumTracks = remember(selectedAlbums) {
              selectedAlbums.flatMap { it.tracks }.distinctBy { it.id }
            }

            Box(modifier = Modifier.fillMaxSize()) {
              LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier
                  .fillMaxSize()
                  .testTag("library_album_grid"),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(
                  bottom = if (isDesktopStage) {
                    if (multiSelectMode) 110.dp else 24.dp
                  } else if (multiSelectMode) 250.dp else if (currentSong != null) 195.dp else 125.dp
                )
              ) {
                item(
                  key = "album_hold_tip",
                  span = { GridItemSpan(maxLineSpan) }
                ) {
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(12.dp))
                      .background(MaterialTheme.colorScheme.primary.copy(alpha = if (darkTheme) 0.12f else 0.08f))
                      .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.TouchApp,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(16.dp)
                    )
                    Text(
                      text = stringResource(id = R.string.album_hold_tip),
                      style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 16.sp
                      ),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                  }
                }
                items(
                  items = displayAlbums,
                  key = { it.albumId }
                ) { album ->
                  val isFlyingTarget = flyingCoverPayload?.albumId == album.albumId
                  val isAlbumSelected = album.albumId in selectedAlbumIds
                  LibraryAlbumGridCard(
                    album = album,
                    darkTheme = darkTheme,
                    reducedMotion = effectiveReducedMotion,
                    isHiddenForFlight = isFlyingTarget,
                    pulseRing = pulsingAlbumId == album.albumId,
                    multiSelectMode = multiSelectMode,
                    isSelected = isAlbumSelected,
                    onCoverBoundsMeasured = { rect -> albumCoverBoundsMap[album.albumId] = rect },
                    onPulseFinished = {
                      if (pulsingAlbumId == album.albumId) {
                        pulsingAlbumId = null
                      }
                    },
                    onClick = {
                      if (multiSelectMode) toggleAlbumSelection(album)
                      else handleAlbumClickWithSearchRecord(album)
                    },
                    onLongClick = {
                      if (!multiSelectMode) {
                        multiSelectMode = true
                        selectedAlbumIds = selectedAlbumIds + album.albumId
                      } else {
                        albumPendingHoldOptions = album
                      }
                    },
                    modifier = Modifier.animateItem(
                      fadeInSpec = if (effectiveReducedMotion) snap() else tween(260, easing = gridEase),
                      placementSpec = if (effectiveReducedMotion) snap() else tween(380, easing = gridEase),
                      fadeOutSpec = if (effectiveReducedMotion) snap() else tween(200)
                    )
                  )
                }
                item(key = "album_grid_new_card") {
                  LibraryNewAlbumSlotCard(
                    slotIndex = 0,
                    darkTheme = darkTheme,
                    onClick = { showCreateAlbumDialog = true }
                  )
                }
              }

              LibraryMultiSelectActionBar(
                visible = multiSelectMode,
                selectedCount = selectedAlbums.size,
                totalCount = displayAlbums.size,
                darkTheme = darkTheme,
                onSelectAllToggle = {
                  selectedAlbumIds = if (selectedAlbums.size >= displayAlbums.size) {
                    emptySet()
                  } else {
                    displayAlbums.map { it.albumId }.toSet()
                  }
                },
                onPlayNextBatch = {
                  if (selectedAlbumTracks.isNotEmpty()) onPlayNextBatch(selectedAlbumTracks)
                  multiSelectMode = false
                  selectedAlbumIds = emptySet()
                },
                onFavoriteBatch = {
                  if (selectedAlbumTracks.isNotEmpty()) onFavoriteBatch(selectedAlbumTracks)
                  multiSelectMode = false
                  selectedAlbumIds = emptySet()
                },
                onAddToAlbumBatch = {
                  showCreateAlbumDialog = true
                  multiSelectMode = false
                  selectedAlbumIds = emptySet()
                },
                onRemoveBatch = {
                  selectedAlbums.forEach { onDeleteAlbum(it, false) }
                  multiSelectMode = false
                  selectedAlbumIds = emptySet()
                },
                onCancel = {
                  multiSelectMode = false
                  selectedAlbumIds = emptySet()
                },
                modifier = Modifier
                  .align(Alignment.BottomCenter)
                  .padding(bottom = if (isDesktopStage) 20.dp else if (currentSong != null) 168.dp else 102.dp)
              )
            }
          }
        } else {
          val rawTabList = when (activeTab) {
            0 -> localSongs
            1 -> favorites
            else -> recentlyPlayed
          }
          val currentList = remember(rawTabList, normalizedSearchQuery) {
            if (normalizedSearchQuery.isEmpty()) {
              rawTabList
            } else {
              rawTabList.filter { song ->
                song.title.contains(normalizedSearchQuery, ignoreCase = true) ||
                  song.artist.contains(normalizedSearchQuery, ignoreCase = true) ||
                  resolveLibraryTrackGenre(song).contains(normalizedSearchQuery, ignoreCase = true)
              }
            }
          }

          var selectedGenre by rememberSaveable(activeTab) { mutableStateOf(GENRE_FILTER_ALL) }
          var groupByGenre by rememberSaveable(activeTab) { mutableStateOf(false) }

          val resolvedGenresBySong = remember(currentList) {
            currentList.map { song -> song to resolveLibraryTrackGenre(song) }
          }
          val genreCounts = remember(resolvedGenresBySong) {
            val counts = LinkedHashMap<String, Int>()
            resolvedGenresBySong.forEach { (_, genre) ->
              counts[genre] = (counts[genre] ?: 0) + 1
            }
            counts
          }
          val orderedGenres = remember(genreCounts) {
            val presentGenres = genreCounts.entries
              .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
              .map { it.key }
            val extras = CANONICAL_LIBRARY_GENRES.filter { it !in presentGenres }
            presentGenres + extras
          }
          val filteredPairs = remember(resolvedGenresBySong, selectedGenre) {
            if (selectedGenre == GENRE_FILTER_ALL) {
              resolvedGenresBySong
            } else {
              resolvedGenresBySong.filter { (_, genre) -> genre.equals(selectedGenre, ignoreCase = true) }
            }
          }
          val groupedPairs = remember(filteredPairs, groupByGenre) {
            if (!groupByGenre) {
              emptyList()
            } else {
              filteredPairs
                .groupBy({ it.second }, { it.first })
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, List<Song>>> { it.value.size }.thenBy { it.key })
                .map { it.key to it.value }
            }
          }

          if (rawTabList.isEmpty() && albums.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 110.dp),
              contentAlignment = Alignment.Center
            ) {
              GlassCard(
                darkTheme = darkTheme,
                cornerRadius = 26.dp,
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 28.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  val (emptyIcon, emptyTitle, emptyMsg) = when (activeTab) {
                    0 -> Triple(
                      Icons.Rounded.LibraryMusic,
                      stringResource(id = R.string.library_empty_local_title),
                      stringResource(id = R.string.library_empty_local_sub)
                    )
                    1 -> Triple(
                      Icons.Rounded.FavoriteBorder,
                      stringResource(id = R.string.library_empty_fav_title),
                      stringResource(id = R.string.library_empty_fav_sub)
                    )
                    else -> Triple(
                      Icons.Rounded.History,
                      stringResource(id = R.string.library_empty_recent_title),
                      stringResource(id = R.string.library_empty_recent_sub)
                    )
                  }

                  Box(
                    modifier = Modifier
                      .size(56.dp)
                      .clip(CircleShape)
                      .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = emptyIcon,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(28.dp)
                    )
                  }

                  Text(
                    text = emptyTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = emptyMsg,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                  )

                  if (activeTab == 0) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                      onClick = { audioLauncher.launch(arrayOf("audio/*")) },
                      shape = CircleShape
                    ) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(modifier = Modifier.width(6.dp))
                      Text(stringResource(id = R.string.library_add_audio_file), fontWeight = FontWeight.SemiBold)
                    }
                  }
                }
              }
            }
          } else if (normalizedSearchQuery.isNotEmpty() && currentList.isEmpty() && displayAlbums.isEmpty()) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .padding(bottom = 110.dp),
              contentAlignment = Alignment.Center
            ) {
              GlassCard(
                darkTheme = darkTheme,
                cornerRadius = 26.dp,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("library_search_empty_card")
              ) {
                Column(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 26.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                  )
                  Text(
                    text = stringResource(id = R.string.library_search_no_matches_title, normalizedSearchQuery),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                  )
                  Text(
                    text = stringResource(id = R.string.library_search_no_matches_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                  )
                }
              }
            }
          } else {
            Column(modifier = Modifier.fillMaxSize()) {
              if (currentList.isNotEmpty()) {
                LibraryGenreFilterBar(
                  totalCount = currentList.size,
                  orderedGenres = orderedGenres,
                  genreCounts = genreCounts,
                  selectedGenre = selectedGenre,
                  groupByGenre = groupByGenre,
                  filteredCount = filteredPairs.size,
                  darkTheme = darkTheme,
                  onSelectGenre = { chosen ->
                    selectedGenre = if (chosen == GENRE_FILTER_ALL || selectedGenre != chosen) {
                      chosen
                    } else {
                      GENRE_FILTER_ALL
                    }
                  },
                  onToggleGroupByGenre = { groupByGenre = !groupByGenre },
                  onPlayFilteredGenre = {
                    filteredPairs.firstOrNull()?.first?.let(handleSongClickWithSearchRecord)
                  },
                  onClearGenreFilter = { selectedGenre = GENRE_FILTER_ALL }
                )

                Spacer(modifier = Modifier.height(8.dp))
              }

              if (currentList.isNotEmpty() && filteredPairs.isEmpty()) {
                Box(
                  modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 110.dp),
                  contentAlignment = Alignment.Center
                ) {
                  GlassCard(
                    darkTheme = darkTheme,
                    cornerRadius = 26.dp,
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("library_genre_empty_card")
                  ) {
                    Column(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 26.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                      Box(
                        modifier = Modifier
                          .size(54.dp)
                          .clip(CircleShape)
                          .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                      ) {
                        Icon(
                          imageVector = libraryGenreIcon(selectedGenre),
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(26.dp)
                        )
                      }
                      Text(
                        text = stringResource(id = R.string.library_genre_empty_title, selectedGenre),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                        color = MaterialTheme.colorScheme.onSurface
                      )
                      Text(
                        text = stringResource(id = R.string.library_genre_empty_sub, selectedGenre),
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                      )
                      OutlinedButton(
                        onClick = { selectedGenre = GENRE_FILTER_ALL },
                        shape = CircleShape,
                        modifier = Modifier.testTag("library_reset_genre_filter_button")
                      ) {
                        Text(stringResource(id = R.string.library_genre_clear_filter), fontWeight = FontWeight.SemiBold)
                      }
                    }
                  }
                }
              } else {
                val songListState = rememberLazyListState()
                val visibleSongs = remember(filteredPairs) { filteredPairs.map { it.first } }
                val toggleSongSelection: (Song) -> Unit = { target ->
                  selectedSongIds = if (target.id in selectedSongIds) {
                    selectedSongIds - target.id
                  } else {
                    selectedSongIds + target.id
                  }
                }
                val selectedSongs = remember(visibleSongs, selectedSongIds) {
                  visibleSongs.filter { it.id in selectedSongIds }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                  LazyColumn(
                    state = songListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    contentPadding = PaddingValues(
                      end = if (!groupByGenre && visibleSongs.size >= 12) 26.dp else 0.dp,
                      bottom = if (isDesktopStage) {
                        if (multiSelectMode) 110.dp else 24.dp
                      } else if (multiSelectMode) 250.dp else if (currentSong != null) 195.dp else 125.dp
                    )
                  ) {
                    // Unified 3-Column Frameless Albums Row above the Track List (matching the reference photo)
                    item(key = "unified_3col_albums_showcase") {
                      LibraryUnifiedAlbumsRow(
                        albums = displayAlbums,
                        darkTheme = darkTheme,
                        reducedMotion = effectiveReducedMotion,
                        flyingAlbumId = flyingCoverPayload?.albumId,
                        pulsingAlbumId = pulsingAlbumId,
                        onCoverBoundsMeasured = { id, rect -> albumCoverBoundsMap[id] = rect },
                        onPulseFinished = { id ->
                          if (pulsingAlbumId == id) pulsingAlbumId = null
                        },
                        onAlbumClick = handleAlbumClickWithSearchRecord,
                        onAlbumLongClick = { albumPendingHoldOptions = it },
                        onCreateAlbumClick = { showCreateAlbumDialog = true },
                        onSeeAllAlbumsClick = { onTabSelected(3) },
                        modifier = Modifier.padding(bottom = 8.dp)
                      )
                    }

                    if (groupByGenre) {
                      groupedPairs.forEach { (genreName, genreSongs) ->
                        val genreKey = libraryGenreTagKey(genreName)
                        item(key = "genre_header_${activeTab}_$genreKey") {
                          LibraryGenreCategoryHeader(
                            genre = genreName,
                            trackCount = genreSongs.size,
                            isFocused = selectedGenre.equals(genreName, ignoreCase = true),
                            darkTheme = darkTheme,
                            onFilterToggle = {
                              selectedGenre = if (selectedGenre.equals(genreName, ignoreCase = true)) {
                                GENRE_FILTER_ALL
                              } else {
                                genreName
                              }
                            },
                            onPlayCategory = {
                              genreSongs.firstOrNull()?.let(handleSongClickWithSearchRecord)
                            },
                            modifier = Modifier.testTag("library_genre_header_$genreKey")
                          )
                        }
                        itemsIndexed(
                          items = genreSongs,
                          key = { idx, song -> "${activeTab}_grp_${genreKey}_${idx}_${song.id}_${song.artworkUrl}" }
                        ) { _, song ->
                          val isSelected = song.id in selectedSongIds
                          Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                          ) {
                            if (multiSelectMode) {
                              IconButton(
                                onClick = { toggleSongSelection(song) }
                              ) {
                                Icon(
                                  imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                  contentDescription = null,
                                  tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                  modifier = Modifier.size(21.dp)
                                )
                              }
                            }
                            Box(modifier = Modifier.weight(1f)) {
                              LibraryFramelessTrackRow(
                                song = song,
                                isPlaying = isPlaying,
                                isCurrent = currentSong?.id == song.id,
                                reducedMotion = reducedMotion,
                                darkTheme = darkTheme,
                                hasLyrics = song.id in verifiedLyricsIds,
                                genreBadge = genreName,
                                onGenreBadgeClick = {
                                  selectedGenre = if (selectedGenre.equals(genreName, ignoreCase = true)) {
                                    GENRE_FILTER_ALL
                                  } else {
                                    genreName
                                  }
                                },
                                onCheckLyrics = onCheckLyrics,
                                onSongClick = {
                                  if (multiSelectMode) toggleSongSelection(song)
                                  else handleSongClickWithSearchRecord(song)
                                },
                                onFavoriteClick = { onFavoriteClick(song) },
                                onAddToAlbumClick = onAddSongToAlbumClick?.let { callback -> { callback(song) } },
                                onEditPhotoClick = if (activeTab == 0) {
                                  {
                                    pendingPhotoSongId = song.id
                                    photoPickerLauncher.launch(
                                      PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                  }
                                } else {
                                  null
                                },
                                onDeleteClick = when (activeTab) {
                                  0 -> { { songPendingDelete = song } }
                                  1 -> { { onFavoriteClick(song) } }
                                  else -> { { onRemoveRecentSong(song) } }
                                }
                              )
                            }
                          }
                        }
                      }
                    } else {
                      itemsIndexed(
                        items = filteredPairs,
                        key = { idx, pair -> "${activeTab}_${idx}_${pair.first.id}_${pair.first.artworkUrl}" }
                      ) { _, (song, songGenre) ->
                        val isSelected = song.id in selectedSongIds
                        Row(
                          modifier = Modifier.fillMaxWidth(),
                          verticalAlignment = Alignment.CenterVertically
                        ) {
                          if (multiSelectMode) {
                            IconButton(
                              onClick = { toggleSongSelection(song) }
                            ) {
                              Icon(
                                imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                              )
                            }
                          }
                          Box(modifier = Modifier.weight(1f)) {
                            LibraryFramelessTrackRow(
                              song = song,
                              isPlaying = isPlaying,
                              isCurrent = currentSong?.id == song.id,
                              reducedMotion = reducedMotion,
                              darkTheme = darkTheme,
                              hasLyrics = song.id in verifiedLyricsIds,
                              genreBadge = songGenre,
                              onGenreBadgeClick = {
                                selectedGenre = if (selectedGenre.equals(songGenre, ignoreCase = true)) {
                                  GENRE_FILTER_ALL
                                } else {
                                  songGenre
                                }
                              },
                              onCheckLyrics = onCheckLyrics,
                              onSongClick = {
                                if (multiSelectMode) toggleSongSelection(song)
                                else handleSongClickWithSearchRecord(song)
                              },
                              onFavoriteClick = { onFavoriteClick(song) },
                              onAddToAlbumClick = onAddSongToAlbumClick?.let { callback -> { callback(song) } },
                              onEditPhotoClick = if (activeTab == 0) {
                                {
                                  pendingPhotoSongId = song.id
                                  photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                  )
                                }
                              } else {
                                null
                              },
                              onDeleteClick = when (activeTab) {
                                0 -> { { songPendingDelete = song } }
                                1 -> { { onFavoriteClick(song) } }
                                else -> { { onRemoveRecentSong(song) } }
                              }
                            )
                          }
                        }
                      }
                    }
                  }

                  // A-Z Alphabet Fast Scroller Rail on the right edge for long lists
                  if (!groupByGenre && visibleSongs.size >= 12) {
                    LibraryAlphabetFastScroller(
                      songs = visibleSongs,
                      listState = songListState,
                      darkTheme = darkTheme,
                      modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp, bottom = 120.dp)
                    )
                  }

                  // Floating Liquid Glass Multi-Select Batch Action Bar
                  LibraryMultiSelectActionBar(
                    visible = multiSelectMode,
                    selectedCount = selectedSongs.size,
                    totalCount = visibleSongs.size,
                    darkTheme = darkTheme,
                    onSelectAllToggle = {
                      selectedSongIds = if (selectedSongs.size >= visibleSongs.size) {
                        emptySet()
                      } else {
                        visibleSongs.map { it.id }.toSet()
                      }
                    },
                    onPlayNextBatch = {
                      onPlayNextBatch(selectedSongs)
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                    },
                    onFavoriteBatch = {
                      onFavoriteBatch(selectedSongs)
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                    },
                    onAddToAlbumBatch = {
                      if (albums.isNotEmpty()) {
                        showBatchAlbumPicker = true
                      } else {
                        showCreateAlbumDialog = true
                      }
                    },
                    onRemoveBatch = {
                      onRemoveBatch(selectedSongs)
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                    },
                    onCancel = {
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                    },
                    modifier = Modifier
                      .align(Alignment.BottomCenter)
                      .padding(bottom = if (isDesktopStage) 20.dp else if (currentSong != null) 168.dp else 102.dp)
                  )
                }

                if (showBatchAlbumPicker && selectedSongs.isNotEmpty()) {
                  AlertDialog(
                    onDismissRequest = { showBatchAlbumPicker = false },
                    title = {
                      Text(
                        text = stringResource(id = R.string.library_batch_pick_album_title, selectedSongs.size),
                        fontWeight = FontWeight.Bold
                      )
                    },
                    text = {
                      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        albums.forEach { targetAlbum ->
                          Surface(
                            onClick = {
                              onAddSongsToAlbum(targetAlbum, selectedSongs)
                              showBatchAlbumPicker = false
                              multiSelectMode = false
                              selectedSongIds = emptySet()
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f),
                            modifier = Modifier.fillMaxWidth()
                          ) {
                            Row(
                              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                              Icon(Icons.Rounded.Album, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                              Column(modifier = Modifier.weight(1f)) {
                                Text(targetAlbum.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(targetAlbum.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                              }
                            }
                          }
                        }
                      }
                    },
                    confirmButton = {
                      TextButton(onClick = { showBatchAlbumPicker = false }) {
                        Text(stringResource(id = R.string.cancel_label))
                      }
                    }
                  )
                }
              }
            }
          }
        }
      }
    }
  } // End scaled Library Column

  // Dimmed dark glass scrim when Create Album sheet is open
  if (animatedBackdropFactor > 0.01f) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF0A0810).copy(alpha = 0.64f * animatedBackdropFactor))
    )
  }

  // Layer 2: Redesigned Dark Glass Create Album Bottom Sheet
  if (showCreateAlbumDialog) {
    CreateAlbumBottomSheetOverlay(
      visible = showCreateAlbumDialog,
      reducedMotion = effectiveReducedMotion,
      hideInlineCoverForFlight = flyingCoverPayload != null,
      onBackdropProgressChanged = { createBackdropFactor = it },
      onDismiss = {
        showCreateAlbumDialog = false
        createBackdropFactor = 0f
      },
      onCommitAndFly = { title, artist, year, preset, coverRect ->
        val resolvedArtist = artist.ifBlank { "Unknown Artist" }
        val albumId = computeAlbumId(title, resolvedArtist)
        AlbumCoverPresetStore.savePreset(context, albumId, preset)
        onCreateAlbum(title, artist, year)
        if (selectedTab != 3) {
          onTabSelected(3)
        }
        if (coverRect != null && !effectiveReducedMotion) {
          flyingCoverPayload = FlyingAlbumCoverPayload(
            albumId = albumId,
            title = title,
            preset = preset,
            sourceRect = coverRect
          )
        } else {
          pulsingAlbumId = albumId
        }
      }
    )
  }

  // Layer 3: Shared-element lifted cover flying on a curve to its grid card
  flyingCoverPayload?.let { payload ->
    FlyingAlbumCoverOverlay(
      payload = payload,
      targetRect = albumCoverBoundsMap[payload.albumId],
      reducedMotion = effectiveReducedMotion,
      onFlightFinished = {
        flyingCoverPayload = null
        pulsingAlbumId = payload.albumId
      }
    )
  }

  // Layer 4: In-Screen Real-Blur Crystal Liquid Glass Tools Popover Menu
  LibraryToolsCrystalGlassPopover(
    visible = showLibraryToolsMenu,
    anchorTopOffsetPx = (toolsAnchorBottomPx - rootTopPx).toInt(),
    darkTheme = darkTheme,
    reducedMotion = effectiveReducedMotion,
    selectedTab = selectedTab,
    multiSelectMode = multiSelectMode,
    cleanerIssueCount = cleanerIssueCount,
    coverlessLocalCount = coverlessLocalCount,
    isFindingLocalCovers = isFindingLocalCovers,
    hasRecentlyPlayed = recentlyPlayed.isNotEmpty(),
    canOpenSpotifyImporter = onOpenSpotifyOrLinkImporter != null,
    onDismiss = { showLibraryToolsMenu = false },
    onOpenStudioHub = onOpenStudioHub,
    onToggleMultiSelect = {
      multiSelectMode = !multiSelectMode
      if (!multiSelectMode) {
        selectedSongIds = emptySet()
        selectedAlbumIds = emptySet()
      }
    },
    onOpenSpotifyOrLinkImporter = { onOpenSpotifyOrLinkImporter?.invoke() },
    onOpenLibraryCleaner = { showLibraryCleanerSheet = true },
    onFindMissingLocalCovers = onFindMissingLocalCovers,
    onOpenInsights = onOpenInsights
  )
  } // End root Box

  songPendingDelete?.let { target ->
    DeleteSongConfirmDialog(
      song = target,
      onDismiss = { songPendingDelete = null },
      onConfirm = {
        songPendingDelete = null
        onDeleteLocalSong(target)
      }
    )
  }

  albumPendingHoldOptions?.let { heldAlbum ->
    AlbumHoldOptionsSheet(
      album = heldAlbum,
      onDismiss = { albumPendingHoldOptions = null },
      onOpenAlbum = { onAlbumClick(heldAlbum) },
      onAddSongs = { albumPendingAddSongs = heldAlbum },
      onRequestDeleteAlbum = { albumPendingDelete = heldAlbum }
    )
  }

  albumPendingDelete?.let { deleteTarget ->
    DeleteAlbumConfirmDialog(
      album = deleteTarget,
      onDismiss = { albumPendingDelete = null },
      onConfirm = { alsoDeleteLocal ->
        albumPendingDelete = null
        onDeleteAlbum(deleteTarget, alsoDeleteLocal)
      }
    )
  }

  albumPendingAddSongs?.let { targetAlbum ->
    AddSongsToAlbumSheet(
      album = targetAlbum,
      availableSongs = allAvailableSongs,
      onDismiss = { albumPendingAddSongs = null },
      onAddSongs = { chosen -> onAddSongsToAlbum(targetAlbum, chosen) },
      onImportAudioFiles = { uris -> onImportAudioToAlbum(uris, targetAlbum) }
    )
  }

  if (showLibraryCleanerSheet) {
    LibraryCleanerSheet(
      localSongs = localSongs,
      autoCleanEnabled = autoLibraryCleanerEnabled,
      accentColor = MaterialTheme.colorScheme.primary,
      onToggleAutoClean = onToggleAutoLibraryCleaner,
      onRunCleanNow = { report: LibraryScanReport ->
        onRunLibraryCleaner(report)
      },
      onDismiss = { showLibraryCleanerSheet = false }
    )
  }
}

/**
 * Unified 3-Column Frameless Albums Row displayed directly above the track list in the Library screen,
 * matching the 3 side-by-side album cards in the reference photo.
 */
@Composable
private fun LibraryUnifiedAlbumsRow(
  albums: List<AlbumInfo>,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  flyingAlbumId: String?,
  pulsingAlbumId: String?,
  onCoverBoundsMeasured: (String, Rect) -> Unit,
  onPulseFinished: (String) -> Unit,
  onAlbumClick: (AlbumInfo) -> Unit,
  onAlbumLongClick: (AlbumInfo) -> Unit,
  onCreateAlbumClick: () -> Unit,
  onSeeAllAlbumsClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val topAlbums = remember(albums) { albums.take(3) }
  val accentColor = MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("library_unified_albums_row"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(id = R.string.library_tab_albums),
        style = MaterialTheme.typography.titleSmall.copy(
          fontSize = 13.5.sp,
          fontWeight = FontWeight.Bold
        ),
        color = MaterialTheme.colorScheme.onSurface
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (albums.size > 3) {
          Text(
            text = "See all (${albums.size})",
            style = MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.sp,
              fontWeight = FontWeight.SemiBold
            ),
            color = accentColor,
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable { onSeeAllAlbumsClick() }
              .padding(horizontal = 6.dp, vertical = 2.dp)
          )
        }
        Text(
          text = "+ " + stringResource(id = R.string.album_new_button),
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold
          ),
          color = accentColor,
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { onCreateAlbumClick() }
            .padding(horizontal = 6.dp, vertical = 2.dp)
        )
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      topAlbums.forEach { album ->
        LibraryAlbumGridCard(
          album = album,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          isHiddenForFlight = flyingAlbumId == album.albumId,
          pulseRing = pulsingAlbumId == album.albumId,
          onCoverBoundsMeasured = { rect -> onCoverBoundsMeasured(album.albumId, rect) },
          onPulseFinished = { onPulseFinished(album.albumId) },
          onClick = { onAlbumClick(album) },
          onLongClick = { onAlbumLongClick(album) },
          modifier = Modifier.weight(1f)
        )
      }

      // Fill remaining slots up to 3 columns so the 3-column geometry always matches the reference photo
      val remainingSlots = (3 - topAlbums.size).coerceAtLeast(0)
      for (slotIdx in 0 until remainingSlots) {
        LibraryNewAlbumSlotCard(
          slotIndex = slotIdx,
          darkTheme = darkTheme,
          onClick = onCreateAlbumClick,
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

@Composable
private fun LibraryNewAlbumSlotCard(
  slotIndex: Int,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val accentColor = MaterialTheme.colorScheme.primary
  val coverShape = RoundedCornerShape(16.dp)
  val slotFill = if (darkTheme) {
    Color.White.copy(alpha = if (slotIndex == 0) 0.07f else 0.045f)
  } else {
    Color(0xFF94A3B8).copy(alpha = if (slotIndex == 0) 0.16f else 0.11f)
  }
  val slotBorder = if (darkTheme) {
    Color.White.copy(alpha = if (slotIndex == 0) 0.14f else 0.08f)
  } else {
    Color(0xFF64748B).copy(alpha = if (slotIndex == 0) 0.18f else 0.11f)
  }

  Column(
    modifier = modifier
      .clip(RoundedCornerShape(16.dp))
      .clickable { onClick() }
      .padding(vertical = 2.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(82.dp)
        .clip(coverShape)
        .background(slotFill)
        .border(0.9.dp, slotBorder, coverShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (slotIndex == 0) Icons.Rounded.Add else Icons.Rounded.Album,
        contentDescription = stringResource(id = R.string.album_new_button),
        tint = if (slotIndex == 0) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.size(22.dp)
      )
    }

    Column(
      modifier = Modifier.padding(horizontal = 2.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = if (slotIndex == 0) stringResource(id = R.string.album_new_button) else stringResource(id = R.string.library_tab_albums),
        style = MaterialTheme.typography.labelMedium.copy(
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          fontWeight = FontWeight.Bold
        ),
        color = if (slotIndex == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = if (slotIndex == 0) "Tap to create" else "Custom cover",
        style = MaterialTheme.typography.bodySmall.copy(
          fontSize = 11.sp,
          lineHeight = 14.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * Clean Frameless 3-Column Album Card matching the reference screenshot:
 * - NO outer card box background or outer border around the card.
 * - Rounded cover box (82dp height, 16dp corner radius) + 2 compact text lines below.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryAlbumGridCard(
  album: AlbumInfo,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  isHiddenForFlight: Boolean = false,
  pulseRing: Boolean = false,
  multiSelectMode: Boolean = false,
  isSelected: Boolean = false,
  onCoverBoundsMeasured: (Rect) -> Unit = {},
  onPulseFinished: () -> Unit = {},
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val coverShape = RoundedCornerShape(18.dp)
  val coverUrl = album.coverUrl
  val savedPreset = remember(album.albumId, coverUrl) {
    if (coverUrl.isNullOrBlank()) AlbumCoverPresetStore.getPresetOrNull(context, album.albumId) else null
  }
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val gridEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  val cardScale by animateFloatAsState(
    targetValue = when {
      isPressed && !reducedMotion -> 0.95f
      isSelected && !reducedMotion -> 0.96f
      else -> 1f
    },
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 340, easing = gridEase),
    label = "album_card_press_scale"
  )

  // Violet ring pulse on newly created album landing
  val ringProgress = remember { Animatable(0f) }
  LaunchedEffect(pulseRing, reducedMotion) {
    if (!pulseRing) {
      ringProgress.snapTo(0f)
      return@LaunchedEffect
    }
    if (reducedMotion) {
      ringProgress.snapTo(0.5f)
      kotlinx.coroutines.delay(350L)
      ringProgress.snapTo(0f)
      onPulseFinished()
    } else {
      ringProgress.snapTo(0f)
      ringProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 760, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f))
      )
      ringProgress.snapTo(0f)
      onPulseFinished()
    }
  }

  val primaryAccent = MaterialTheme.colorScheme.primary
  val selectionRingColor = Color(0xFF7B8CFF)
  val lightAccent = androidx.compose.ui.graphics.lerp(primaryAccent, Color.White, 0.32f)

  Column(
    modifier = modifier
      .scale(cardScale)
      .clip(RoundedCornerShape(20.dp))
      .then(
        if (isSelected) {
          Modifier.border(2.2.dp, selectionRingColor, RoundedCornerShape(20.dp))
        } else {
          Modifier
        }
      )
      .combinedClickable(
        interactionSource = interactionSource,
        indication = ripple(color = MaterialTheme.colorScheme.primary),
        role = Role.Button,
        onClickLabel = album.title,
        onLongClickLabel = stringResource(id = R.string.album_delete),
        onClick = onClick,
        onLongClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onLongClick()
        }
      )
      .padding(horizontal = 3.dp, vertical = 3.dp)
      .testTag("library_album_card_${album.albumId}"),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    // Subtle stacked album sleeve depth above the primary artwork card
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(88.dp),
      contentAlignment = Alignment.BottomCenter
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth(0.78f)
          .height(10.dp)
          .align(Alignment.TopCenter)
          .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
          .background(
            if (darkTheme) Color.White.copy(alpha = 0.08f)
            else Color(0xFF64748B).copy(alpha = 0.16f)
          )
      )
      Box(
        modifier = Modifier
          .fillMaxWidth(0.90f)
          .height(12.dp)
          .align(Alignment.TopCenter)
          .padding(top = 3.dp)
          .clip(RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
          .background(
            if (darkTheme) Color.White.copy(alpha = 0.13f)
            else Color(0xFF64748B).copy(alpha = 0.22f)
          )
      )
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(82.dp)
          .align(Alignment.BottomCenter)
          .onGloballyPositioned { coords -> onCoverBoundsMeasured(coords.boundsInRoot()) }
          .alpha(if (isHiddenForFlight) 0f else 1f)
          .drawBehind {
            if (pulseRing && ringProgress.value > 0.01f) {
              val p = ringProgress.value
              val alpha = (1f - p).coerceIn(0f, 1f)
              val expand = p * 6.dp.toPx()
              val corner = 18.dp.toPx() + expand * 0.4f
              drawRoundRect(
                brush = Brush.linearGradient(colors = listOf(primaryAccent, lightAccent)),
                topLeft = Offset(-expand, -expand),
                size = androidx.compose.ui.geometry.Size(
                  width = size.width + expand * 2f,
                  height = size.height + expand * 2f
                ),
                cornerRadius = CornerRadius(corner, corner),
                alpha = alpha * 0.9f,
                style = Stroke(width = (3f - p * 1.8f).coerceAtLeast(1f).dp.toPx())
              )
            }
          }
          .clip(coverShape)
          .background(
            Brush.linearGradient(
              colors = if (savedPreset != null) {
                listOf(
                  savedPreset.resolveStartColor(primaryAccent),
                  savedPreset.resolveEndColor(primaryAccent)
                )
              } else {
                listOf(
                  primaryAccent,
                  androidx.compose.ui.graphics.lerp(primaryAccent, Color(0xFF090710), 0.65f)
                )
              }
            )
          )
          .border(
            width = if (pulseRing && ringProgress.value > 0.01f) 1.5.dp else 0.8.dp,
            color = if (pulseRing && ringProgress.value > 0.01f) {
              lightAccent.copy(alpha = (1f - ringProgress.value * 0.6f).coerceIn(0.2f, 1f))
            } else {
              Color.White.copy(alpha = if (darkTheme) 0.16f else 0.72f)
            },
            shape = coverShape
          ),
        contentAlignment = Alignment.Center
      ) {
        when {
          coverUrl == APP_ICON_ARTWORK -> {
            Image(
              painter = painterResource(id = R.drawable.ic_launcher_foreground),
              contentDescription = album.title,
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(0.84f)
            )
          }
          !coverUrl.isNullOrBlank() -> {
            val libCoverReq = com.example.ui.image.rememberCrispArtworkRequest(model = coverUrl)
            AsyncImage(
              model = libCoverReq,
              contentDescription = album.title,
              contentScale = ContentScale.Crop,
              filterQuality = com.example.ui.image.AurixImagePipeline.ARTWORK_FILTER_QUALITY,
              modifier = Modifier.fillMaxSize()
            )
          }
          savedPreset != null -> {
            AlbumCoverArtBox(
              preset = savedPreset,
              firstLetter = album.title.trim().firstOrNull()?.uppercaseChar()?.toString().orEmpty(),
              isTypingBoosted = false,
              reducedMotion = true,
              showEditBadge = false,
              modifier = Modifier.fillMaxSize()
            )
          }
          else -> {
            Icon(
              imageVector = Icons.Rounded.MusicNote,
              contentDescription = album.title,
              tint = Color.White.copy(alpha = 0.88f),
              modifier = Modifier.size(28.dp)
            )
          }
        }

        if (multiSelectMode) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(5.dp)
              .size(22.dp)
              .clip(CircleShape)
              .background(if (isSelected) selectionRingColor else Color.Black.copy(alpha = 0.48f))
              .border(1.3.dp, Color.White.copy(alpha = if (isSelected) 0.9f else 0.65f), CircleShape)
          ) {
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }

        if (album.tracks.isNotEmpty()) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(5.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.56f))
              .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .padding(horizontal = 6.dp, vertical = 1.5.dp)
          ) {
            Text(
              text = album.tracks.size.toString(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold
              ),
              color = Color.White,
              maxLines = 1
            )
          }
        }
      }
    }

    // Two clean text lines below the cover matching the reference photo
    Column(
      modifier = Modifier.padding(horizontal = 2.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = album.title,
        style = MaterialTheme.typography.labelMedium.copy(
          fontSize = 12.5.sp,
          lineHeight = 16.sp,
          fontWeight = FontWeight.Bold
        ),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      val countSuffix = when (album.tracks.size) {
        0 -> album.artist
        1 -> "${album.artist} · 1"
        else -> "${album.artist} · ${album.tracks.size}"
      }
      Text(
        text = countSuffix,
        style = MaterialTheme.typography.bodySmall.copy(
          fontSize = 11.sp,
          lineHeight = 14.sp
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun LibraryGenreFilterBar(
  totalCount: Int,
  orderedGenres: List<String>,
  genreCounts: Map<String, Int>,
  selectedGenre: String,
  groupByGenre: Boolean,
  filteredCount: Int,
  darkTheme: Boolean,
  onSelectGenre: (String) -> Unit,
  onToggleGroupByGenre: () -> Unit,
  onPlayFilteredGenre: () -> Unit,
  onClearGenreFilter: () -> Unit
) {
  val primaryAccent = MaterialTheme.colorScheme.primary
  val lightAccent = androidx.compose.ui.graphics.lerp(primaryAccent, Color.White, 0.32f)
  val isAllSelected = selectedGenre == GENRE_FILTER_ALL

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("library_genre_filter_bar"),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    LazyRow(
      modifier = Modifier
        .fillMaxWidth()
        .testTag("library_genre_filter_row"),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      item(key = "genre_group_toggle") {
        val groupActive = groupByGenre
        val contentColor = if (groupActive) {
          if (darkTheme) Color(0xFFF4F2FB) else primaryAccent
        } else {
          MaterialTheme.colorScheme.onSurfaceVariant
        }

        Row(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .aurixCrystalGlassButton(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = if (groupActive) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
              pressedScale = 0.93f,
              onClick = onToggleGroupByGenre
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("library_genre_group_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Category,
            contentDescription = null,
            tint = if (groupActive) lightAccent else contentColor,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = stringResource(id = R.string.library_genre_group_by),
            style = MaterialTheme.typography.labelMedium.copy(
              fontSize = 12.sp,
              fontWeight = if (groupActive) FontWeight.Bold else FontWeight.Medium
            ),
            color = contentColor
          )
        }
      }

      item(key = "genre_chip_all") {
        LibraryGenreFilterChip(
          label = stringResource(id = R.string.library_genre_all),
          count = totalCount,
          icon = Icons.Rounded.LibraryMusic,
          selected = isAllSelected,
          darkTheme = darkTheme,
          primaryAccent = primaryAccent,
          lightAccent = lightAccent,
          onClick = { onSelectGenre(GENRE_FILTER_ALL) },
          modifier = Modifier.testTag("library_genre_chip_all")
        )
      }

      items(
        items = orderedGenres,
        key = { "genre_chip_${libraryGenreTagKey(it)}" }
      ) { genreName ->
        val count = genreCounts[genreName] ?: 0
        val isSelected = !isAllSelected && selectedGenre.equals(genreName, ignoreCase = true)
        val tagKey = libraryGenreTagKey(genreName)
        LibraryGenreFilterChip(
          label = genreName,
          count = count,
          icon = libraryGenreIcon(genreName),
          selected = isSelected,
          darkTheme = darkTheme,
          primaryAccent = primaryAccent,
          lightAccent = lightAccent,
          onClick = { onSelectGenre(genreName) },
          modifier = Modifier.testTag("library_genre_chip_$tagKey")
        )
      }
    }

    if (!isAllSelected) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .aurixCrystalGlass(
            shape = RoundedCornerShape(16.dp),
            darkTheme = darkTheme,
            tone = AurixCrystalTone.TINTED,
            cornerRadiusHint = 16.dp
          )
          .padding(horizontal = 11.dp, vertical = 7.dp)
          .testTag("library_active_genre_banner"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
          modifier = Modifier.weight(1f)
        ) {
          Icon(
            imageVector = libraryGenreIcon(selectedGenre),
            contentDescription = null,
            tint = if (darkTheme) lightAccent else primaryAccent,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(id = R.string.library_genre_filter_active, selectedGenre, filteredCount),
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (filteredCount > 0) {
            Row(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.TINTED,
                  pressedScale = 0.92f,
                  onClick = onPlayFilteredGenre
                )
                .padding(horizontal = 10.dp, vertical = 5.dp)
                .testTag("library_genre_play_all_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = if (darkTheme) Color(0xFFF4F2FB) else primaryAccent,
                modifier = Modifier.size(14.dp)
              )
              Text(
                text = stringResource(id = R.string.album_action_play),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (darkTheme) Color(0xFFF4F2FB) else primaryAccent
              )
            }
          }

          Row(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = AurixCrystalTone.NEUTRAL,
                pressedScale = 0.92f,
                onClick = onClearGenreFilter
              )
              .padding(horizontal = 9.dp, vertical = 5.dp)
              .testTag("library_genre_clear_filter_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.library_genre_clear_filter),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(13.dp)
            )
            Text(
              text = stringResource(id = R.string.library_genre_all),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LibraryGenreFilterChip(
  label: String,
  count: Int,
  icon: ImageVector,
  selected: Boolean,
  darkTheme: Boolean,
  primaryAccent: Color,
  lightAccent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val selectedInk = Color(0xFF0F172A)
  val textColor = if (selected) {
    selectedInk
  } else if (darkTheme) {
    if (count > 0) Color(0xFFF4F2FB) else Color(0xFF9CA3AF)
  } else {
    if (count > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
  }

  Row(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .aurixCrystalGlassButton(
        shape = CircleShape,
        darkTheme = darkTheme,
        tone = if (selected) AurixCrystalTone.MILKY_PEARL else AurixCrystalTone.NEUTRAL,
        pressedScale = 0.93f,
        onClick = onClick
      )
      .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = if (selected) selectedInk else if (count > 0) MaterialTheme.colorScheme.onSurface else textColor.copy(alpha = 0.7f),
      modifier = Modifier.size(14.dp)
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium.copy(
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
      ),
      color = textColor,
      maxLines = 1
    )
    if (count > 0 || selected) {
      Box(
        modifier = Modifier
          .clip(CircleShape)
          .background(
            if (selected) Color(0xFF0F172A).copy(alpha = 0.14f)
            else Color.White.copy(alpha = if (darkTheme) 0.14f else 0.70f)
          )
          .padding(horizontal = 6.dp, vertical = 1.dp),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = count.toString(),
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold
          ),
          color = if (selected) selectedInk else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }
  }
}

@Composable
private fun LibraryGenreCategoryHeader(
  genre: String,
  trackCount: Int,
  isFocused: Boolean,
  darkTheme: Boolean,
  onFilterToggle: () -> Unit,
  onPlayCategory: () -> Unit,
  modifier: Modifier = Modifier
) {
  val primaryAccent = MaterialTheme.colorScheme.primary
  val lightAccent = androidx.compose.ui.graphics.lerp(primaryAccent, Color.White, 0.32f)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(top = 4.dp, bottom = 2.dp)
      .aurixCrystalGlassButton(
        shape = RoundedCornerShape(20.dp),
        darkTheme = darkTheme,
        tone = if (isFocused) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
        isFocused = isFocused,
        cornerRadiusHint = 20.dp,
        pressedScale = 0.974f,
        hoveredScale = 1.012f,
        touchGlowAlpha = 0.12f,
        onClick = onFilterToggle
      )
      .padding(horizontal = 12.dp, vertical = 9.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.weight(1f)
    ) {
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(primaryAccent.copy(alpha = if (darkTheme) 0.22f else 0.14f))
          .border(0.8.dp, lightAccent.copy(alpha = 0.45f), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = libraryGenreIcon(genre),
          contentDescription = null,
          tint = if (darkTheme) lightAccent else primaryAccent,
          modifier = Modifier.size(17.dp)
        )
      }

      Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = genre,
          style = MaterialTheme.typography.titleSmall.copy(
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
          ),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = stringResource(id = R.string.mix_tracks_count, trackCount),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      Box(
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .aurixCrystalGlassButton(
            shape = CircleShape,
            darkTheme = darkTheme,
            tone = AurixCrystalTone.TINTED,
            pressedScale = 0.91f,
            onClick = onPlayCategory
          )
          .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.PlayArrow,
            contentDescription = stringResource(id = R.string.album_action_play),
            tint = if (darkTheme) Color(0xFFF4F2FB) else primaryAccent,
            modifier = Modifier.size(14.dp)
          )
          Text(
            text = stringResource(id = R.string.album_action_play),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = if (darkTheme) Color(0xFFF4F2FB) else primaryAccent
          )
        }
      }
    }
  }
}

@Composable
private fun LibraryToolsCrystalGlassPopover(
  visible: Boolean,
  anchorTopOffsetPx: Int,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  selectedTab: Int,
  multiSelectMode: Boolean,
  cleanerIssueCount: Int,
  coverlessLocalCount: Int,
  isFindingLocalCovers: Boolean,
  hasRecentlyPlayed: Boolean,
  canOpenSpotifyImporter: Boolean,
  onDismiss: () -> Unit,
  onOpenStudioHub: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onOpenSpotifyOrLinkImporter: () -> Unit,
  onOpenLibraryCleaner: () -> Unit,
  onFindMissingLocalCovers: () -> Unit,
  onOpenInsights: () -> Unit
) {
  BackHandler(enabled = visible) {
    onDismiss()
  }

  val density = LocalDensity.current
  val marginTopPx = with(density) { 8.dp.roundToPx() }
  val minTopPx = with(density) { 74.dp.roundToPx() }
  val topOffsetPx = (anchorTopOffsetPx + marginTopPx).coerceAtLeast(minTopPx)

  val progressAnim = remember { Animatable(if (visible) 1f else 0f) }
  var renderPopover by remember { mutableStateOf(visible) }

  LaunchedEffect(visible, reducedMotion) {
    if (visible) {
      renderPopover = true
      if (reducedMotion) {
        progressAnim.snapTo(1f)
      } else {
        progressAnim.animateTo(
          targetValue = 1f,
          animationSpec = tween(
            durationMillis = 220,
            easing = com.example.ui.theme.SafeCubicBezierEasing(0.22f, 1f, 0.36f, 1f)
          )
        )
      }
    } else if (renderPopover) {
      if (reducedMotion) {
        progressAnim.snapTo(0f)
      } else {
        progressAnim.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 150, easing = LinearOutSlowInEasing)
        )
      }
      renderPopover = false
    }
  }

  if (!renderPopover) return

  val p = progressAnim.value
  val primaryAccent = MaterialTheme.colorScheme.primary
  val studioViolet = Color(0xFFA47BFF)
  val selectOrange = if (darkTheme) Color(0xFFFFB27A) else Color(0xFFC2410C)
  val dismissInteraction = remember { MutableInteractionSource() }
  val cardInteraction = remember { MutableInteractionSource() }
  val cardShape = RoundedCornerShape(26.dp)

  val liquidGlass = LocalAurixLiquidGlass.current
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val veilAlpha = if (darkTheme) {
    androidx.compose.ui.util.lerp(0.24f, 0.70f, glassFraction)
  } else {
    androidx.compose.ui.util.lerp(0.32f, 0.84f, glassFraction)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Color.Black.copy(alpha = (if (darkTheme) 0.28f else 0.14f) * p)
      )
      .clickable(
        interactionSource = dismissInteraction,
        indication = null,
        onClick = onDismiss
      )
  ) {
    Box(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .offset { IntOffset(x = 0, y = topOffsetPx) }
        .padding(end = 16.dp)
        .widthIn(min = 248.dp, max = 284.dp)
        .graphicsLayer {
          val scale = lerp(0.90f, 1f, p)
          scaleX = scale
          scaleY = scale
          alpha = p
          transformOrigin = TransformOrigin(0.88f, 0f)
        }
        .drawBehind {
          val cornerPx = 26.dp.toPx()
          drawRoundRect(
            color = if (darkTheme) Color(0xFF02040A).copy(alpha = 0.36f)
            else Color(0xFF0F172A).copy(alpha = 0.12f),
            topLeft = Offset(0f, 8.dp.toPx()),
            size = size,
            cornerRadius = CornerRadius(cornerPx, cornerPx)
          )
        }
        .aurixCrystalGlass(
          shape = cardShape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          cornerRadiusHint = 26.dp
        )
        .drawBehind {
          // Adaptive frosted readability veil synced live with Settings > Liquid Glass & Blur
          drawRect(
            color = if (darkTheme) Color(0xFF101524).copy(alpha = veilAlpha)
            else Color.White.copy(alpha = veilAlpha)
          )
          // 135-degree frosted crystal specular gloss & crisp top catch-light rim
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = if (darkTheme) 0.18f else 0.54f),
                Color.White.copy(alpha = if (darkTheme) 0.03f else 0.12f),
                Color.White.copy(alpha = if (darkTheme) 0.11f else 0.30f)
              ),
              start = Offset.Zero,
              end = Offset(size.width, size.height)
            )
          )
          val lineInset = size.width * 0.14f
          drawLine(
            brush = Brush.horizontalGradient(
              colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = if (darkTheme) 0.68f else 0.96f),
                Color.Transparent
              ),
              startX = lineInset,
              endX = size.width - lineInset
            ),
            start = Offset(lineInset, 1.dp.toPx()),
            end = Offset(size.width - lineInset, 1.dp.toPx()),
            strokeWidth = 1.4.dp.toPx()
          )
        }
        .clickable(
          interactionSource = cardInteraction,
          indication = null,
          onClick = {}
        )
        .testTag("library_tools_glass_menu")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        LibraryGlassToolMenuRow(
          icon = Icons.Rounded.AutoAwesome,
          label = stringResource(id = R.string.studio_hub_title),
          tileColor = studioViolet,
          darkTheme = darkTheme,
          onClick = {
            onDismiss()
            onOpenStudioHub()
          },
          modifier = Modifier.testTag("library_studio_hub_button")
        )

        if (selectedTab in 0..3) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.Checklist,
            label = if (multiSelectMode) {
              stringResource(id = R.string.playlist_done_selecting)
            } else {
              stringResource(id = R.string.library_multiselect_short)
            },
            tileColor = selectOrange,
            darkTheme = darkTheme,
            onClick = {
              onDismiss()
              onToggleMultiSelect()
            },
            modifier = Modifier.testTag("library_multiselect_menu_item")
          )
        }

        if (selectedTab == 0 && canOpenSpotifyImporter) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.Link,
            label = "Spotify / Link Import",
            tileColor = SpotifyBrandGreen,
            darkTheme = darkTheme,
            onClick = {
              onDismiss()
              onOpenSpotifyOrLinkImporter()
            },
            modifier = Modifier.testTag("library_spotify_import_button")
          )
        }

        if (selectedTab == 0) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.CleaningServices,
            label = stringResource(id = R.string.library_cleaner_short),
            countBadge = cleanerIssueCount.takeIf { it > 0 },
            tileColor = primaryAccent,
            darkTheme = darkTheme,
            onClick = {
              onDismiss()
              onOpenLibraryCleaner()
            },
            modifier = Modifier.testTag("library_cleaner_button")
          )

          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.AutoAwesome,
            label = stringResource(id = R.string.library_find_covers_action),
            countBadge = coverlessLocalCount.takeIf { it > 0 },
            isLoading = isFindingLocalCovers,
            enabled = !isFindingLocalCovers,
            tileColor = primaryAccent,
            darkTheme = darkTheme,
            onClick = {
              onDismiss()
              onFindMissingLocalCovers()
            },
            modifier = Modifier.testTag("library_find_covers_menu_item")
          )
        }

        if (selectedTab == 2 && hasRecentlyPlayed) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.GraphicEq,
            label = stringResource(id = R.string.insights_pill_title),
            tileColor = primaryAccent,
            darkTheme = darkTheme,
            onClick = {
              onDismiss()
              onOpenInsights()
            },
            modifier = Modifier.testTag("library_open_insights_button")
          )
        }
      }
    }
  }
}

@Composable
private fun LibraryGlassMenuDivider(darkTheme: Boolean) {
  val lineColor = if (darkTheme) Color.White.copy(alpha = 0.12f) else Color(0xFF64748B).copy(alpha = 0.16f)
  Box(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = 1.dp)
      .height(1.dp)
      .background(
        Brush.horizontalGradient(
          listOf(Color.Transparent, lineColor, lineColor, Color.Transparent)
        )
      )
  )
}

@Composable
private fun LibraryGlassToolMenuRow(
  icon: ImageVector,
  label: String,
  tileColor: Color,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  countBadge: Int? = null,
  isLoading: Boolean = false,
  enabled: Boolean = true
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val idleDarkAlpha = androidx.compose.ui.util.lerp(0.035f, 0.11f, glassFraction)
  val idleLightAlpha = androidx.compose.ui.util.lerp(0.28f, 0.68f, glassFraction)
  val rowBg by animateColorAsState(
    targetValue = when {
      !enabled -> Color.Transparent
      isPressed && darkTheme -> Color.White.copy(alpha = 0.16f)
      isPressed -> Color(0xFF64748B).copy(alpha = 0.14f)
      darkTheme -> Color.White.copy(alpha = idleDarkAlpha)
      else -> Color.White.copy(alpha = idleLightAlpha)
    },
    animationSpec = tween(durationMillis = 120),
    label = "library_glass_tool_row_bg"
  )
  val rowShape = RoundedCornerShape(17.dp)
  val tileShape = RoundedCornerShape(11.dp)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.84f)
  val inkColor = if (darkTheme) Color(0xFFF4F2FB) else Color(0xFF0F172A)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(rowShape)
      .background(rowBg)
      .border(0.8.dp, borderColor, rowShape)
      .clickable(
        enabled = enabled,
        interactionSource = interactionSource,
        indication = ripple(color = tileColor.copy(alpha = 0.28f)),
        role = Role.Button,
        onClick = onClick
      )
      .padding(horizontal = 10.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(11.dp)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(34.dp)
        .clip(tileShape)
        .background(
          Brush.linearGradient(
            listOf(
              tileColor.copy(alpha = if (enabled) 0.28f else 0.12f),
              tileColor.copy(alpha = if (enabled) 0.12f else 0.05f)
            )
          )
        )
        .border(0.9.dp, tileColor.copy(alpha = if (enabled) 0.44f else 0.18f), tileShape)
    ) {
      if (isLoading) {
        CircularProgressIndicator(
          strokeWidth = 2.dp,
          color = tileColor,
          modifier = Modifier.size(16.dp)
        )
      } else {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (darkTheme) androidx.compose.ui.graphics.lerp(tileColor, Color.White, 0.18f)
          else tileColor,
          modifier = Modifier.size(17.dp)
        )
      }
    }

    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium.copy(
        fontSize = 14.sp,
        fontWeight = FontWeight.SemiBold
      ),
      color = inkColor.copy(alpha = if (enabled) 1f else 0.45f),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      modifier = Modifier.weight(1f)
    )

    if (countBadge != null) {
      Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
          .clip(CircleShape)
          .background(tileColor.copy(alpha = if (darkTheme) 0.22f else 0.14f))
          .border(0.8.dp, tileColor.copy(alpha = 0.36f), CircleShape)
          .padding(horizontal = 8.dp, vertical = 2.dp)
      ) {
        Text(
          text = countBadge.toString(),
          style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold
          ),
          color = if (darkTheme) Color.White else tileColor,
          maxLines = 1,
          softWrap = false
        )
      }
    }
  }
}


