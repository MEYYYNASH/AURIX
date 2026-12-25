package com.example.ui.screens.studio

import androidx.compose.runtime.Composable
import com.example.model.Song
import com.example.playback.EqPreset
import com.example.playback.EqualizerUiState
import com.example.ui.screens.EqualizerSheet
import com.example.ui.screens.UpNextQueueSheet

/**
 * Shared Queue Bottom Sheet entry point delegating cleanly to AURIX's drag-to-reorder DJ queue sheet.
 */
@Composable
fun QueueSheet(
  currentSong: Song?,
  queue: List<Song>,
  isPlaying: Boolean,
  reducedMotion: Boolean = false,
  djAutoMixEnabled: Boolean = false,
  beatfadeSeconds: Int = 4,
  bpmMatchPercent: Int = 92,
  onToggleDjAutoMix: (Boolean) -> Unit = {},
  onOptimizeQueueForDj: () -> Unit = {},
  onJumpToIndex: (Int) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (Int) -> Unit,
  onClearUpcoming: () -> Unit,
  onDismiss: () -> Unit
) {
  UpNextQueueSheet(
    currentSong = currentSong,
    queue = queue,
    isPlaying = isPlaying,
    reducedMotion = reducedMotion,
    djAutoMixEnabled = djAutoMixEnabled,
    beatfadeSeconds = beatfadeSeconds,
    bpmMatchPercent = bpmMatchPercent,
    onToggleDjAutoMix = onToggleDjAutoMix,
    onOptimizeQueueForDj = onOptimizeQueueForDj,
    onJumpToIndex = onJumpToIndex,
    onMoveItem = onMoveItem,
    onRemoveItem = onRemoveItem,
    onClearUpcoming = onClearUpcoming,
    onDismiss = onDismiss
  )
}

/**
 * Shared Equalizer Bottom Sheet entry point delegating cleanly to AURIX's hardware 5-band Equalizer sheet.
 */
@Composable
fun EqSheet(
  state: EqualizerUiState,
  onToggleEnabled: (Boolean) -> Unit,
  onSelectPreset: (EqPreset) -> Unit,
  onBandLevelChanged: (Int, Int) -> Unit,
  onBassBoostChanged: (Int) -> Unit,
  onVirtualizerChanged: (Int) -> Unit = {},
  onToggleLoudnessNorm: (Boolean) -> Unit = {},
  onLoudnessTargetGainChanged: (Int) -> Unit = {},
  onReplayGainModeChanged: (com.example.playback.ReplayGainMode) -> Unit = {},
  onReplayGainPreampChanged: (Float) -> Unit = {},
  onReplayGainPreventClippingChanged: (Boolean) -> Unit = {},
  onToggleAutoBtEq: (Boolean) -> Unit = {},
  onSelectRoutePreset: (com.example.playback.AudioOutputRoute, EqPreset) -> Unit = { _, _ -> },
  onEqBandModeChanged: (com.example.playback.EqBandMode) -> Unit = {},
  onSelectAudioFxPreset: (com.example.playback.AudioFxPreset) -> Unit = {},
  onFxSpeedChanged: (Float) -> Unit = {},
  onPitchSemitonesChanged: (Float) -> Unit = {},
  onReverbPresetChanged: (com.example.playback.ReverbPreset) -> Unit = {},
  onReset: () -> Unit,
  onDismiss: () -> Unit
) {
  EqualizerSheet(
    state = state,
    onToggleEnabled = onToggleEnabled,
    onSelectPreset = onSelectPreset,
    onBandLevelChanged = onBandLevelChanged,
    onBassBoostChanged = onBassBoostChanged,
    onVirtualizerChanged = onVirtualizerChanged,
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
    onReset = onReset,
    onDismiss = onDismiss
  )
}
