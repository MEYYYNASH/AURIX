package com.example.playback

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Phases of an active Gym Workout session inside AURIX or synchronized from an external
 * Gym App via Deep Links (`aurix://gym?...`) or Broadcast Intents (`com.example.aurix.ACTION_GYM_COMMAND`).
 */
enum class GymPhase(val id: String, val label: String) {
  IDLE("idle", "READY TO LIFT"),
  WARMUP("warmup", "WARM-UP"),
  WORK_SET("work_set", "ACTIVE SET"),
  REST("rest", "REST INTERVAL"),
  PR_ATTEMPT("pr_attempt", "PR / HEAVY LIFT"),
  CARDIO("cardio", "HIIT / CARDIO")
}

/**
 * Curated Workout Audio & Tempo profiles that dynamically tune AURIX's 5-band Equalizer,
 * Bass Boost, Virtualizer, Loudness Enhancer, and Tempo (Playback Speed).
 */
enum class GymEnergyProfile(
  val id: String,
  val title: String,
  val subtitle: String,
  val targetBpmRange: String,
  val eqPreset: EqPreset,
  val bassBoostOverride: Int,
  val loudnessGainMb: Int,
  val recommendedSpeed: Float
) {
  HEAVY_LIFT(
    id = "heavy_lift",
    title = "Heavy Lift & PR",
    subtitle = "Sub-bass punch + +5.5 dB loudness drive",
    targetBpmRange = "130–150 BPM",
    eqPreset = EqPreset.CLUB,
    bassBoostOverride = 880,
    loudnessGainMb = 550,
    recommendedSpeed = 1.0f
  ),
  HYPERTROPHY(
    id = "hypertrophy",
    title = "Pump & Hypertrophy",
    subtitle = "Deep low-end + crisp vocal presence",
    targetBpmRange = "120–136 BPM",
    eqPreset = EqPreset.BASS_BOOST,
    bassBoostOverride = 720,
    loudnessGainMb = 420,
    recommendedSpeed = 1.0f
  ),
  HIIT_CARDIO(
    id = "hiit_cardio",
    title = "HIIT & Sprint Tempo",
    subtitle = "Fast +6% tempo boost + punchy transient EQ",
    targetBpmRange = "145–170 BPM",
    eqPreset = EqPreset.ROCK,
    bassBoostOverride = 640,
    loudnessGainMb = 450,
    recommendedSpeed = 1.06f
  ),
  RECOVERY_MOBILITY(
    id = "recovery",
    title = "Warm-Up & Mobility",
    subtitle = "Smooth warm Lofi balance for stretching",
    targetBpmRange = "90–110 BPM",
    eqPreset = EqPreset.LOFI,
    bassBoostOverride = 360,
    loudnessGainMb = 250,
    recommendedSpeed = 1.0f
  );

  companion object {
    fun fromId(id: String?): GymEnergyProfile {
      return entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HEAVY_LIFT
    }
  }
}

/**
 * Known companion gym & fitness apps on Android that AURIX can detect, quick-launch,
 * and exchange deep-link / broadcast events with.
 */
data class KnownGymApp(
  val id: String,
  val name: String,
  val packageName: String,
  val category: String
)

data class InstalledGymAppInfo(
  val id: String,
  val name: String,
  val packageName: String,
  val category: String,
  val isInstalled: Boolean
)

data class GymWorkoutUiState(
  val isSessionActive: Boolean = false,
  val phase: GymPhase = GymPhase.IDLE,
  val energyProfile: GymEnergyProfile = GymEnergyProfile.HEAVY_LIFT,
  val currentSetNumber: Int = 1,
  val totalSetsCompleted: Int = 0,
  val sessionElapsedSeconds: Int = 0,
  val restDurationPresetSec: Int = 90,
  val restRemainingSeconds: Int = 0,
  val isRestTimerRunning: Boolean = false,
  val autoDuckMusicDuringRest: Boolean = true,
  val autoBoostOnSetStart: Boolean = true,
  val autoEquipGymEq: Boolean = true,
  val selectedPartnerPackage: String = "",
  val selectedPartnerName: String = "",
  val customPartnerPackage: String = "",
  val externalBroadcastsEnabled: Boolean = true,
  val lastExternalEventLabel: String = ""
)

/**
 * Central controller managing AURIX's Gym Mode workout state, rest interval countdown,
 * smart audio ducking/swelling between sets, and 2-way integration with external Android Gym apps.
 */
object GymWorkoutController {
  const val ACTION_GYM_COMMAND = "com.example.aurix.ACTION_GYM_COMMAND"
  const val EXTRA_GYM_CMD = "cmd"
  const val EXTRA_REST_SECONDS = "rest_sec"
  const val EXTRA_PROFILE = "profile"
  const val EXTRA_PARTNER_NAME = "partner_name"
  const val EXTRA_PLAYLIST_URL = "playlist_url"

  const val CMD_START_WORKOUT = "start_workout"
  const val CMD_START_SET = "start_set"
  const val CMD_START_REST = "start_rest"
  const val CMD_PR_DROP = "pr_drop"
  const val CMD_STOP_WORKOUT = "stop_workout"

  val knownGymApps: List<KnownGymApp> = listOf(
    KnownGymApp("hevy", "Hevy — Gym Log", "com.hevy", "Strength Tracker"),
    KnownGymApp("strong", "Strong Workout Tracker", "io.strongapp.strong", "Strength Tracker"),
    KnownGymApp("jefit", "JEFIT Workout Planner", "je.fit", "Bodybuilding & Sets"),
    KnownGymApp("fitnotes", "FitNotes Gym Tracker", "com.github.jamesgay.fitnotes", "Offline Gym Log"),
    KnownGymApp("gymrun", "GymRun Workout Log", "com.gymrun.activity", "Smartwatch & Gym"),
    KnownGymApp("fitbod", "Fitbod Workout & Gym", "com.fitbod.fitbod", "AI Strength Plan"),
    KnownGymApp("nike", "Nike Training Club", "com.nike.ntc", "HIIT & Conditioning"),
    KnownGymApp("strava", "Strava Run & Gym", "com.strava", "Cardio & Athletics"),
    KnownGymApp("garmin", "Garmin Connect", "com.garmin.android.apps.connectmobile", "Wearable Telemetry"),
    KnownGymApp("health_connect", "Google Health Connect", "com.google.android.apps.healthdata", "Android Health Bridge")
  )

  private val _state = MutableStateFlow(GymWorkoutUiState())
  val state: StateFlow<GymWorkoutUiState> = _state.asStateFlow()

  /**
   * Volume multiplier applied by [PlaybackService] during Gym Rest Ducking or PR Boost.
   * `1.0f` = full volume; `0.58f` = rest interval ducked volume so gym timer alerts are heard.
   */
  private val _gymVolumeMultiplier = MutableStateFlow(1.0f)
  val gymVolumeMultiplier: StateFlow<Float> = _gymVolumeMultiplier.asStateFlow()

  fun scanInstalledGymApps(context: Context): List<InstalledGymAppInfo> {
    val pm = context.packageManager
    return knownGymApps.map { app ->
      val installed = runCatching {
        pm.getLaunchIntentForPackage(app.packageName) != null
      }.getOrDefault(false)
      InstalledGymAppInfo(
        id = app.id,
        name = app.name,
        packageName = app.packageName,
        category = app.category,
        isInstalled = installed
      )
    }.sortedByDescending { it.isInstalled }
  }

  fun selectPartnerGymApp(packageName: String, displayName: String) {
    _state.update {
      it.copy(
        selectedPartnerPackage = packageName.trim(),
        selectedPartnerName = displayName.trim().ifBlank { packageName.trim() }
      )
    }
  }

  fun setCustomPartnerPackage(packageName: String) {
    val clean = packageName.trim()
    _state.update {
      it.copy(
        customPartnerPackage = clean,
        selectedPartnerPackage = clean.ifBlank { it.selectedPartnerPackage },
        selectedPartnerName = if (clean.isNotBlank()) clean else it.selectedPartnerName
      )
    }
  }

  fun launchPartnerGymApp(context: Context): Boolean {
    val current = _state.value
    val pkg = current.selectedPartnerPackage.ifBlank { current.customPartnerPackage }
    if (pkg.isBlank()) return false
    return runCatching {
      val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)?.apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      if (launchIntent != null) {
        context.startActivity(launchIntent)
        true
      } else {
        false
      }
    }.getOrDefault(false)
  }

  fun startWorkoutSession(
    profile: GymEnergyProfile = _state.value.energyProfile,
    externalPartnerName: String? = null
  ) {
    _state.update {
      it.copy(
        isSessionActive = true,
        phase = GymPhase.WORK_SET,
        energyProfile = profile,
        isRestTimerRunning = false,
        restRemainingSeconds = 0,
        lastExternalEventLabel = externalPartnerName?.let { name -> "Synced with $name" } ?: it.lastExternalEventLabel
      )
    }
    _gymVolumeMultiplier.value = 1.0f
    if (_state.value.autoEquipGymEq) {
      applyEnergyProfileToEqualizer(profile)
    }
  }

  fun stopWorkoutSession() {
    _state.update {
      it.copy(
        isSessionActive = false,
        phase = GymPhase.IDLE,
        isRestTimerRunning = false,
        restRemainingSeconds = 0
      )
    }
    _gymVolumeMultiplier.value = 1.0f
  }

  fun selectEnergyProfile(profile: GymEnergyProfile) {
    _state.update { it.copy(energyProfile = profile) }
    if (_state.value.autoEquipGymEq) {
      applyEnergyProfileToEqualizer(profile)
    }
  }

  fun applyEnergyProfileToEqualizer(profile: GymEnergyProfile) {
    AudioEqualizerController.setEnabled(true)
    AudioEqualizerController.selectPreset(profile.eqPreset)
    AudioEqualizerController.setBassBoostStrength(profile.bassBoostOverride)
    AudioEqualizerController.setLoudnessNormEnabled(true)
    AudioEqualizerController.setLoudnessTargetGainMb(profile.loudnessGainMb)
  }

  fun triggerPrDropMode(context: Context? = null) {
    val prProfile = GymEnergyProfile.HEAVY_LIFT
    _state.update {
      it.copy(
        isSessionActive = true,
        phase = GymPhase.PR_ATTEMPT,
        energyProfile = prProfile,
        isRestTimerRunning = false,
        restRemainingSeconds = 0
      )
    }
    _gymVolumeMultiplier.value = 1.0f
    applyEnergyProfileToEqualizer(prProfile)
    if (context != null) {
      playGymCueBeepAndHaptic(context, isSetStart = true)
    }
  }

  fun startActiveSet(context: Context? = null, advanceSetCounter: Boolean = false) {
    _state.update { current ->
      val nextSet = if (advanceSetCounter) current.currentSetNumber + 1 else current.currentSetNumber
      current.copy(
        isSessionActive = true,
        phase = GymPhase.WORK_SET,
        currentSetNumber = nextSet,
        isRestTimerRunning = false,
        restRemainingSeconds = 0
      )
    }
    _gymVolumeMultiplier.value = 1.0f
    if (context != null) {
      playGymCueBeepAndHaptic(context, isSetStart = true)
    }
  }

  fun startRestInterval(durationSeconds: Int = _state.value.restDurationPresetSec, context: Context? = null) {
    val targetSec = durationSeconds.coerceIn(10, 600)
    _state.update { current ->
      current.copy(
        isSessionActive = true,
        phase = GymPhase.REST,
        restDurationPresetSec = targetSec,
        restRemainingSeconds = targetSec,
        isRestTimerRunning = true,
        totalSetsCompleted = current.totalSetsCompleted + 1
      )
    }
    updateRestDuckingMultiplier()
    if (context != null) {
      playGymCueBeepAndHaptic(context, isSetStart = false)
    }
  }

  fun adjustRestTimerSeconds(deltaSeconds: Int) {
    _state.update { current ->
      val updatedRemaining = (current.restRemainingSeconds + deltaSeconds).coerceIn(0, 900)
      val updatedPreset = if (!current.isRestTimerRunning) {
        (current.restDurationPresetSec + deltaSeconds).coerceIn(15, 600)
      } else {
        current.restDurationPresetSec
      }
      current.copy(
        restDurationPresetSec = updatedPreset,
        restRemainingSeconds = updatedRemaining,
        isRestTimerRunning = updatedRemaining > 0 && current.isRestTimerRunning
      )
    }
  }

  fun setRestPresetSeconds(seconds: Int) {
    val clamped = seconds.coerceIn(15, 600)
    _state.update { current ->
      current.copy(
        restDurationPresetSec = clamped,
        restRemainingSeconds = if (current.isRestTimerRunning) current.restRemainingSeconds else 0
      )
    }
  }

  fun skipRestAndStartNextSet(context: Context? = null) {
    startActiveSet(context = context, advanceSetCounter = true)
  }

  fun setAutoDuckMusicDuringRest(enabled: Boolean) {
    _state.update { it.copy(autoDuckMusicDuringRest = enabled) }
    updateRestDuckingMultiplier()
  }

  fun setAutoBoostOnSetStart(enabled: Boolean) {
    _state.update { it.copy(autoBoostOnSetStart = enabled) }
  }

  fun setAutoEquipGymEq(enabled: Boolean) {
    _state.update { it.copy(autoEquipGymEq = enabled) }
  }

  /**
   * Called once per second while a Gym Workout session is active.
   */
  fun onOneSecondTick(context: Context) {
    val current = _state.value
    if (!current.isSessionActive) return

    val nextElapsed = current.sessionElapsedSeconds + 1
    if (current.isRestTimerRunning && current.restRemainingSeconds > 0) {
      val nextRemaining = current.restRemainingSeconds - 1
      if (nextRemaining in 1..3) {
        // 3-2-1 countdown pip before the next set begins
        playCountdownPip(context)
      }
      if (nextRemaining <= 0) {
        // Rest finished! Auto-swell music back to 100% and start next set
        _state.update {
          it.copy(
            sessionElapsedSeconds = nextElapsed,
            phase = GymPhase.WORK_SET,
            currentSetNumber = it.currentSetNumber + 1,
            restRemainingSeconds = 0,
            isRestTimerRunning = false
          )
        }
        _gymVolumeMultiplier.value = 1.0f
        playGymCueBeepAndHaptic(context, isSetStart = true)
        return
      } else {
        _state.update {
          it.copy(
            sessionElapsedSeconds = nextElapsed,
            restRemainingSeconds = nextRemaining
          )
        }
        updateRestDuckingMultiplier()
        return
      }
    }

    _state.update { it.copy(sessionElapsedSeconds = nextElapsed) }
  }

  private fun updateRestDuckingMultiplier() {
    val current = _state.value
    if (current.isSessionActive && current.isRestTimerRunning && current.autoDuckMusicDuringRest) {
      _gymVolumeMultiplier.value = 0.58f
    } else {
      _gymVolumeMultiplier.value = 1.0f
    }
  }

  /**
   * Parses and executes deep links (`aurix://gym?cmd=start_rest&rest_sec=90&profile=heavy_lift`)
   * or broadcast intents (`com.example.aurix.ACTION_GYM_COMMAND`) from external Gym apps,
   * MacroDroid, Tasker, or NFC tags on gym equipment.
   *
   * Returns `true` if the intent was a Gym Bridge command.
   */
  fun handleExternalGymIntent(context: Context, intent: Intent?): Boolean {
    if (intent == null) return false

    if (intent.action == ACTION_GYM_COMMAND) {
      val cmd = intent.getStringExtra(EXTRA_GYM_CMD)?.trim()?.lowercase().orEmpty()
      val restSec = intent.getIntExtra(EXTRA_REST_SECONDS, _state.value.restDurationPresetSec)
      val profileId = intent.getStringExtra(EXTRA_PROFILE)
      val partner = intent.getStringExtra(EXTRA_PARTNER_NAME)?.takeIf { it.isNotBlank() } ?: "External Gym App"
      executeExternalCommand(context, cmd, restSec, profileId, partner)
      return true
    }

    val data: Uri = intent.data ?: return false
    val scheme = data.scheme?.lowercase().orEmpty()
    val host = data.host?.lowercase().orEmpty()
    if (scheme == "aurix" && host == "gym") {
      val cmd = data.getQueryParameter("cmd")?.trim()?.lowercase().orEmpty().ifBlank { CMD_START_WORKOUT }
      val restSec = data.getQueryParameter("rest_sec")?.toIntOrNull() ?: _state.value.restDurationPresetSec
      val profileId = data.getQueryParameter("profile")
      val partner = data.getQueryParameter("app")?.takeIf { it.isNotBlank() } ?: "Gym App Deep Link"
      executeExternalCommand(context, cmd, restSec, profileId, partner)
      return true
    }
    return false
  }

  private fun executeExternalCommand(
    context: Context,
    cmd: String,
    restSec: Int,
    profileId: String?,
    partner: String
  ) {
    val profile = if (!profileId.isNullOrBlank()) {
      GymEnergyProfile.fromId(profileId)
    } else {
      _state.value.energyProfile
    }
    when (cmd) {
      CMD_START_REST, "rest" -> {
        _state.update { it.copy(lastExternalEventLabel = "$partner → Rest (${restSec}s)") }
        startRestInterval(durationSeconds = restSec, context = context)
      }
      CMD_START_SET, "set", "lift" -> {
        _state.update { it.copy(lastExternalEventLabel = "$partner → Active Set") }
        startActiveSet(context = context, advanceSetCounter = true)
      }
      CMD_PR_DROP, "pr", "max" -> {
        _state.update { it.copy(lastExternalEventLabel = "$partner → PR Power Drop") }
        triggerPrDropMode(context = context)
      }
      CMD_STOP_WORKOUT, "stop", "end" -> {
        _state.update { it.copy(lastExternalEventLabel = "$partner → Workout Ended") }
        stopWorkoutSession()
      }
      else -> {
        startWorkoutSession(profile = profile, externalPartnerName = partner)
      }
    }
  }

  private fun playCountdownPip(context: Context) {
    runCatching {
      val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 65)
      toneGen.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
    }
  }

  private fun playGymCueBeepAndHaptic(context: Context, isSetStart: Boolean) {
    runCatching {
      val toneGen = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 85)
      if (isSetStart) {
        toneGen.startTone(ToneGenerator.TONE_PROP_ACK, 220)
      } else {
        toneGen.startTone(ToneGenerator.TONE_PROP_BEEP2, 160)
      }
    }
    runCatching {
      val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vm?.defaultVibrator
      } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
      }
      if (vibrator?.hasVibrator() == true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
          val timings = if (isSetStart) longArrayOf(0, 90, 60, 140) else longArrayOf(0, 120)
          val amplitudes = if (isSetStart) intArrayOf(0, 180, 0, 255) else intArrayOf(0, 160)
          vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } else {
          @Suppress("DEPRECATION")
          vibrator.vibrate(if (isSetStart) 180L else 110L)
        }
      }
    }
  }
}
