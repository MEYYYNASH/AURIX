package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.playback.AudioOutputDeviceItem
import com.example.playback.AudioOutputRoute
import com.example.playback.AudioOutputRouteInfo
import com.example.playback.AudioOutputRouter
import com.example.playback.EqPreset
import com.example.playback.EqualizerUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaOutputSheet(
  outputInfo: AudioOutputRouteInfo,
  connectedDevices: List<AudioOutputDeviceItem>,
  equalizerState: EqualizerUiState,
  accentColor: Color,
  onToggleAutoRouteEq: (Boolean) -> Unit,
  onSelectRoutePreset: (AudioOutputRoute, EqPreset) -> Unit,
  onOpenEqualizer: () -> Unit,
  onDismiss: () -> Unit,
  autoPlayOnConnect: Boolean = false,
  onToggleAutoPlayOnConnect: (Boolean) -> Unit = {},
  floatingMiniLyricsEnabled: Boolean = false,
  onToggleFloatingMiniLyrics: (Boolean) -> Unit = {}
) {
  val context = LocalContext.current
  val surfaceColor = MaterialTheme.colorScheme.surface
  val bgColor = MaterialTheme.colorScheme.background
  val isDark = surfaceColor.luminance() < 0.5f
  val isAmoled = isDark && bgColor == Color.Black
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  val sheetFill = when {
    isAmoled -> Color(0xFF070A12)
    isDark -> Color(0xFF0B101B)
    else -> surfaceColor.copy(alpha = 0.98f)
  }
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
  val secondaryText = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
  val cardBg = if (isDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
  val cardBorder = if (isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
  val topBorderBrush = Brush.verticalGradient(
    if (isDark) {
      listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.05f))
    } else {
      listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.08f))
    }
  )
  val onAccentText = if (accentColor.luminance() > 0.55f) Color(0xFF07101C) else Color.White

  LaunchedEffect(Unit) {
    AudioOutputRouter.forceRefresh(context)
  }

  val routeDisplayName = when (outputInfo.route) {
    AudioOutputRoute.BLUETOOTH -> outputInfo.deviceName.ifBlank {
      stringResource(id = R.string.media_output_bluetooth_headphones)
    }
    AudioOutputRoute.HEADPHONES -> outputInfo.deviceName.ifBlank {
      stringResource(id = R.string.media_output_wired_headphones)
    }
    AudioOutputRoute.SPEAKER -> stringResource(id = R.string.media_output_phone_speaker)
  }

  val routeSubtitle = when (outputInfo.route) {
    AudioOutputRoute.BLUETOOTH -> outputInfo.deviceTypeLabel.ifBlank {
      stringResource(id = R.string.audio_route_bluetooth)
    }
    AudioOutputRoute.HEADPHONES -> outputInfo.deviceTypeLabel.ifBlank {
      stringResource(id = R.string.media_output_wired_headphones)
    }
    AudioOutputRoute.SPEAKER -> outputInfo.deviceTypeLabel.ifBlank {
      stringResource(id = R.string.audio_route_speaker)
    }
  }

  val routeIcon = when (outputInfo.route) {
    AudioOutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
    AudioOutputRoute.HEADPHONES -> Icons.Rounded.Headphones
    AudioOutputRoute.SPEAKER -> Icons.Rounded.Speaker
  }

  val activePresetForRoute = remember(outputInfo.route, equalizerState) {
    val presetId = when (outputInfo.route) {
      AudioOutputRoute.BLUETOOTH -> equalizerState.bluetoothEqPresetId
      AudioOutputRoute.HEADPHONES -> equalizerState.headphonesEqPresetId
      AudioOutputRoute.SPEAKER -> equalizerState.speakerEqPresetId
    }
    EqPreset.fromId(presetId)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = primaryText,
    scrimColor = Color.Black.copy(alpha = if (isDark) 0.62f else 0.42f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .clip(sheetShape)
        .background(sheetFill)
        .background(
          Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = if (isDark) 0.22f else 0.10f), Color.Transparent),
            radius = 750f
          )
        )
        .border(1.dp, topBorderBrush, sheetShape)
        .testTag("media_output_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 12.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Drag Handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(secondaryText.copy(alpha = 0.42f))
        )

        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.media_output_title),
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
              ),
              color = primaryText
            )
            Text(
              text = stringResource(id = R.string.media_output_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = secondaryText
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("media_output_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.cd_close_sheet),
              tint = secondaryText
            )
          }
        }

        // Active Output Hero Card
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = accentColor.copy(alpha = if (isDark) 0.16f else 0.10f),
          border = BorderStroke(1.2.dp, accentColor.copy(alpha = if (isDark) 0.65f else 0.42f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = accentColor.copy(alpha = if (isDark) 0.25f else 0.18f),
              border = BorderStroke(1.dp, accentColor.copy(alpha = if (isDark) 0.75f else 0.45f)),
              modifier = Modifier.size(48.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = routeIcon,
                  contentDescription = null,
                  tint = if (isDark) Color.White else accentColor,
                  modifier = Modifier.size(24.dp)
                )
              }
            }

            Column(modifier = Modifier.weight(1f)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = routeDisplayName,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 16.sp
                  ),
                  color = primaryText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f, fill = false)
                )
                Surface(
                  shape = CircleShape,
                  color = if (isDark) accentColor.copy(alpha = 0.32f) else accentColor,
                  border = BorderStroke(1.dp, accentColor.copy(alpha = 0.85f))
                ) {
                  Text(
                    text = stringResource(id = R.string.media_output_active_badge),
                    style = MaterialTheme.typography.labelSmall.copy(
                      fontSize = 10.sp,
                      fontWeight = FontWeight.ExtraBold
                    ),
                    color = if (isDark) Color.White else onAccentText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                  )
                }
              }
              Spacer(modifier = Modifier.height(2.dp))
              Text(
                text = "$routeSubtitle · ${stringResource(id = R.string.media_output_auto_eq_pill, presetDisplayName(activePresetForRoute))}",
                style = MaterialTheme.typography.bodySmall,
                color = secondaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        // Connected Devices List (Bluetooth Headphones, Wired 3.5mm / USB-C Headphones, Phone Speaker)
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          val devicesToShow = if (connectedDevices.isNotEmpty()) {
            connectedDevices
          } else {
            listOf(
              AudioOutputDeviceItem(
                id = -1,
                route = outputInfo.route,
                displayName = routeDisplayName,
                typeSubtitle = routeSubtitle,
                isActive = true
              )
            )
          }

          devicesToShow.forEach { device ->
            val devIcon = when (device.route) {
              AudioOutputRoute.BLUETOOTH -> Icons.Rounded.BluetoothAudio
              AudioOutputRoute.HEADPHONES -> Icons.Rounded.Headphones
              AudioOutputRoute.SPEAKER -> Icons.Rounded.Speaker
            }
            val localizedName = when {
              device.route == AudioOutputRoute.SPEAKER -> stringResource(id = R.string.media_output_phone_speaker)
              device.route == AudioOutputRoute.HEADPHONES &&
                (device.displayName.startsWith("Wired Headphones") || device.displayName.isBlank()) ->
                stringResource(id = R.string.media_output_wired_headphones)
              device.route == AudioOutputRoute.BLUETOOTH &&
                (device.displayName.startsWith("Bluetooth Headphones") || device.displayName.isBlank()) ->
                stringResource(id = R.string.media_output_bluetooth_headphones)
              else -> device.displayName
            }

            Surface(
              onClick = {
                AudioOutputRouter.launchSystemMediaOutputSwitcher(context)
              },
              shape = RoundedCornerShape(18.dp),
              color = if (device.isActive) {
                if (isDark) Color.White.copy(alpha = 0.14f) else accentColor.copy(alpha = 0.08f)
              } else {
                cardBg
              },
              border = BorderStroke(
                1.dp,
                if (device.isActive) accentColor.copy(alpha = 0.55f) else cardBorder
              ),
              modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 56.dp)
                .testTag("media_output_device_${device.route.id}")
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
              ) {
                Icon(
                  imageVector = devIcon,
                  contentDescription = null,
                  tint = if (device.isActive) accentColor else secondaryText,
                  modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = localizedName,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontWeight = if (device.isActive) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = device.typeSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Icon(
                  imageVector = if (device.isActive) Icons.Rounded.CheckCircle else Icons.Rounded.SwapHoriz,
                  contentDescription = null,
                  tint = if (device.isActive) accentColor else secondaryText.copy(alpha = 0.7f),
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }

        // Per-Device Quick Auto-EQ Strip
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = stringResource(id = R.string.audio_pro_auto_bt_title),
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = primaryText
                )
                Text(
                  text = stringResource(id = R.string.audio_pro_auto_bt_sub),
                  style = MaterialTheme.typography.labelSmall,
                  color = secondaryText
                )
              }
              Switch(
                checked = equalizerState.autoSwitchBluetoothEq,
                onCheckedChange = onToggleAutoRouteEq,
                modifier = Modifier.testTag("media_output_auto_eq_switch")
              )
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              EqPreset.selectablePresets.forEach { preset ->
                val selected = activePresetForRoute == preset
                Surface(
                  onClick = { onSelectRoutePreset(outputInfo.route, preset) },
                  shape = CircleShape,
                  color = if (selected) {
                    accentColor.copy(alpha = if (isDark) 0.28f else 0.16f)
                  } else {
                    if (isDark) Color.White.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                  },
                  border = BorderStroke(
                    1.dp,
                    if (selected) accentColor else cardBorder
                  )
                ) {
                  Text(
                    text = presetDisplayName(preset),
                    style = MaterialTheme.typography.labelMedium.copy(
                      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected && !isDark) accentColor else primaryText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                  )
                }
              }
            }
          }
        }

        // Smart Playback & Floating Mini Lyrics Automation Card
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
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
                Icon(
                  imageVector = Icons.Rounded.Headphones,
                  contentDescription = null,
                  tint = accentColor,
                  modifier = Modifier.size(19.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(id = R.string.media_output_auto_play_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = primaryText
                  )
                  Text(
                    text = stringResource(id = R.string.media_output_auto_play_sub),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText
                  )
                }
              }
              Switch(
                checked = autoPlayOnConnect,
                onCheckedChange = onToggleAutoPlayOnConnect,
                modifier = Modifier.testTag("media_output_auto_play_switch")
              )
            }

            HorizontalDivider(color = cardBorder)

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
                Icon(
                  imageVector = Icons.Rounded.Lyrics,
                  contentDescription = null,
                  tint = accentColor,
                  modifier = Modifier.size(19.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = stringResource(id = R.string.floating_lyrics_pip_title),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                    color = primaryText
                  )
                  Text(
                    text = stringResource(id = R.string.floating_lyrics_pip_sub),
                    style = MaterialTheme.typography.labelSmall,
                    color = secondaryText
                  )
                }
              }
              Switch(
                checked = floatingMiniLyricsEnabled,
                onCheckedChange = onToggleFloatingMiniLyrics,
                modifier = Modifier.testTag("media_output_floating_lyrics_switch")
              )
            }
          }
        }

        // Action Buttons: System Output Switcher & Bluetooth Settings + Audio Pro EQ
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Button(
            onClick = {
              AudioOutputRouter.launchSystemMediaOutputSwitcher(context)
            },
            colors = ButtonDefaults.buttonColors(
              containerColor = accentColor,
              contentColor = onAccentText
            ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .weight(1f)
              .defaultMinSize(minHeight = 48.dp)
              .testTag("media_output_system_switcher_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.SpeakerGroup,
              contentDescription = null,
              modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = stringResource(id = R.string.media_output_switch_system),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          OutlinedButton(
            onClick = {
              runCatching {
                context.startActivity(
                  Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                  }
                )
              }
            },
            border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.25f) else cardBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("media_output_bluetooth_settings_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Bluetooth,
              contentDescription = stringResource(id = R.string.media_output_bluetooth_settings),
              modifier = Modifier.size(18.dp)
            )
          }

          OutlinedButton(
            onClick = {
              onDismiss()
              onOpenEqualizer()
            },
            border = BorderStroke(1.dp, if (isDark) Color.White.copy(alpha = 0.25f) else cardBorder),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryText),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("media_output_open_eq_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Equalizer,
              contentDescription = stringResource(id = R.string.eq_title),
              modifier = Modifier.size(18.dp)
            )
          }
        }
      }
    }
  }
}
