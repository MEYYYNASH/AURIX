package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import com.example.model.APP_ICON_ARTWORK
import com.example.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

enum class AudioTagFormat(val displayLabel: String) {
  MP3("MP3 (ID3v2.3)"),
  M4A_MP4("M4A / MP4"),
  FLAC("FLAC"),
  UNSUPPORTED("Unsupported")
}

sealed interface AudioTagEmbedResult {
  data class Success(val format: AudioTagFormat, val embeddedCover: Boolean) : AudioTagEmbedResult
  data object UnsupportedFormat : AudioTagEmbedResult
  data object NonLocalSource : AudioTagEmbedResult
  data object ReadOnlyOrUnavailable : AudioTagEmbedResult
  data class Failed(val reason: String) : AudioTagEmbedResult
}

data class AudioTagPayload(
  val title: String? = null,
  val artist: String? = null,
  val album: String? = null,
  val year: String? = null,
  val genre: String? = null,
  val coverBytes: ByteArray? = null,
  val coverMimeType: String = "image/jpeg",
  val coverWidth: Int = 0,
  val coverHeight: Int = 0
)

/**
 * Pure-Kotlin binary metadata + cover artwork writer for local & downloaded audio files.
 * Supports MP3 (ID3v2.3 UTF-16 + APIC), M4A/MP4 (moov/udta/meta/ilst + stco/co64 shift),
 * and FLAC (fLaC VORBIS_COMMENT + PICTURE) while preserving the exact compressed audio stream.
 */
object AudioTagWriter {

  private const val MAX_FILE_BYTES = 180 * 1024 * 1024 // Safety guard: 180 MB

  fun isLocalEditableSong(song: Song): Boolean {
    val uriText = song.streamUrl.trim()
    if (uriText.isBlank()) return false
    return uriText.startsWith("file:", ignoreCase = true) ||
      uriText.startsWith("content://", ignoreCase = true) ||
      uriText.startsWith("/")
  }

  fun detectFormat(pathOrUrl: String, bytes: ByteArray): AudioTagFormat {
    val clean = pathOrUrl.substringBefore('?').substringBefore('#').lowercase()
    if (bytes.size >= 4 && bytes[0] == 'f'.code.toByte() && bytes[1] == 'L'.code.toByte() &&
      bytes[2] == 'a'.code.toByte() && bytes[3] == 'C'.code.toByte()
    ) {
      return AudioTagFormat.FLAC
    }
    if (bytes.size >= 8 && bytes[4] == 'f'.code.toByte() && bytes[5] == 't'.code.toByte() &&
      bytes[6] == 'y'.code.toByte() && bytes[7] == 'p'.code.toByte()
    ) {
      return AudioTagFormat.M4A_MP4
    }
    if (bytes.size >= 3 && bytes[0] == 'I'.code.toByte() && bytes[1] == 'D'.code.toByte() &&
      bytes[2] == '3'.code.toByte()
    ) {
      return AudioTagFormat.MP3
    }
    if (bytes.size >= 2 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xE0) == 0xE0) {
      return AudioTagFormat.MP3
    }
    return when {
      clean.endsWith(".mp3") -> AudioTagFormat.MP3
      clean.endsWith(".m4a") || clean.endsWith(".mp4") || clean.endsWith(".aac") -> AudioTagFormat.M4A_MP4
      clean.endsWith(".flac") -> AudioTagFormat.FLAC
      else -> AudioTagFormat.UNSUPPORTED
    }
  }

  suspend fun embedMetadataIntoSongFile(
    context: Context,
    song: Song,
    title: String?,
    artist: String?,
    album: String?,
    year: String?,
    genre: String?,
    artworkSource: String?
  ): AudioTagEmbedResult = withContext(Dispatchers.IO) {
    if (!isLocalEditableSong(song)) return@withContext AudioTagEmbedResult.NonLocalSource

    val streamText = song.streamUrl.trim()
    val parsedUri = if (streamText.startsWith("/")) {
      Uri.fromFile(File(streamText))
    } else {
      runCatching { Uri.parse(streamText) }.getOrNull()
    } ?: return@withContext AudioTagEmbedResult.ReadOnlyOrUnavailable

    val coverInfo = loadNormalizedCoverBytes(context, artworkSource)
    val payload = AudioTagPayload(
      title = title?.trim()?.takeIf { it.isNotEmpty() },
      artist = artist?.trim()?.takeIf { it.isNotEmpty() },
      album = album?.trim()?.takeIf { it.isNotEmpty() },
      year = year?.trim()?.takeIf { it.isNotEmpty() },
      genre = genre?.trim()?.takeIf { it.isNotEmpty() },
      coverBytes = coverInfo?.bytes,
      coverMimeType = coverInfo?.mimeType ?: "image/jpeg",
      coverWidth = coverInfo?.width ?: 0,
      coverHeight = coverInfo?.height ?: 0
    )

    if (parsedUri.scheme.equals("file", ignoreCase = true) || streamText.startsWith("/")) {
      val path = parsedUri.path ?: streamText
      val file = File(path)
      if (!file.exists() || !file.canRead() || !file.canWrite()) {
        return@withContext AudioTagEmbedResult.ReadOnlyOrUnavailable
      }
      if (file.length() > MAX_FILE_BYTES) {
        return@withContext AudioTagEmbedResult.Failed("Audio file exceeds 180 MB limit")
      }
      val rawBytes = runCatching { file.readBytes() }.getOrElse {
        return@withContext AudioTagEmbedResult.ReadOnlyOrUnavailable
      }
      val format = detectFormat(file.name, rawBytes)
      if (format == AudioTagFormat.UNSUPPORTED) {
        return@withContext AudioTagEmbedResult.UnsupportedFormat
      }
      val rewritten = runCatching { rewriteBytesForFormat(rawBytes, format, payload) }.getOrElse { err ->
        return@withContext AudioTagEmbedResult.Failed(err.message ?: "Encoding error")
      }
      val temp = File(file.parentFile, ".${file.name}.aurix_tmp")
      val wrote = runCatching {
        FileOutputStream(temp).use { fos ->
          fos.write(rewritten)
          fos.flush()
        }
        if (temp.renameTo(file)) {
          true
        } else {
          FileOutputStream(file, false).use { fos ->
            fos.write(rewritten)
            fos.flush()
          }
          temp.delete()
          true
        }
      }.getOrElse {
        temp.delete()
        false
      }
      if (!wrote) {
        return@withContext AudioTagEmbedResult.ReadOnlyOrUnavailable
      }
      runCatching {
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), null, null)
      }
      return@withContext AudioTagEmbedResult.Success(
        format = format,
        embeddedCover = payload.coverBytes != null
      )
    }

    if (parsedUri.scheme.equals("content", ignoreCase = true)) {
      val rawBytes = runCatching {
        context.contentResolver.openInputStream(parsedUri)?.use { input ->
          val lenCheck = ByteArrayOutputStream()
          val buf = ByteArray(16 * 1024)
          var total = 0
          while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_FILE_BYTES) error("File too large")
            lenCheck.write(buf, 0, read)
          }
          lenCheck.toByteArray()
        }
      }.getOrNull() ?: return@withContext AudioTagEmbedResult.ReadOnlyOrUnavailable

      val format = detectFormat(parsedUri.toString(), rawBytes)
      if (format == AudioTagFormat.UNSUPPORTED) {
        return@withContext AudioTagEmbedResult.UnsupportedFormat
      }
      val rewritten = runCatching { rewriteBytesForFormat(rawBytes, format, payload) }.getOrElse { err ->
        return@withContext AudioTagEmbedResult.Failed(err.message ?: "Encoding error")
      }
      val wrote = runCatching {
        val pfd = context.contentResolver.openFileDescriptor(parsedUri, "rw")
          ?: context.contentResolver.openFileDescriptor(parsedUri, "w")
          ?: return@runCatching false
        pfd.use { descriptor ->
          FileOutputStream(descriptor.fileDescriptor).use { fos ->
            fos.channel.truncate(0L)
            fos.write(rewritten)
            fos.flush()
          }
        }
        true
      }.getOrElse { false }
      return@withContext if (wrote) {
        AudioTagEmbedResult.Success(format = format, embeddedCover = payload.coverBytes != null)
      } else {
        AudioTagEmbedResult.ReadOnlyOrUnavailable
      }
    }

    AudioTagEmbedResult.NonLocalSource
  }

  fun rewriteBytesForFormat(
    originalBytes: ByteArray,
    format: AudioTagFormat,
    payload: AudioTagPayload
  ): ByteArray {
    return when (format) {
      AudioTagFormat.MP3 -> rewriteMp3Id3v23(originalBytes, payload)
      AudioTagFormat.M4A_MP4 -> rewriteMp4Atoms(originalBytes, payload)
      AudioTagFormat.FLAC -> rewriteFlacBlocks(originalBytes, payload)
      AudioTagFormat.UNSUPPORTED -> originalBytes
    }
  }

  // -------------------------------------------------------------------------
  // MP3 / ID3v2.3 Writer
  // -------------------------------------------------------------------------

  private fun rewriteMp3Id3v23(source: ByteArray, payload: AudioTagPayload): ByteArray {
    val audioOffset = findMp3AudioPayloadOffset(source)
    val framesOut = ByteArrayOutputStream()

    payload.title?.let { writeId3v23TextFrame(framesOut, "TIT2", it) }
    payload.artist?.let { writeId3v23TextFrame(framesOut, "TPE1", it) }
    payload.album?.let { writeId3v23TextFrame(framesOut, "TALB", it) }
    payload.year?.let { writeId3v23TextFrame(framesOut, "TYER", it) }
    payload.genre?.let { writeId3v23TextFrame(framesOut, "TCON", it) }
    payload.coverBytes?.takeIf { it.isNotEmpty() }?.let { cover ->
      writeId3v23ApicFrame(framesOut, payload.coverMimeType, cover)
    }

    val framesBytes = framesOut.toByteArray()
    val header = ByteArray(10)
    header[0] = 'I'.code.toByte()
    header[1] = 'D'.code.toByte()
    header[2] = '3'.code.toByte()
    header[3] = 0x03 // ID3v2.3
    header[4] = 0x00
    header[5] = 0x00
    encodeSynchsafeInt(framesBytes.size, header, 6)

    val out = ByteArrayOutputStream(header.size + framesBytes.size + (source.size - audioOffset))
    out.write(header)
    out.write(framesBytes)
    out.write(source, audioOffset, source.size - audioOffset)
    return out.toByteArray()
  }

  internal fun findMp3AudioPayloadOffset(bytes: ByteArray): Int {
    if (bytes.size >= 10 &&
      bytes[0] == 'I'.code.toByte() &&
      bytes[1] == 'D'.code.toByte() &&
      bytes[2] == '3'.code.toByte()
    ) {
      val flags = bytes[5].toInt() and 0xFF
      val tagSize = ((bytes[6].toInt() and 0x7F) shl 21) or
        ((bytes[7].toInt() and 0x7F) shl 14) or
        ((bytes[8].toInt() and 0x7F) shl 7) or
        (bytes[9].toInt() and 0x7F)
      val footerSize = if ((flags and 0x10) != 0) 10 else 0
      return (10 + tagSize + footerSize).coerceIn(0, bytes.size)
    }
    return 0
  }

  private fun writeId3v23TextFrame(out: ByteArrayOutputStream, frameId: String, text: String) {
    val utf16Bytes = text.toByteArray(StandardCharsets.UTF_16LE)
    val frameBody = ByteArray(1 + 2 + utf16Bytes.size + 2)
    frameBody[0] = 0x01 // UTF-16 with BOM
    frameBody[1] = 0xFF.toByte()
    frameBody[2] = 0xFE.toByte()
    System.arraycopy(utf16Bytes, 0, frameBody, 3, utf16Bytes.size)
    // trailing 2-byte null terminator (already 0x00, 0x00)
    writeId3v23RawFrame(out, frameId, frameBody)
  }

  private fun writeId3v23ApicFrame(out: ByteArrayOutputStream, mimeType: String, imageBytes: ByteArray) {
    val mimeBytes = mimeType.toByteArray(StandardCharsets.ISO_8859_1)
    // [0x00 UTF/Latin1][mime][\0][0x03 Front Cover][\0 empty desc][imageBytes]
    val frameBody = ByteArray(1 + mimeBytes.size + 1 + 1 + 1 + imageBytes.size)
    var pos = 0
    frameBody[pos++] = 0x00
    System.arraycopy(mimeBytes, 0, frameBody, pos, mimeBytes.size)
    pos += mimeBytes.size
    frameBody[pos++] = 0x00 // MIME terminator
    frameBody[pos++] = 0x03 // Picture type: Front Cover
    frameBody[pos++] = 0x00 // Empty description null terminator
    System.arraycopy(imageBytes, 0, frameBody, pos, imageBytes.size)
    writeId3v23RawFrame(out, "APIC", frameBody)
  }

  private fun writeId3v23RawFrame(out: ByteArrayOutputStream, frameId: String, body: ByteArray) {
    val idBytes = frameId.toByteArray(StandardCharsets.ISO_8859_1)
    out.write(idBytes, 0, 4)
    val sizeBuf = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(body.size).array()
    out.write(sizeBuf)
    out.write(0x00)
    out.write(0x00)
    out.write(body)
  }

  private fun encodeSynchsafeInt(value: Int, dst: ByteArray, offset: Int) {
    dst[offset] = ((value shr 21) and 0x7F).toByte()
    dst[offset + 1] = ((value shr 14) and 0x7F).toByte()
    dst[offset + 2] = ((value shr 7) and 0x7F).toByte()
    dst[offset + 3] = (value and 0x7F).toByte()
  }

  // -------------------------------------------------------------------------
  // M4A / MP4 ISO BMFF Atom Writer (with stco / co64 chunk offset shifting)
  // -------------------------------------------------------------------------

  private data class Mp4Box(
    val type: String,
    val start: Int,
    val size: Int,
    val headerSize: Int
  ) {
    val payloadStart: Int get() = start + headerSize
    val payloadSize: Int get() = (size - headerSize).coerceAtLeast(0)
    val end: Int get() = start + size
  }

  private fun parseMp4Boxes(bytes: ByteArray, from: Int, to: Int): List<Mp4Box> {
    val boxes = mutableListOf<Mp4Box>()
    var offset = from
    while (offset + 8 <= to) {
      val rawSize = readIntBE(bytes, offset).toLong() and 0xFFFFFFFFL
      val type = String(bytes, offset + 4, 4, StandardCharsets.ISO_8859_1)
      val headerSize: Int
      val actualSize: Int
      if (rawSize == 1L && offset + 16 <= to) {
        headerSize = 16
        val ext = ByteBuffer.wrap(bytes, offset + 8, 8).order(ByteOrder.BIG_ENDIAN).long
        if (ext < 16L || ext > (to - offset).toLong()) break
        actualSize = ext.toInt()
      } else if (rawSize == 0L) {
        headerSize = 8
        actualSize = to - offset
      } else {
        if (rawSize < 8L || rawSize > (to - offset).toLong()) break
        headerSize = 8
        actualSize = rawSize.toInt()
      }
      boxes.add(Mp4Box(type = type, start = offset, size = actualSize, headerSize = headerSize))
      offset += actualSize
    }
    return boxes
  }

  private fun rewriteMp4Atoms(source: ByteArray, payload: AudioTagPayload): ByteArray {
    val topBoxes = parseMp4Boxes(source, 0, source.size)
    val moovIdx = topBoxes.indexOfFirst { it.type == "moov" }
    if (moovIdx < 0) error("Invalid M4A/MP4 container: missing moov box")

    val moovBox = topBoxes[moovIdx]
    val mdatIdx = topBoxes.indexOfFirst { it.type == "mdat" }
    val moovPrecedesMdat = mdatIdx < 0 || moovIdx < mdatIdx

    val updatedMoovRaw = rebuildMoovWithIlst(
      moovPayload = source.copyOfRange(moovBox.payloadStart, moovBox.end),
      payload = payload
    )
    val newMoovBoxBytes = wrapMp4Box("moov", updatedMoovRaw)
    val delta = newMoovBoxBytes.size - moovBox.size

    val finalMoovBytes = if (moovPrecedesMdat && delta != 0) {
      shiftMoovChunkOffsets(newMoovBoxBytes, delta.toLong())
    } else {
      newMoovBoxBytes
    }

    val out = ByteArrayOutputStream(source.size + delta)
    for (i in topBoxes.indices) {
      val box = topBoxes[i]
      if (i == moovIdx) {
        out.write(finalMoovBytes)
      } else {
        out.write(source, box.start, box.size)
      }
    }
    return out.toByteArray()
  }

  private fun rebuildMoovWithIlst(moovPayload: ByteArray, payload: AudioTagPayload): ByteArray {
    val moovChildren = parseMp4Boxes(moovPayload, 0, moovPayload.size)
    val udtaBox = moovChildren.firstOrNull { it.type == "udta" }
    val newUdtaBytes = if (udtaBox != null) {
      rebuildUdtaWithMeta(
        udtaPayload = moovPayload.copyOfRange(udtaBox.payloadStart, udtaBox.end),
        payload = payload
      )
    } else {
      wrapMp4Box("udta", wrapMetaBox(emptyList(), payload))
    }

    val out = ByteArrayOutputStream()
    var wroteUdta = false
    for (child in moovChildren) {
      if (child.type == "udta") {
        out.write(newUdtaBytes)
        wroteUdta = true
      } else {
        out.write(moovPayload, child.start, child.size)
      }
    }
    if (!wroteUdta) {
      out.write(newUdtaBytes)
    }
    return out.toByteArray()
  }

  private fun rebuildUdtaWithMeta(udtaPayload: ByteArray, payload: AudioTagPayload): ByteArray {
    val udtaChildren = parseMp4Boxes(udtaPayload, 0, udtaPayload.size)
    val metaBox = udtaChildren.firstOrNull { it.type == "meta" }
    val existingIlstChildren = if (metaBox != null && metaBox.payloadSize >= 4) {
      val metaBody = udtaPayload.copyOfRange(metaBox.payloadStart + 4, metaBox.end)
      val metaSub = parseMp4Boxes(metaBody, 0, metaBody.size)
      val ilst = metaSub.firstOrNull { it.type == "ilst" }
      if (ilst != null) {
        val ilstBody = metaBody.copyOfRange(ilst.payloadStart, ilst.end)
        parseMp4Boxes(ilstBody, 0, ilstBody.size).map { item ->
          item.type to ilstBody.copyOfRange(item.start, item.end)
        }
      } else {
        emptyList()
      }
    } else {
      emptyList()
    }

    val newMetaBox = wrapMetaBox(existingIlstChildren, payload)
    val out = ByteArrayOutputStream()
    var wroteMeta = false
    for (child in udtaChildren) {
      if (child.type == "meta") {
        out.write(newMetaBox)
        wroteMeta = true
      } else {
        out.write(udtaPayload, child.start, child.size)
      }
    }
    if (!wroteMeta) {
      out.write(newMetaBox)
    }
    return wrapMp4Box("udta", out.toByteArray())
  }

  private fun wrapMetaBox(
    existingIlstItems: List<Pair<String, ByteArray>>,
    payload: AudioTagPayload
  ): ByteArray {
    val replacedKeys = buildSet {
      if (payload.title != null) add("\u00A9nam")
      if (payload.artist != null) add("\u00A9ART")
      if (payload.album != null) add("\u00A9alb")
      if (payload.year != null) add("\u00A9day")
      if (payload.genre != null) add("\u00A9gen")
      if (payload.coverBytes != null) add("covr")
    }

    val ilstOut = ByteArrayOutputStream()
    existingIlstItems.forEach { (itemType, rawItemBytes) ->
      if (itemType !in replacedKeys) {
        ilstOut.write(rawItemBytes)
      }
    }
    payload.title?.let { ilstOut.write(buildMp4TextIlstItem("\u00A9nam", it)) }
    payload.artist?.let { ilstOut.write(buildMp4TextIlstItem("\u00A9ART", it)) }
    payload.album?.let { ilstOut.write(buildMp4TextIlstItem("\u00A9alb", it)) }
    payload.year?.let { ilstOut.write(buildMp4TextIlstItem("\u00A9day", it)) }
    payload.genre?.let { ilstOut.write(buildMp4TextIlstItem("\u00A9gen", it)) }
    payload.coverBytes?.takeIf { it.isNotEmpty() }?.let { cover ->
      val typeCode = if (payload.coverMimeType.contains("png", ignoreCase = true)) 14 else 13
      ilstOut.write(buildMp4DataIlstItem("covr", typeCode, cover))
    }

    // Standard Apple meta hdlr box
    val hdlrPayload = ByteArrayOutputStream().apply {
      write(ByteArray(4)) // version/flags
      write(ByteArray(4)) // pre_defined
      write("mdir".toByteArray(StandardCharsets.ISO_8859_1))
      write("appl".toByteArray(StandardCharsets.ISO_8859_1))
      write(ByteArray(12)) // reserved + empty name
    }.toByteArray()

    val metaPayload = ByteArrayOutputStream().apply {
      write(ByteArray(4)) // fullbox version + flags = 0
      write(wrapMp4Box("hdlr", hdlrPayload))
      write(wrapMp4Box("ilst", ilstOut.toByteArray()))
    }.toByteArray()
    return wrapMp4Box("meta", metaPayload)
  }

  private fun buildMp4TextIlstItem(itemType: String, text: String): ByteArray {
    return buildMp4DataIlstItem(itemType, 1, text.toByteArray(StandardCharsets.UTF_8))
  }

  private fun buildMp4DataIlstItem(itemType: String, dataTypeCode: Int, dataBytes: ByteArray): ByteArray {
    val dataPayload = ByteArray(8 + dataBytes.size)
    // Bytes 0..3: version(0) + type indicator (e.g., 1=UTF8, 13=JPEG, 14=PNG)
    writeIntBE(dataPayload, 0, dataTypeCode)
    // Bytes 4..7: locale(0)
    System.arraycopy(dataBytes, 0, dataPayload, 8, dataBytes.size)
    val dataBox = wrapMp4Box("data", dataPayload)
    val itemTypeBytes = itemType.toByteArray(StandardCharsets.ISO_8859_1)
    val box = ByteArray(8 + dataBox.size)
    writeIntBE(box, 0, box.size)
    System.arraycopy(itemTypeBytes, 0, box, 4, 4)
    System.arraycopy(dataBox, 0, box, 8, dataBox.size)
    return box
  }

  private fun wrapMp4Box(type: String, payload: ByteArray): ByteArray {
    val box = ByteArray(8 + payload.size)
    writeIntBE(box, 0, box.size)
    val typeBytes = type.toByteArray(StandardCharsets.ISO_8859_1)
    System.arraycopy(typeBytes, 0, box, 4, 4)
    System.arraycopy(payload, 0, box, 8, payload.size)
    return box
  }

  private fun shiftMoovChunkOffsets(moovBoxBytes: ByteArray, delta: Long): ByteArray {
    val copy = moovBoxBytes.copyOf()
    val rootBoxes = parseMp4Boxes(copy, 0, copy.size)
    if (rootBoxes.isNotEmpty()) {
      shiftContainerBoxesRecursive(copy, rootBoxes.first().payloadStart, rootBoxes.first().end, delta)
    }
    return copy
  }

  private fun shiftContainerBoxesRecursive(
    bytes: ByteArray,
    from: Int,
    to: Int,
    delta: Long
  ) {
    val children = parseMp4Boxes(bytes, from, to)
    for (box in children) {
      when (box.type) {
        "trak", "mdia", "minf", "stbl" -> {
          shiftContainerBoxesRecursive(bytes, box.payloadStart, box.end, delta)
        }
        "stco" -> {
          val p = box.payloadStart
          if (box.payloadSize >= 8) {
            val count = readIntBE(bytes, p + 4)
            for (idx in 0 until count) {
              val entryOffset = p + 8 + idx * 4
              if (entryOffset + 4 > box.end) break
              val oldOff = readIntBE(bytes, entryOffset).toLong() and 0xFFFFFFFFL
              writeIntBE(bytes, entryOffset, (oldOff + delta).coerceAtLeast(0L).toInt())
            }
          }
        }
        "co64" -> {
          val p = box.payloadStart
          if (box.payloadSize >= 8) {
            val count = readIntBE(bytes, p + 4)
            for (idx in 0 until count) {
              val entryOffset = p + 8 + idx * 8
              if (entryOffset + 8 > box.end) break
              val oldOff = ByteBuffer.wrap(bytes, entryOffset, 8).order(ByteOrder.BIG_ENDIAN).long
              ByteBuffer.wrap(bytes, entryOffset, 8).order(ByteOrder.BIG_ENDIAN)
                .putLong((oldOff + delta).coerceAtLeast(0L))
            }
          }
        }
      }
    }
  }

  // -------------------------------------------------------------------------
  // FLAC Metadata Block Writer (VORBIS_COMMENT + PICTURE)
  // -------------------------------------------------------------------------

  private fun rewriteFlacBlocks(source: ByteArray, payload: AudioTagPayload): ByteArray {
    if (source.size < 8 ||
      source[0] != 'f'.code.toByte() || source[1] != 'L'.code.toByte() ||
      source[2] != 'a'.code.toByte() || source[3] != 'C'.code.toByte()
    ) {
      error("Invalid FLAC file header")
    }

    val preservedBlocks = mutableListOf<Pair<Int, ByteArray>>()
    var pos = 4
    var isLast = false
    while (!isLast && pos + 4 <= source.size) {
      val hdr = source[pos].toInt() and 0xFF
      isLast = (hdr and 0x80) != 0
      val blockType = hdr and 0x7F
      val blockSize = ((source[pos + 1].toInt() and 0xFF) shl 16) or
        ((source[pos + 2].toInt() and 0xFF) shl 8) or
        (source[pos + 3].toInt() and 0xFF)
      pos += 4
      if (pos + blockSize > source.size) break
      val body = source.copyOfRange(pos, pos + blockSize)
      pos += blockSize
      // Drop old VORBIS_COMMENT (4) and PICTURE (6) & PADDING (1); keep STREAMINFO (0) & others
      if (blockType != 4 && blockType != 6 && blockType != 1) {
        preservedBlocks.add(blockType to body)
      }
    }
    val audioFramesOffset = pos

    val outBlocks = mutableListOf<Pair<Int, ByteArray>>()
    outBlocks.addAll(preservedBlocks)

    val vorbisComments = buildList {
      payload.title?.let { add("TITLE=$it") }
      payload.artist?.let { add("ARTIST=$it") }
      payload.album?.let { add("ALBUM=$it") }
      payload.year?.let { add("DATE=$it") }
      payload.genre?.let { add("GENRE=$it") }
    }
    if (vorbisComments.isNotEmpty()) {
      outBlocks.add(4 to buildVorbisCommentBlock(vorbisComments))
    }

    payload.coverBytes?.takeIf { it.isNotEmpty() }?.let { cover ->
      outBlocks.add(
        6 to buildFlacPictureBlock(
          mimeType = payload.coverMimeType,
          width = payload.coverWidth,
          height = payload.coverHeight,
          imageBytes = cover
        )
      )
    }

    val out = ByteArrayOutputStream(source.size + 4096)
    out.write(byteArrayOf('f'.code.toByte(), 'L'.code.toByte(), 'a'.code.toByte(), 'C'.code.toByte()))
    outBlocks.forEachIndexed { index, (blockType, body) ->
      val lastFlag = if (index == outBlocks.lastIndex) 0x80 else 0x00
      out.write(lastFlag or (blockType and 0x7F))
      out.write((body.size shr 16) and 0xFF)
      out.write((body.size shr 8) and 0xFF)
      out.write(body.size and 0xFF)
      out.write(body)
    }
    out.write(source, audioFramesOffset, source.size - audioFramesOffset)
    return out.toByteArray()
  }

  private fun buildVorbisCommentBlock(comments: List<String>): ByteArray {
    val vendor = "AURIX".toByteArray(StandardCharsets.UTF_8)
    val out = ByteArrayOutputStream()
    writeIntLE(out, vendor.size)
    out.write(vendor)
    writeIntLE(out, comments.size)
    comments.forEach { comment ->
      val raw = comment.toByteArray(StandardCharsets.UTF_8)
      writeIntLE(out, raw.size)
      out.write(raw)
    }
    return out.toByteArray()
  }

  private fun buildFlacPictureBlock(
    mimeType: String,
    width: Int,
    height: Int,
    imageBytes: ByteArray
  ): ByteArray {
    val mimeBytes = mimeType.toByteArray(StandardCharsets.US_ASCII)
    val out = ByteArrayOutputStream(32 + mimeBytes.size + imageBytes.size)
    writeIntBE(out, 3) // Front Cover
    writeIntBE(out, mimeBytes.size)
    out.write(mimeBytes)
    writeIntBE(out, 0) // description length
    writeIntBE(out, width)
    writeIntBE(out, height)
    writeIntBE(out, 24) // color depth
    writeIntBE(out, 0) // indexed colors
    writeIntBE(out, imageBytes.size)
    out.write(imageBytes)
    return out.toByteArray()
  }

  // -------------------------------------------------------------------------
  // Helpers & Artwork Loader
  // -------------------------------------------------------------------------

  private data class NormalizedCoverData(
    val bytes: ByteArray,
    val mimeType: String,
    val width: Int,
    val height: Int
  )

  private fun loadNormalizedCoverBytes(
    context: Context,
    artworkSource: String?
  ): NormalizedCoverData? {
    val raw = artworkSource?.trim().orEmpty()
    if (raw.isBlank() || raw == APP_ICON_ARTWORK) return null
    val uri = if (raw.startsWith("/")) Uri.fromFile(File(raw)) else runCatching { Uri.parse(raw) }.getOrNull()
    if (uri == null) return null

    val inputBytes = when {
      uri.scheme.equals("file", ignoreCase = true) || raw.startsWith("/") -> {
        val f = File(uri.path ?: raw)
        if (!f.exists() || !f.canRead()) null else runCatching { FileInputStream(f).use { it.readBytes() } }.getOrNull()
      }
      uri.scheme.equals("content", ignoreCase = true) -> {
        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
      }
      else -> null
    } ?: return null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
      return parseRawImageHeaderFallback(inputBytes)
    }

    val isPng = bounds.outMimeType?.equals("image/png", ignoreCase = true) == true || isPngBytes(inputBytes)
    val isJpeg = bounds.outMimeType?.equals("image/jpeg", ignoreCase = true) == true || isJpegBytes(inputBytes)
    val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
    // Keep crisp HD covers (up to 1400px) without bloating audio files
    if (maxSide <= 1400 && (isPng || isJpeg)) {
      return NormalizedCoverData(
        bytes = inputBytes,
        mimeType = if (isPng) "image/png" else "image/jpeg",
        width = bounds.outWidth,
        height = bounds.outHeight
      )
    }

    val decoded = BitmapFactory.decodeByteArray(inputBytes, 0, inputBytes.size) ?: return null
    val ratio = 1400f / maxOf(decoded.width, decoded.height).coerceAtLeast(1)
    val scaled = if (ratio < 1f) {
      Bitmap.createScaledBitmap(
        decoded,
        (decoded.width * ratio).toInt().coerceAtLeast(1),
        (decoded.height * ratio).toInt().coerceAtLeast(1),
        true
      )
    } else {
      decoded
    }
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
    val outWidth = scaled.width
    val outHeight = scaled.height
    if (scaled !== decoded) decoded.recycle()
    scaled.recycle()
    return NormalizedCoverData(
      bytes = out.toByteArray(),
      mimeType = "image/jpeg",
      width = outWidth,
      height = outHeight
    )
  }

  private fun isPngBytes(bytes: ByteArray): Boolean =
    bytes.size >= 24 &&
      (bytes[0].toInt() and 0xFF) == 0x89 &&
      bytes[1] == 'P'.code.toByte() &&
      bytes[2] == 'N'.code.toByte() &&
      bytes[3] == 'G'.code.toByte()

  private fun isJpegBytes(bytes: ByteArray): Boolean =
    bytes.size >= 4 &&
      (bytes[0].toInt() and 0xFF) == 0xFF &&
      (bytes[1].toInt() and 0xFF) == 0xD8 &&
      (bytes[2].toInt() and 0xFF) == 0xFF

  private fun parseRawImageHeaderFallback(bytes: ByteArray): NormalizedCoverData? {
    if (bytes.size > 2_500_000) return null
    if (isPngBytes(bytes) && bytes[12] == 'I'.code.toByte() && bytes[13] == 'H'.code.toByte() &&
      bytes[14] == 'D'.code.toByte() && bytes[15] == 'R'.code.toByte()
    ) {
      val w = readIntBE(bytes, 16)
      val h = readIntBE(bytes, 20)
      if (w in 1..1400 && h in 1..1400) {
        return NormalizedCoverData(bytes = bytes, mimeType = "image/png", width = w, height = h)
      }
    }
    if (isJpegBytes(bytes)) {
      var pos = 2
      while (pos + 4 < bytes.size) {
        while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) != 0xFF) pos++
        while (pos < bytes.size && (bytes[pos].toInt() and 0xFF) == 0xFF) pos++
        if (pos >= bytes.size) break
        val marker = bytes[pos].toInt() and 0xFF
        pos++
        if (marker == 0xD9 || marker == 0xDA) break
        if (marker in 0xD0..0xD8 || marker == 0x01 || marker == 0x00) continue
        if (pos + 2 > bytes.size) break
        val segLen = ((bytes[pos].toInt() and 0xFF) shl 8) or (bytes[pos + 1].toInt() and 0xFF)
        if (segLen < 2 || pos + segLen > bytes.size) break
        if (marker in listOf(0xC0, 0xC1, 0xC2, 0xC3, 0xC5, 0xC6, 0xC7, 0xC9, 0xCA, 0xCB, 0xCD, 0xCE, 0xCF) &&
          segLen >= 7
        ) {
          val h = ((bytes[pos + 3].toInt() and 0xFF) shl 8) or (bytes[pos + 4].toInt() and 0xFF)
          val w = ((bytes[pos + 5].toInt() and 0xFF) shl 8) or (bytes[pos + 6].toInt() and 0xFF)
          if (w in 1..1400 && h in 1..1400) {
            return NormalizedCoverData(bytes = bytes, mimeType = "image/jpeg", width = w, height = h)
          }
        }
        pos += segLen
      }
      return NormalizedCoverData(bytes = bytes, mimeType = "image/jpeg", width = 0, height = 0)
    }
    return null
  }

  private fun readIntBE(bytes: ByteArray, offset: Int): Int {
    return ((bytes[offset].toInt() and 0xFF) shl 24) or
      ((bytes[offset + 1].toInt() and 0xFF) shl 16) or
      ((bytes[offset + 2].toInt() and 0xFF) shl 8) or
      (bytes[offset + 3].toInt() and 0xFF)
  }

  private fun writeIntBE(bytes: ByteArray, offset: Int, value: Int) {
    bytes[offset] = ((value shr 24) and 0xFF).toByte()
    bytes[offset + 1] = ((value shr 16) and 0xFF).toByte()
    bytes[offset + 2] = ((value shr 8) and 0xFF).toByte()
    bytes[offset + 3] = (value and 0xFF).toByte()
  }

  private fun writeIntBE(out: ByteArrayOutputStream, value: Int) {
    out.write((value shr 24) and 0xFF)
    out.write((value shr 16) and 0xFF)
    out.write((value shr 8) and 0xFF)
    out.write(value and 0xFF)
  }

  private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
    out.write(value and 0xFF)
    out.write((value shr 8) and 0xFF)
    out.write((value shr 16) and 0xFF)
    out.write((value shr 24) and 0xFF)
  }
}
