package com.example

import android.app.Application
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import com.example.data.AudioTagEmbedResult
import com.example.data.AudioTagFormat
import com.example.data.AudioTagPayload
import com.example.data.AudioTagWriter
import com.example.model.Song
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AudioTagWriterTest {

  private fun createSampleJpegCoverBytes(width: Int = 24, height: Int = 24): ByteArray {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    bmp.eraseColor(0xFF43C7F4.toInt())
    val compressed = ByteArrayOutputStream().apply {
      bmp.compress(Bitmap.CompressFormat.JPEG, 92, this)
      bmp.recycle()
    }.toByteArray()
    if (compressed.size >= 4 && (compressed[0].toInt() and 0xFF) == 0xFF && (compressed[1].toInt() and 0xFF) == 0xD8) {
      return compressed
    }
    // Robolectric without native graphics stubs Bitmap.compress; emit minimal valid JPEG bytes (SOI + APP0 + SOF0 + EOI).
    return byteArrayOf(
      0xFF.toByte(), 0xD8.toByte(),
      0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10,
      'J'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), 'F'.code.toByte(), 0x00,
      0x01, 0x01, 0x00, 0x00, 0x01, 0x00, 0x01, 0x00, 0x00,
      0xFF.toByte(), 0xC0.toByte(), 0x00, 0x0B, 0x08,
      ((height shr 8) and 0xFF).toByte(), (height and 0xFF).toByte(),
      ((width shr 8) and 0xFF).toByte(), (width and 0xFF).toByte(),
      0x01, 0x01, 0x11, 0x00,
      0xFF.toByte(), 0xD9.toByte()
    )
  }

  private fun buildBox(type: String, payload: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN)
    buf.putInt(8 + payload.size)
    buf.put(type.toByteArray(StandardCharsets.ISO_8859_1))
    out.write(buf.array())
    out.write(payload)
    return out.toByteArray()
  }

  private fun buildMinimalMp4(audioBytes: ByteArray): ByteArray {
    val ftyp = buildBox("ftyp", "M4A \u0000\u0000\u0000\u0000M4A mp42isom".toByteArray(StandardCharsets.ISO_8859_1))
    val mdat = buildBox("mdat", audioBytes)
    val placeholderStco = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0) // version + flags
      putInt(1) // 1 entry
    }.array() + ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(0).array()
    val stcoBox = buildBox("stco", placeholderStco)
    val stbl = buildBox("stbl", stcoBox)
    val minf = buildBox("minf", stbl)
    val mdia = buildBox("mdia", minf)
    val trak = buildBox("trak", mdia)
    val moovWithoutOffset = buildBox("moov", trak)

    // Real mdat payload starts after ftyp + moov + 8-byte mdat header
    val mdatDataOffset = ftyp.size + moovWithoutOffset.size + 8
    val fixedStco = ByteBuffer.allocate(12).order(ByteOrder.BIG_ENDIAN).apply {
      putInt(0)
      putInt(1)
      putInt(mdatDataOffset)
    }.array()
    val fixedMoov = buildBox(
      "moov",
      buildBox("trak", buildBox("mdia", buildBox("minf", buildBox("stbl", buildBox("stco", fixedStco)))))
    )
    return ftyp + fixedMoov + mdat
  }

  private fun findAsciiIndex(bytes: ByteArray, token: String): Int {
    val pat = token.toByteArray(StandardCharsets.ISO_8859_1)
    outer@ for (i in 0..(bytes.size - pat.size)) {
      for (j in pat.indices) {
        if (bytes[i + j] != pat[j]) continue@outer
      }
      return i
    }
    return -1
  }

  @Test
  fun rewriteMp3_embedsId3v23TextAndApicAndPreservesAudioFrames() {
    val fakeAudioFrames = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00, 0x11, 0x22, 0x33, 0x44)
    val originalTag = "ID3".toByteArray(StandardCharsets.ISO_8859_1) + byteArrayOf(3, 0, 0, 0, 0, 0, 4, 1, 2, 3, 4)
    val source = originalTag + fakeAudioFrames
    val coverBytes = createSampleJpegCoverBytes()

    val rewritten = AudioTagWriter.rewriteBytesForFormat(
      originalBytes = source,
      format = AudioTagFormat.MP3,
      payload = AudioTagPayload(
        title = "Khmer Sunrise",
        artist = "AURIX Artist",
        album = "Neon Nights",
        year = "2026",
        genre = "Electronic",
        coverBytes = coverBytes,
        coverMimeType = "image/jpeg"
      )
    )

    assertTrue(rewritten.size > fakeAudioFrames.size + 10)
    assertEquals('I'.code.toByte(), rewritten[0])
    assertEquals('D'.code.toByte(), rewritten[1])
    assertEquals('3'.code.toByte(), rewritten[2])
    assertEquals(3.toByte(), rewritten[3]) // ID3v2.3
    assertTrue(findAsciiIndex(rewritten, "TIT2") > 0)
    assertTrue(findAsciiIndex(rewritten, "TPE1") > 0)
    assertTrue(findAsciiIndex(rewritten, "TALB") > 0)
    assertTrue(findAsciiIndex(rewritten, "TYER") > 0)
    assertTrue(findAsciiIndex(rewritten, "TCON") > 0)
    assertTrue(findAsciiIndex(rewritten, "APIC") > 0)

    val trailing = rewritten.copyOfRange(rewritten.size - fakeAudioFrames.size, rewritten.size)
    assertArrayEquals(fakeAudioFrames, trailing)
  }

  @Test
  fun rewriteMp4_embedsMetaIlstAndShiftsStcoOffsetsAccurately() {
    val audioBytes = byteArrayOf(0x21, 0x10, 0x05, 0x40, 0x55, 0x66, 0x77, 0x88.toByte())
    val source = buildMinimalMp4(audioBytes)
    val coverBytes = createSampleJpegCoverBytes()

    val rewritten = AudioTagWriter.rewriteBytesForFormat(
      originalBytes = source,
      format = AudioTagFormat.M4A_MP4,
      payload = AudioTagPayload(
        title = "Velvet Pulse",
        artist = "Nova Lane",
        album = "AURIX Studio",
        year = "2026",
        genre = "Pop",
        coverBytes = coverBytes,
        coverMimeType = "image/jpeg"
      )
    )

    assertEquals(AudioTagFormat.M4A_MP4, AudioTagWriter.detectFormat("song.m4a", rewritten))
    assertTrue(findAsciiIndex(rewritten, "udta") > 0)
    assertTrue(findAsciiIndex(rewritten, "ilst") > 0)
    assertTrue(findAsciiIndex(rewritten, "covr") > 0)

    val stcoIdx = findAsciiIndex(rewritten, "stco")
    assertTrue(stcoIdx > 0)
    val shiftedOffset = ByteBuffer.wrap(rewritten, stcoIdx + 12, 4).order(ByteOrder.BIG_ENDIAN).int
    val mdatIdx = findAsciiIndex(rewritten, "mdat")
    assertEquals(mdatIdx + 4, shiftedOffset)
    val extractedAudio = rewritten.copyOfRange(shiftedOffset, shiftedOffset + audioBytes.size)
    assertArrayEquals(audioBytes, extractedAudio)
  }

  @Test
  fun rewriteFlac_embedsVorbisCommentAndPictureAndPreservesAudio() {
    val streamInfo = ByteArray(34) { 0x11 }
    val streamHeader = byteArrayOf(0x80.toByte(), 0x00, 0x00, 34) // LAST_METADATA_BLOCK=1, type=0 (STREAMINFO), len=34
    val audioFrames = byteArrayOf(0xFF.toByte(), 0xF8.toByte(), 0x69, 0x02, 0xAA.toByte(), 0xBB.toByte())
    val source = "fLaC".toByteArray(StandardCharsets.ISO_8859_1) + streamHeader + streamInfo + audioFrames
    val coverBytes = createSampleJpegCoverBytes()

    val rewritten = AudioTagWriter.rewriteBytesForFormat(
      originalBytes = source,
      format = AudioTagFormat.FLAC,
      payload = AudioTagPayload(
        title = "Crystal Tide",
        artist = "Orbi",
        album = "Horizon",
        year = "2026",
        genre = "Ambient",
        coverBytes = coverBytes,
        coverMimeType = "image/jpeg",
        coverWidth = 24,
        coverHeight = 24
      )
    )

    assertEquals(AudioTagFormat.FLAC, AudioTagWriter.detectFormat("song.flac", rewritten))
    assertTrue(findAsciiIndex(rewritten, "TITLE=Crystal Tide") > 0)
    assertTrue(findAsciiIndex(rewritten, "ARTIST=Orbi") > 0)
    assertTrue(findAsciiIndex(rewritten, "ALBUM=Horizon") > 0)
    assertTrue(findAsciiIndex(rewritten, "image/jpeg") > 0)
    val trailing = rewritten.copyOfRange(rewritten.size - audioFrames.size, rewritten.size)
    assertArrayEquals(audioFrames, trailing)
  }

  @Test
  fun embedMetadataIntoSongFile_handlesLocalFilesAndRejectsRemoteStreams() = runBlocking {
    val app = ApplicationProvider.getApplicationContext<Application>()
    val coverFile = File(app.cacheDir, "test_cover.jpg")
    FileOutputStream(coverFile).use { it.write(createSampleJpegCoverBytes(32, 32)) }

    val audioFrames = byteArrayOf(0xFF.toByte(), 0xFB.toByte(), 0x90.toByte(), 0x00, 0x7A, 0x7B)
    val mp3File = File(app.cacheDir, "test_track.mp3")
    FileOutputStream(mp3File).use { it.write(audioFrames) }

    val localSong = Song(
      id = "local_mp3",
      title = "Old Title",
      artist = "Old Artist",
      album = "Old Album",
      durationSeconds = 180L,
      artworkUrl = coverFile.toURI().toString(),
      streamUrl = mp3File.toURI().toString(),
      source = "Local"
    )
    val result = AudioTagWriter.embedMetadataIntoSongFile(
      context = app,
      song = localSong,
      title = "Embedded Title",
      artist = "Embedded Artist",
      album = "Embedded Album",
      year = "2026",
      genre = "Indie",
      artworkSource = coverFile.toURI().toString()
    )

    assertTrue(result is AudioTagEmbedResult.Success)
    val ok = result as AudioTagEmbedResult.Success
    assertEquals(AudioTagFormat.MP3, ok.format)
    assertTrue(ok.embeddedCover)
    val bytesOnDisk = mp3File.readBytes()
    assertEquals('I'.code.toByte(), bytesOnDisk[0])
    assertTrue(findAsciiIndex(bytesOnDisk, "APIC") > 0)

    val remoteSong = localSong.copy(
      id = "remote_1",
      streamUrl = "https://example.com/audio.mp3",
      source = "YouTube"
    )
    val remoteResult = AudioTagWriter.embedMetadataIntoSongFile(
      context = app,
      song = remoteSong,
      title = "Embedded Title",
      artist = "Embedded Artist",
      album = null,
      year = null,
      genre = null,
      artworkSource = null
    )
    assertEquals(AudioTagEmbedResult.NonLocalSource, remoteResult)
  }
}
