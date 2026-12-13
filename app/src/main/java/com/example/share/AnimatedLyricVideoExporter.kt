package com.example.share

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.lyrics.LyricsAnimationStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

enum class VideoRenderPhase {
  PREPARING_AUDIO,
  RENDERING_VIDEO,
  FINALIZING
}

data class VideoRenderProgress(
  val progress: Float,
  val phase: VideoRenderPhase = VideoRenderPhase.RENDERING_VIDEO,
  val currentFrame: Int = 0,
  val totalFrames: Int = AnimatedLyricVideoExporter.TOTAL_FRAMES,
  val estimatedRemainingMs: Long? = null
)

object AnimatedLyricVideoExporter {
  const val MIN_CLIP_DURATION_SECONDS = 10
  const val MAX_CLIP_DURATION_SECONDS = 30
  const val CLIP_DURATION_SECONDS = 10
  const val CLIP_DURATION_MS = 10_000L
  const val CLIP_FPS = 24
  const val TOTAL_FRAMES = CLIP_DURATION_SECONDS * CLIP_FPS // 240 frames for 10s default
  const val VIDEO_WIDTH_PX = 720

  fun clampClipDurationSeconds(seconds: Int): Int {
    return seconds.coerceIn(MIN_CLIP_DURATION_SECONDS, MAX_CLIP_DURATION_SECONDS)
  }

  fun totalFramesForDuration(durationSeconds: Int): Int {
    return clampClipDurationSeconds(durationSeconds) * CLIP_FPS
  }

  fun resolveVideoDimensions(aspect: ShareCardAspect): Pair<Int, Int> {
    val rawHeight = (VIDEO_WIDTH_PX / aspect.ratio).roundToInt()
    // H.264 encoders require even width and height (multiples of 2 required)
    val evenWidth = (VIDEO_WIDTH_PX / 2) * 2
    val evenHeight = ((rawHeight + 1) / 2) * 2
    return evenWidth to evenHeight
  }

  fun computeVinylRotationDegrees(
    frameIndex: Int,
    totalFrames: Int = TOTAL_FRAMES,
    clipDurationMs: Long = CLIP_DURATION_MS
  ): Float {
    if (totalFrames <= 0) return 0f
    // Consistent vinyl spin speed: 1 full 360-degree revolution every 5 seconds (2 revs per 10s)
    val elapsedMs = (frameIndex.toFloat() / totalFrames.toFloat()) * clipDurationMs.coerceAtLeast(1000L).toFloat()
    return ((elapsedMs / 5000f) * 360f) % 360f
  }

  fun computeMeshDriftPhaseRadians(
    frameIndex: Int,
    totalFrames: Int = TOTAL_FRAMES,
    clipDurationMs: Long = CLIP_DURATION_MS
  ): Float {
    if (totalFrames <= 0) return 0f
    // One full ambient drift cycle every 10 seconds regardless of chosen 10-30s clip length
    val elapsedMs = (frameIndex.toFloat() / totalFrames.toFloat()) * clipDurationMs.coerceAtLeast(1000L).toFloat()
    return (elapsedMs / 10_000f) * (2.0 * PI).toFloat()
  }

  fun buildClipAnimFrameForTimestamp(
    data: ShareCardData,
    lyricsAnimationStyle: LyricsAnimationStyle,
    elapsedClipMs: Long,
    clipDurationMs: Long = CLIP_DURATION_MS,
    selectedLineTimestampsMs: List<Long> = emptyList(),
    clipStartMs: Long = 0L,
    lyricOffsetMs: Long = 0L
  ): ShareCardLyricsAnimFrame? {
    val lineCount = data.selectedLines.size.coerceIn(0, 5)
    if (data.mode != ShareCardMode.LYRICS || lineCount == 0) return null

    val safeDuration = clipDurationMs.coerceAtLeast(1000L)
    val clampedElapsed = elapsedClipMs.coerceIn(0L, safeDuration - 1L)
    val caretVisible = ((clampedElapsed / 420L) % 2L) == 0L

    // If synced timestamps are provided and span cleanly inside the audio clip, lock lyric
    // transitions directly to the actual song timestamps so vocals and text stay in sync.
    if (selectedLineTimestampsMs.size >= lineCount) {
      val lineTimes = selectedLineTimestampsMs.take(lineCount)
      if (lineTimes.all { it >= 0L }) {
        val relativeTimes = lineTimes.map { ts -> (ts - lyricOffsetMs) - clipStartMs }
        val isMonotonic = (1 until relativeTimes.size).all { i -> relativeTimes[i] >= relativeTimes[i - 1] }
        val fitsInsideClip = relativeTimes.first() in -2_000L..4_500L &&
          relativeTimes.last() in 0L..(safeDuration + 1_500L)
        if (isMonotonic && fitsInsideClip) {
          var activeIdx = 0
          for (i in relativeTimes.indices) {
            if (relativeTimes[i] <= clampedElapsed + 80L) {
              activeIdx = i
            }
          }
          val prevIdx = if (activeIdx > 0) activeIdx - 1 else -1
          val lineStart = relativeTimes[activeIdx].coerceAtLeast(0L)
          val lineEnd = if (activeIdx + 1 < lineCount) {
            relativeTimes[activeIdx + 1].coerceAtLeast(lineStart + 400L)
          } else {
            safeDuration
          }
          val lineDurationMs = (lineEnd - lineStart).coerceAtLeast(400L)
          val lineElapsedMs = (clampedElapsed - lineStart).coerceIn(0L, lineDurationMs)
          return ShareCardLyricsAnimFrame(
            style = lyricsAnimationStyle,
            activeLineIndex = activeIdx,
            previousLineIndex = prevIdx,
            elapsedMs = lineElapsedMs,
            lineDurationMs = lineDurationMs,
            caretVisible = caretVisible
          )
        }
      }
    }

    val perLineDurationMs = (safeDuration / lineCount).coerceAtLeast(500L)
    val activeIdx = ((clampedElapsed / perLineDurationMs).toInt()).coerceIn(0, lineCount - 1)
    val prevIdx = if (activeIdx > 0) activeIdx - 1 else -1
    val lineElapsedMs = (clampedElapsed % perLineDurationMs).coerceAtLeast(0L)

    return ShareCardLyricsAnimFrame(
      style = lyricsAnimationStyle,
      activeLineIndex = activeIdx,
      previousLineIndex = prevIdx,
      elapsedMs = lineElapsedMs,
      lineDurationMs = perLineDurationMs,
      caretVisible = caretVisible
    )
  }

  fun renderAnimatedClipFrame(
    canvas: Canvas,
    widthPx: Int,
    heightPx: Int,
    data: ShareCardData,
    lyricsAnimationStyle: LyricsAnimationStyle,
    frameIndex: Int,
    totalFrames: Int = TOTAL_FRAMES,
    clipDurationMs: Long = CLIP_DURATION_MS,
    selectedLineTimestampsMs: List<Long> = emptyList(),
    clipStartMs: Long = 0L,
    lyricOffsetMs: Long = 0L
  ) {
    val safeDurationMs = clipDurationMs.coerceAtLeast(1000L)
    val elapsedMs = (frameIndex.toLong() * safeDurationMs) / totalFrames.coerceAtLeast(1)
    val driftPhase = computeMeshDriftPhaseRadians(frameIndex, totalFrames, safeDurationMs)
    val animFrame = buildClipAnimFrameForTimestamp(
      data = data,
      lyricsAnimationStyle = lyricsAnimationStyle,
      elapsedClipMs = elapsedMs,
      clipDurationMs = safeDurationMs,
      selectedLineTimestampsMs = selectedLineTimestampsMs,
      clipStartMs = clipStartMs,
      lyricOffsetMs = lyricOffsetMs
    )

    ShareCardRenderer.draw(
      canvas = canvas,
      widthPx = widthPx,
      heightPx = heightPx,
      data = data,
      driftPhaseRadians = driftPhase,
      lyricsAnimFrame = animFrame
    )

    // Draw live animated vinyl & waveform HUD badge in top-right corner of the video frame
    drawAnimatedVinylWaveformOverlay(
      canvas = canvas,
      widthPx = widthPx,
      heightPx = heightPx,
      data = data,
      frameIndex = frameIndex,
      totalFrames = totalFrames,
      clipDurationMs = safeDurationMs
    )
  }

  private fun drawAnimatedVinylWaveformOverlay(
    canvas: Canvas,
    widthPx: Int,
    heightPx: Int,
    data: ShareCardData,
    frameIndex: Int,
    totalFrames: Int,
    clipDurationMs: Long
  ) {
    val scale = widthPx / 1080f
    val accentArgb = data.swatches.vibrant.toArgb()
    val progress = (frameIndex.toFloat() / totalFrames.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val vinylAngle = computeVinylRotationDegrees(frameIndex, totalFrames, clipDurationMs)

    val pillWidth = 228f * scale
    val pillHeight = 68f * scale
    val pillRight = widthPx - 58f * scale
    val pillLeft = pillRight - pillWidth
    val pillTop = 58f * scale
    val pillBottom = pillTop + pillHeight
    val pillRect = RectF(pillLeft, pillTop, pillRight, pillBottom)

    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(165, 10, 14, 24)
      style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(110, 255, 255, 255)
      style = Paint.Style.STROKE
      strokeWidth = 2f * scale
    }
    canvas.drawRoundRect(pillRect, pillHeight * 0.5f, pillHeight * 0.5f, bgPaint)
    canvas.drawRoundRect(pillRect, pillHeight * 0.5f, pillHeight * 0.5f, borderPaint)

    // Mini spinning vinyl disc inside left of badge
    val discRadius = 22f * scale
    val discCx = pillLeft + 34f * scale
    val discCy = pillRect.centerY()

    val save = canvas.save()
    canvas.rotate(vinylAngle, discCx, discCy)
    val discPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(245, 20, 23, 31)
      style = Paint.Style.FILL
    }
    canvas.drawCircle(discCx, discCy, discRadius, discPaint)

    val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.argb(90, 255, 255, 255)
      style = Paint.Style.STROKE
      strokeWidth = 1.6f * scale
    }
    canvas.drawArc(
      RectF(discCx - discRadius * 0.72f, discCy - discRadius * 0.72f, discCx + discRadius * 0.72f, discCy + discRadius * 0.72f),
      20f,
      110f,
      false,
      groovePaint
    )
    canvas.drawArc(
      RectF(discCx - discRadius * 0.72f, discCy - discRadius * 0.72f, discCx + discRadius * 0.72f, discCy + discRadius * 0.72f),
      200f,
      110f,
      false,
      groovePaint
    )

    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = accentArgb
      style = Paint.Style.FILL
    }
    canvas.drawCircle(discCx, discCy, discRadius * 0.38f, labelPaint)
    val holePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.BLACK
      style = Paint.Style.FILL
    }
    canvas.drawCircle(discCx, discCy, discRadius * 0.13f, holePaint)
    canvas.restoreToCount(save)

    // Progress ring around the mini vinyl
    val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = accentArgb
      style = Paint.Style.STROKE
      strokeWidth = 3f * scale
      strokeCap = Paint.Cap.ROUND
    }
    val arcRadius = discRadius + 3.5f * scale
    canvas.drawArc(
      RectF(discCx - arcRadius, discCy - arcRadius, discCx + arcRadius, discCy + arcRadius),
      -90f,
      360f * progress,
      false,
      arcPaint
    )

    // Animated 10-bar beat waveform on the right side of the badge
    val barCount = 10
    val barWidth = 6.2f * scale
    val barGap = 4.6f * scale
    val maxBarHeight = 32f * scale
    val minBarHeight = 8f * scale
    var barX = discCx + discRadius + 18f * scale
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = android.graphics.Color.WHITE
      style = Paint.Style.FILL
    }

    for (b in 0 until barCount) {
      val wave = 0.5f + 0.5f * sin(frameIndex * 0.34f + b * 0.75f)
      val barH = minBarHeight + (maxBarHeight - minBarHeight) * wave
      val top = discCy - barH * 0.5f
      val bottom = discCy + barH * 0.5f
      barPaint.color = if (b % 2 == 0) accentArgb else android.graphics.Color.argb(230, 255, 255, 255)
      canvas.drawRoundRect(
        RectF(barX, top, barX + barWidth, bottom),
        barWidth * 0.5f,
        barWidth * 0.5f,
        barPaint
      )
      barX += barWidth + barGap
    }
  }

  /**
   * Encodes a 10–30 second H.264 + AAC MP4 video clip using Android's native MediaCodec + MediaMuxer
   * with [EglVideoInputSurface] so every frame receives an exact synthetic 24fps timestamp and zero
   * frames are dropped by hardware rate control.
   */
  suspend fun renderAnimatedVideoFile(
    context: Context,
    data: ShareCardData,
    lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
    clipDurationSeconds: Int = CLIP_DURATION_SECONDS,
    audioSource: String? = null,
    clipStartMs: Long = 0L,
    selectedLineTimestampsMs: List<Long> = emptyList(),
    lyricOffsetMs: Long = 0L,
    onProgress: (Float) -> Unit = {},
    onRenderProgress: (VideoRenderProgress) -> Unit = {}
  ): File {
    val safeDurationSec = clampClipDurationSeconds(clipDurationSeconds)
    val clipDurationMs = safeDurationSec * 1_000L
    val totalFrames = safeDurationSec * CLIP_FPS

    fun emitProgress(
      progress: Float,
      phase: VideoRenderPhase,
      currentFrame: Int = 0,
      estimatedRemainingMs: Long? = null
    ) {
      val clamped = progress.coerceIn(0f, 1f)
      onProgress(clamped)
      onRenderProgress(
        VideoRenderProgress(
          progress = clamped,
          phase = phase,
          currentFrame = currentFrame,
          totalFrames = totalFrames,
          estimatedRemainingMs = estimatedRemainingMs
        )
      )
    }

    // 1. Prepare the AAC-LC song clip first (0%..15% progress) so we already have the audio
    //    MediaFormat (with CSD-0) before starting MediaMuxer and can interleave A/V cleanly.
    val preparedAudio: PreparedAudioTrack? = if (!audioSource.isNullOrBlank()) {
      emitProgress(0.01f, VideoRenderPhase.PREPARING_AUDIO, 0, null)
      runCatching {
        LyricVideoAudioExtractor.prepareAudioClip(
          context = context,
          audioSource = audioSource,
          requestedStartMs = clipStartMs,
          clipDurationMs = clipDurationMs,
          onProgress = { p ->
            emitProgress(
              progress = (p * 0.15f).coerceIn(0.01f, 0.15f),
              phase = VideoRenderPhase.PREPARING_AUDIO,
              currentFrame = 0,
              estimatedRemainingMs = null
            )
          }
        )
      }.onFailure { err ->
        Log.w("AnimatedLyricVideo", "Proceeding without audio track: ${err.message}", err)
      }.getOrNull()
    } else {
      null
    }

    val effectiveClipStartMs = preparedAudio?.actualStartMs ?: clipStartMs.coerceAtLeast(0L)
    val videoProgressStart = if (preparedAudio != null) 0.15f else 0f
    val videoProgressSpan = if (preparedAudio != null) 0.82f else 0.97f

    // 2. Run EGL + MediaCodec encoding on a single dedicated OS thread so EGLContext thread
    //    affinity is strictly preserved across the entire render lifecycle.
    return Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { encodeDispatcher ->
      withContext(encodeDispatcher) {
        val (widthPx, heightPx) = resolveVideoDimensions(data.aspect)
        val shareDir = File(context.cacheDir, "shared_lyrics_video").apply {
          if (!exists()) mkdirs()
          listFiles()?.forEach { old -> runCatching { old.delete() } }
        }
        val outFile = File(shareDir, "aurix_lyric_clip_${System.currentTimeMillis()}.mp4")

        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, widthPx, heightPx).apply {
          setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
          setInteger(MediaFormat.KEY_BIT_RATE, 4_200_000)
          setInteger(MediaFormat.KEY_FRAME_RATE, CLIP_FPS)
          setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            setInteger(MediaFormat.KEY_MAX_B_FRAMES, 0)
          }
        }

        val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null
        var eglInputSurface: EglVideoInputSurface? = null
        var frameBitmap: Bitmap? = null
        var muxerStarted = false
        var videoTrackIndex = -1
        var audioTrackIndex = -1
        var encodedVideoFrameCount = 0L
        var firstVideoPtsUs = -1L
        var lastVideoPtsUs = -1L
        var nextAudioSampleIdx = 0

        try {
          encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          val surface = encoder.createInputSurface()
          inputSurface = surface
          eglInputSurface = runCatching {
            EglVideoInputSurface(surface = surface, widthPx = widthPx, heightPx = heightPx)
          }.onFailure { err ->
            Log.w("AnimatedLyricVideo", "EGL surface init failed, using Canvas fallback: ${err.message}")
          }.getOrNull()
          val usingEgl = eglInputSurface != null
          if (usingEgl) {
            frameBitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
          }
          encoder.start()

          val activeMuxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
          muxer = activeMuxer
          val videoBufferInfo = MediaCodec.BufferInfo()
          val audioBufferInfo = MediaCodec.BufferInfo()

          fun writeAudioSamplesUpTo(maxPtsUs: Long) {
            if (!muxerStarted || audioTrackIndex < 0 || preparedAudio == null) return
            val samples = preparedAudio.samples
            while (nextAudioSampleIdx < samples.size) {
              val sample = samples[nextAudioSampleIdx]
              if (sample.presentationTimeUs > maxPtsUs) break
              audioBufferInfo.set(
                0,
                sample.bytes.size,
                sample.presentationTimeUs,
                sample.flags
              )
              activeMuxer.writeSampleData(audioTrackIndex, ByteBuffer.wrap(sample.bytes), audioBufferInfo)
              nextAudioSampleIdx++
            }
          }

          fun drainEncoder(endOfStream: Boolean) {
            if (endOfStream) {
              encoder.signalEndOfInputStream()
            }
            var emptyEosRetries = 0
            val timeoutUs = if (endOfStream) 10_000L else 0L
            while (true) {
              val outIdx = encoder.dequeueOutputBuffer(videoBufferInfo, timeoutUs)
              if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!endOfStream) break
                emptyEosRetries++
                if (emptyEosRetries > 200) break
              } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                if (!muxerStarted) {
                  videoTrackIndex = activeMuxer.addTrack(encoder.outputFormat)
                  if (preparedAudio != null) {
                    audioTrackIndex = runCatching {
                      activeMuxer.addTrack(preparedAudio.format)
                    }.onFailure { err ->
                      Log.w("AnimatedLyricVideo", "Unable to add AAC track to MP4 muxer: ${err.message}", err)
                    }.getOrDefault(-1)
                  }
                  activeMuxer.start()
                  muxerStarted = true
                }
              } else if (outIdx >= 0) {
                emptyEosRetries = 0
                val encodedData = encoder.getOutputBuffer(outIdx)
                if (encodedData != null) {
                  if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                    videoBufferInfo.size = 0
                  }
                  if (videoBufferInfo.size > 0 && muxerStarted) {
                    val targetPtsUs = if (usingEgl && videoBufferInfo.presentationTimeUs >= 0L) {
                      if (firstVideoPtsUs < 0L) {
                        firstVideoPtsUs = videoBufferInfo.presentationTimeUs
                      }
                      (videoBufferInfo.presentationTimeUs - firstVideoPtsUs).coerceAtLeast(0L)
                    } else {
                      (encodedVideoFrameCount * 1_000_000L) / CLIP_FPS.toLong()
                    }
                    val safePtsUs = if (targetPtsUs <= lastVideoPtsUs) lastVideoPtsUs + 1L else targetPtsUs
                    videoBufferInfo.presentationTimeUs = safePtsUs
                    lastVideoPtsUs = safePtsUs
                    encodedVideoFrameCount++

                    encodedData.position(videoBufferInfo.offset)
                    encodedData.limit(videoBufferInfo.offset + videoBufferInfo.size)
                    activeMuxer.writeSampleData(videoTrackIndex, encodedData, videoBufferInfo)
                    writeAudioSamplesUpTo(safePtsUs)
                  }
                }
                encoder.releaseOutputBuffer(outIdx, false)
                if ((videoBufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                  break
                }
              }
            }
          }

          val bitmapCanvas = frameBitmap?.let { Canvas(it) }
          val videoPhaseStartMs = SystemClock.elapsedRealtime()
          var smoothedRemainingMs = -1L
          var lastProgressEmitMs = 0L

          emitProgress(
            progress = videoProgressStart,
            phase = VideoRenderPhase.RENDERING_VIDEO,
            currentFrame = 0,
            estimatedRemainingMs = null
          )

          for (frameIdx in 0 until totalFrames) {
            coroutineContext.ensureActive()
            val framePtsNs = (frameIdx.toLong() * 1_000_000_000L) / CLIP_FPS.toLong()

            val activeEglSurface = eglInputSurface
            val activeBitmap = frameBitmap
            if (activeEglSurface != null && activeBitmap != null && bitmapCanvas != null) {
              renderAnimatedClipFrame(
                canvas = bitmapCanvas,
                widthPx = widthPx,
                heightPx = heightPx,
                data = data,
                lyricsAnimationStyle = lyricsAnimationStyle,
                frameIndex = frameIdx,
                totalFrames = totalFrames,
                clipDurationMs = clipDurationMs,
                selectedLineTimestampsMs = selectedLineTimestampsMs,
                clipStartMs = effectiveClipStartMs,
                lyricOffsetMs = lyricOffsetMs
              )
              activeEglSurface.drawBitmap(activeBitmap, framePtsNs)
            } else {
              val canvas = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                runCatching { surface.lockHardwareCanvas() }.getOrElse { surface.lockCanvas(null) }
              } else {
                surface.lockCanvas(null)
              }
              try {
                renderAnimatedClipFrame(
                  canvas = canvas,
                  widthPx = widthPx,
                  heightPx = heightPx,
                  data = data,
                  lyricsAnimationStyle = lyricsAnimationStyle,
                  frameIndex = frameIdx,
                  totalFrames = totalFrames,
                  clipDurationMs = clipDurationMs,
                  selectedLineTimestampsMs = selectedLineTimestampsMs,
                  clipStartMs = effectiveClipStartMs,
                  lyricOffsetMs = lyricOffsetMs
                )
              } finally {
                surface.unlockCanvasAndPost(canvas)
              }
            }

            drainEncoder(endOfStream = false)

            val nowMs = SystemClock.elapsedRealtime()
            val doneFrames = frameIdx + 1
            if (doneFrames >= 6) {
              val elapsedMs = (nowMs - videoPhaseStartMs).coerceAtLeast(1L)
              val msPerFrame = elapsedMs.toDouble() / doneFrames.toDouble()
              val remainingFrames = (totalFrames - doneFrames).coerceAtLeast(0)
              val rawRemainingMs = (remainingFrames * msPerFrame).toLong() + 350L
              smoothedRemainingMs = if (smoothedRemainingMs < 0L) {
                rawRemainingMs
              } else {
                ((smoothedRemainingMs * 0.72) + (rawRemainingMs * 0.28)).toLong()
              }
            }

            val isLastFrame = doneFrames == totalFrames
            if (isLastFrame || nowMs - lastProgressEmitMs >= 90L) {
              lastProgressEmitMs = nowMs
              val frameFrac = doneFrames.toFloat() / totalFrames.toFloat()
              emitProgress(
                progress = (videoProgressStart + frameFrac * videoProgressSpan).coerceIn(0f, 0.97f),
                phase = VideoRenderPhase.RENDERING_VIDEO,
                currentFrame = doneFrames,
                estimatedRemainingMs = smoothedRemainingMs.takeIf { it >= 0L }
              )
            }
          }

          emitProgress(
            progress = 0.98f,
            phase = VideoRenderPhase.FINALIZING,
            currentFrame = totalFrames,
            estimatedRemainingMs = 300L
          )
          drainEncoder(endOfStream = true)
          // Flush any trailing AAC audio samples cleanly up to the end of the chosen clip duration
          writeAudioSamplesUpTo(Long.MAX_VALUE)
          emitProgress(
            progress = 1f,
            phase = VideoRenderPhase.FINALIZING,
            currentFrame = totalFrames,
            estimatedRemainingMs = 0L
          )
          outFile
        } finally {
          runCatching { eglInputSurface?.release() }
          runCatching { frameBitmap?.recycle() }
          runCatching { inputSurface?.release() }
          runCatching { encoder.stop() }
          runCatching { encoder.release() }
          runCatching {
            if (muxerStarted) muxer?.stop()
            muxer?.release()
          }
        }
      }
    }
  }

  /**
   * Renders a 10–30 second animated MP4 lyric clip (with song audio) and opens Android's Share Sheet.
   */
  suspend fun shareAnimatedVideoClip(
    context: Context,
    data: ShareCardData,
    lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
    clipDurationSeconds: Int = CLIP_DURATION_SECONDS,
    audioSource: String? = null,
    clipStartMs: Long = 0L,
    selectedLineTimestampsMs: List<Long> = emptyList(),
    lyricOffsetMs: Long = 0L,
    onProgress: (Float) -> Unit = {},
    onRenderProgress: (VideoRenderProgress) -> Unit = {}
  ): Result<Unit> = runCatching {
    val safeDurationSec = clampClipDurationSeconds(clipDurationSeconds)
    val videoFile = renderAnimatedVideoFile(
      context = context,
      data = data,
      lyricsAnimationStyle = lyricsAnimationStyle,
      clipDurationSeconds = safeDurationSec,
      audioSource = audioSource,
      clipStartMs = clipStartMs,
      selectedLineTimestampsMs = selectedLineTimestampsMs,
      lyricOffsetMs = lyricOffsetMs,
      onProgress = onProgress,
      onRenderProgress = onRenderProgress
    )
    val uri = withContext(Dispatchers.IO) {
      FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        videoFile
      )
    }
    val extraText = if (data.mode == ShareCardMode.LYRICS && data.selectedLines.isNotEmpty()) {
      "\"${data.selectedLines.joinToString("\n")}\"\n— ${data.title} · ${data.artist} (${data.brandName})"
    } else {
      "${data.title} · ${data.artist} (${data.brandName})"
    }

    val sendIntent = Intent(Intent.ACTION_SEND).apply {
      type = "video/mp4"
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_TEXT, extraText)
      clipData = ClipData.newRawUri(data.brandName, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(sendIntent, "Share ${safeDurationSec}s lyric video clip").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
      context.startActivity(chooser)
    }
  }

  /**
   * Renders a 10–30 second animated MP4 lyric clip (with song audio) and saves it to the device Gallery via MediaStore.
   */
  suspend fun saveAnimatedVideoClipToGallery(
    context: Context,
    data: ShareCardData,
    lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
    clipDurationSeconds: Int = CLIP_DURATION_SECONDS,
    audioSource: String? = null,
    clipStartMs: Long = 0L,
    selectedLineTimestampsMs: List<Long> = emptyList(),
    lyricOffsetMs: Long = 0L,
    onProgress: (Float) -> Unit = {},
    onRenderProgress: (VideoRenderProgress) -> Unit = {}
  ): Result<Uri> = runCatching {
    val safeDurationSec = clampClipDurationSeconds(clipDurationSeconds)
    val videoFile = renderAnimatedVideoFile(
      context = context,
      data = data,
      lyricsAnimationStyle = lyricsAnimationStyle,
      clipDurationSeconds = safeDurationSec,
      audioSource = audioSource,
      clipStartMs = clipStartMs,
      selectedLineTimestampsMs = selectedLineTimestampsMs,
      lyricOffsetMs = lyricOffsetMs,
      onProgress = onProgress,
      onRenderProgress = onRenderProgress
    )
    withContext(Dispatchers.IO) {
      val filename = "AURIX_LyricClip_${safeDurationSec}s_${System.currentTimeMillis()}.mp4"
      val resolver = context.contentResolver
      val values = ContentValues().apply {
        put(MediaStore.Video.Media.DISPLAY_NAME, filename)
        put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          put(
            MediaStore.Video.Media.RELATIVE_PATH,
            Environment.DIRECTORY_MOVIES + "/AURIX MUSIC"
          )
          put(MediaStore.Video.Media.IS_PENDING, 1)
        }
      }
      val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
      } else {
        MediaStore.Video.Media.EXTERNAL_CONTENT_URI
      }
      val itemUri = resolver.insert(collection, values)
        ?: throw IllegalStateException("Failed to create MediaStore video entry")

      try {
        resolver.openOutputStream(itemUri)?.use { os ->
          FileInputStream(videoFile).use { fis ->
            fis.copyTo(os)
          }
          os.flush()
        } ?: throw IllegalStateException("Failed to open MediaStore video output stream")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
          val publish = ContentValues().apply {
            put(MediaStore.Video.Media.IS_PENDING, 0)
          }
          resolver.update(itemUri, publish, null, null)
        }
        itemUri
      } catch (e: Exception) {
        runCatching { resolver.delete(itemUri, null, null) }
        throw e
      }
    }
  }
}
