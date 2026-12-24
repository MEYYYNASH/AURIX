package com.example.playback

import android.content.Context
import android.net.Uri
import com.example.model.Song
import java.io.InputStream
import java.nio.charset.Charset
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

enum class ReplayGainMode(val id: String) {
  OFF("off"),
  TRACK("track"),
  ALBUM("album");

  companion object {
    fun fromId(id: String?): ReplayGainMode {
      return entries.firstOrNull { it.id.equals(id?.trim(), ignoreCase = true) } ?: OFF
    }
  }
}

data class ReplayGainSettings(
  val mode: ReplayGainMode = ReplayGainMode.OFF,
  val preampDb: Float = 0f,
  val preventClipping: Boolean = true,
  val fallbackUntaggedDb: Float = -2.0f
)

data class ReplayGainMetadata(
  val trackGainDb: Float? = null,
  val albumGainDb: Float? = null,
  val trackPeak: Float? = null,
  val albumPeak: Float? = null,
  val sourceLabel: String = ""
) {
  val hasAnyTag: Boolean
    get() = trackGainDb != null || albumGainDb != null || trackPeak != null || albumPeak != null
}

data class ReplayGainAdjustment(
  val appliedDb: Float,
  val playerVolume: Float,
  val boosterGainMb: Int,
  val clippingProtected: Boolean,
  val usedFallback: Boolean
)

/**
 * Pure-Kotlin ReplayGain analyzer and gain computer.
 * Supports ID3v2 (TXXX REPLAYGAIN_* + RVA2), MP4/M4A (iTunes freeform + iTunNORM),
 * and FLAC Vorbis Comments. Computes lossless player attenuation plus headroom-safe
 * positive gain and anti-clipping peak limiting.
 */
object ReplayGainEngine {

  private const val MAX_HEADER_SCAN_BYTES = 512 * 1024
  private val metadataCache = ConcurrentHashMap<String, ReplayGainMetadata>()

  fun getCachedMetadata(songId: String): ReplayGainMetadata? = metadataCache[songId]

  fun cacheMetadata(songId: String, meta: ReplayGainMetadata) {
    if (songId.isNotBlank() && meta.hasAnyTag) {
      metadataCache[songId] = meta
    }
  }

  fun enrichSong(song: Song, meta: ReplayGainMetadata?): Song {
    if (meta == null || !meta.hasAnyTag) return song
    return song.copy(
      replayGainTrackDb = song.replayGainTrackDb ?: meta.trackGainDb,
      replayGainAlbumDb = song.replayGainAlbumDb ?: meta.albumGainDb,
      replayGainTrackPeak = song.replayGainTrackPeak ?: meta.trackPeak,
      replayGainAlbumPeak = song.replayGainAlbumPeak ?: meta.albumPeak
    )
  }

  fun computeAdjustment(
    song: Song?,
    settings: ReplayGainSettings,
    isLocalFile: Boolean
  ): ReplayGainAdjustment {
    if (settings.mode == ReplayGainMode.OFF || song == null) {
      return ReplayGainAdjustment(
        appliedDb = 0f,
        playerVolume = 1f,
        boosterGainMb = 0,
        clippingProtected = false,
        usedFallback = false
      )
    }

    val cached = metadataCache[song.id]
    val trackGain = song.replayGainTrackDb ?: cached?.trackGainDb
    val albumGain = song.replayGainAlbumDb ?: cached?.albumGainDb
    val trackPeak = song.replayGainTrackPeak ?: cached?.trackPeak
    val albumPeak = song.replayGainAlbumPeak ?: cached?.albumPeak

    val selectedTagGain = when (settings.mode) {
      ReplayGainMode.ALBUM -> albumGain ?: trackGain
      ReplayGainMode.TRACK -> trackGain ?: albumGain
      ReplayGainMode.OFF -> null
    }
    val selectedPeak = when (settings.mode) {
      ReplayGainMode.ALBUM -> albumPeak ?: trackPeak
      ReplayGainMode.TRACK -> trackPeak ?: albumPeak
      ReplayGainMode.OFF -> null
    }

    val usedFallback = selectedTagGain == null
    val baseDb = selectedTagGain ?: if (isLocalFile) 0f else settings.fallbackUntaggedDb
    var targetDb = (baseDb + settings.preampDb.coerceIn(-12f, 12f)).coerceIn(-18f, 12f)
    var clippingProtected = false

    if (settings.preventClipping && selectedPeak != null && selectedPeak > 0f) {
      val maxSafeDb = (20f * log10(1.0f / selectedPeak)).coerceIn(-24f, 18f)
      if (targetDb > maxSafeDb) {
        targetDb = maxSafeDb
        clippingProtected = true
      }
    } else if (settings.preventClipping && selectedTagGain == null && targetDb > 0f) {
      // Conservative headroom ceiling for untagged tracks when anti-clipping is enabled
      targetDb = targetDb.coerceAtMost(3.0f)
    }

    return if (targetDb <= 0f) {
      val linear = 10f.pow(targetDb / 20f).coerceIn(0.08f, 1.0f)
      ReplayGainAdjustment(
        appliedDb = targetDb,
        playerVolume = linear,
        boosterGainMb = 0,
        clippingProtected = clippingProtected,
        usedFallback = usedFallback
      )
    } else {
      val mb = (targetDb * 100f).roundToInt().coerceIn(0, 1200)
      ReplayGainAdjustment(
        appliedDb = targetDb,
        playerVolume = 1.0f,
        boosterGainMb = mb,
        clippingProtected = clippingProtected,
        usedFallback = usedFallback
      )
    }
  }

  fun parseFromUri(context: Context, uri: Uri, songId: String? = null): ReplayGainMetadata {
    if (!songId.isNullOrBlank()) {
      metadataCache[songId]?.let { return it }
    }
    val parsed = runCatching {
      context.contentResolver.openInputStream(uri)?.use { stream ->
        parseFromStream(stream)
      }
    }.getOrNull() ?: ReplayGainMetadata()
    if (!songId.isNullOrBlank() && parsed.hasAnyTag) {
      metadataCache[songId] = parsed
    }
    return parsed
  }

  fun parseFromStream(stream: InputStream): ReplayGainMetadata {
    val buffer = ByteArray(MAX_HEADER_SCAN_BYTES)
    var totalRead = 0
    while (totalRead < buffer.size) {
      val read = stream.read(buffer, totalRead, buffer.size - totalRead)
      if (read <= 0) break
      totalRead += read
    }
    if (totalRead <= 12) return ReplayGainMetadata()
    val bytes = if (totalRead == buffer.size) buffer else buffer.copyOf(totalRead)
    return parseFromBytes(bytes)
  }

  fun parseFromBytes(bytes: ByteArray): ReplayGainMetadata {
    if (bytes.size < 12) return ReplayGainMetadata()
    // 1. Check ID3v2 header ("ID3")
    if (bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() && bytes[2] == '3'.code.toByte()) {
      return parseId3v2(bytes)
    }
    // 2. Check FLAC signature ("fLaC")
    if (bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() && bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte()) {
      return parseFlacVorbis(bytes)
    }
    // 3. Check ISO-BMFF / MP4 ("ftyp")
    if (bytes.size >= 8 && bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() && bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte()) {
      return parseMp4Tags(bytes)
    }
    return ReplayGainMetadata()
  }

  private fun parseId3v2(bytes: ByteArray): ReplayGainMetadata {
    if (bytes.size < 10) return ReplayGainMetadata()
    val majorVersion = bytes[3].toInt() and 0xFF
    if (majorVersion < 3 || majorVersion > 4) return ReplayGainMetadata()
    val flags = bytes[5].toInt() and 0xFF
    val tagSize = readSynchsafeInt(bytes, 6)
    val tagEnd = (10 + tagSize).coerceAtMost(bytes.size)
    var pos = 10

    // Skip extended header if present
    if ((flags and 0x40) != 0 && pos + 4 <= tagEnd) {
      val extSize = if (majorVersion == 4) readSynchsafeInt(bytes, pos) else readInt32BE(bytes, pos)
      pos += if (majorVersion == 4) extSize else (4 + extSize)
    }

    var trackGain: Float? = null
    var albumGain: Float? = null
    var trackPeak: Float? = null
    var albumPeak: Float? = null

    while (pos + 10 <= tagEnd) {
      if (bytes[pos] == 0.toByte()) break
      val frameId = String(bytes, pos, 4, Charsets.ISO_8859_1)
      val frameSize = if (majorVersion == 4) readSynchsafeInt(bytes, pos + 4) else readInt32BE(bytes, pos + 4)
      if (frameSize <= 0 || pos + 10 + frameSize > tagEnd) break
      val contentStart = pos + 10
      val contentEnd = contentStart + frameSize

      if (frameId == "TXXX") {
        val (key, value) = decodeId3Txxx(bytes, contentStart, contentEnd)
        when (key.lowercase(Locale.ROOT).trim()) {
          "replaygain_track_gain" -> parseGainDb(value)?.let { trackGain = it }
          "replaygain_album_gain" -> parseGainDb(value)?.let { albumGain = it }
          "replaygain_track_peak" -> parsePeak(value)?.let { trackPeak = it }
          "replaygain_album_peak" -> parsePeak(value)?.let { albumPeak = it }
        }
      } else if (frameId == "RVA2") {
        parseRva2(bytes, contentStart, contentEnd)?.let { (channelTrackGain, isAlbum, peak) ->
          if (isAlbum) {
            if (albumGain == null) albumGain = channelTrackGain
            if (albumPeak == null && peak != null) albumPeak = peak
          } else {
            if (trackGain == null) trackGain = channelTrackGain
            if (trackPeak == null && peak != null) trackPeak = peak
          }
        }
      }

      pos = contentEnd
    }

    return ReplayGainMetadata(
      trackGainDb = trackGain,
      albumGainDb = albumGain,
      trackPeak = trackPeak,
      albumPeak = albumPeak,
      sourceLabel = if (trackGain != null || albumGain != null) "ID3v2" else ""
    )
  }

  private fun decodeId3Txxx(bytes: ByteArray, start: Int, end: Int): Pair<String, String> {
    if (start >= end) return "" to ""
    val encoding = bytes[start].toInt() and 0xFF
    val charset: Charset = when (encoding) {
      1 -> Charsets.UTF_16
      2 -> Charsets.UTF_16BE
      3 -> Charsets.UTF_8
      else -> Charsets.ISO_8859_1
    }
    val payloadStart = start + 1
    if (payloadStart >= end) return "" to ""
    val isDoubleNull = encoding == 1 || encoding == 2
    val splitPos = if (isDoubleNull) {
      var i = payloadStart
      var found = -1
      while (i + 1 < end) {
        if (bytes[i] == 0.toByte() && bytes[i + 1] == 0.toByte()) {
          found = i
          break
        }
        i += 2
      }
      found
    } else {
      (payloadStart until end).firstOrNull { bytes[it] == 0.toByte() } ?: -1
    }
    if (splitPos < 0) return "" to ""
    val key = String(bytes, payloadStart, splitPos - payloadStart, charset)
      .replace("\u0000", "")
      .trim()
    val valStart = splitPos + if (isDoubleNull) 2 else 1
    if (valStart >= end) return key to ""
    val value = String(bytes, valStart, end - valStart, charset)
      .replace("\u0000", "")
      .trim()
    return key to value
  }

  private fun parseRva2(bytes: ByteArray, start: Int, end: Int): Triple<Float, Boolean, Float?>? {
    val nullIdx = (start until end).firstOrNull { bytes[it] == 0.toByte() } ?: return null
    val ident = String(bytes, start, nullIdx - start, Charsets.ISO_8859_1).lowercase(Locale.ROOT)
    val isAlbum = ident.contains("album")
    var pos = nullIdx + 1
    while (pos + 4 <= end) {
      val channel = bytes[pos].toInt() and 0xFF
      val rawGain = ((bytes[pos + 1].toInt() shl 8) or (bytes[pos + 2].toInt() and 0xFF)).toShort()
      val gainDb = rawGain / 512f
      val peakBits = bytes[pos + 3].toInt() and 0xFF
      val peakBytes = (peakBits + 7) / 8
      pos += 4
      var peak: Float? = null
      if (peakBytes > 0 && pos + peakBytes <= end) {
        var rawPeak = 0L
        for (i in 0 until peakBytes.coerceAtMost(4)) {
          rawPeak = (rawPeak shl 8) or (bytes[pos + i].toLong() and 0xFFL)
        }
        val denom = (1L shl ((peakBytes.coerceAtMost(4) * 8) - 1)).toFloat()
        if (denom > 0f) peak = (rawPeak.toFloat() / denom).coerceIn(0f, 4f)
      }
      pos += peakBytes
      if (channel == 1 || pos >= end) { // 1 = Master volume
        return Triple(gainDb, isAlbum, peak)
      }
    }
    return null
  }

  private fun parseFlacVorbis(bytes: ByteArray): ReplayGainMetadata {
    var pos = 4
    var trackGain: Float? = null
    var albumGain: Float? = null
    var trackPeak: Float? = null
    var albumPeak: Float? = null

    while (pos + 4 <= bytes.size) {
      val headerByte = bytes[pos].toInt() and 0xFF
      val isLast = (headerByte and 0x80) != 0
      val blockType = headerByte and 0x7F
      val blockLength = ((bytes[pos + 1].toInt() and 0xFF) shl 16) or
        ((bytes[pos + 2].toInt() and 0xFF) shl 8) or
        (bytes[pos + 3].toInt() and 0xFF)
      pos += 4
      if (blockLength < 0 || pos + blockLength > bytes.size) break
      if (blockType == 4) { // VORBIS_COMMENT
        val blockEnd = pos + blockLength
        var p = pos
        if (p + 4 <= blockEnd) {
          val vendorLen = readInt32LE(bytes, p)
          p += 4 + vendorLen.coerceAtLeast(0)
          if (p + 4 <= blockEnd) {
            val count = readInt32LE(bytes, p).coerceIn(0, 512)
            p += 4
            for (i in 0 until count) {
              if (p + 4 > blockEnd) break
              val len = readInt32LE(bytes, p)
              p += 4
              if (len <= 0 || p + len > blockEnd) break
              val entry = String(bytes, p, len, Charsets.UTF_8)
              p += len
              val eq = entry.indexOf('=')
              if (eq > 0) {
                val key = entry.substring(0, eq).trim().lowercase(Locale.ROOT)
                val valStr = entry.substring(eq + 1).trim()
                when (key) {
                  "replaygain_track_gain" -> parseGainDb(valStr)?.let { trackGain = it }
                  "replaygain_album_gain" -> parseGainDb(valStr)?.let { albumGain = it }
                  "replaygain_track_peak" -> parsePeak(valStr)?.let { trackPeak = it }
                  "replaygain_album_peak" -> parsePeak(valStr)?.let { albumPeak = it }
                }
              }
            }
          }
        }
        break
      }
      pos += blockLength
      if (isLast) break
    }

    return ReplayGainMetadata(
      trackGainDb = trackGain,
      albumGainDb = albumGain,
      trackPeak = trackPeak,
      albumPeak = albumPeak,
      sourceLabel = if (trackGain != null || albumGain != null) "FLAC Vorbis" else ""
    )
  }

  private fun parseMp4Tags(bytes: ByteArray): ReplayGainMetadata {
    val text = String(bytes, Charsets.ISO_8859_1)
    var trackGain: Float? = null
    var albumGain: Float? = null
    var trackPeak: Float? = null
    var albumPeak: Float? = null

    fun extractFreeformValue(tagName: String): String? {
      val idx = text.indexOf(tagName, ignoreCase = true)
      if (idx < 0) return null
      val searchLimit = (idx + 320).coerceAtMost(bytes.size - 8)
      for (p in idx until searchLimit) {
        if (bytes[p] == 'd'.code.toByte() && bytes[p + 1] == 'a'.code.toByte() &&
          bytes[p + 2] == 't'.code.toByte() && bytes[p + 3] == 'a'.code.toByte()
        ) {
          val atomSize = if (p >= 4) readInt32BE(bytes, p - 4) else 0
          val valueStart = p + 12
          val valueEnd = if (atomSize > 16) (p - 4 + atomSize).coerceAtMost(bytes.size) else (p + 64).coerceAtMost(bytes.size)
          if (valueStart < valueEnd) {
            return String(bytes, valueStart, valueEnd - valueStart, Charsets.UTF_8)
              .replace("\u0000", "")
              .trim()
          }
        }
      }
      return null
    }

    extractFreeformValue("REPLAYGAIN_TRACK_GAIN")?.let { parseGainDb(it)?.let { g -> trackGain = g } }
    extractFreeformValue("REPLAYGAIN_ALBUM_GAIN")?.let { parseGainDb(it)?.let { g -> albumGain = g } }
    extractFreeformValue("REPLAYGAIN_TRACK_PEAK")?.let { parsePeak(it)?.let { pk -> trackPeak = pk } }
    extractFreeformValue("REPLAYGAIN_ALBUM_PEAK")?.let { parsePeak(it)?.let { pk -> albumPeak = pk } }

    if (trackGain == null) {
      extractFreeformValue("iTunNORM")?.let { norm ->
        parseItunNormToGainDb(norm)?.let { g -> trackGain = g }
      }
    }

    return ReplayGainMetadata(
      trackGainDb = trackGain,
      albumGainDb = albumGain,
      trackPeak = trackPeak,
      albumPeak = albumPeak,
      sourceLabel = if (trackGain != null || albumGain != null) "MP4 / iTunes" else ""
    )
  }

  internal fun parseItunNormToGainDb(raw: String): Float? {
    val tokens = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    if (tokens.size < 2) return null
    val left = tokens[0].toLongOrNull(16) ?: return null
    val right = tokens[1].toLongOrNull(16) ?: return null
    val valInt = maxOf(left, right).coerceAtLeast(1L)
    // iTunNORM maps 1000 (0x3E8) ~ 0 dB reference SoundCheck level (~ -16 LUFS)
    val db = (-10f * log10(valInt.toFloat() / 1000f)).coerceIn(-18f, 12f)
    return db
  }

  internal fun parseGainDb(raw: String): Float? {
    val cleaned = raw.trim()
      .replace("db", "", ignoreCase = true)
      .replace("+", "")
      .trim()
    return cleaned.toFloatOrNull()?.takeIf { it.isFinite() && it in -30f..30f }
  }

  internal fun parsePeak(raw: String): Float? {
    return raw.trim().toFloatOrNull()?.takeIf { it.isFinite() && it > 0f && it <= 8f }
  }

  private fun readSynchsafeInt(bytes: ByteArray, offset: Int): Int {
    if (offset + 4 > bytes.size) return 0
    return ((bytes[offset].toInt() and 0x7F) shl 21) or
      ((bytes[offset + 1].toInt() and 0x7F) shl 14) or
      ((bytes[offset + 2].toInt() and 0x7F) shl 7) or
      (bytes[offset + 3].toInt() and 0x7F)
  }

  private fun readInt32BE(bytes: ByteArray, offset: Int): Int {
    if (offset + 4 > bytes.size) return 0
    return ((bytes[offset].toInt() and 0xFF) shl 24) or
      ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
      ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
      (bytes[offset + 3].toInt() and 0xFF)
  }

  private fun readInt32LE(bytes: ByteArray, offset: Int): Int {
    if (offset + 4 > bytes.size) return 0
    return (bytes[offset].toInt() and 0xFF) or
      ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
      ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
      ((bytes[offset + 3].toInt() and 0xFF) shl 24)
  }
}
