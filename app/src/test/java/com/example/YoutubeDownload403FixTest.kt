package com.example

import com.example.data.BackgroundDownloadRegistry
import com.example.data.SongDownloader
import com.example.data.YoutubeExtractor
import com.example.model.AudioFormatOption
import com.example.model.Song
import com.example.model.StreamCandidate
import com.example.model.StreamDownloadMode
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetSocketAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class YoutubeDownload403FixTest {

  @Test
  fun sanitizeGoogleVideoUrl_removesAlrRedirectFlagAndPreservesOtherParams() {
    val raw = "https://rr3---sn-abc.googlevideo.com/videoplayback?expire=1799999999&alr=yes&c=ANDROID_VR&itag=140"
    val clean = YoutubeExtractor.sanitizeGoogleVideoUrl(raw)
    assertFalse("alr=yes should be stripped to prevent 403/plain-text redirect responses", clean.contains("alr=yes"))
    assertTrue(clean.contains("expire=1799999999"))
    assertTrue(clean.contains("c=ANDROID_VR"))
    assertTrue(clean.contains("itag=140"))
  }

  @Test
  fun appendRangeQueryParam_addsRangeRnAndRbufParameters() {
    val base = "https://rr1---sn-xyz.googlevideo.com/videoplayback?itag=140&c=ANDROID_VR"
    val ranged = YoutubeExtractor.appendRangeQueryParam(base, 0L, 1024L, requestNumber = 2)
    assertTrue(ranged.contains("range=0-1024"))
    assertTrue(ranged.contains("rn=2"))
    assertTrue(ranged.contains("rbuf=0"))
    val replaced = YoutubeExtractor.appendRangeQueryParam(ranged, 1025L, 2048L, requestNumber = 3)
    assertTrue(replaced.contains("range=1025-2048"))
    assertTrue(replaced.contains("rn=3"))
    assertFalse(replaced.contains("range=0-1024"))
  }

  @Test
  fun inferUserAgentAndOriginHeaders_matchClientQueryParamAndNeverSendAurixToGoogleVideo() {
    val vrUrl = "https://rr2---sn-123.googlevideo.com/videoplayback?itag=140&c=ANDROID_VR"
    val tvUrl = "https://rr2---sn-123.googlevideo.com/videoplayback?itag=251&c=TVHTML5_SIMPLY_EMBEDDED_PLAYER"
    val webUrl = "https://rr2---sn-123.googlevideo.com/videoplayback?itag=140&c=WEB_EMBEDDED_PLAYER"

    val vrUa = YoutubeExtractor.inferPrimaryUserAgentForUrl(vrUrl)
    assertNotNull(vrUa)
    assertTrue(vrUa!!.contains("com.google.android.apps.youtube.vr.oculus"))
    assertFalse(YoutubeExtractor.requiresYoutubeOriginHeaders(vrUrl))

    assertTrue(YoutubeExtractor.requiresYoutubeOriginHeaders(tvUrl))
    assertTrue(YoutubeExtractor.requiresYoutubeOriginHeaders(webUrl))

    val effectiveUa = SongDownloader.resolveEffectiveUserAgent(vrUrl, "AURIX-Android")
    assertNotEquals("AURIX-Android", effectiveUa)
    assertTrue(effectiveUa.contains("com.google.android.apps.youtube.vr.oculus"))
  }

  @Test
  fun resolveYoutubeVideoId_detectsYtSongsEvenWhenStreamUrlIsAlreadyGoogleVideo() {
    val resolvedYoutubeSong = Song(
      id = "yt_dQw4w9WgXcQ",
      title = "Never Gonna Give You Up",
      artist = "Rick Astley",
      artworkUrl = "",
      durationSeconds = 212L,
      streamUrl = "https://rr1---sn-test.googlevideo.com/videoplayback?expire=1700000000&itag=140&c=ANDROID_VR"
    )
    assertEquals("dQw4w9WgXcQ", BackgroundDownloadRegistry.resolveYoutubeVideoId(resolvedYoutubeSong))

    val watchSong = Song(
      id = "custom_1",
      title = "Demo",
      artist = "Artist",
      artworkUrl = "",
      durationSeconds = 180L,
      streamUrl = "https://www.youtube.com/watch?v=9bZkp7q19f0"
    )
    assertEquals("9bZkp7q19f0", BackgroundDownloadRegistry.resolveYoutubeVideoId(watchSong))

    val localSong = Song(
      id = "local_123",
      title = "Local Track",
      artist = "Local Artist",
      artworkUrl = "",
      durationSeconds = 180L,
      streamUrl = "/storage/emulated/0/Music/local.mp3"
    )
    assertNull(BackgroundDownloadRegistry.resolveYoutubeVideoId(localSong))
  }

  @Test
  fun downloadFormatToApp_recoversFromHttp403ByFallingBackToWorkingCandidate() {
    runBlocking {
      val payload = ByteArray(4096) { (it % 251).toByte() }
      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/forbidden") { exchange ->
        exchange.sendResponseHeaders(403, -1)
        exchange.close()
      }
      server.createContext("/working") { exchange ->
        exchange.responseHeaders.add("Content-Type", "audio/mp4")
        exchange.sendResponseHeaders(200, payload.size.toLong())
        exchange.responseBody.use { it.write(payload) }
      }
      server.start()

      try {
        val port = server.address.port
        val format = AudioFormatOption(
          id = "fmt_test_140",
          formatLabel = "M4A",
          qualityLabel = "128 kbps",
          detailLabel = "AAC · 128 kbps",
          extension = "m4a",
          mimeType = "audio/mp4",
          streamUrl = "http://127.0.0.1:$port/forbidden",
          durationSeconds = 180L,
          contentLengthBytes = payload.size.toLong(),
          requiredUserAgent = "TestAgent/1.0",
          downloadMode = StreamDownloadMode.DIRECT,
          fallbackCandidates = listOf(
            StreamCandidate(
              url = "http://127.0.0.1:$port/working",
              userAgent = "TestAgent/2.0",
              downloadMode = StreamDownloadMode.DIRECT
            )
          )
        )

        val context = RuntimeEnvironment.getApplication()
        val result = SongDownloader.downloadFormatToApp(
          context = context,
          title = "403 Recovery Test",
          artist = "AURIX",
          format = format,
          onProgress = {}
        )

        assertTrue("Expected download to succeed via fallback candidate after 403", result.isSuccess)
        val saved = result.getOrThrow()
        val savedFile = File(saved.uri.path!!)
        assertTrue(savedFile.exists())
        assertEquals(payload.size.toLong(), savedFile.length())
        savedFile.delete()
      } finally {
        server.stop(0)
      }
    }
  }

  @Test
  fun downloadFormatToApp_neverEmitsBackwardsProgressAcrossFallbackRetry() {
    runBlocking {
      val halfSize = 200_000
      val totalSize = 400_000
      val fullPayload = ByteArray(totalSize) { (it % 251).toByte() }
      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/partial_fail") { exchange ->
        // Sends half the payload then abruptly closes to force fallback candidate retry
        exchange.responseHeaders.add("Content-Type", "audio/webm")
        exchange.sendResponseHeaders(200, totalSize.toLong())
        exchange.responseBody.use { out ->
          out.write(fullPayload, 0, halfSize)
          out.flush()
        }
      }
      server.createContext("/working_full") { exchange ->
        exchange.responseHeaders.add("Content-Type", "audio/webm")
        exchange.sendResponseHeaders(200, totalSize.toLong())
        exchange.responseBody.use { out ->
          out.write(fullPayload)
          out.flush()
        }
      }
      server.start()

      try {
        val port = server.address.port
        val format = AudioFormatOption(
          id = "fmt_mono_251",
          formatLabel = "WEBM",
          qualityLabel = "160 kbps Opus",
          detailLabel = "Opus · 160 kbps",
          extension = "webm",
          mimeType = "audio/webm",
          streamUrl = "http://127.0.0.1:$port/partial_fail",
          durationSeconds = 119L,
          contentLengthBytes = totalSize.toLong(),
          requiredUserAgent = "TestAgent/1.0",
          downloadMode = StreamDownloadMode.DIRECT,
          fallbackCandidates = listOf(
            StreamCandidate(
              url = "http://127.0.0.1:$port/working_full",
              userAgent = "TestAgent/2.0",
              downloadMode = StreamDownloadMode.DIRECT
            )
          )
        )

        val fractions = mutableListOf<Float>()
        val bytesList = mutableListOf<Long>()
        val context = RuntimeEnvironment.getApplication()
        val result = SongDownloader.downloadFormatToApp(
          context = context,
          title = "Monotonic Progress Test",
          artist = "AURIX",
          format = format,
          onProgress = { info ->
            fractions.add(info.fraction)
            bytesList.add(info.downloadedBytes)
          }
        )

        assertTrue("Expected fallback download to succeed", result.isSuccess)
        assertTrue("Expected multiple progress updates", fractions.size >= 2)
        for (i in 1 until fractions.size) {
          assertTrue(
            "Progress fraction must never jump backwards: ${fractions[i - 1]} -> ${fractions[i]}",
            fractions[i] >= fractions[i - 1]
          )
          assertTrue(
            "Downloaded bytes must never jump backwards: ${bytesList[i - 1]} -> ${bytesList[i]}",
            bytesList[i] >= bytesList[i - 1]
          )
        }
        assertEquals(1f, fractions.last(), 0.0001f)
        val savedFile = File(result.getOrThrow().uri.path!!)
        assertEquals(totalSize.toLong(), savedFile.length())
        savedFile.delete()
      } finally {
        server.stop(0)
      }
    }
  }

  @Test
  fun downloadFormatToApp_resumesMidStreamViaAlternateRangeModeAfterChunk1Returns403() {
    runBlocking {
      val chunkSize = 1024 * 1024
      val totalSize = chunkSize + 131_072
      val payload = ByteArray(totalSize) { (it % 251).toByte() }
      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/chunked") { exchange ->
        val query = exchange.requestURI.query.orEmpty()
        val rangeHeader = exchange.requestHeaders.getFirst("Range").orEmpty()
        when {
          query.contains("range=0-") -> {
            val end = minOf(chunkSize - 1, totalSize - 1)
            exchange.responseHeaders.add("Content-Type", "audio/webm")
            exchange.responseHeaders.add("Content-Range", "bytes 0-$end/$totalSize")
            exchange.sendResponseHeaders(206, (end + 1).toLong())
            exchange.responseBody.use { it.write(payload, 0, end + 1) }
          }
          query.contains("range=$chunkSize-") -> {
            // Simulate googlevideo blocking chunk 1 when queried via ?range=
            exchange.sendResponseHeaders(403, -1)
            exchange.close()
          }
          rangeHeader.startsWith("bytes=$chunkSize-") -> {
            val len = totalSize - chunkSize
            exchange.responseHeaders.add("Content-Type", "audio/webm")
            exchange.responseHeaders.add("Content-Range", "bytes $chunkSize-${totalSize - 1}/$totalSize")
            exchange.sendResponseHeaders(206, len.toLong())
            exchange.responseBody.use { it.write(payload, chunkSize, len) }
          }
          else -> {
            exchange.sendResponseHeaders(403, -1)
            exchange.close()
          }
        }
      }
      server.start()

      try {
        val port = server.address.port
        val format = AudioFormatOption(
          id = "fmt_resume_251",
          formatLabel = "WEBM",
          qualityLabel = "160 kbps Opus",
          detailLabel = "Opus · 160 kbps",
          extension = "webm",
          mimeType = "audio/webm",
          streamUrl = "http://127.0.0.1:$port/chunked",
          durationSeconds = 119L,
          contentLengthBytes = totalSize.toLong(),
          requiredUserAgent = "TestAgent/1.0",
          downloadMode = StreamDownloadMode.QUERY_RANGE
        )

        val context = RuntimeEnvironment.getApplication()
        val result = SongDownloader.downloadFormatToApp(
          context = context,
          title = "Mid-Stream Resume Test",
          artist = "AURIX",
          format = format,
          onProgress = {}
        )

        assertTrue("Expected download to resume chunk 1 via Range header after query-range 403", result.isSuccess)
        val savedFile = File(result.getOrThrow().uri.path!!)
        assertEquals(totalSize.toLong(), savedFile.length())
        assertTrue(savedFile.readBytes().contentEquals(payload))
        savedFile.delete()
      } finally {
        server.stop(0)
      }
    }
  }

  @Test
  fun downloadFormatToApp_returnsClearHttp403ErrorWhenAllCandidatesFail() {
    runBlocking {
      val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
      server.createContext("/always403") { exchange ->
        exchange.sendResponseHeaders(403, -1)
        exchange.close()
      }
      server.start()

      try {
        val port = server.address.port
        val format = AudioFormatOption(
          id = "fmt_fail_403",
          formatLabel = "WEBM",
          qualityLabel = "160 kbps Opus",
          detailLabel = "Opus · 160 kbps",
          extension = "webm",
          mimeType = "audio/webm",
          streamUrl = "http://127.0.0.1:$port/always403",
          durationSeconds = 119L,
          contentLengthBytes = 1_900_000L,
          requiredUserAgent = "TestAgent/1.0",
          downloadMode = StreamDownloadMode.DIRECT
        )
        val result = SongDownloader.downloadFormatToApp(
          context = RuntimeEnvironment.getApplication(),
          title = "Always 403 Test",
          artist = "AURIX",
          format = format,
          onProgress = {}
        )
        assertTrue(result.isFailure)
        val msg = result.exceptionOrNull()?.message.orEmpty()
        assertTrue("Expected clear HTTP 403 message, got: $msg", msg.contains("403"))
      } finally {
        server.stop(0)
      }
    }
  }
}
