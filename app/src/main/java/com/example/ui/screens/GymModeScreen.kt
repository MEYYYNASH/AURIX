package com.example.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.model.Song
import com.example.playback.AudioOutputRouteInfo
import com.example.playback.GymEnergyProfile
import com.example.playback.GymPhase
import com.example.playback.GymWorkoutController
import com.example.playback.GymWorkoutUiState
import com.example.playback.InstalledGymAppInfo
import kotlinx.coroutines.delay

/**
 * Full-screen Gym Mode & External Gym App Bridge Dashboard:
 * - Connects AURIX with installed Gym apps (Hevy, Strong, JEFIT, FitNotes, GymRun, Strava, Nike, etc.)
 *   or any custom React Native / Android gym app via Deep Links (`aurix://gym?...`) and
 *   Broadcast Intents (`com.example.aurix.ACTION_GYM_COMMAND`).
 * - Live Set Counter & Rest Interval Timer with Smart Rest Audio Ducking (ducks music to 58% during
 *   rest so gym timers are heard clearly, then swells back to 100% + Sub-Bass EQ boost when the next set begins).
 * - 1-tap "PR / Heavy Drop" power button and Gym Energy EQ Profiles.
 * - Floating Mini Gym HUD option so you can switch right back into your Gym app while keeping your
 *   set/rest timer and audio ducking synchronized.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GymModeScreen(
  gymState: GymWorkoutUiState,
  installedGymApps: List<InstalledGymAppInfo>,
  song: Song?,
  isPlaying: Boolean,
  audioOutputInfo: AudioOutputRouteInfo,
  accentColor: Color,
  onStartWorkout: () -> Unit,
  onStopWorkout: () -> Unit,
  onStartActiveSet: () -> Unit,
  onStartRestInterval: (Int) -> Unit,
  onSkipRestAndStartNextSet: () -> Unit,
  onAdjustRestSeconds: (Int) -> Unit,
  onSelectRestPresetSeconds: (Int) -> Unit,
  onTriggerPrDrop: () -> Unit,
  onSelectEnergyProfile: (GymEnergyProfile) -> Unit,
  onSelectPartnerGymApp: (String, String) -> Unit,
  onSetCustomPartnerPackage: (String) -> Unit,
  onLaunchPartnerGymApp: () -> Unit,
  onToggleAutoDuckDuringRest: (Boolean) -> Unit,
  onToggleAutoEquipGymEq: (Boolean) -> Unit,
  onQuickPlayGymMix: (String) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleFavorite: () -> Unit,
  onClose: () -> Unit
) {
  BackHandler { onClose() }

  val context = LocalContext.current
  val view = LocalView.current
  var showDeveloperBridgeSheet by remember { mutableStateOf(false) }
  var customPkgInput by remember(gymState.customPartnerPackage) {
    mutableStateOf(gymState.customPartnerPackage)
  }

  // Keep screen awake during active gym workout
  DisposableEffect(view, gymState.isSessionActive) {
    val window = (view.context as? Activity)?.window
    if (gymState.isSessionActive) {
      window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
    onDispose {
      window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
  }

  val phaseAccent by animateColorAsState(
    targetValue = when (gymState.phase) {
      GymPhase.PR_ATTEMPT -> Color(0xFFFF3B30)
      GymPhase.REST -> Color(0xFF38BDF8)
      GymPhase.WORK_SET -> Color(0xFF10B981)
      GymPhase.CARDIO -> Color(0xFFF59E0B)
      else -> accentColor
    },
    animationSpec = tween(350),
    label = "gym_phase_accent"
  )

  val infiniteTransition = rememberInfiniteTransition(label = "gym_pulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.14f,
    targetValue = 0.32f,
    animationSpec = infiniteRepeatable(
      animation = tween(1100, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "gym_pulse_alpha"
  )

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF060911))
      .background(
        Brush.radialGradient(
          colors = listOf(
            phaseAccent.copy(alpha = if (gymState.isSessionActive) pulseAlpha else 0.16f),
            Color.Transparent
          ),
          radius = 1100f
        )
      )
      .testTag("gym_mode_screen")
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing),
      contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // 1. Top Header Bar: Gym Mode Badge + Quick Switch to Partner Gym App + Close
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Surface(
              shape = CircleShape,
              color = phaseAccent.copy(alpha = 0.18f),
              border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.45f))
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.FitnessCenter,
                  contentDescription = "Gym Mode",
                  tint = phaseAccent,
                  modifier = Modifier.size(17.dp)
                )
                Text(
                  text = gymState.phase.label,
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                  ),
                  color = Color.White
                )
              }
            }

            if (gymState.isSessionActive) {
              Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.08f)
              ) {
                Text(
                  text = formatGymDuration(gymState.sessionElapsedSeconds),
                  style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                  ),
                  color = Color.White.copy(alpha = 0.88f),
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            IconButton(
              onClick = { showDeveloperBridgeSheet = true },
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
                .testTag("gym_open_bridge_code_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.QrCode2,
                contentDescription = "Connect Custom Gym App Bridge",
                tint = Color.White
              )
            }

            IconButton(
              onClick = onClose,
              modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .testTag("gym_mode_close_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Close Gym Mode",
                tint = Color.White
              )
            }
          }
        }
      }

      // 2. Active Set & Rest Interval Command Center (with Smart Audio Ducking Indicator)
      item {
        Surface(
          shape = RoundedCornerShape(26.dp),
          color = Color(0xFF0E1422).copy(alpha = 0.94f),
          border = BorderStroke(1.2.dp, phaseAccent.copy(alpha = 0.42f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text = if (gymState.isRestTimerRunning) {
                    "REST TIMER • MUSIC DUCKED TO 58%"
                  } else if (gymState.phase == GymPhase.PR_ATTEMPT) {
                    "PR POWER DROP • MAX SUB-BASS +5.5dB"
                  } else {
                    "SET #${gymState.currentSetNumber} • ${gymState.totalSetsCompleted} COMPLETED"
                  },
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.7.sp
                  ),
                  color = phaseAccent
                )
                Text(
                  text = if (gymState.isRestTimerRunning) {
                    formatGymDuration(gymState.restRemainingSeconds)
                  } else if (gymState.isSessionActive) {
                    "Lifting in Progress"
                  } else {
                    "Start Gym Session"
                  },
                  style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = if (gymState.isRestTimerRunning) FontFamily.Monospace else FontFamily.Default
                  ),
                  color = Color.White
                )
              }

              // PR Power Drop Button
              Surface(
                onClick = onTriggerPrDrop,
                shape = RoundedCornerShape(16.dp),
                color = if (gymState.phase == GymPhase.PR_ATTEMPT) {
                  Color(0xFFFF3B30)
                } else {
                  Color(0xFFFF3B30).copy(alpha = 0.16f)
                },
                border = BorderStroke(1.dp, Color(0xFFFF3B30).copy(alpha = 0.65f)),
                modifier = Modifier
                  .defaultMinSize(minHeight = 48.dp)
                  .testTag("gym_pr_drop_button")
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "PR Drop",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                  )
                  Text(
                    text = "PR DROP",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                    color = Color.White
                  )
                }
              }
            }

            // Progress Bar during Rest Timer
            if (gymState.isRestTimerRunning && gymState.restDurationPresetSec > 0) {
              val progress by animateFloatAsState(
                targetValue = (gymState.restRemainingSeconds.toFloat() / gymState.restDurationPresetSec.toFloat())
                  .coerceIn(0f, 1f),
                label = "gym_rest_progress"
              )
              LinearProgressIndicator(
                progress = { progress },
                color = phaseAccent,
                trackColor = Color.White.copy(alpha = 0.12f),
                modifier = Modifier
                  .fillMaxWidth()
                  .height(8.dp)
                  .clip(CircleShape)
              )
            }

            // Rest Timer Duration Presets (45s / 60s / 90s / 120s / 180s)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              listOf(45, 60, 90, 120, 180).forEach { sec ->
                val selected = gymState.restDurationPresetSec == sec
                Surface(
                  onClick = { onSelectRestPresetSeconds(sec) },
                  shape = RoundedCornerShape(12.dp),
                  color = if (selected) phaseAccent.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                  border = BorderStroke(
                    1.dp,
                    if (selected) phaseAccent else Color.White.copy(alpha = 0.12f)
                  ),
                  modifier = Modifier
                    .defaultMinSize(minHeight = 38.dp)
                    .testTag("gym_rest_preset_${sec}")
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                  ) {
                    Text(
                      text = if (sec >= 120) "${sec / 60}m ${sec % 60}s".replace(" 0s", "") else "${sec}s Rest",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = if (selected) Color.White else Color.White.copy(alpha = 0.72f)
                    )
                  }
                }
              }

              if (gymState.isRestTimerRunning) {
                Surface(
                  onClick = { onAdjustRestSeconds(15) },
                  shape = RoundedCornerShape(12.dp),
                  color = Color.White.copy(alpha = 0.10f),
                  modifier = Modifier.defaultMinSize(minHeight = 38.dp)
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                  ) {
                    Text(
                      text = "+15s",
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White
                    )
                  }
                }
              }
            }

            // Primary Set / Rest Action Buttons
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              if (!gymState.isSessionActive) {
                Button(
                  onClick = onStartWorkout,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = phaseAccent,
                    contentColor = Color(0xFF04070D)
                  ),
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("gym_start_session_button")
                ) {
                  Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "START GYM SESSION",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black)
                  )
                }
              } else if (gymState.isRestTimerRunning) {
                Button(
                  onClick = onSkipRestAndStartNextSet,
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF10B981),
                    contentColor = Color(0xFF04070D)
                  ),
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("gym_start_next_set_button")
                ) {
                  Icon(imageVector = Icons.Rounded.FitnessCenter, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "START SET #${gymState.currentSetNumber + 1} NOW (100% VOL)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
                  )
                }
              } else {
                Button(
                  onClick = { onStartRestInterval(gymState.restDurationPresetSec) },
                  colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF38BDF8),
                    contentColor = Color(0xFF04070D)
                  ),
                  shape = RoundedCornerShape(16.dp),
                  modifier = Modifier
                    .weight(1f)
                    .height(54.dp)
                    .testTag("gym_finish_set_start_rest_button")
                ) {
                  Icon(imageVector = Icons.Rounded.Timer, contentDescription = null)
                  Spacer(Modifier.width(8.dp))
                  Text(
                    text = "FINISH SET → REST (${gymState.restDurationPresetSec}s)",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Black)
                  )
                }

                OutlinedButton(
                  onClick = onStopWorkout,
                  shape = RoundedCornerShape(16.dp),
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.24f)),
                  modifier = Modifier
                    .height(54.dp)
                    .testTag("gym_end_session_button")
                ) {
                  Text(
                    text = "END",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                  )
                }
              }
            }
          }
        }
      }

      // 3. Oversized Gym Playback Deck (Sweat-proof 64dp+ touch targets)
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color(0xFF0F1626).copy(alpha = 0.92f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier.size(64.dp)
              ) {
                if (!song?.artworkUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = song?.artworkUrl,
                    contentDescription = song?.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                  )
                } else {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Rounded.MusicNote,
                      contentDescription = null,
                      tint = phaseAccent,
                      modifier = Modifier.size(28.dp)
                    )
                  }
                }
              }

              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Text(
                  text = song?.title ?: "Select a Workout Track or Mix Below",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = song?.artist ?: audioOutputInfo.deviceName.ifBlank { "AURIX Gym Audio Engine" },
                  style = MaterialTheme.typography.bodyMedium,
                  color = Color.White.copy(alpha = 0.72f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }

              IconButton(
                onClick = onToggleFavorite,
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.07f))
              ) {
                Icon(
                  imageVector = if (song?.isFavorite == true) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                  contentDescription = "Favorite Track",
                  tint = if (song?.isFavorite == true) Color(0xFFFF3B5C) else Color.White
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              Surface(
                onClick = onPrevious,
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                  .weight(1f)
                  .height(60.dp)
                  .testTag("gym_prev_track_button")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Previous Track",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                  )
                }
              }

              Surface(
                onClick = onPlayPause,
                shape = RoundedCornerShape(20.dp),
                color = phaseAccent,
                modifier = Modifier
                  .weight(1.4f)
                  .height(64.dp)
                  .testTag("gym_play_pause_button")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    tint = Color(0xFF04070D),
                    modifier = Modifier.size(36.dp)
                  )
                }
              }

              Surface(
                onClick = onNext,
                shape = RoundedCornerShape(18.dp),
                color = Color.White.copy(alpha = 0.08f),
                modifier = Modifier
                  .weight(1f)
                  .height(60.dp)
                  .testTag("gym_next_track_button")
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Next Track",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                  )
                }
              }
            }

            // 1-Tap Instant Gym Mixes (Phonk, Hardstyle, Heavy Hip-Hop, Cardio EDM)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              val quickGymMixes = listOf(
                "Gym Phonk PR Mix" to "Brazilian Phonk Gym Workout Mix",
                "Heavy Lifting Rap" to "Gym Workout Rap Hip Hop Motivation",
                "Hardstyle PR Drop" to "Hardstyle Gym Workout Zyzz Mix",
                "HIIT 150 BPM EDM" to "High Energy Workout EDM 150 BPM"
              )
              quickGymMixes.forEach { (label, query) ->
                Surface(
                  onClick = { onQuickPlayGymMix(query) },
                  shape = CircleShape,
                  color = Color.White.copy(alpha = 0.07f),
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                  modifier = Modifier.defaultMinSize(minHeight = 36.dp)
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LocalFireDepartment,
                      contentDescription = null,
                      tint = phaseAccent,
                      modifier = Modifier.size(15.dp)
                    )
                    Text(
                      text = label,
                      style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White
                    )
                  }
                }
              }
            }
          }
        }
      }

      // 4. Connect to Your Gym App (Companion Launcher + Custom Package / React Native Bridge)
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color(0xFF0E1422).copy(alpha = 0.92f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Connect Your Gym App",
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                  color = Color.White
                )
                Text(
                  text = "Switch between AURIX and your workout tracker in 1 tap or sync set/rest timers automatically.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.68f)
                )
              }

              TextButton(
                onClick = { showDeveloperBridgeSheet = true },
                modifier = Modifier.testTag("gym_api_docs_button")
              ) {
                Text(
                  text = "Bridge API",
                  color = phaseAccent,
                  fontWeight = FontWeight.Bold
                )
              }
            }

            if (gymState.lastExternalEventLabel.isNotBlank()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = phaseAccent.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, phaseAccent.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = null,
                    tint = phaseAccent,
                    modifier = Modifier.size(16.dp)
                  )
                  Text(
                    text = "Live Bridge: ${gymState.lastExternalEventLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                  )
                }
              }
            }

            // Partner Gym App Chips
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              installedGymApps.forEach { app ->
                val isSelected = gymState.selectedPartnerPackage == app.packageName
                Surface(
                  onClick = { onSelectPartnerGymApp(app.packageName, app.name) },
                  shape = RoundedCornerShape(14.dp),
                  color = if (isSelected) phaseAccent.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f),
                  border = BorderStroke(
                    1.dp,
                    if (isSelected) phaseAccent else Color.White.copy(alpha = 0.14f)
                  ),
                  modifier = Modifier
                    .defaultMinSize(minHeight = 44.dp)
                    .testTag("gym_partner_chip_${app.id}")
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                  ) {
                    Icon(
                      imageVector = if (app.isInstalled) Icons.Rounded.CheckCircle else Icons.Rounded.FitnessCenter,
                      contentDescription = null,
                      tint = if (app.isInstalled) Color(0xFF10B981) else Color.White.copy(alpha = 0.6f),
                      modifier = Modifier.size(16.dp)
                    )
                    Column {
                      Text(
                        text = app.name,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                      )
                      Text(
                        text = if (app.isInstalled) "Installed on device" else app.category,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White.copy(alpha = 0.60f)
                      )
                    }
                  }
                }
              }
            }

            // Custom Gym App Package Name Input (for user's own React Native / custom gym app)
            OutlinedTextField(
              value = customPkgInput,
              onValueChange = {
                customPkgInput = it
                onSetCustomPartnerPackage(it)
              },
              label = { Text("Your Custom Gym App Package (e.g. com.mygym.app)") },
              singleLine = true,
              trailingIcon = {
                if (customPkgInput.isNotBlank()) {
                  IconButton(onClick = { onSelectPartnerGymApp(customPkgInput, "My Gym App") }) {
                    Icon(
                      imageVector = Icons.Rounded.Check,
                      contentDescription = "Save Package",
                      tint = phaseAccent
                    )
                  }
                }
              },
              colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = phaseAccent,
                unfocusedBorderColor = Color.White.copy(alpha = 0.22f),
                focusedLabelColor = phaseAccent,
                unfocusedLabelColor = Color.White.copy(alpha = 0.6f)
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("gym_custom_package_input")
            )

            // 1-Tap Launch Partner Gym App Button
            val activePartnerPkg = gymState.selectedPartnerPackage.ifBlank { customPkgInput.trim() }
            val activePartnerLabel = gymState.selectedPartnerName.ifBlank {
              if (activePartnerPkg.isNotBlank()) activePartnerPkg else "Selected Gym App"
            }
            Button(
              onClick = onLaunchPartnerGymApp,
              enabled = activePartnerPkg.isNotBlank(),
              colors = ButtonDefaults.buttonColors(
                containerColor = Color.White.copy(alpha = 0.12f),
                contentColor = Color.White
              ),
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("gym_launch_partner_app_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = phaseAccent,
                modifier = Modifier.size(18.dp)
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = if (activePartnerPkg.isNotBlank()) {
                  "Open $activePartnerLabel & Keep AURIX Gym HUD Active"
                } else {
                  "Select or Enter Your Gym App Above"
                },
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }

      // 5. Gym Audio & EQ Energy Profiles + Smart Ducking Toggles
      item {
        Surface(
          shape = RoundedCornerShape(24.dp),
          color = Color(0xFF0E1422).copy(alpha = 0.92f),
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            Text(
              text = "Workout Audio Engine & EQ Profiles",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White
            )

            GymEnergyProfile.entries.forEach { profile ->
              val selected = gymState.energyProfile == profile
              Surface(
                onClick = { onSelectEnergyProfile(profile) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) phaseAccent.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.05f),
                border = BorderStroke(
                  1.dp,
                  if (selected) phaseAccent else Color.White.copy(alpha = 0.10f)
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("gym_profile_${profile.id}")
              ) {
                Row(
                  modifier = Modifier.padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                      Text(
                        text = profile.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White
                      )
                      Surface(
                        shape = CircleShape,
                        color = phaseAccent.copy(alpha = 0.22f)
                      ) {
                        Text(
                          text = profile.targetBpmRange,
                          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                          color = Color.White,
                          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                      }
                    }
                    Text(
                      text = profile.subtitle,
                      style = MaterialTheme.typography.bodySmall,
                      color = Color.White.copy(alpha = 0.70f)
                    )
                  }

                  RadioButton(
                    selected = selected,
                    onClick = { onSelectEnergyProfile(profile) },
                    colors = RadioButtonDefaults.colors(
                      selectedColor = phaseAccent,
                      unselectedColor = Color.White.copy(alpha = 0.45f)
                    )
                  )
                }
              }
            }

            HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleAutoDuckDuringRest(!gymState.autoDuckMusicDuringRest) }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = "Auto-Duck Music During Rest Timer",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White
                )
                Text(
                  text = "Lowers volume to 58% while resting so you hear your gym app's countdown beeps, then swells to 100% for your next set.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.65f)
                )
              }
              Switch(
                checked = gymState.autoDuckMusicDuringRest,
                onCheckedChange = onToggleAutoDuckDuringRest
              )
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleAutoEquipGymEq(!gymState.autoEquipGymEq) }
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = "Auto-Equip Gym Sub-Bass & Loudness Boost",
                  style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                  color = Color.White
                )
                Text(
                  text = "Automatically activates AURIX 5-band Equalizer & Loudness Enhancer when a workout starts.",
                  style = MaterialTheme.typography.bodySmall,
                  color = Color.White.copy(alpha = 0.65f)
                )
              }
              Switch(
                checked = gymState.autoEquipGymEq,
                onCheckedChange = onToggleAutoEquipGymEq
              )
            }
          }
        }
      }
    }

    // Modal Sheet showing copy-paste React Native / Android Deep Link & Broadcast Bridge snippets
    if (showDeveloperBridgeSheet) {
      GymBridgeIntegrationSheet(
        accentColor = phaseAccent,
        onDismiss = { showDeveloperBridgeSheet = false }
      )
    }
  }
}

/**
 * Compact floating Gym HUD bar displayed above the Mini-Player across AURIX whenever a
 * Gym Workout session is active, so the user can see their live Set/Rest countdown, trigger a PR drop,
 * or jump back to their partner Gym App with a single tap.
 */
@Composable
fun FloatingGymWorkoutHudPill(
  gymState: GymWorkoutUiState,
  accentColor: Color,
  onOpenGymMode: () -> Unit,
  onToggleSetOrRest: () -> Unit,
  onTriggerPrDrop: () -> Unit,
  onLaunchPartnerGymApp: () -> Unit,
  modifier: Modifier = Modifier
) {
  AnimatedVisibility(visible = gymState.isSessionActive, modifier = modifier) {
    val barAccent = when (gymState.phase) {
      GymPhase.PR_ATTEMPT -> Color(0xFFFF3B30)
      GymPhase.REST -> Color(0xFF38BDF8)
      else -> Color(0xFF10B981)
    }
    Surface(
      onClick = onOpenGymMode,
      shape = RoundedCornerShape(20.dp),
      color = Color(0xFF0B111E).copy(alpha = 0.95f),
      border = BorderStroke(1.2.dp, barAccent.copy(alpha = 0.55f)),
      shadowElevation = 10.dp,
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 4.dp)
        .testTag("floating_gym_hud_pill")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f)
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(34.dp)
              .clip(CircleShape)
              .background(barAccent.copy(alpha = 0.20f))
          ) {
            Icon(
              imageVector = if (gymState.isRestTimerRunning) Icons.Rounded.Timer else Icons.Rounded.FitnessCenter,
              contentDescription = null,
              tint = barAccent,
              modifier = Modifier.size(18.dp)
            )
          }

          Column {
            Text(
              text = if (gymState.isRestTimerRunning) {
                "REST ${formatGymDuration(gymState.restRemainingSeconds)} • 58% Vol"
              } else if (gymState.phase == GymPhase.PR_ATTEMPT) {
                "SET #${gymState.currentSetNumber} • PR POWER DROP"
              } else {
                "GYM SET #${gymState.currentSetNumber} • ${formatGymDuration(gymState.sessionElapsedSeconds)}"
              },
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = gymState.energyProfile.title,
              style = MaterialTheme.typography.labelSmall,
              color = barAccent,
              maxLines = 1
            )
          }
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Surface(
            onClick = onToggleSetOrRest,
            shape = RoundedCornerShape(12.dp),
            color = barAccent,
            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
              Text(
                text = if (gymState.isRestTimerRunning) "NEXT SET" else "REST ${gymState.restDurationPresetSec}s",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                color = Color(0xFF04070D)
              )
            }
          }

          Surface(
            onClick = onTriggerPrDrop,
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFFF3B30).copy(alpha = 0.22f),
            border = BorderStroke(1.dp, Color(0xFFFF3B30).copy(alpha = 0.6f)),
            modifier = Modifier.defaultMinSize(minHeight = 36.dp)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
              Text(
                text = "PR",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Black),
                color = Color.White
              )
            }
          }

          if (gymState.selectedPartnerPackage.isNotBlank() || gymState.customPartnerPackage.isNotBlank()) {
            IconButton(
              onClick = onLaunchPartnerGymApp,
              modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = "Switch to Gym App",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GymBridgeIntegrationSheet(
  accentColor: Color,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val rnSnippet = remember {
    """
    // In your React Native / Expo Gym App:
    import { Linking } from 'react-native';

    // 1. Trigger Rest Timer + Auto-Duck AURIX music to 58%:
    Linking.openURL('aurix://gym?cmd=start_rest&rest_sec=90&app=MyGymApp');

    // 2. Start Next Heavy Set (100% Volume + Sub-Bass Boost):
    Linking.openURL('aurix://gym?cmd=start_set&app=MyGymApp');

    // 3. Trigger PR / Max Lift Power Drop (+5.5dB Loudness + Club Bass):
    Linking.openURL('aurix://gym?cmd=pr_drop&app=MyGymApp');
    """.trimIndent()
  }

  val androidBroadcastSnippet = remember {
    """
    // Zero-UI Background Broadcast from Android / Kotlin / Tasker:
    val intent = Intent("com.example.aurix.ACTION_GYM_COMMAND").apply {
      setPackage("com.example")
      putExtra("cmd", "start_rest") // start_set | start_rest | pr_drop | stop_workout
      putExtra("rest_sec", 90)
      putExtra("partner_name", "My Gym App")
    }
    context.sendBroadcast(intent)
    """.trimIndent()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = Color(0xFF0C121E),
    contentColor = Color.White
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp, vertical = 12.dp)
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Text(
        text = "Connect Your React Native or Android Gym App",
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
        color = Color.White
      )
      Text(
        text = "Your gym app can control AURIX's workout phases, rest timer ducking, and PR sub-bass boost automatically using Deep Links or Android Broadcasts:",
        style = MaterialTheme.typography.bodySmall,
        color = Color.White.copy(alpha = 0.74f)
      )

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF060911),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "React Native (`Linking.openURL`)",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = accentColor
            )
            TextButton(
              onClick = {
                copyToClipboard(context, "AURIX RN Gym Bridge", rnSnippet)
              }
            ) {
              Text("Copy RN Code", color = Color.White)
            }
          }
          Text(
            text = rnSnippet,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              lineHeight = 16.sp
            ),
            color = Color.White.copy(alpha = 0.88f)
          )
        }
      }

      Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF060911),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth()
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = "Background Broadcast (`ACTION_GYM_COMMAND`)",
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
              color = accentColor
            )
            TextButton(
              onClick = {
                copyToClipboard(context, "AURIX Android Broadcast", androidBroadcastSnippet)
              }
            ) {
              Text("Copy Kotlin", color = Color.White)
            }
          }
          Text(
            text = androidBroadcastSnippet,
            style = MaterialTheme.typography.bodySmall.copy(
              fontFamily = FontFamily.Monospace,
              fontSize = 11.sp,
              lineHeight = 16.sp
            ),
            color = Color.White.copy(alpha = 0.88f)
          )
        }
      }
    }
  }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
  runCatching {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cm?.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
  }
}

private fun formatGymDuration(totalSeconds: Int): String {
  val clamped = totalSeconds.coerceAtLeast(0)
  val mins = clamped / 60
  val secs = clamped % 60
  return "%02d:%02d".format(mins, secs)
}
