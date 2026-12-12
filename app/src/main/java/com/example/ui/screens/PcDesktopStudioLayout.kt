package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.LyricsResult
import com.example.model.Song
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * ============================================================================
 * AURIX PC / DESKTOP STUDIO MODE (v2.6.1)
 * ============================================================================
 * Transforms AURIX into a 3-Pane Widescreen PC Desktop Music Studio
 * (for Windows WSA / Google Play Games on PC / BlueStacks / LDPlayer / ChromeOS /
 * Samsung DeX / Tablets, or manual 1-tap PC Studio Mode preview on any device):
 * 1. Top Desktop Studio Window Bar with traffic lights, keyboard shortcut guide,
 *    inspector toggles, and 1-tap "Exit PC Mode" switch.
 * 2. Left Collapsible Liquid-Glass Navigation Rail (4 primary tabs + 4 Audio Vibe modes).
 * 3. Center Main Stage (full multi-column Home, Search, Library, Album, Settings).
 * 4. Right Collapsible Spinning-Vinyl & Live Synced Karaoke Lyrics Inspector
 *    (tap any lyric line to seek directly to that timestamp).
 * 5. Bottom Full-Width Widescreen PC Transport Dock with interactive seek slider,
 *    live mm:ss / mm:ss timestamps, shuffle/repeat, and quick studio actions.
 * 6. Hardware Keyboard Shortcuts (`Space` Play/Pause, `←/→` Seek ±5s, `N/P` Next/Prev,
 *    `L` Lyrics Inspector, `F` Full Player, `1–4` Tab Jump).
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
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onFavoriteClick: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onOpenFullNowPlaying: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenStandby: () -> Unit,
  onExitPcMode: () -> Unit,
  onCenterStagePaddingChanged: (PaddingValues) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val configuration = LocalConfiguration.current
  val isKhmer = configuration.locales[0]?.language == "km"
  val isWideViewport = configuration.screenWidthDp >= 680

  val visuals = rememberDynamicNavGlassVisuals(
    ambientColors = ambientColors,
    darkThemeOverride = darkTheme,
    glassThemeId = glassThemeId,
    glassBlurPx = glassBlurPx,
    reducedMotion = reducedMotion
  )

  var sidebarExpanded by remember(isWideViewport) { mutableStateOf(isWideViewport) }
  var showRightLyricsInspector by remember(isWideViewport) { mutableStateOf(isWideViewport) }
  var showShortcutsBanner by remember { mutableStateOf(false) }
  var selectedVibeMode by remember(isPlaying) {
    mutableStateOf(
      if (isPlaying) MusicDockFeatureMode.PLAYING_VIBE else MusicDockFeatureMode.CHILL_PAUSE
    )
  }

  val livePositionMs by positionFlow.collectAsStateWithLifecycle()
  val effectiveDurationMs = remember(durationMs, currentSong?.durationSeconds) {
    when {
      durationMs > 0L -> durationMs
      (currentSong?.durationSeconds ?: 0L) > 0L -> (currentSong?.durationSeconds ?: 0L) * 1000L
      else -> 1L
    }
  }
  val progressFraction = remember(livePositionMs, effectiveDurationMs, currentSong) {
    if (currentSong == null || effectiveDurationMs <= 1L) 0f
    else (livePositionMs.toFloat() / effectiveDurationMs.toFloat()).coerceIn(0f, 1f)
  }

  var isDraggingSeek by remember { mutableStateOf(false) }
  var dragSeekFraction by remember { mutableFloatStateOf(0f) }
  val displayedFraction = if (isDraggingSeek) dragSeekFraction else progressFraction

  // Continuous vinyl rotation in the Right Inspector & Bottom Transport Bar
  val infiniteTransition = rememberInfiniteTransition(label = "pc_studio_vinyl_spin")
  val vinylRotation by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 7200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "pc_studio_vinyl_angle"
  )

  val sidebarWidth by animateDpAsState(
    targetValue = if (sidebarExpanded) 172.dp else 58.dp,
    animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 420f),
    label = "pc_sidebar_width"
  )
  val inspectorWidth = if (isWideViewport) 236.dp else 188.dp
  val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

  LaunchedEffect(sidebarWidth, showRightLyricsInspector, showShortcutsBanner, inspectorWidth, statusTop, navBottom) {
    val startPad = 8.dp + sidebarWidth + 8.dp
    val endPad = if (showRightLyricsInspector) (8.dp + inspectorWidth + 8.dp) else 8.dp
    val topPad = statusTop + 6.dp + 44.dp + 8.dp + (if (showShortcutsBanner) 38.dp else 0.dp)
    val bottomPad = navBottom + 6.dp + 76.dp + 8.dp
    onCenterStagePaddingChanged(
      PaddingValues(
        start = startPad,
        top = topPad,
        end = endPad,
        bottom = bottomPad
      )
    )
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .onPreviewKeyEvent { event ->
        if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
        when (event.key) {
          Key.DirectionLeft -> {
            if (currentSong != null) {
              onSeekTo((livePositionMs - 5_000L).coerceAtLeast(0L))
              true
            } else false
          }
          Key.DirectionRight -> {
            if (currentSong != null) {
              onSeekTo((livePositionMs + 5_000L).coerceAtMost(effectiveDurationMs))
              true
            } else false
          }
          Key.F -> {
            if (currentSong != null) {
              onOpenFullNowPlaying()
              true
            } else false
          }
          Key.L -> {
            showRightLyricsInspector = !showRightLyricsInspector
            true
          }
          Key.One -> {
            if (tabs.isNotEmpty()) onSelectTab(0)
            true
          }
          Key.Two -> {
            if (tabs.size > 1) onSelectTab(1)
            true
          }
          Key.Three -> {
            if (tabs.size > 2) onSelectTab(2)
            true
          }
          Key.Four -> {
            if (tabs.size > 3) onSelectTab(3)
            true
          }
          else -> false
        }
      }
      .testTag("pc_desktop_studio_shell"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // ========================================================================
    // 1. TOP PC DESKTOP STUDIO WINDOW BAR
    // ========================================================================
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = RoundedCornerShape(18.dp),
      cornerRadius = 18.dp,
      accentGlowAlpha = 0.16f,
      modifier = Modifier
        .fillMaxWidth()
        .height(44.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        // Left: Desktop Window Traffic Lights + Sidebar Rail Toggle + AURIX PC Title
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          // Desktop traffic dots (Red = Exit PC Mode, Amber = Collapse Sidebar, Green = Expand Full Player)
          Row(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Box(
              modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFFEF4444))
                .clickable { onExitPcMode() }
            )
            Box(
              modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFFF59E0B))
                .clickable { sidebarExpanded = !sidebarExpanded }
            )
            Box(
              modifier = Modifier
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFF22C55E))
                .clickable {
                  if (currentSong != null) onOpenFullNowPlaying()
                }
            )
          }

          IconButton(
            onClick = { sidebarExpanded = !sidebarExpanded },
            modifier = Modifier.size(30.dp)
          ) {
            Icon(
              imageVector = if (sidebarExpanded) Icons.Rounded.MenuOpen else Icons.Rounded.Menu,
              contentDescription = "Toggle PC Sidebar",
              tint = visuals.primaryTextColor,
              modifier = Modifier.size(17.dp)
            )
          }

          Text(
            text = if (isKhmer) "AURIX PC STUDIO · ម៉ូដកុំព្យូទ័រ" else "AURIX PC STUDIO · DESKTOP",
            style = MaterialTheme.typography.labelMedium.copy(
              fontWeight = FontWeight.ExtraBold,
              fontSize = 11.5.sp,
              letterSpacing = 0.4.sp
            ),
            color = visuals.primaryTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        // Right: Keyboard Shortcuts Pill + Lyrics Inspector Toggle + Phone Mode Exit Button
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          // Keyboard shortcuts helper pill
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(visuals.surfaceBase.copy(alpha = 0.42f))
              .clickable { showShortcutsBanner = !showShortcutsBanner }
              .padding(horizontal = 8.dp, vertical = 4.dp)
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Keyboard,
                contentDescription = "PC Shortcuts",
                tint = visuals.activeContentColor,
                modifier = Modifier.size(14.dp)
              )
              if (isWideViewport) {
                Text(
                  text = "←/→ Seek · 1-4 Tabs · L Lyrics",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.SemiBold
                  ),
                  color = visuals.secondaryTextColor
                )
              }
            }
          }

          // Toggle Right Live Lyrics & Vinyl Inspector
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(
                if (showRightLyricsInspector) {
                  visuals.activeContentColor.copy(alpha = 0.22f)
                } else {
                  visuals.surfaceBase.copy(alpha = 0.36f)
                }
              )
              .border(
                width = 0.8.dp,
                color = if (showRightLyricsInspector) {
                  visuals.activeContentColor.copy(alpha = 0.55f)
                } else {
                  Color.Transparent
                },
                shape = CircleShape
              )
              .clickable { showRightLyricsInspector = !showRightLyricsInspector }
              .padding(horizontal = 9.dp, vertical = 4.dp)
              .testTag("pc_studio_toggle_lyrics_inspector")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = "Toggle Lyrics Inspector",
                tint = if (showRightLyricsInspector) visuals.activeContentColor else visuals.primaryTextColor,
                modifier = Modifier.size(14.dp)
              )
              Text(
                text = if (isKhmer) "ប៉ារ៉ូល" else "Inspector",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold
                ),
                color = if (showRightLyricsInspector) visuals.activeContentColor else visuals.primaryTextColor
              )
            }
          }

          // 1-Tap Switch back to Mobile Dock View
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(visuals.gradStart.copy(alpha = 0.24f))
              .border(0.8.dp, visuals.rimBrush, CircleShape)
              .clickable { onExitPcMode() }
              .padding(horizontal = 10.dp, vertical = 4.dp)
              .testTag("pc_studio_exit_button")
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Smartphone,
                contentDescription = "Switch to Mobile Mode",
                tint = visuals.primaryTextColor,
                modifier = Modifier.size(13.dp)
              )
              Text(
                text = if (isKhmer) "ម៉ូដទូរស័ព្ទ" else "Phone View",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 10.sp,
                  fontWeight = FontWeight.Bold
                ),
                color = visuals.primaryTextColor
              )
            }
          }
        }
      }
    }

    // Optional Keyboard Shortcuts Cheat-Sheet Bar
    AnimatedVisibility(visible = showShortcutsBanner) {
      DynamicLiquidGlassContainer(
        visuals = visuals,
        shape = RoundedCornerShape(14.dp),
        cornerRadius = 14.dp,
        accentGlowAlpha = 0.12f,
        modifier = Modifier.fillMaxWidth()
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (isKhmer) {
              "ផ្លូវកាត់ក្ដារចុច PC: [1-4] ប្តូរផ្ទាំង · [←/→] រំកិលបទ ±5វិនាទី · [L] បើកផ្ទាំងប៉ារ៉ូល · [F] បើកអេក្រង់ពេញ"
            } else {
              "PC Keyboard Shortcuts: [1–4] Switch Tabs · [←/→] Seek ±5s · [L] Lyrics Inspector · [F] Full Player"
            },
            style = MaterialTheme.typography.labelSmall.copy(
              fontSize = 10.5.sp,
              fontWeight = FontWeight.SemiBold
            ),
            color = visuals.primaryTextColor,
            modifier = Modifier.weight(1f)
          )
          IconButton(
            onClick = { showShortcutsBanner = false },
            modifier = Modifier.size(22.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = "Close",
              tint = visuals.secondaryTextColor,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }
    }

    // ========================================================================
    // 2. MIDDLE 3-PANE DESKTOP WORKSPACE:
    //    [Left Liquid-Glass Sidebar Rail] + [Center Main Content Stage] + [Right Lyrics & Vinyl Inspector]
    // ========================================================================
    Row(
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      // PANE A: Left Collapsible Liquid-Glass Sidebar Navigation Rail
      DynamicLiquidGlassContainer(
        visuals = visuals,
        shape = RoundedCornerShape(22.dp),
        cornerRadius = 22.dp,
        accentGlowAlpha = 0.18f,
        modifier = Modifier
          .width(sidebarWidth)
          .fillMaxHeight()
      ) {
        Column(
          modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 7.dp, vertical = 10.dp),
          verticalArrangement = Arrangement.SpaceBetween
        ) {
          // Primary 4 Navigation Destinations
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (sidebarExpanded) {
              Text(
                text = if (isKhmer) "ម៉ឺនុយគោល" else "LIBRARY & NAV",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 9.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.8.sp
                ),
                color = visuals.secondaryTextColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }

            tabs.forEachIndexed { idx, tab ->
              val isSelected = idx == selectedIndex
              val pillBg by animateColorAsState(
                targetValue = if (isSelected) visuals.lensChipFill else Color.Transparent,
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "pc_nav_tab_bg_$idx"
              )
              val itemTint by animateColorAsState(
                targetValue = if (isSelected) visuals.activeContentColor else visuals.inactiveContentColor,
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "pc_nav_tab_tint_$idx"
              )

              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(42.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(pillBg)
                  .then(
                    if (isSelected) {
                      Modifier.border(
                        width = 0.9.dp,
                        brush = visuals.rimBrush,
                        shape = RoundedCornerShape(14.dp)
                      )
                    } else Modifier
                  )
                  .clickable { onSelectTab(idx) }
                  .padding(horizontal = if (sidebarExpanded) 10.dp else 0.dp)
                  .testTag("nav_tab_${tab.label.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (sidebarExpanded) Arrangement.spacedBy(10.dp) else Arrangement.Center
              ) {
                Icon(
                  imageVector = tab.icon,
                  contentDescription = tab.label,
                  tint = itemTint,
                  modifier = Modifier.size(20.dp)
                )
                if (sidebarExpanded) {
                  Text(
                    text = tab.displayLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      fontSize = 13.sp
                    ),
                    color = if (isSelected) visuals.primaryTextColor else itemTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  Text(
                    text = "${idx + 1}",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 9.sp,
                      fontWeight = FontWeight.Bold
                    ),
                    color = visuals.secondaryTextColor.copy(alpha = 0.65f)
                  )
                }
              }
            }
          }

          // Bottom Studio Vibe Presets in Sidebar
          Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            HorizontalDivider(
              thickness = 0.5.dp,
              color = visuals.primaryTextColor.copy(alpha = 0.10f)
            )
            if (sidebarExpanded) {
              Text(
                text = if (isKhmer) "ម៉ូដសំឡេង STUDIO" else "STUDIO VIBE",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 9.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.8.sp
                ),
                color = visuals.secondaryTextColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }

            MusicDockFeatureMode.entries.forEach { mode ->
              val isModeActive = selectedVibeMode == mode
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(34.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(
                    if (isModeActive) mode.badgeColor.copy(alpha = 0.18f) else Color.Transparent
                  )
                  .clickable {
                    selectedVibeMode = mode
                    when (mode) {
                      MusicDockFeatureMode.PLAYING_VIBE -> if (!isPlaying) onPlayPause()
                      MusicDockFeatureMode.CHILL_PAUSE -> if (isPlaying) onPlayPause()
                      MusicDockFeatureMode.BASS_DND -> onOpenEqualizer()
                      MusicDockFeatureMode.LYRICS_STANDBY -> showRightLyricsInspector = true
                    }
                  }
                  .padding(horizontal = if (sidebarExpanded) 8.dp else 0.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (sidebarExpanded) Arrangement.spacedBy(8.dp) else Arrangement.Center
              ) {
                Box(
                  modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(mode.badgeColor),
                  contentAlignment = Alignment.Center
                ) {
                  Icon(
                    imageVector = mode.badgeIcon,
                    contentDescription = null,
                    tint = if (mode == MusicDockFeatureMode.CHILL_PAUSE) Color(0xFF0F172A) else Color.White,
                    modifier = Modifier.size(12.dp)
                  )
                }
                if (sidebarExpanded) {
                  Text(
                    text = if (isKhmer) mode.titleKm else mode.titleEn,
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = if (isModeActive) FontWeight.Bold else FontWeight.Medium,
                      fontSize = 11.sp
                    ),
                    color = visuals.primaryTextColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }
      }

      // PANE B: Pass-Through Center Main Stage Frame (Home / Search / Library / Album / Settings)
      Spacer(
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
      )

      // PANE C: Right Collapsible Spinning-Vinyl & Synced Karaoke Lyrics Studio Inspector
      AnimatedVisibility(
        visible = showRightLyricsInspector,
        enter = if (reducedMotion) fadeIn(snap()) else expandHorizontally(spring(dampingRatio = 0.84f, stiffness = 400f)) + fadeIn(tween(180)),
        exit = if (reducedMotion) fadeOut(snap()) else shrinkHorizontally(spring(dampingRatio = 0.88f, stiffness = 440f)) + fadeOut(tween(140))
      ) {
        DynamicLiquidGlassContainer(
          visuals = visuals,
          shape = RoundedCornerShape(22.dp),
          cornerRadius = 22.dp,
          accentGlowAlpha = 0.22f,
          modifier = Modifier
            .width(inspectorWidth)
            .fillMaxHeight()
        ) {
          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            // Inspector Header
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Text(
                text = if (isKhmer) "ឌីស & ប៉ារ៉ូលផ្ទាល់" else "VINYL & LIVE LYRICS",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 9.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.7.sp
                ),
                color = visuals.activeContentColor
              )
              IconButton(
                onClick = { showRightLyricsInspector = false },
                modifier = Modifier.size(22.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.Close,
                  contentDescription = "Hide Inspector",
                  tint = visuals.secondaryTextColor,
                  modifier = Modifier.size(14.dp)
                )
              }
            }

            // Spinning Vinyl Disc with 360° Progress Ring
            Box(
              modifier = Modifier
                .size(if (isWideViewport) 112.dp else 88.dp)
                .drawBehind {
                  val strokePx = 3.dp.toPx()
                  drawArc(
                    color = visuals.activeContentColor.copy(alpha = 0.20f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                  )
                  drawArc(
                    color = visuals.activeContentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * displayedFraction,
                    useCenter = false,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                  )
                }
                .padding(5.dp)
                .graphicsLayer {
                  rotationZ = if (isPlaying && !reducedMotion) vinylRotation else 0f
                }
                .clip(CircleShape)
                .background(
                  Brush.sweepGradient(
                    colors = listOf(
                      visuals.gradStart,
                      Color(0xFF0F172A),
                      visuals.gradEnd,
                      Color(0xFF0F172A),
                      visuals.gradStart
                    )
                  )
                )
                .clickable(enabled = currentSong != null) { onOpenFullNowPlaying() },
              contentAlignment = Alignment.Center
            ) {
              if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
                SongArtwork(
                  song = currentSong,
                  modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape),
                  cornerRadius = 56.dp
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Album,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(34.dp)
                )
              }
              // Vinyl center spindle hole
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(visuals.surfaceBase)
                  .border(1.5.dp, visuals.activeContentColor, CircleShape)
              )
            }

            // Active Track Title & Artist
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Text(
                text = currentSong?.title?.takeIf { it.isNotBlank() }
                  ?: if (isKhmer) "មិនទាន់ជ្រើសរើសបទចម្រៀង" else "No Track Playing",
                style = MaterialTheme.typography.bodyMedium.copy(
                  fontWeight = FontWeight.ExtraBold,
                  fontSize = 13.sp
                ),
                color = visuals.primaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
              )
              Text(
                text = currentSong?.artist?.takeIf { it.isNotBlank() }
                  ?: if (isKhmer) "ជ្រើសរើសបទចម្រៀងដើម្បីចាក់" else "Select any song to start",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = visuals.secondaryTextColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center
              )
            }

            HorizontalDivider(
              thickness = 0.5.dp,
              color = visuals.primaryTextColor.copy(alpha = 0.10f)
            )

            // Live Synced Karaoke Lyrics List (Click any line to seek!)
            val syncedLines = lyricsResult?.synced.orEmpty()
            val plainLyrics = lyricsResult?.plain.orEmpty()
            val adjustedPosMs = livePositionMs + lyricOffsetMs
            val activeLyricIndex = remember(syncedLines, adjustedPosMs) {
              if (syncedLines.isEmpty()) -1
              else syncedLines.indexOfLast { it.timestampMs <= adjustedPosMs }.coerceAtLeast(0)
            }
            val lyricsListState = rememberLazyListState()

            LaunchedEffect(activeLyricIndex) {
              if (activeLyricIndex >= 0 && syncedLines.isNotEmpty()) {
                runCatching {
                  lyricsListState.animateScrollToItem(
                    index = (activeLyricIndex - 1).coerceAtLeast(0)
                  )
                }
              }
            }

            Box(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
              contentAlignment = Alignment.Center
            ) {
              when {
                syncedLines.isNotEmpty() -> {
                  LazyColumn(
                    state = lyricsListState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(vertical = 8.dp)
                  ) {
                    itemsIndexed(syncedLines) { idx, line ->
                      val isCurrentLine = idx == activeLyricIndex
                      Text(
                        text = line.text.ifBlank { "♪" },
                        style = MaterialTheme.typography.bodySmall.copy(
                          fontWeight = if (isCurrentLine) FontWeight.ExtraBold else FontWeight.Medium,
                          fontSize = if (isCurrentLine) 13.5.sp else 11.5.sp,
                          lineHeight = 17.sp
                        ),
                        color = if (isCurrentLine) {
                          visuals.activeContentColor
                        } else {
                          visuals.secondaryTextColor.copy(alpha = 0.62f)
                        },
                        modifier = Modifier
                          .fillMaxWidth()
                          .clip(RoundedCornerShape(10.dp))
                          .background(
                            if (isCurrentLine) visuals.activeContentColor.copy(alpha = 0.12f)
                            else Color.Transparent
                          )
                          .clickable { onSeekTo(line.timestampMs) }
                          .padding(horizontal = 8.dp, vertical = 5.dp)
                      )
                    }
                  }
                }
                plainLyrics.isNotBlank() -> {
                  LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 6.dp)
                  ) {
                    item {
                      Text(
                        text = plainLyrics,
                        style = MaterialTheme.typography.bodySmall.copy(
                          fontSize = 12.sp,
                          lineHeight = 18.sp
                        ),
                        color = visuals.primaryTextColor.copy(alpha = 0.86f)
                      )
                    }
                  }
                }
                else -> {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Lyrics,
                      contentDescription = null,
                      tint = visuals.secondaryTextColor.copy(alpha = 0.45f),
                      modifier = Modifier.size(26.dp)
                    )
                    Text(
                      text = if (isKhmer) "ប៉ារ៉ូលនឹងបង្ហាញនៅទីនេះពេលចាក់បទចម្រៀង" else "Synced lyrics appear here automatically",
                      style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                      color = visuals.secondaryTextColor.copy(alpha = 0.72f),
                      textAlign = TextAlign.Center
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // ========================================================================
    // 3. BOTTOM FULL-WIDTH WIDESCREEN PC STUDIO TRANSPORT DOCK
    // ========================================================================
    DynamicLiquidGlassContainer(
      visuals = visuals,
      shape = RoundedCornerShape(24.dp),
      cornerRadius = 24.dp,
      accentGlowAlpha = 0.24f,
      modifier = Modifier
        .fillMaxWidth()
        .height(74.dp)
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        // Left: Track Artwork + Title/Artist + Favorite Button
        Row(
          modifier = Modifier
            .weight(0.95f)
            .clickable(enabled = currentSong != null) { onOpenFullNowPlaying() },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(visuals.gradStart.copy(alpha = 0.28f)),
            contentAlignment = Alignment.Center
          ) {
            if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
              SongArtwork(
                song = currentSong,
                modifier = Modifier.fillMaxSize(),
                cornerRadius = 14.dp
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = visuals.activeContentColor,
                modifier = Modifier.size(22.dp)
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = currentSong?.title?.takeIf { it.isNotBlank() } ?: "AURIX PC Studio",
              style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
              ),
              color = visuals.primaryTextColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = currentSong?.artist?.takeIf { it.isNotBlank() }
                ?: if (isKhmer) "Hi-Res Audio Engine" else "Hi-Res Desktop Audio",
              style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
              color = visuals.secondaryTextColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          if (currentSong != null) {
            IconButton(
              onClick = onFavoriteClick,
              modifier = Modifier.size(32.dp)
            ) {
              Icon(
                imageVector = if (currentSong.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = "Favorite",
                tint = if (currentSong.isFavorite) Color(0xFFEF4444) else visuals.secondaryTextColor,
                modifier = Modifier.size(18.dp)
              )
            }
          }
        }

        // Center: Transport Buttons + Interactive Widescreen Seek Bar & Timestamps
        Column(
          modifier = Modifier.weight(1.55f),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            IconButton(
              onClick = onToggleShuffle,
              modifier = Modifier.size(28.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffleEnabled) visuals.activeContentColor else visuals.secondaryTextColor,
                modifier = Modifier.size(16.dp)
              )
            }

            IconButton(
              onClick = onPrevious,
              modifier = Modifier.size(32.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                tint = visuals.primaryTextColor,
                modifier = Modifier.size(21.dp)
              )
            }

            // Emerald / Amber Play-Pause Pill
            Box(
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                  if (isPlaying) MusicDockFeatureMode.PLAYING_VIBE.badgeColor
                  else visuals.activeContentColor
                )
                .clickable { onPlayPause() }
                .testTag("pc_studio_play_pause_button"),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(20.dp)
              )
            }

            IconButton(
              onClick = onNext,
              modifier = Modifier.size(32.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                tint = visuals.primaryTextColor,
                modifier = Modifier.size(21.dp)
              )
            }

            IconButton(
              onClick = onToggleRepeat,
              modifier = Modifier.size(28.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatEnabled) visuals.activeContentColor else visuals.secondaryTextColor,
                modifier = Modifier.size(16.dp)
              )
            }
          }

          // Interactive Seek Bar + Live mm:ss / mm:ss
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = formatPcDurationMs((displayedFraction * effectiveDurationMs).toLong()),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold
              ),
              color = visuals.secondaryTextColor
            )
            Slider(
              value = displayedFraction,
              onValueChange = { frac ->
                isDraggingSeek = true
                dragSeekFraction = frac.coerceIn(0f, 1f)
              },
              onValueChangeFinished = {
                val targetMs = (dragSeekFraction * effectiveDurationMs).toLong()
                isDraggingSeek = false
                onSeekTo(targetMs)
              },
              enabled = currentSong != null && effectiveDurationMs > 1L,
              modifier = Modifier
                .weight(1f)
                .height(18.dp),
              colors = SliderDefaults.colors(
                thumbColor = visuals.activeContentColor,
                activeTrackColor = visuals.activeContentColor,
                inactiveTrackColor = visuals.primaryTextColor.copy(alpha = 0.16f)
              )
            )
            Text(
              text = formatPcDurationMs(if (currentSong != null) effectiveDurationMs else 0L),
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold
              ),
              color = visuals.secondaryTextColor
            )
          }
        }

        // Right: Quick Studio Utilities (Equalizer, Standby Clock, Full Player)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          IconButton(
            onClick = onOpenEqualizer,
            modifier = Modifier.size(34.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = "Equalizer",
              tint = visuals.primaryTextColor,
              modifier = Modifier.size(18.dp)
            )
          }
          IconButton(
            onClick = onOpenStandby,
            modifier = Modifier.size(34.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.AccessTime,
              contentDescription = "Standby Clock",
              tint = visuals.primaryTextColor,
              modifier = Modifier.size(18.dp)
            )
          }
          IconButton(
            onClick = { if (currentSong != null) onOpenFullNowPlaying() },
            modifier = Modifier.size(34.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.OpenInFull,
              contentDescription = "Full Player",
              tint = visuals.activeContentColor,
              modifier = Modifier.size(17.dp)
            )
          }
        }
      }
    }
  }
}

private fun formatPcDurationMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", mins, secs)
}
