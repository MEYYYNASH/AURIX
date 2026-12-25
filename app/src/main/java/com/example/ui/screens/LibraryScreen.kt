package com.example.ui.screens

import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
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
import androidx.compose.foundation.lazy.grid.itemsIndexed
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
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import com.example.model.LibraryAlbumSortOrder
import com.example.model.LibrarySortAndPinHelper
import com.example.model.LibraryTrackSortOrder
import androidx.compose.material3.*
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.ui.theme.LocalAurixDesktopStageActive
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.LibraryCleanerEngine
import com.example.data.LibraryScanReport
import com.example.data.M3uPlaylistCodec
import com.example.model.APP_ICON_ARTWORK
import com.example.model.AlbumInfo
import com.example.model.Song
import com.example.model.computeAlbumId
import com.example.recommendation.SmartPlaylist
import com.example.recommendation.TrackMetadataClassifier
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val AurixLibEase = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)

private fun performLightLibraryTap(view: android.view.View, haptic: HapticFeedback) {
  if (!view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) {
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
  }
}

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
  onOpenOfficialCoverFinder: ((preSelectedIds: Set<String>) -> Unit)? = null,
  isBatchDownloadingLyrics: Boolean = false,
  batchLyricsProgress: Pair<Int, Int>? = null,
  onDownloadAllLyricsOffline: () -> Unit = {},
  onImportM3uPlaylist: (Uri) -> Unit = {},
  onExportSongsToM3u: (Uri, String, List<Song>) -> Unit = { _, _, _ -> },
  onPlaySongWithQueue: ((Song, List<Song>) -> Unit)? = null,
  onPlayNextBatch: (List<Song>) -> Unit = {},
  onFavoriteBatch: (List<Song>) -> Unit = {},
  onRemoveBatch: (List<Song>) -> Unit = {},
  onBatchEditTags: ((List<Song>) -> Unit)? = null,
  smartPlaylists: List<SmartPlaylist> = emptyList(),
  onOpenSmartPlaylist: (SmartPlaylist) -> Unit = {},
  onCreateSmartRule: () -> Unit = {},
  pinnedAlbumIds: Set<String> = emptySet(),
  pinnedSmartPlaylistIds: Set<String> = emptySet(),
  trackSortOrder: LibraryTrackSortOrder = LibraryTrackSortOrder.RECENT,
  albumSortOrder: LibraryAlbumSortOrder = LibraryAlbumSortOrder.RECENT,
  playCountBySongId: Map<String, Int> = emptyMap(),
  onTogglePinAlbum: (String) -> Unit = {},
  onTogglePinSmartPlaylist: (String) -> Unit = {},
  onTrackSortOrderChanged: (LibraryTrackSortOrder) -> Unit = {},
  onAlbumSortOrderChanged: (LibraryAlbumSortOrder) -> Unit = {},
  onOpenArtistPage: ((String) -> Unit)? = null,
  onSongClick: (Song) -> Unit,
  onFavoriteClick: (Song) -> Unit
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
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

  // Card entrance animation runs ONLY on first load of LibraryScreen, never on re-render/search/tab/selection.
  var hasPlayedInitialGridEntrance by rememberSaveable { mutableStateOf(false) }
  val allowFirstLoadGridEntrance = remember { !hasPlayedInitialGridEntrance && !effectiveReducedMotion }
  LaunchedEffect(Unit) {
    if (!hasPlayedInitialGridEntrance) {
      delay(820L)
      hasPlayedInitialGridEntrance = true
    }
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

  // Orbi "Syncing your library..." & skeleton shimmer state + smooth 550ms sync spin
  var isSyncingLibrary by remember { mutableStateOf(false) }
  var syncStatusOutcome by remember { mutableStateOf<OrbiStatusOutcome?>(null) }
  var syncTriggerCounter by remember { mutableIntStateOf(0) }
  val syncSpinAnim = remember { Animatable(0f) }

  fun triggerLibrarySync(customDurationMs: Long = 680L) {
    syncTriggerCounter += 1
    val token = syncTriggerCounter
    if (!effectiveReducedMotion) {
      coroutineScope.launch {
        syncSpinAnim.snapTo(0f)
        syncSpinAnim.animateTo(
          targetValue = 360f,
          animationSpec = tween(durationMillis = 550, easing = AurixLibEase)
        )
        syncSpinAnim.snapTo(0f)
      }
    }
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

  // Android Back hierarchy: 1) Close menu popover (handled inside popover), 2) Exit selection mode, 3) Leave screen
  BackHandler(
    enabled = multiSelectMode &&
      !showLibraryToolsMenu &&
      !showCreateAlbumDialog &&
      !showLibraryCleanerSheet &&
      !showBatchAlbumPicker &&
      albumPendingHoldOptions == null &&
      albumPendingDelete == null &&
      albumPendingAddSongs == null
  ) {
    performLightLibraryTap(view, haptic)
    multiSelectMode = false
    selectedSongIds = emptySet()
    selectedAlbumIds = emptySet()
  }

  val animatedBackdropFactor by animateFloatAsState(
    targetValue = if (showCreateAlbumDialog) createBackdropFactor else 0f,
    animationSpec = if (effectiveReducedMotion) snap() else tween(
      durationMillis = 360,
      easing = AurixLibEase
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

  val importM3uLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      onImportM3uPlaylist(uri)
    }
  }

  var pendingM3uExport by remember { mutableStateOf<Pair<String, List<Song>>?>(null) }
  val exportM3uLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.CreateDocument("audio/x-mpegurl")
  ) { uri ->
    val payload = pendingM3uExport
    pendingM3uExport = null
    if (uri != null && payload != null) {
      onExportSongsToM3u(uri, payload.first, payload.second)
    }
  }

  // Transform & opacity only on backdrop transitions (no animated blur for locked 60fps on low-end devices)
  val backdropScale = lerp(1f, 0.94f, animatedBackdropFactor)
  val backdropAlpha = lerp(1f, 0.78f, animatedBackdropFactor)
  val backdropCorner = lerp(0f, 26f, animatedBackdropFactor).dp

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
      .graphicsLayer {
        scaleX = backdropScale
        scaleY = backdropScale
        alpha = backdropAlpha
        transformOrigin = TransformOrigin(0.5f, 0.5f)
      }
      .then(if (backdropCorner > 0.5.dp) Modifier.clip(RoundedCornerShape(backdropCorner)) else Modifier)
      .padding(horizontal = 16.dp)
      .then(if (isDesktopStage) Modifier else Modifier.windowInsetsPadding(WindowInsets.statusBars)),
  ) {
    Spacer(modifier = Modifier.height(if (isDesktopStage) 8.dp else 14.dp))
    // Tier 1: Glass Library Header (Title + count subtitle on left; Select/Done pill, Filter, Sync, and contextual CTA on right)
    val baseSubtitle = stringResource(id = R.string.library_subtitle)
    val headerSubtitle = remember(albums.size, baseSubtitle) {
      if (albums.isNotEmpty()) "${albums.size} albums · $baseSubtitle" else baseSubtitle
    }
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Column(
        modifier = Modifier
          .weight(1f)
          .padding(end = 6.dp)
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
          text = headerSubtitle,
          style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 12.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.SemiBold
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }

      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        // Persistent orange Select / Done pill for quick multi-select entry & exit
        if (selectedTab in 0..3) {
          val orangeTint = Color(0xFFFFB27A)
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .defaultMinSize(minWidth = 66.dp)
              .height(42.dp)
              .aurixCrystalGlassButton(
                shape = CircleShape,
                darkTheme = darkTheme,
                tone = AurixCrystalTone.TINTED,
                tintColor = orangeTint,
                isFocused = multiSelectMode,
                pressedScale = 0.95f,
                onClick = {
                  performLightLibraryTap(view, haptic)
                  multiSelectMode = !multiSelectMode
                  if (!multiSelectMode) {
                    selectedSongIds = emptySet()
                    selectedAlbumIds = emptySet()
                  }
                }
              )
              .testTag("library_multiselect_toggle_button")
          ) {
            Text(
              text = if (multiSelectMode) {
                stringResource(id = R.string.playlist_done_selecting)
              } else {
                stringResource(id = R.string.library_multiselect_short)
              },
              style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
              ),
              color = if (multiSelectMode) {
                if (darkTheme) Color.White else Color(0xFF9A3412)
              } else {
                if (darkTheme) Color(0xFFFFDFC6) else Color(0xFFC2410C)
              },
              maxLines = 1,
              softWrap = false,
              modifier = Modifier.padding(horizontal = 11.dp)
            )
          }
        }

        // Compact Tools / Filter menu button (42dp visual inside 48dp touch target)
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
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
              onClick = {
                performLightLibraryTap(view, haptic)
                showLibraryToolsMenu = !showLibraryToolsMenu
              }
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

        // Circular Sync / Refresh button with smooth 550ms rotation
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(42.dp)
            .aurixCrystalGlassButton(
              shape = CircleShape,
              darkTheme = darkTheme,
              tone = AurixCrystalTone.NEUTRAL,
              pressedScale = 0.95f,
              onClick = {
                performLightLibraryTap(view, haptic)
                triggerLibrarySync(720L)
              }
            )
            .testTag("library_sync_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Sync,
            contentDescription = "Sync library",
            tint = if (isSyncingLibrary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier
              .size(18.dp)
              .graphicsLayer { rotationZ = syncSpinAnim.value }
          )
        }

        // Contextual primary action button on tabs that don't already display + New album inline
        when {
          selectedTab == 0 -> {
            val ctaInk = Color(0xFF0F172A)
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(42.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.MILKY_PEARL,
                  pressedScale = 0.95f,
                  onClick = { audioLauncher.launch(arrayOf("audio/*")) }
                )
                .testTag("library_add_local_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Icon(
                  Icons.Rounded.Add,
                  contentDescription = null,
                  tint = ctaInk,
                  modifier = Modifier.size(16.dp)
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
          selectedTab == 2 && recentlyPlayed.isNotEmpty() -> {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .height(42.dp)
                .aurixCrystalGlassButton(
                  shape = CircleShape,
                  darkTheme = darkTheme,
                  tone = AurixCrystalTone.TINTED,
                  tintColor = MaterialTheme.colorScheme.error,
                  pressedScale = 0.95f,
                  onClick = onClearRecentHistory
                )
                .testTag("library_clear_recent_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 11.dp),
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
    val safeSelectedTab = selectedTab.coerceIn(0, tabOptions.lastIndex)
    val tabsScrollState = rememberScrollState()
    val tabOffsetsPx = remember { mutableStateMapOf<Int, Float>() }
    val tabWidthsPx = remember { mutableStateMapOf<Int, Float>() }
    var tabViewportWidthPx by remember { mutableIntStateOf(0) }
    val indicatorXAnim = remember { Animatable(0f) }
    val indicatorWidthAnim = remember { Animatable(0f) }
    val indicatorSquishAnim = remember { Animatable(0f) }
    var indicatorInitialized by remember { mutableStateOf(false) }

    val targetTabX = tabOffsetsPx[safeSelectedTab] ?: 0f
    val targetTabW = tabWidthsPx[safeSelectedTab] ?: 0f
    LaunchedEffect(safeSelectedTab, targetTabX, targetTabW, tabViewportWidthPx, effectiveReducedMotion) {
      if (targetTabW > 1f) {
        if (!indicatorInitialized || effectiveReducedMotion) {
          indicatorXAnim.snapTo(targetTabX)
          indicatorWidthAnim.snapTo(targetTabW)
          indicatorSquishAnim.snapTo(0f)
          indicatorInitialized = true
        } else {
          launch {
            indicatorXAnim.animateTo(targetTabX, tween(durationMillis = 440, easing = AurixLibEase))
          }
          launch {
            indicatorWidthAnim.animateTo(targetTabW, tween(durationMillis = 440, easing = AurixLibEase))
          }
          launch {
            indicatorSquishAnim.snapTo(0f)
            indicatorSquishAnim.animateTo(1f, tween(durationMillis = 175, easing = AurixLibEase))
            indicatorSquishAnim.animateTo(0f, tween(durationMillis = 285, easing = AurixLibEase))
          }
        }
        if (tabViewportWidthPx > 0) {
          val centerScroll = (targetTabX + targetTabW * 0.5f - tabViewportWidthPx * 0.5f)
            .toInt()
            .coerceIn(0, tabsScrollState.maxValue)
          if (effectiveReducedMotion) {
            tabsScrollState.scrollTo(centerScroll)
          } else {
            tabsScrollState.animateScrollTo(centerScroll, tween(durationMillis = 400, easing = AurixLibEase))
          }
        }
      }
    }

    val borderScale = opacityScale.coerceIn(0.55f, 1.35f)
    val density = LocalDensity.current
    val pillBgBrush = remember(darkTheme, opacityScale, borderScale) {
      Brush.linearGradient(
        colors = if (darkTheme) {
          listOf(
            Color.White.copy(alpha = (0.28f * opacityScale).coerceIn(0.14f, 0.48f)),
            Color.White.copy(alpha = (0.12f * opacityScale).coerceIn(0.06f, 0.32f))
          )
        } else {
          listOf(
            Color.White.copy(alpha = (0.96f * borderScale).coerceIn(0.54f, 1.0f)),
            Color(0xFFEEF3FF).copy(alpha = (0.86f * borderScale).coerceIn(0.44f, 0.96f))
          )
        }
      )
    }
    val pillBorderBrush = remember(darkTheme, borderScale) {
      Brush.verticalGradient(
        listOf(
          Color.White.copy(alpha = ((if (darkTheme) 0.48f else 1.0f) * borderScale).coerceIn(0.24f, 1.0f)),
          Color.White.copy(alpha = ((if (darkTheme) 0.16f else 0.48f) * borderScale).coerceIn(0.10f, 0.72f))
        )
      )
    }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(50.dp)
        .aurixCrystalGlass(
          shape = RoundedCornerShape(26.dp),
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          cornerRadiusHint = 26.dp
        )
        .padding(4.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onPlaced { tabViewportWidthPx = it.size.width }
          .horizontalScroll(tabsScrollState)
      ) {
        // Single sliding highlight indicator behind all tab items
        if (indicatorInitialized && indicatorWidthAnim.value > 1f) {
          val indicatorWidthDp = with(density) { indicatorWidthAnim.value.toDp() }
          Box(
            modifier = Modifier
              .width(indicatorWidthDp)
              .fillMaxHeight()
              .graphicsLayer {
                translationX = indicatorXAnim.value
                val sq = indicatorSquishAnim.value
                scaleX = 1f + 0.10f * sq
                scaleY = 1f - 0.10f * sq
                transformOrigin = TransformOrigin(0.5f, 0.5f)
              }
              .clip(RoundedCornerShape(22.dp))
              .background(pillBgBrush)
              .border(1.dp, pillBorderBrush, RoundedCornerShape(22.dp))
          )
        }

        Row(
          modifier = Modifier.fillMaxHeight(),
          horizontalArrangement = Arrangement.spacedBy(2.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          tabOptions.forEachIndexed { idx, option ->
            val isSelected = safeSelectedTab == idx
            val tabTextColor by animateColorAsState(
              targetValue = if (isSelected) {
                MaterialTheme.colorScheme.onSurface
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (darkTheme) 0.84f else 0.90f)
              },
              animationSpec = if (effectiveReducedMotion) snap() else tween(durationMillis = 340, easing = AurixLibEase),
              label = "library_tab_text_color_$idx"
            )
            val tabInteraction = remember(idx) { MutableInteractionSource() }

            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .fillMaxHeight()
                .onPlaced { coords ->
                  tabOffsetsPx[idx] = coords.positionInParent().x
                  tabWidthsPx[idx] = coords.size.width.toFloat()
                }
                .aurixLiquidTouch(
                  interactionSource = tabInteraction,
                  pressedScale = 0.95f,
                  hoveredScale = 1.02f,
                  glowShape = RoundedCornerShape(22.dp),
                  touchGlowAlpha = 0.12f
                )
                .clip(RoundedCornerShape(22.dp))
                .clickable(
                  interactionSource = tabInteraction,
                  indication = LocalIndication.current,
                  role = Role.Tab
                ) {
                  if (idx != selectedTab) {
                    performLightLibraryTap(view, haptic)
                    onTabSelected(idx)
                  }
                }
                .padding(horizontal = 14.dp)
                .then(if (option.testTag != null) Modifier.testTag(option.testTag) else Modifier),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = option.label,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.ExtraBold
                ),
                color = tabTextColor,
                maxLines = 1,
                softWrap = false
              )
            }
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

    if (!isSyncingLibrary && isBatchDownloadingLyrics) {
      val lyricsPair = batchLyricsProgress
      val doneCount = lyricsPair?.first ?: 0
      val totalCount = (lyricsPair?.second ?: 1).coerceAtLeast(1)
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
          .testTag("library_downloading_lyrics_banner"),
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
            text = stringResource(id = R.string.batch_lyrics_title),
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
          if (effectiveReducedMotion) {
            fadeIn(snap()) togetherWith fadeOut(snap())
          } else {
            val forward = targetState >= initialState
            (fadeIn(tween(340, easing = AurixLibEase)) +
              slideInHorizontally(tween(380, easing = AurixLibEase)) { w -> if (forward) w / 10 else -w / 10 }) togetherWith
              (fadeOut(tween(240, easing = AurixLibEase)) +
                slideOutHorizontally(tween(300, easing = AurixLibEase)) { w -> if (forward) -w / 14 else w / 14 })
          }
        },
        label = "library_tab_content"
      ) { activeTab ->
        val normalizedSearchQuery = librarySearchQuery.trim()
        val displayAlbums = remember(albums, normalizedSearchQuery, pinnedAlbumIds, albumSortOrder) {
          val filtered = if (normalizedSearchQuery.isEmpty()) {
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
          LibrarySortAndPinHelper.sortPinnedAlbums(
            items = filtered,
            pinnedIds = pinnedAlbumIds,
            order = albumSortOrder,
            idOf = { it.albumId },
            titleOf = { it.title },
            artistOf = { it.artist },
            trackCountOf = { it.tracks.size },
            yearOf = { it.year.toIntOrNull() ?: 0 }
          )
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
            onOpenArtistPage = onOpenArtistPage,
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
            // 3-Column Glass Album Grid + Selection Bar + "New album" card
            val toggleAlbumSelection: (AlbumInfo) -> Unit = { album ->
              performLightLibraryTap(view, haptic)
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
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(
                  bottom = if (isDesktopStage) {
                    if (multiSelectMode) 110.dp else 24.dp
                  } else if (multiSelectMode) 264.dp else if (currentSong != null) 204.dp else 132.dp
                )
              ) {
                item(
                  key = "album_section_heading",
                  span = { GridItemSpan(maxLineSpan) }
                ) {
                  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp),
                      horizontalArrangement = Arrangement.SpaceBetween,
                      verticalAlignment = Alignment.CenterVertically
                    ) {
                      Text(
                        text = stringResource(id = R.string.library_tab_albums),
                        style = MaterialTheme.typography.titleMedium.copy(
                          fontSize = 17.sp,
                          fontWeight = FontWeight.ExtraBold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                      )
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                      ) {
                        var albumSortExpanded by remember { mutableStateOf(false) }
                        Box {
                          Surface(
                            onClick = { albumSortExpanded = true },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) 0.10f else 0.06f),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.14f)),
                            modifier = Modifier
                              .defaultMinSize(minHeight = 48.dp)
                              .testTag("library_album_sort_button")
                          ) {
                            Row(
                              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                              verticalAlignment = Alignment.CenterVertically,
                              horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                              Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = stringResource(id = R.string.library_sort_cd),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                              )
                              Text(
                                text = libraryAlbumSortLabel(albumSortOrder),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                              )
                            }
                          }
                          DropdownMenu(
                            expanded = albumSortExpanded,
                            onDismissRequest = { albumSortExpanded = false }
                          ) {
                            LibraryAlbumSortOrder.entries.forEach { order ->
                              DropdownMenuItem(
                                text = {
                                  Text(
                                    text = libraryAlbumSortLabel(order),
                                    fontWeight = if (order == albumSortOrder) FontWeight.Bold else FontWeight.Normal,
                                    color = if (order == albumSortOrder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                  )
                                },
                                leadingIcon = if (order == albumSortOrder) {
                                  { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                                } else null,
                                onClick = {
                                  albumSortExpanded = false
                                  onAlbumSortOrderChanged(order)
                                },
                                modifier = Modifier.testTag("library_album_sort_option_${order.id}")
                              )
                            }
                          }
                        }

                        Box(
                          contentAlignment = Alignment.Center,
                          modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                              performLightLibraryTap(view, haptic)
                              showCreateAlbumDialog = true
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("library_create_album_button")
                        ) {
                          Text(
                            text = "+ " + stringResource(id = R.string.album_new_button),
                            style = MaterialTheme.typography.labelLarge.copy(
                              fontSize = 14.sp,
                              fontWeight = FontWeight.ExtraBold
                            ),
                            color = if (darkTheme) Color(0xFF7B8CFF) else MaterialTheme.colorScheme.primary
                          )
                        }
                      }
                    }

                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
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
                }
                itemsIndexed(
                  items = displayAlbums,
                  key = { _, it -> it.albumId }
                ) { idx, album ->
                  val isFlyingTarget = flyingCoverPayload?.albumId == album.albumId
                  val isAlbumSelected = album.albumId in selectedAlbumIds
                  LibraryAlbumGridCard(
                    album = album,
                    darkTheme = darkTheme,
                    reducedMotion = effectiveReducedMotion,
                    animateEntranceOnFirstLoad = allowFirstLoadGridEntrance,
                    entranceIndex = idx,
                    isHiddenForFlight = isFlyingTarget,
                    pulseRing = pulsingAlbumId == album.albumId,
                    multiSelectMode = multiSelectMode,
                    isSelected = isAlbumSelected,
                    isPinned = album.albumId in pinnedAlbumIds,
                    onTogglePin = { onTogglePinAlbum(album.albumId) },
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
                      performLightLibraryTap(view, haptic)
                      if (!multiSelectMode) {
                        multiSelectMode = true
                        selectedAlbumIds = selectedAlbumIds + album.albumId
                      } else {
                        albumPendingHoldOptions = album
                      }
                    },
                    modifier = Modifier.animateItem(
                      fadeInSpec = if (effectiveReducedMotion) snap() else tween(360, easing = AurixLibEase),
                      placementSpec = if (effectiveReducedMotion) snap() else tween(420, easing = AurixLibEase),
                      fadeOutSpec = if (effectiveReducedMotion) snap() else tween(340, easing = AurixLibEase)
                    )
                  )
                }
                item(key = "album_grid_new_card") {
                  LibraryNewAlbumSlotCard(
                    slotIndex = 0,
                    darkTheme = darkTheme,
                    reducedMotion = effectiveReducedMotion,
                    onClick = {
                      performLightLibraryTap(view, haptic)
                      showCreateAlbumDialog = true
                    }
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
                onBatchEditTags = if (onBatchEditTags != null) {
                  {
                    if (selectedAlbumTracks.isNotEmpty()) {
                      onBatchEditTags(selectedAlbumTracks)
                    }
                    multiSelectMode = false
                    selectedAlbumIds = emptySet()
                  }
                } else null,
                onRemoveBatch = {
                  performLightLibraryTap(view, haptic)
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
                  .navigationBarsPadding()
                  .padding(bottom = if (isDesktopStage) 20.dp else if (currentSong != null) 174.dp else 94.dp)
              )
            }
          }
        } else {
          val rawTabList = when (activeTab) {
            0 -> localSongs
            1 -> favorites
            else -> recentlyPlayed
          }
          val currentList = remember(rawTabList, normalizedSearchQuery, trackSortOrder, playCountBySongId) {
            val filtered = if (normalizedSearchQuery.isEmpty()) {
              rawTabList
            } else {
              rawTabList.filter { song ->
                song.title.contains(normalizedSearchQuery, ignoreCase = true) ||
                  song.artist.contains(normalizedSearchQuery, ignoreCase = true) ||
                  resolveLibraryTrackGenre(song).contains(normalizedSearchQuery, ignoreCase = true)
              }
            }
            LibrarySortAndPinHelper.sortTracks(
              tracks = filtered,
              order = trackSortOrder,
              playCountBySongId = playCountBySongId
            )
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

                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 8.dp),
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  var trackSortExpanded by remember { mutableStateOf(false) }
                  Box {
                    Surface(
                      onClick = { trackSortExpanded = true },
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) 0.12f else 0.07f),
                      border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f)),
                      modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("library_track_sort_button")
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.SwapVert,
                          contentDescription = stringResource(id = R.string.library_sort_cd),
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp)
                        )
                        Text(
                          text = libraryTrackSortLabel(trackSortOrder),
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1
                        )
                      }
                    }
                    DropdownMenu(
                      expanded = trackSortExpanded,
                      onDismissRequest = { trackSortExpanded = false }
                    ) {
                      LibraryTrackSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                          text = {
                            Text(
                              text = libraryTrackSortLabel(order),
                              fontWeight = if (order == trackSortOrder) FontWeight.Bold else FontWeight.Normal,
                              color = if (order == trackSortOrder) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                          },
                          leadingIcon = if (order == trackSortOrder) {
                            { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                          } else null,
                          onClick = {
                            trackSortExpanded = false
                            onTrackSortOrderChanged(order)
                          },
                          modifier = Modifier.testTag("library_track_sort_option_${order.id}")
                        )
                      }
                    }
                  }

                  if (smartPlaylists.isNotEmpty() || activeTab == 0) {
                    Surface(
                      onClick = onCreateSmartRule,
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.primary.copy(alpha = if (darkTheme) 0.22f else 0.12f),
                      border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                      modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("library_add_smart_rule")
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.AutoAwesome,
                          contentDescription = null,
                          tint = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(16.dp)
                        )
                        Text(
                          text = stringResource(id = R.string.smart_rule_chip_label),
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                          color = MaterialTheme.colorScheme.primary
                        )
                      }
                    }

                    smartPlaylists.take(6).forEach { sp ->
                      val chipColor = Color(sp.accentColorHex)
                      val isSpPinned = sp.id in pinnedSmartPlaylistIds
                      Surface(
                        onClick = { onOpenSmartPlaylist(sp) },
                        shape = CircleShape,
                        color = chipColor.copy(alpha = if (darkTheme) 0.18f else 0.12f),
                        border = BorderStroke(
                          if (isSpPinned) 1.3.dp else 0.8.dp,
                          chipColor.copy(alpha = if (isSpPinned) 0.78f else 0.40f)
                        ),
                        modifier = Modifier
                          .defaultMinSize(minHeight = 48.dp)
                          .testTag("library_smart_pill_${sp.id}")
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                          if (isSpPinned) {
                            Icon(
                              imageVector = Icons.Rounded.PushPin,
                              contentDescription = stringResource(id = R.string.library_pinned_badge),
                              tint = chipColor,
                              modifier = Modifier.size(13.dp)
                            )
                          }
                          Text(
                            text = sp.title,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                          )
                          Text(
                            text = "${sp.tracks.size}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (darkTheme) Color.White.copy(alpha = 0.8f) else chipColor
                          )
                        }
                      }
                    }
                  }
                }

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
                  performLightLibraryTap(view, haptic)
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
                      } else if (multiSelectMode) 264.dp else if (currentSong != null) 204.dp else 132.dp
                    )
                  ) {
                    // Unified 3-Column Glass Albums Row above the Track List
                    item(key = "unified_3col_albums_showcase") {
                      LibraryUnifiedAlbumsRow(
                        albums = displayAlbums,
                        darkTheme = darkTheme,
                        reducedMotion = effectiveReducedMotion,
                        animateEntranceOnFirstLoad = allowFirstLoadGridEntrance,
                        multiSelectMode = multiSelectMode,
                        selectedAlbumIds = selectedAlbumIds,
                        pinnedAlbumIds = pinnedAlbumIds,
                        onTogglePinAlbum = onTogglePinAlbum,
                        flyingAlbumId = flyingCoverPayload?.albumId,
                        pulsingAlbumId = pulsingAlbumId,
                        onCoverBoundsMeasured = { id, rect -> albumCoverBoundsMap[id] = rect },
                        onPulseFinished = { id ->
                          if (pulsingAlbumId == id) pulsingAlbumId = null
                        },
                        onAlbumClick = { album ->
                          if (multiSelectMode) {
                            performLightLibraryTap(view, haptic)
                            selectedAlbumIds = if (album.albumId in selectedAlbumIds) {
                              selectedAlbumIds - album.albumId
                            } else {
                              selectedAlbumIds + album.albumId
                            }
                          } else {
                            handleAlbumClickWithSearchRecord(album)
                          }
                        },
                        onAlbumLongClick = { album ->
                          performLightLibraryTap(view, haptic)
                          if (!multiSelectMode) {
                            multiSelectMode = true
                            selectedAlbumIds = selectedAlbumIds + album.albumId
                          } else {
                            albumPendingHoldOptions = album
                          }
                        },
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
                  val combinedSelectionSongs = remember(selectedSongs, albums, selectedAlbumIds) {
                    val albumTracks = albums.filter { it.albumId in selectedAlbumIds }.flatMap { it.tracks }
                    (selectedSongs + albumTracks).distinctBy { it.id }
                  }
                  val combinedSelectionCount = selectedSongs.size + selectedAlbumIds.size
                  LibraryMultiSelectActionBar(
                    visible = multiSelectMode,
                    selectedCount = combinedSelectionCount,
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
                      if (combinedSelectionSongs.isNotEmpty()) onPlayNextBatch(combinedSelectionSongs)
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                      selectedAlbumIds = emptySet()
                    },
                    onFavoriteBatch = {
                      if (combinedSelectionSongs.isNotEmpty()) onFavoriteBatch(combinedSelectionSongs)
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                      selectedAlbumIds = emptySet()
                    },
                    onAddToAlbumBatch = {
                      if (albums.isNotEmpty() && selectedSongs.isNotEmpty()) {
                        showBatchAlbumPicker = true
                      } else {
                        showCreateAlbumDialog = true
                      }
                    },
                    onBatchEditTags = if (onBatchEditTags != null) {
                      {
                        if (combinedSelectionSongs.isNotEmpty()) {
                          onBatchEditTags(combinedSelectionSongs)
                        }
                        multiSelectMode = false
                        selectedSongIds = emptySet()
                        selectedAlbumIds = emptySet()
                      }
                    } else null,
                    onRemoveBatch = {
                      performLightLibraryTap(view, haptic)
                      if (selectedSongs.isNotEmpty()) onRemoveBatch(selectedSongs)
                      if (selectedAlbumIds.isNotEmpty()) {
                        albums.filter { it.albumId in selectedAlbumIds }.forEach { onDeleteAlbum(it, false) }
                      }
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                      selectedAlbumIds = emptySet()
                    },
                    onCancel = {
                      multiSelectMode = false
                      selectedSongIds = emptySet()
                      selectedAlbumIds = emptySet()
                    },
                    modifier = Modifier
                      .align(Alignment.BottomCenter)
                      .navigationBarsPadding()
                      .padding(bottom = if (isDesktopStage) 20.dp else if (currentSong != null) 174.dp else 94.dp)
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
    isBatchDownloadingLyrics = isBatchDownloadingLyrics,
    hasLocalSongs = localSongs.isNotEmpty(),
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
    onFindMissingLocalCovers = {
      val openStudio = onOpenOfficialCoverFinder
      if (openStudio != null) {
        openStudio(selectedSongIds)
      } else {
        onFindMissingLocalCovers()
      }
    },
    onDownloadAllLyricsOffline = onDownloadAllLyricsOffline,
    onImportM3uPlaylist = {
      importM3uLauncher.launch(
        arrayOf(
          "audio/x-mpegurl",
          "audio/mpegurl",
          "application/vnd.apple.mpegurl",
          "application/x-mpegurl",
          "text/plain",
          "*/*"
        )
      )
    },
    onExportLibraryM3u = {
      pendingM3uExport = "My AURIX Songs" to localSongs
      exportM3uLauncher.launch(M3uPlaylistCodec.suggestedM3uFileName("My AURIX Songs"))
    },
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
      onExportM3u = if (heldAlbum.tracks.isNotEmpty()) {
        {
          pendingM3uExport = heldAlbum.title to heldAlbum.tracks
          exportM3uLauncher.launch(M3uPlaylistCodec.suggestedM3uFileName(heldAlbum.title))
        }
      } else null,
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
 * Unified 3-Column Glass Albums Row displayed directly above the track list in the Library screen.
 */
@Composable
private fun LibraryUnifiedAlbumsRow(
  albums: List<AlbumInfo>,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  animateEntranceOnFirstLoad: Boolean = false,
  multiSelectMode: Boolean = false,
  selectedAlbumIds: Set<String> = emptySet(),
  pinnedAlbumIds: Set<String> = emptySet(),
  onTogglePinAlbum: (String) -> Unit = {},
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
  val accentColor = if (darkTheme) Color(0xFF7B8CFF) else MaterialTheme.colorScheme.primary

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("library_unified_albums_row"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(id = R.string.library_tab_albums),
        style = MaterialTheme.typography.titleMedium.copy(
          fontSize = 17.sp,
          fontWeight = FontWeight.ExtraBold
        ),
        color = MaterialTheme.colorScheme.onSurface
      )
      Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (albums.size > 3) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable { onSeeAllAlbumsClick() }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Text(
              text = "See all (${albums.size})",
              style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
              ),
              color = accentColor
            )
          }
        }
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable { onCreateAlbumClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
          Text(
            text = "+ " + stringResource(id = R.string.album_new_button),
            style = MaterialTheme.typography.labelLarge.copy(
              fontSize = 14.sp,
              fontWeight = FontWeight.ExtraBold
            ),
            color = accentColor
          )
        }
      }
    }

    Row(
      modifier = Modifier
        .fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      topAlbums.forEachIndexed { idx, album ->
        LibraryAlbumGridCard(
          album = album,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          animateEntranceOnFirstLoad = animateEntranceOnFirstLoad,
          entranceIndex = idx,
          isHiddenForFlight = flyingAlbumId == album.albumId,
          pulseRing = pulsingAlbumId == album.albumId,
          multiSelectMode = multiSelectMode,
          isSelected = album.albumId in selectedAlbumIds,
          isPinned = album.albumId in pinnedAlbumIds,
          onTogglePin = { onTogglePinAlbum(album.albumId) },
          onCoverBoundsMeasured = { rect -> onCoverBoundsMeasured(album.albumId, rect) },
          onPulseFinished = { onPulseFinished(album.albumId) },
          onClick = { onAlbumClick(album) },
          onLongClick = { onAlbumLongClick(album) },
          modifier = Modifier.weight(1f)
        )
      }

      val remainingSlots = (3 - topAlbums.size).coerceAtLeast(0)
      for (slotIdx in 0 until remainingSlots) {
        LibraryNewAlbumSlotCard(
          slotIndex = slotIdx,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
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
  reducedMotion: Boolean = false,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val cardShape = RoundedCornerShape(24.dp)
  val coverShape = RoundedCornerShape(18.dp)
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed && !reducedMotion) 0.95f else 1f,
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 340, easing = AurixLibEase),
    label = "new_album_card_press"
  )
  val liquidGlass = LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val customTint = liquidGlass.tintPreset.fixedColor
  val tintMix = if (customTint != null) glassStyle.tintStrength else if (glassStyle.isPrism) 0.10f else 0f
  val cardFillBrush = remember(darkTheme, opacityScale, customTint, glassStyle) {
    if (darkTheme) {
      val baseTop = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF0A0D18) else Color(0xFF1A2236)
      val baseBot = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF05070E) else Color(0xFF0D1322)
      val topColor = if (customTint != null) androidx.compose.ui.graphics.lerp(baseTop, customTint, tintMix) else baseTop
      val botColor = if (customTint != null) androidx.compose.ui.graphics.lerp(baseBot, customTint, tintMix * 0.8f) else baseBot
      Brush.verticalGradient(
        listOf(
          topColor.copy(alpha = (0.28f * opacityScale).coerceIn(0.05f, 0.72f)),
          botColor.copy(alpha = (0.18f * opacityScale).coerceIn(0.03f, 0.62f))
        )
      )
    } else {
      val topColor = if (customTint != null) androidx.compose.ui.graphics.lerp(Color.White, customTint, tintMix * 0.32f) else Color.White
      val botColor = if (customTint != null) androidx.compose.ui.graphics.lerp(Color(0xFFF1F5FF), customTint, tintMix * 0.42f) else Color(0xFFF1F5FF)
      Brush.verticalGradient(
        listOf(
          topColor.copy(alpha = (0.56f * opacityScale).coerceIn(0.08f, 0.86f)),
          botColor.copy(alpha = (0.40f * opacityScale).coerceIn(0.06f, 0.78f))
        )
      )
    }
  }
  val borderScale = (opacityScale * glassStyle.borderBoost).coerceIn(0.50f, 1.45f)
  val cardBorderBrush = when {
    glassStyle.isPrism -> Brush.linearGradient(
      listOf(
        Color(0xFF67E8F9).copy(alpha = (0.58f * borderScale).coerceIn(0.24f, 0.90f)),
        Color.White.copy(alpha = (0.52f * borderScale).coerceIn(0.22f, 0.88f)),
        Color(0xFFC084FC).copy(alpha = (0.50f * borderScale).coerceIn(0.20f, 0.85f))
      )
    )
    customTint != null -> Brush.verticalGradient(
      listOf(
        androidx.compose.ui.graphics.lerp(customTint, Color.White, if (darkTheme) 0.42f else 0.50f).copy(alpha = (0.62f * borderScale).coerceIn(0.20f, 0.90f)),
        customTint.copy(alpha = (0.28f * borderScale).coerceIn(0.09f, 0.55f))
      )
    )
    darkTheme -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = (0.34f * borderScale).coerceIn(0.12f, 0.56f)),
        Color.White.copy(alpha = (0.10f * borderScale).coerceIn(0.04f, 0.22f))
      )
    )
    else -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = (0.92f * borderScale).coerceIn(0.42f, 1.0f)),
        Color(0xFF94A3B8).copy(alpha = (0.24f * borderScale).coerceIn(0.08f, 0.42f))
      )
    )
  }
  val coverGradient = if (slotIndex == 0) {
    Brush.linearGradient(
      colors = listOf(
        (customTint ?: Color(0xFF7B8CFF)).copy(alpha = if (darkTheme) 0.22f else 0.16f),
        Color(0xFFA47BFF).copy(alpha = if (darkTheme) 0.12f else 0.08f)
      )
    )
  } else {
    Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = if (darkTheme) 0.08f else 0.36f),
        Color.White.copy(alpha = if (darkTheme) 0.03f else 0.18f)
      )
    )
  }

  Column(
    modifier = modifier
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
        transformOrigin = TransformOrigin(0.5f, 0.5f)
      }
      .clip(cardShape)
      .background(cardFillBrush)
      .border(1.dp, cardBorderBrush, cardShape)
      .clickable(
        interactionSource = interactionSource,
        indication = LocalIndication.current,
        role = Role.Button,
        onClick = onClick
      )
      .padding(7.dp),
    verticalArrangement = Arrangement.spacedBy(7.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aspectRatio(1f)
        .clip(coverShape)
        .background(coverGradient)
        .border(0.9.dp, Color.White.copy(alpha = if (darkTheme) 0.24f else 0.85f), coverShape),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = if (slotIndex == 0) Icons.Rounded.Add else Icons.Rounded.Album,
        contentDescription = stringResource(id = R.string.album_new_button),
        tint = if (slotIndex == 0) Color.White else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.size(28.dp)
      )
    }

    Column(
      modifier = Modifier.padding(start = 3.dp, end = 3.dp, bottom = 2.dp),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = if (slotIndex == 0) stringResource(id = R.string.album_new_button) else stringResource(id = R.string.library_tab_albums),
        style = MaterialTheme.typography.labelMedium.copy(
          fontSize = 13.5.sp,
          lineHeight = 16.sp,
          fontWeight = FontWeight.ExtraBold
        ),
        color = if (slotIndex == 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = if (slotIndex == 0) "Create" else "Custom cover",
        style = MaterialTheme.typography.bodySmall.copy(
          fontSize = 11.5.sp,
          lineHeight = 14.sp,
          fontWeight = FontWeight.Bold
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.76f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * 3-Column Glass Album Card matching aurix-library-liquid-glass.html:
 * - Rounded 24dp glass frame with lightweight opaque-fallback fill (zero per-card blur for 60fps).
 * - Square aspectRatio(1f) cover box (18dp radius), bottom-right track badge, top-left animated check badge.
 * - 500ms long press triggers multi-select with light haptic tap; first-load-only entrance animation.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryAlbumGridCard(
  album: AlbumInfo,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  animateEntranceOnFirstLoad: Boolean = false,
  entranceIndex: Int = 0,
  isHiddenForFlight: Boolean = false,
  pulseRing: Boolean = false,
  multiSelectMode: Boolean = false,
  isSelected: Boolean = false,
  isPinned: Boolean = false,
  onTogglePin: (() -> Unit)? = null,
  onCoverBoundsMeasured: (Rect) -> Unit = {},
  onPulseFinished: () -> Unit = {},
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val cardShape = RoundedCornerShape(24.dp)
  val coverShape = RoundedCornerShape(18.dp)
  val coverUrl = album.coverUrl
  val savedPreset = remember(album.albumId, coverUrl) {
    if (coverUrl.isNullOrBlank()) AlbumCoverPresetStore.getPresetOrNull(context, album.albumId) else null
  }
  val haptic = LocalHapticFeedback.current
  val view = LocalView.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()

  // Exact 500ms long-press configuration preserving accessibility and ripple feedback
  val baseViewConfig = LocalViewConfiguration.current
  val viewConfig500ms = remember(baseViewConfig) {
    object : ViewConfiguration {
      override val longPressTimeoutMillis: Long get() = 500L
      override val doubleTapTimeoutMillis: Long get() = baseViewConfig.doubleTapTimeoutMillis
      override val doubleTapMinTimeMillis: Long get() = baseViewConfig.doubleTapMinTimeMillis
      override val touchSlop: Float get() = baseViewConfig.touchSlop
      override val minimumTouchTargetSize: DpSize get() = baseViewConfig.minimumTouchTargetSize
    }
  }

  // First-load-only entrance animation (translateY 14dp->0, scale 0.97->1, alpha 0->1, staggered by min(idx, 8)*35ms)
  val entranceProgress = remember {
    Animatable(if (animateEntranceOnFirstLoad && !reducedMotion) 0f else 1f)
  }
  LaunchedEffect(Unit) {
    if (animateEntranceOnFirstLoad && !reducedMotion && entranceProgress.value < 1f) {
      delay((entranceIndex.coerceAtMost(8) * 35L))
      entranceProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = AurixLibEase)
      )
    }
  }

  val cardScale by animateFloatAsState(
    targetValue = when {
      isPressed && !reducedMotion -> 0.95f
      isSelected && !reducedMotion -> 0.96f
      else -> 1f
    },
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 340, easing = AurixLibEase),
    label = "album_card_press_scale"
  )

  val checkVisibilityProgress by animateFloatAsState(
    targetValue = if (multiSelectMode) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 320, easing = AurixLibEase),
    label = "album_card_check_vis"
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
      delay(350L)
      ringProgress.snapTo(0f)
      onPulseFinished()
    } else {
      ringProgress.snapTo(0f)
      ringProgress.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 760, easing = AurixLibEase)
      )
      ringProgress.snapTo(0f)
      onPulseFinished()
    }
  }

  val primaryAccent = MaterialTheme.colorScheme.primary
  val selectionRingColor = Color(0xFF7B8CFF)
  val lightAccent = androidx.compose.ui.graphics.lerp(primaryAccent, Color.White, 0.32f)

  val liquidGlass = LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val customTint = liquidGlass.tintPreset.fixedColor
  val tintMix = if (customTint != null) glassStyle.tintStrength else if (glassStyle.isPrism) 0.10f else 0f

  val cardFillBrush = remember(darkTheme, opacityScale, customTint, glassStyle) {
    if (darkTheme) {
      val baseTop = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF0A0D18) else Color(0xFF1A2236)
      val baseBot = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF05070E) else Color(0xFF0D1322)
      val topColor = if (customTint != null) androidx.compose.ui.graphics.lerp(baseTop, customTint, tintMix) else baseTop
      val botColor = if (customTint != null) androidx.compose.ui.graphics.lerp(baseBot, customTint, tintMix * 0.8f) else baseBot
      Brush.verticalGradient(
        listOf(
          topColor.copy(alpha = (0.28f * opacityScale).coerceIn(0.05f, 0.72f)),
          botColor.copy(alpha = (0.18f * opacityScale).coerceIn(0.03f, 0.62f))
        )
      )
    } else {
      val topColor = if (customTint != null) androidx.compose.ui.graphics.lerp(Color.White, customTint, tintMix * 0.32f) else Color.White
      val botColor = if (customTint != null) androidx.compose.ui.graphics.lerp(Color(0xFFF1F5FF), customTint, tintMix * 0.42f) else Color(0xFFF1F5FF)
      Brush.verticalGradient(
        listOf(
          topColor.copy(alpha = (0.56f * opacityScale).coerceIn(0.08f, 0.86f)),
          botColor.copy(alpha = (0.40f * opacityScale).coerceIn(0.06f, 0.78f))
        )
      )
    }
  }
  val borderScale = (opacityScale * glassStyle.borderBoost).coerceIn(0.50f, 1.45f)
  val cardBorderBrush = when {
    isSelected -> Brush.verticalGradient(listOf(selectionRingColor, selectionRingColor.copy(alpha = 0.72f)))
    isPinned -> Brush.verticalGradient(listOf(primaryAccent.copy(alpha = 0.85f), primaryAccent.copy(alpha = 0.32f)))
    glassStyle.isPrism -> Brush.linearGradient(
      listOf(
        Color(0xFF67E8F9).copy(alpha = (0.58f * borderScale).coerceIn(0.24f, 0.90f)),
        Color.White.copy(alpha = (0.52f * borderScale).coerceIn(0.22f, 0.88f)),
        Color(0xFFC084FC).copy(alpha = (0.50f * borderScale).coerceIn(0.20f, 0.85f))
      )
    )
    customTint != null -> Brush.verticalGradient(
      listOf(
        androidx.compose.ui.graphics.lerp(customTint, Color.White, if (darkTheme) 0.42f else 0.50f).copy(alpha = (0.62f * borderScale).coerceIn(0.20f, 0.90f)),
        customTint.copy(alpha = (0.28f * borderScale).coerceIn(0.09f, 0.55f))
      )
    )
    darkTheme -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = (0.34f * borderScale).coerceIn(0.12f, 0.56f)),
        Color.White.copy(alpha = (0.10f * borderScale).coerceIn(0.04f, 0.22f))
      )
    )
    else -> Brush.verticalGradient(
      listOf(
        Color.White.copy(alpha = (0.92f * borderScale).coerceIn(0.42f, 1.0f)),
        Color(0xFF94A3B8).copy(alpha = (0.24f * borderScale).coerceIn(0.08f, 0.42f))
      )
    )
  }
  val density = LocalDensity.current
  val enterOffsetPx = with(density) { 14.dp.toPx() }

  CompositionLocalProvider(LocalViewConfiguration provides viewConfig500ms) {
    Column(
      modifier = modifier
        .graphicsLayer {
          val e = entranceProgress.value
          val enterScale = lerp(0.97f, 1f, e)
          val totalScale = cardScale * enterScale
          scaleX = totalScale
          scaleY = totalScale
          translationY = (1f - e) * enterOffsetPx
          alpha = e
          transformOrigin = TransformOrigin(0.5f, 0.5f)
        }
        .clip(cardShape)
        .background(cardFillBrush)
        .border(if (isSelected) 2.5.dp else 1.dp, cardBorderBrush, cardShape)
        .combinedClickable(
          interactionSource = interactionSource,
          indication = ripple(color = selectionRingColor),
          role = Role.Button,
          onClickLabel = album.title,
          onLongClickLabel = stringResource(id = R.string.library_multiselect_short),
          onClick = onClick,
          onLongClick = {
            performLightLibraryTap(view, haptic)
            onLongClick()
          }
        )
        .padding(7.dp)
        .testTag("library_album_card_${album.albumId}"),
      verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(1f)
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
                  savedPreset.resolveStartColor(selectionRingColor),
                  savedPreset.resolveEndColor(Color(0xFFA47BFF))
                )
              } else {
                listOf(
                  selectionRingColor.copy(alpha = 0.88f),
                  Color(0xFF4C3594)
                )
              }
            )
          )
          .border(
            width = if (pulseRing && ringProgress.value > 0.01f) 1.5.dp else 0.9.dp,
            color = if (pulseRing && ringProgress.value > 0.01f) {
              lightAccent.copy(alpha = (1f - ringProgress.value * 0.6f).coerceIn(0.2f, 1f))
            } else {
              Color.White.copy(alpha = if (darkTheme) 0.24f else 0.78f)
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

        if (!multiSelectMode && onTogglePin != null) {
          IconButton(
            onClick = {
              performLightLibraryTap(view, haptic)
              onTogglePin()
            },
            modifier = Modifier
              .align(Alignment.TopEnd)
              .minimumInteractiveComponentSize()
              .testTag("pin_album_${album.albumId}")
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(
                  if (isPinned) primaryAccent.copy(alpha = 0.92f)
                  else Color(0xFF120A24).copy(alpha = 0.48f)
                )
                .border(
                  0.8.dp,
                  Color.White.copy(alpha = if (isPinned) 0.75f else 0.25f),
                  CircleShape
                )
            ) {
              Icon(
                imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                contentDescription = stringResource(
                  id = if (isPinned) R.string.library_unpin_cd else R.string.library_pin_cd
                ),
                tint = Color.White,
                modifier = Modifier.size(13.dp)
              )
            }
          }
        }

        if (checkVisibilityProgress > 0.01f) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .align(Alignment.TopStart)
              .padding(6.dp)
              .graphicsLayer {
                val sc = lerp(0.72f, 1f, checkVisibilityProgress)
                scaleX = sc
                scaleY = sc
                alpha = checkVisibilityProgress
              }
              .size(22.dp)
              .clip(CircleShape)
              .background(if (isSelected) selectionRingColor else Color(0xFF120A24).copy(alpha = 0.54f))
              .border(1.4.dp, Color.White.copy(alpha = if (isSelected) 0.92f else 0.65f), CircleShape)
          ) {
            if (isSelected) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
              )
            }
          }
        }

        if (album.tracks.isNotEmpty()) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(6.dp)
              .clip(CircleShape)
              .background(Color(0xFF120A24).copy(alpha = 0.56f))
              .border(0.8.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              .padding(horizontal = 7.dp, vertical = 2.dp)
          ) {
            Text(
              text = album.tracks.size.toString(),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold
              ),
              color = Color.White,
              maxLines = 1
            )
          }
        }
      }

      Column(
        modifier = Modifier.padding(start = 3.dp, end = 3.dp, bottom = 2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Text(
          text = album.title,
          style = MaterialTheme.typography.labelMedium.copy(
            fontSize = 13.5.sp,
            lineHeight = 16.sp,
            fontWeight = FontWeight.ExtraBold
          ),
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = album.artist,
          style = MaterialTheme.typography.bodySmall.copy(
            fontSize = 11.5.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Bold
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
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
  isBatchDownloadingLyrics: Boolean,
  hasLocalSongs: Boolean,
  hasRecentlyPlayed: Boolean,
  canOpenSpotifyImporter: Boolean,
  onDismiss: () -> Unit,
  onOpenStudioHub: () -> Unit,
  onToggleMultiSelect: () -> Unit,
  onOpenSpotifyOrLinkImporter: () -> Unit,
  onOpenLibraryCleaner: () -> Unit,
  onFindMissingLocalCovers: () -> Unit,
  onDownloadAllLyricsOffline: () -> Unit,
  onImportM3uPlaylist: () -> Unit,
  onExportLibraryM3u: () -> Unit,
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
            durationMillis = 360,
            easing = AurixLibEase
          )
        )
      }
    } else if (renderPopover) {
      if (reducedMotion) {
        progressAnim.snapTo(0f)
      } else {
        progressAnim.animateTo(
          targetValue = 0f,
          animationSpec = tween(durationMillis = 300, easing = AurixLibEase)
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
  val cardShape = RoundedCornerShape(24.dp)

  val liquidGlass = LocalAurixLiquidGlass.current
  val enterLiftPx = with(density) { 8.dp.toPx() }
  val topGlossAlpha = if (darkTheme) {
    (0.11f * liquidGlass.resolvedOpacityScale()).coerceIn(0.03f, 0.18f)
  } else {
    (0.32f * liquidGlass.resolvedOpacityScale()).coerceIn(0.10f, 0.52f)
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        if (darkTheme) Color(0xFF06040E).copy(alpha = 0.36f * p)
        else Color(0xFF0F172A).copy(alpha = 0.14f * p)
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
        .widthIn(min = 236.dp, max = 276.dp)
        .graphicsLayer {
          val scale = lerp(0.84f, 1f, p)
          scaleX = scale
          scaleY = scale
          translationY = (1f - p) * -enterLiftPx
          alpha = p
          transformOrigin = TransformOrigin(1f, 0f)
        }
        .aurixCrystalGlass(
          shape = cardShape,
          darkTheme = darkTheme,
          tone = AurixCrystalTone.NEUTRAL,
          tintColor = primaryAccent,
          cornerRadiusHint = 24.dp,
          isOverlay = true
        )
        .drawBehind {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = topGlossAlpha),
                Color.Transparent,
                Color.White.copy(alpha = topGlossAlpha * 0.45f)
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
          .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        var rowStagger = 0
        LibraryGlassToolMenuRow(
          icon = Icons.Rounded.AutoAwesome,
          label = stringResource(id = R.string.studio_hub_title),
          tileColor = studioViolet,
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          staggerDelayMs = (rowStagger++) * 40,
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
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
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
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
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
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
            onClick = {
              onDismiss()
              onOpenLibraryCleaner()
            },
            modifier = Modifier.testTag("library_cleaner_button")
          )
        }

        if (selectedTab in 0..2) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.AutoAwesome,
            label = stringResource(id = R.string.library_find_covers_action),
            countBadge = coverlessLocalCount.takeIf { it > 0 },
            isLoading = isFindingLocalCovers,
            enabled = true,
            tileColor = primaryAccent,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
            onClick = {
              onDismiss()
              onFindMissingLocalCovers()
            },
            modifier = Modifier.testTag("library_find_covers_menu_item")
          )

          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.Lyrics,
            label = stringResource(id = R.string.batch_lyrics_menu_action),
            isLoading = isBatchDownloadingLyrics,
            enabled = !isBatchDownloadingLyrics,
            tileColor = Color(0xFF43C7F4),
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
            onClick = {
              onDismiss()
              onDownloadAllLyricsOffline()
            },
            modifier = Modifier.testTag("library_batch_lyrics_menu_item")
          )
        }

        if (selectedTab in listOf(0, 3)) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.FileDownload,
            label = stringResource(id = R.string.m3u_import_action),
            tileColor = Color(0xFF22C55E),
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
            onClick = {
              onDismiss()
              onImportM3uPlaylist()
            },
            modifier = Modifier.testTag("library_import_m3u_menu_item")
          )
          if (hasLocalSongs) {
            LibraryGlassMenuDivider(darkTheme = darkTheme)
            LibraryGlassToolMenuRow(
              icon = Icons.Rounded.FileUpload,
              label = stringResource(id = R.string.m3u_export_library_action),
              tileColor = Color(0xFF43C7F4),
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              staggerDelayMs = (rowStagger++) * 40,
              onClick = {
                onDismiss()
                onExportLibraryM3u()
              },
              modifier = Modifier.testTag("library_export_m3u_menu_item")
            )
          }
        }

        if (selectedTab == 2 && hasRecentlyPlayed) {
          LibraryGlassMenuDivider(darkTheme = darkTheme)
          LibraryGlassToolMenuRow(
            icon = Icons.Rounded.GraphicEq,
            label = stringResource(id = R.string.insights_pill_title),
            tileColor = primaryAccent,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            staggerDelayMs = (rowStagger++) * 40,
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
  reducedMotion: Boolean = false,
  staggerDelayMs: Int = 0,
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
  val itemEnter = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      itemEnter.snapTo(1f)
    } else {
      itemEnter.snapTo(0f)
      delay(staggerDelayMs.toLong())
      itemEnter.animateTo(1f, tween(durationMillis = 340, easing = AurixLibEase))
    }
  }
  val enterVal = itemEnter.value.coerceIn(0f, 1f)
  val rowOffsetPx = with(LocalDensity.current) { 6.dp.toPx() }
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
    animationSpec = tween(durationMillis = 300, easing = AurixLibEase),
    label = "library_glass_tool_row_bg"
  )
  val rowShape = RoundedCornerShape(18.dp)
  val tileShape = RoundedCornerShape(12.dp)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.11f) else Color.White.copy(alpha = 0.84f)
  val inkColor = if (darkTheme) Color(0xFFF4F2FB) else Color(0xFF0F172A)

  Row(
    modifier = modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .graphicsLayer {
        alpha = enterVal
        translationY = (1f - enterVal) * -rowOffsetPx
      }
      .aurixLiquidTouch(
        interactionSource = interactionSource,
        enabled = enabled,
        pressedScale = 0.95f,
        hoveredScale = 1.015f,
        glowShape = rowShape,
        touchGlowAlpha = 0.12f
      )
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
        fontWeight = FontWeight.ExtraBold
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

@Composable
private fun libraryTrackSortLabel(order: LibraryTrackSortOrder): String = when (order) {
  LibraryTrackSortOrder.RECENT -> stringResource(id = R.string.library_sort_recent)
  LibraryTrackSortOrder.TITLE_AZ -> stringResource(id = R.string.library_sort_title_az)
  LibraryTrackSortOrder.ARTIST_AZ -> stringResource(id = R.string.library_sort_artist_az)
  LibraryTrackSortOrder.DURATION_DESC -> stringResource(id = R.string.library_sort_longest)
  LibraryTrackSortOrder.MOST_PLAYED -> stringResource(id = R.string.library_sort_most_played)
}

@Composable
private fun libraryAlbumSortLabel(order: LibraryAlbumSortOrder): String = when (order) {
  LibraryAlbumSortOrder.RECENT -> stringResource(id = R.string.library_sort_pinned_recent)
  LibraryAlbumSortOrder.TITLE_AZ -> stringResource(id = R.string.library_sort_title_az)
  LibraryAlbumSortOrder.ARTIST_AZ -> stringResource(id = R.string.library_sort_artist_az)
  LibraryAlbumSortOrder.TRACK_COUNT_DESC -> stringResource(id = R.string.library_sort_most_tracks)
  LibraryAlbumSortOrder.YEAR_DESC -> stringResource(id = R.string.library_sort_newest_year)
}



