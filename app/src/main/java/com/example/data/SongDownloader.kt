package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.media.MediaMetadataRetriever
import com.example.model.AudioFormatOption
import com.example.model.Song
import com.example.model.StreamCandidate
import com.example.model.StreamDownloadMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.InterruptedIOException
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.CoroutineContext

data class DownloadProgressInfo(
  val fraction: Float,
  val downloadedBytes: Long,
  val totalBytes: Long
)

data class SavedAudioResult(
  val uri: Uri,
  val durationSeconds: Long
)

private data class DownloadAttemptResult(
  val succeeded: Boolean,
  val httpCode: Int,
  val timedOut: Boolean = false
)

object SongDownloader {
  private const val CHUNK_SIZE_BYTES = 1024L * 1024L // 1 MB chunks for reliable YouTube googlevideo range compliance
  private const val PROGRESS_THROTTLE_MS = 65L
  private const val PROGRESS_THROTTLE_BYTES = 64L * 1024L

  private val client = OkHttpClient.Builder()
    .connectTimeout(12, TimeUnit.SECONDS)
    .readTimeout(20, TimeUnit.SECONDS)
    .writeTimeout(15, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

  private inline fun <T> executeCancellable(
    req: Request,
    coroutineContext: CoroutineContext,
    block: (okhttp3.Response) -> T
  ): T {
    coroutineContext.ensureActive()
    val call = client.newCall(req)
    val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
      if (cause != null) {
        runCatching { call.cancel() }
      }
    }
    return try {
      call.execute().use(block)
    } finally {
      cancelHandle?.dispose()
    }
  }

  suspend fun saveCustomCoverImage(
    context: Context,
    songId: String,
    imageUri: Uri
  ): Result<String> = withContext(Dispatchers.IO) {
    try {
      val coversDir = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
      val safeHash = songId.hashCode().toUInt().toString(16)
      val outFile = File(coversDir, "cover_${safeHash}_${System.currentTimeMillis()}.jpg")

      val rawBytes = context.contentResolver.openInputStream(imageUri)?.use { it.readBytes() }
        ?: return@withContext Result.failure(Exception("Unable to read selected image"))

      val bitmap = com.example.ui.image.AurixImagePipeline.decodeHighDensityArtworkBytes(
        context = context,
        bytes = rawBytes,
        guardGpuTextureLimit = true
      )
      if (bitmap != null) {
        FileOutputStream(outFile).use { fos ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, 96, fos)
          fos.flush()
        }
        bitmap.recycle()
      } else {
        FileOutputStream(outFile).use { fos ->
          fos.write(rawBytes)
          fos.flush()
        }
      }

      Result.success(Uri.fromFile(outFile).toString())
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  suspend fun cacheRemoteArtwork(
    context: Context,
    songId: String,
    imageUrl: String
  ): String? = withContext(Dispatchers.IO) {
    val trimmedUrl = imageUrl.trim()
    if (trimmedUrl.isBlank() || (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://"))) {
      return@withContext null
    }
    runCatching {
      val safeUrl = if (trimmedUrl.startsWith("http://")) {
        "https://${trimmedUrl.removePrefix("http://")}"
      } else {
        trimmedUrl
      }
      val coversDir = File(context.filesDir, "covers").apply { if (!exists()) mkdirs() }
      val safeHash = songId.hashCode().toUInt().toString(16)
      val outFile = File(coversDir, "thumb_${safeHash}_${System.currentTimeMillis()}.jpg")
      val request = Request.Builder()
        .url(safeUrl)
        .header("User-Agent", "AURIX-Android")
        .build()
      client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) return@use null
        val bytes = response.body?.bytes() ?: return@use null
        if (bytes.isEmpty()) return@use null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@use null
        FileOutputStream(outFile).use { fos ->
          fos.write(bytes)
          fos.flush()
        }
        Uri.fromFile(outFile).toString()
      }
    }.getOrNull()
  }

  private fun measureDurationSeconds(file: File, fallbackSeconds: Long): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(file.absolutePath)
      val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
      if (ms > 0L) (ms / 1000L).coerceAtLeast(1L) else fallbackSeconds
    } catch (_: Exception) {
      fallbackSeconds
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun isHtmlResponse(contentType: String?): Boolean {
    return contentType?.lowercase(Locale.US)?.contains("text/html") == true
  }

  private fun parseTotalFromContentRange(headerValue: String?): Long {
    if (headerValue.isNullOrBlank()) return -1L
    val slashIdx = headerValue.lastIndexOf('/')
    if (slashIdx == -1 || slashIdx >= headerValue.lastIndex) return -1L
    return headerValue.substring(slashIdx + 1).trim().toLongOrNull() ?: -1L
  }

  internal fun resolveEffectiveUserAgent(streamUrl: String, explicitUserAgent: String?): String {
    val isGoogleVideo = streamUrl.contains("googlevideo.com", ignoreCase = true)
    val explicit = explicitUserAgent?.trim().orEmpty()
    if (explicit.isNotBlank() && (!isGoogleVideo || explicit != "AURIX-Android")) {
      return explicit
    }
    val registered = StreamHeaderRegistry.resolveUserAgent(streamUrl)?.trim().orEmpty()
    if (registered.isNotBlank() && (!isGoogleVideo || registered != "AURIX-Android")) {
      return registered
    }
    if (isGoogleVideo) {
      YoutubeExtractor.inferPrimaryUserAgentForUrl(streamUrl)?.let { return it }
    }
    return explicit.ifBlank { "AURIX-Android" }
  }

  private fun applyStreamHeaders(
    reqBuilder: Request.Builder,
    streamUrl: String,
    userAgent: String
  ): Request.Builder {
    reqBuilder.header("User-Agent", userAgent)
    reqBuilder.header("Accept", "*/*")
    val registeredReferer = StreamHeaderRegistry.resolveReferer(streamUrl)?.takeIf { it.isNotBlank() }
    if (registeredReferer != null) {
      reqBuilder.header("Referer", registeredReferer)
    } else if (YoutubeExtractor.requiresYoutubeOriginHeaders(streamUrl)) {
      reqBuilder.header("Referer", "https://www.youtube.com/")
    }
    if (YoutubeExtractor.requiresYoutubeOriginHeaders(streamUrl)) {
      reqBuilder.header("Origin", "https://www.youtube.com")
    }
    return reqBuilder
  }

  private suspend fun downloadDirect(
    streamUrl: String,
    userAgent: String,
    initialTotalBytes: Long,
    appFile: File,
    onProgress: (DownloadProgressInfo) -> Unit
  ): DownloadAttemptResult {
    val ctx = currentCoroutineContext()
    ctx.ensureActive()
    if (appFile.exists()) appFile.delete()
    val cleanUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(streamUrl)
    val request = applyStreamHeaders(Request.Builder().url(cleanUrl), cleanUrl, userAgent).build()

    var lastCode = 0
    var lastEmitMs = 0L
    var lastEmitBytes = 0L

    executeCancellable(request, ctx) { response ->
      lastCode = response.code
      if (!response.isSuccessful || isHtmlResponse(response.header("Content-Type"))) {
        return DownloadAttemptResult(false, lastCode)
      }
      val body = response.body ?: return DownloadAttemptResult(false, lastCode)
      val totalBytes = body.contentLength().let { if (it > 0L) it else initialTotalBytes }
      var downloadedBytes = 0L

      FileOutputStream(appFile).use { output ->
        body.byteStream().use { input ->
          val buffer = ByteArray(32 * 1024)
          while (true) {
            ctx.ensureActive()
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            downloadedBytes += read
            val now = System.currentTimeMillis()
            if (now - lastEmitMs >= PROGRESS_THROTTLE_MS || downloadedBytes - lastEmitBytes >= PROGRESS_THROTTLE_BYTES) {
              lastEmitMs = now
              lastEmitBytes = downloadedBytes
              val progress = if (totalBytes > 0L) {
                (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0.02f, 0.98f)
              } else {
                0.5f
              }
              onProgress(DownloadProgressInfo(progress, downloadedBytes, totalBytes))
            }
          }
          output.flush()
        }
      }
    }

    val ok = appFile.exists() && appFile.length() > 0L
    if (!ok && appFile.exists()) appFile.delete()
    return DownloadAttemptResult(ok, lastCode)
  }

  private suspend fun downloadWithRangeChunks(
    streamUrl: String,
    userAgent: String,
    initialTotalBytes: Long,
    appFile: File,
    preferQueryRange: Boolean,
    onProgress: (DownloadProgressInfo) -> Unit
  ): DownloadAttemptResult {
    val ctx = currentCoroutineContext()
    ctx.ensureActive()
    if (appFile.exists()) appFile.delete()
    val cleanUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(streamUrl)
    var knownTotal = initialTotalBytes
    var offset = 0L
    var lastCode = 0
    var requestNumber = 0
    var useQueryRange = preferQueryRange
    var switchedRangeModeMidStream = false
    var lastEmitMs = 0L
    var lastEmitBytes = 0L

    FileOutputStream(appFile).use { output ->
      while (knownTotal <= 0L || offset < knownTotal) {
        ctx.ensureActive()
        val end = if (knownTotal > 0L) {
          minOf(offset + CHUNK_SIZE_BYTES - 1L, knownTotal - 1L)
        } else {
          offset + CHUNK_SIZE_BYTES - 1L
        }

        val req = if (useQueryRange) {
          val rangedUrl = YoutubeExtractor.appendRangeQueryParam(cleanUrl, offset, end, requestNumber = requestNumber)
          requestNumber++
          applyStreamHeaders(Request.Builder().url(rangedUrl), cleanUrl, userAgent).build()
        } else {
          applyStreamHeaders(
            Request.Builder().url(cleanUrl).header("Range", "bytes=$offset-$end"),
            cleanUrl,
            userAgent
          ).build()
        }

        var chunkBytes = 0L
        var fullFile200 = false
        var reachedEof = false
        var chunkFailed = false

        executeCancellable(req, ctx) { resp ->
          lastCode = resp.code
          if (resp.code == 416 && offset > 0L) {
            reachedEof = true
            return@executeCancellable
          }
          if ((!resp.isSuccessful && resp.code != 206) || isHtmlResponse(resp.header("Content-Type"))) {
            chunkFailed = true
            return@executeCancellable
          }
          val crTotal = parseTotalFromContentRange(resp.header("Content-Range"))
          if (crTotal > 0L) knownTotal = crTotal

          if (!useQueryRange && resp.code == 200 && offset == 0L && crTotal <= 0L) {
            fullFile200 = true
            val contentLen = resp.body?.contentLength() ?: -1L
            if (contentLen > 0L) knownTotal = contentLen
          }

          val body = resp.body ?: run {
            chunkFailed = true
            return@executeCancellable
          }
          body.byteStream().use { input ->
            val buf = ByteArray(32 * 1024)
            while (true) {
              ctx.ensureActive()
              val read = input.read(buf)
              if (read == -1) break
              output.write(buf, 0, read)
              offset += read
              chunkBytes += read
              val now = System.currentTimeMillis()
              if (now - lastEmitMs >= PROGRESS_THROTTLE_MS || offset - lastEmitBytes >= PROGRESS_THROTTLE_BYTES) {
                lastEmitMs = now
                lastEmitBytes = offset
                val progress = if (knownTotal > 0L) {
                  (offset.toFloat() / knownTotal.toFloat()).coerceIn(0.02f, 0.98f)
                } else {
                  (0.15f + (offset / (6f * 1024f * 1024f)) * 0.8f).coerceIn(0.15f, 0.96f)
                }
                onProgress(DownloadProgressInfo(progress, offset, knownTotal))
              }
            }
          }
        }

        if (fullFile200 || reachedEof) break
        if (chunkFailed || chunkBytes == 0L) {
          if (chunkBytes == 0L && !chunkFailed && knownTotal <= 0L && offset > 0L) break
          // Resume seamlessly from offset with the alternate range mechanism if chunk 0 already succeeded
          if (offset > 0L && !switchedRangeModeMidStream && chunkBytes == 0L) {
            switchedRangeModeMidStream = true
            useQueryRange = !useQueryRange
            continue
          }
          return DownloadAttemptResult(false, lastCode)
        }
        if (knownTotal <= 0L && chunkBytes < CHUNK_SIZE_BYTES) {
          break
        }
      }
      output.flush()
    }

    val ok = appFile.exists() && appFile.length() > 0L
    if (!ok && appFile.exists()) appFile.delete()
    return DownloadAttemptResult(ok, lastCode)
  }

  private fun formatDownloadFailureMessage(httpCode: Int, timedOut: Boolean): String {
    return when {
      httpCode == 403 -> "YouTube stream blocked (HTTP 403). Try another format or retry."
      httpCode == 404 || httpCode == 410 -> "Audio stream expired (HTTP $httpCode). Re-analyze link and retry."
      httpCode > 0 -> "Download failed (HTTP $httpCode). Please try again."
      timedOut -> "Download timed out. Check your connection and try again."
      else -> "Download failed. Please try again."
    }
  }

  suspend fun downloadFormatToApp(
    context: Context,
    title: String,
    artist: String,
    format: AudioFormatOption,
    onProgress: (DownloadProgressInfo) -> Unit
  ): Result<SavedAudioResult> = withContext(Dispatchers.IO) {
    val streamUrl = format.streamUrl.ifBlank {
      return@withContext Result.failure(IllegalArgumentException("No downloadable audio stream URL available"))
    }

    val safeName = "$artist - $title"
      .replace(Regex("""[\\/:*?"<>|]"""), "_")
      .trim()
      .take(80)
      .ifBlank { "aurix_audio_${System.currentTimeMillis()}" }
    val ext = format.extension.ifBlank { "m4a" }
    val fileName = "${safeName}_${System.currentTimeMillis()}.$ext"

    val downloadsDir = File(context.filesDir, "downloads").apply { if (!exists()) mkdirs() }
    val appFile = File(downloadsDir, fileName)
    val cleanPrimaryUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(streamUrl)
    val defaultUa = resolveEffectiveUserAgent(cleanPrimaryUrl, format.requiredUserAgent)

    // Keep progress strictly monotonic across fallback modes/candidates so the UI bar never jumps backwards.
    var maxReportedFraction = 0.02f
    var maxReportedBytes = 0L
    val reportMonotonicProgress: (DownloadProgressInfo) -> Unit = { info ->
      val nextFraction = info.fraction.coerceIn(maxReportedFraction, 0.99f)
      val nextBytes = info.downloadedBytes.coerceAtLeast(maxReportedBytes)
      val effectiveTotal = if (info.totalBytes > 0L) info.totalBytes else format.contentLengthBytes
      if (nextFraction > maxReportedFraction || nextBytes > maxReportedBytes) {
        maxReportedFraction = nextFraction
        maxReportedBytes = nextBytes
        onProgress(DownloadProgressInfo(nextFraction, nextBytes, effectiveTotal))
      }
    }

    try {
      onProgress(DownloadProgressInfo(0.02f, 0L, format.contentLengthBytes))

      val candidates = buildList {
        add(StreamCandidate(cleanPrimaryUrl, defaultUa, format.downloadMode))
        addAll(format.fallbackCandidates.map { cand ->
          val cleanCandUrl = YoutubeExtractor.sanitizeGoogleVideoUrl(cand.url)
          cand.copy(
            url = cleanCandUrl,
            userAgent = resolveEffectiveUserAgent(cleanCandUrl, cand.userAgent)
          )
        })
        if (cleanPrimaryUrl.contains("googlevideo.com", ignoreCase = true)) {
          YoutubeExtractor.inferUserAgentsForStreamUrl(cleanPrimaryUrl).forEach { inferredUa ->
            if (inferredUa != defaultUa) {
              add(StreamCandidate(cleanPrimaryUrl, inferredUa, StreamDownloadMode.QUERY_RANGE))
            }
          }
        }
      }.distinctBy { "${it.url}__${it.userAgent}" }.take(6)

      var succeeded = false
      var lastHttpCode = 0
      var anyTimedOut = false

      candidateLoop@ for (candidate in candidates) {
        currentCoroutineContext().ensureActive()
        val isGoogleVideo = candidate.url.contains("googlevideo.com", ignoreCase = true)
        val modesToTry = buildList {
          add(candidate.downloadMode)
          if (isGoogleVideo) {
            add(StreamDownloadMode.QUERY_RANGE)
            add(StreamDownloadMode.HEADER_RANGE)
          }
          add(StreamDownloadMode.DIRECT)
        }.distinct()

        for (mode in modesToTry) {
          currentCoroutineContext().ensureActive()
          val attempt = try {
            when (mode) {
              StreamDownloadMode.QUERY_RANGE -> downloadWithRangeChunks(
                streamUrl = candidate.url,
                userAgent = candidate.userAgent,
                initialTotalBytes = format.contentLengthBytes,
                appFile = appFile,
                preferQueryRange = true,
                onProgress = reportMonotonicProgress
              )
              StreamDownloadMode.HEADER_RANGE -> downloadWithRangeChunks(
                streamUrl = candidate.url,
                userAgent = candidate.userAgent,
                initialTotalBytes = format.contentLengthBytes,
                appFile = appFile,
                preferQueryRange = false,
                onProgress = reportMonotonicProgress
              )
              StreamDownloadMode.DIRECT -> downloadDirect(
                streamUrl = candidate.url,
                userAgent = candidate.userAgent,
                initialTotalBytes = format.contentLengthBytes,
                appFile = appFile,
                onProgress = reportMonotonicProgress
              )
            }
          } catch (ce: CancellationException) {
            if (appFile.exists()) appFile.delete()
            throw ce
          } catch (e: InterruptedIOException) {
            if (appFile.exists()) appFile.delete()
            DownloadAttemptResult(false, lastHttpCode, timedOut = true)
          } catch (_: Throwable) {
            if (appFile.exists()) appFile.delete()
            DownloadAttemptResult(false, lastHttpCode)
          }

          if (attempt.httpCode > 0) lastHttpCode = attempt.httpCode
          if (attempt.timedOut) anyTimedOut = true
          if (attempt.succeeded && appFile.exists() && appFile.length() > 0L) {
            succeeded = true
            break@candidateLoop
          }
          if (appFile.exists()) appFile.delete()
          // Skip redundant range/direct retries on non-googlevideo URLs that already returned hard 403/404/410
          if (!isGoogleVideo && (attempt.httpCode == 403 || attempt.httpCode == 404 || attempt.httpCode == 410)) {
            break
          }
        }
      }

      if (!succeeded || !appFile.exists() || appFile.length() == 0L) {
        if (appFile.exists()) appFile.delete()
        return@withContext Result.failure(Exception(formatDownloadFailureMessage(lastHttpCode, anyTimedOut)))
      }

      val actualDurationSec = measureDurationSeconds(appFile, format.durationSeconds)

      // Export a shared copy to Movies/AURIX (for video/mp4) or Music/AURIX (for audio formats)
      val isVideoMp4 = ext.equals("mp4", ignoreCase = true) && format.mimeType.startsWith("video/", ignoreCase = true)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && (ext == "m4a" || ext == "mp3" || ext == "mp4")) {
        runCatching {
          val resolver = context.contentResolver
          if (isVideoMp4) {
            val values = ContentValues().apply {
              put(MediaStore.Video.Media.DISPLAY_NAME, "$safeName.mp4")
              put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
              put(MediaStore.Video.Media.TITLE, title)
              put(MediaStore.Video.Media.ARTIST, artist)
              put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AURIX")
              put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val mediaUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            if (mediaUri != null) {
              resolver.openOutputStream(mediaUri)?.use { out ->
                appFile.inputStream().use { inp -> inp.copyTo(out) }
                out.flush()
              }
              values.clear()
              values.put(MediaStore.Video.Media.IS_PENDING, 0)
              resolver.update(mediaUri, values, null, null)
            }
          } else {
            val values = ContentValues().apply {
              put(MediaStore.Audio.Media.DISPLAY_NAME, "$safeName.$ext")
              put(MediaStore.Audio.Media.MIME_TYPE, format.mimeType)
              put(MediaStore.Audio.Media.TITLE, title)
              put(MediaStore.Audio.Media.ARTIST, artist)
              put(MediaStore.Audio.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MUSIC}/AURIX")
              put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
            val mediaUri = resolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            if (mediaUri != null) {
              resolver.openOutputStream(mediaUri)?.use { out ->
                appFile.inputStream().use { inp -> inp.copyTo(out) }
                out.flush()
              }
              values.clear()
              values.put(MediaStore.Audio.Media.IS_PENDING, 0)
              resolver.update(mediaUri, values, null, null)
            }
          }
        }
      }

      onProgress(DownloadProgressInfo(1f, appFile.length(), appFile.length()))
      Result.success(SavedAudioResult(Uri.fromFile(appFile), actualDurationSec))
    } catch (e: Exception) {
      if (appFile.exists()) appFile.delete()
      Result.failure(e)
    }
  }

  suspend fun downloadSongToDevice(
    context: Context,
    song: Song,
    onProgress: (Float) -> Unit
  ): Result<SavedAudioResult> {
    val isGoogleVideo = song.streamUrl.contains("googlevideo.com", ignoreCase = true)
    val isVideoMp4 = !isGoogleVideo && (song.streamUrl.contains(".mp4", ignoreCase = true) ||
      StreamHeaderRegistry.isVideoUrl(song.streamUrl))
    val isM4a = !isVideoMp4 && (song.streamUrl.contains(".m4a", ignoreCase = true) || isGoogleVideo)
    val resolvedUa = resolveEffectiveUserAgent(song.streamUrl, null)
    val format = AudioFormatOption(
      id = "direct_${song.id}",
      formatLabel = when {
        isVideoMp4 -> "MP4"
        isM4a -> "M4A"
        else -> "MP3"
      },
      qualityLabel = when {
        isVideoMp4 -> "TikTok MP4 Video"
        isM4a -> "256 kbps AAC"
        else -> "128 kbps MP3"
      },
      detailLabel = song.source,
      extension = when {
        isVideoMp4 -> "mp4"
        isM4a -> "m4a"
        else -> "mp3"
      },
      mimeType = when {
        isVideoMp4 -> "video/mp4"
        isM4a -> "audio/mp4"
        else -> "audio/mpeg"
      },
      streamUrl = song.streamUrl,
      durationSeconds = song.durationSeconds,
      requiredUserAgent = resolvedUa,
      downloadMode = if (isGoogleVideo) StreamDownloadMode.QUERY_RANGE else StreamDownloadMode.DIRECT
    )
    if (song.streamUrl.startsWith("content://") || song.streamUrl.startsWith("file://")) {
      return Result.failure(IllegalStateException("Track is already saved in the app"))
    }
    return downloadFormatToApp(
      context = context,
      title = song.title,
      artist = song.artist,
      format = format,
      onProgress = { info -> onProgress(info.fraction) }
    )
  }

  fun deleteAppManagedFileIfOwned(context: Context, uriString: String) {
    runCatching {
      val parsed = Uri.parse(uriString)
      if (parsed.scheme == "file") {
        val file = parsed.path?.let { File(it) }
        val appRoot = context.filesDir.canonicalPath
        if (file != null && file.exists() && file.canonicalPath.startsWith(appRoot)) {
          file.delete()
        }
      }
    }
  }
}
