package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.LyricsResult
import com.example.model.Song
import kotlinx.coroutines.flow.StateFlow

private enum class DesktopInspectorTab(val label: String, val icon: ImageVector) {
  QUEUE("Queue", Icons.Rounded.QueueMusic),
  LYRICS("Lyrics", Icons.Rounded.Lyrics),
  FOR_YOU("For You", Icons.Rounded.AutoAwesome)
}

/**
 * ============================================================================
 * AURIX DESKTOP STUDIO MODE (v2.7.2 — Clean Matte-Frosted Adaptive Studio)
 * ============================================================================
 * Responsive 3-Pane Desktop Music Studio designed for Tablets, Foldables,
 * ChromeOS, Samsung DeX, Windows WSA, and 1-tap Desktop preview on phones:
 * - Adapts cleanly via BoxWithConstraints:
 *   • Narrow (< 700dp): slim icon rail + overlay right inspector so the center
 *     stage NEVER gets crushed or clipped.
 *   • Wide (>= 700dp): expandable sidebar + docked 272dp Music Engine Inspector.
 * - Clean matte-frosted surfaces aligned with AurixCleanDock (no noisy rainbow glass).
 * - 3-tab Studio Inspector: Auto Music & Live Queue | Synced Karaoke Lyrics | For You.
 * - Full-width Bottom Now Playing Transport Dock with Current Song, Artist Name,
 *   interactive live scrubber (`2:15 / 4:02`), Auto Music indicator, Shuffle/Repeat,
 *   Like, Equalizer, and Full Player launch.
 */
@Composable
fun AurixPcDesktopStudioShell(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelectTab: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  positionFlow: StateFlow<Long>,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  ambientColors: Pair<Color, Color>?,
  darkTheme: Boolean,
  glassThemeId: String,
  glassBlurPx: Float,
  reducedMotion: Boolean,
  queue: List<Song> = emptyList(),
  recommendedSongs: List<Song> = emptyList(),
  autoMusicEnabled: Boolean = true,
  autoMusicStatus: String = "",
  isGeneratingAutoQueue: Boolean = false,
  onToggleAutoMusic: (Boolean) -> Unit = {},
  onGenerateContinuousQueue: () -> Unit = {},
  onSelectQueueSong: (Song, List<Song>) -> Unit = { _, _ -> },
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onFavoriteClick: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onOpenFullNowPlaying: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onExitPcMode: () -> Unit,
  onCenterStagePaddingChanged: (PaddingValues) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary
  val liquidGlass = com.example.ui.glass.LocalAurixLiquidGlass.current
  val effectiveBlurFactor = ((glassBlurPx.coerceIn(0f, 40f) + liquidGlass.blurRadiusDp) * 0.5f / 40f).coerceIn(0f, 1f)
  val glassAlphaBoost = (liquidGlass.surfaceOpacity * 0.35f).coerceIn(0f, 0.28f)
  val tintWarmth = if (glassThemeId.equals("oled", ignoreCase = true)) 0xFF07080F else 0xFF101622
  val panelBg = if (darkTheme) {
    Color(tintWarmth).copy(alpha = (0.72f + glassAlphaBoost - effectiveBlurFactor * 0.08f).coerceIn(0.66f, 0.96f))
  } else {
    Color.White.copy(alpha = (0.82f + glassAlphaBoost * 0.5f).coerceIn(0.78f, 0.97f))
  }
  val cardBg = if (darkTheme) {
    Color(0xFF182030).copy(alpha = (0.64f + glassAlphaBoost).coerceIn(0.58f, 0.94f))
  } else {
    Color(0xFFF3F6FB).copy(alpha = (0.85f + glassAlphaBoost * 0.4f).coerceIn(0.80f, 0.96f))
  }
  val borderColor = if (darkTheme) {
    Color.White.copy(alpha = (0.10f + effectiveBlurFactor * 0.12f).coerceIn(0.08f, 0.24f))
  } else {
    Color.Black.copy(alpha = 0.09f)
  }
  val primaryText = MaterialTheme.colorScheme.onSurface
  val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant

  val livePositionMs by positionFlow.collectAsStateWithLifecycle()
  val effectiveDurationMs = remember(durationMs, currentSong?.durationSeconds) {
    when {
      durationMs > 0L -> durationMs
      (currentSong?.durationSeconds ?: 0L) > 0L -> (currentSong?.durationSeconds ?: 0L) * 1000L
      else -> 0L
    }
  }
  val progressFraction = remember(livePositionMs, effectiveDurationMs, currentSong) {
    if (currentSong == null || effectiveDurationMs <= 0L) 0f
    else (livePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
  }

  var isDraggingSeek by remember { mutableStateOf(false) }
  var dragSeekFraction by remember { mutableFloatStateOf(0f) }
  val displayedFraction = if (isDraggingSeek) dragSeekFraction else progressFraction
  val displayedPositionMs = if (isDraggingSeek && effectiveDurationMs > 0L) {
    (dragSeekFraction * effectiveDurationMs).toLong()
  } else {
    livePositionMs
  }

  var showShortcutsBanner by remember { mutableStateOf(false) }
  var activeInspectorTab by remember { mutableStateOf(DesktopInspectorTab.QUEUE) }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
          Key.MediaPlayPause -> {
            onPlayPause()
            true
          }
          Key.DirectionLeft -> {
            if (currentSong != null) {
              onSeekTo((livePositionMs - 5_000L).coerceAtLeast(0L))
              true
            } else false
          }
          Key.DirectionRight -> {
            if (currentSong != null && effectiveDurationMs > 0L) {
              onSeekTo((livePositionMs + 5_000L).coerceAtMost(effectiveDurationMs))
              true
            } else false
          }
          Key.Escape -> {
            when {
              showShortcutsBanner -> {
                showShortcutsBanner = false
                true
              }
              else -> false
            }
          }
          Key.F -> {
            if (currentSong != null) {
              onOpenFullNowPlaying()
              true
            } else false
          }
          Key.One -> { if (tabs.isNotEmpty()) onSelectTab(0); true }
          Key.Two -> { if (tabs.size > 1) onSelectTab(1); true }
          Key.Three -> { if (tabs.size > 2) onSelectTab(2); true }
          Key.Four -> { if (tabs.size > 3) onSelectTab(3); true }
          else -> false
        }
      }
      .testTag("pc_desktop_studio_shell")
  ) {
    val viewportWidth = maxWidth
    val isTabletWidth = viewportWidth >= 600.dp
    val isWidescreenDesktop = viewportWidth >= 880.dp
    val isUltraWideDesktop = viewportWidth >= 1120.dp
    val isSidebarDefaultExpanded = viewportWidth >= 960.dp

    var sidebarExpanded by remember(isSidebarDefaultExpanded) { mutableStateOf(isSidebarDefaultExpanded) }
    var showRightInspector by remember(isWidescreenDesktop) { mutableStateOf(isWidescreenDesktop) }

    val sidebarWidth by animateDpAsState(
      targetValue = when {
        sidebarExpanded && isUltraWideDesktop -> 208.dp
        sidebarExpanded && isTabletWidth -> 188.dp
        sidebarExpanded -> 158.dp
        else -> 64.dp
      },
      animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.84f, stiffness = 440f),
      label = "desktop_sidebar_width"
    )

    val inspectorDocked = showRightInspector && isWidescreenDesktop
    val inspectorWidth = when {
      isUltraWideDesktop -> 320.dp
      isWidescreenDesktop -> 284.dp
      else -> 268.dp
    }
    val topBarHeight = 54.dp
    val bottomDockHeight = if (isTabletWidth) 88.dp else 98.dp

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    // Compute exact safe center-stage insets so content sits cleanly inside the studio frame
    LaunchedEffect(
      sidebarWidth,
      inspectorDocked,
      inspectorWidth,
      showShortcutsBanner,
      topBarHeight,
      bottomDockHeight,
      statusTop,
      navBottom
    ) {
      val startPad = 10.dp + sidebarWidth + 10.dp
      val endPad = if (inspectorDocked) (10.dp + inspectorWidth + 10.dp) else 10.dp
      val topPad = statusTop + 8.dp + topBarHeight + 8.dp + (if (showShortcutsBanner) 40.dp else 0.dp)
      val bottomPad = navBottom + 8.dp + bottomDockHeight + 8.dp
      onCenterStagePaddingChanged(
        PaddingValues(start = startPad, top = topPad, end = endPad, bottom = bottomPad)
      )
    }

    Column(
      modifier = Modifier.fillMaxSize(),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // ======================================================================
      // 1. TOP DESKTOP & TABLET STUDIO BAR
      // ======================================================================
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = panelBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (darkTheme) 6.dp else 3.dp,
        modifier = Modifier
          .fillMaxWidth()
          .height(topBarHeight)
      ) {
        Row(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            IconButton(
              onClick = { sidebarExpanded = !sidebarExpanded },
              modifier = Modifier.testTag("desktop_toggle_sidebar_button")
            ) {
              Icon(
                imageVector = if (sidebarExpanded) Icons.Rounded.MenuOpen else Icons.Rounded.Menu,
                contentDescription = "Toggle sidebar",
                tint = primaryText,
                modifier = Modifier.size(21.dp)
              )
            }
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(accent.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isWidescreenDesktop) Icons.Rounded.DesktopWindows else Icons.Rounded.Tablet,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(16.dp)
              )
            }
            Text(
              text = "AURIX Studio",
              style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.2).sp
              ),
              color = primaryText,
              maxLines = 1
            )
            if (isTabletWidth) {
              Surface(
                shape = CircleShape,
                color = if (autoMusicEnabled) accent.copy(alpha = 0.14f) else cardBg,
                border = BorderStroke(1.dp, if (autoMusicEnabled) accent.copy(alpha = 0.30f) else borderColor),
                onClick = { onToggleAutoMusic(!autoMusicEnabled) },
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .defaultMinSize(minHeight = 38.dp)
                  .testTag("desktop_top_automusic_chip")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Box(
                    modifier = Modifier
                      .size(6.dp)
                      .clip(CircleShape)
                      .background(if (autoMusicEnabled) Color(0xFF22C55E) else secondaryText)
                  )
                  Text(
                    text = if (autoMusicEnabled) "Auto Music ON" else "Auto Music OFF",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (autoMusicEnabled) accent else secondaryText
                  )
                }
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            if (tabs.size > 1 && isTabletWidth) {
              DesktopTopChipButton(
                icon = Icons.Rounded.Search,
                label = if (isUltraWideDesktop) "Search" else "",
                active = selectedIndex == 1,
                accent = accent,
                cardBg = cardBg,
                borderColor = borderColor,
                onClick = { onSelectTab(1) },
                testTag = "desktop_quick_search_button"
              )
            }
            if (isTabletWidth) {
              DesktopTopChipButton(
                icon = Icons.Rounded.Keyboard,
                label = "Keys",
                active = showShortcutsBanner,
                accent = accent,
                cardBg = cardBg,
                borderColor = borderColor,
                onClick = { showShortcutsBanner = !showShortcutsBanner },
                testTag = "desktop_shortcuts_button"
              )
            }
            DesktopTopChipButton(
              icon = Icons.Rounded.ViewSidebar,
              label = if (isTabletWidth) "Panel" else "",
              active = showRightInspector,
              accent = accent,
              cardBg = cardBg,
              borderColor = borderColor,
              onClick = { showRightInspector = !showRightInspector },
              testTag = "desktop_toggle_inspector_button"
            )
            Surface(
              onClick = onExitPcMode,
              shape = CircleShape,
              color = Color(0xFFEF4444).copy(alpha = 0.14f),
              border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.32f)),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .defaultMinSize(minHeight = 38.dp)
                .testTag("desktop_exit_mode_button")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.CloseFullscreen,
                  contentDescription = "Exit Desktop Mode",
                  tint = Color(0xFFEF4444),
                  modifier = Modifier.size(15.dp)
                )
                Text(
                  text = "Exit",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = Color(0xFFEF4444)
                )
              }
            }
          }
        }
      }

      // Optional Keyboard Shortcuts Guide Strip
      AnimatedVisibility(visible = showShortcutsBanner) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = panelBg,
          border = BorderStroke(1.dp, borderColor),
          modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text(
              text = "← / → Seek ±5s   ·   F Full Player   ·   1–4 Switch Tabs   ·   Esc Dismiss",
              style = MaterialTheme.typography.labelSmall,
              color = secondaryText,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      // ======================================================================
      // 2. MIDDLE ROW: LEFT RAIL + TRANSPARENT CENTER STAGE + RIGHT INSPECTOR
      // ======================================================================
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
      ) {
        Row(
          modifier = Modifier.fillMaxSize(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          // LEFT NAVIGATION SIDEBAR / RAIL
          Surface(
            shape = RoundedCornerShape(20.dp),
            color = panelBg,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = if (darkTheme) 6.dp else 3.dp,
            modifier = Modifier
              .width(sidebarWidth)
              .fillMaxHeight()
          ) {
            Column(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                tabs.forEachIndexed { index, tab ->
                  val isSelected = index == selectedIndex
                  val itemBg by animateColorAsState(
                    targetValue = if (isSelected) accent.copy(alpha = 0.16f) else Color.Transparent,
                    animationSpec = tween(180),
                    label = "desktop_nav_bg"
                  )
                  val itemFg by animateColorAsState(
                    targetValue = if (isSelected) accent else secondaryText,
                    animationSpec = tween(180),
                    label = "desktop_nav_fg"
                  )
                  Row(
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .clip(RoundedCornerShape(14.dp))
                      .background(itemBg)
                      .clickable { onSelectTab(index) }
                      .padding(horizontal = if (sidebarExpanded) 12.dp else 0.dp)
                      .testTag("desktop_nav_tab_$index"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (sidebarExpanded) Arrangement.Start else Arrangement.Center
                  ) {
                    if (isSelected && sidebarExpanded) {
                      Box(
                        modifier = Modifier
                          .width(3.dp)
                          .height(18.dp)
                          .clip(CircleShape)
                          .background(accent)
                      )
                      Spacer(modifier = Modifier.width(8.dp))
                    }
                    Icon(
                      imageVector = if (isSelected) tab.icon else tab.inactiveIcon,
                      contentDescription = tab.label,
                      tint = itemFg,
                      modifier = Modifier.size(21.dp)
                    )
                    if (sidebarExpanded) {
                      Spacer(modifier = Modifier.width(10.dp))
                      Text(
                        text = tab.label,
                        style = MaterialTheme.typography.bodyMedium.copy(
                          fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) primaryText else secondaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }

              // Bottom Quick Actions in Sidebar
              Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                HorizontalDivider(color = borderColor)
                if (currentSong != null) {
                  Surface(
                    onClick = onOpenFullNowPlaying,
                    shape = RoundedCornerShape(14.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, borderColor),
                    modifier = Modifier
                      .fillMaxWidth()
                      .height(48.dp)
                      .testTag("desktop_sidebar_full_player")
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = if (sidebarExpanded) 10.dp else 0.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = if (sidebarExpanded) Arrangement.Start else Arrangement.Center
                    ) {
                      Icon(
                        imageVector = Icons.Rounded.OpenInFull,
                        contentDescription = "Open Full Player",
                        tint = primaryText,
                        modifier = Modifier.size(18.dp)
                      )
                      if (sidebarExpanded) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                          text = "Now Playing",
                          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                          color = primaryText,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis
                        )
                      }
                    }
                  }
                }
                Surface(
                  onClick = onGenerateContinuousQueue,
                  shape = RoundedCornerShape(14.dp),
                  color = accent.copy(alpha = 0.14f),
                  border = BorderStroke(1.dp, accent.copy(alpha = 0.28f)),
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("desktop_sidebar_generate_queue")
                ) {
                  Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = if (sidebarExpanded) 10.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = if (sidebarExpanded) Arrangement.Start else Arrangement.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.AutoAwesome,
                      contentDescription = "Generate Auto Music Queue",
                      tint = accent,
                      modifier = Modifier.size(18.dp)
                    )
                    if (sidebarExpanded) {
                      Spacer(modifier = Modifier.width(8.dp))
                      Text(
                        text = "Auto Queue",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                  }
                }
              }
            }
          }

          // Center space intentionally transparent so underlying AurixApp screens show cleanly!
          Spacer(modifier = Modifier.weight(1f))

          // DOCKED RIGHT STUDIO INSPECTOR (Widescreen >= 880dp)
          if (inspectorDocked) {
            DesktopRightMusicEngineInspector(
              width = inspectorWidth,
              activeTab = activeInspectorTab,
              onSelectTab = { activeInspectorTab = it },
              currentSong = currentSong,
              livePositionMs = livePositionMs,
              lyricsResult = lyricsResult,
              lyricOffsetMs = lyricOffsetMs,
              queue = queue,
              recommendedSongs = recommendedSongs,
              autoMusicEnabled = autoMusicEnabled,
              autoMusicStatus = autoMusicStatus,
              isGeneratingAutoQueue = isGeneratingAutoQueue,
              panelBg = panelBg,
              cardBg = cardBg,
              borderColor = borderColor,
              accent = accent,
              onToggleAutoMusic = onToggleAutoMusic,
              onGenerateContinuousQueue = onGenerateContinuousQueue,
              onSelectSong = onSelectQueueSong,
              onSeekTo = onSeekTo,
              onClose = { showRightInspector = false }
            )
          }
        }

        // OVERLAY RIGHT INSPECTOR ON TABLET/PORTRAIT (< 880dp)
        // Prevents squeezing the center workspace!
        androidx.compose.animation.AnimatedVisibility(
          visible = showRightInspector && !isWidescreenDesktop,
          enter = fadeIn(tween(180)) + expandHorizontally(expandFrom = Alignment.End),
          exit = fadeOut(tween(150)) + shrinkHorizontally(shrinkTowards = Alignment.End),
          modifier = Modifier.align(Alignment.CenterEnd)
        ) {
          DesktopRightMusicEngineInspector(
            width = (viewportWidth - 84.dp).coerceIn(260.dp, 340.dp),
            activeTab = activeInspectorTab,
            onSelectTab = { activeInspectorTab = it },
            currentSong = currentSong,
            livePositionMs = livePositionMs,
            lyricsResult = lyricsResult,
            lyricOffsetMs = lyricOffsetMs,
            queue = queue,
            recommendedSongs = recommendedSongs,
            autoMusicEnabled = autoMusicEnabled,
            autoMusicStatus = autoMusicStatus,
            isGeneratingAutoQueue = isGeneratingAutoQueue,
            panelBg = panelBg,
            cardBg = cardBg,
            borderColor = borderColor,
            accent = accent,
            onToggleAutoMusic = onToggleAutoMusic,
            onGenerateContinuousQueue = onGenerateContinuousQueue,
            onSelectSong = onSelectQueueSong,
            onSeekTo = onSeekTo,
            onClose = { showRightInspector = false }
          )
        }
      }

      // ======================================================================
      // 3. BOTTOM FULL-WIDTH DESKTOP & TABLET TRANSPORT DOCK
      // ======================================================================
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = panelBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = if (darkTheme) 10.dp else 5.dp,
        modifier = Modifier
          .fillMaxWidth()
          .height(bottomDockHeight)
          .testTag("desktop_transport_dock")
      ) {
        if (isTabletWidth) {
          // Widescreen 3-Zone Transport Dock: Track Info | Controls + Scrubber | Quick Actions
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            // Left: Current Song + Artist Name
            Row(
              modifier = Modifier
                .weight(0.32f)
                .defaultMinSize(minHeight = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = currentSong != null) { onOpenFullNowPlaying() }
                .padding(4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              DesktopSongArtwork(
                song = currentSong,
                cornerRadius = 12.dp,
                modifier = Modifier
                  .size(54.dp)
                  .then(
                    if (isPlaying && currentSong != null) {
                      Modifier.border(1.5.dp, accent.copy(alpha = 0.72f), RoundedCornerShape(12.dp))
                    } else Modifier
                  )
              )
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                Text(
                  text = currentSong?.title ?: "Nothing playing",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = currentSong?.artist ?: "Pick a song to start",
                  style = MaterialTheme.typography.bodySmall,
                  color = secondaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
              if (currentSong != null) {
                IconButton(
                  onClick = onFavoriteClick
                ) {
                  Icon(
                    imageVector = if (currentSong.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Toggle Favorite",
                    tint = if (currentSong.isFavorite) Color(0xFFEF4444) else secondaryText,
                    modifier = Modifier.size(19.dp)
                  )
                }
              }
            }

            // Center: Transport Buttons + Interactive 2:15 / 4:02 Scrubber
            Column(
              modifier = Modifier.weight(0.44f),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
              ) {
                IconButton(onClick = onToggleShuffle) {
                  Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Shuffle",
                    tint = if (shuffleEnabled) accent else secondaryText,
                    modifier = Modifier.size(18.dp)
                  )
                }
                IconButton(onClick = onPrevious) {
                  Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous",
                    tint = primaryText,
                    modifier = Modifier.size(22.dp)
                  )
                }
                FilledIconButton(
                  onClick = onPlayPause,
                  colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                  ),
                  modifier = Modifier.size(48.dp)
                ) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(22.dp)
                  )
                }
                IconButton(onClick = onNext) {
                  Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = primaryText,
                    modifier = Modifier.size(22.dp)
                  )
                }
                IconButton(onClick = onToggleRepeat) {
                  Icon(
                    imageVector = Icons.Rounded.Repeat,
                    contentDescription = "Repeat",
                    tint = if (repeatEnabled) accent else secondaryText,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = formatDesktopTimestamp(displayedPositionMs),
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = secondaryText
                )
                Slider(
                  value = displayedFraction,
                  onValueChange = { frac ->
                    if (currentSong != null && effectiveDurationMs > 0L) {
                      isDraggingSeek = true
                      dragSeekFraction = frac
                    }
                  },
                  onValueChangeFinished = {
                    if (isDraggingSeek && effectiveDurationMs > 0L) {
                      onSeekTo((dragSeekFraction * effectiveDurationMs).toLong())
                    }
                    isDraggingSeek = false
                  },
                  enabled = currentSong != null && effectiveDurationMs > 0L,
                  colors = SliderDefaults.colors(
                    thumbColor = accent,
                    activeTrackColor = accent,
                    inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .height(18.dp)
                )
                Text(
                  text = formatDesktopTimestamp(effectiveDurationMs),
                  style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                  color = secondaryText
                )
              }
            }

            // Right: Equalizer + Inspector + Full Player
            Row(
              modifier = Modifier.weight(0.24f),
              horizontalArrangement = Arrangement.End,
              verticalAlignment = Alignment.CenterVertically
            ) {
              IconButton(onClick = onOpenEqualizer) {
                Icon(
                  imageVector = Icons.Rounded.Equalizer,
                  contentDescription = "Equalizer",
                  tint = secondaryText,
                  modifier = Modifier.size(20.dp)
                )
              }
              IconButton(
                onClick = { showRightInspector = !showRightInspector }
              ) {
                Icon(
                  imageVector = Icons.Rounded.QueueMusic,
                  contentDescription = "Queue & Engine",
                  tint = if (showRightInspector) accent else secondaryText,
                  modifier = Modifier.size(20.dp)
                )
              }
              IconButton(
                onClick = onOpenFullNowPlaying,
                enabled = currentSong != null
              ) {
                Icon(
                  imageVector = Icons.Rounded.OpenInFull,
                  contentDescription = "Full Player",
                  tint = if (currentSong != null) primaryText else secondaryText.copy(alpha = 0.4f),
                  modifier = Modifier.size(19.dp)
                )
              }
            }
          }
        } else {
          // Compact Desktop Dock (< 600dp portrait preview): 2 crisp rows so nothing ever overflows!
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Row(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .clickable(enabled = currentSong != null) { onOpenFullNowPlaying() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                DesktopSongArtwork(
                  song = currentSong,
                  cornerRadius = 10.dp,
                  modifier = Modifier.size(40.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = currentSong?.title ?: "Ready to play",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = currentSong?.artist ?: "AURIX Desktop Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onPrevious) {
                  Icon(Icons.Rounded.SkipPrevious, "Previous", tint = primaryText, modifier = Modifier.size(20.dp))
                }
                FilledIconButton(
                  onClick = onPlayPause,
                  colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accent,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                  ),
                  modifier = Modifier.size(48.dp)
                ) {
                  Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(20.dp)
                  )
                }
                IconButton(onClick = onNext) {
                  Icon(Icons.Rounded.SkipNext, "Next", tint = primaryText, modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = onOpenEqualizer) {
                  Icon(Icons.Rounded.Equalizer, "Equalizer", tint = secondaryText, modifier = Modifier.size(18.dp))
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Text(
                text = formatDesktopTimestamp(displayedPositionMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = secondaryText
              )
              Slider(
                value = displayedFraction,
                onValueChange = { frac ->
                  if (currentSong != null && effectiveDurationMs > 0L) {
                    isDraggingSeek = true
                    dragSeekFraction = frac
                  }
                },
                onValueChangeFinished = {
                  if (isDraggingSeek && effectiveDurationMs > 0L) {
                    onSeekTo((dragSeekFraction * effectiveDurationMs).toLong())
                  }
                  isDraggingSeek = false
                },
                enabled = currentSong != null && effectiveDurationMs > 0L,
                colors = SliderDefaults.colors(
                  thumbColor = accent,
                  activeTrackColor = accent,
                  inactiveTrackColor = primaryText.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                  .weight(1f)
                  .height(18.dp)
              )
              Text(
                text = formatDesktopTimestamp(effectiveDurationMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = secondaryText
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopTopChipButton(
  icon: ImageVector,
  label: String,
  active: Boolean,
  accent: Color,
  cardBg: Color,
  borderColor: Color,
  onClick: () -> Unit,
  testTag: String
) {
  Surface(
    onClick = onClick,
    shape = CircleShape,
    color = if (active) accent.copy(alpha = 0.16f) else cardBg,
    border = BorderStroke(1.dp, if (active) accent.copy(alpha = 0.35f) else borderColor),
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .defaultMinSize(minHeight = 38.dp)
      .testTag(testTag)
  ) {
    Row(
      modifier = Modifier.padding(horizontal = if (label.isNotEmpty()) 11.dp else 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label.ifEmpty { "Toggle panel" },
        tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp)
      )
      if (label.isNotEmpty()) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color = if (active) accent else MaterialTheme.colorScheme.onSurface
        )
      }
    }
  }
}

@Composable
private fun DesktopRightMusicEngineInspector(
  width: androidx.compose.ui.unit.Dp,
  activeTab: DesktopInspectorTab,
  onSelectTab: (DesktopInspectorTab) -> Unit,
  currentSong: Song?,
  livePositionMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  queue: List<Song>,
  recommendedSongs: List<Song>,
  autoMusicEnabled: Boolean,
  autoMusicStatus: String,
  isGeneratingAutoQueue: Boolean,
  panelBg: Color,
  cardBg: Color,
  borderColor: Color,
  accent: Color,
  onToggleAutoMusic: (Boolean) -> Unit,
  onGenerateContinuousQueue: () -> Unit,
  onSelectSong: (Song, List<Song>) -> Unit,
  onSeekTo: (Long) -> Unit,
  onClose: () -> Unit
) {
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = panelBg,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = 8.dp,
    modifier = Modifier
      .width(width)
      .fillMaxHeight()
      .testTag("desktop_music_engine_inspector")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      // Inspector Header + Close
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
            imageVector = activeTab.icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = "Studio Inspector",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        IconButton(onClick = onClose) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close inspector",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
          )
        }
      }

      // 3-Tab Switcher (Queue | Lyrics | For You)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(cardBg)
          .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        DesktopInspectorTab.entries.forEach { tab ->
          val selected = tab == activeTab
          Box(
            modifier = Modifier
              .weight(1f)
              .minimumInteractiveComponentSize()
              .defaultMinSize(minHeight = 40.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) accent else Color.Transparent)
              .clickable { onSelectTab(tab) }
              .padding(horizontal = 4.dp, vertical = 8.dp)
              .testTag("desktop_inspector_tab_${tab.name.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = tab.label,
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1
            )
          }
        }
      }

      // Tab Content
      AnimatedContent(
        targetState = activeTab,
        transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(120)) },
        modifier = Modifier.weight(1f),
        label = "desktop_inspector_body"
      ) { tab ->
        when (tab) {
          DesktopInspectorTab.QUEUE -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              // Auto Music Toggle Card
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = cardBg,
                border = BorderStroke(1.dp, if (autoMusicEnabled) accent.copy(alpha = 0.28f) else borderColor),
                modifier = Modifier.fillMaxWidth()
              ) {
                Column(
                  modifier = Modifier.padding(10.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Auto Music",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                      )
                      Text(
                        text = autoMusicStatus.ifBlank { "Similar songs · No repeats" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                      )
                    }
                    Switch(
                      checked = autoMusicEnabled,
                      onCheckedChange = onToggleAutoMusic
                    )
                  }
                  FilledTonalButton(
                    onClick = onGenerateContinuousQueue,
                    enabled = !isGeneratingAutoQueue,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                      .fillMaxWidth()
                      .defaultMinSize(minHeight = 44.dp)
                  ) {
                    Icon(Icons.Rounded.AutoAwesome, null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                      text = if (isGeneratingAutoQueue) "Generating…" else "Generate Continuous Queue",
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                      maxLines = 1
                    )
                  }
                }
              }

              // Queue List with count header
              val upNext = remember(queue, currentSong?.id) {
                val curIdx = queue.indexOfFirst { it.id == currentSong?.id }
                if (curIdx >= 0) queue.drop(curIdx) else queue
              }
              if (upNext.isNotEmpty()) {
                Text(
                  text = "Up Next (${upNext.size})",
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurfaceVariant
                )
              }
              if (upNext.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  Text(
                    text = "Tap Generate Continuous Queue to build your flow.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                  )
                }
              } else {
                LazyColumn(
                  modifier = Modifier.fillMaxSize(),
                  verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  itemsIndexed(upNext.take(30), key = { idx, s -> "${s.id}_$idx" }) { _, song ->
                    val isCurrent = song.id == currentSong?.id
                    DesktopInspectorSongRow(
                      song = song,
                      isCurrent = isCurrent,
                      cardBg = cardBg,
                      borderColor = borderColor,
                      accent = accent,
                      onClick = { onSelectSong(song, queue.ifEmpty { upNext }) }
                    )
                  }
                }
              }
            }
          }

          DesktopInspectorTab.LYRICS -> {
            val synced = lyricsResult?.synced.orEmpty()
            val plain = lyricsResult?.plain
              ?.takeIf { !it.startsWith("No lyrics found", ignoreCase = true) && !it.startsWith("រកមិនឃើញទំនុកច្រៀង") }
              .orEmpty()
            if (synced.isNotEmpty()) {
              val adjustedPos = livePositionMs + lyricOffsetMs
              val activeIdx = remember(synced, adjustedPos) {
                synced.indexOfLast { it.timestampMs <= adjustedPos }.coerceAtLeast(0)
              }
              val listState = rememberLazyListState()
              LaunchedEffect(activeIdx) {
                if (activeIdx >= 0) {
                  runCatching { listState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0)) }
                }
              }
              LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                itemsIndexed(synced) { idx, line ->
                  val isActive = idx == activeIdx
                  Text(
                    text = line.text,
                    style = if (isActive) {
                      MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.ExtraBold)
                    } else {
                      MaterialTheme.typography.bodySmall
                    },
                    color = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                      .fillMaxWidth()
                      .defaultMinSize(minHeight = 40.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(if (isActive) accent.copy(alpha = 0.10f) else Color.Transparent)
                      .clickable { onSeekTo((line.timestampMs - lyricOffsetMs).coerceAtLeast(0L)) }
                      .padding(horizontal = 8.dp, vertical = 8.dp)
                  )
                }
              }
            } else if (plain.isNotBlank()) {
              LazyColumn(modifier = Modifier.fillMaxSize()) {
                item {
                  Text(
                    text = plain,
                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 20.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                  )
                }
              }
            } else {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                  text = when {
                    currentSong == null -> "Play a song to view synced lyrics"
                    lyricsResult == null -> stringResource(id = R.string.finding_lyrics)
                    else -> stringResource(id = R.string.no_lyrics_found)
                  },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }
            }
          }

          DesktopInspectorTab.FOR_YOU -> {
            if (recommendedSongs.isEmpty()) {
              Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                  text = "Listening recommendations will appear here.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center
                )
              }
            } else {
              LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                itemsIndexed(recommendedSongs.take(15), key = { idx, s -> "rec_${s.id}_$idx" }) { _, song ->
                  DesktopInspectorSongRow(
                    song = song,
                    isCurrent = song.id == currentSong?.id,
                    cardBg = cardBg,
                    borderColor = borderColor,
                    accent = accent,
                    onClick = { onSelectSong(song, recommendedSongs) }
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun DesktopInspectorSongRow(
  song: Song,
  isCurrent: Boolean,
  cardBg: Color,
  borderColor: Color,
  accent: Color,
  onClick: () -> Unit
) {
  Surface(
    onClick = onClick,
    shape = RoundedCornerShape(12.dp),
    color = if (isCurrent) accent.copy(alpha = 0.14f) else cardBg,
    border = BorderStroke(1.dp, if (isCurrent) accent.copy(alpha = 0.34f) else borderColor),
    modifier = Modifier.fillMaxWidth()
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      SongArtwork(
        song = song,
        cornerRadius = 8.dp,
        iconSize = 16.dp,
        modifier = Modifier.size(36.dp)
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = song.title,
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
          color = if (isCurrent) accent else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = song.artist,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
      Icon(
        imageVector = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
        contentDescription = null,
        tint = if (isCurrent) accent else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(16.dp)
      )
    }
  }
}

private fun formatDesktopTimestamp(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format(java.util.Locale.US, "%d:%02d", mins, secs)
}

@Composable
private fun DesktopSongArtwork(
  song: Song?,
  cornerRadius: androidx.compose.ui.unit.Dp,
  modifier: Modifier = Modifier
) {
  if (song != null) {
    SongArtwork(
      song = song,
      cornerRadius = cornerRadius,
      iconSize = 18.dp,
      modifier = modifier
    )
  } else {
    Box(
      modifier = modifier
        .clip(RoundedCornerShape(cornerRadius))
        .background(
          androidx.compose.ui.graphics.Brush.linearGradient(
            listOf(
              MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
              MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
            )
          )
        ),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = Icons.Rounded.MusicNote,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}
