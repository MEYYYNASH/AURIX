package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.playback.AudioFxPreset
import com.example.playback.EqualizerUiState
import com.example.playback.ReverbPreset
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun AudioFxSoundPanel(
  state: EqualizerUiState,
  accent: Color,
  isDark: Boolean,
  glassPanelFill: Color,
  glassPanelBorder: Color,
  onSelectAudioFxPreset: (AudioFxPreset) -> Unit,
  onFxSpeedChanged: (Float) -> Unit,
  onPitchSemitonesChanged: (Float) -> Unit,
  onReverbPresetChanged: (ReverbPreset) -> Unit
) {
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(20.dp))
      .background(glassPanelFill)
      .border(1.dp, glassPanelBorder, RoundedCornerShape(20.dp))
      .padding(14.dp)
      .testTag("audio_fx_sound_panel"),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    // Section Header
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.weight(1f)
      ) {
        Icon(
          imageVector = Icons.Rounded.AutoAwesome,
          contentDescription = null,
          tint = if (state.isAudioFxActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp)
        )
        Column {
          Text(
            text = stringResource(id = R.string.audio_fx_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = stringResource(id = R.string.audio_fx_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
      if (state.isAudioFxActive) {
        Surface(
          onClick = { onSelectAudioFxPreset(AudioFxPreset.OFF) },
          shape = CircleShape,
          color = accent.copy(alpha = 0.16f),
          border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
          modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .testTag("audio_fx_reset_pill")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(
              text = stringResource(id = R.string.eq_reset),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = accent
            )
          }
        }
      }
    }

    // One-Tap Slowed+Reverb / Nightcore FX Presets
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      val presets = if (state.audioFxPreset == AudioFxPreset.CUSTOM) {
        AudioFxPreset.selectablePresets + AudioFxPreset.CUSTOM
      } else {
        AudioFxPreset.selectablePresets
      }
      presets.forEach { preset ->
        val selected = state.audioFxPreset == preset
        val bg by animateColorAsState(
          targetValue = when {
            selected -> accent.copy(alpha = if (isDark) 0.25f else 0.15f)
            isDark -> Color.White.copy(alpha = 0.06f)
            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
          },
          animationSpec = tween(180),
          label = "fx_preset_bg"
        )
        Surface(
          onClick = { if (preset != AudioFxPreset.CUSTOM) onSelectAudioFxPreset(preset) },
          enabled = preset != AudioFxPreset.CUSTOM,
          shape = CircleShape,
          color = bg,
          border = BorderStroke(
            1.dp,
            if (selected) accent.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
          ),
          modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .testTag("fx_preset_${preset.id}")
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
            Text(
              text = audioFxPresetLabel(preset),
              style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
              ),
              color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1
            )
          }
        }
      }
    }

    // Pitch Shift Slider (-12..+12 semitones)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = null,
            tint = if (kotlin.math.abs(state.pitchSemitones) > 0.05f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = stringResource(id = R.string.audio_fx_pitch),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        val sign = if (state.pitchSemitones > 0.05f) "+" else ""
        Text(
          text = "$sign${String.format(Locale.US, "%.1f", state.pitchSemitones)} st",
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (kotlin.math.abs(state.pitchSemitones) > 0.05f) accent else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Slider(
        value = state.pitchSemitones,
        onValueChange = { raw ->
          val snapped = (raw * 2f).roundToInt() / 2f
          onPitchSemitonesChanged(snapped.coerceIn(-12f, 12f))
        },
        valueRange = -12f..12f,
        colors = SliderDefaults.colors(
          thumbColor = if (kotlin.math.abs(state.pitchSemitones) > 0.05f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
          activeTrackColor = accent,
          inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("fx_pitch_slider")
      )
    }

    // Speed Slider (0.50x..2.00x)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = if (kotlin.math.abs(state.fxSpeed - 1.0f) > 0.01f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = stringResource(id = R.string.audio_fx_speed),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
          )
        }
        Text(
          text = String.format(Locale.US, "%.2fx", state.fxSpeed),
          style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
          color = if (kotlin.math.abs(state.fxSpeed - 1.0f) > 0.01f) accent else MaterialTheme.colorScheme.onSurfaceVariant
        )
      }
      Slider(
        value = state.fxSpeed,
        onValueChange = { raw ->
          val snapped = (raw * 20f).roundToInt() / 20f
          onFxSpeedChanged(snapped.coerceIn(0.5f, 2.0f))
        },
        valueRange = 0.5f..2.0f,
        colors = SliderDefaults.colors(
          thumbColor = if (kotlin.math.abs(state.fxSpeed - 1.0f) > 0.01f) accent else MaterialTheme.colorScheme.onSurfaceVariant,
          activeTrackColor = accent,
          inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("fx_speed_slider")
      )
    }

    // Reverb Space Selector
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Waves,
          contentDescription = null,
          tint = if (state.reverbPreset != ReverbPreset.NONE) accent else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(17.dp)
        )
        Text(
          text = stringResource(id = R.string.audio_fx_reverb),
          style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface
        )
      }
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        ReverbPreset.entries.forEach { reverb ->
          val selected = state.reverbPreset == reverb
          Surface(
            onClick = { onReverbPresetChanged(reverb) },
            shape = CircleShape,
            color = if (selected) accent.copy(alpha = if (isDark) 0.24f else 0.14f) else Color.White.copy(alpha = if (isDark) 0.05f else 0.55f),
            border = BorderStroke(
              1.dp,
              if (selected) accent.copy(alpha = 0.65f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f)
            ),
            modifier = Modifier
              .defaultMinSize(minHeight = 48.dp)
              .testTag("fx_reverb_${reverb.id}")
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
              Text(
                text = reverbPresetLabel(reverb),
                style = MaterialTheme.typography.labelMedium.copy(
                  fontSize = 12.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun audioFxPresetLabel(preset: AudioFxPreset): String {
  val resId = when (preset) {
    AudioFxPreset.OFF -> R.string.audio_fx_preset_off
    AudioFxPreset.SLOWED_REVERB -> R.string.audio_fx_preset_slowed_reverb
    AudioFxPreset.DREAMY_SLOWED -> R.string.audio_fx_preset_dreamy
    AudioFxPreset.NIGHTCORE -> R.string.audio_fx_preset_nightcore
    AudioFxPreset.DEEP_BASS -> R.string.audio_fx_preset_deep_bass
    AudioFxPreset.CUSTOM -> R.string.eq_preset_custom
  }
  return stringResource(id = resId)
}

@Composable
private fun reverbPresetLabel(reverb: ReverbPreset): String {
  val resId = when (reverb) {
    ReverbPreset.NONE -> R.string.audio_fx_reverb_none
    ReverbPreset.SMALL_ROOM -> R.string.audio_fx_reverb_small_room
    ReverbPreset.MEDIUM_ROOM -> R.string.audio_fx_reverb_medium_room
    ReverbPreset.LARGE_ROOM -> R.string.audio_fx_reverb_large_room
    ReverbPreset.MEDIUM_HALL -> R.string.audio_fx_reverb_medium_hall
    ReverbPreset.LARGE_HALL -> R.string.audio_fx_reverb_large_hall
    ReverbPreset.PLATE -> R.string.audio_fx_reverb_plate
  }
  return stringResource(id = resId)
}
