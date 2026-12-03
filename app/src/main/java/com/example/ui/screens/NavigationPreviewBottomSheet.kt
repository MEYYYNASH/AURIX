package com.example.ui.screens

import android.os.Build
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
  onApplyNavStyle: (String) -> Unit,
  onApplyGlassTheme: (String) -> Unit = {},
  onApplyGlassBlur: (Float) -> Unit = {},
  onDismiss: () -> Unit
) {
  var previewStyle by remember(currentNavStyle) {
    mutableStateOf(currentNavStyle.ifBlank { AurixNavStyle.CLASSIC.id })
  }
  var selectedGlassTheme by remember(currentGlassThemeId) {
    mutableStateOf(LiquidGlassNavTheme.fromId(currentGlassThemeId))
  }
  var glassBlurValue by remember(currentGlassBlurPx) {
    mutableFloatStateOf(currentGlassBlurPx.coerceIn(0f, 40f))
  }
  var previewTabIndex by remember { mutableIntStateOf(0) }

  // 4 equal tabs: Home, Search, Library, Profile
  val previewTabs = listOf(
    TabItem(
      label = stringResource(id = R.string.nav_home),
      icon = Icons.Rounded.Home,
      displayLabel = "Home"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_search),
      icon = Icons.Rounded.Search,
      displayLabel = "Search"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_library),
      icon = Icons.Rounded.Folder,
      displayLabel = "Library"
    ),
    TabItem(
      label = stringResource(id = R.string.nav_settings),
      icon = Icons.Rounded.Person,
      displayLabel = "Profile"
    )
  )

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
            text = stringResource(id = R.string.nav_preview_sheet_subtitle),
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

      // Navigation Style Option Cards (Liquid Glass Lens vs Split Blur)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        NavStyleOptionCard(
          title = stringResource(id = R.string.nav_style_classic),
          description = stringResource(id = R.string.nav_classic_desc),
          icon = Icons.Rounded.ViewAgenda,
          isSelected = previewStyle == AurixNavStyle.CLASSIC.id,
          isActiveApplied = currentNavStyle == AurixNavStyle.CLASSIC.id,
          modifier = Modifier
            .weight(1f)
            .testTag("nav_preview_option_classic"),
          onClick = { previewStyle = AurixNavStyle.CLASSIC.id }
        )
        NavStyleOptionCard(
          title = stringResource(id = R.string.nav_style_blur),
          description = stringResource(id = R.string.nav_blur_desc),
          icon = Icons.Rounded.BlurCircular,
          isSelected = previewStyle == AurixNavStyle.BLUR.id,
          isActiveApplied = currentNavStyle == AurixNavStyle.BLUR.id,
          modifier = Modifier
            .weight(1f)
            .testTag("nav_preview_option_blur"),
          onClick = { previewStyle = AurixNavStyle.BLUR.id }
        )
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

      // Live Interactive Preview Stage with Directional 420ms Page Title
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = stringResource(id = R.string.nav_preview_stage_label),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurface
        )

        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(225.dp)
            .clip(RoundedCornerShape(26.dp))
            .border(
              1.dp,
              MaterialTheme.colorScheme.onSurface.copy(alpha = if (darkTheme) 0.14f else 0.08f),
              RoundedCornerShape(26.dp)
            )
            .testTag("nav_preview_stage")
        ) {
          // Animated Theme Gradient Stage Backdrop (0.8s smooth transition, pure GPU radial glow without RenderEffect blur lag)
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
              .padding(top = 24.dp),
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
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = activeTab.displayLabel,
                  style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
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
                    text = "${selectedGlassTheme.displayName} · ${glassBlurValue.roundToInt()}px glass",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = titleColor.copy(alpha = 0.85f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                  )
                }
              }
            }
          }

          // Live interactive Navigation Bar floating 18.dp above bottom of stage
          Box(
            modifier = Modifier
              .align(Alignment.BottomCenter)
              .fillMaxWidth()
              .padding(bottom = 18.dp),
            contentAlignment = Alignment.Center
          ) {
            AnimatedContent(
              targetState = previewStyle,
              transitionSpec = {
                if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                else fadeIn(tween(220)) togetherWith fadeOut(tween(180))
              },
              label = "nav_preview_style_swap"
            ) { style ->
              val previewAmbient = stageStart to stageEnd
              if (style == AurixNavStyle.BLUR.id) {
                LiquidBlurSplitTabBar(
                  tabs = previewTabs,
                  selectedIndex = previewTabIndex,
                  onSelect = { previewTabIndex = it },
                  reducedMotion = reducedMotion,
                  ambientColors = previewAmbient,
                  darkThemeOverride = !isStageLight
                )
              } else {
                LiquidGlassTabBar(
                  tabs = previewTabs,
                  selectedIndex = previewTabIndex,
                  onSelect = { previewTabIndex = it },
                  reducedMotion = reducedMotion,
                  ambientColors = previewAmbient,
                  darkThemeOverride = !isStageLight,
                  glassThemeId = selectedGlassTheme.id,
                  glassBlurPx = glassBlurValue,
                  commitOnDrag = true
                )
              }
            }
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
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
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
      Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = description,
        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 16.sp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
