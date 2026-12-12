package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.Song
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NavigationPreviewBottomSheet(
  currentNavStyle: String,
  currentGlassThemeId: String = LiquidGlassNavTheme.DEFAULT_ID,
  currentGlassBlurPx: Float = 22f,
  currentSong: Song?,
  darkTheme: Boolean,
  reducedMotion: Boolean,
  isPcDesktopMode: Boolean = false,
  onTogglePcDesktopMode: (() -> Unit)? = null,
  onApplyNavStyle: (String) -> Unit,
  onApplyGlassTheme: (String) -> Unit = {},
  onApplyGlassBlur: (Float) -> Unit = {},
  onDismiss: () -> Unit
) {
  var previewStyle by remember(currentNavStyle) {
    mutableStateOf(currentNavStyle.ifBlank { AurixNavStyle.SPLIT_SEARCH_ORB.id })
  }
  var selectedGlassTheme by remember(currentGlassThemeId) {
    mutableStateOf(LiquidGlassNavTheme.fromId(currentGlassThemeId))
  }
  var glassBlurValue by remember(currentGlassBlurPx) {
    mutableFloatStateOf(currentGlassBlurPx.coerceIn(0f, 40f))
  }
  var previewTabIndex by remember { mutableIntStateOf(0) }
  var previewIsPlaying by remember { mutableStateOf(true) }

  val isKhmer = LocalConfiguration.current.locales[0]?.language == "km"

  // 4 equal tabs: Home, Search, Library, Profile
  val previewTabs = listOf(
    TabItem(
      label = stringResource(id = R.string.nav_home),
      icon = Icons.Rounded.Home,
      displayLabel = if (isKhmer) stringResource(id = R.string.nav_home) else "Home"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_search),
      icon = Icons.Rounded.Search,
      displayLabel = if (isKhmer) stringResource(id = R.string.nav_search) else "Search"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_library),
      icon = Icons.Rounded.Folder,
      displayLabel = if (isKhmer) stringResource(id = R.string.nav_library) else "Library"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_settings),
      icon = Icons.Rounded.Person,
      displayLabel = if (isKhmer) stringResource(id = R.string.nav_settings) else "Profile"
    )
  )

  val previewDemoSong = remember(currentSong) {
    currentSong ?: Song(
      id = "preview_demo_song",
      title = "AURIX Midnight Session",
      artist = "Hi-Res Spatial Audio",
      durationSeconds = 214,
      artworkUrl = "",
      streamUrl = ""
    )
  }

  val scheme = MaterialTheme.colorScheme
  val isStageLight = when (selectedGlassTheme) {
    LiquidGlassNavTheme.SYSTEM -> !darkTheme
    LiquidGlassNavTheme.SAKURA -> true
    else -> false
  }

  // 0.8s (700-900ms) theme transitions for the live preview stage
  val themeColorSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Color>() else tween<Color>(durationMillis = 800, easing = FastOutSlowInEasing)
  }
  val stageStart by animateColorAsState(
    targetValue = if (selectedGlassTheme == LiquidGlassNavTheme.SYSTEM) {
      if (darkTheme) scheme.surfaceContainerHigh else scheme.primaryContainer
    } else {
      selectedGlassTheme.gradientStart
    },
    animationSpec = themeColorSpec,
    label = "stage_grad_start"
  )
  val stageMid by animateColorAsState(
    targetValue = if (selectedGlassTheme == LiquidGlassNavTheme.SYSTEM) {
      scheme.primary.copy(alpha = if (darkTheme) 0.55f else 0.42f)
    } else {
      selectedGlassTheme.gradientMid
    },
    animationSpec = themeColorSpec,
    label = "stage_grad_mid"
  )
  val stageEnd by animateColorAsState(
    targetValue = if (selectedGlassTheme == LiquidGlassNavTheme.SYSTEM) {
      scheme.tertiary.copy(alpha = if (darkTheme) 0.65f else 0.48f)
    } else {
      selectedGlassTheme.gradientEnd
    },
    animationSpec = themeColorSpec,
    label = "stage_grad_end"
  )

  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 10.dp)
        .windowInsetsPadding(WindowInsets.navigationBars),
      verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
      // Header row with explicit Close (X) button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
          modifier = Modifier.size(44.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.BlurOn,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp)
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(id = R.string.nav_preview_sheet_title),
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.Bold,
              fontSize = 20.sp,
              lineHeight = 26.sp
            ),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = if (isKhmer) {
              "ជ្រើសរើសម៉ូដរបារ Navigation ទាំង ៧ ឬបើកទម្រង់ PC Desktop Studio"
            } else {
              "Choose from 7 customizable Navigation Docks or launch PC Desktop Studio Mode"
            },
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 17.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("nav_preview_close_button")
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(id = R.string.cd_close_sheet),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
          )
        }
      }

      // 1-Tap PC Desktop Studio Mode Launcher Banner
      if (onTogglePcDesktopMode != null) {
        Surface(
          onClick = {
            onTogglePcDesktopMode()
            onDismiss()
          },
          shape = RoundedCornerShape(18.dp),
          color = if (isPcDesktopMode) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
          },
          border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.primary.copy(alpha = if (isPcDesktopMode) 0.65f else 0.32f)
          ),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_preview_toggle_pc_mode")
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Box(
              modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
              contentAlignment = Alignment.Center
            ) {
              Icon(
                imageVector = if (isPcDesktopMode) Icons.Rounded.Smartphone else Icons.Rounded.DesktopWindows,
                contentDescription = "PC Desktop Studio Mode",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
              )
            }
            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Text(
                  text = if (isKhmer) "AURIX PC Desktop Studio" else "AURIX PC Desktop Studio",
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                  shape = RoundedCornerShape(6.dp),
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                ) {
                  Text(
                    text = if (isPcDesktopMode) "ACTIVE" else "PC / DEKSTOP",
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontWeight = FontWeight.ExtraBold,
                      fontSize = 9.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                  )
                }
              }
              Text(
                text = if (isKhmer) {
                  if (isPcDesktopMode) "ចុចដើម្បីត្រឡប់ទៅទម្រង់ទូរស័ព្ទ (Phone View)"
                  else "បើកផ្ទាំង ៣ ជួរដូចកុំព្យូទ័រ (Sidebar + ឆាកកណ្ដាល + ឌីសវិល និងអក្សរចម្រៀងផ្ទាល់)"
                } else {
                  if (isPcDesktopMode) "Tap to return to Phone View"
                  else "3-Pane Widescreen PC Layout (Left Rail + Main Stage + Live Vinyl & Lyrics Inspector + Keyboard Shortcuts)"
                },
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.5.sp, lineHeight = 15.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
            Icon(
              imageVector = Icons.Rounded.ArrowForwardIos,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(14.dp)
            )
          }
        }
      }

      // 8 Customizable Navigation Bar Style Cards (4 balanced 2-column rows)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = if (isKhmer) "ម៉ូដរបារខាងក្រោម (៨ ម៉ូដ)" else "Navigation Bar Styles (8 Styles)",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        // Row 1 (Featured): Split Glass + Search Orb & Liquid Glass Lens
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val splitOrb = AurixNavStyle.SPLIT_SEARCH_ORB
          NavStyleOptionCard(
            title = if (isKhmer) splitOrb.displayNameKm else splitOrb.displayNameEn,
            description = if (isKhmer) splitOrb.descKm else splitOrb.descEn,
            icon = Icons.Rounded.Search,
            isSelected = previewStyle == splitOrb.id,
            isActiveApplied = currentNavStyle == splitOrb.id,
            badgeText = "NEW",
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_split_search_orb"),
            onClick = { previewStyle = splitOrb.id }
          )

          val classic = AurixNavStyle.CLASSIC
          NavStyleOptionCard(
            title = if (isKhmer) classic.displayNameKm else classic.displayNameEn,
            description = if (isKhmer) classic.descKm else classic.descEn,
            icon = Icons.Rounded.ViewAgenda,
            isSelected = previewStyle == classic.id,
            isActiveApplied = currentNavStyle == classic.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_classic"),
            onClick = { previewStyle = classic.id }
          )
        }

        // Row 2: Morph Mini-Player Dock & Color Expanding Pill
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val morph = AurixNavStyle.MORPH_PLAYER
          NavStyleOptionCard(
            title = if (isKhmer) morph.displayNameKm else morph.displayNameEn,
            description = if (isKhmer) morph.descKm else morph.descEn,
            icon = Icons.Rounded.Album,
            isSelected = previewStyle == morph.id,
            isActiveApplied = currentNavStyle == morph.id,
            badgeText = "DOCK",
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_morph_player"),
            onClick = { previewStyle = morph.id }
          )

          val expanding = AurixNavStyle.EXPANDING_PILL
          NavStyleOptionCard(
            title = if (isKhmer) expanding.displayNameKm else expanding.displayNameEn,
            description = if (isKhmer) expanding.descKm else expanding.descEn,
            icon = Icons.Rounded.Palette,
            isSelected = previewStyle == expanding.id,
            isActiveApplied = currentNavStyle == expanding.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_expanding_pill"),
            onClick = { previewStyle = expanding.id }
          )
        }

        // Row 3: Mono Split Capsule & Center Studio Dock
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val splitCap = AurixNavStyle.SPLIT_CAPSULE
          NavStyleOptionCard(
            title = if (isKhmer) splitCap.displayNameKm else splitCap.displayNameEn,
            description = if (isKhmer) splitCap.descKm else splitCap.descEn,
            icon = Icons.Rounded.ToggleOn,
            isSelected = previewStyle == splitCap.id,
            isActiveApplied = currentNavStyle == splitCap.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_split_capsule"),
            onClick = { previewStyle = splitCap.id }
          )

          val studio = AurixNavStyle.CENTER_STUDIO
          NavStyleOptionCard(
            title = if (isKhmer) studio.displayNameKm else studio.displayNameEn,
            description = if (isKhmer) studio.descKm else studio.descEn,
            icon = Icons.Rounded.AutoAwesome,
            isSelected = previewStyle == studio.id,
            isActiveApplied = currentNavStyle == studio.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_center_studio"),
            onClick = { previewStyle = studio.id }
          )
        }

        // Row 4: Modular Bubble Dock & Liquid Frosted Split Blur
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          val bubble = AurixNavStyle.BUBBLE_DOCK
          NavStyleOptionCard(
            title = if (isKhmer) bubble.displayNameKm else bubble.displayNameEn,
            description = if (isKhmer) bubble.descKm else bubble.descEn,
            icon = Icons.Rounded.Apps,
            isSelected = previewStyle == bubble.id,
            isActiveApplied = currentNavStyle == bubble.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_bubble_dock"),
            onClick = { previewStyle = bubble.id }
          )

          val blur = AurixNavStyle.BLUR
          NavStyleOptionCard(
            title = if (isKhmer) blur.displayNameKm else blur.displayNameEn,
            description = if (isKhmer) blur.descKm else blur.descEn,
            icon = Icons.Rounded.BlurCircular,
            isSelected = previewStyle == blur.id,
            isActiveApplied = currentNavStyle == blur.id,
            modifier = Modifier
              .weight(1f)
              .testTag("nav_preview_option_blur"),
            onClick = { previewStyle = blur.id }
          )
        }
      }

      // Liquid-Glass Themes: App Theme (System), Ocean, Sunset, Aurora, Midnight, Sakura
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Liquid Glass Theme (0.8s Morph)",
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          LiquidGlassNavTheme.entries.forEach { theme ->
            val isSelected = selectedGlassTheme == theme
            val swatchStart = if (theme == LiquidGlassNavTheme.SYSTEM) scheme.primary else theme.gradientStart
            val swatchMid = if (theme == LiquidGlassNavTheme.SYSTEM) scheme.secondary else theme.gradientMid
            val swatchEnd = if (theme == LiquidGlassNavTheme.SYSTEM) scheme.tertiary else theme.gradientEnd
            Surface(
              shape = CircleShape,
              color = if (isSelected) swatchMid.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              border = BorderStroke(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = if (isSelected) swatchMid else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
              ),
              modifier = Modifier
                .heightIn(min = 38.dp)
                .clip(CircleShape)
                .clickable {
                  selectedGlassTheme = theme
                  onApplyGlassTheme(theme.id)
                }
                .testTag("nav_glass_theme_${theme.id}")
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Box(
                  modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(
                      Brush.linearGradient(
                        colors = listOf(swatchStart, swatchMid, swatchEnd)
                      )
                    )
                )
                Text(
                  text = theme.displayName,
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                  ),
                  color = MaterialTheme.colorScheme.onSurface,
                  maxLines = 1
                )
              }
            }
          }
        }
      }

      // Glass Frost & Refraction Slider from 0 to 40
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Glass Frost & Refraction",
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = "${glassBlurValue.roundToInt()} px",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
          )
        }
        Slider(
          value = glassBlurValue,
          onValueChange = { next ->
            val clamped = next.coerceIn(0f, 40f)
            glassBlurValue = clamped
            onApplyGlassBlur(clamped)
          },
          valueRange = 0f..40f,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("nav_glass_blur_slider")
        )
      }

      // Live Interactive Preview Stage (Tall enough for the Morphing Feature Card popup!)
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(id = R.string.nav_preview_stage_label),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        val stageHeight = if (previewStyle == AurixNavStyle.MORPH_PLAYER.id) 340.dp else 235.dp
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight)
            .clip(RoundedCornerShape(26.dp))
            .border(
              1.dp,
              MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) 0.14f else 0.08f),
              RoundedCornerShape(26.dp)
            )
            .testTag("nav_preview_stage")
        ) {
          // Animated Theme Gradient Stage Backdrop
          Box(
            modifier = Modifier
              .matchParentSize()
              .background(
                Brush.linearGradient(
                  colors = listOf(stageStart, stageMid, stageEnd),
                  start = Offset(0f, 0f),
                  end = Offset(900f, 520f)
                )
              )
              .background(
                Brush.radialGradient(
                  colors = listOf(stageEnd.copy(alpha = 0.55f), Color.Transparent),
                  center = Offset(720f, 340f),
                  radius = 540f
                )
              )
              .background(
                Brush.radialGradient(
                  colors = listOf(Color.White.copy(alpha = if (isStageLight) 0.45f else 0.16f), Color.Transparent),
                  center = Offset(200f, 160f),
                  radius = 400f
                )
              )
          )

          // Page Title sliding in from the direction of travel (420ms)
          Box(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .padding(top = 18.dp),
            contentAlignment = Alignment.Center
          ) {
            AnimatedContent(
              targetState = previewTabIndex.coerceIn(0, previewTabs.lastIndex),
              transitionSpec = {
                if (reducedMotion) {
                  fadeIn(snap()) togetherWith fadeOut(snap())
                } else {
                  val direction = if (targetState >= initialState) 1 else -1
                  (fadeIn(tween(420, easing = FastOutSlowInEasing)) +
                    slideInHorizontally(tween(420, easing = FastOutSlowInEasing)) { fullW -> direction * (fullW / 3) }) togetherWith
                    (fadeOut(tween(240, easing = FastOutSlowInEasing)) +
                      slideOutHorizontally(tween(320, easing = FastOutSlowInEasing)) { fullW -> -direction * (fullW / 4) })
                }
              },
              label = "nav_preview_page_title_slide"
            ) { idx ->
              val activeTab = previewTabs[idx]
              val titleColor = when {
                selectedGlassTheme == LiquidGlassNavTheme.SAKURA -> Color(0xFF3D1032)
                isStageLight -> Color(0xFF0F172A)
                else -> Color.White
              }
              val pillFill = if (isStageLight) {
                Color.White.copy(alpha = 0.68f)
              } else {
                Color.Black.copy(alpha = 0.28f)
              }
              val activeNavEnum = AurixNavStyle.fromId(previewStyle)
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = activeTab.displayLabel,
                  style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 21.sp,
                    letterSpacing = (-0.4).sp
                  ),
                  color = titleColor
                )
                Surface(
                  shape = CircleShape,
                  color = pillFill,
                  border = BorderStroke(1.dp, titleColor.copy(alpha = 0.18f))
                ) {
                  Text(
                    text = if (previewStyle == AurixNavStyle.MORPH_PLAYER.id) {
                      if (isKhmer) "ចុចប៊ូតុងឌីស AURIX ខាងស្តាំបង្អស់ ដើម្បីបម្លែង Mini-Player ដូចវីដេអូ!"
                      else "Tap the rightmost AURIX Vinyl Pod to morph the Mini-Player Dock!"
                    } else {
                      "${if (isKhmer) activeNavEnum.displayNameKm else activeNavEnum.displayNameEn} · ${selectedGlassTheme.displayName}"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = titleColor.copy(alpha = 0.88f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          // Live interactive Navigation Bar floating 16.dp above bottom of stage
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(bottom = 16.dp),
            contentAlignment = Alignment.Center
          ) {
            val previewAmbient = stageStart to stageEnd
            AurixCustomNavigationDock(
              navStyleId = previewStyle,
              tabs = previewTabs,
              selectedIndex = previewTabIndex,
              onSelect = { previewTabIndex = it },
              currentSong = previewDemoSong,
              isPlaying = previewIsPlaying,
              hasLyrics = true,
              reducedMotion = reducedMotion,
              ambientColors = previewAmbient,
              darkThemeOverride = !isStageLight,
              glassThemeId = selectedGlassTheme.id,
              glassBlurPx = glassBlurValue,
              commitOnDrag = true,
              onPlayPauseClick = { previewIsPlaying = !previewIsPlaying },
              onNextTrackClick = {},
              onFavoriteClick = {},
              onOpenNowPlaying = {},
              onOpenEqualizerOrStandby = {}
            )
          }
        }
      }

      // Action Buttons: Close & Apply
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(0.9f)
            .height(50.dp)
            .testTag("nav_preview_cancel_button"),
          shape = RoundedCornerShape(16.dp)
        ) {
          Text(
            text = stringResource(id = R.string.action_close),
            fontWeight = FontWeight.SemiBold
          )
        }
        Button(
          onClick = {
            onApplyNavStyle(previewStyle)
            onApplyGlassTheme(selectedGlassTheme.id)
            onApplyGlassBlur(glassBlurValue)
            onDismiss()
          },
          modifier = Modifier
            .weight(1.4f)
            .height(50.dp)
            .testTag("nav_preview_apply_button"),
          shape = RoundedCornerShape(16.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(id = R.string.nav_preview_apply),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun NavStyleOptionCard(
  title: String,
  description: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  isSelected: Boolean,
  isActiveApplied: Boolean,
  modifier: Modifier = Modifier,
  badgeText: String? = null,
  onClick: () -> Unit
) {
  val primary = MaterialTheme.colorScheme.primary
  Surface(
    shape = RoundedCornerShape(20.dp),
    color = if (isSelected) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
    ),
    modifier = modifier
      .clip(RoundedCornerShape(20.dp))
      .clickable { onClick() }
  ) {
    Column(
      modifier = Modifier.padding(13.dp),
      verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          if (badgeText != null) {
            Surface(
              shape = CircleShape,
              color = Color(0xFFF59E0B).copy(alpha = 0.22f)
            ) {
              Text(
                text = badgeText,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Black),
                color = Color(0xFFF59E0B),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
              )
            }
          }
          if (isActiveApplied) {
            Surface(
              shape = CircleShape,
              color = primary.copy(alpha = 0.18f)
            ) {
              Text(
                text = stringResource(id = R.string.nav_preview_applied_badge),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                color = primary,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
              )
            }
          }
        }
      }
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 13.sp),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 15.sp, fontSize = 11.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
