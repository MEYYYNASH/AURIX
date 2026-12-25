package com.example.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import android.media.audiofx.Virtualizer
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.pow
import kotlin.math.roundToInt

enum class EqBandMode(val id: String, val bandCount: Int) {
  FIVE_BAND("5_band", 5),
  TEN_BAND("10_band", 10);

  companion object {
    val FIVE_BAND_DEFAULT_FREQS_HZ = listOf(60, 230, 910, 3600, 14000)
    val TEN_BAND_FREQS_HZ = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
    val TEN_BAND_CUTOFF_HZ = floatArrayOf(
      45f, 90f, 180f, 355f, 710f, 1400f, 2800f, 5600f, 11200f, 20000f
    )

    fun fromId(id: String?): EqBandMode = entries.firstOrNull { it.id == id } ?: FIVE_BAND
  }
}

enum class ReverbPreset(val id: String, val androidPreset: Short) {
  NONE("none", PresetReverb.PRESET_NONE),
  SMALL_ROOM("small_room", PresetReverb.PRESET_SMALLROOM),
  MEDIUM_ROOM("medium_room", PresetReverb.PRESET_MEDIUMROOM),
  LARGE_ROOM("large_room", PresetReverb.PRESET_LARGEROOM),
  MEDIUM_HALL("medium_hall", PresetReverb.PRESET_MEDIUMHALL),
  LARGE_HALL("large_hall", PresetReverb.PRESET_LARGEHALL),
  PLATE("plate", PresetReverb.PRESET_PLATE);

  companion object {
    fun fromId(id: String?): ReverbPreset = entries.firstOrNull { it.id == id } ?: NONE
  }
}

enum class AudioFxPreset(
  val id: String,
  val speed: Float,
  val pitchSemitones: Float,
  val reverb: ReverbPreset
) {
  OFF("off", 1.0f, 0f, ReverbPreset.NONE),
  SLOWED_REVERB("slowed_reverb", 0.85f, -2.5f, ReverbPreset.LARGE_HALL),
  DREAMY_SLOWED("dreamy_slowed", 0.78f, -3.5f, ReverbPreset.PLATE),
  NIGHTCORE("nightcore", 1.22f, 3.0f, ReverbPreset.SMALL_ROOM),
  DEEP_BASS("deep_bass", 0.92f, -1.5f, ReverbPreset.MEDIUM_HALL),
  CUSTOM("custom", 1.0f, 0f, ReverbPreset.NONE);

  companion object {
    val selectablePresets = listOf(OFF, SLOWED_REVERB, DREAMY_SLOWED, NIGHTCORE, DEEP_BASS)

    fun fromId(id: String?): AudioFxPreset = entries.firstOrNull { it.id == id } ?: OFF
  }
}

fun pitchMultiplierFromSemitones(semitones: Float): Float {
  return 2.0.pow(semitones.coerceIn(-12f, 12f) / 12.0).toFloat().coerceIn(0.5f, 2.0f)
}

enum class EqPreset(
  val id: String,
  val normalizedBandsMb: List<Int>,
  val bassBoostStrength: Int,
  val virtualizerStrength: Int = 0
) {
  FLAT("flat", listOf(0, 0, 0, 0, 0), 0, 0),
  BASS_BOOST("bass_boost", listOf(520, 300, 20, -60, 140), 650, 180),
  VOCAL("vocal", listOf(-180, 120, 420, 280, 100), 120, 240),
  POP("pop", listOf(-100, 220, 340, 200, -80), 220, 280),
  ROCK("rock", listOf(420, 200, -140, 260, 460), 360, 320),
  CLUB("club", listOf(560, 360, 80, 300, 480), 780, 460),
  LOFI("lofi", listOf(280, 180, -140, -320, -480), 340, 260),
  ACOUSTIC("acoustic", listOf(180, 60, 220, 340, 260), 160, 380),
  CUSTOM("custom", listOf(0, 0, 0, 0, 0), 0, 0);

  companion object {
    val selectablePresets = listOf(FLAT, BASS_BOOST, VOCAL, POP, ROCK, CLUB, LOFI, ACOUSTIC)

    fun fromId(id: String?): EqPreset {
      return entries.firstOrNull { it.id == id } ?: FLAT
    }
  }
}

data class EqualizerUiState(
  val enabled: Boolean = false,
  val presetId: String = EqPreset.FLAT.id,
  val eqBandMode: EqBandMode = EqBandMode.FIVE_BAND,
  val bandFrequenciesHz: List<Int> = EqBandMode.FIVE_BAND_DEFAULT_FREQS_HZ,
  val bandLevelsMb: List<Int> = listOf(0, 0, 0, 0, 0),
  val minLevelMb: Int = -1500,
  val maxLevelMb: Int = 1500,
  val bassBoostStrength: Int = 0,
  val virtualizerStrength: Int = 0,
  val audioSessionId: Int = 0,
  val hardwareSupported: Boolean = true,
  val tenBandHardwareSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
  val loudnessNormEnabled: Boolean = false,
  val loudnessTargetGainMb: Int = 350,
  val autoSwitchBluetoothEq: Boolean = false,
  val activeOutputRoute: AudioOutputRoute = AudioOutputRoute.SPEAKER,
  val activeOutputName: String = "",
  val bluetoothEqPresetId: String = EqPreset.BASS_BOOST.id,
  val headphonesEqPresetId: String = EqPreset.POP.id,
  val speakerEqPresetId: String = EqPreset.VOCAL.id,
  val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
  val replayGainPreampDb: Float = 0f,
  val replayGainPreventClipping: Boolean = true,
  val activeReplayGainDb: Float = 0f,
  val activeReplayGainVolume: Float = 1f,
  val activeReplayGainClipProtected: Boolean = false,
  val audioFxPreset: AudioFxPreset = AudioFxPreset.OFF,
  val fxSpeed: Float = 1.0f,
  val pitchSemitones: Float = 0f,
  val reverbPreset: ReverbPreset = ReverbPreset.NONE
) {
  val pitchMultiplier: Float
    get() = pitchMultiplierFromSemitones(pitchSemitones)

  val isAudioFxActive: Boolean
    get() = audioFxPreset != AudioFxPreset.OFF ||
      kotlin.math.abs(fxSpeed - 1.0f) > 0.01f ||
      kotlin.math.abs(pitchSemitones) > 0.05f ||
      reverbPreset != ReverbPreset.NONE
}

object AudioEqualizerController {
  private val lock = Any()
  private var equalizer: Equalizer? = null
  private var dynamicsProcessing: DynamicsProcessing? = null
  private var bassBoost: BassBoost? = null
  private var virtualizer: Virtualizer? = null
  private var presetReverb: PresetReverb? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var currentSessionId: Int = 0
  private var currentTrackIsLocal: Boolean = false
  private var currentTrackSong: com.example.model.Song? = null
  private var hardwareFiveBandFreqs: List<Int> = EqBandMode.FIVE_BAND_DEFAULT_FREQS_HZ

  private val _state = MutableStateFlow(EqualizerUiState())
  val state: StateFlow<EqualizerUiState> = _state.asStateFlow()

  private val _targetPlayerVolume = MutableStateFlow(1f)
  val targetPlayerVolume: StateFlow<Float> = _targetPlayerVolume.asStateFlow()

  private val _targetPlaybackParams = MutableStateFlow(1.0f to 1.0f)
  val targetPlaybackParams: StateFlow<Pair<Float, Float>> = _targetPlaybackParams.asStateFlow()

  fun restoreSettings(
    enabled: Boolean,
    presetId: String,
    bandLevelsMb: List<Int>,
    bassBoostStrength: Int,
    virtualizerStrength: Int = 0,
    bandMode: EqBandMode? = null
  ) {
    synchronized(lock) {
      val current = _state.value
      val resolvedMode = bandMode ?: if (bandLevelsMb.size == 10) EqBandMode.TEN_BAND else current.eqBandMode
      val freqs = frequenciesForModeLocked(resolvedMode)
      val count = freqs.size.coerceAtLeast(1)
      val sanitizedLevels = if (bandLevelsMb.size == count) {
        bandLevelsMb.map { it.coerceIn(current.minLevelMb, current.maxLevelMb) }
      } else if (bandLevelsMb.isNotEmpty()) {
        resampleLevels(bandLevelsMb, count, current.minLevelMb, current.maxLevelMb)
      } else {
        val preset = EqPreset.fromId(presetId)
        resampleLevels(preset.normalizedBandsMb, count, current.minLevelMb, current.maxLevelMb)
      }
      _state.value = current.copy(
        enabled = enabled,
        presetId = EqPreset.fromId(presetId).id,
        eqBandMode = resolvedMode,
        bandFrequenciesHz = freqs,
        bandLevelsMb = sanitizedLevels,
        bassBoostStrength = bassBoostStrength.coerceIn(0, 1000),
        virtualizerStrength = virtualizerStrength.coerceIn(0, 1000)
      )
      applyToHardwareLocked()
    }
  }

  fun restoreAudioFxSettings(
    eqBandMode: EqBandMode,
    audioFxPreset: AudioFxPreset,
    fxSpeed: Float,
    pitchSemitones: Float,
    reverbPreset: ReverbPreset
  ) {
    synchronized(lock) {
      val current = _state.value
      val targetFreqs = frequenciesForModeLocked(eqBandMode)
      val resampledLevels = resampleLevels(
        source = current.bandLevelsMb,
        targetCount = targetFreqs.size,
        minMb = current.minLevelMb,
        maxMb = current.maxLevelMb
      )
      val clampedSpeed = fxSpeed.coerceIn(0.5f, 2.0f)
      val clampedPitch = pitchSemitones.coerceIn(-12f, 12f)
      _state.value = current.copy(
        eqBandMode = eqBandMode,
        bandFrequenciesHz = targetFreqs,
        bandLevelsMb = resampledLevels,
        audioFxPreset = audioFxPreset,
        fxSpeed = clampedSpeed,
        pitchSemitones = clampedPitch,
        reverbPreset = reverbPreset
      )
      publishPlaybackParamsLocked()
      applyToHardwareLocked()
    }
  }

  fun attachAudioSession(sessionId: Int) {
    if (sessionId <= 0) return
    synchronized(lock) {
      if (sessionId == currentSessionId && equalizer != null) {
        applyToHardwareLocked()
        return
      }
      releaseHardwareLocked()
      currentSessionId = sessionId

      var supported = false
      var tenBandSupported = false
      var minMb = -1500
      var maxMb = 1500
      val freqs = mutableListOf<Int>()

      runCatching {
        val eq = Equalizer(0, sessionId)
        val numBands = eq.numberOfBands.toInt().coerceIn(1, 10)
        val range = eq.bandLevelRange
        minMb = range[0].toInt()
        maxMb = range[1].toInt()
        for (i in 0 until numBands) {
          freqs.add((eq.getCenterFreq(i.toShort()) / 1000).coerceAtLeast(20))
        }
        equalizer = eq
        supported = true
      }

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        runCatching {
          val cfg = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            1,
            true,
            EqBandMode.TEN_BAND.bandCount,
            false,
            0,
            false,
            0,
            false
          ).build()
          val dp = DynamicsProcessing(0, sessionId, cfg)
          val preEq = DynamicsProcessing.Eq(true, true, EqBandMode.TEN_BAND.bandCount)
          for (i in 0 until EqBandMode.TEN_BAND.bandCount) {
            preEq.getBand(i).apply {
              isEnabled = true
              cutoffFrequency = EqBandMode.TEN_BAND_CUTOFF_HZ[i]
              gain = 0f
            }
          }
          dp.setPreEqAllChannelsTo(preEq)
          dynamicsProcessing = dp
          tenBandSupported = true
          supported = true
        }
      }

      runCatching {
        bassBoost = BassBoost(0, sessionId)
      }

      runCatching {
        @Suppress("DEPRECATION")
        virtualizer = Virtualizer(0, sessionId)
      }

      runCatching {
        presetReverb = PresetReverb(0, sessionId)
      }

      runCatching {
        loudnessEnhancer = LoudnessEnhancer(sessionId)
      }

      if (freqs.isNotEmpty()) {
        hardwareFiveBandFreqs = freqs
      }

      val prev = _state.value
      val resolvedFreqs = frequenciesForModeLocked(prev.eqBandMode)
      val resolvedLevels = resampleLevels(prev.bandLevelsMb, resolvedFreqs.size, minMb, maxMb)

      _state.value = prev.copy(
        bandFrequenciesHz = resolvedFreqs,
        bandLevelsMb = resolvedLevels,
        minLevelMb = minMb,
        maxLevelMb = maxMb,
        audioSessionId = sessionId,
        hardwareSupported = supported,
        tenBandHardwareSupported = tenBandSupported || Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
      )
      applyToHardwareLocked()
    }
  }

  fun releaseSession() {
    synchronized(lock) {
      releaseHardwareLocked()
      currentSessionId = 0
      _state.update { it.copy(audioSessionId = 0) }
    }
  }

  fun setEnabled(enabled: Boolean): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(enabled = enabled) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setEqBandMode(mode: EqBandMode): EqualizerUiState {
    synchronized(lock) {
      val current = _state.value
      if (current.eqBandMode == mode && current.bandFrequenciesHz.size == mode.bandCount) {
        return current
      }
      val nextFreqs = frequenciesForModeLocked(mode)
      val nextLevels = resampleLevels(
        source = current.bandLevelsMb,
        targetCount = nextFreqs.size,
        minMb = current.minLevelMb,
        maxMb = current.maxLevelMb
      )
      _state.update {
        it.copy(
          eqBandMode = mode,
          bandFrequenciesHz = nextFreqs,
          bandLevelsMb = nextLevels
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun selectAudioFxPreset(preset: AudioFxPreset): EqualizerUiState {
    synchronized(lock) {
      _state.update {
        it.copy(
          audioFxPreset = preset,
          fxSpeed = preset.speed,
          pitchSemitones = preset.pitchSemitones,
          reverbPreset = preset.reverb
        )
      }
      publishPlaybackParamsLocked()
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setFxSpeed(speed: Float): EqualizerUiState {
    synchronized(lock) {
      val clamped = (speed.coerceIn(0.5f, 2.0f) * 100f).roundToInt() / 100f
      _state.update { current ->
        val nextPreset = if (
          kotlin.math.abs(clamped - 1.0f) < 0.01f &&
          kotlin.math.abs(current.pitchSemitones) < 0.05f &&
          current.reverbPreset == ReverbPreset.NONE
        ) AudioFxPreset.OFF else AudioFxPreset.CUSTOM
        current.copy(
          fxSpeed = clamped,
          audioFxPreset = nextPreset
        )
      }
      publishPlaybackParamsLocked()
      return _state.value
    }
  }

  fun setPitchSemitones(semitones: Float): EqualizerUiState {
    synchronized(lock) {
      val clamped = (semitones.coerceIn(-12f, 12f) * 2f).roundToInt() / 2f
      _state.update { current ->
        val nextPreset = if (
          kotlin.math.abs(current.fxSpeed - 1.0f) < 0.01f &&
          kotlin.math.abs(clamped) < 0.05f &&
          current.reverbPreset == ReverbPreset.NONE
        ) AudioFxPreset.OFF else AudioFxPreset.CUSTOM
        current.copy(
          pitchSemitones = clamped,
          audioFxPreset = nextPreset
        )
      }
      publishPlaybackParamsLocked()
      return _state.value
    }
  }

  fun setReverbPreset(reverb: ReverbPreset): EqualizerUiState {
    synchronized(lock) {
      _state.update { current ->
        val nextPreset = if (
          kotlin.math.abs(current.fxSpeed - 1.0f) < 0.01f &&
          kotlin.math.abs(current.pitchSemitones) < 0.05f &&
          reverb == ReverbPreset.NONE
        ) AudioFxPreset.OFF else AudioFxPreset.CUSTOM
        current.copy(
          reverbPreset = reverb,
          audioFxPreset = nextPreset
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun selectPreset(preset: EqPreset): EqualizerUiState {
    synchronized(lock) {
      val current = _state.value
      val targetLevels = resampleLevels(
        source = preset.normalizedBandsMb,
        targetCount = current.bandFrequenciesHz.size,
        minMb = current.minLevelMb,
        maxMb = current.maxLevelMb
      )
      _state.update {
        it.copy(
          enabled = if (preset != EqPreset.FLAT) true else it.enabled,
          presetId = preset.id,
          bandLevelsMb = targetLevels,
          bassBoostStrength = preset.bassBoostStrength.coerceIn(0, 1000),
          virtualizerStrength = preset.virtualizerStrength.coerceIn(0, 1000)
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setBandLevel(bandIndex: Int, levelMb: Int): EqualizerUiState {
    synchronized(lock) {
      val current = _state.value
      if (bandIndex !in current.bandLevelsMb.indices) return current
      val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
      val nextBands = current.bandLevelsMb.toMutableList().apply {
        this[bandIndex] = clamped
      }
      _state.update {
        it.copy(
          enabled = true,
          presetId = EqPreset.CUSTOM.id,
          bandLevelsMb = nextBands
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setBassBoostStrength(strength: Int): EqualizerUiState {
    synchronized(lock) {
      val clamped = strength.coerceIn(0, 1000)
      _state.update {
        it.copy(
          enabled = if (clamped > 0) true else it.enabled,
          presetId = EqPreset.CUSTOM.id,
          bassBoostStrength = clamped
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setVirtualizerStrength(strength: Int): EqualizerUiState {
    synchronized(lock) {
      val clamped = strength.coerceIn(0, 1000)
      _state.update {
        it.copy(
          enabled = if (clamped > 0) true else it.enabled,
          presetId = EqPreset.CUSTOM.id,
          virtualizerStrength = clamped
        )
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun reset(): EqualizerUiState {
    synchronized(lock) {
      val current = _state.value
      _state.update {
        it.copy(
          enabled = false,
          presetId = EqPreset.FLAT.id,
          bandLevelsMb = List(current.bandFrequenciesHz.size) { 0 },
          bassBoostStrength = 0,
          virtualizerStrength = 0,
          audioFxPreset = AudioFxPreset.OFF,
          fxSpeed = 1.0f,
          pitchSemitones = 0f,
          reverbPreset = ReverbPreset.NONE
        )
      }
      publishPlaybackParamsLocked()
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun restoreAudioProSettings(
    loudnessNormEnabled: Boolean,
    loudnessTargetGainMb: Int,
    autoSwitchBluetoothEq: Boolean,
    bluetoothEqPresetId: String,
    headphonesEqPresetId: String,
    speakerEqPresetId: String,
    replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    replayGainPreampDb: Float = 0f,
    replayGainPreventClipping: Boolean = true
  ) {
    synchronized(lock) {
      _state.update {
        it.copy(
          loudnessNormEnabled = loudnessNormEnabled,
          loudnessTargetGainMb = loudnessTargetGainMb.coerceIn(0, 900),
          autoSwitchBluetoothEq = autoSwitchBluetoothEq,
          bluetoothEqPresetId = EqPreset.fromId(bluetoothEqPresetId).id,
          headphonesEqPresetId = EqPreset.fromId(headphonesEqPresetId).id,
          speakerEqPresetId = EqPreset.fromId(speakerEqPresetId).id,
          replayGainMode = replayGainMode,
          replayGainPreampDb = replayGainPreampDb.coerceIn(-12f, 12f),
          replayGainPreventClipping = replayGainPreventClipping
        )
      }
      if (autoSwitchBluetoothEq) {
        applyRoutePresetLocked(_state.value.activeOutputRoute)
      }
      applyToHardwareLocked()
    }
  }

  fun setLoudnessNormEnabled(enabled: Boolean): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(loudnessNormEnabled = enabled) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setLoudnessTargetGainMb(gainMb: Int): EqualizerUiState {
    synchronized(lock) {
      val clamped = gainMb.coerceIn(0, 900)
      _state.update { it.copy(loudnessTargetGainMb = clamped, loudnessNormEnabled = if (clamped > 0) true else it.loudnessNormEnabled) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setAutoSwitchBluetoothEq(enabled: Boolean): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(autoSwitchBluetoothEq = enabled) }
      if (enabled) {
        applyRoutePresetLocked(_state.value.activeOutputRoute)
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setRoutePreset(route: AudioOutputRoute, preset: EqPreset): EqualizerUiState {
    synchronized(lock) {
      _state.update {
        when (route) {
          AudioOutputRoute.BLUETOOTH -> it.copy(bluetoothEqPresetId = preset.id)
          AudioOutputRoute.HEADPHONES -> it.copy(headphonesEqPresetId = preset.id)
          AudioOutputRoute.SPEAKER -> it.copy(speakerEqPresetId = preset.id)
        }
      }
      if (_state.value.autoSwitchBluetoothEq && _state.value.activeOutputRoute == route) {
        applyRoutePresetLocked(route)
      }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun onAudioOutputRouteChanged(info: AudioOutputRouteInfo): EqualizerUiState {
    synchronized(lock) {
      _state.update {
        it.copy(
          activeOutputRoute = info.route,
          activeOutputName = info.deviceName
        )
      }
      if (_state.value.autoSwitchBluetoothEq) {
        applyRoutePresetLocked(info.route)
        applyToHardwareLocked()
      }
      return _state.value
    }
  }

  fun setReplayGainMode(mode: ReplayGainMode): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(replayGainMode = mode) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setReplayGainPreampDb(preampDb: Float): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(replayGainPreampDb = preampDb.coerceIn(-12f, 12f)) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun setReplayGainPreventClipping(preventClipping: Boolean): EqualizerUiState {
    synchronized(lock) {
      _state.update { it.copy(replayGainPreventClipping = preventClipping) }
      applyToHardwareLocked()
      return _state.value
    }
  }

  fun applyTrackLoudnessCompensation(isLocalFile: Boolean, song: com.example.model.Song? = null) {
    synchronized(lock) {
      currentTrackIsLocal = isLocalFile
      if (song != null) {
        currentTrackSong = song
      }
      applyToHardwareLocked()
    }
  }

  private fun frequenciesForModeLocked(mode: EqBandMode): List<Int> {
    return when (mode) {
      EqBandMode.TEN_BAND -> EqBandMode.TEN_BAND_FREQS_HZ
      EqBandMode.FIVE_BAND -> hardwareFiveBandFreqs.ifEmpty { EqBandMode.FIVE_BAND_DEFAULT_FREQS_HZ }
    }
  }

  private fun publishPlaybackParamsLocked() {
    val st = _state.value
    _targetPlaybackParams.value = st.fxSpeed to st.pitchMultiplier
  }

  private fun applyRoutePresetLocked(route: AudioOutputRoute) {
    val current = _state.value
    val presetId = when (route) {
      AudioOutputRoute.BLUETOOTH -> current.bluetoothEqPresetId
      AudioOutputRoute.HEADPHONES -> current.headphonesEqPresetId
      AudioOutputRoute.SPEAKER -> current.speakerEqPresetId
    }
    val preset = EqPreset.fromId(presetId)
    val targetLevels = resampleLevels(
      source = preset.normalizedBandsMb,
      targetCount = current.bandFrequenciesHz.size,
      minMb = current.minLevelMb,
      maxMb = current.maxLevelMb
    )
    _state.update {
      it.copy(
        enabled = true,
        presetId = preset.id,
        bandLevelsMb = targetLevels,
        bassBoostStrength = preset.bassBoostStrength.coerceIn(0, 1000),
        virtualizerStrength = preset.virtualizerStrength.coerceIn(0, 1000)
      )
    }
  }

  private fun applyToHardwareLocked() {
    val st = _state.value
    var handledByTenBandDp = false

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && st.eqBandMode == EqBandMode.TEN_BAND) {
      runCatching {
        dynamicsProcessing?.let { dp ->
          val tenLevels = resampleLevels(st.bandLevelsMb, EqBandMode.TEN_BAND.bandCount, st.minLevelMb, st.maxLevelMb)
          val preEq = DynamicsProcessing.Eq(true, st.enabled, EqBandMode.TEN_BAND.bandCount)
          for (i in 0 until EqBandMode.TEN_BAND.bandCount) {
            preEq.getBand(i).apply {
              isEnabled = st.enabled
              cutoffFrequency = EqBandMode.TEN_BAND_CUTOFF_HZ[i]
              gain = (tenLevels[i] / 100f).coerceIn(-15f, 15f)
            }
          }
          dp.setPreEqAllChannelsTo(preEq)
          dp.enabled = st.enabled
          handledByTenBandDp = true
        }
      }
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching {
        dynamicsProcessing?.enabled = false
      }
    }

    runCatching {
      equalizer?.let { eq ->
        if (handledByTenBandDp) {
          eq.enabled = false
        } else {
          val count = eq.numberOfBands.toInt()
          val mappedLevels = resampleLevels(st.bandLevelsMb, count, st.minLevelMb, st.maxLevelMb)
          for (i in 0 until count) {
            val level = mappedLevels.getOrElse(i) { 0 }.coerceIn(st.minLevelMb, st.maxLevelMb)
            eq.setBandLevel(i.toShort(), level.toShort())
          }
          eq.enabled = st.enabled
        }
      }
    }

    runCatching {
      bassBoost?.let { bb ->
        if (bb.strengthSupported) {
          bb.setStrength(st.bassBoostStrength.coerceIn(0, 1000).toShort())
        }
        bb.enabled = st.enabled && st.bassBoostStrength > 0
      }
    }
    runCatching {
      @Suppress("DEPRECATION")
      virtualizer?.let { virt ->
        if (virt.strengthSupported) {
          virt.setStrength(st.virtualizerStrength.coerceIn(0, 1000).toShort())
        }
        virt.enabled = st.enabled && st.virtualizerStrength > 0
      }
    }
    runCatching {
      presetReverb?.let { rev ->
        rev.preset = st.reverbPreset.androidPreset
        rev.enabled = st.reverbPreset != ReverbPreset.NONE
      }
    }
    val rgAdj = ReplayGainEngine.computeAdjustment(
      song = currentTrackSong,
      settings = ReplayGainSettings(
        mode = st.replayGainMode,
        preampDb = st.replayGainPreampDb,
        preventClipping = st.replayGainPreventClipping
      ),
      isLocalFile = currentTrackIsLocal
    )
    _targetPlayerVolume.value = rgAdj.playerVolume
    if (
      st.activeReplayGainDb != rgAdj.appliedDb ||
      st.activeReplayGainVolume != rgAdj.playerVolume ||
      st.activeReplayGainClipProtected != rgAdj.clippingProtected
    ) {
      _state.update {
        it.copy(
          activeReplayGainDb = rgAdj.appliedDb,
          activeReplayGainVolume = rgAdj.playerVolume,
          activeReplayGainClipProtected = rgAdj.clippingProtected
        )
      }
    }

    runCatching {
      loudnessEnhancer?.let { le ->
        // Combine ReplayGain positive headroom boost with optional Loudness Normalization gain.
        val sourceDelta = if (currentTrackIsLocal) 100 else 0
        val manualGain = if (st.loudnessNormEnabled) {
          (st.loudnessTargetGainMb + sourceDelta).coerceIn(0, 1000)
        } else {
          0
        }
        val effectiveGain = (manualGain + rgAdj.boosterGainMb).coerceIn(0, 1200)
        le.setTargetGain(effectiveGain)
        le.enabled = effectiveGain > 0
      }
    }
  }

  private fun releaseHardwareLocked() {
    runCatching { equalizer?.release() }
    equalizer = null
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
      runCatching { dynamicsProcessing?.release() }
      dynamicsProcessing = null
    }
    runCatching { bassBoost?.release() }
    bassBoost = null
    runCatching {
      @Suppress("DEPRECATION")
      virtualizer?.release()
    }
    virtualizer = null
    runCatching { presetReverb?.release() }
    presetReverb = null
    runCatching { loudnessEnhancer?.release() }
    loudnessEnhancer = null
  }

  internal fun resampleLevels(
    source: List<Int>,
    targetCount: Int,
    minMb: Int,
    maxMb: Int
  ): List<Int> {
    if (targetCount <= 0) return emptyList()
    if (source.isEmpty()) return List(targetCount) { 0 }
    if (source.size == targetCount) {
      return source.map { it.coerceIn(minMb, maxMb) }
    }
    if (targetCount == 1) {
      return listOf(source[source.size / 2].coerceIn(minMb, maxMb))
    }
    return List(targetCount) { idx ->
      val ratio = idx.toFloat() / (targetCount - 1).toFloat()
      val srcPos = ratio * (source.size - 1)
      val low = srcPos.toInt().coerceIn(0, source.lastIndex)
      val high = (low + 1).coerceIn(0, source.lastIndex)
      val frac = srcPos - low
      val interpolated = (source[low] + (source[high] - source[low]) * frac).roundToInt()
      interpolated.coerceIn(minMb, maxMb)
    }
  }
}
