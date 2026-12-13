package com.example.share

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.data.StreamHeaderRegistry
import com.example.data.YoutubeExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.min
import kotlin.math.roundToInt

internal data class EncodedAudioSample(
  val bytes: ByteArray,
  val presentationTimeUs: Long,
  val flags: Int
)

internal data class PreparedAudioTrack(
  val format: MediaFormat,
  val samples: List<EncodedAudioSample>,
  val actualStartMs: Long
)

/**
 * Extracts a bounded segment (default 10s) from any local, content://, downloaded, or remote
 * HTTP/YouTube audio source and transcodes it into an MP4-safe AAC-LC track with smooth
 * fade-in/fade-out and strictly monotonic timestamps starting at 0us.
 */
internal object LyricVideoAudioExtractor {
  private const val TAG = "LyricVideoAudio"
  private const val DEFAULT_USER_AGENT =
    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
  private const val MAX_REMOTE_CACHE_BYTES = 32L * 1024L * 1024L
  private const val FADE_IN_MS = 200L
  private const val FADE_OUT_MS = 450L
  private const val CODEC_TIMEOUT_US = 10_000L

  internal fun clampStartTimeUs(
    requestedStartUs: Long,
    trackDurationUs: Long,
    clipDurationUs: Long
  ): Long {
    val safeRequested = requestedStartUs.coerceAtLeast(0L)
    if (trackDurationUs <= 0L) return safeRequested
    if (trackDurationUs <= clipDurationUs) return 0L
    return safeRequested.coerceIn(0L, trackDurationUs - clipDurationUs)
  }

  suspend fun prepareAudioClip(
    context: Context,
    audioSource: String?,
    requestedStartMs: Long,
    clipDurationMs: Long,
    onProgress: (Float) -> Unit = {}
  ): PreparedAudioTrack? = withContext(Dispatchers.IO) {
    val rawSource = audioSource?.trim().orEmpty()
    if (rawSource.isBlank()) return@withContext null

    var tempRemoteFile: File? = null
    try {
      onProgress(0.05f)
      val resolvedSource = resolvePlayableAudioSource(rawSource) ?: return@withContext null
      coroutineContext.ensureActive()

      val (extractor, openedFis, downloadedFile) = openExtractorForSource(context, resolvedSource)
        ?: return@withContext null
      tempRemoteFile = downloadedFile

      try {
        val audioTrackIndex = findAudioTrackIndex(extractor)
        if (audioTrackIndex < 0) {
          Log.w(TAG, "No audio track found in source: $resolvedSource")
          return@withContext null
        }

        extractor.selectTrack(audioTrackIndex)
        val inputFormat = extractor.getTrackFormat(audioTrackIndex)
        val inputMime = inputFormat.getString(MediaFormat.KEY_MIME).orEmpty()
        if (inputMime.isBlank()) return@withContext null

        val trackDurationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
          runCatching { inputFormat.getLong(MediaFormat.KEY_DURATION) }.getOrDefault(-1L)
        } else {
          -1L
        }
        val clipDurationUs = clipDurationMs.coerceAtLeast(1_000L) * 1_000L
        val startUs = clampStartTimeUs(
          requestedStartUs = requestedStartMs.coerceAtLeast(0L) * 1_000L,
          trackDurationUs = trackDurationUs,
          clipDurationUs = clipDurationUs
        )
        val actualStartMs = startUs / 1_000L

        onProgress(0.18f)

        val transcoded = runCatching {
          transcodeTrackToAac(
            extractor = extractor,
            inputFormat = inputFormat,
            inputMime = inputMime,
            startUs = startUs,
            clipDurationMs = clipDurationMs.coerceAtLeast(1_000L),
            actualStartMs = actualStartMs,
            onProgress = { p -> onProgress(0.18f + p * 0.78f) }
          )
        }.onFailure { err ->
          Log.w(TAG, "Audio transcode failed for $inputMime: ${err.message}", err)
        }.getOrNull()

        if (transcoded != null && transcoded.samples.isNotEmpty()) {
          onProgress(1f)
          return@withContext transcoded
        }

        // Fallback: if input is already AAC (audio/mp4a-latm), copy compressed packets directly
        if (inputMime.equals(MediaFormat.MIMETYPE_AUDIO_AAC, ignoreCase = true)) {
          val copied = runCatching {
            copyRawAacPackets(
              extractor = extractor,
              inputFormat = inputFormat,
              startUs = startUs,
              clipDurationUs = clipDurationUs,
              actualStartMs = actualStartMs
            )
          }.onFailure { err ->
            Log.w(TAG, "Direct AAC fallback failed: ${err.message}", err)
          }.getOrNull()
          if (copied != null && copied.samples.isNotEmpty()) {
            onProgress(1f)
            return@withContext copied
          }
        }

        null
      } finally {
        runCatching { extractor.release() }
        runCatching { openedFis?.close() }
      }
    } catch (e: Exception) {
      Log.w(TAG, "Failed to prepare audio clip for video export: ${e.message}", e)
      null
    } finally {
      runCatching { tempRemoteFile?.delete() }
    }
  }

  private suspend fun resolvePlayableAudioSource(rawSource: String): String? {
    val isUnresolvedYoutubeWatch =
      rawSource.contains("youtube.com/watch", ignoreCase = true) ||
        rawSource.contains("youtu.be/", ignoreCase = true)
    if (!isUnresolvedYoutubeWatch) return rawSource

    val videoId = YoutubeExtractor.extractVideoId(rawSource) ?: return null
    val resolved = runCatching {
      YoutubeExtractor.extractFreshWorkingFormat(videoId = videoId, preferredExtension = "m4a")
    }.getOrNull() ?: return null

    StreamHeaderRegistry.register(resolved.streamUrl, resolved.requiredUserAgent)
    return resolved.streamUrl
  }

  private data class OpenedExtractor(
    val extractor: MediaExtractor,
    val fileInputStream: FileInputStream? = null,
    val tempDownloadedFile: File? = null
  )

  private suspend fun openExtractorForSource(
    context: Context,
    source: String
  ): OpenedExtractor? {
    val lower = source.lowercase()
    return when {
      lower.startsWith("content://") -> {
        val extractor = MediaExtractor()
        try {
          extractor.setDataSource(context, Uri.parse(source), null)
          OpenedExtractor(extractor = extractor)
        } catch (e: Exception) {
          runCatching { extractor.release() }
          Log.w(TAG, "Failed to open content:// audio source: ${e.message}")
          null
        }
      }

      lower.startsWith("http://") || lower.startsWith("https://") -> {
        val headers = mapOf(
          "User-Agent" to (StreamHeaderRegistry.resolveUserAgent(source) ?: DEFAULT_USER_AGENT)
        )
        val directExtractor = MediaExtractor()
        val directOpened = runCatching {
          directExtractor.setDataSource(source, headers)
          findAudioTrackIndex(directExtractor) >= 0
        }.getOrDefault(false)

        if (directOpened) {
          OpenedExtractor(extractor = directExtractor)
        } else {
          runCatching { directExtractor.release() }
          val cachedFile = downloadRemoteAudioToCache(context, source, headers["User-Agent"] ?: DEFAULT_USER_AGENT)
            ?: return null
          val fileExtractor = MediaExtractor()
          var fis: FileInputStream? = null
          try {
            fis = FileInputStream(cachedFile)
            fileExtractor.setDataSource(fis.fd)
            OpenedExtractor(
              extractor = fileExtractor,
              fileInputStream = fis,
              tempDownloadedFile = cachedFile
            )
          } catch (e: Exception) {
            runCatching { fileExtractor.release() }
            runCatching { fis?.close() }
            runCatching { cachedFile.delete() }
            Log.w(TAG, "Failed to open cached remote audio file: ${e.message}")
            null
          }
        }
      }

      else -> {
        val filePath = if (lower.startsWith("file://")) {
          Uri.parse(source).path.orEmpty()
        } else {
          source
        }
        val file = File(filePath)
        if (!file.exists() || file.length() <= 0L) {
          Log.w(TAG, "Local audio file missing or empty: $filePath")
          return null
        }
        val extractor = MediaExtractor()
        var fis: FileInputStream? = null
        try {
          fis = FileInputStream(file)
          extractor.setDataSource(fis.fd)
          OpenedExtractor(extractor = extractor, fileInputStream = fis)
        } catch (e: Exception) {
          runCatching { extractor.release() }
          runCatching { fis?.close() }
          Log.w(TAG, "Failed to open local file audio source: ${e.message}")
          null
        }
      }
    }
  }

  private suspend fun downloadRemoteAudioToCache(
    context: Context,
    urlString: String,
    userAgent: String
  ): File? {
    val cacheDir = File(context.cacheDir, "shared_lyrics_video_audio").apply {
      if (!exists()) mkdirs()
    }
    val tempFile = File(cacheDir, "audio_tmp_${System.currentTimeMillis()}.bin")
    var connection: HttpURLConnection? = null
    return try {
      connection = (URL(urlString).openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 15_000
        readTimeout = 20_000
        instanceFollowRedirects = true
        setRequestProperty("User-Agent", userAgent)
        setRequestProperty("Accept", "*/*")
      }
      val code = connection.responseCode
      if (code !in 200..299) {
        tempFile.delete()
        return null
      }
      connection.inputStream.use { input ->
        FileOutputStream(tempFile).use { output ->
          val buffer = ByteArray(16 * 1024)
          var totalRead = 0L
          while (true) {
            coroutineContext.ensureActive()
            val read = input.read(buffer)
            if (read <= 0) break
            output.write(buffer, 0, read)
            totalRead += read
            if (totalRead >= MAX_REMOTE_CACHE_BYTES) break
          }
          output.flush()
        }
      }
      if (tempFile.length() > 0L) tempFile else {
        tempFile.delete()
        null
      }
    } catch (e: Exception) {
      runCatching { tempFile.delete() }
      Log.w(TAG, "Remote audio cache download failed: ${e.message}")
      null
    } finally {
      runCatching { connection?.disconnect() }
    }
  }

  private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
    for (i in 0 until extractor.trackCount) {
      val format = extractor.getTrackFormat(i)
      val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
      if (mime.startsWith("audio/", ignoreCase = true)) {
        return i
      }
    }
    return -1
  }

  private suspend fun transcodeTrackToAac(
    extractor: MediaExtractor,
    inputFormat: MediaFormat,
    inputMime: String,
    startUs: Long,
    clipDurationMs: Long,
    actualStartMs: Long,
    onProgress: (Float) -> Unit
  ): PreparedAudioTrack? {
    val isRawPcm = inputMime.equals(MediaFormat.MIMETYPE_AUDIO_RAW, ignoreCase = true)
    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)

    var decoder: MediaCodec? = null
    var encoder: MediaCodec? = null

    try {
      var decodedSampleRate = inputFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, 44_100)
      var decodedChannels = inputFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, 2)
        .coerceAtLeast(1)
      var decodedPcmEncoding = readPcmEncoding(inputFormat)

      var outputSampleRate = normalizeAacSampleRate(decodedSampleRate)
      var outputChannels = decodedChannels.coerceIn(1, 2)
      var targetTotalFrames = (clipDurationMs * outputSampleRate.toLong()) / 1_000L
      var fadeInFrames = (FADE_IN_MS * outputSampleRate.toLong()) / 1_000L
      var fadeOutFrames = (FADE_OUT_MS * outputSampleRate.toLong()) / 1_000L

      val encodedSamples = ArrayList<EncodedAudioSample>(512)
      var encoderOutputFormat: MediaFormat? = null
      val encBufferInfo = MediaCodec.BufferInfo()
      var lastEncodedAudioPtsUs = -1L
      var totalOutputFramesFed = 0L

      fun ensureEncoderStarted() {
        if (encoder != null) return
        outputSampleRate = normalizeAacSampleRate(decodedSampleRate)
        outputChannels = decodedChannels.coerceIn(1, 2)
        targetTotalFrames = (clipDurationMs * outputSampleRate.toLong()) / 1_000L
        fadeInFrames = (FADE_IN_MS * outputSampleRate.toLong()) / 1_000L
        fadeOutFrames = (FADE_OUT_MS * outputSampleRate.toLong()) / 1_000L

        val bitRate = if (outputChannels == 1) 128_000 else 160_000
        val aacFormat = MediaFormat.createAudioFormat(
          MediaFormat.MIMETYPE_AUDIO_AAC,
          outputSampleRate,
          outputChannels
        ).apply {
          setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
          setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
          setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 65_536)
        }
        val aacEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
        aacEncoder.configure(aacFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
        aacEncoder.start()
        encoder = aacEncoder
      }

      fun drainEncoder(waitForEos: Boolean) {
        val activeEncoder = encoder ?: return
        var emptyAttempts = 0
        while (true) {
          val outIdx = activeEncoder.dequeueOutputBuffer(encBufferInfo, if (waitForEos) CODEC_TIMEOUT_US else 0L)
          when {
            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
              if (!waitForEos) break
              emptyAttempts++
              if (emptyAttempts > 150) break
            }

            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              encoderOutputFormat = activeEncoder.outputFormat
            }

            outIdx >= 0 -> {
              emptyAttempts = 0
              val outBuf = activeEncoder.getOutputBuffer(outIdx)
              val isConfig = (encBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
              val isEos = (encBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
              if (outBuf != null && encBufferInfo.size > 0 && !isConfig) {
                val packet = ByteArray(encBufferInfo.size)
                outBuf.position(encBufferInfo.offset)
                outBuf.limit(encBufferInfo.offset + encBufferInfo.size)
                outBuf.get(packet)

                val rawPts = encBufferInfo.presentationTimeUs.coerceAtLeast(0L)
                val safePts = if (rawPts <= lastEncodedAudioPtsUs) lastEncodedAudioPtsUs + 1L else rawPts
                lastEncodedAudioPtsUs = safePts

                encodedSamples.add(
                  EncodedAudioSample(
                    bytes = packet,
                    presentationTimeUs = safePts,
                    flags = encBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM.inv()
                  )
                )
              }
              activeEncoder.releaseOutputBuffer(outIdx, false)
              if (isEos) break
            }
          }
        }
      }

      fun feedNormalizedPcmShorts(
        pcmShorts: ShortArray,
        sampleCount: Int
      ): Boolean {
        if (sampleCount <= 0) return totalOutputFramesFed >= targetTotalFrames
        ensureEncoderStarted()
        val activeEncoder = encoder ?: return true

        val remainingFrames = (targetTotalFrames - totalOutputFramesFed).coerceAtLeast(0L)
        if (remainingFrames <= 0L) return true

        val availableFrames = sampleCount / outputChannels
        val framesToUse = min(availableFrames.toLong(), remainingFrames).toInt()
        if (framesToUse <= 0) return true

        val totalShortsToUse = framesToUse * outputChannels
        val pcmBytes = ByteArray(totalShortsToUse * 2)
        val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)

        for (frame in 0 until framesToUse) {
          val globalFrame = totalOutputFramesFed + frame
          val gain = computeFadeGain(
            frameIndex = globalFrame,
            totalFrames = targetTotalFrames,
            fadeInFrames = fadeInFrames,
            fadeOutFrames = fadeOutFrames
          )
          val baseIdx = frame * outputChannels
          for (ch in 0 until outputChannels) {
            val scaled = (pcmShorts[baseIdx + ch] * gain).roundToInt()
              .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
              .toShort()
            bb.putShort(scaled)
          }
        }

        val bytesPerFrame = outputChannels * 2
        var offset = 0
        var stallCount = 0
        while (offset < pcmBytes.size) {
          val inIdx = activeEncoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
          if (inIdx >= 0) {
            stallCount = 0
            val inBuf = activeEncoder.getInputBuffer(inIdx) ?: continue
            inBuf.clear()
            val maxAligned = (inBuf.remaining() / bytesPerFrame) * bytesPerFrame
            val chunkBytes = min(pcmBytes.size - offset, maxAligned.coerceAtLeast(bytesPerFrame))
            inBuf.put(pcmBytes, offset, chunkBytes)
            val chunkFrames = chunkBytes / bytesPerFrame
            val ptsUs = (totalOutputFramesFed * 1_000_000L) / outputSampleRate.toLong()
            activeEncoder.queueInputBuffer(inIdx, 0, chunkBytes, ptsUs, 0)
            totalOutputFramesFed += chunkFrames
            offset += chunkBytes
            drainEncoder(waitForEos = false)
          } else {
            drainEncoder(waitForEos = false)
            stallCount++
            if (stallCount > 200) break
          }
        }

        onProgress((totalOutputFramesFed.toFloat() / targetTotalFrames.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f))
        return totalOutputFramesFed >= targetTotalFrames
      }

      fun processDecodedChunk(
        rawBytes: ByteArray,
        chunkPtsUs: Long
      ): Boolean {
        if (rawBytes.isEmpty()) return false
        val rawShorts = decodePcmBytesToShorts(rawBytes, decodedPcmEncoding)
        if (rawShorts.isEmpty()) return false

        val totalDecodedFrames = rawShorts.size / decodedChannels
        if (totalDecodedFrames <= 0) return false

        val chunkDurationUs = (totalDecodedFrames.toLong() * 1_000_000L) / decodedSampleRate.coerceAtLeast(1).toLong()
        var startFrameOffset = 0
        if (startUs > 0L && chunkPtsUs >= 0L && totalOutputFramesFed == 0L) {
          if (chunkPtsUs + chunkDurationUs <= startUs) {
            // Entire pre-roll buffer falls before requested clip start
            return false
          }
          if (chunkPtsUs < startUs) {
            val skipUs = startUs - chunkPtsUs
            startFrameOffset = ((skipUs * decodedSampleRate.toLong()) / 1_000_000L)
              .toInt()
              .coerceIn(0, totalDecodedFrames - 1)
          }
        }

        val trimmedShorts = if (startFrameOffset > 0) {
          rawShorts.copyOfRange(startFrameOffset * decodedChannels, totalDecodedFrames * decodedChannels)
        } else {
          rawShorts
        }

        val stereoOrMonoShorts = downmixToAtMostStereo(trimmedShorts, decodedChannels)
        val outCh = decodedChannels.coerceIn(1, 2)
        val targetRate = normalizeAacSampleRate(decodedSampleRate)
        val normalizedShorts = if (decodedSampleRate != targetRate) {
          resamplePcm16(stereoOrMonoShorts, decodedSampleRate, targetRate, outCh)
        } else {
          stereoOrMonoShorts
        }

        return feedNormalizedPcmShorts(normalizedShorts, normalizedShorts.size)
      }

      if (isRawPcm) {
        val readBuffer = ByteBuffer.allocate(32 * 1024)
        while (true) {
          coroutineContext.ensureActive()
          readBuffer.clear()
          val sampleSize = extractor.readSampleData(readBuffer, 0)
          if (sampleSize < 0) break
          val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
          val bytes = ByteArray(sampleSize)
          readBuffer.position(0)
          readBuffer.get(bytes, 0, sampleSize)
          val reachedTarget = processDecodedChunk(bytes, ptsUs)
          extractor.advance()
          if (reachedTarget) break
        }
      } else {
        val activeDecoder = MediaCodec.createDecoderByType(inputMime)
        decoder = activeDecoder
        activeDecoder.configure(inputFormat, null, null, 0)
        activeDecoder.start()

        val decBufferInfo = MediaCodec.BufferInfo()
        var extractorDone = false
        var decoderDone = false
        var idleRounds = 0

        while (!decoderDone) {
          coroutineContext.ensureActive()

          if (!extractorDone) {
            val inIdx = activeDecoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
            if (inIdx >= 0) {
              val inBuf = activeDecoder.getInputBuffer(inIdx)
              if (inBuf != null) {
                inBuf.clear()
                val sampleSize = extractor.readSampleData(inBuf, 0)
                if (sampleSize < 0) {
                  activeDecoder.queueInputBuffer(
                    inIdx,
                    0,
                    0,
                    0L,
                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                  )
                  extractorDone = true
                } else {
                  val sampleTimeUs = extractor.sampleTime.coerceAtLeast(0L)
                  activeDecoder.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs, 0)
                  extractor.advance()
                  // Stop reading far past the clip end (allow 1.2s headroom for decoder buffering)
                  if (sampleTimeUs > startUs + clipDurationMs * 1_000L + 1_200_000L) {
                    val eosIdx = activeDecoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
                    if (eosIdx >= 0) {
                      activeDecoder.queueInputBuffer(
                        eosIdx,
                        0,
                        0,
                        sampleTimeUs,
                        MediaCodec.BUFFER_FLAG_END_OF_STREAM
                      )
                      extractorDone = true
                    }
                  }
                }
              }
            }
          }

          val outIdx = activeDecoder.dequeueOutputBuffer(decBufferInfo, CODEC_TIMEOUT_US)
          when {
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              val newFormat = activeDecoder.outputFormat
              decodedSampleRate = newFormat.getIntegerOrDefault(MediaFormat.KEY_SAMPLE_RATE, decodedSampleRate)
              decodedChannels = newFormat.getIntegerOrDefault(MediaFormat.KEY_CHANNEL_COUNT, decodedChannels)
                .coerceAtLeast(1)
              decodedPcmEncoding = readPcmEncoding(newFormat)
              idleRounds = 0
            }

            outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
              idleRounds++
              if (extractorDone && idleRounds > 150) {
                decoderDone = true
              }
            }

            outIdx >= 0 -> {
              idleRounds = 0
              val outBuf = activeDecoder.getOutputBuffer(outIdx)
              val isEos = (decBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
              var reachedTarget = false
              if (outBuf != null && decBufferInfo.size > 0) {
                val pcmBytes = ByteArray(decBufferInfo.size)
                outBuf.position(decBufferInfo.offset)
                outBuf.limit(decBufferInfo.offset + decBufferInfo.size)
                outBuf.get(pcmBytes)
                reachedTarget = processDecodedChunk(pcmBytes, decBufferInfo.presentationTimeUs)
              }
              activeDecoder.releaseOutputBuffer(outIdx, false)
              if (isEos || reachedTarget) {
                decoderDone = true
              }
            }
          }
        }
      }

      val activeEncoder = encoder
      if (activeEncoder != null) {
        var eosQueued = false
        for (attempt in 0 until 60) {
          val inIdx = activeEncoder.dequeueInputBuffer(CODEC_TIMEOUT_US)
          if (inIdx >= 0) {
            val ptsUs = (totalOutputFramesFed * 1_000_000L) / outputSampleRate.coerceAtLeast(1).toLong()
            activeEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            eosQueued = true
            break
          }
          drainEncoder(waitForEos = false)
        }
        if (eosQueued) {
          drainEncoder(waitForEos = true)
        } else {
          drainEncoder(waitForEos = false)
        }
      }

      val finalFormat = encoderOutputFormat
      if (finalFormat == null || encodedSamples.isEmpty()) {
        return null
      }

      return PreparedAudioTrack(
        format = finalFormat,
        samples = encodedSamples,
        actualStartMs = actualStartMs
      )
    } finally {
      runCatching { decoder?.stop() }
      runCatching { decoder?.release() }
      runCatching { encoder?.stop() }
      runCatching { encoder?.release() }
    }
  }

  private fun copyRawAacPackets(
    extractor: MediaExtractor,
    inputFormat: MediaFormat,
    startUs: Long,
    clipDurationUs: Long,
    actualStartMs: Long
  ): PreparedAudioTrack? {
    extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
    val maxBufSize = inputFormat.getIntegerOrDefault(MediaFormat.KEY_MAX_INPUT_SIZE, 128 * 1024)
      .coerceIn(16 * 1024, 512 * 1024)
    val readBuf = ByteBuffer.allocate(maxBufSize)
    val samples = ArrayList<EncodedAudioSample>(512)
    var basePtsUs = -1L
    var lastPtsUs = -1L

    while (true) {
      readBuf.clear()
      val size = extractor.readSampleData(readBuf, 0)
      if (size < 0) break
      val sampleTimeUs = extractor.sampleTime
      if (sampleTimeUs < 0L) {
        extractor.advance()
        continue
      }
      if (startUs > 0L && sampleTimeUs < startUs - 50_000L) {
        extractor.advance()
        continue
      }
      if (basePtsUs < 0L) {
        basePtsUs = sampleTimeUs
      }
      val relativePtsUs = (sampleTimeUs - basePtsUs).coerceAtLeast(0L)
      if (relativePtsUs > clipDurationUs) break

      val safePts = if (relativePtsUs <= lastPtsUs) lastPtsUs + 1L else relativePtsUs
      lastPtsUs = safePts

      val bytes = ByteArray(size)
      readBuf.position(0)
      readBuf.get(bytes, 0, size)
      val rawFlags = extractor.sampleFlags
      val codecFlags = if ((rawFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
        MediaCodec.BUFFER_FLAG_KEY_FRAME
      } else {
        0
      }
      samples.add(EncodedAudioSample(bytes = bytes, presentationTimeUs = safePts, flags = codecFlags))
      extractor.advance()
    }

    if (samples.isEmpty()) return null
    return PreparedAudioTrack(
      format = inputFormat,
      samples = samples,
      actualStartMs = actualStartMs
    )
  }

  private fun computeFadeGain(
    frameIndex: Long,
    totalFrames: Long,
    fadeInFrames: Long,
    fadeOutFrames: Long
  ): Float {
    var gain = 1f
    if (fadeInFrames > 0L && frameIndex < fadeInFrames) {
      gain = (frameIndex.toFloat() / fadeInFrames.toFloat()).coerceIn(0f, 1f)
    }
    val remaining = totalFrames - frameIndex
    if (fadeOutFrames > 0L && remaining < fadeOutFrames) {
      val outGain = (remaining.toFloat() / fadeOutFrames.toFloat()).coerceIn(0f, 1f)
      gain = min(gain, outGain)
    }
    return gain
  }

  private fun readPcmEncoding(format: MediaFormat): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
      return runCatching { format.getInteger(MediaFormat.KEY_PCM_ENCODING) }
        .getOrDefault(AudioFormat.ENCODING_PCM_16BIT)
    }
    return AudioFormat.ENCODING_PCM_16BIT
  }

  private fun decodePcmBytesToShorts(bytes: ByteArray, pcmEncoding: Int): ShortArray {
    return when (pcmEncoding) {
      AudioFormat.ENCODING_PCM_FLOAT -> {
        val count = bytes.size / 4
        val out = ShortArray(count)
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) {
          val sample = bb.float.coerceIn(-1f, 1f)
          out[i] = (sample * Short.MAX_VALUE).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
        }
        out
      }

      AudioFormat.ENCODING_PCM_8BIT -> {
        val out = ShortArray(bytes.size)
        for (i in bytes.indices) {
          val unsigned = bytes[i].toInt() and 0xFF
          out[i] = ((unsigned - 128) shl 8).toShort()
        }
        out
      }

      else -> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && pcmEncoding == AudioFormat.ENCODING_PCM_24BIT_PACKED) {
          val count = bytes.size / 3
          val out = ShortArray(count)
          for (i in 0 until count) {
            val base = i * 3
            val mid = bytes[base + 1].toInt() and 0xFF
            val hi = bytes[base + 2].toInt() // sign-extended
            out[i] = ((hi shl 8) or mid).toShort()
          }
          out
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && pcmEncoding == AudioFormat.ENCODING_PCM_32BIT) {
          val count = bytes.size / 4
          val out = ShortArray(count)
          val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
          for (i in 0 until count) {
            out[i] = (bb.int shr 16).toShort()
          }
          out
        } else {
          // Standard ENCODING_PCM_16BIT
          val count = bytes.size / 2
          val out = ShortArray(count)
          ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(out)
          out
        }
      }
    }
  }

  private fun downmixToAtMostStereo(samples: ShortArray, channels: Int): ShortArray {
    if (channels <= 2) return samples
    val frames = samples.size / channels
    val out = ShortArray(frames * 2)
    for (f in 0 until frames) {
      val base = f * channels
      out[f * 2] = samples[base]
      out[f * 2 + 1] = samples[base + 1]
    }
    return out
  }

  private fun normalizeAacSampleRate(sampleRate: Int): Int {
    return when {
      sampleRate in 8_000..48_000 -> sampleRate
      sampleRate > 48_000 -> 48_000
      else -> 44_100
    }
  }

  private fun resamplePcm16(
    input: ShortArray,
    inRate: Int,
    outRate: Int,
    channels: Int
  ): ShortArray {
    if (inRate == outRate || inRate <= 0 || outRate <= 0) return input
    val inFrames = input.size / channels
    if (inFrames <= 1) return input
    val outFrames = ((inFrames.toLong() * outRate.toLong()) / inRate.toLong()).toInt().coerceAtLeast(1)
    val output = ShortArray(outFrames * channels)
    val ratio = inRate.toDouble() / outRate.toDouble()
    for (f in 0 until outFrames) {
      val srcPos = f * ratio
      val idx0 = srcPos.toInt().coerceIn(0, inFrames - 1)
      val idx1 = (idx0 + 1).coerceIn(0, inFrames - 1)
      val frac = (srcPos - idx0).toFloat()
      val outBase = f * channels
      val inBase0 = idx0 * channels
      val inBase1 = idx1 * channels
      for (ch in 0 until channels) {
        val s0 = input[inBase0 + ch].toFloat()
        val s1 = input[inBase1 + ch].toFloat()
        output[outBase + ch] = (s0 + (s1 - s0) * frac).roundToInt()
          .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
          .toShort()
      }
    }
    return output
  }

  private fun MediaFormat.getIntegerOrDefault(key: String, default: Int): Int {
    return if (containsKey(key)) {
      runCatching { getInteger(key) }.getOrDefault(default)
    } else {
      default
    }
  }
}
