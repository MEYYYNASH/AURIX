package com.example.playback

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.example.R
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Samsung One UI & Android Media3 Lock-Screen Artwork Loader.
 *
 * Ensures that every active track delivers a crisp, non-null [Bitmap] to Android's
 * [androidx.media3.session.MediaSession] so Samsung Galaxy lock screens (One UI 5/6/7),
 * Always-On Display (AOD), MediaStyle notifications, Bluetooth AVRCP car head units,
 * and Galaxy Watch controllers always render high-resolution album artwork without stale
 * or blank placeholders.
 */
@OptIn(UnstableApi::class)
class AurixSessionBitmapLoader(
  context: Context
) : BitmapLoader {

  private val appContext = context.applicationContext
  private val loaderScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(10, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  private val memoryCache = object : LruCache<String, Bitmap>(24) {}

  override fun supportsMimeType(mimeType: String): Boolean = true

  override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> {
    val future = SettableFuture.create<Bitmap>()
    loaderScope.launch {
      val bmp = runCatching {
        decodeAndNormalizeBitmap(data)
      }.getOrNull() ?: loadFallbackBrandBitmap()
      if (bmp != null) {
        future.set(bmp)
      } else {
        future.setException(IllegalArgumentException("Unable to decode artwork bytes"))
      }
    }
    return future
  }

  override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
    val future = SettableFuture.create<Bitmap>()
    val cacheKey = uri.toString().trim()
    if (cacheKey.isNotEmpty()) {
      synchronized(memoryCache) {
        memoryCache.get(cacheKey)
      }?.takeIf { !it.isRecycled }?.let { cached ->
        future.set(cached)
        return future
      }
    }

    loaderScope.launch {
      val resolved = runCatching {
        fetchBitmapFromUri(uri)
      }.getOrNull() ?: loadFallbackBrandBitmap()

      if (resolved != null) {
        if (cacheKey.isNotEmpty()) {
          synchronized(memoryCache) {
            memoryCache.put(cacheKey, resolved)
          }
        }
        future.set(resolved)
      } else {
        future.setException(IllegalStateException("Unable to load artwork for $uri"))
      }
    }
    return future
  }

  private fun fetchBitmapFromUri(uri: Uri): Bitmap? {
    val scheme = uri.scheme?.lowercase().orEmpty()
    return when {
      scheme == "http" || scheme == "https" -> fetchRemoteBitmap(uri.toString())
      scheme == "android.resource" -> fetchResourceBitmap(uri)
      scheme == "content" -> fetchContentBitmap(uri)
      scheme == "file" || scheme.isEmpty() -> {
        val path = uri.path ?: uri.toString()
        fetchFileBitmap(path)
      }
      else -> null
    }
  }

  private fun fetchRemoteBitmap(url: String): Bitmap? {
    val request = Request.Builder()
      .url(url)
      .header(
        "User-Agent",
        "Mozilla/5.0 (Linux; Android 14; SM-S928B) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Mobile Safari/537.36"
      )
      .header("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
      .build()
    httpClient.newCall(request).execute().use { response ->
      if (!response.isSuccessful) return null
      val bytes = response.body?.bytes() ?: return null
      if (bytes.isEmpty()) return null
      return decodeAndNormalizeBitmap(bytes)
    }
  }

  private fun fetchResourceBitmap(uri: Uri): Bitmap? {
    runCatching {
      appContext.contentResolver.openInputStream(uri)?.use { stream ->
        val bytes = stream.readBytes()
        if (bytes.isNotEmpty()) {
          decodeAndNormalizeBitmap(bytes)?.let { return it }
        }
      }
    }
    val resId = uri.lastPathSegment?.toIntOrNull() ?: return null
    return decodeDrawableResource(resId)
  }

  private fun fetchContentBitmap(uri: Uri): Bitmap? {
    // 1. Try direct image stream first
    runCatching {
      appContext.contentResolver.openInputStream(uri)?.use { stream ->
        val bytes = stream.readBytes()
        if (bytes.isNotEmpty()) {
          decodeAndNormalizeBitmap(bytes)?.let { return it }
        }
      }
    }
    // 2. Fallback: extract embedded ID3/MP4 album art if the content URI is a local audio file
    return extractEmbeddedAudioArtwork(uri)
  }

  private fun fetchFileBitmap(path: String): Bitmap? {
    val file = File(path)
    if (!file.exists() || !file.canRead()) return null
    runCatching {
      val bytes = file.readBytes()
      if (bytes.isNotEmpty()) {
        decodeAndNormalizeBitmap(bytes)?.let { return it }
      }
    }
    return extractEmbeddedAudioArtwork(Uri.fromFile(file))
  }

  private fun extractEmbeddedAudioArtwork(uri: Uri): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(appContext, uri)
      val embedded = retriever.embeddedPicture ?: return null
      decodeAndNormalizeBitmap(embedded)
    } catch (_: Throwable) {
      null
    } finally {
      runCatching { retriever.release() }
    }
  }

  private fun loadFallbackBrandBitmap(): Bitmap? {
    synchronized(memoryCache) {
      memoryCache.get(FALLBACK_CACHE_KEY)
    }?.takeIf { !it.isRecycled }?.let { return it }

    val decoded = decodeDrawableResource(R.drawable.aurix_clean_logo_1794625921343)
      ?: decodeDrawableResource(R.mipmap.ic_launcher)
    if (decoded != null) {
      synchronized(memoryCache) {
        memoryCache.put(FALLBACK_CACHE_KEY, decoded)
      }
    }
    return decoded
  }

  private fun decodeDrawableResource(resId: Int): Bitmap? {
    runCatching {
      val opts = BitmapFactory.Options().apply {
        inPreferredConfig = Bitmap.Config.ARGB_8888
      }
      BitmapFactory.decodeResource(appContext.resources, resId, opts)?.let { bmp ->
        return scaleToLockScreenTarget(bmp)
      }
    }
    return runCatching {
      val drawable = ContextCompat.getDrawable(appContext, resId) ?: return null
      val bitmap = Bitmap.createBitmap(TARGET_ARTWORK_PX, TARGET_ARTWORK_PX, Bitmap.Config.ARGB_8888)
      val canvas = Canvas(bitmap)
      drawable.setBounds(0, 0, canvas.width, canvas.height)
      drawable.draw(canvas)
      bitmap
    }.getOrNull()
  }

  private fun decodeAndNormalizeBitmap(bytes: ByteArray): Bitmap? {
    if (bytes.isEmpty()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

    var sampleSize = 1
    while (bounds.outWidth / (sampleSize * 2) >= TARGET_ARTWORK_PX &&
      bounds.outHeight / (sampleSize * 2) >= TARGET_ARTWORK_PX
    ) {
      sampleSize *= 2
    }

    val decodeOpts = BitmapFactory.Options().apply {
      inSampleSize = sampleSize
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
    return scaleToLockScreenTarget(raw)
  }

  private fun scaleToLockScreenTarget(source: Bitmap): Bitmap {
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return source

    // Center-crop 16:9 YouTube thumbnails into a clean 1:1 square so Samsung One UI
    // Lock Screen & Notification cards never render black letterbox bars.
    val square = if (w != h) {
      val side = minOf(w, h)
      val x = ((w - side) / 2).coerceAtLeast(0)
      val y = ((h - side) / 2).coerceAtLeast(0)
      runCatching { Bitmap.createBitmap(source, x, y, side, side) }.getOrDefault(source)
    } else {
      source
    }

    if (square.width <= TARGET_ARTWORK_PX && square.height <= TARGET_ARTWORK_PX) {
      return square
    }
    return runCatching {
      Bitmap.createScaledBitmap(square, TARGET_ARTWORK_PX, TARGET_ARTWORK_PX, true)
    }.getOrDefault(square)
  }

  companion object {
    private const val TARGET_ARTWORK_PX = 512
    private const val FALLBACK_CACHE_KEY = "__aurix_brand_fallback__"
  }
}
