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
}
