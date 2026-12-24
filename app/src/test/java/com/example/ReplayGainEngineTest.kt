package com.example

import com.example.model.Song
import com.example.playback.ReplayGainEngine
import com.example.playback.ReplayGainMode
import com.example.playback.ReplayGainSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class ReplayGainEngineTest {

  private fun buildId3v23WithTxxx(entries: List<Pair<String, String>>): ByteArray {
    val frames = ByteArrayOutputStream()
    for ((key, value) in entries) {
      val payload = ByteArrayOutputStream().apply {
        write(0) // ISO-8859-1 encoding
        write(key.toByteArray(Charsets.ISO_8859_1))
        write(0)
        write(value.toByteArray(Charsets.ISO_8859_1))
      }.toByteArray()
      frames.write("TXXX".toByteArray(Charsets.ISO_8859_1))
      frames.write(
        byteArrayOf(
          ((payload.size ushr 24) and 0xFF).toByte(),
          ((payload.size ushr 16) and 0xFF).toByte(),
          ((payload.size ushr 8) and 0xFF).toByte(),
          (payload.size and 0xFF).toByte(),
          0, 0
        )
      )
      frames.write(payload)
    }
    val frameBytes = frames.toByteArray()
    val size = frameBytes.size
    val header = byteArrayOf(
      'I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(),
      3, 0, 0,
      ((size ushr 21) and 0x7F).toByte(),
      ((size ushr 14) and 0x7F).toByte(),
      ((size ushr 7) and 0x7F).toByte(),
      (size and 0x7F).toByte()
    )
    return header + frameBytes
  }

  private fun buildFlacVorbisComments(comments: List<String>): ByteArray {
    val block = ByteArrayOutputStream()
    val vendor = "AURIX".toByteArray(Charsets.UTF_8)
    fun writeInt32Le(v: Int) {
      block.write(v and 0xFF)
      block.write((v ushr 8) and 0xFF)
      block.write((v ushr 16) and 0xFF)
      block.write((v ushr 24) and 0xFF)
    }
    writeInt32Le(vendor.size)
    block.write(vendor)
    writeInt32Le(comments.size)
    for (entry in comments) {
      val utf8 = entry.toByteArray(Charsets.UTF_8)
      writeInt32Le(utf8.size)
      block.write(utf8)
    }
    val payload = block.toByteArray()
    val header = byteArrayOf(
      (0x80 or 4).toByte(), // last metadata block = true, type = VORBIS_COMMENT (4)
      ((payload.size ushr 16) and 0xFF).toByte(),
      ((payload.size ushr 8) and 0xFF).toByte(),
      (payload.size and 0xFF).toByte()
    )
    return "fLaC".toByteArray(Charsets.ISO_8859_1) + header + payload
  }

  @Test
  fun parseFromBytes_readsId3v2TxxxTrackAndAlbumReplayGainTags() {
    val bytes = buildId3v23WithTxxx(
      listOf(
        "REPLAYGAIN_TRACK_GAIN" to "-6.40 dB",
        "REPLAYGAIN_ALBUM_GAIN" to "-4.80 dB",
        "REPLAYGAIN_TRACK_PEAK" to "0.985",
        "REPLAYGAIN_ALBUM_PEAK" to "1.000"
      )
    )
    val meta = ReplayGainEngine.parseFromBytes(bytes)
    assertTrue(meta.hasAnyTag)
    assertEquals("ID3v2", meta.sourceLabel)
    assertNotNull(meta.trackGainDb)
    assertEquals(-6.40f, meta.trackGainDb!!, 0.01f)
    assertEquals(-4.80f, meta.albumGainDb!!, 0.01f)
    assertEquals(0.985f, meta.trackPeak!!, 0.001f)
    assertEquals(1.000f, meta.albumPeak!!, 0.001f)
  }

  @Test
  fun parseFromBytes_readsFlacVorbisCommentsAndMp4ItunNorm() {
    val flacBytes = buildFlacVorbisComments(
      listOf(
        "ARTIST=VannDa",
        "REPLAYGAIN_TRACK_GAIN=+2.50 dB",
        "REPLAYGAIN_ALBUM_GAIN=+1.25 dB",
        "REPLAYGAIN_TRACK_PEAK=0.72"
      )
    )
    val flacMeta = ReplayGainEngine.parseFromBytes(flacBytes)
    assertEquals("FLAC Vorbis", flacMeta.sourceLabel)
    assertEquals(2.50f, flacMeta.trackGainDb!!, 0.01f)
    assertEquals(1.25f, flacMeta.albumGainDb!!, 0.01f)
    assertEquals(0.72f, flacMeta.trackPeak!!, 0.01f)

    // iTunNORM: 00000FA0 (4000) -> -10 * log10(4000/1000) = -6.02 dB
    val normDb = ReplayGainEngine.parseItunNormToGainDb("00000FA0 00000FA0 00000000")
    assertNotNull(normDb)
    assertEquals(-6.02f, normDb!!, 0.05f)
  }

  @Test
  fun computeAdjustment_handlesModesPreampAttenuationBoostAndAntiClipping() {
    val song = Song(
      id = "rg_song_1",
      title = "Normalized Track",
      artist = "Artist",
      artworkUrl = "",
      durationSeconds = 200L,
      streamUrl = "file:///music/norm.mp3",
      source = "Local",
      replayGainTrackDb = -6.0f,
      replayGainAlbumDb = -3.0f,
      replayGainTrackPeak = 0.90f, // ~ +0.915 dB max headroom before clipping
      replayGainAlbumPeak = 0.95f
    )

    // 1. OFF returns unity gain
    val off = ReplayGainEngine.computeAdjustment(
      song = song,
      settings = ReplayGainSettings(mode = ReplayGainMode.OFF, preampDb = 4f),
      isLocalFile = true
    )
    assertEquals(0f, off.appliedDb, 0.001f)
    assertEquals(1f, off.playerVolume, 0.001f)
    assertEquals(0, off.boosterGainMb)

    // 2. TRACK mode applies track gain via playerVolume attenuation
    val trackAdj = ReplayGainEngine.computeAdjustment(
      song = song,
      settings = ReplayGainSettings(mode = ReplayGainMode.TRACK, preampDb = 0f),
      isLocalFile = true
    )
    assertEquals(-6.0f, trackAdj.appliedDb, 0.01f)
    assertTrue(trackAdj.playerVolume in 0.49f..0.51f)
    assertEquals(0, trackAdj.boosterGainMb)
    assertFalse(trackAdj.clippingProtected)

    // 3. ALBUM mode uses album gain + preamp
    val albumAdj = ReplayGainEngine.computeAdjustment(
      song = song,
      settings = ReplayGainSettings(mode = ReplayGainMode.ALBUM, preampDb = 1.0f, preventClipping = false),
      isLocalFile = true
    )
    assertEquals(-2.0f, albumAdj.appliedDb, 0.01f)

    // 4. Positive boost with high preamp gets clamped by peak headroom when preventClipping = true
    val clippedAdj = ReplayGainEngine.computeAdjustment(
      song = song,
      settings = ReplayGainSettings(mode = ReplayGainMode.TRACK, preampDb = 10.0f, preventClipping = true),
      isLocalFile = true
    )
    assertTrue(clippedAdj.clippingProtected)
    assertTrue(clippedAdj.appliedDb <= 1.0f)
    assertEquals(1.0f, clippedAdj.playerVolume, 0.001f)
    assertTrue(clippedAdj.boosterGainMb > 0)
  }
}
