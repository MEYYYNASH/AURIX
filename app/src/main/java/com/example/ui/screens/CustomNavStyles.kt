package com.example.ui.screens

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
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
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.Song

/**
 * Music playback / vibe modes for the video-inspired Morphing Mini-Player Navigation Dock.
 * Mirrors the 4-row floating status card in the reference video (Online / Idle / Do Not Disturb / Invisible),
 * adapted specifically for an audiophile Music App!
 */
enum class MusicDockFeatureMode(
  val id: String,
  val titleEn: String,
  val titleKm: String,
  val badgeColor: Color,
  val badgeIcon: ImageVector
) {
  PLAYING_VIBE(
    id = "playing",
    titleEn = "Hi-Res Live Flow",
    titleKm = "កំពុងចាក់កម្រិតច្បាស់ (Live Flow)",
    badgeColor = Color(0xFF22C55E), // Emerald green dot like "Online" in video
    badgeIcon = Icons.Rounded.GraphicEq
  ),
  CHILL_PAUSE(
    id = "chill",
    titleEn = "Chill & Lo-Fi Mode",
    titleKm = "សម្រាកស្ងប់ស្ងាត់ (Chill / Pause)",
    badgeColor = Color(0xFFF59E0B), // Warm amber pause badge like "Idle" (||) in video
    badgeIcon = Icons.Rounded.Pause
  ),
  BASS_DND(
    id = "bass_focus",
    titleEn = "Pure Bass Focus",
    titleKm = "បាសធ្ងន់ និងផ្តោតអារម្មណ៍",
    badgeColor = Color(0xFFEF4444), // Crimson badge like "Do Not Disturb" (-) in video
    badgeIcon = Icons.Rounded.Speaker
  ),
  LYRICS_STANDBY(
    id = "lyrics_standby",
    titleEn = "Floating Lyrics & Standby",
    titleKm = "ប៉ារ៉ូលអណ្តែត & អេក្រង់នាឡិកា",
    badgeColor = Color(0xFF94A3B8), // Silver glass badge like "Invisible" in video
    badgeIcon = Icons.Rounded.Lyrics
  )
}

/**
 * Unified entry point for all 7 AURIX Navigation Bar styles:
 * 1. `CLASSIC` -> `LiquidGlassTabBar` (4-tab Liquid Glass with reactive lens & 120Hz spring physics)
 * 2. `MORPH_PLAYER` -> Video-inspired Morphing Mini-Player Navigation Dock (4-tab bar with vinyl badge that morphs into
 *    a floating 4-feature music mode card + detached circular tabs + inline Mini-Player pill!)
 * 3. `EXPANDING_PILL` -> Photo 1/5 & 8: Color Expanding Pill Navigation (active tab expands horizontally with icon + label & per-tab accent tint)
 * 4. `SPLIT_CAPSULE` -> Photo 3 & 6: High-Contrast Split Capsule + Detached Action Orb
 * 5. `CENTER_STUDIO` -> Photo 2: 5-Slot Soft Studio Dock with elevated dark-glass Center Player button
 * 6. `BUBBLE_DOCK` -> Photo 6: Connected Modular Squircle Bubbles with warm gold highlight bubble
 * 7. `BLUR` -> Photo 7: `LiquidBlurSplitTabBar` (Frosted 3-tab capsule + detached circular Search orb)
 */
@Composable
fun AurixCustomNavigationDock(
  navStyleId: String,
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  modifier: Modifier = Modifier,
  currentSong: Song? = null,
  isPlaying: Boolean = false,
  hasLyrics: Boolean = false,
  reducedMotion: Boolean = false,
  ambientColors: Pair<Color, Color>? = null,
  darkThemeOverride: Boolean? = null,
  glassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  glassBlurPx: Float = 22f,
  commitOnDrag: Boolean = false,
  onPlayPauseClick: () -> Unit = {},
  onNextTrackClick: () -> Unit = {},
  onFavoriteClick: () -> Unit = {},
  onOpenNowPlaying: () -> Unit = {},
  onOpenEqualizerOrStandby: () -> Unit = {}
) {
  when (AurixNavStyle.fromId(navStyleId)) {
    AurixNavStyle.CLASSIC -> {
      LiquidGlassTabBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride,
        glassThemeId = glassThemeId,
        glassBlurPx = glassBlurPx,
        commitOnDrag = commitOnDrag
      )
    }
    AurixNavStyle.BLUR -> {
      LiquidBlurSplitTabBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        modifier = modifier,
        reducedMotion = reducedMotion,
        ambientColors = ambientColors,
        darkThemeOverride = darkThemeOverride
      )
    }
    AurixNavStyle.MORPH_PLAYER -> {
      MorphingMiniPlayerNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        hasLyrics = hasLyrics,
        reducedMotion = reducedMotion,
        darkThemeOverride = darkThemeOverride,
        onPlayPauseClick = onPlayPauseClick,
        onNextTrackClick = onNextTrackClick,
        onFavoriteClick = onFavoriteClick,
        onOpenNowPlaying = onOpenNowPlaying,
        onOpenEqualizerOrStandby = onOpenEqualizerOrStandby,
        modifier = modifier
      )
    }
    AurixNavStyle.EXPANDING_PILL -> {
      ColorExpandingPillNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        reducedMotion = reducedMotion,
        darkThemeOverride = darkThemeOverride,
        modifier = modifier
      )
    }
    AurixNavStyle.SPLIT_CAPSULE -> {
      MonoSplitCapsuleNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        darkThemeOverride = darkThemeOverride,
        onQuickPlayerClick = {
          if (currentSong != null) onOpenNowPlaying() else onSelect((tabs.size - 1).coerceAtLeast(0))
        },
        modifier = modifier
      )
    }
    AurixNavStyle.CENTER_STUDIO -> {
      CenterStudioNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        darkThemeOverride = darkThemeOverride,
        onCenterClick = {
          if (currentSong != null) {
            onOpenNowPlaying()
          } else {
            onPlayPauseClick()
          }
        },
        modifier = modifier
      )
    }
    AurixNavStyle.BUBBLE_DOCK -> {
      ModularBubbleNavBar(
        tabs = tabs,
        selectedIndex = selectedIndex,
        onSelect = onSelect,
        currentSong = currentSong,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        darkThemeOverride = darkThemeOverride,
        onAccentBubbleClick = {
          if (currentSong != null) onPlayPauseClick() else onOpenNowPlaying()
        },
        modifier = modifier
      )
    }
  }
}

/**
 * ============================================================================
 * STYLE 1 (VIDEO REPLICA FOR MUSIC APP): MorphingMiniPlayerNavBar
 * ============================================================================
 * Recreates the exact choreography from the uploaded video (`VID_20261204_070741_625_d2ede423.mp4`):
 * - **Collapsed Bar State**:
 *   A clean rounded floating bar with 4 items:
 *   [Home] [Search] [Library] [Mini-Vinyl + Cover Art Avatar with live colored status badge]
 * - **Tap the 4th item (or long-press / tap the player pill)**:
 *   The bottom bar smoothly **splits and morphs** with 120Hz spring physics into:
 *   1. Left circular button (`56.dp` circle): Quick Tab / Notification / Home shortcut
 *   2. Middle circular button (`56.dp` circle): AURIX Vinyl / Next Track / Equalizer button
 *   3. Right wide **Inline Mini-Player Pill**: Circular Album Art + Song Title + Current Vibe/Artist + Live Status Badge on the right
 *   4. Above the bar: A **Floating 4-Option Music Feature Card** slides & scales out with spring physics:
 *      - **Hi-Res Live Flow (Play / Resume)** — Green circle badge
 *      - **Chill & Pause Mode (Pause / Lo-Fi)** — Amber `||` pause badge (matches "Idle" in video!)
 *      - **Pure Bass Focus (Bass Boost / EQ)** — Red badge (matches "Do Not Disturb" in video!)
 *      - **Lyrics & Standby Clock** — Silver badge (matches "Invisible" in video!)
 *   Selecting any row morphs the status badge into the inline Mini-Player pill, executes the music action,
 *   and smoothly collapses back to the 4-tab bar when you tap a navigation tab or the collapsed trigger!
 */
@Composable
fun MorphingMiniPlayerNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  hasLyrics: Boolean,
  reducedMotion: Boolean,
  darkThemeOverride: Boolean?,
  onPlayPauseClick: () -> Unit,
  onNextTrackClick: () -> Unit,
  onFavoriteClick: () -> Unit,
  onOpenNowPlaying: () -> Unit,
  onOpenEqualizerOrStandby: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  val scheme = MaterialTheme.colorScheme
  val darkTheme = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )
  val dynamicPrimary = scheme.primary

  val performTick = remember(view, haptic) {
    {
      runCatching {
        val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
          view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        } else false
        if (!ok) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      }
      Unit
    }
  }

  // Track whether the dock is morphed into the Split Mini-Player + Feature Card state (like the video)
  var isMorphedSplit by remember { mutableStateOf(false) }
  var showFeatureCard by remember { mutableStateOf(false) }
  var selectedFeatureMode by remember(isPlaying) {
    mutableStateOf(
      if (isPlaying) MusicDockFeatureMode.PLAYING_VIBE else MusicDockFeatureMode.CHILL_PAUSE
    )
  }

  val cardBg = if (darkTheme) Color(0xFF182032).copy(alpha = 0.96f) else Color(0xFFF8FAFC).copy(alpha = 0.97f)
  val pillSurface = if (darkTheme) Color(0xFF141B2D).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.14f) else Color(0xFF0F172A).copy(alpha = 0.08f)
  val textPrimary = if (darkTheme) Color.White else Color(0xFF0F172A)
  val textSecondary = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF64748B)

  // Continuous vinyl rotation when playing
  val infiniteTransition = rememberInfiniteTransition(label = "morph_vinyl_spin")
  val vinylRotation by infiniteTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 7200, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "morph_vinyl_angle"
  )

  val songTitle = currentSong?.title?.takeIf { it.isNotBlank() } ?: "AURIX Music"
  val songSubtitle = currentSong?.artist?.takeIf { it.isNotBlank() } ?: selectedFeatureMode.titleEn

  Column(
    modifier = modifier
      .fillMaxWidth(0.94f)
      .widthIn(max = 392.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    // 1. FLOATING FEATURE MODE POPUP CARD (Exact spring pop-up card from the video!)
    AnimatedVisibility(
      visible = isMorphedSplit && showFeatureCard,
      enter = if (reducedMotion) {
        fadeIn(snap())
      } else {
        slideInVertically(
          animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
        ) { fullH -> (fullH * 0.45f).toInt() } +
          scaleIn(
            initialScale = 0.88f,
            transformOrigin = TransformOrigin(0.75f, 1f),
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f)
          ) +
          fadeIn(tween(180))
      },
      exit = if (reducedMotion) {
        fadeOut(snap())
      } else {
        slideOutVertically(
          animationSpec = tween(190, easing = FastOutSlowInEasing)
        ) { fullH -> (fullH * 0.35f).toInt() } +
          scaleOut(
            targetScale = 0.90f,
            transformOrigin = TransformOrigin(0.75f, 1f),
            animationSpec = tween(180, easing = FastOutSlowInEasing)
          ) +
          fadeOut(tween(150))
      }
    ) {
      Surface(
        shape = RoundedCornerShape(28.dp),
        color = cardBg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 14.dp,
        modifier = Modifier
          .fillMaxWidth()
          .testTag("morph_nav_feature_card")
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          MusicDockFeatureMode.entries.forEach { mode ->
            val isModeSelected = selectedFeatureMode == mode
            val rowBg by animateColorAsState(
              targetValue = if (isModeSelected) {
                mode.badgeColor.copy(alpha = if (darkTheme) 0.16f else 0.12f)
              } else {
                Color.Transparent
              },
              animationSpec = if (reducedMotion) snap() else tween(180),
              label = "feature_mode_row_bg_${mode.id}"
            )

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(rowBg)
                .clickable {
                  performTick()
                  selectedFeatureMode = mode
                  showFeatureCard = false
                  when (mode) {
                    MusicDockFeatureMode.PLAYING_VIBE -> {
                      if (!isPlaying) onPlayPauseClick()
                    }
                    MusicDockFeatureMode.CHILL_PAUSE -> {
                      if (isPlaying) onPlayPauseClick()
                    }
                    MusicDockFeatureMode.BASS_DND -> {
                      onFavoriteClick()
                    }
                    MusicDockFeatureMode.LYRICS_STANDBY -> {
                      if (currentSong != null) onOpenNowPlaying() else onOpenEqualizerOrStandby()
                    }
                  }
                }
                .padding(horizontal = 10.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              // Colored circular status icon (Green / Amber Pause / Red / Silver) exactly like the video
              Box(
                modifier = Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(mode.badgeColor),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = mode.badgeIcon,
                  contentDescription = null,
                  tint = if (mode == MusicDockFeatureMode.CHILL_PAUSE) Color(0xFF1E293B) else Color.White,
                  modifier = Modifier.size(18.dp)
                )
              }

              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = mode.titleEn,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (isModeSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                    fontSize = 14.sp
                  ),
                  color = textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = mode.titleKm,
                  style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                  color = textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              if (isModeSelected) {
                Icon(
                  imageVector = Icons.Rounded.CheckCircle,
                  contentDescription = null,
                  tint = mode.badgeColor,
                  modifier = Modifier.size(18.dp)
                )
              }
            }
          }
        }
      }
    }

    // 2. MORPHING BOTTOM BAR:
    // Smoothly transitions between:
    // - Collapsed 4-Tab Bar (with vinyl + status dot on the right)
    // - Split Video Mini-Player Mode: [Circle Tab Orb] [Circle AURIX/Next Orb] [Wide Mini-Player Pill with Status Badge]
    AnimatedContent(
      targetState = isMorphedSplit,
      transitionSpec = {
        if (reducedMotion) {
          fadeIn(snap()) togetherWith fadeOut(snap())
        } else {
          (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
            scaleIn(
              initialScale = 0.94f,
              animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)
            )) togetherWith
            (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
              scaleOut(targetScale = 0.95f, animationSpec = tween(150)))
        }
      },
      label = "morph_nav_bar_state"
    ) { splitMode ->
      if (splitMode) {
        // ====================================================================
        // SPLIT MINI-PLAYER DOCK MODE (Matches 00:02 - 00:04 of the video!)
        // [Bell/Tab Circle] [AURIX/Vinyl Circle] [Wide Mini-Player Pill + Status Badge]
        // ====================================================================
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(64.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Left Circular Button: Collapses back to full 4-tab navigation bar
          val activeTab = tabs.getOrElse(selectedIndex.coerceIn(0, tabs.lastIndex)) { tabs.first() }
          Surface(
            shape = CircleShape,
            color = pillSurface,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 10.dp,
            modifier = Modifier
              .size(58.dp)
              .clip(CircleShape)
              .clickable {
                performTick()
                showFeatureCard = false
                isMorphedSplit = false
              }
              .testTag("nav_tab_${activeTab.label.lowercase()}")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = activeTab.icon,
                contentDescription = activeTab.label,
                tint = dynamicPrimary,
                modifier = Modifier.size(23.dp)
              )
            }
          }

          // Middle Circular Button: Cycles tabs or skips track ("nutmag" circle in video -> "AURIX" badge)
          Surface(
            shape = CircleShape,
            color = pillSurface,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 10.dp,
            modifier = Modifier
              .size(58.dp)
              .clip(CircleShape)
              .clickable {
                performTick()
                val nextIdx = (selectedIndex + 1) % tabs.size
                onSelect(nextIdx)
              }
              .testTag("morph_nav_cycle_tab_orb")
          ) {
            Box(contentAlignment = Alignment.Center) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
              ) {
                Text(
                  text = "AURIX",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Black,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                  ),
                  color = textPrimary
                )
                Text(
                  text = tabs.getOrNull((selectedIndex + 1) % tabs.size)?.displayLabel ?: "Next",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 8.sp
                  ),
                  color = dynamicPrimary,
                  maxLines = 1
                )
              }
            }
          }

          // Right Wide Inline Mini-Player Pill (Avatar + Song Title/Mode + Live Status Action Button)
          Surface(
            shape = CircleShape,
            color = pillSurface,
            border = BorderStroke(1.2.dp, dynamicPrimary.copy(alpha = 0.28f)),
            shadowElevation = 12.dp,
            modifier = Modifier
              .weight(1f)
              .height(58.dp)
              .clip(CircleShape)
              .clickable {
                performTick()
                showFeatureCard = !showFeatureCard
              }
              .testTag("morph_nav_mini_player_pill")
          ) {
            Row(
              modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              // Spinning Album Art / Vinyl Avatar
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .graphicsLayer {
                    rotationZ = if (isPlaying && !reducedMotion) vinylRotation else 0f
                  }
                  .clip(CircleShape)
                  .background(
                    Brush.sweepGradient(
                      colors = listOf(
                        dynamicPrimary,
                        Color(0xFF1E293B),
                        dynamicPrimary.copy(alpha = 0.7f),
                        Color(0xFF0F172A),
                        dynamicPrimary
                      )
                    )
                  )
                  .clickable {
                    performTick()
                    onOpenNowPlaying()
                  },
                contentAlignment = Alignment.Center
              ) {
                if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
                  SongArtwork(
                    song = currentSong,
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(CircleShape),
                    cornerRadius = 20.dp
                  )
                } else {
                  Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }

              // Song Title & Current Feature Mode Subtitle
              Column(
                modifier = Modifier
                  .weight(1f)
                  .clickable {
                    performTick()
                    if (currentSong != null) onOpenNowPlaying() else showFeatureCard = !showFeatureCard
                  }
              ) {
                Text(
                  text = songTitle,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    lineHeight = 15.sp
                  ),
                  color = textPrimary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = "${selectedFeatureMode.titleEn} · $songSubtitle",
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 12.sp
                  ),
                  color = textSecondary,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              // Right Colored Status / Play-Pause Button (Matches the yellow "||" button in the video!)
              val activeBadgeColor = if (isPlaying) {
                MusicDockFeatureMode.PLAYING_VIBE.badgeColor
              } else {
                selectedFeatureMode.badgeColor
              }
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(activeBadgeColor)
                  .clickable {
                    performTick()
                    onPlayPauseClick()
                    selectedFeatureMode = if (!isPlaying) {
                      MusicDockFeatureMode.PLAYING_VIBE
                    } else {
                      MusicDockFeatureMode.CHILL_PAUSE
                    }
                  }
                  .testTag("morph_nav_play_pause_badge"),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                  contentDescription = if (isPlaying) "Pause" else "Play",
                  tint = if (activeBadgeColor == MusicDockFeatureMode.CHILL_PAUSE.badgeColor) {
                    Color(0xFF0F172A)
                  } else {
                    Color.White
                  },
                  modifier = Modifier.size(19.dp)
                )
              }
            }
          }
        }
      } else {
        // ====================================================================
        // COLLAPSED 4-TAB BAR WITH RIGHT MINI-VINYL STATUS AVATAR (00:05 of video)
        // ====================================================================
        Surface(
          shape = RoundedCornerShape(36.dp),
          color = pillSurface,
          border = BorderStroke(1.dp, borderColor),
          shadowElevation = 12.dp,
          modifier = Modifier
            .fillMaxWidth()
            .height(66.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            tabs.forEachIndexed { index, tab ->
              val isSelected = index == selectedIndex
              val isRightmostAvatarTab = index == tabs.lastIndex
              val tint by animateColorAsState(
                targetValue = if (isSelected) dynamicPrimary else textSecondary,
                animationSpec = if (reducedMotion) snap() else tween(180),
                label = "morph_tab_tint_$index"
              )

              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clip(RoundedCornerShape(28.dp))
                  .clickable {
                    performTick()
                    if (isRightmostAvatarTab) {
                      // Tapping the 4th tab selects it AND morphs the bar into the Video Mini-Player Split Dock!
                      onSelect(index)
                      isMorphedSplit = true
                      showFeatureCard = true
                    } else {
                      onSelect(index)
                    }
                  }
                  .semantics {
                    role = Role.Tab
                    selected = isSelected
                    contentDescription = tab.label
                  }
                  .testTag("nav_tab_${tab.label.lowercase()}"),
                contentAlignment = Alignment.Center
              ) {
                if (isRightmostAvatarTab) {
                  // Rightmost slot displays the AURIX Mini-Player Avatar + Live Status Dot (like "nutmag + avatar + yellow dot" in video!)
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    Column(horizontalAlignment = Alignment.End) {
                      Text(
                        text = "AURIX",
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.Black,
                          fontSize = 9.sp
                        ),
                        color = if (isSelected) dynamicPrimary else textPrimary
                      )
                      Text(
                        text = tab.displayLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                          fontWeight = FontWeight.SemiBold,
                          fontSize = 9.sp
                        ),
                        color = tint,
                        maxLines = 1
                      )
                    }

                    Box(contentAlignment = Alignment.BottomEnd) {
                      Box(
                        modifier = Modifier
                          .size(34.dp)
                          .clip(CircleShape)
                          .border(
                            width = if (isSelected) 1.6.dp else 1.dp,
                            color = if (isSelected) dynamicPrimary else borderColor,
                            shape = CircleShape
                          )
                          .background(dynamicPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                      ) {
                        if (currentSong != null && currentSong.artworkUrl.isNotBlank()) {
                          SongArtwork(
                            song = currentSong,
                            modifier = Modifier
                              .fillMaxSize()
                              .clip(CircleShape),
                            cornerRadius = 17.dp
                          )
                        } else {
                          Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(18.dp)
                          )
                        }
                      }

                      // Colored status indicator dot at bottom-right of avatar (matches the video!)
                      val statusDotColor = if (isPlaying) {
                        MusicDockFeatureMode.PLAYING_VIBE.badgeColor
                      } else {
                        selectedFeatureMode.badgeColor
                      }
                      Box(
                        modifier = Modifier
                          .size(11.dp)
                          .clip(CircleShape)
                          .background(pillSurface)
                          .padding(1.8.dp)
                          .clip(CircleShape)
                          .background(statusDotColor)
                      )
                    }
                  }
                } else {
                  Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                  ) {
                    Icon(
                      imageVector = tab.icon,
                      contentDescription = null,
                      tint = tint,
                      modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                      text = tab.displayLabel,
                      fontSize = 11.sp,
                      lineHeight = 13.sp,
                      fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                      color = tint,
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
    }
  }
}

/**
 * ============================================================================
 * STYLE 2 (PHOTO 1, 5 & 8): ColorExpandingPillNavBar
 * ============================================================================
 * - Clean white or dark-slate rounded pill container.
 * - The active tab smoothly expands into a horizontal capsule with Icon + Label
 *   and a vibrant per-tab or Dynamic Color tint (Purple for Home, Pink/Rose for Search,
 *   Amber/Gold for Library, Cyan/Teal for Profile/Settings — blended with Dynamic Color).
 * - Inactive tabs show crisp minimalist icons.
 */
@Composable
fun ColorExpandingPillNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  reducedMotion: Boolean,
  darkThemeOverride: Boolean?,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  val scheme = MaterialTheme.colorScheme
  val darkTheme = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )

  val containerColor = if (darkTheme) Color(0xFF181B24).copy(alpha = 0.95f) else Color.White.copy(alpha = 0.96f)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFF0F172A).copy(alpha = 0.08f)
  val inactiveColor = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF475569)

  // Signature per-tab palette from Photo 1/5 blended with the app's Dynamic Color
  val tabPalette = remember(scheme.primary) {
    listOf(
      androidx.compose.ui.graphics.lerp(Color(0xFF6366F1), scheme.primary, 0.45f), // Indigo / Dynamic Primary
      Color(0xFFEC4899), // Rose Pink
      Color(0xFFF59E0B), // Warm Amber Gold
      Color(0xFF06B6D4)  // Cyan Teal
    )
  }

  Surface(
    shape = RoundedCornerShape(34.dp),
    color = containerColor,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = 12.dp,
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(66.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      tabs.forEachIndexed { index, tab ->
        val isSelected = index == selectedIndex
        val tabAccent = tabPalette[index % tabPalette.size]
        val pillBg by animateColorAsState(
          targetValue = when {
            !isSelected -> Color.Transparent
            darkTheme -> tabAccent.copy(alpha = 0.88f)
            else -> tabAccent.copy(alpha = 0.18f)
          },
          animationSpec = if (reducedMotion) snap() else tween(220, easing = FastOutSlowInEasing),
          label = "expanding_pill_bg_$index"
        )
        val contentColor by animateColorAsState(
          targetValue = when {
            !isSelected -> inactiveColor
            darkTheme -> Color.White
            else -> tabAccent
          },
          animationSpec = if (reducedMotion) snap() else tween(200),
          label = "expanding_pill_fg_$index"
        )

        Box(
          modifier = Modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(pillBg)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null
            ) {
              if (index != selectedIndex) {
                runCatching {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                  } else {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  }
                }
                onSelect(index)
              }
            }
            .padding(horizontal = if (isSelected) 16.dp else 14.dp)
            .semantics {
              role = Role.Tab
              selected = isSelected
              contentDescription = tab.label
            }
            .testTag("nav_tab_${tab.label.lowercase()}"),
          contentAlignment = Alignment.Center
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = null,
              tint = contentColor,
              modifier = Modifier.size(22.dp)
            )
            AnimatedVisibility(
              visible = isSelected,
              enter = if (reducedMotion) {
                fadeIn(snap())
              } else {
                expandHorizontally(
                  animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                  )
                ) + fadeIn(tween(180))
              },
              exit = if (reducedMotion) {
                fadeOut(snap())
              } else {
                shrinkHorizontally(
                  animationSpec = tween(180, easing = FastOutSlowInEasing)
                ) + fadeOut(tween(120))
              }
            ) {
              Text(
                text = tab.displayLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                  fontWeight = FontWeight.Bold,
                  fontSize = 13.sp
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false
              )
            }
          }
        }
      }
    }
  }
}

/**
 * ============================================================================
 * STYLE 3 (PHOTO 3 & 6): MonoSplitCapsuleNavBar
 * ============================================================================
 * - Left matte-black / charcoal capsule holding the main tabs where the active tab
 *   is enclosed in a crisp contrasting pill (`White` chip with dark text, or warm accent).
 * - Right detached circular action button (`56.dp`) for the 4th tab or Now Playing quick trigger.
 */
@Composable
fun MonoSplitCapsuleNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  darkThemeOverride: Boolean?,
  onQuickPlayerClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  val scheme = MaterialTheme.colorScheme
  val darkTheme = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )
  val dynamicPrimary = scheme.primary

  val mainTabs = if (tabs.size >= 4) tabs.subList(0, 3) else tabs
  val rightOrbTab = if (tabs.size >= 4) tabs[3] else null
  val isRightOrbSelected = rightOrbTab != null && selectedIndex == 3

  val outerCapsuleBg = if (darkTheme) Color(0xFF12141C) else Color(0xFF141720)
  val activeChipBg = if (darkTheme) dynamicPrimary else Color.White
  val activeChipFg = if (darkTheme) {
    if (dynamicPrimary.luminance() > 0.5f) Color(0xFF0F172A) else Color.White
  } else {
    Color(0xFF141720)
  }
  val inactiveIconFg = Color.White.copy(alpha = 0.72f)

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    // Left Dark Capsule with expanding white/accent active pill
    Surface(
      shape = CircleShape,
      color = outerCapsuleBg,
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
      shadowElevation = 12.dp,
      modifier = Modifier
        .weight(1f)
        .fillMaxHeight()
    ) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        mainTabs.forEachIndexed { index, tab ->
          val isSelected = index == selectedIndex
          val chipBg by animateColorAsState(
            targetValue = if (isSelected) activeChipBg else Color.Transparent,
            animationSpec = if (reducedMotion) snap() else tween(200),
            label = "mono_split_chip_bg_$index"
          )
          val chipFg by animateColorAsState(
            targetValue = if (isSelected) activeChipFg else inactiveIconFg,
            animationSpec = if (reducedMotion) snap() else tween(180),
            label = "mono_split_chip_fg_$index"
          )

          Box(
            modifier = Modifier
              .fillMaxHeight()
              .clip(CircleShape)
              .background(chipBg)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
              ) {
                if (index != selectedIndex) {
                  runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                      view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    } else {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                  }
                  onSelect(index)
                }
              }
              .padding(horizontal = if (isSelected) 16.dp else 14.dp)
              .semantics {
                role = Role.Tab
                selected = isSelected
                contentDescription = tab.label
              }
              .testTag("nav_tab_${tab.label.lowercase()}"),
            contentAlignment = Alignment.Center
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              Icon(
                imageVector = tab.icon,
                contentDescription = null,
                tint = chipFg,
                modifier = Modifier.size(20.dp)
              )
              AnimatedVisibility(
                visible = isSelected,
                enter = if (reducedMotion) fadeIn(snap()) else expandHorizontally() + fadeIn(tween(160)),
                exit = if (reducedMotion) fadeOut(snap()) else shrinkHorizontally() + fadeOut(tween(120))
              ) {
                Text(
                  text = tab.displayLabel,
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp
                  ),
                  color = chipFg,
                  maxLines = 1,
                  softWrap = false
                )
              }
            }
          }
        }
      }
    }

    // Right Detached Circular Orb (4th Tab + Mini-Player Pulse)
    if (rightOrbTab != null) {
      val orbBg by animateColorAsState(
        targetValue = if (isRightOrbSelected) activeChipBg else outerCapsuleBg,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "mono_split_orb_bg"
      )
      val orbFg by animateColorAsState(
        targetValue = if (isRightOrbSelected) activeChipFg else Color.White,
        animationSpec = if (reducedMotion) snap() else tween(200),
        label = "mono_split_orb_fg"
      )
      Surface(
        shape = CircleShape,
        color = orbBg,
        border = BorderStroke(
          width = if (isRightOrbSelected) 1.5.dp else 1.dp,
          color = if (isRightOrbSelected) dynamicPrimary else Color.White.copy(alpha = 0.14f)
        ),
        shadowElevation = 12.dp,
        modifier = Modifier
          .size(60.dp)
          .clip(CircleShape)
          .clickable {
            runCatching {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
            onSelect(3)
          }
          .semantics {
            role = Role.Tab
            selected = isRightOrbSelected
            contentDescription = rightOrbTab.label
          }
          .testTag("nav_tab_${rightOrbTab.label.lowercase()}")
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = rightOrbTab.icon,
            contentDescription = null,
            tint = orbFg,
            modifier = Modifier.size(22.dp)
          )
        }
      }
    }
  }
}

/**
 * ============================================================================
 * STYLE 4 (PHOTO 2 — "Photo Edit / Studio Priority"): CenterStudioNavBar
 * ============================================================================
 * - Frosted pearl/slate rounded capsule with 5 items:
 *   [Home] [Search] [CENTER DARK-GLASS STUDIO PLAYER CAPSULE] [Library] [Profile]
 * - The center button is a tactile dark-glass squircle with a glowing inner rim that
 *   controls or opens Now Playing (or toggles play/pause), while the 4 surrounding tabs
 *   show crisp icons + labels underneath.
 */
@Composable
fun CenterStudioNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  darkThemeOverride: Boolean?,
  onCenterClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  val scheme = MaterialTheme.colorScheme
  val darkTheme = darkThemeOverride ?: (
    scheme.background.luminance() < 0.5f ||
      (isSystemInDarkTheme() && scheme.surface.luminance() < 0.5f)
    )
  val dynamicPrimary = scheme.primary

  val barFill = if (darkTheme) Color(0xFF181E2C).copy(alpha = 0.94f) else Color(0xFFF3F4F6).copy(alpha = 0.96f)
  val borderColor = if (darkTheme) Color.White.copy(alpha = 0.12f) else Color.White
  val activeColor = if (darkTheme) dynamicPrimary else Color(0xFF111827)
  val inactiveColor = if (darkTheme) Color(0xFF94A3B8) else Color(0xFF9CA3AF)

  val leftTabs = tabs.take(2)
  val rightTabs = if (tabs.size > 2) tabs.drop(2) else emptyList()

  Surface(
    shape = RoundedCornerShape(38.dp),
    color = barFill,
    border = BorderStroke(1.2.dp, borderColor),
    shadowElevation = 12.dp,
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 384.dp)
      .height(72.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      // Left 2 Tabs (Home, Search)
      leftTabs.forEachIndexed { idx, tab ->
        StudioTabSlot(
          tab = tab,
          isSelected = selectedIndex == idx,
          activeColor = activeColor,
          inactiveColor = inactiveColor,
          onClick = {
            runCatching {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
            onSelect(idx)
          },
          modifier = Modifier.weight(1f)
        )
      }

      // Center Elevated Dark-Glass Studio Capsule (like Photo 2's central dark squircle button)
      Box(
        modifier = Modifier
          .width(68.dp)
          .height(50.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(
            Brush.verticalGradient(
              colors = if (darkTheme) {
                listOf(dynamicPrimary, dynamicPrimary.copy(alpha = 0.72f))
              } else {
                listOf(Color(0xFF374151), Color(0xFF1F2937))
              }
            )
          )
          .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
              colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
            ),
            shape = RoundedCornerShape(24.dp)
          )
          .clickable {
            runCatching {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
            onCenterClick()
          }
          .testTag("center_studio_action_button"),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = when {
            isPlaying -> Icons.Rounded.GraphicEq
            currentSong != null -> Icons.Rounded.PlayArrow
            else -> Icons.Rounded.AutoAwesome
          },
          contentDescription = "Studio Now Playing",
          tint = if (darkTheme && dynamicPrimary.luminance() > 0.55f) Color(0xFF0F172A) else Color.White,
          modifier = Modifier.size(24.dp)
        )
      }

      // Right 2 Tabs (Library, Settings)
      rightTabs.forEachIndexed { offset, tab ->
        val actualIdx = offset + 2
        StudioTabSlot(
          tab = tab,
          isSelected = selectedIndex == actualIdx,
          activeColor = activeColor,
          inactiveColor = inactiveColor,
          onClick = {
            runCatching {
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
              } else {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            }
            onSelect(actualIdx)
          },
          modifier = Modifier.weight(1f)
        )
      }
    }
  }
}

@Composable
private fun StudioTabSlot(
  tab: TabItem,
  isSelected: Boolean,
  activeColor: Color,
  inactiveColor: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val tint by animateColorAsState(
    targetValue = if (isSelected) activeColor else inactiveColor,
    animationSpec = tween(180),
    label = "studio_slot_tint_${tab.label}"
  )
  Box(
    modifier = modifier
      .fillMaxHeight()
      .clip(RoundedCornerShape(20.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
      )
      .semantics {
        role = Role.Tab
        selected = isSelected
        contentDescription = tab.label
      }
      .testTag("nav_tab_${tab.label.lowercase()}"),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Icon(
        imageVector = tab.icon,
        contentDescription = null,
        tint = tint,
        modifier = Modifier.size(22.dp)
      )
      Spacer(modifier = Modifier.height(3.dp))
      Text(
        text = tab.displayLabel,
        fontSize = 11.sp,
        lineHeight = 13.sp,
        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium,
        color = tint,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}

/**
 * ============================================================================
 * STYLE 5 (PHOTO 6 — "Qine Design Connected Squircle Bubbles"): ModularBubbleNavBar
 * ============================================================================
 * - 4 connected dark squircle bubbles for each navigation destination + a 5th warm gold/dynamic
 *   accent squircle bubble for instant Play/Pause or Now Playing!
 */
@Composable
fun ModularBubbleNavBar(
  tabs: List<TabItem>,
  selectedIndex: Int,
  onSelect: (Int) -> Unit,
  currentSong: Song?,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  darkThemeOverride: Boolean?,
  onAccentBubbleClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (tabs.isEmpty()) return

  val view = LocalView.current
  val haptic = LocalHapticFeedback.current
  val scheme = MaterialTheme.colorScheme
  val warmGold = androidx.compose.ui.graphics.lerp(Color(0xFFFBBF24), scheme.primary, 0.35f)
  val bubbleDark = Color(0xFF14161F)

  Row(
    modifier = modifier
      .fillMaxWidth(0.92f)
      .widthIn(max = 380.dp)
      .height(62.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    tabs.forEachIndexed { index, tab ->
      val isSelected = index == selectedIndex
      val cornerRadius by animateDpAsState(
        targetValue = if (isSelected) 22.dp else 26.dp,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 400f),
        label = "bubble_corner_$index"
      )
      val bg by animateColorAsState(
        targetValue = if (isSelected) Color(0xFF282D3E) else bubbleDark,
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "bubble_bg_$index"
      )
      val fg by animateColorAsState(
        targetValue = if (isSelected) warmGold else Color.White.copy(alpha = 0.72f),
        animationSpec = if (reducedMotion) snap() else tween(180),
        label = "bubble_fg_$index"
      )

      Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = bg,
        border = BorderStroke(
          width = if (isSelected) 1.4.dp else 1.dp,
          color = if (isSelected) warmGold.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.10f)
        ),
        shadowElevation = 10.dp,
        modifier = Modifier
          .weight(1f)
          .fillMaxHeight()
          .clip(RoundedCornerShape(cornerRadius))
          .clickable {
            if (index != selectedIndex) {
              runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                  view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                } else {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
              }
              onSelect(index)
            }
          }
          .semantics {
            role = Role.Tab
            selected = isSelected
            contentDescription = tab.label
          }
          .testTag("nav_tab_${tab.label.lowercase()}")
      ) {
        Box(contentAlignment = Alignment.Center) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            Icon(
              imageVector = tab.icon,
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(21.dp)
            )
            if (isSelected) {
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = tab.displayLabel,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fg,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    }

    // 5th Warm Gold / Accent Quick-Play Squircle Bubble (rightmost gold "+" / player bubble in Photo 6)
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = warmGold,
      shadowElevation = 10.dp,
      modifier = Modifier
        .size(60.dp)
        .clip(RoundedCornerShape(22.dp))
        .clickable {
          runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
              view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            } else {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
          }
          onAccentBubbleClick()
        }
        .testTag("bubble_dock_play_action")
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = if (isPlaying) "Pause" else "Play",
          tint = Color(0xFF14161F),
          modifier = Modifier.size(24.dp)
        )
      }
    }
  }
}
