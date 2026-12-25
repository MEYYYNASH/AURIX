package com.example

import com.example.playback.AudioEqualizerController
import com.example.playback.AudioFxPreset
import com.example.playback.EqBandMode
import com.example.playback.ReverbPreset
import com.example.playback.pitchMultiplierFromSemitones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AudioFxAndTenBandEqTest {

  @Before
  fun setUp() {
    AudioEqualizerController.reset()
  }

  @Test
  fun pitchMultiplierFromSemitones_computesExactMusicalRatios() {
    assertEquals(1.0f, pitchMultiplierFromSemitones(0f), 0.0001f)
    assertEquals(2.0f, pitchMultiplierFromSemitones(12f), 0.001f)
    assertEquals(0.5f, pitchMultiplierFromSemitones(-12f), 0.001f)
    assertEquals(1.4983f, pitchMultiplierFromSemitones(7f), 0.002f)
  }

  @Test
  fun switchingBetweenFiveAndTenBandMode_resamplesCurveCleanly() {
    val base = AudioEqualizerController.setBandLevel(0, 600)
    assertEquals(EqBandMode.FIVE_BAND, base.eqBandMode)
    assertEquals(5, base.bandLevelsMb.size)

    val tenBand = AudioEqualizerController.setEqBandMode(EqBandMode.TEN_BAND)
    assertEquals(EqBandMode.TEN_BAND, tenBand.eqBandMode)
    assertEquals(10, tenBand.bandLevelsMb.size)
    assertEquals(10, tenBand.bandFrequenciesHz.size)
    assertEquals(600, tenBand.bandLevelsMb.first())

    val backToFive = AudioEqualizerController.setEqBandMode(EqBandMode.FIVE_BAND)
    assertEquals(EqBandMode.FIVE_BAND, backToFive.eqBandMode)
    assertEquals(5, backToFive.bandLevelsMb.size)
    assertEquals(600, backToFive.bandLevelsMb.first())
  }

  @Test
  fun slowedReverbAndNightcorePresets_updateSpeedPitchReverbAndPlaybackParams() {
    val slowed = AudioEqualizerController.selectAudioFxPreset(AudioFxPreset.SLOWED_REVERB)
    assertEquals(AudioFxPreset.SLOWED_REVERB, slowed.audioFxPreset)
    assertTrue(slowed.fxSpeed < 0.9f)
    assertTrue(slowed.pitchSemitones < 0f)
    assertEquals(ReverbPreset.LARGE_HALL, slowed.reverbPreset)

    val (slowSpeed, slowPitch) = AudioEqualizerController.targetPlaybackParams.value
    assertEquals(slowed.fxSpeed, slowSpeed, 0.001f)
    assertEquals(pitchMultiplierFromSemitones(slowed.pitchSemitones), slowPitch, 0.001f)

    val nightcore = AudioEqualizerController.selectAudioFxPreset(AudioFxPreset.NIGHTCORE)
    assertEquals(AudioFxPreset.NIGHTCORE, nightcore.audioFxPreset)
    assertTrue(nightcore.fxSpeed > 1.15f)
    assertTrue(nightcore.pitchSemitones > 0f)
    assertEquals(ReverbPreset.SMALL_ROOM, nightcore.reverbPreset)

    val customPitch = AudioEqualizerController.setPitchSemitones(-4f)
    assertEquals(AudioFxPreset.CUSTOM, customPitch.audioFxPreset)
    assertEquals(-4f, customPitch.pitchSemitones, 0.001f)

    val resetState = AudioEqualizerController.reset()
    assertEquals(AudioFxPreset.OFF, resetState.audioFxPreset)
    assertEquals(1.0f, resetState.fxSpeed, 0.001f)
    assertEquals(0f, resetState.pitchSemitones, 0.001f)
    assertEquals(ReverbPreset.NONE, resetState.reverbPreset)
  }
}
