package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.InstalledAppInfo
import com.example.data.RemoteVersionInfo
import com.example.data.UpdateDownloadErrorKind
import com.example.data.UpdateMainAction
import com.example.data.UpdateManager
import com.example.data.UpdateStage
import com.example.data.UpdateUiState
import kotlinx.coroutines.delay
import com.example.playback.AudioOutputRoute
import com.example.playback.CrossfadeSettings
import com.example.playback.EqPreset
import com.example.playback.EqualizerUiState
import com.example.ui.glass.AurixCrystalTone
import com.example.ui.glass.AurixGlassStyle
import com.example.ui.glass.AurixGlassTint
import com.example.ui.glass.AurixLiquidGlassConfig
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.LocalAurixCrystalShimmerPhase
import com.example.ui.glass.LocalAurixHazeState
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.SegOption
import com.example.ui.glass.aurixCrystalGlass
import com.example.ui.glass.aurixCrystalGlassButton
import com.example.ui.glass.aurixGlassHazeStyle
import com.example.ui.glass.aurixLiquidTouch
import com.example.ui.theme.*
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt

private enum class SettingsCategory(
  val id: String,
  @StringRes val labelRes: Int
) {
  ALL("all", R.string.settings_cat_all),
  APPEARANCE("appearance", R.string.settings_cat_appearance),
  AUDIO("audio", R.string.settings_cat_audio),
  LYRICS("lyrics", R.string.settings_cat_lyrics),
  WIDGETS("widgets", R.string.settings_cat_widgets),
  UPDATES("updates", R.string.settings_cat_updates)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
  currentTheme: String,
  currentAccentHex: String,
  currentLanguage: String,
  dynamicBg: Boolean,
  reducedMotion: Boolean,
  darkTheme: Boolean,
  hasCurrentSong: Boolean,
  githubOwner: String,
  githubRepo: String,
  updateUiState: UpdateUiState,
  onGithubOwnerChanged: (String) -> Unit,
  onGithubRepoChanged: (String) -> Unit,
  onCheckUpdate: (Context) -> Unit,
  onDownloadOrInstallUpdate: (Context) -> Unit,
  onPauseDownload: () -> Unit,
  onCancelDownload: () -> Unit,
  onRetryUpdate: () -> Unit,
  onOpenInstallSettings: () -> Unit,
  onRestartApp: (Context) -> Unit,
  onOpenGitHubRepo: (Context) -> Unit,
  onThemeChanged: (String) -> Unit,
  onAccentChanged: (String) -> Unit,
  onLanguageChanged: (String) -> Unit,
  onDynamicBgChanged: (Boolean) -> Unit,
  onReducedMotionChanged: (Boolean) -> Unit,
  equalizerState: EqualizerUiState = EqualizerUiState(),
  onToggleEqualizer: (Boolean) -> Unit = {},
  onSelectEqPreset: (EqPreset) -> Unit = {},
  onEqBandLevelChanged: (Int, Int) -> Unit = { _, _ -> },
  onEqBassBoostChanged: (Int) -> Unit = {},
  onEqVirtualizerChanged: (Int) -> Unit = {},
  onResetEq: () -> Unit = {},
  onToggleLoudnessNorm: (Boolean) -> Unit = {},
  onLoudnessTargetGainChanged: (Int) -> Unit = {},
  onReplayGainModeChanged: (com.example.playback.ReplayGainMode) -> Unit = {},
  onReplayGainPreampChanged: (Float) -> Unit = {},
  onReplayGainPreventClippingChanged: (Boolean) -> Unit = {},
  onToggleAutoBtEq: (Boolean) -> Unit = {},
  onSelectRoutePreset: (AudioOutputRoute, EqPreset) -> Unit = { _, _ -> },
  onEqBandModeChanged: (com.example.playback.EqBandMode) -> Unit = {},
  onSelectAudioFxPreset: (com.example.playback.AudioFxPreset) -> Unit = {},
  onFxSpeedChanged: (Float) -> Unit = {},
  onPitchSemitonesChanged: (Float) -> Unit = {},
  onReverbPresetChanged: (com.example.playback.ReverbPreset) -> Unit = {},
  crossfadeSettings: CrossfadeSettings = CrossfadeSettings(),
  onCrossfadeSecondsChanged: (Int) -> Unit = {},
  onCrossfadeManualSkipChanged: (Boolean) -> Unit = {},
  onGaplessPlaybackChanged: (Boolean) -> Unit = {},
  onSkipSilenceChanged: (Boolean) -> Unit = {},
  hiddenSongsCount: Int = 0,
  blockedArtistsCount: Int = 0,
  onClearHiddenAndBlocked: () -> Unit = {},
  logoState: UpdateLogoState = UpdateLogoState.Idle,
  onStartUpdateLogoIntro: () -> Unit = {},
  nowPlayingVisualizerEnabled: Boolean = true,
  onNowPlayingVisualizerChanged: (Boolean) -> Unit = {},
  autoCleanYoutubeTitles: Boolean = true,
  onAutoCleanYoutubeTitlesChanged: (Boolean) -> Unit = {},
  dynamicBgDim: Float = com.example.data.PreferencesManager.DEFAULT_DYNAMIC_BG_DIM,
  dynamicBgGlass: Float = com.example.data.PreferencesManager.DEFAULT_DYNAMIC_BG_GLASS,
  dynamicBgBlur: Float = com.example.data.PreferencesManager.DEFAULT_DYNAMIC_BG_BLUR,
  onDynamicBgDimChanged: (Float) -> Unit = {},
  onDynamicBgGlassChanged: (Float) -> Unit = {},
  onDynamicBgBlurChanged: (Float) -> Unit = {},
  onDynamicBgSliderReleased: () -> Unit = {},
  onResetDynamicBgCustomization: () -> Unit = {},
  appLyricsAnim: com.example.lyrics.LyricsAnimationStyle = com.example.lyrics.LyricsAnimationStyle.SLIDE_UP,
  widgetLyricsAnim: com.example.lyrics.LyricsAnimationStyle = com.example.lyrics.LyricsAnimationStyle.SLIDE_UP,
  khmerLyricsFont: com.example.ui.theme.KhmerLyricsFont = com.example.ui.theme.KhmerLyricsFont.KANTUMRUY_PRO,
  onSelectLyricsAnimBoth: (com.example.lyrics.LyricsAnimationStyle) -> Unit = {},
  onSelectLyricsAnimApp: (com.example.lyrics.LyricsAnimationStyle) -> Unit = {},
  onSelectLyricsAnimWidget: (com.example.lyrics.LyricsAnimationStyle) -> Unit = {},
  onSelectKhmerLyricsFont: (com.example.ui.theme.KhmerLyricsFont) -> Unit = {},
  lyricsKhmerTranslationEnabled: Boolean = false,
  onLyricsKhmerTranslationChanged: (Boolean) -> Unit = {},
  developerModeUnlocked: Boolean = false,
  developerModeEnabled: Boolean = false,
  customLyricsList: List<com.example.data.CustomLyricsEntity> = emptyList(),
  customLyricsDraftCount: Int = 0,
  currentSongTitle: String? = null,
  currentSongArtist: String? = null,
  currentSongArtworkUrl: String? = null,
  isPlaying: Boolean = false,
  @Suppress("UNUSED_PARAMETER")
  widgetCustomizerConfig: com.example.widget.WidgetCustomizerConfig = com.example.widget.WidgetCustomizerConfig.DEFAULT,
  @Suppress("UNUSED_PARAMETER")
  widgetStyle: com.example.widget.WidgetStyle = com.example.widget.WidgetStyle.GLASS,
  @Suppress("UNUSED_PARAMETER")
  onSelectWidgetStyle: (com.example.widget.WidgetStyle) -> Unit = {},
  onOpenWidgetCustomizer: () -> Unit = {},
  nowPlayingWidgetStyle: com.example.widget.NowPlayingWidgetStyle = com.example.widget.NowPlayingWidgetStyle.AURA,
  widgetMatchSystemTheme: Boolean = false,
  widgetShowLikeButton: Boolean = true,
  widgetShowLyrics: Boolean = true,
  onSelectNowPlayingWidgetStyle: (com.example.widget.NowPlayingWidgetStyle) -> Unit = {},
  onWidgetMatchSystemThemeChanged: (Boolean) -> Unit = {},
  onWidgetShowLikeButtonChanged: (Boolean) -> Unit = {},
  onWidgetShowLyricsChanged: (Boolean) -> Unit = {},
  onApplyGlassStyleToAll: (com.example.widget.WidgetGlassStyle) -> Unit = {},
  isDesktopMode: Boolean = false,
  onToggleDesktopMode: () -> Unit = {},
  autoMusicEnabled: Boolean = true,
  onAutoMusicEnabledChanged: (Boolean) -> Unit = {},
  onOpenDownloads: () -> Unit = {},
  onOpenMonthlyRecap: () -> Unit = {},
  onUnlockDeveloperMode: () -> Unit = {},
  onDeveloperModeEnabledChanged: (Boolean) -> Unit = {},
  onOpenCurrentSongLyricsEditor: () -> Unit = {},
  onDeleteCustomLyrics: (String) -> Unit = {},
  dynamicAlbumTheme: Boolean = true,
  onDynamicAlbumThemeChanged: (Boolean) -> Unit = {},
  albumDynamicPalette: com.example.ui.theme.AlbumDynamicPalette? = null,
  playerSkinId: String = AurixPlayerSkin.CLASSIC.id,
  onSelectPlayerSkin: (String) -> Unit = {},
  onApplyPlayerTheme: ((AurixPlayerSkin) -> Unit)? = null,
  playerSkinSyncApp: Boolean = true,
  onPlayerSkinSyncAppChanged: (Boolean) -> Unit = {},
  glassBlurRadiusDp: Float = com.example.data.PreferencesManager.DEFAULT_GLASS_BLUR_DP,
  glassSurfaceOpacity: Float = com.example.data.PreferencesManager.DEFAULT_GLASS_SURFACE_OPACITY,
  onGlassBlurRadiusChanged: (Float) -> Unit = {},
  onGlassSurfaceOpacityChanged: (Float) -> Unit = {},
  onResetLiquidGlass: () -> Unit = {},
  glassStyle: String = com.example.data.PreferencesManager.DEFAULT_GLASS_STYLE,
  glassTint: String = com.example.data.PreferencesManager.DEFAULT_GLASS_TINT,
  onGlassStyleChanged: (String) -> Unit = {},
  onGlassTintChanged: (String) -> Unit = {},
  performanceMode: Boolean = false,
  onPerformanceModeChanged: (Boolean) -> Unit = {},
  onOpenStudioHub: () -> Unit = {},
  backupBusy: Boolean = false,
  backupStatusMessage: String? = null,
  onExportBackupUri: (Uri) -> Unit = {},
  onImportBackupUri: (Uri) -> Unit = {},
  isBatchDownloadingLyrics: Boolean = false,
  batchLyricsProgress: Pair<Int, Int>? = null,
  localSongsCount: Int = 0,
  onDownloadAllLyricsOffline: () -> Unit = {},
  miniPlayerFreeScrollEnabled: Boolean = true,
  onMiniPlayerFreeScrollChanged: (Boolean) -> Unit = {}
) {
  val context = LocalContext.current
  val exportBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("application/json")
  ) { uri ->
    if (uri != null) onExportBackupUri(uri)
  }
  val importBackupLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) onImportBackupUri(uri)
  }
  var showAdvancedBackdropSliders by remember { mutableStateOf(false) }
  LaunchedEffect(Unit) {
    onStartUpdateLogoIntro()
  }
  val accents = listOf(
    "#EF4444" to AccentRed,
    "#EC4899" to AccentPink,
    "#007AFF" to AccentBlue,
    "#22C55E" to AccentGreen,
    "#F59E0B" to AccentAmber,
    "#14B8A6" to AccentTeal,
    "#8B5CF6" to AccentPurple
  )

  var showReleaseNotesSheet by remember { mutableStateOf(false) }
  var showKhmerReleaseNotesDialog by remember { mutableStateOf(false) }
  var showEqualizerSheet by remember { mutableStateOf(false) }
  var showCrossfadeSheet by remember { mutableStateOf(false) }
  var showCustomAccentSheet by remember { mutableStateOf(false) }
  var showPlayerSkinSheet by remember { mutableStateOf(false) }
  var showOrbiShowcaseSheet by remember { mutableStateOf(false) }
  var showResetDynamicBgConfirmDialog by remember { mutableStateOf(false) }
  var showLyricsAnimationSheet by remember { mutableStateOf(false) }
  var showDeveloperLyricsManagerSheet by remember { mutableStateOf(false) }
  var buildNumberTapCount by remember { mutableIntStateOf(0) }
  var lastBuildTapAtMs by remember { mutableLongStateOf(0L) }
  var activeDevToast by remember { mutableStateOf<android.widget.Toast?>(null) }
  var searchQuery by remember { mutableStateOf("") }
  var selectedCategory by rememberSaveable { mutableStateOf(SettingsCategory.ALL) }
  var selectedAppIcon by remember { mutableStateOf(com.example.data.IconManager.getCurrentIcon(context)) }
  val normalizedQuery = searchQuery.trim().lowercase(Locale.ROOT)
  fun matchesSection(keywords: String): Boolean {
    if (normalizedQuery.isEmpty()) return true
    val tokens = normalizedQuery.split(" ").filter { it.isNotBlank() }
    val hay = keywords.lowercase(Locale.ROOT)
    return tokens.all { hay.contains(it) }
  }
  fun categoryAllows(category: SettingsCategory): Boolean {
    return normalizedQuery.isNotEmpty() || selectedCategory == SettingsCategory.ALL || selectedCategory == category
  }
  val showUpdateSection = categoryAllows(SettingsCategory.UPDATES) &&
    matchesSection("update release version apk github download check កំណែ ទាញយក ថ្មី")
  val showThemeSection = categoryAllows(SettingsCategory.APPEARANCE) &&
    matchesSection("theme dark light amoled accent color dynamic material you album art icon orbi appearance liquid glass blur opacity frosted dock card navigation ពណ៌ រចនាប័ទ្ម រូបតំណាង កញ្ចក់ ព្រិល")
  val showBackupSection = categoryAllows(SettingsCategory.WIDGETS) &&
    matchesSection("studio widget aurix backup export import restore playlist m3u គាំទ្រ បម្រុងទុក")
  val showAudioSection = categoryAllows(SettingsCategory.AUDIO) &&
    matchesSection("audio pro eq equalizer bluetooth headphones speaker loudness normalization bass boost virtualizer crossfade dj visualizer navigation bar dynamic background blur dim glass motion mini player free scroll swipe gesture up down dismiss expand youtube clean hidden blocked playback សំឡេង តុល្យភាព ប៊្លូធូស លំនឹង អូស")
  val showLyricsSection = categoryAllows(SettingsCategory.LYRICS) &&
    matchesSection("lyrics animation khmer font dangrek kantumruy koulen noto sync translate translation language offline batch cache ទំនុកច្រៀង អក្សរ ខ្មែរ បកប្រែ ភាសា")
  val showWidgetsSection = categoryAllows(SettingsCategory.WIDGETS) &&
    matchesSection("widget home screen glass style now playing cover mini វិដ្ជិត")
  val showDesktopEngineSection = categoryAllows(SettingsCategory.AUDIO) &&
    matchesSection("desktop studio pc mode widescreen auto music engine queue recommendations ម៉ាស៊ីន កុំព្យូទ័រ")
  val showLanguageSection = categoryAllows(SettingsCategory.WIDGETS) &&
    matchesSection("language english khmer locale ភាសា ខ្មែរ អង់គ្លេស")
  val showDeveloperSection = developerModeUnlocked &&
    categoryAllows(SettingsCategory.WIDGETS) &&
    matchesSection("developer custom lyrics lrc editor debug កែ")
  val showAboutSection = categoryAllows(SettingsCategory.UPDATES) &&
    matchesSection("about build version license aurix orbi mascot lab អំពី កំណែ")
  val anySectionVisible = showUpdateSection || showThemeSection || showBackupSection || showAudioSection ||
    showLyricsSection || showWidgetsSection || showDesktopEngineSection || showLanguageSection ||
    showDeveloperSection || showAboutSection

  val isPresetAccent = remember(currentAccentHex) {
    accents.any { (hex, _) ->
      currentAccentHex.equals(hex, ignoreCase = true) ||
        (hex == "#007AFF" && currentAccentHex.equals("#3B77F5", ignoreCase = true))
    }
  }
  val activeAccentColor = MaterialTheme.colorScheme.primary
  val expandedSections = remember { mutableStateMapOf<String, Boolean>() }
  val isSectionExpanded: (String, Boolean) -> Boolean = { key, defaultOpen ->
    if (normalizedQuery.isNotEmpty() || selectedCategory != SettingsCategory.ALL) true
    else (expandedSections[key] ?: defaultOpen)
  }
  val toggleSection: (String, Boolean) -> Unit = { key, currentOpen ->
    expandedSections[key] = !currentOpen
  }
  val allCollapsibleKeys = remember(developerModeUnlocked) {
    buildList {
      add("updates")
      add("appearance")
      add("glass")
      add("backup")
      add("audio")
      add("lyrics")
      add("widgets")
      add("desktop")
      add("language")
      if (developerModeUnlocked) add("developer")
      add("about")
    }
  }
  val anyExpanded = allCollapsibleKeys.any { expandedSections[it] == true }

  val animatedProgress by animateFloatAsState(
    targetValue = when (updateUiState.stage) {
      UpdateStage.Downloading, UpdateStage.Available -> if (updateUiState.progress >= 0f) updateUiState.progress else 0.35f
      UpdateStage.Verifying, UpdateStage.Installing, UpdateStage.Done -> 1f
      else -> 0f
    },
    animationSpec = if (reducedMotion) snap() else tween(260),
    label = "apk_dl_progress"
  )

  val isDesktopStage = LocalAurixDesktopStageActive.current

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .padding(horizontal = 18.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    contentPadding = PaddingValues(
      top = (if (isDesktopStage) 0.dp else WindowInsets.statusBars.asPaddingValues().calculateTopPadding()) + 16.dp,
      bottom = if (isDesktopStage) 28.dp else if (hasCurrentSong) 195.dp else 125.dp
    )
  ) {
    // Static Header Brand Logo + Title
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          OrbiLauncherIconTile(
            icon = selectedAppIcon,
            size = 44.dp,
            cornerRadius = 14.dp,
            animated = true,
            reducedMotion = reducedMotion,
            modifier = Modifier.testTag("settings_header_orbi_icon")
          )
          Text(
            text = stringResource(id = R.string.settings_title),
            style = MaterialTheme.typography.displayLarge.copy(
              fontSize = 27.sp,
              lineHeight = 38.sp,
              fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onBackground
          )
        }
        Surface(
          shape = RoundedCornerShape(999.dp),
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        ) {
          Text(
            text = "v${updateUiState.installed.versionName}",
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
          )
        }
      }
    }

    // Live Settings Search Bar + Quick Launch Strip (v2.4.4)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var isSettingsSearchFocused by remember { mutableStateOf(false) }
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .aurixCrystalGlass(
              shape = RoundedCornerShape(20.dp),
              darkTheme = darkTheme,
              tone = AurixCrystalTone.NEUTRAL,
              isFocused = isSettingsSearchFocused,
              cornerRadiusHint = 20.dp
            )
        ) {
          TextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            singleLine = true,
            colors = TextFieldDefaults.colors(
              focusedContainerColor = Color.Transparent,
              unfocusedContainerColor = Color.Transparent,
              focusedIndicatorColor = Color.Transparent,
              unfocusedIndicatorColor = Color.Transparent,
              disabledIndicatorColor = Color.Transparent
            ),
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            },
            trailingIcon = {
              if (searchQuery.isNotEmpty()) {
                IconButton(
                  onClick = { searchQuery = "" },
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_search_clear")
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(id = R.string.cd_close_sheet),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            },
            placeholder = {
              Text(
                text = stringResource(id = R.string.settings_search_placeholder),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            },
            modifier = Modifier
              .fillMaxWidth()
              .onFocusChanged { isSettingsSearchFocused = it.isFocused }
              .testTag("settings_search_input")
          )
        }

        if (normalizedQuery.isEmpty()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            val quickItems = listOf(
              Triple(Icons.Rounded.Palette, "Themes", "settings_quick_themes" to { showPlayerSkinSheet = true }),
              Triple(Icons.Rounded.AutoAwesome, stringResource(id = R.string.studio_short_label), "settings_open_studio_hub_quick" to onOpenStudioHub),
              Triple(Icons.Rounded.DownloadForOffline, stringResource(id = R.string.settings_quick_downloads), "settings_open_downloads" to onOpenDownloads),
              Triple(Icons.Rounded.Insights, stringResource(id = R.string.settings_quick_recap), "settings_open_recap" to onOpenMonthlyRecap)
            )
            quickItems.forEach { (icon, label, tagAction) ->
              val (tag, action) = tagAction
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .weight(1f)
                  .defaultMinSize(minHeight = 66.dp)
                  .aurixCrystalGlassButton(
                    shape = RoundedCornerShape(18.dp),
                    darkTheme = darkTheme,
                    tone = AurixCrystalTone.NEUTRAL,
                    cornerRadiusHint = 18.dp,
                    pressedScale = 0.94f,
                    hoveredScale = 1.02f,
                    onClick = action
                  )
                  .testTag(tag)
              ) {
                Column(
                  modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp)
                  )
                  Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            SettingsCategory.entries.forEach { cat ->
              val isSelected = selectedCategory == cat
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .defaultMinSize(minHeight = 40.dp)
                  .aurixCrystalGlassButton(
                    shape = CircleShape,
                    darkTheme = darkTheme,
                    tone = if (isSelected) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                    tintColor = activeAccentColor,
                    isFocused = isSelected,
                    cornerRadiusHint = 20.dp,
                    pressedScale = 0.94f,
                    hoveredScale = 1.02f,
                    onClick = { selectedCategory = cat }
                  )
                  .padding(horizontal = 14.dp, vertical = 9.dp)
                  .testTag("settings_category_${cat.id}")
              ) {
                Text(
                  text = stringResource(id = cat.labelRes),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                  ),
                  color = if (isSelected) {
                    if (darkTheme) Color.White else activeAccentColor
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                  },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }

          if (selectedCategory == SettingsCategory.ALL) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(id = R.string.settings_title),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
              TextButton(
                onClick = {
                  val target = !anyExpanded
                  allCollapsibleKeys.forEach { key -> expandedSections[key] = target }
                },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("settings_expand_collapse_all")
              ) {
                Text(
                  text = if (anyExpanded) "Collapse all" else "Expand all",
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                )
              }
            }
          }
        }
      }
    }

    if (!anySectionVisible) {
      item {
        GlassCard(darkTheme = darkTheme, cornerRadius = 22.dp, modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.SearchOff,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(30.dp)
            )
            Text(
              text = stringResource(id = R.string.settings_search_no_results),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center
            )
          }
        }
      }
    }

    // Glass Update & Release Card (collapsed when idle/up to date; auto-expands during active update)
    if (showUpdateSection) {
    item {
      val updateActive = updateUiState.stage != UpdateStage.Idle && updateUiState.stage != UpdateStage.UpToDate
      val updatesExpanded = isSectionExpanded("updates", updateActive)
      if (updatesExpanded) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          if (!updateActive && normalizedQuery.isEmpty()) {
            SettingsCollapsibleHeaderOnly(
              title = stringResource(id = R.string.settings_update_title),
              subtitle = "v${updateUiState.installed.versionName} · Up to date",
              icon = Icons.Rounded.SystemUpdate,
              iconTint = MaterialTheme.colorScheme.primary,
              expanded = true,
              onToggle = { expandedSections["updates"] = false },
              darkTheme = darkTheme,
              reducedMotion = reducedMotion,
              testTag = "settings_section_header_updates"
            )
          }
          AppUpdateReleaseCard(
            logoState = logoState,
            updateUiState = updateUiState,
            animatedProgress = animatedProgress,
            darkTheme = darkTheme,
            reducedMotion = reducedMotion,
            onCheckUpdate = { onCheckUpdate(context) },
            onOpenReleaseNotes = { showReleaseNotesSheet = true },
            onOpenKhmerReleaseNotes = { showKhmerReleaseNotesDialog = true },
            onMainAction = {
              when (updateUiState.mainAction) {
                UpdateMainAction.DownloadAndInstall,
                UpdateMainAction.ResumeDownload,
                UpdateMainAction.InstallVerifiedApk -> onDownloadOrInstallUpdate(context)
                UpdateMainAction.OpenInstallSettings -> onOpenInstallSettings()
                UpdateMainAction.RestartApp -> onRestartApp(context)
                UpdateMainAction.Retry -> onRetryUpdate()
                UpdateMainAction.None -> Unit
              }
            },
            onPauseDownload = onPauseDownload,
            onResumeDownload = { onDownloadOrInstallUpdate(context) },
            onCancelDownload = onCancelDownload,
            onOpenGitHubRepo = { onOpenGitHubRepo(context) }
          )
        }
      } else {
        SettingsCollapsibleCard(
          title = stringResource(id = R.string.settings_update_title),
          subtitle = "v${updateUiState.installed.versionName} (${updateUiState.installed.versionCode}) · Tap to check",
          icon = Icons.Rounded.SystemUpdate,
          iconTint = MaterialTheme.colorScheme.primary,
          badgeText = "v${updateUiState.installed.versionName}",
          expanded = false,
          onToggle = { expandedSections["updates"] = true },
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          testTag = "settings_section_header_updates"
        ) {}
      }
    }
    }

    // Theme & Accent Glass Card
    if (showThemeSection) {
    item {
      val activePlayerSkin = remember(playerSkinId) { AurixPlayerSkin.fromId(playerSkinId) }
      val themeBadge = when (currentTheme) {
        "light" -> stringResource(id = R.string.settings_theme_light)
        "dark" -> stringResource(id = R.string.settings_theme_dark)
        "amoled" -> stringResource(id = R.string.settings_theme_amoled)
        else -> stringResource(id = R.string.settings_theme_system)
      }
      val appearanceExpanded = isSectionExpanded("appearance", false)
      SettingsCollapsibleCard(
        title = "${stringResource(id = R.string.settings_theme)} & ${stringResource(id = R.string.settings_accent)}",
        subtitle = "$themeBadge · ${activePlayerSkin.title} · ${selectedAppIcon.displayName}",
        icon = Icons.Rounded.Palette,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = themeBadge,
        expanded = appearanceExpanded,
        onToggle = { toggleSection("appearance", appearanceExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_appearance"
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = stringResource(id = R.string.settings_theme),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
              color = MaterialTheme.colorScheme.onSurface
            )
            val hazeState = LocalAurixHazeState.current
            val themeKeys = listOf("system", "light", "dark", "amoled")
            val themeOptions = listOf(
              SegOption(
                label = stringResource(id = R.string.settings_theme_system),
                testTag = "settings_theme_system"
              ),
              SegOption(
                label = stringResource(id = R.string.settings_theme_light),
                testTag = "settings_theme_light"
              ),
              SegOption(
                label = stringResource(id = R.string.settings_theme_dark),
                testTag = "settings_theme_dark"
              ),
              SegOption(
                label = stringResource(id = R.string.settings_theme_amoled),
                testTag = "settings_theme_amoled"
              )
            )
            val glassHazeStyle = aurixGlassHazeStyle(
              darkTheme = darkTheme,
              backgroundColor = MaterialTheme.colorScheme.background,
              blurRadiusDp = LocalAurixLiquidGlass.current.blurRadiusDp
            )
            GlassSegmented(
              options = themeOptions,
              selectedIndex = themeKeys.indexOf(currentTheme).let { if (it >= 0) it else 0 },
              onSelect = { idx ->
                val selectedKey = themeKeys.getOrElse(idx) { "system" }
                if (selectedKey != currentTheme) {
                  onThemeChanged(selectedKey)
                }
              },
              fillWidth = true,
              darkTheme = darkTheme,
              backdrop = if (hazeState != null) {
                Modifier.hazeChild(state = hazeState, style = glassHazeStyle)
              } else {
                Modifier
              }
            )
          }

          // Now Playing Player Skin Selector ("Pick Your Player" — Pop, Full-Bleed, Arc, Classic)
          val activePlayerSkin = remember(playerSkinId) { AurixPlayerSkin.fromId(playerSkinId) }
          Surface(
            onClick = { showPlayerSkinSheet = true },
            shape = RoundedCornerShape(18.dp),
            color = if (darkTheme) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            border = androidx.compose.foundation.BorderStroke(
              1.dp,
              MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
            ),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("settings_pick_player_skin_row")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f)
              ) {
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                  )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = "${AurixPlayerSkin.entries.size} Themes & Player Styles",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = "${activePlayerSkin.title} · ${activePlayerSkin.glowSupportBadge}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
              Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Choose Player Skin",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onDynamicAlbumThemeChanged(!dynamicAlbumTheme) }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(
                modifier = Modifier
                  .weight(1f)
                  .padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Text(
                  text = stringResource(id = R.string.settings_dynamic_album_theme),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 22.sp),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = stringResource(id = R.string.settings_dynamic_album_theme_desc),
                  style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (dynamicAlbumTheme) {
                  Row(
                    modifier = Modifier.padding(top = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    val primarySwatch = MaterialTheme.colorScheme.primary
                    val secondarySwatch = MaterialTheme.colorScheme.secondary
                    val tertiarySwatch = MaterialTheme.colorScheme.tertiary
                    listOf(primarySwatch, secondarySwatch, tertiarySwatch).forEach { swatch ->
                      Box(
                        modifier = Modifier
                          .size(14.dp)
                          .clip(CircleShape)
                          .background(swatch)
                          .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f), CircleShape)
                      )
                    }
                    Text(
                      text = stringResource(id = R.string.settings_dynamic_album_palette_label),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary
                    )
                  }
                }
              }
              Switch(
                checked = dynamicAlbumTheme,
                onCheckedChange = onDynamicAlbumThemeChanged,
                modifier = Modifier.testTag("dynamic_album_theme_toggle")
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = stringResource(id = R.string.settings_accent),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              val badgeText = if (dynamicAlbumTheme) {
                if (albumDynamicPalette?.isExtractedFromArt == true) {
                  stringResource(
                    id = R.string.settings_dynamic_album_badge_live,
                    com.example.ui.theme.AlbumPaletteThemeEngine.colorToHex(activeAccentColor)
                  )
                } else {
                  stringResource(id = R.string.settings_dynamic_album_badge_auto)
                }
              } else {
                "Custom · ${currentAccentHex.uppercase(Locale.US)}"
              }
              val badgeContentColor = if (darkTheme) lerp(activeAccentColor, Color.White, 0.25f) else activeAccentColor
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = activeAccentColor.copy(alpha = 0.16f),
                border = androidx.compose.foundation.BorderStroke(1.dp, activeAccentColor.copy(alpha = 0.38f)),
                modifier = Modifier
                  .clip(RoundedCornerShape(999.dp))
                  .clickable { showCustomAccentSheet = true }
                  .testTag("open_custom_accent_picker_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = badgeContentColor,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.Bold,
                      fontSize = 11.sp
                    ),
                    color = badgeContentColor
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              accents.forEach { (hex, color) ->
                val selected = !dynamicAlbumTheme && (
                  currentAccentHex.equals(hex, ignoreCase = true) ||
                    (hex == "#007AFF" && currentAccentHex.equals("#3B77F5", ignoreCase = true))
                  )
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable {
                      onDynamicAlbumThemeChanged(false)
                      onAccentChanged(hex)
                    }
                    .padding(6.dp)
                    .testTag("accent_dot_$hex")
                ) {
                  Box(
                    modifier = Modifier
                      .size(32.dp)
                      .clip(CircleShape)
                      .then(
                        if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape).padding(3.dp)
                        else Modifier
                      )
                      .clip(CircleShape)
                      .background(color)
                  )
                }
              }

              // Custom color wheel / palette dot
              val customSelected = !dynamicAlbumTheme && !isPresetAccent
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .clickable { showCustomAccentSheet = true }
                  .padding(6.dp)
                  .testTag("accent_dot_custom")
              ) {
                Box(
                  modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .then(
                      if (customSelected) {
                        Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape).padding(3.dp)
                      } else {
                        Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                      }
                    )
                    .clip(CircleShape)
                    .background(
                      if (customSelected) {
                        Brush.linearGradient(
                          colors = listOf(activeAccentColor, lerp(activeAccentColor, Color.White, 0.30f))
                        )
                      } else {
                        Brush.sweepGradient(
                          colors = listOf(
                            Color(0xFFEF4444),
                            Color(0xFFF59E0B),
                            Color(0xFF22C55E),
                            Color(0xFF007AFF),
                            Color(0xFF8B5CF6),
                            Color(0xFFEC4899),
                            Color(0xFFEF4444)
                          )
                        )
                      }
                    ),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = "Custom accent color",
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                  )
                }
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          AppIconPickerSection(
            reducedMotion = reducedMotion,
            onActiveIconChanged = { updatedIcon ->
              selectedAppIcon = updatedIcon
            }
          )
        }
      }
    }

    // Liquid Glass & Backdrop Blur Controls Card (applies live across all floating cards, mini-player & nav dock)
    item {
      val clampedBlur = glassBlurRadiusDp.coerceIn(0f, 40f)
      val clampedOpacity = glassSurfaceOpacity.coerceIn(0.05f, 0.80f)
      val activeGlassStyle = remember(glassStyle) { AurixGlassStyle.fromId(glassStyle) }
      val activeGlassTint = remember(glassTint) { AurixGlassTint.fromId(glassTint) }
      val previewGlassConfig = remember(clampedBlur, clampedOpacity, performanceMode, glassStyle, glassTint) {
        AurixLiquidGlassConfig(
          blurRadiusDp = if (performanceMode) 0f else clampedBlur,
          surfaceOpacity = clampedOpacity,
          glassStyleId = glassStyle,
          glassTintId = glassTint
        )
      }
      val isDefaultLiquidGlass = remember(clampedBlur, clampedOpacity, activeGlassStyle, activeGlassTint) {
        kotlin.math.abs(clampedBlur - com.example.data.PreferencesManager.DEFAULT_GLASS_BLUR_DP) < 0.5f &&
          kotlin.math.abs(clampedOpacity - com.example.data.PreferencesManager.DEFAULT_GLASS_SURFACE_OPACITY) < 0.008f &&
          activeGlassStyle == AurixGlassStyle.CLEAR &&
          activeGlassTint == AurixGlassTint.AUTO
      }
      val previewHazeState = remember { HazeState() }
      val styleBadge = stringResource(
        id = when (activeGlassStyle) {
          AurixGlassStyle.CLEAR -> R.string.settings_glass_style_clear
          AurixGlassStyle.FROSTED -> R.string.settings_glass_style_frosted
          AurixGlassStyle.SMOKED -> R.string.settings_glass_style_smoked
          AurixGlassStyle.PRISM -> R.string.settings_glass_style_prism
        }
      )
      val tintBadge = stringResource(
        id = when (activeGlassTint) {
          AurixGlassTint.AUTO -> R.string.settings_glass_tint_auto
          AurixGlassTint.CRYSTAL -> R.string.settings_glass_tint_crystal
          AurixGlassTint.CYAN -> R.string.settings_glass_tint_cyan
          AurixGlassTint.VIOLET -> R.string.settings_glass_tint_violet
          AurixGlassTint.ROSE -> R.string.settings_glass_tint_rose
          AurixGlassTint.AMBER -> R.string.settings_glass_tint_amber
          AurixGlassTint.EMERALD -> R.string.settings_glass_tint_emerald
        }
      )

      val glassExpanded = isSectionExpanded("glass", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_liquid_glass_title),
        subtitle = if (performanceMode) {
          stringResource(id = R.string.settings_performance_mode_title)
        } else {
          "$styleBadge · $tintBadge · ${clampedBlur.roundToInt()}dp · ${(clampedOpacity * 100f).roundToInt()}%"
        },
        icon = Icons.Rounded.BlurOn,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = if (performanceMode) "Fast" else "$styleBadge · ${clampedBlur.roundToInt()}dp",
        expanded = glassExpanded,
        onToggle = { toggleSection("glass", glassExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_glass"
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.BlurOn,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(18.dp)
                )
                Text(
                  text = stringResource(id = R.string.settings_liquid_glass_title),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
              Text(
                text = stringResource(id = R.string.settings_liquid_glass_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }

            if (!isDefaultLiquidGlass) {
              val resetInteraction = remember { MutableInteractionSource() }
              Surface(
                onClick = { onResetLiquidGlass() },
                interactionSource = resetInteraction,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier
                  .padding(start = 10.dp)
                  .minimumInteractiveComponentSize()
                  .aurixLiquidTouch(
                    interactionSource = resetInteraction,
                    pressedScale = 0.92f,
                    glowShape = CircleShape
                  )
                  .testTag("settings_glass_reset_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                  )
                  Text(
                    text = stringResource(id = R.string.settings_liquid_glass_reset),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                  )
                }
              }
            }
          }

          // Live Optical Liquid Glass Preview Strip (0 recompositions per frame)
          val orbDriftState: State<Float> = if (reducedMotion) {
            remember { mutableFloatStateOf(0f) }
          } else {
            val orbTransition = rememberInfiniteTransition(label = "settings_glass_orb_drift")
            orbTransition.animateFloat(
              initialValue = -1f,
              targetValue = 1f,
              animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
              ),
              label = "settings_glass_orb_phase"
            )
          }
          val previewHaptic = LocalHapticFeedback.current
          val previewPillInteraction = remember { MutableInteractionSource() }

          Box(
            modifier = Modifier
              .fillMaxWidth()
              .height(74.dp)
              .clip(RoundedCornerShape(18.dp))
              .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
                shape = RoundedCornerShape(18.dp)
              ),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .matchParentSize()
                .haze(state = previewHazeState)
                .background(
                  Brush.linearGradient(
                    colors = if (darkTheme) {
                      listOf(Color(0xFF07060D), Color(0xFF1A1138), Color(0xFF092434))
                    } else {
                      listOf(Color(0xFFE0E7FF), Color(0xFFF3E8FF), Color(0xFFCFFAFE))
                    }
                  )
                )
            ) {
              Box(
                modifier = Modifier
                  .size(64.dp)
                  .align(Alignment.CenterStart)
                  .padding(start = 14.dp)
                  .graphicsLayer {
                    val d = orbDriftState.value
                    translationX = d * 22.dp.toPx()
                    translationY = d * 4.dp.toPx()
                  }
                  .clip(CircleShape)
                  .background(Color(0xFF8B5CF6).copy(alpha = 0.85f))
              )
              Box(
                modifier = Modifier
                  .size(56.dp)
                  .align(Alignment.CenterEnd)
                  .padding(end = 18.dp)
                  .graphicsLayer {
                    val d = orbDriftState.value
                    translationX = -d * 20.dp.toPx()
                    translationY = -d * 5.dp.toPx()
                  }
                  .clip(CircleShape)
                  .background(Color(0xFF22D3EE).copy(alpha = 0.85f))
              )
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .align(Alignment.TopCenter)
                  .padding(top = 6.dp)
                  .graphicsLayer {
                    val d = orbDriftState.value
                    translationX = d * 14.dp.toPx()
                    translationY = d * 6.dp.toPx()
                  }
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
              )
            }

            // Floating Liquid Glass Pill Preview synced live to style, tint, blur & opacity via aurixCrystalGlass
            CompositionLocalProvider(LocalAurixLiquidGlass provides previewGlassConfig) {
              Row(
                modifier = Modifier
                  .padding(horizontal = 16.dp)
                  .fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .height(44.dp)
                  .aurixLiquidTouch(
                    interactionSource = previewPillInteraction,
                    pressedScale = 0.95f,
                    glowShape = CircleShape
                  )
                  .aurixCrystalGlass(
                    shape = CircleShape,
                    darkTheme = darkTheme,
                    tone = if (activeGlassTint != AurixGlassTint.AUTO) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                    tintColor = activeGlassTint.fixedColor ?: MaterialTheme.colorScheme.primary,
                    borderWidth = 1.dp,
                    enableBackdropBlur = !performanceMode,
                    isFocused = activeGlassStyle == AurixGlassStyle.PRISM,
                    cornerRadiusHint = 22.dp,
                    enableShimmer = !reducedMotion,
                    hazeStateOverride = previewHazeState,
                    isOverlay = true
                  )
                  .clickable(
                    interactionSource = previewPillInteraction,
                    indication = LocalIndication.current
                  ) {
                    previewHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                  .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Text(
                  text = stringResource(id = R.string.settings_liquid_glass_preview_label),
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = if (darkTheme) Color.White else Color(0xFF0F172A),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "$styleBadge · ${clampedBlur.roundToInt()}dp · ${(clampedOpacity * 100f).roundToInt()}%",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = previewGlassConfig.resolveTintColor(MaterialTheme.colorScheme.primary)
                )
              }
            }
          }

          // Glass Style Selector (Clear / Frost / Smoked / Prism)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(id = R.string.settings_glass_style_label),
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              AurixGlassStyle.entries.forEach { styleOption ->
                val isSelected = activeGlassStyle == styleOption
                val styleLabel = stringResource(
                  id = when (styleOption) {
                    AurixGlassStyle.CLEAR -> R.string.settings_glass_style_clear
                    AurixGlassStyle.FROSTED -> R.string.settings_glass_style_frosted
                    AurixGlassStyle.SMOKED -> R.string.settings_glass_style_smoked
                    AurixGlassStyle.PRISM -> R.string.settings_glass_style_prism
                  }
                )
                Box(
                  contentAlignment = Alignment.Center,
                  modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .defaultMinSize(minHeight = 40.dp)
                    .aurixCrystalGlassButton(
                      shape = CircleShape,
                      darkTheme = darkTheme,
                      tone = if (isSelected) AurixCrystalTone.TINTED else AurixCrystalTone.NEUTRAL,
                      tintColor = if (styleOption.isPrism) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary,
                      enableBackdropBlur = false,
                      isFocused = isSelected,
                      pressedScale = 0.95f,
                      cornerRadiusHint = 20.dp,
                      onClick = {
                        previewHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onGlassStyleChanged(styleOption.id)
                      }
                    )
                    .padding(horizontal = 6.dp, vertical = 8.dp)
                    .testTag("settings_glass_style_${styleOption.id}")
                ) {
                  Text(
                    text = styleLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                    ),
                    color = if (isSelected) {
                      if (styleOption.isPrism && darkTheme) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.onSurface
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }

          // Glass Tint Selector (Auto / Crystal / Cyan / Violet / Rose / Amber / Emerald)
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(id = R.string.settings_glass_tint_label),
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              AurixGlassTint.entries.forEach { tintOption ->
                val isSelected = activeGlassTint == tintOption
                val tintLabel = stringResource(
                  id = when (tintOption) {
                    AurixGlassTint.AUTO -> R.string.settings_glass_tint_auto
                    AurixGlassTint.CRYSTAL -> R.string.settings_glass_tint_crystal
                    AurixGlassTint.CYAN -> R.string.settings_glass_tint_cyan
                    AurixGlassTint.VIOLET -> R.string.settings_glass_tint_violet
                    AurixGlassTint.ROSE -> R.string.settings_glass_tint_rose
                    AurixGlassTint.AMBER -> R.string.settings_glass_tint_amber
                    AurixGlassTint.EMERALD -> R.string.settings_glass_tint_emerald
                  }
                )
                val dotColor = tintOption.fixedColor ?: MaterialTheme.colorScheme.primary
                Surface(
                  onClick = {
                    previewHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onGlassTintChanged(tintOption.id)
                  },
                  shape = CircleShape,
                  color = if (isSelected) {
                    dotColor.copy(alpha = if (darkTheme) 0.20f else 0.14f)
                  } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) 0.06f else 0.05f)
                  },
                  border = androidx.compose.foundation.BorderStroke(
                    width = if (isSelected) 1.3.dp else 0.8.dp,
                    color = if (isSelected) dotColor.copy(alpha = 0.80f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                  ),
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("settings_glass_tint_${tintOption.id}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Box(
                      modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                          if (tintOption == AurixGlassTint.AUTO) {
                            Brush.sweepGradient(
                              listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6), Color(0xFFF43F5E), Color(0xFF22D3EE))
                            )
                          } else {
                            Brush.linearGradient(listOf(dotColor, dotColor))
                          }
                        )
                    )
                    Text(
                      text = tintLabel,
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                      ),
                      color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1
                    )
                  }
                }
              }
            }
          }

          // Slider 1: Backdrop Blur Radius (0dp - 40dp)
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(id = R.string.settings_liquid_glass_blur_label),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
              ) {
                Text(
                  text = "${clampedBlur.roundToInt()} dp",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(horizontal = 9.dp, vertical = 3.dp)
                    .testTag("settings_glass_blur_value")
                )
              }
            }
            Slider(
              value = clampedBlur,
              onValueChange = { onGlassBlurRadiusChanged(it) },
              enabled = !performanceMode,
              valueRange = 0f..40f,
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("settings_glass_blur_slider")
            )
          }

          // Slider 2: Glass Surface Opacity (5% - 80%)
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = stringResource(id = R.string.settings_liquid_glass_opacity_label),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
              ) {
                Text(
                  text = "${(clampedOpacity * 100f).roundToInt()}%",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.primary,
                  modifier = Modifier
                    .padding(horizontal = 9.dp, vertical = 3.dp)
                    .testTag("settings_glass_opacity_value")
                )
              }
            }
            Slider(
              value = clampedOpacity,
              onValueChange = { onGlassSurfaceOpacityChanged(it) },
              valueRange = 0.05f..0.80f,
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("settings_glass_opacity_slider")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          // One-Tap Performance Mode Toggle
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onPerformanceModeChanged(!performanceMode) }
              .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Bolt,
                  contentDescription = null,
                  tint = if (performanceMode) Color(0xFF22D3EE) else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = stringResource(id = R.string.settings_performance_mode_title),
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface
                )
              }
              Text(
                text = stringResource(id = R.string.settings_performance_mode_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = performanceMode,
              onCheckedChange = onPerformanceModeChanged,
              modifier = Modifier.testTag("settings_performance_mode_toggle")
            )
          }
        }
      }
    }
    }

    // AURIX Studio Hub, Widget Studio & .aurix Backup Card
    if (showBackupSection) {
    item {
      val backupExpanded = isSectionExpanded("backup", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_studio_and_backup_title),
        subtitle = backupStatusMessage ?: stringResource(id = R.string.settings_backup_title),
        icon = Icons.Rounded.AutoAwesome,
        iconTint = Color(0xFF8B5CF6),
        expanded = backupExpanded,
        onToggle = { toggleSection("backup", backupExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_backup"
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = Color(0xFF8B5CF6),
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = stringResource(id = R.string.settings_studio_and_backup_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface
            )
          }

          FilledTonalButton(
            onClick = onOpenWidgetCustomizer,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 48.dp)
              .testTag("settings_open_widget_studio_button")
          ) {
            Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(id = R.string.studio_tile_widgets_title),
              fontWeight = FontWeight.Bold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(id = R.string.settings_backup_title),
              style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
              color = MaterialTheme.colorScheme.onSurface
            )
            Text(
              text = stringResource(id = R.string.settings_backup_desc),
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Button(
              onClick = {
                val stamp = java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US)
                  .format(java.util.Date())
                exportBackupLauncher.launch("aurix_backup_$stamp.aurix")
              },
              enabled = !backupBusy,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("settings_export_backup_button")
            ) {
              Icon(Icons.Rounded.FileUpload, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(id = R.string.settings_backup_export_btn),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            OutlinedButton(
              onClick = { importBackupLauncher.launch(arrayOf("*/*")) },
              enabled = !backupBusy,
              shape = RoundedCornerShape(16.dp),
              modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("settings_import_backup_button")
            ) {
              Icon(Icons.Rounded.FileDownload, contentDescription = null, modifier = Modifier.size(17.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(id = R.string.settings_backup_import_btn),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }

          if (!backupStatusMessage.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
              modifier = Modifier.fillMaxWidth()
            ) {
              Text(
                text = backupStatusMessage,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
              )
            }
          }
        }
      }
    }
    }

    // Now Playing Preferences Glass Card
    if (showAudioSection) {
    item {
      val eqSummary = if (equalizerState.enabled) {
        "EQ ${presetDisplayName(EqPreset.fromId(equalizerState.presetId))}"
      } else {
        "EQ Off"
      }
      val crossfadeSummary = if (crossfadeSettings.durationSeconds > 0) {
        "Crossfade ${crossfadeSettings.durationSeconds}s"
      } else {
        "Crossfade Off"
      }
      val audioExpanded = isSectionExpanded("audio", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.eq_title) + " & Playback",
        subtitle = "$eqSummary · $crossfadeSummary · Dynamic BG ${if (dynamicBg) "ON" else "OFF"}",
        icon = Icons.Rounded.GraphicEq,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = if (equalizerState.enabled) "EQ ON" else null,
        expanded = audioExpanded,
        onToggle = { toggleSection("audio", audioExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_audio"
      ) {
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onDynamicBgChanged(!dynamicBg) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_dynamic_bg),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_dynamic_bg_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = dynamicBg,
              onCheckedChange = onDynamicBgChanged,
              modifier = Modifier.testTag("dynamic_bg_toggle")
            )
          }

          val activeGlowSkin = remember(playerSkinId) { AurixPlayerSkin.fromId(playerSkinId) }
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.09f))
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(15.dp)
            )
            Text(
              text = "${activeGlowSkin.title}: ${activeGlowSkin.glowSupportDetail}",
              style = MaterialTheme.typography.labelSmall.copy(lineHeight = 15.sp),
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          val isAtDefaultGlow = remember(dynamicBgDim, dynamicBgGlass, dynamicBgBlur) {
            com.example.data.PreferencesManager.isDefaultDynamicBg(
              dim = dynamicBgDim,
              glass = dynamicBgGlass,
              blur = dynamicBgBlur
            )
          }
          val canResetGlow = !isAtDefaultGlow
          val contentAlpha = if (dynamicBg) 1f else 0.45f

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showAdvancedBackdropSliders = !showAdvancedBackdropSliders }
              .padding(horizontal = 18.dp, vertical = 10.dp)
              .testTag("dynamic_bg_advanced_toggle"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
              modifier = Modifier.weight(1f)
            ) {
              Icon(
                imageVector = Icons.Rounded.Tune,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                modifier = Modifier.size(16.dp)
              )
              Text(
                text = stringResource(id = R.string.settings_dynamic_bg_customize_title),
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Icon(
              imageVector = if (showAdvancedBackdropSliders) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          AnimatedVisibility(visible = showAdvancedBackdropSliders) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 18.dp, bottom = 14.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                  if (darkTheme) Color.White.copy(alpha = 0.05f)
                  else Color(0xFF0F172A).copy(alpha = 0.04f)
                )
                .border(
                  1.dp,
                  if (darkTheme) Color.White.copy(alpha = 0.10f)
                  else Color(0xFF0F172A).copy(alpha = 0.08f),
                  RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("dynamic_bg_customize_section"),
              verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Surface(
                  onClick = {
                    if (canResetGlow) {
                      showResetDynamicBgConfirmDialog = true
                    }
                  },
                  enabled = canResetGlow,
                  shape = CircleShape,
                  color = if (canResetGlow) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                  } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                  },
                  modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dynamic_bg_reset_button")
                ) {
                  val resetTint = if (canResetGlow) {
                    MaterialTheme.colorScheme.primary
                  } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                  }
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.RestartAlt,
                      contentDescription = null,
                      tint = resetTint,
                      modifier = Modifier.size(15.dp)
                    )
                    Text(
                      text = stringResource(id = R.string.settings_dynamic_bg_reset_button),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      color = resetTint
                    )
                  }
                }
              }

              // 1. Dim Level Slider (0-90%, default 40%)
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = stringResource(id = R.string.settings_dynamic_bg_dim_label),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                  )
                  Text(
                    text = "${(dynamicBgDim * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                    modifier = Modifier.testTag("dynamic_bg_dim_value")
                  )
                }
                Slider(
                  value = dynamicBgDim.coerceIn(0.00f, 0.90f),
                  onValueChange = { onDynamicBgDimChanged(it) },
                  onValueChangeFinished = onDynamicBgSliderReleased,
                  enabled = dynamicBg,
                  valueRange = 0.00f..0.90f,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dynamic_bg_dim_slider")
                )
              }

              // 2. Backdrop Frosted Tint Slider (0-100%, default 50%)
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = stringResource(id = R.string.settings_dynamic_bg_glass_label),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                  )
                  Text(
                    text = "${(dynamicBgGlass * 100f).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                    modifier = Modifier.testTag("dynamic_bg_glass_value")
                  )
                }
                Slider(
                  value = dynamicBgGlass.coerceIn(0.00f, 1.00f),
                  onValueChange = { onDynamicBgGlassChanged(it) },
                  onValueChangeFinished = onDynamicBgSliderReleased,
                  enabled = dynamicBg,
                  valueRange = 0.00f..1.00f,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dynamic_bg_glass_slider")
                )
              }

              // 3. Artwork Softness Slider (0-100%, default 60%)
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = stringResource(id = R.string.settings_dynamic_bg_blur_label),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
                  )
                  Text(
                    text = "${dynamicBgBlur.roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = contentAlpha),
                    modifier = Modifier.testTag("dynamic_bg_blur_value")
                  )
                }
                Slider(
                  value = dynamicBgBlur.coerceIn(0f, 100f),
                  onValueChange = { onDynamicBgBlurChanged(it) },
                  onValueChangeFinished = onDynamicBgSliderReleased,
                  enabled = dynamicBg,
                  valueRange = 0f..100f,
                  modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("dynamic_bg_blur_slider")
                )
              }
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onMiniPlayerFreeScrollChanged(!miniPlayerFreeScrollEnabled) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_mini_player_free_scroll_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_mini_player_free_scroll_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = miniPlayerFreeScrollEnabled,
              onCheckedChange = onMiniPlayerFreeScrollChanged,
              modifier = Modifier.testTag("mini_player_free_scroll_toggle")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onReducedMotionChanged(!reducedMotion) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_reduced_motion),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_reduced_motion_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = reducedMotion,
              onCheckedChange = onReducedMotionChanged,
              modifier = Modifier.testTag("reduced_motion_toggle")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onNowPlayingVisualizerChanged(!nowPlayingVisualizerEnabled) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_visualizer_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_visualizer_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = nowPlayingVisualizerEnabled,
              onCheckedChange = onNowPlayingVisualizerChanged,
              modifier = Modifier.testTag("np_visualizer_settings_toggle")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onAutoCleanYoutubeTitlesChanged(!autoCleanYoutubeTitles) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_clean_yt_titles_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_clean_yt_titles_desc),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = autoCleanYoutubeTitles,
              onCheckedChange = onAutoCleanYoutubeTitlesChanged,
              modifier = Modifier.testTag("auto_clean_yt_titles_toggle")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showEqualizerSheet = true }
              .padding(horizontal = 18.dp, vertical = 12.dp)
              .testTag("settings_equalizer_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.eq_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              val presetName = presetDisplayName(EqPreset.fromId(equalizerState.presetId))
              Text(
                text = if (equalizerState.enabled) "${stringResource(id = R.string.eq_on)} · $presetName" else stringResource(id = R.string.eq_off),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = if (equalizerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(
              imageVector = Icons.Rounded.Equalizer,
              contentDescription = null,
              tint = if (equalizerState.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          val crossfadeActive = crossfadeSettings.durationSeconds > 0
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showCrossfadeSheet = true }
              .padding(horizontal = 18.dp, vertical = 12.dp)
              .testTag("settings_crossfade_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.crossfade_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              val gaplessLabel = if (crossfadeSettings.gaplessPlaybackEnabled) {
                stringResource(id = R.string.gapless_short_on)
              } else {
                stringResource(id = R.string.gapless_short_off)
              }
              Text(
                text = if (crossfadeActive) {
                  "${stringResource(id = R.string.crossfade_seconds_active, crossfadeSettings.durationSeconds)} · $gaplessLabel"
                } else {
                  "${stringResource(id = R.string.crossfade_off)} · $gaplessLabel"
                },
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = if (crossfadeActive || crossfadeSettings.gaplessPlaybackEnabled) {
                  MaterialTheme.colorScheme.primary
                } else {
                  MaterialTheme.colorScheme.onSurfaceVariant
                }
              )
            }
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = if (crossfadeActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onGaplessPlaybackChanged(!crossfadeSettings.gaplessPlaybackEnabled) }
              .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.gapless_playback_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.gapless_playback_subtitle),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Switch(
              checked = crossfadeSettings.gaplessPlaybackEnabled,
              onCheckedChange = onGaplessPlaybackChanged,
              modifier = Modifier.testTag("settings_gapless_toggle")
            )
          }

          if (hiddenSongsCount > 0 || blockedArtistsCount > 0) {
            HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onClearHiddenAndBlocked() }
                .padding(horizontal = 18.dp, vertical = 12.dp)
                .testTag("settings_unhide_row"),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.settings_unhide_title),
                  style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = stringResource(id = R.string.settings_unhide_subtitle, hiddenSongsCount, blockedArtistsCount),
                  style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Icon(
                imageVector = Icons.Rounded.Restore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
              )
            }
          }
        }
      }
    }
    }

    // Lyrics Glass Card (Settings > Lyrics > Lyrics animation)
    if (showLyricsSection) {
    item {
      val lyricsExpanded = isSectionExpanded("lyrics", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_lyrics_section_title),
        subtitle = "${lyricsAnimDisplayName(appLyricsAnim)} · ${khmerLyricsFont.displayName}",
        icon = Icons.Rounded.Lyrics,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = if (lyricsKhmerTranslationEnabled) "ខ្មែរ ON" else null,
        expanded = lyricsExpanded,
        onToggle = { toggleSection("lyrics", lyricsExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_lyrics"
      ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { showLyricsAnimationSheet = true }
              .padding(horizontal = 18.dp, vertical = 12.dp)
              .testTag("settings_lyrics_animation_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.settings_lyrics_anim_title),
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              val animSummary = if (appLyricsAnim == widgetLyricsAnim) {
                stringResource(
                  id = R.string.settings_lyrics_anim_summary_both,
                  lyricsAnimDisplayName(appLyricsAnim)
                )
              } else {
                stringResource(
                  id = R.string.settings_lyrics_anim_summary_split,
                  lyricsAnimDisplayName(appLyricsAnim),
                  lyricsAnimDisplayName(widgetLyricsAnim)
                )
              }
              Text(
                text = animSummary,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.primary
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Icon(
              imageVector = Icons.Rounded.Lyrics,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onLyricsKhmerTranslationChanged(!lyricsKhmerTranslationEnabled) }
              .padding(horizontal = 18.dp, vertical = 14.dp)
              .testTag("settings_khmer_lyrics_translation_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
              Text(
                text = stringResource(id = R.string.settings_khmer_lyrics_translation_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.settings_khmer_lyrics_translation_sub),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = lyricsKhmerTranslationEnabled,
              onCheckedChange = onLyricsKhmerTranslationChanged,
              modifier = Modifier.testTag("settings_khmer_lyrics_translation_switch")
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          // Khmer Lyrics Font Picker (Kantumruy Pro, Koulen, Noto Sans Khmer) + Dangrek Title Font
          KhmerLyricsFontSelectorCard(
            selectedFont = khmerLyricsFont,
            darkTheme = darkTheme,
            onSelectFont = onSelectKhmerLyricsFont,
            modifier = Modifier
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .testTag("settings_khmer_lyrics_font_section")
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp)
              .aurixCrystalGlass(
                shape = RoundedCornerShape(18.dp),
                darkTheme = darkTheme,
                tone = AurixCrystalTone.TINTED,
                tintColor = activeAccentColor,
                cornerRadiusHint = 18.dp
              )
              .padding(horizontal = 14.dp, vertical = 12.dp)
              .testTag("settings_batch_lyrics_card"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.DownloadForOffline,
                contentDescription = null,
                tint = activeAccentColor,
                modifier = Modifier.size(20.dp)
              )
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = stringResource(id = R.string.batch_lyrics_title),
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = stringResource(id = R.string.batch_lyrics_subtitle),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }

            if (isBatchDownloadingLyrics && batchLyricsProgress != null) {
              val done = batchLyricsProgress.first
              val total = batchLyricsProgress.second.coerceAtLeast(1)
              val fraction = (done.toFloat() / total.toFloat()).coerceIn(0f, 1f)
              LinearProgressIndicator(
                progress = { fraction },
                color = activeAccentColor,
                trackColor = activeAccentColor.copy(alpha = 0.16f),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(4.dp)
                  .clip(CircleShape)
              )
            }

            Button(
              onClick = onDownloadAllLyricsOffline,
              enabled = !isBatchDownloadingLyrics && localSongsCount > 0,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("settings_batch_lyrics_button")
            ) {
              if (isBatchDownloadingLyrics) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = MaterialTheme.colorScheme.onPrimary,
                  modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                val done = batchLyricsProgress?.first ?: 0
                val total = (batchLyricsProgress?.second ?: 1).coerceAtLeast(1)
                Text(
                  text = stringResource(id = R.string.batch_lyrics_downloading_button, done, total),
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              } else {
                Icon(Icons.Rounded.Lyrics, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = stringResource(id = R.string.batch_lyrics_action_button),
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
          }
        }
      }
    }
    }

    // Widgets Glass Card (6 Classic quick-apply styles + AURIX Now Playing 3x10 customizer)
    if (showWidgetsSection) {
    item {
      val widgetsExpanded = isSectionExpanded("widgets", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_widgets_section_title),
        subtitle = "${if (currentLanguage.equals("km", ignoreCase = true)) nowPlayingWidgetStyle.displayNameKm else nowPlayingWidgetStyle.displayNameEn} · Home Screen Widgets",
        icon = Icons.Rounded.Widgets,
        iconTint = Color(0xFF43C7F4),
        expanded = widgetsExpanded,
        onToggle = { toggleSection("widgets", widgetsExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_widgets"
      ) {
        Box(modifier = Modifier.padding(16.dp)) {
          SettingsWidgetsGlassCard(
            darkTheme = darkTheme,
            isKhmer = currentLanguage == com.example.LocaleHelper.LANG_KM,
            reducedMotion = reducedMotion,
            currentSongTitle = currentSongTitle,
            currentSongArtist = currentSongArtist,
            currentSongArtworkUrl = currentSongArtworkUrl,
            isPlaying = isPlaying,
            nowPlayingWidgetStyle = nowPlayingWidgetStyle,
            widgetMatchSystemTheme = widgetMatchSystemTheme,
            widgetShowLikeButton = widgetShowLikeButton,
            widgetShowLyrics = widgetShowLyrics,
            onSelectNowPlayingWidgetStyle = onSelectNowPlayingWidgetStyle,
            onWidgetMatchSystemThemeChanged = onWidgetMatchSystemThemeChanged,
            onWidgetShowLikeButtonChanged = onWidgetShowLikeButtonChanged,
            onWidgetShowLyricsChanged = onWidgetShowLyricsChanged,
            onApplyGlassStyleToAll = onApplyGlassStyleToAll,
            embeddedInCard = true
          )
        }
      }
    }
    }

    // Desktop Studio Mode & Auto Music Engine Card
    if (showDesktopEngineSection) {
    item {
      val desktopExpanded = isSectionExpanded("desktop", false)
      SettingsCollapsibleCard(
        title = "Desktop Studio & Auto Music",
        subtitle = if (isDesktopMode) "Desktop Active · Auto Music ${if (autoMusicEnabled) "ON" else "OFF"}"
          else "Desktop Off · Auto Music ${if (autoMusicEnabled) "ON" else "OFF"}",
        icon = Icons.Rounded.DesktopWindows,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = if (isDesktopMode) "Active" else null,
        expanded = desktopExpanded,
        onToggle = { toggleSection("desktop", desktopExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_desktop"
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onToggleDesktopMode() }
              .padding(horizontal = 18.dp, vertical = 16.dp)
              .testTag("settings_desktop_mode_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Desktop Studio Mode",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = if (isDesktopMode) "Active · 3-pane studio with live queue, lyrics & transport dock"
                  else "Switch to widescreen studio layout with sidebar & live inspector",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = isDesktopMode,
              onCheckedChange = { onToggleDesktopMode() },
              modifier = Modifier.testTag("settings_desktop_mode_switch")
            )
          }

          HorizontalDivider(
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
            modifier = Modifier.padding(horizontal = 18.dp)
          )

          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable { onAutoMusicEnabledChanged(!autoMusicEnabled) }
              .padding(horizontal = 18.dp, vertical = 14.dp)
              .testTag("settings_auto_music_row"),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "Auto Music Queue Engine",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = "Automatically play next similar songs, avoid repeats, and generate a continuous queue",
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
              checked = autoMusicEnabled,
              onCheckedChange = onAutoMusicEnabledChanged,
              modifier = Modifier.testTag("settings_auto_music_switch")
            )
          }
        }
      }
    }
    }

    // Language Glass Card
    if (showLanguageSection) {
    item {
      val langLabel = if (currentLanguage.equals("km", ignoreCase = true)) {
        stringResource(id = R.string.lang_khmer)
      } else {
        stringResource(id = R.string.lang_english)
      }
      val languageExpanded = isSectionExpanded("language", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_language),
        subtitle = langLabel,
        icon = Icons.Rounded.Translate,
        iconTint = MaterialTheme.colorScheme.primary,
        badgeText = currentLanguage.uppercase(Locale.US),
        expanded = languageExpanded,
        onToggle = { toggleSection("language", languageExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_language"
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(999.dp),
            color = if (darkTheme) Color(0xFF0E1320).copy(alpha = 0.72f) else Color(0xFFE1E8F6),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(modifier = Modifier.padding(4.dp)) {
              listOf(
                "en" to stringResource(id = R.string.lang_english),
                "km" to stringResource(id = R.string.lang_khmer)
              ).forEach { (code, label) ->
                val selected = currentLanguage.equals(code, ignoreCase = true)
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (selected) (if (darkTheme) Color(0xFF28334A) else Color.White) else Color.Transparent)
                    .clickable { onLanguageChanged(code) }
                    .testTag("settings_language_$code")
                    .padding(vertical = 12.dp),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            }
          }
        }
      }
    }
    }

    // Developer Mode Glass Card (appears after unlocking; turning off hides tools without deleting anything)
    if (showDeveloperSection) {
      item {
        val devExpanded = isSectionExpanded("developer", false)
        SettingsCollapsibleCard(
          title = stringResource(id = R.string.dev_mode_title),
          subtitle = "${customLyricsList.size} custom lyrics · $customLyricsDraftCount drafts",
          icon = Icons.Rounded.Code,
          iconTint = MaterialTheme.colorScheme.primary,
          badgeText = if (developerModeEnabled) "ON" else "OFF",
          expanded = devExpanded,
          onToggle = { toggleSection("developer", devExpanded) },
          darkTheme = darkTheme,
          reducedMotion = reducedMotion,
          testTag = "settings_section_header_developer"
        ) {
          Column(
            modifier = Modifier
              .padding(vertical = 8.dp)
              .testTag("settings_developer_section_card")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.dev_mode_title),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = stringResource(id = R.string.dev_mode_section_subtitle),
                  style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Switch(
                checked = developerModeEnabled,
                onCheckedChange = onDeveloperModeEnabledChanged,
                modifier = Modifier.testTag("settings_developer_mode_switch")
              )
            }

            if (developerModeEnabled) {
              HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable { showDeveloperLyricsManagerSheet = true }
                  .padding(horizontal = 18.dp, vertical = 12.dp)
                  .testTag("settings_dev_custom_lyrics_row"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(id = R.string.dev_mode_custom_lyrics_manager_title),
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                    color = MaterialTheme.colorScheme.onSurface
                  )
                  Text(
                    text = stringResource(
                      id = R.string.dev_mode_custom_lyrics_manager_summary,
                      customLyricsList.size,
                      customLyricsDraftCount
                    ),
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                    color = MaterialTheme.colorScheme.primary
                  )
                }
                Icon(
                  imageVector = Icons.Rounded.Lyrics,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary
                )
              }

              if (!currentSongTitle.isNullOrBlank()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCurrentSongLyricsEditor() }
                    .padding(horizontal = 18.dp, vertical = 12.dp)
                    .testTag("settings_dev_edit_current_song_row"),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = stringResource(id = R.string.dev_mode_edit_current_song_title),
                      style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium, lineHeight = 22.sp),
                      color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                      text = stringResource(id = R.string.dev_mode_edit_current_song_sub, currentSongTitle),
                      style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                  )
                }
              }
            } else {
              Text(
                text = stringResource(id = R.string.dev_mode_hidden_preserved_note),
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, bottom = 10.dp)
              )
            }
          }
        }
      }
    }

    // About Glass Card
    if (showAboutSection) {
    item {
      val aboutExpanded = isSectionExpanded("about", false)
      SettingsCollapsibleCard(
        title = stringResource(id = R.string.settings_about_title),
        subtitle = "AURIX v${updateUiState.installed.versionName} (${updateUiState.installed.versionCode}) · Orbi Lab",
        icon = Icons.Rounded.Info,
        iconTint = MaterialTheme.colorScheme.primary,
        expanded = aboutExpanded,
        onToggle = { toggleSection("about", aboutExpanded) },
        darkTheme = darkTheme,
        reducedMotion = reducedMotion,
        testTag = "settings_section_header_about"
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = stringResource(
              id = R.string.settings_about_body,
              updateUiState.installed.versionName,
              updateUiState.installed.versionCode,
              BuildConfig.RELEASE_DATE
            ),
            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )

          Spacer(modifier = Modifier.height(4.dp))

          // Build number row: tap 7 times to unlock Developer mode
          Surface(
            onClick = {
              val now = System.currentTimeMillis()
              if (developerModeUnlocked) {
                activeDevToast?.cancel()
                val msg = if (developerModeEnabled) {
                  context.getString(R.string.dev_mode_already_enabled_toast)
                } else {
                  context.getString(R.string.dev_mode_already_unlocked_hidden_toast)
                }
                activeDevToast = android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).also { it.show() }
                return@Surface
              }
              if (now - lastBuildTapAtMs > 3_500L) {
                buildNumberTapCount = 0
              }
              lastBuildTapAtMs = now
              buildNumberTapCount += 1
              val remaining = 7 - buildNumberTapCount
              activeDevToast?.cancel()
              when {
                remaining <= 0 -> {
                  buildNumberTapCount = 0
                  onUnlockDeveloperMode()
                  activeDevToast = android.widget.Toast.makeText(
                    context,
                    context.getString(R.string.dev_mode_unlocked_toast),
                    android.widget.Toast.LENGTH_SHORT
                  ).also { it.show() }
                }
                remaining <= 5 -> {
                  val msg = if (remaining == 1) {
                    context.getString(R.string.dev_mode_taps_remaining_one)
                  } else {
                    context.getString(R.string.dev_mode_taps_remaining_plural, remaining)
                  }
                  activeDevToast = android.widget.Toast.makeText(
                    context,
                    msg,
                    android.widget.Toast.LENGTH_SHORT
                  ).also { it.show() }
                }
              }
            },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("settings_build_number_row")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.dev_mode_build_number_label),
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = stringResource(
                    id = R.string.dev_mode_build_number_value,
                    updateUiState.installed.versionName,
                    updateUiState.installed.versionCode
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              if (developerModeEnabled) {
                Surface(
                  shape = CircleShape,
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                ) {
                  Text(
                    text = stringResource(id = R.string.dev_mode_title),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))
          Surface(
            onClick = { showOrbiShowcaseSheet = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
              .fillMaxWidth()
              .minimumInteractiveComponentSize()
              .testTag("settings_open_orbi_preview_button")
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              OrbiView(
                state = OrbiState.Scanning,
                size = 44.dp,
                runner = OrbiRunner.Music,
                reducedMotion = reducedMotion
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Orbi Mascot Animation Lab",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                  text = "Preview all Orbi states, orbiting mini icons, status rows & skeletons",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
            }
          }
        }
      }
    }
    }
  }

  if (showDeveloperLyricsManagerSheet && developerModeEnabled) {
    DeveloperCustomLyricsSheet(
      customLyrics = customLyricsList,
      onShareLrc = {},
      onDeleteCustomLyrics = onDeleteCustomLyrics,
      onDismiss = { showDeveloperLyricsManagerSheet = false }
    )
  }

  if (showOrbiShowcaseSheet) {
    OrbiMascotShowcaseSheet(
      darkTheme = darkTheme,
      reducedMotion = reducedMotion,
      onDismiss = { showOrbiShowcaseSheet = false }
    )
  }

  if (showReleaseNotesSheet) {
    val canDownloadUpdate = updateUiState.latestRelease != null &&
      UpdateManager.isReleaseNewerThanInstalled(updateUiState.installed, updateUiState.latestRelease) &&
      updateUiState.stage != UpdateStage.Downloading &&
      updateUiState.stage != UpdateStage.Done
    ReleaseNotesBottomSheet(
      latestRelease = updateUiState.latestRelease,
      installedVersionName = updateUiState.installed.versionName,
      installedVersionCode = updateUiState.installed.versionCode,
      canDownloadUpdate = canDownloadUpdate,
      onDownloadAndInstall = { onDownloadOrInstallUpdate(context) },
      onDismiss = { showReleaseNotesSheet = false },
      reducedMotion = reducedMotion
    )
  }

  if (showKhmerReleaseNotesDialog) {
    KhmerReleaseNotesDialog(
      onDismiss = { showKhmerReleaseNotesDialog = false },
      reducedMotion = reducedMotion
    )
  }

  if (showEqualizerSheet) {
    EqualizerSheet(
      state = equalizerState,
      onToggleEnabled = onToggleEqualizer,
      onSelectPreset = onSelectEqPreset,
      onBandLevelChanged = onEqBandLevelChanged,
      onBassBoostChanged = onEqBassBoostChanged,
      onVirtualizerChanged = onEqVirtualizerChanged,
      onReset = onResetEq,
      onToggleLoudnessNorm = onToggleLoudnessNorm,
      onLoudnessTargetGainChanged = onLoudnessTargetGainChanged,
      onReplayGainModeChanged = onReplayGainModeChanged,
      onReplayGainPreampChanged = onReplayGainPreampChanged,
      onReplayGainPreventClippingChanged = onReplayGainPreventClippingChanged,
      onToggleAutoBtEq = onToggleAutoBtEq,
      onSelectRoutePreset = onSelectRoutePreset,
      onEqBandModeChanged = onEqBandModeChanged,
      onSelectAudioFxPreset = onSelectAudioFxPreset,
      onFxSpeedChanged = onFxSpeedChanged,
      onPitchSemitonesChanged = onPitchSemitonesChanged,
      onReverbPresetChanged = onReverbPresetChanged,
      onDismiss = { showEqualizerSheet = false }
    )
  }

  if (showCrossfadeSheet) {
    CrossfadeSheet(
      settings = crossfadeSettings,
      reducedMotion = reducedMotion,
      onDurationChanged = onCrossfadeSecondsChanged,
      onManualSkipChanged = onCrossfadeManualSkipChanged,
      onGaplessChanged = onGaplessPlaybackChanged,
      onSkipSilenceChanged = onSkipSilenceChanged,
      onDismiss = { showCrossfadeSheet = false }
    )
  }

  if (showCustomAccentSheet) {
    CustomAccentColorPickerSheet(
      currentAccentHex = currentAccentHex,
      onApplyAccent = { hex ->
        onDynamicAlbumThemeChanged(false)
        onAccentChanged(hex)
        showCustomAccentSheet = false
      },
      onDismiss = { showCustomAccentSheet = false }
    )
  }

  if (showPlayerSkinSheet) {
    val settingsPreviewSong = remember(currentSongTitle, currentSongArtist, currentSongArtworkUrl) {
      if (!currentSongTitle.isNullOrBlank()) {
        com.example.model.Song(
          id = "settings_preview",
          title = currentSongTitle,
          artist = currentSongArtist.orEmpty().ifBlank { "AURIX" },
          artworkUrl = currentSongArtworkUrl.orEmpty(),
          durationSeconds = 204L,
          streamUrl = ""
        )
      } else {
        null
      }
    }
    PlayerSkinPickerBottomSheet(
      currentSkin = AurixPlayerSkin.fromId(playerSkinId),
      darkTheme = darkTheme,
      onSelectSkin = { chosen -> onSelectPlayerSkin(chosen.id) },
      onApplyFullTheme = onApplyPlayerTheme,
      onDismiss = { showPlayerSkinSheet = false },
      reducedMotion = reducedMotion,
      previewSong = settingsPreviewSong,
      initialSyncAppTheme = playerSkinSyncApp,
      onSyncAppThemeChanged = onPlayerSkinSyncAppChanged
    )
  }

  if (showResetDynamicBgConfirmDialog) {
    AlertDialog(
      onDismissRequest = { showResetDynamicBgConfirmDialog = false },
      modifier = Modifier.testTag("dynamic_bg_reset_confirm_dialog"),
      icon = {
        Icon(
          imageVector = Icons.Rounded.RestartAlt,
          contentDescription = null,
          tint = Color(0xFFEF4444)
        )
      },
      title = {
        Text(
          text = stringResource(id = R.string.settings_dynamic_bg_reset_confirm_title),
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
        )
      },
      text = {
        Text(
          text = stringResource(id = R.string.settings_dynamic_bg_reset_confirm_msg),
          style = MaterialTheme.typography.bodyMedium
        )
      },
      confirmButton = {
        Button(
          onClick = {
            showResetDynamicBgConfirmDialog = false
            onResetDynamicBgCustomization()
          },
          shape = CircleShape,
          colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFFEF4444),
            contentColor = Color.White
          ),
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("dynamic_bg_reset_confirm_button")
        ) {
          Text(
            text = stringResource(id = R.string.settings_dynamic_bg_reset_confirm_yes),
            fontWeight = FontWeight.Bold
          )
        }
      },
      dismissButton = {
        TextButton(
          onClick = { showResetDynamicBgConfirmDialog = false },
          shape = CircleShape,
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("dynamic_bg_reset_cancel_button")
        ) {
          Text(
            text = stringResource(id = R.string.settings_dynamic_bg_reset_confirm_no),
            fontWeight = FontWeight.SemiBold
          )
        }
      }
    )
  }

  if (showLyricsAnimationSheet) {
    LyricsAnimationSheet(
      appLyricsAnim = appLyricsAnim,
      widgetLyricsAnim = widgetLyricsAnim,
      khmerLyricsFont = khmerLyricsFont,
      reducedMotion = reducedMotion,
      darkTheme = darkTheme,
      onSelectBoth = onSelectLyricsAnimBoth,
      onSelectApp = onSelectLyricsAnimApp,
      onSelectWidget = onSelectLyricsAnimWidget,
      onSelectKhmerLyricsFont = onSelectKhmerLyricsFont,
      onDismiss = { showLyricsAnimationSheet = false }
    )
  }
}

@Composable
private fun SettingsCollapsibleCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconTint: Color,
  expanded: Boolean,
  onToggle: () -> Unit,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  badgeText: String? = null,
  testTag: String,
  content: @Composable ColumnScope.() -> Unit
) {
  val haptic = LocalHapticFeedback.current
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(200),
    label = "settings_card_chevron"
  )
  GlassCard(darkTheme = darkTheme, cornerRadius = 24.dp, modifier = Modifier.fillMaxWidth()) {
    Column(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 64.dp)
          .clickable {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggle()
          }
          .padding(horizontal = 16.dp, vertical = 12.dp)
          .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(iconTint.copy(alpha = 0.14f))
        ) {
          Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp)
          )
        }
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 15.5.sp,
              lineHeight = 21.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        if (!badgeText.isNullOrBlank()) {
          Surface(
            shape = CircleShape,
            color = iconTint.copy(alpha = 0.13f)
          ) {
            Text(
              text = badgeText,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = iconTint,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
              maxLines = 1
            )
          }
        }
        Icon(
          imageVector = Icons.Rounded.ExpandMore,
          contentDescription = if (expanded) "Collapse $title" else "Expand $title",
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier
            .size(22.dp)
            .graphicsLayer { rotationZ = chevronRotation }
        )
      }
      AnimatedVisibility(
        visible = expanded,
        enter = if (reducedMotion) fadeIn(snap()) else expandVertically(tween(220)) + fadeIn(tween(180)),
        exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically(tween(180)) + fadeOut(tween(130))
      ) {
        Column(modifier = Modifier.fillMaxWidth()) {
          HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f))
          content()
        }
      }
    }
  }
}

@Composable
private fun SettingsCollapsibleHeaderOnly(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  iconTint: Color,
  expanded: Boolean,
  onToggle: () -> Unit,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  testTag: String
) {
  val haptic = LocalHapticFeedback.current
  val chevronRotation by animateFloatAsState(
    targetValue = if (expanded) 180f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(200),
    label = "settings_header_only_chevron"
  )
  GlassCard(darkTheme = darkTheme, cornerRadius = 20.dp, modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 56.dp)
        .clickable {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggle()
        }
        .padding(horizontal = 16.dp, vertical = 10.dp)
        .testTag(testTag),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Icon(imageVector = icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Icon(
        imageVector = Icons.Rounded.ExpandMore,
        contentDescription = if (expanded) "Collapse $title" else "Expand $title",
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
          .size(22.dp)
          .graphicsLayer { rotationZ = chevronRotation }
      )
    }
  }
}

@Composable
fun AppUpdateReleaseCard(
  logoState: UpdateLogoState,
  updateUiState: UpdateUiState,
  animatedProgress: Float = 0f,
  darkTheme: Boolean = true,
  reducedMotion: Boolean = false,
  onCheckUpdate: () -> Unit,
  onOpenReleaseNotes: () -> Unit,
  onOpenKhmerReleaseNotes: () -> Unit = {},
  onMainAction: () -> Unit = {},
  onPauseDownload: () -> Unit = {},
  onResumeDownload: () -> Unit = {},
  onCancelDownload: () -> Unit = {},
  onOpenGitHubRepo: () -> Unit,
  modifier: Modifier = Modifier
) {
  val isBusy = updateUiState.isBusy
  val isDownloading = updateUiState.stage == UpdateStage.Downloading
  val isPausedPartial = (updateUiState.stage == UpdateStage.Available && (updateUiState.isPaused || updateUiState.canResumePartial))
  val isVerifyingOrInstalling = updateUiState.stage == UpdateStage.Verifying || updateUiState.stage == UpdateStage.Installing
  val isChecking = logoState == UpdateLogoState.Checking || updateUiState.stage == UpdateStage.Checking
  val isMandatory = updateUiState.latestRelease?.isMandatory == true &&
    updateUiState.stage == UpdateStage.Available

  // Continuous sweeping shine across the card title (faster while busy)
  var shinePhase by remember { mutableFloatStateOf(0f) }
  LaunchedEffect(isBusy, reducedMotion) {
    if (reducedMotion) return@LaunchedEffect
    var lastNanos = withFrameNanos { it }
    while (true) {
      withFrameNanos { now ->
        val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.08f)
        lastNanos = now
        val cyclesPerSec = if (isBusy) 0.92f else 0.34f
        shinePhase = (shinePhase + dt * cyclesPerSec) % 1f
      }
    }
  }

  val isDark = darkTheme
  val baseTitleColor = if (isDark) Color(0xFFF4F2FB) else MaterialTheme.colorScheme.onSurface
  val mutedGlassText = if (isDark) Color(0xFF8F8AA6) else MaterialTheme.colorScheme.onSurfaceVariant
  val violetAccent = MaterialTheme.colorScheme.primary
  val lightVioletAccent = if (isDark) lerp(violetAccent, Color.White, 0.32f) else violetAccent
  val secondaryGlowAccent = lerp(violetAccent, Color(0xFFD946EF), 0.28f)
  val shineAccentColor = if (isDark) lerp(violetAccent, Color.White, 0.55f) else violetAccent
  val cardBg = if (isDark) Color(0xFF0A0810) else MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
  val innerPanelBg = if (isDark) Color(0xFF120E1D).copy(alpha = 0.84f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
  val innerBorderColor = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
  val greenStatus = if (isDark) AccentGreen else Color(0xFF15803D)
  val amberStatus = if (isDark) AccentAmber else Color(0xFFD97706)
  val errorStatus = if (isDark) Color(0xFFFB7185) else MaterialTheme.colorScheme.error
  val emeraldStatus = if (isDark) Color(0xFF10B981) else Color(0xFF059669)
  val blueStatus = if (isDark) Color(0xFF3B82F6) else Color(0xFF2563EB)
  val titleBrush = remember(shinePhase, baseTitleColor, shineAccentColor, reducedMotion) {
    if (reducedMotion) {
      null
    } else {
      val center = -0.35f + shinePhase * 1.70f
      val start = (center - 0.24f).coerceIn(0f, 1f)
      val mid = center.coerceIn(0f, 1f)
      val end = (center + 0.24f).coerceIn(0f, 1f)
      if (end <= start) {
        Brush.linearGradient(listOf(baseTitleColor, baseTitleColor))
      } else {
        Brush.linearGradient(
          colorStops = arrayOf(
            0f to baseTitleColor,
            start to baseTitleColor,
            mid to shineAccentColor,
            end to baseTitleColor,
            1f to baseTitleColor
          ),
          start = Offset(0f, 0f),
          end = Offset(540f, 90f)
        )
      }
    }
  }

  // Pulsing status pill configuration
  val (pillLabelRes, pillColor) = when (updateUiState.stage) {
    UpdateStage.Idle, UpdateStage.UpToDate -> R.string.settings_status_pill_up_to_date to greenStatus
    UpdateStage.Checking -> R.string.settings_status_pill_checking to lightVioletAccent
    UpdateStage.Available -> R.string.settings_status_pill_available to amberStatus
    UpdateStage.Downloading -> if (updateUiState.isPaused) {
      R.string.settings_status_pill_available to amberStatus
    } else {
      R.string.settings_status_pill_downloading to blueStatus
    }
    UpdateStage.Verifying, UpdateStage.Installing -> R.string.settings_status_pill_installing to emeraldStatus
    UpdateStage.Done -> R.string.settings_status_pill_updated to greenStatus
    UpdateStage.Error -> R.string.settings_status_pill_failed to errorStatus
  }

  val pulseTransition = rememberInfiniteTransition(label = "status_pill_dot")
  val dotPulse by if (reducedMotion) {
    remember { mutableFloatStateOf(0.85f) }
  } else {
    pulseTransition.animateFloat(
      initialValue = 0.45f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = if (isBusy) 650 else 1250, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "pill_dot_alpha"
    )
  }

  val cardShape = RoundedCornerShape(28.dp)
  val cardBorderBrush = Brush.linearGradient(
    colors = if (isDark) {
      listOf(
        Color.White.copy(alpha = 0.16f),
        violetAccent.copy(alpha = 0.36f),
        lightVioletAccent.copy(alpha = 0.18f),
        Color.White.copy(alpha = 0.08f)
      )
    } else {
      listOf(
        Color.White.copy(alpha = 0.96f),
        violetAccent.copy(alpha = 0.26f),
        Color.Black.copy(alpha = 0.08f)
      )
    }
  )
  val rawReleaseDate = updateUiState.latestRelease?.releaseDate?.ifBlank { updateUiState.installedReleaseDate }
    ?: updateUiState.installedReleaseDate
  val displayTimestampMs = updateUiState.latestRelease?.releaseTimestampMs?.takeIf { it > 0L }
    ?: updateUiState.installed.buildTimestampMs
  val formattedReleaseDate = remember(rawReleaseDate, displayTimestampMs) {
    formatUpdateReleaseDate(rawReleaseDate, displayTimestampMs)
  }
  val stageStatusColor = when (updateUiState.stage) {
    UpdateStage.Error -> errorStatus
    UpdateStage.UpToDate, UpdateStage.Done -> greenStatus
    UpdateStage.Available -> if (isMandatory) errorStatus else amberStatus
    UpdateStage.Installing, UpdateStage.Verifying -> emeraldStatus
    else -> lightVioletAccent
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .shadow(
        elevation = if (isDark) 18.dp else 10.dp,
        shape = cardShape,
        ambientColor = violetAccent.copy(alpha = if (isDark) 0.24f else 0.14f),
        spotColor = secondaryGlowAccent.copy(alpha = if (isDark) 0.22f else 0.12f)
      )
      .clip(cardShape)
      .background(cardBg)
      .drawBehind {
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(violetAccent.copy(alpha = if (isDark) 0.22f else 0.10f), Color.Transparent),
            center = Offset(size.width * 0.14f, size.height * 0.12f),
            radius = size.maxDimension * 0.65f
          ),
          radius = size.maxDimension * 0.65f,
          center = Offset(size.width * 0.14f, size.height * 0.12f)
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(secondaryGlowAccent.copy(alpha = if (isDark) 0.14f else 0.06f), Color.Transparent),
            center = Offset(size.width * 0.90f, size.height * 0.85f),
            radius = size.maxDimension * 0.58f
          ),
          radius = size.maxDimension * 0.58f,
          center = Offset(size.width * 0.90f, size.height * 0.85f)
        )
      }
      .border(width = 1.dp, brush = cardBorderBrush, shape = cardShape)
      .animateContentSize(animationSpec = if (reducedMotion) snap() else tween(280))
  ) {
    Column(
      modifier = Modifier.padding(18.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Card Top Header: 88.dp animated UpdateLogo on left, sweeping title, sliding subtitle & status pill on right
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
      ) {
        UpdateLogo(
          state = logoState,
          size = 88.dp,
          downloadProgress = updateUiState.progress,
          reducedMotion = reducedMotion,
          modifier = Modifier.testTag("settings_update_logo")
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = stringResource(id = R.string.settings_update_title),
            style = MaterialTheme.typography.titleMedium.copy(
              fontWeight = FontWeight.Bold,
              lineHeight = 24.sp,
              brush = titleBrush
            ),
            color = if (titleBrush == null) baseTitleColor else Color.Unspecified,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )

          val localizedErrorText = when (updateUiState.errorKind) {
            UpdateDownloadErrorKind.Http404ReleaseBuilding -> stringResource(id = R.string.update_error_404_building)
            UpdateDownloadErrorKind.NoInternet -> stringResource(id = R.string.update_error_no_internet)
            UpdateDownloadErrorKind.Timeout -> stringResource(id = R.string.update_error_timeout)
            UpdateDownloadErrorKind.Server5xx -> stringResource(id = R.string.update_error_server_5xx)
            UpdateDownloadErrorKind.Generic -> stringResource(id = R.string.update_error_generic)
            UpdateDownloadErrorKind.None, UpdateDownloadErrorKind.Custom -> null
          }
          val displaySubtitle = if (updateUiState.stage == UpdateStage.Error && localizedErrorText != null) {
            localizedErrorText
          } else {
            updateUiState.subtitleMessage
          }

          AnimatedContent(
            targetState = displaySubtitle,
            transitionSpec = {
              if (reducedMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
              } else {
                (fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 3 }) togetherWith
                  (fadeOut(tween(180)) + slideOutVertically(tween(200)) { -it / 3 })
              }
            },
            label = "update_subtitle_transition"
          ) { subtitle ->
            Text(
              text = subtitle,
              style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
              color = if (updateUiState.stage == UpdateStage.Error) stageStatusColor else lightVioletAccent,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis
            )
          }

          Surface(
            shape = RoundedCornerShape(999.dp),
            color = pillColor.copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(1.dp, pillColor.copy(alpha = 0.28f)),
            modifier = Modifier.testTag("settings_update_status_pill")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(pillColor.copy(alpha = dotPulse))
              )
              Text(
                text = stringResource(id = pillLabelRes),
                style = MaterialTheme.typography.labelSmall.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.sp
                ),
                color = pillColor,
                maxLines = 1
              )
            }
          }
        }
      }

      // Inner Panel: large gradient installed version + code chip, two tiles, shield status row
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = innerPanelBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, innerBorderColor),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = stringResource(id = R.string.settings_installed_version),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = mutedGlassText
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = "v${updateUiState.installed.versionName}",
                style = MaterialTheme.typography.headlineMedium.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 28.sp,
                  lineHeight = 34.sp,
                  brush = Brush.linearGradient(
                    colors = if (isDark) {
                      listOf(baseTitleColor, lightVioletAccent, violetAccent)
                    } else {
                      listOf(baseTitleColor, violetAccent)
                    }
                  )
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
              Surface(
                shape = RoundedCornerShape(999.dp),
                color = violetAccent.copy(alpha = if (isDark) 0.16f else 0.12f),
                border = androidx.compose.foundation.BorderStroke(
                  1.dp,
                  lightVioletAccent.copy(alpha = if (isDark) 0.28f else 0.32f)
                )
              ) {
                Text(
                  text = "code ${updateUiState.installed.versionCode}",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp
                  ),
                  color = lightVioletAccent,
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                  maxLines = 1
                )
              }
            }
          }

          // Two tiles: Latest release & Released date
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            UpdateGlassInfoTile(
              label = stringResource(id = R.string.settings_latest_release),
              value = updateUiState.latestRelease?.let { "v${it.versionName} (code ${it.versionCode})" }
                ?: stringResource(id = R.string.settings_not_checked),
              mutedColor = mutedGlassText,
              textColor = baseTitleColor,
              darkTheme = isDark,
              modifier = Modifier.weight(1f)
            )
            UpdateGlassInfoTile(
              label = stringResource(id = R.string.settings_released_label),
              value = formattedReleaseDate,
              mutedColor = mutedGlassText,
              textColor = baseTitleColor,
              darkTheme = isDark,
              modifier = Modifier.weight(1f)
            )
          }

          val statusErrorText = when (updateUiState.errorKind) {
            UpdateDownloadErrorKind.Http404ReleaseBuilding -> stringResource(id = R.string.update_error_404_building)
            UpdateDownloadErrorKind.NoInternet -> stringResource(id = R.string.update_error_no_internet)
            UpdateDownloadErrorKind.Timeout -> stringResource(id = R.string.update_error_timeout)
            UpdateDownloadErrorKind.Server5xx -> stringResource(id = R.string.update_error_server_5xx)
            UpdateDownloadErrorKind.Generic -> stringResource(id = R.string.update_error_generic)
            UpdateDownloadErrorKind.None, UpdateDownloadErrorKind.Custom -> null
          }
          val displayStatusMessage = if (updateUiState.stage == UpdateStage.Error) {
            statusErrorText ?: updateUiState.errorMessage ?: updateUiState.statusMessage
          } else {
            updateUiState.statusMessage
          }

          var retryCountdownSec by remember(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
            mutableIntStateOf(
              if (updateUiState.stage == UpdateStage.Error) updateUiState.retryCooldownSeconds else 0
            )
          }
          LaunchedEffect(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
            if (updateUiState.stage == UpdateStage.Error && updateUiState.retryCooldownSeconds > 0) {
              retryCountdownSec = updateUiState.retryCooldownSeconds
              while (retryCountdownSec > 0) {
                delay(1000L)
                retryCountdownSec = (retryCountdownSec - 1).coerceAtLeast(0)
              }
            } else {
              retryCountdownSec = 0
            }
          }
          val isRetryCoolingDown = updateUiState.stage == UpdateStage.Error && retryCountdownSec > 0
          val inlineRetryText = if (isRetryCoolingDown) {
            stringResource(id = R.string.update_retry_countdown, retryCountdownSec)
          } else {
            stringResource(id = R.string.update_retry_button)
          }

          // Status row with vector shield icon and inline Retry button when in Error stage
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (updateUiState.stage == UpdateStage.Error) {
              stageStatusColor.copy(alpha = 0.12f)
            } else if (isDark) {
              Color.White.copy(alpha = 0.04f)
            } else {
              MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
            },
            border = androidx.compose.foundation.BorderStroke(
              1.dp,
              if (updateUiState.stage == UpdateStage.Error) {
                stageStatusColor.copy(alpha = 0.30f)
              } else {
                innerBorderColor
              }
            ),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
              Icon(
                imageVector = if (updateUiState.stage == UpdateStage.Error) {
                  Icons.Rounded.ErrorOutline
                } else {
                  Icons.Rounded.VerifiedUser
                },
                contentDescription = stringResource(id = R.string.settings_update_status),
                tint = stageStatusColor,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = displayStatusMessage,
                style = MaterialTheme.typography.bodySmall.copy(
                  fontWeight = FontWeight.SemiBold,
                  lineHeight = 18.sp
                ),
                color = stageStatusColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .semantics { liveRegion = LiveRegionMode.Polite }
                  .testTag("settings_update_status_text")
              )
              if (updateUiState.stage == UpdateStage.Error) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = if (isRetryCoolingDown) {
                    Color.White.copy(alpha = 0.08f)
                  } else {
                    stageStatusColor.copy(alpha = 0.22f)
                  },
                  border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isRetryCoolingDown) {
                      Color.White.copy(alpha = 0.14f)
                    } else {
                      stageStatusColor.copy(alpha = 0.48f)
                    }
                  ),
                  modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(enabled = !isRetryCoolingDown) { onMainAction() }
                    .testTag("update_error_inline_retry_button")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Refresh,
                      contentDescription = inlineRetryText,
                      tint = if (isRetryCoolingDown) mutedGlassText else Color.White,
                      modifier = Modifier.size(13.dp)
                    )
                    Text(
                      text = inlineRetryText,
                      style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp
                      ),
                      color = if (isRetryCoolingDown) mutedGlassText else Color.White,
                      maxLines = 1
                    )
                  }
                }
              }
            }
          }
        }
      }

      if (isMandatory) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
          border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.30f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.WarningAmber,
              contentDescription = null,
              tint = Color(0xFFFB7185),
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = stringResource(id = R.string.settings_critical_release),
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
              color = Color(0xFFFB7185)
            )
          }
        }
      }

      // Download Progress + Speed + Pause/Resume & Cancel Controls
      AnimatedVisibility(
        visible = isDownloading || isPausedPartial || isVerifyingOrInstalling,
        enter = if (reducedMotion) fadeIn(snap()) else expandVertically() + fadeIn(),
        exit = if (reducedMotion) fadeOut(snap()) else shrinkVertically() + fadeOut()
      ) {
        val dlText = buildString {
          if (updateUiState.totalBytes > 0L) {
            append(UpdateManager.formatBytesMb(updateUiState.downloadedBytes))
            append(" / ")
            append(UpdateManager.formatBytesMb(updateUiState.totalBytes))
          } else if (updateUiState.downloadedBytes > 0L) {
            append(UpdateManager.formatBytesMb(updateUiState.downloadedBytes))
          }
          if (isDownloading && !updateUiState.isPaused && updateUiState.speedBytesPerSec > 0L) {
            if (isNotEmpty()) append(" · ")
            append(UpdateManager.formatSpeed(updateUiState.speedBytesPerSec))
          }
        }

        val leftLabel = when (updateUiState.stage) {
          UpdateStage.Verifying -> stringResource(id = R.string.settings_verifying_hash)
          UpdateStage.Installing -> stringResource(id = R.string.settings_installing_update)
          else -> {
            val pct = if (updateUiState.progress >= 0f) " ${(updateUiState.progress * 100f).roundToInt().coerceIn(0, 100)}%" else ""
            stringResource(id = R.string.settings_downloading_verifying) + pct
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = leftLabel,
              style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold, lineHeight = 18.sp),
              color = if (isVerifyingOrInstalling) Color(0xFF10B981) else lightVioletAccent,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            if (dlText.isNotEmpty() && !isVerifyingOrInstalling) {
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = dlText,
                style = MaterialTheme.typography.bodySmall,
                color = mutedGlassText,
                maxLines = 1
              )
            }
          }

          val progressTrackColor = if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surfaceVariant
          if (updateUiState.stage == UpdateStage.Installing || updateUiState.stage == UpdateStage.Verifying) {
            LinearProgressIndicator(
              modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
              color = emeraldStatus,
              trackColor = progressTrackColor
            )
          } else {
            LinearProgressIndicator(
              progress = { animatedProgress },
              modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
              color = if (isPausedPartial) amberStatus else violetAccent,
              trackColor = progressTrackColor
            )
          }

          if (isDownloading || isPausedPartial) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              GlassActionPill(
                text = if (isDownloading && !updateUiState.isPaused) {
                  stringResource(id = R.string.settings_pause)
                } else {
                  stringResource(id = R.string.settings_resume)
                },
                icon = if (isDownloading && !updateUiState.isPaused) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                darkTheme = darkTheme,
                enabled = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("pause_resume_update_button"),
                onClick = {
                  if (isDownloading && !updateUiState.isPaused) onPauseDownload()
                  else onResumeDownload()
                }
              )
              GlassActionPill(
                text = stringResource(id = R.string.action_cancel),
                icon = Icons.Rounded.Close,
                darkTheme = darkTheme,
                enabled = true,
                modifier = Modifier
                  .weight(1f)
                  .testTag("cancel_update_button"),
                onClick = onCancelDownload
              )
            }
          }
        }
      }

      // Main Dynamic CTA Button ("Download & Install", "Resume Download", "Restart App", "Retry", etc.)
      val mainAction = updateUiState.mainAction
      if (mainAction != UpdateMainAction.None) {
        var ctaCooldownSec by remember(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
          mutableIntStateOf(
            if (updateUiState.stage == UpdateStage.Error) updateUiState.retryCooldownSeconds else 0
          )
        }
        LaunchedEffect(updateUiState.stage, updateUiState.errorTimestampMs, updateUiState.retryCooldownSeconds) {
          if (updateUiState.stage == UpdateStage.Error && updateUiState.retryCooldownSeconds > 0) {
            ctaCooldownSec = updateUiState.retryCooldownSeconds
            while (ctaCooldownSec > 0) {
              delay(1000L)
              ctaCooldownSec = (ctaCooldownSec - 1).coerceAtLeast(0)
            }
          } else {
            ctaCooldownSec = 0
          }
        }
        val ctaRetryCoolingDown = mainAction == UpdateMainAction.Retry && ctaCooldownSec > 0
        val retryCtaText = if (ctaRetryCoolingDown) {
          stringResource(id = R.string.update_retry_countdown, ctaCooldownSec)
        } else {
          stringResource(id = R.string.update_retry_button)
        }

        val (ctaLabel, ctaIcon, ctaColor) = when (mainAction) {
          UpdateMainAction.DownloadAndInstall -> Triple(
            stringResource(id = R.string.settings_download_install),
            Icons.Rounded.SystemUpdate,
            violetAccent
          )
          UpdateMainAction.ResumeDownload -> Triple(
            stringResource(id = R.string.settings_resume_download),
            Icons.Rounded.DownloadForOffline,
            AccentAmber
          )
          UpdateMainAction.InstallVerifiedApk -> Triple(
            stringResource(id = R.string.settings_download_install),
            Icons.Rounded.InstallMobile,
            violetAccent
          )
          UpdateMainAction.OpenInstallSettings -> Triple(
            stringResource(id = R.string.settings_open_install_settings),
            Icons.Rounded.AdminPanelSettings,
            AccentAmber
          )
          UpdateMainAction.RestartApp -> Triple(
            stringResource(id = R.string.settings_restart_app),
            Icons.Rounded.RestartAlt,
            AccentGreen
          )
          UpdateMainAction.Retry -> Triple(
            retryCtaText,
            Icons.Rounded.Refresh,
            if (ctaRetryCoolingDown) Color(0xFF4B5563) else Color(0xFFEF4444)
          )
          UpdateMainAction.None -> Triple("", Icons.Rounded.SystemUpdate, violetAccent)
        }

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
              Brush.horizontalGradient(
                colors = listOf(ctaColor, lerp(ctaColor, Color.White, 0.16f))
              )
            )
            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
            .clickable(enabled = !ctaRetryCoolingDown) { onMainAction() }
            .testTag("update_now_button"),
          contentAlignment = Alignment.Center
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = ctaIcon,
              contentDescription = null,
              tint = Color.White.copy(alpha = if (ctaRetryCoolingDown) 0.7f else 1f),
              modifier = Modifier.size(19.dp)
            )
            Text(
              text = ctaLabel,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 20.sp),
              color = Color.White.copy(alpha = if (ctaRetryCoolingDown) 0.7f else 1f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      // Check Updates wide violet-gradient button
      val checkEnabled = !isDownloading && !isChecking && !isVerifyingOrInstalling
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .shadow(
            elevation = if (checkEnabled) 12.dp else 0.dp,
            shape = RoundedCornerShape(18.dp),
            ambientColor = violetAccent.copy(alpha = 0.40f),
            spotColor = lightVioletAccent.copy(alpha = 0.36f)
          )
          .clip(RoundedCornerShape(18.dp))
          .background(
            brush = if (checkEnabled) {
              Brush.horizontalGradient(
                colors = listOf(violetAccent, lerp(violetAccent, Color.White, 0.22f))
              )
            } else if (isDark) {
              Brush.horizontalGradient(
                colors = listOf(
                  Color.White.copy(alpha = 0.08f),
                  Color.White.copy(alpha = 0.06f)
                )
              )
            } else {
              Brush.horizontalGradient(
                colors = listOf(
                  MaterialTheme.colorScheme.surfaceVariant,
                  MaterialTheme.colorScheme.surfaceVariant
                )
              )
            }
          )
          .border(
            width = 1.dp,
            color = if (checkEnabled) Color.White.copy(alpha = 0.20f) else innerBorderColor,
            shape = RoundedCornerShape(18.dp)
          )
          .clickable(enabled = checkEnabled) { if (!isChecking) onCheckUpdate() }
          .testTag("check_update_button"),
        contentAlignment = Alignment.Center
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = null,
            tint = if (checkEnabled) Color.White else mutedGlassText,
            modifier = Modifier.size(19.dp)
          )
          Text(
            text = if (isChecking) {
              stringResource(id = R.string.settings_checking)
            } else {
              stringResource(id = R.string.settings_check_updates)
            },
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 20.sp),
            color = if (checkEnabled) Color.White else mutedGlassText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      // Side-by-side glass buttons: Release Notes & Release Page
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        GlassActionPill(
          text = stringResource(id = R.string.settings_release_notes),
          icon = Icons.Rounded.Description,
          darkTheme = darkTheme,
          enabled = true,
          modifier = Modifier
            .weight(1f)
            .testTag("release_notes_button"),
          onClick = onOpenReleaseNotes
        )
        GlassActionPill(
          text = stringResource(id = R.string.settings_release_page),
          icon = Icons.AutoMirrored.Rounded.OpenInNew,
          darkTheme = darkTheme,
          enabled = true,
          modifier = Modifier
            .weight(1f)
            .testTag("open_release_page_button"),
          onClick = onOpenGitHubRepo
        )
      }

      // Dedicated Khmer Release Notes Dialog quick pill
      GlassActionPill(
        text = stringResource(id = R.string.khmer_release_notes_button),
        icon = Icons.Rounded.Translate,
        darkTheme = darkTheme,
        enabled = true,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("settings_khmer_release_notes_button"),
        onClick = onOpenKhmerReleaseNotes
      )
    }
  }
}

private fun formatUpdateReleaseDate(rawDate: String, timestampMs: Long = 0L): String {
  if (timestampMs > 0L) {
    return runCatching {
      SimpleDateFormat("MMM d, yyyy · HH:mm", Locale.US).format(java.util.Date(timestampMs))
    }.getOrDefault(rawDate.trim())
  }
  val trimmed = rawDate.trim()
  if (trimmed.isBlank()) return trimmed
  return runCatching {
    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val parsed = parser.parse(trimmed) ?: return@runCatching trimmed
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
  }.getOrDefault(trimmed)
}

@Composable
private fun UpdateGlassInfoTile(
  label: String,
  value: String,
  mutedColor: Color,
  textColor: Color,
  darkTheme: Boolean = true,
  modifier: Modifier = Modifier
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = if (darkTheme) Color.White.copy(alpha = 0.04f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
    border = androidx.compose.foundation.BorderStroke(
      1.dp,
      if (darkTheme) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    ),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium, fontSize = 11.sp),
        color = mutedColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = value,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold, lineHeight = 17.sp),
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun GlassActionPill(
  text: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  darkTheme: Boolean,
  enabled: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit
) {
  val bg = if (darkTheme) {
    Color.White.copy(alpha = if (enabled) 0.06f else 0.03f)
  } else {
    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (enabled) 0.65f else 0.35f)
  }
  val borderColor = if (darkTheme) {
    Color.White.copy(alpha = if (enabled) 0.08f else 0.05f)
  } else {
    MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (enabled) 0.65f else 0.35f)
  }
  val contentColor = if (darkTheme) {
    if (enabled) Color(0xFFF4F2FB) else Color(0xFF8F8AA6).copy(alpha = 0.6f)
  } else {
    if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
  }

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = bg,
    modifier = modifier
      .heightIn(min = 48.dp)
      .border(1.dp, borderColor, RoundedCornerShape(16.dp))
      .clip(RoundedCornerShape(16.dp))
      .clickable(enabled = enabled) { onClick() }
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 48.dp)
        .padding(horizontal = 10.dp),
      horizontalArrangement = Arrangement.Center,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = contentColor,
        modifier = Modifier.size(16.dp)
      )
      Spacer(modifier = Modifier.width(6.dp))
      Text(
        text = text,
        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
        color = contentColor,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

@Composable
private fun UpdateCardPreviewHost(
  logoState: UpdateLogoState,
  stage: UpdateStage,
  subtitle: String,
  statusText: String,
  progress: Float = 0f,
  downloadedBytes: Long = 0L,
  totalBytes: Long = 0L,
  speedBytesPerSec: Long = 0L
) {
  val installed = InstalledAppInfo("com.aurix.music", "1.6.8", 10608L, emptySet())
  val release = RemoteVersionInfo(
    versionName = "1.6.8",
    versionCode = 10608L,
    releaseDate = "2026-11-16",
    apkUrl = "",
    sha256 = "",
    notes = UpdateManager.CURRENT_RELEASE_NOTES,
    releasePageUrl = "https://github.com/MEYYYNASH/AURIX/releases/tag/v1.6.8"
  )
  val uiState = UpdateUiState(
    stage = stage,
    installed = installed,
    latestRelease = release,
    subtitleMessage = subtitle,
    statusMessage = statusText,
    progress = progress,
    downloadedBytes = downloadedBytes,
    totalBytes = totalBytes,
    speedBytesPerSec = speedBytesPerSec
  )
  AurixTheme(darkTheme = true) {
    Box(
      modifier = Modifier
        .background(Color(0xFF0A0E1A))
        .padding(16.dp)
    ) {
      AppUpdateReleaseCard(
        logoState = logoState,
        updateUiState = uiState,
        animatedProgress = progress,
        darkTheme = true,
        onCheckUpdate = {},
        onOpenReleaseNotes = {},
        onOpenGitHubRepo = {}
      )
    }
  }
}

@Preview(name = "UpdateCard - Available", showBackground = true)
@Composable
private fun UpdateCardAvailablePreview() {
  UpdateCardPreviewHost(
    logoState = UpdateLogoState.Available,
    stage = UpdateStage.Available,
    subtitle = "AURIX v1.6.8 is ready to download",
    statusText = "Update available: v1.6.8 (code 10608)"
  )
}

@Preview(name = "UpdateCard - Downloading", showBackground = true)
@Composable
private fun UpdateCardDownloadingPreview() {
  UpdateCardPreviewHost(
    logoState = UpdateLogoState.Downloading,
    stage = UpdateStage.Downloading,
    subtitle = "Downloading v1.6.8 · 4.2 MB/s",
    statusText = "Downloading 62% (4.2 MB/s)",
    progress = 0.62f,
    downloadedBytes = 24L * 1024L * 1024L,
    totalBytes = 38L * 1024L * 1024L,
    speedBytesPerSec = 4L * 1024L * 1024L
  )
}

@Preview(name = "UpdateCard - Done", showBackground = true)
@Composable
private fun UpdateCardDonePreview() {
  UpdateCardPreviewHost(
    logoState = UpdateLogoState.Done,
    stage = UpdateStage.Done,
    subtitle = "Installer finished — tap Restart App to apply",
    statusText = "Ready to restart (v1.6.8)",
    progress = 1f
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomAccentColorPickerSheet(
  currentAccentHex: String,
  onApplyAccent: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val initialHsv = remember(currentAccentHex) {
    val hsv = FloatArray(3)
    val parsedInt = runCatching {
      android.graphics.Color.parseColor(currentAccentHex)
    }.getOrDefault(android.graphics.Color.parseColor("#8B5CF6"))
    android.graphics.Color.colorToHSV(parsedInt, hsv)
    hsv
  }

  var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
  var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0.20f, 1f)) }
  var brightness by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.35f, 1f)) }

  val currentIntColor = remember(hue, saturation, brightness) {
    android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness))
  }
  val previewAccent = remember(currentIntColor) { Color(currentIntColor) }
  val previewLightAccent = remember(previewAccent) { lerp(previewAccent, Color.White, 0.32f) }
  val previewSecondaryGlow = remember(previewAccent) { lerp(previewAccent, Color(0xFFD946EF), 0.28f) }
  val computedHex = remember(currentIntColor) {
    String.format(Locale.US, "#%06X", 0xFFFFFF and currentIntColor)
  }

  var hexInput by remember(computedHex) { mutableStateOf(computedHex.removePrefix("#")) }

  fun updateFromHex(rawHex: String) {
    val clean = rawHex.uppercase(Locale.US).filter { it in '0'..'9' || it in 'A'..'F' }.take(6)
    hexInput = clean
    if (clean.length == 6) {
      runCatching {
        val colorInt = android.graphics.Color.parseColor("#$clean")
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(colorInt, hsv)
        hue = hsv[0].coerceIn(0f, 360f)
        saturation = hsv[1].coerceIn(0.10f, 1f)
        brightness = hsv[2].coerceIn(0.25f, 1f)
      }
    }
  }

  val curatedSwatches = remember {
    listOf(
      "#8B5CF6", "#A855F7", "#D946EF", "#EC4899",
      "#F43F5E", "#EF4444", "#F97316", "#F59E0B",
      "#22C55E", "#10B981", "#14B8A6", "#06B6D4",
      "#0EA5E9", "#007AFF", "#6366F1", "#818CF8"
    )
  }

  val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
  val sheetBg = if (isDark) Color(0xFF0A0810) else MaterialTheme.colorScheme.surface.copy(alpha = 0.98f)
  val innerCardBg = if (isDark) Color(0xFF120E1D).copy(alpha = 0.90f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
  val primaryText = if (isDark) Color(0xFFF4F2FB) else MaterialTheme.colorScheme.onSurface
  val mutedText = if (isDark) Color(0xFF8F8AA6) else MaterialTheme.colorScheme.onSurfaceVariant
  val subtleBg = if (isDark) Color.White.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
  val subtleBorder = if (isDark) Color.White.copy(alpha = 0.10f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
  val accentText = if (isDark) previewLightAccent else previewAccent

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val sheetShape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)
  val borderBrush = Brush.linearGradient(
    colors = if (isDark) {
      listOf(
        Color.White.copy(alpha = 0.18f),
        previewAccent.copy(alpha = 0.42f),
        previewLightAccent.copy(alpha = 0.18f),
        Color.White.copy(alpha = 0.08f)
      )
    } else {
      listOf(
        Color.White.copy(alpha = 0.95f),
        previewAccent.copy(alpha = 0.30f),
        Color.Black.copy(alpha = 0.08f)
      )
    }
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = primaryText,
    scrimColor = Color(0xFF05040A).copy(alpha = if (isDark) 0.74f else 0.45f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .shadow(
          elevation = if (isDark) 24.dp else 14.dp,
          shape = sheetShape,
          ambientColor = previewAccent.copy(alpha = if (isDark) 0.36f else 0.16f),
          spotColor = previewSecondaryGlow.copy(alpha = if (isDark) 0.28f else 0.12f)
        )
        .clip(sheetShape)
        .background(sheetBg)
        .drawBehind {
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(previewAccent.copy(alpha = if (isDark) 0.26f else 0.11f), Color.Transparent),
              center = Offset(size.width * 0.16f, size.height * 0.14f),
              radius = size.maxDimension * 0.65f
            ),
            radius = size.maxDimension * 0.65f,
            center = Offset(size.width * 0.16f, size.height * 0.14f)
          )
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(previewSecondaryGlow.copy(alpha = if (isDark) 0.16f else 0.07f), Color.Transparent),
              center = Offset(size.width * 0.88f, size.height * 0.78f),
              radius = size.maxDimension * 0.60f
            ),
            radius = size.maxDimension * 0.60f,
            center = Offset(size.width * 0.88f, size.height * 0.78f)
          )
          drawRect(
            brush = Brush.horizontalGradient(
              colors = listOf(
                Color.Transparent,
                previewAccent.copy(alpha = 0.88f),
                previewLightAccent,
                previewAccent.copy(alpha = 0.88f),
                Color.Transparent
              )
            ),
            topLeft = Offset.Zero,
            size = androidx.compose.ui.geometry.Size(size.width, 2.5.dp.toPx())
          )
        }
        .border(1.dp, borderBrush, sheetShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 12.dp)
          .windowInsetsPadding(WindowInsets.navigationBars),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Glowing drag handle
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
          contentAlignment = Alignment.Center
        ) {
          Box(
            modifier = Modifier
              .width(44.dp)
              .height(4.5.dp)
              .clip(CircleShape)
              .background(
                Brush.horizontalGradient(
                  colors = listOf(
                    previewAccent.copy(alpha = 0.45f),
                    previewLightAccent.copy(alpha = 0.94f),
                    previewAccent.copy(alpha = 0.45f)
                  )
                )
              )
          )
        }

        // Top Header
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
                    previewAccent.copy(alpha = 0.30f),
                    previewSecondaryGlow.copy(alpha = 0.16f)
                  )
                )
              )
              .border(1.dp, previewLightAccent.copy(alpha = 0.40f), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.Palette,
              contentDescription = null,
              tint = previewLightAccent,
              modifier = Modifier.size(22.dp)
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.settings_accent),
              style = MaterialTheme.typography.titleLarge.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
              ),
              color = primaryText
            )
            Text(
              text = "Customize glass glow, buttons & highlights",
              style = MaterialTheme.typography.bodySmall,
              color = accentText
            )
          }

          Surface(
            shape = CircleShape,
            color = subtleBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, subtleBorder),
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .clickable { onDismiss() }
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.action_cancel),
                tint = mutedText,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        // Live Glass Accent Preview Card
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = innerCardBg,
          border = androidx.compose.foundation.BorderStroke(1.dp, accentText.copy(alpha = 0.28f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Box(
              modifier = Modifier
                .size(54.dp)
                .shadow(
                  elevation = 12.dp,
                  shape = RoundedCornerShape(16.dp),
                  ambientColor = previewAccent.copy(alpha = 0.55f),
                  spotColor = previewLightAccent.copy(alpha = 0.45f)
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                  Brush.linearGradient(
                    colors = listOf(previewLightAccent, previewAccent)
                  )
                )
                .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(16.dp)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(24.dp)
              )
            }

            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Text(
                text = "AURIX Accent Preview",
                style = MaterialTheme.typography.titleSmall.copy(
                  fontWeight = FontWeight.Bold,
                  brush = Brush.linearGradient(
                    colors = if (isDark) {
                      listOf(primaryText, previewLightAccent, previewAccent)
                    } else {
                      listOf(primaryText, previewAccent)
                    }
                  )
                )
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Surface(
                  shape = RoundedCornerShape(999.dp),
                  color = previewAccent.copy(alpha = 0.16f),
                  border = androidx.compose.foundation.BorderStroke(1.dp, accentText.copy(alpha = 0.34f))
                ) {
                  Text(
                    text = computedHex,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = accentText,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                  )
                }
                Text(
                  text = "Live Glow Preview",
                  style = MaterialTheme.typography.labelSmall,
                  color = mutedText
                )
              }
            }
          }
        }

        // Hex Code Input Row
        OutlinedTextField(
          value = hexInput,
          onValueChange = { updateFromHex(it) },
          singleLine = true,
          label = { Text("HEX Color Code") },
          prefix = {
            Text(
              text = "#",
              color = accentText,
              fontWeight = FontWeight.Bold
            )
          },
          shape = RoundedCornerShape(16.dp),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = previewAccent,
            unfocusedBorderColor = subtleBorder,
            focusedLabelColor = accentText,
            unfocusedLabelColor = mutedText,
            focusedTextColor = primaryText,
            unfocusedTextColor = primaryText,
            cursorColor = accentText
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("custom_accent_hex_input")
        )

        // Hue, Saturation, Brightness Sliders
        val sliderInactiveTrack = if (isDark) Color.White.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceVariant
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Hue",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = mutedText
            )
            Text(
              text = "${hue.roundToInt()}°",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = accentText
            )
          }
          Slider(
            value = hue,
            onValueChange = { hue = it },
            valueRange = 0f..360f,
            colors = SliderDefaults.colors(
              thumbColor = accentText,
              activeTrackColor = previewAccent,
              inactiveTrackColor = sliderInactiveTrack
            ),
            modifier = Modifier.fillMaxWidth()
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Saturation",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = mutedText
            )
            Text(
              text = "${(saturation * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = accentText
            )
          }
          Slider(
            value = saturation,
            onValueChange = { saturation = it },
            valueRange = 0.15f..1f,
            colors = SliderDefaults.colors(
              thumbColor = accentText,
              activeTrackColor = previewAccent,
              inactiveTrackColor = sliderInactiveTrack
            ),
            modifier = Modifier.fillMaxWidth()
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "Brightness",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
              color = mutedText
            )
            Text(
              text = "${(brightness * 100).roundToInt()}%",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = accentText
            )
          }
          Slider(
            value = brightness,
            onValueChange = { brightness = it },
            valueRange = 0.35f..1f,
            colors = SliderDefaults.colors(
              thumbColor = accentText,
              activeTrackColor = previewAccent,
              inactiveTrackColor = sliderInactiveTrack
            ),
            modifier = Modifier.fillMaxWidth()
          )
        }

        // Quick Swatches Grid (2 rows of 8)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          curatedSwatches.chunked(8).forEach { rowHexes ->
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              rowHexes.forEach { swatchHex ->
                val swatchColor = remember(swatchHex) {
                  Color(android.graphics.Color.parseColor(swatchHex))
                }
                val isSelected = computedHex.equals(swatchHex, ignoreCase = true)
                Box(
                  modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .then(
                      if (isSelected) Modifier.border(2.dp, primaryText, CircleShape).padding(2.5.dp)
                      else Modifier.border(1.dp, subtleBorder, CircleShape)
                    )
                    .clip(CircleShape)
                    .background(swatchColor)
                    .clickable { updateFromHex(swatchHex.removePrefix("#")) }
                )
              }
            }
          }
        }

        // Action Buttons: Cancel & Apply Accent Color
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = subtleBg,
            border = androidx.compose.foundation.BorderStroke(1.dp, subtleBorder),
            modifier = Modifier
              .weight(1f)
              .height(50.dp)
              .clip(RoundedCornerShape(18.dp))
              .clickable { onDismiss() }
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = stringResource(id = R.string.action_cancel),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = primaryText
              )
            }
          }

          Box(
            modifier = Modifier
              .weight(1.35f)
              .height(50.dp)
              .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = previewAccent.copy(alpha = 0.45f),
                spotColor = previewLightAccent.copy(alpha = 0.38f)
              )
              .clip(RoundedCornerShape(18.dp))
              .background(
                Brush.horizontalGradient(
                  colors = listOf(previewAccent, previewLightAccent)
                )
              )
              .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(18.dp))
              .clickable { onApplyAccent(computedHex) }
              .testTag("apply_custom_accent_button"),
            contentAlignment = Alignment.Center
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(18.dp)
              )
              Text(
                text = "Apply Color",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
              )
            }
          }
        }
      }
    }
  }
}

