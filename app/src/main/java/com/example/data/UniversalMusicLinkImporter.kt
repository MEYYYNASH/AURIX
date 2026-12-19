package com.example.data

import android.net.Uri
import com.example.model.AudioFormatOption
import com.example.model.Song
import com.example.model.StreamCandidate
import com.example.model.StreamDownloadMode
import com.example.model.YoutubeAnalysisResult
import com.example.model.YoutubePlaylistResult
import com.example.recommendation.TrackMetadataClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.abs

enum class MusicImportPlatform(
  val id: String,
  val displayName: String,
  val badgeLabel: String
) {
  SPOTIFY("spotify", "Spotify", "SPOTIFY"),
  YOUTUBE("youtube", "YouTube / YT Music", "YOUTUBE"),
  APPLE_MUSIC("apple_music", "Apple Music", "APPLE MUSIC"),
  DEEZER("deezer", "Deezer", "DEEZER"),
  SOUNDCLOUD("soundcloud", "SoundCloud", "SOUNDCLOUD"),
  TIKTOK("tiktok", "TikTok", "TIKTOK"),
  DIRECT_AUDIO("direct_audio", "Direct Audio URL", "DIRECT AUDIO"),
  TRACKLIST_TEXT("tracklist", "Tracklist / CSV / M3U", "TRACKLIST")
}

data class ImportedTrackMeta(
  val idHint: String,
  val title: String,
  val artist: String,
  val album: String = "",
  val artworkUrl: String = "",
  val durationSeconds: Long = 0L,
  val directStreamUrl: String? = null
)

sealed class UniversalImportOutcome {
  data class SingleTrack(
    val analysis: YoutubeAnalysisResult,
    val platform: MusicImportPlatform
  ) : UniversalImportOutcome()

  data class PlaylistOrAlbum(
    val playlist: YoutubePlaylistResult,
    val platform: MusicImportPlatform
  ) : UniversalImportOutcome()

  data class Error(
    val message: String,
    val platform: MusicImportPlatform? = null
  ) : UniversalImportOutcome()
}

object UniversalMusicLinkImporter {

  private const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

  private val httpClient: OkHttpClient by lazy {
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .followRedirects(true)
      .followSslRedirects(true)
      .build()
  }

  fun detectPlatform(rawInput: String): MusicImportPlatform? {
    val trimmed = rawInput.trim()
    if (trimmed.isBlank()) return null
    val lower = trimmed.lowercase(Locale.US)

    return when {
      lower.contains("open.spotify.com") ||
        lower.contains("spotify.link") ||
        lower.contains("spoti.fi") ||
        lower.contains("spotify.com") ||
        lower.startsWith("spotify:track:") ||
        lower.startsWith("spotify:playlist:") ||
        lower.startsWith("spotify:album:") ||
        lower.startsWith("spotify:artist:") -> MusicImportPlatform.SPOTIFY

      lower.contains("youtube.com") ||
        lower.contains("youtu.be") ||
        lower.contains("music.youtube.com") -> MusicImportPlatform.YOUTUBE

      lower.contains("music.apple.com") ||
        lower.contains("itunes.apple.com") -> MusicImportPlatform.APPLE_MUSIC

      lower.contains("deezer.com") ||
        lower.contains("deezer.page.link") -> MusicImportPlatform.DEEZER

      lower.contains("soundcloud.com") ||
        lower.contains("on.soundcloud.com") -> MusicImportPlatform.SOUNDCLOUD

      lower.contains("tiktok.com") ||
        lower.contains("tiktokv.com") ||
        lower.contains("musical.ly") -> MusicImportPlatform.TIKTOK

      isDirectAudioUrl(lower) -> MusicImportPlatform.DIRECT_AUDIO

      isMultiLineTracklistOrCsvOrM3u(trimmed) -> MusicImportPlatform.TRACKLIST_TEXT

      else -> null
    }
  }

  /**
   * Extracts the first valid URL from a shared text snippet (e.g., "Listen to this playlist on Spotify: https://open.spotify.com/...")
   * or returns the full text if it is a multi-line tracklist or Spotify URI.
   */
  fun extractCleanInputOrUrl(rawInput: String): String {
    val trimmed = rawInput.trim()
    if (trimmed.startsWith("spotify:", ignoreCase = true)) return trimmed
    if (isMultiLineTracklistOrCsvOrM3u(trimmed)) return trimmed
    val urlMatch = Regex("""https?://[^\s"'<>]+""", RegexOption.IGNORE_CASE).find(trimmed)
    return urlMatch?.value?.trimEnd('.', ',', ')', ']') ?: trimmed
  }

  private fun isDirectAudioUrl(lowerUrl: String): Boolean {
    if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) return false
    val pathPart = lowerUrl.substringBefore('?').substringBefore('#')
    return pathPart.endsWith(".mp3") ||
      pathPart.endsWith(".m4a") ||
      pathPart.endsWith(".flac") ||
      pathPart.endsWith(".wav") ||
      pathPart.endsWith(".ogg") ||
      pathPart.endsWith(".opus") ||
      pathPart.endsWith(".aac")
  }

  fun isMultiLineTracklistOrCsvOrM3u(input: String): Boolean {
    val lines = input.lines().map { it.trim() }.filter { it.isNotBlank() && !it.startsWith("#EXTM3U") }
    if (lines.size >= 2) return true
    if (input.contains("#EXTINF:", ignoreCase = true)) return true
    if (input.contains("Track Name,Artist Name", ignoreCase = true) ||
      input.contains("Track URI,Track Name", ignoreCase = true)
    ) return true
    return false
  }

  fun isUnresolvedSearchStreamUrl(streamUrl: String): Boolean {
    return streamUrl.startsWith("yt_search:", ignoreCase = true)
  }

  fun buildDeferredSearchStreamUrl(title: String, artist: String): String {
    val query = "$title $artist".trim()
    return "yt_search:${URLEncoder.encode(query, "UTF-8")}"
  }

  fun extractSearchQueryFromStreamUrl(streamUrl: String): String? {
    if (!isUnresolvedSearchStreamUrl(streamUrl)) return null
    val encoded = streamUrl.substringAfter(":", "").trim()
    if (encoded.isBlank()) return null
    return runCatching { URLDecoder.decode(encoded, "UTF-8") }.getOrDefault(encoded)
  }

  /**
   * Resolves a track (title + artist + optional target duration) to the best matching YouTube videoId.
   */
  suspend fun resolveBestYoutubeVideoForTrack(
    title: String,
    artist: String,
    targetDurationSec: Long = 0L
  ): YoutubeSearchItem? = withContext(Dispatchers.IO) {
    val cleanTitle = title.trim()
    val cleanArtist = artist.trim()
    val primaryQuery = if (cleanArtist.isNotBlank() && !cleanArtist.equals("Unknown Artist", ignoreCase = true)) {
      "$cleanTitle $cleanArtist official audio"
    } else {
      "$cleanTitle official audio"
    }

    val candidates = runCatching {
      YoutubeExtractor.searchSongs(query = primaryQuery, limit = 6)
    }.getOrNull().orEmpty().ifEmpty {
      runCatching {
        YoutubeExtractor.searchSongs(query = "$cleanTitle $cleanArtist".trim(), limit = 5)
      }.getOrNull().orEmpty()
    }

    if (candidates.isEmpty()) return@withContext null

    candidates.maxByOrNull { item ->
      scoreCandidateMatch(item, cleanTitle, cleanArtist, targetDurationSec)
    }
  }

  private fun scoreCandidateMatch(
    item: YoutubeSearchItem,
    targetTitle: String,
    targetArtist: String,
    targetDurationSec: Long
  ): Int {
    var score = 0
    val rawLower = item.rawTitle.lowercase(Locale.US)
    val authorLower = item.author.lowercase(Locale.US)
    val titleLower = targetTitle.lowercase(Locale.US)
    val artistLower = targetArtist.lowercase(Locale.US)

    if (rawLower.contains(titleLower)) score += 45
    if (artistLower.isNotBlank() && (rawLower.contains(artistLower) || authorLower.contains(artistLower))) {
      score += 35
    }
    if (authorLower.contains("topic") || rawLower.contains("official audio") || rawLower.contains("lyrics")) {
      score += 15
    }
    if (rawLower.contains("1 hour") || rawLower.contains("slowed") || rawLower.contains("nightcore") || rawLower.contains("karaoke")) {
      score -= 40
    }
    if (item.durationSeconds in 60L..540L) {
      score += 20
    } else if (item.durationSeconds < 45L || item.durationSeconds > 720L) {
      score -= 50
    }
    if (targetDurationSec > 30L && item.durationSeconds > 0L) {
      val diff = abs(item.durationSeconds - targetDurationSec)
      when {
        diff <= 5L -> score += 35
        diff <= 15L -> score += 20
        diff <= 35L -> score += 5
        diff > 90L -> score -= 25
      }
    }
    return score
  }

  /**
   * Universal entry point for non-YouTube URLs or multi-line tracklists/CSV/M3U content.
   */
  suspend fun importFromInput(rawInput: String): UniversalImportOutcome = withContext(Dispatchers.IO) {
    val cleaned = extractCleanInputOrUrl(rawInput)
    val platform = detectPlatform(cleaned)

    when (platform) {
      MusicImportPlatform.SPOTIFY -> importFromSpotify(cleaned)
      MusicImportPlatform.DEEZER -> importFromDeezer(cleaned)
      MusicImportPlatform.APPLE_MUSIC -> importFromAppleMusic(cleaned)
      MusicImportPlatform.SOUNDCLOUD -> importFromSoundCloud(cleaned)
      MusicImportPlatform.TIKTOK -> importFromTikTok(cleaned)
      MusicImportPlatform.DIRECT_AUDIO -> importDirectAudioUrl(cleaned)
      MusicImportPlatform.TRACKLIST_TEXT -> importTracklistText(cleaned, customTitle = null)
      else -> {
        // If user pasted a single "Artist - Song Title" query into the Link box, try resolving it directly!
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
          !cleaned.startsWith("https://", ignoreCase = true) &&
          cleaned.length in 3..140
        ) {
          importSingleQueryAsTrack(cleaned)
        } else {
          UniversalImportOutcome.Error(
            "Unsupported link. Paste a Spotify, YouTube, YouTube Music, TikTok, Apple Music, Deezer, or SoundCloud link, or paste a multi-line song list."
          )
        }
      }
    }
  }

  // ============================================================================
  // 1. SPOTIFY IMPORTER (Track, Playlist, Album, Artist, Short Links & URIs)
  // ============================================================================

  private data class SpotifyEntityRef(
    val type: String, // "track", "playlist", "album", "artist"
    val id: String,
    val canonicalUrl: String
  )

  private fun parseSpotifyEntity(urlOrUri: String): SpotifyEntityRef? {
    val trimmed = urlOrUri.trim()
    // 1. spotify:playlist:37i9dQZF1DXcBWIGoYBM5M
    val uriMatch = Regex("""^spotify:(track|playlist|album|artist):([A-Za-z0-9]+)$""", RegexOption.IGNORE_CASE)
      .find(trimmed)
    if (uriMatch != null) {
      val type = uriMatch.groupValues[1].lowercase(Locale.US)
      val id = uriMatch.groupValues[2]
      return SpotifyEntityRef(type, id, "https://open.spotify.com/$type/$id")
    }

    // 2. https://open.spotify.com/intl-xx/playlist/37i9dQZF1DXcBWIGoYBM5M?...
    val urlMatch = Regex(
      """spotify\.com/(?:intl-[a-z]{2}/|embed/|user/[^/]+/)?(track|playlist|album|artist)/([A-Za-z0-9]+)""",
      RegexOption.IGNORE_CASE
    ).find(trimmed)
    if (urlMatch != null) {
      val type = urlMatch.groupValues[1].lowercase(Locale.US)
      val id = urlMatch.groupValues[2]
      return SpotifyEntityRef(type, id, "https://open.spotify.com/$type/$id")
    }
    return null
  }

  private fun resolveFinalRedirectUrl(url: String): String {
    if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
      return url
    }
    return runCatching {
      val req = Request.Builder()
        .url(url)
        .header("User-Agent", DESKTOP_UA)
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        resp.request.url.toString()
      }
    }.getOrDefault(url)
  }

  private fun fetchText(url: String): String? {
    return runCatching {
      val req = Request.Builder()
        .url(url)
        .header("User-Agent", DESKTOP_UA)
        .header("Accept-Language", "en-US,en;q=0.9")
        .get()
        .build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return null
        resp.body?.string()
      }
    }.getOrNull()
  }

  private suspend fun importFromSpotify(rawUrlOrUri: String): UniversalImportOutcome {
    val resolvedUrl = if (
      rawUrlOrUri.contains("spotify.link", ignoreCase = true) ||
      rawUrlOrUri.contains("spoti.fi", ignoreCase = true) ||
      rawUrlOrUri.contains("tospotify.com", ignoreCase = true)
    ) {
      resolveFinalRedirectUrl(rawUrlOrUri)
    } else {
      rawUrlOrUri
    }

    val entity = parseSpotifyEntity(resolvedUrl)
      ?: return UniversalImportOutcome.Error(
        message = "Could not detect a valid Spotify track, playlist, or album ID in this link.",
        platform = MusicImportPlatform.SPOTIFY
      )

    val embedUrl = "https://open.spotify.com/embed/${entity.type}/${entity.id}"
    val embedHtml = fetchText(embedUrl).orEmpty()

    // Extract __NEXT_DATA__ JSON from Spotify Embed page
    val nextDataJson = extractSpotifyNextDataEntity(embedHtml)

    // Also fetch oEmbed as reliable fallback for title & cover art
    val oembedJson = runCatching {
      val oembedUrl = "https://open.spotify.com/oembed?url=${URLEncoder.encode(entity.canonicalUrl, "UTF-8")}"
      fetchText(oembedUrl)?.let { JSONObject(it) }
    }.getOrNull()

    val fallbackTitle = oembedJson?.optString("title")?.trim().orEmpty()
    val fallbackThumb = oembedJson?.optString("thumbnail_url")?.trim().orEmpty()

    if (entity.type == "track") {
      val trackMeta = parseSpotifySingleTrackFromEntity(
        entityId = entity.id,
        entityJson = nextDataJson,
        embedHtml = embedHtml,
        fallbackTitle = fallbackTitle,
        fallbackThumb = fallbackThumb
      ) ?: return UniversalImportOutcome.Error(
        message = "Unable to read Spotify track details. Make sure the Spotify track link is valid.",
        platform = MusicImportPlatform.SPOTIFY
      )

      return resolveImportedSingleTrack(
        meta = trackMeta,
        originalUrl = entity.canonicalUrl,
        platform = MusicImportPlatform.SPOTIFY
      )
    }

    // Playlist, Album, or Artist top tracks
    val parsedPlaylist = parseSpotifyTrackListFromEntity(
      entity = entity,
      entityJson = nextDataJson,
      embedHtml = embedHtml,
      fallbackTitle = fallbackTitle,
      fallbackThumb = fallbackThumb
    )

    if (parsedPlaylist == null || parsedPlaylist.tracks.isEmpty()) {
      return UniversalImportOutcome.Error(
        message = "Unable to extract songs from this Spotify ${entity.type}. Make sure the ${entity.type} is public.",
        platform = MusicImportPlatform.SPOTIFY
      )
    }

    val playlistResult = buildPlayablePlaylistResult(
      playlistId = "sp_${entity.type}_${entity.id}",
      originalUrl = entity.canonicalUrl,
      title = parsedPlaylist.title,
      author = parsedPlaylist.author,
      thumbnailUrl = parsedPlaylist.thumbnailUrl,
      rawTracks = parsedPlaylist.tracks,
      sourceTag = "Spotify"
    )

    return UniversalImportOutcome.PlaylistOrAlbum(
      playlist = playlistResult,
      platform = MusicImportPlatform.SPOTIFY
    )
  }

  private fun extractSpotifyNextDataEntity(embedHtml: String): JSONObject? {
    if (embedHtml.isBlank()) return null
    val nextDataMatch = Regex(
      """<script[^>]*id=["']__NEXT_DATA__["'][^>]*>(.*?)</script>""",
      setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    ).find(embedHtml)
    val rawJson = nextDataMatch?.groupValues?.getOrNull(1)?.trim()
    if (!rawJson.isNullOrBlank()) {
      runCatching {
        val root = JSONObject(rawJson)
        val entity = root
          .optJSONObject("props")
          ?.optJSONObject("pageProps")
          ?.optJSONObject("state")
          ?.optJSONObject("data")
          ?.optJSONObject("entity")
        if (entity != null) return entity
      }
    }

    // Secondary check: resource script tag if present
    val resourceMatch = Regex(
      """<script[^>]*id=["']resource["'][^>]*>(.*?)</script>""",
      setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    ).find(embedHtml)
    val resJson = resourceMatch?.groupValues?.getOrNull(1)?.trim()
    if (!resJson.isNullOrBlank()) {
      return runCatching { JSONObject(resJson) }.getOrNull()
    }
    return null
  }

  private fun extractSpotifyBestCoverUrl(entityJson: JSONObject?, fallbackThumb: String): String {
    if (entityJson != null) {
      val sources = entityJson.optJSONObject("coverArt")?.optJSONArray("sources")
        ?: entityJson.optJSONObject("visualIdentity")?.optJSONArray("image")
        ?: entityJson.optJSONArray("images")
      if (sources != null && sources.length() > 0) {
        var bestUrl = ""
        var bestWidth = -1
        for (i in 0 until sources.length()) {
          val img = sources.optJSONObject(i) ?: continue
          val url = img.optString("url").trim()
          val w = img.optInt("width", img.optInt("maxWidth", 0))
          if (url.isNotBlank() && w >= bestWidth) {
            bestWidth = w
            bestUrl = url
          }
        }
        if (bestUrl.isNotBlank()) return bestUrl
      }
    }
    return fallbackThumb
  }

  private fun parseSpotifySingleTrackFromEntity(
    entityId: String,
    entityJson: JSONObject?,
    embedHtml: String,
    fallbackTitle: String,
    fallbackThumb: String
  ): ImportedTrackMeta? {
    var title = entityJson?.optString("title")?.trim().orEmpty()
      .ifBlank { entityJson?.optString("name")?.trim().orEmpty() }
    var artist = entityJson?.optString("subtitle")?.trim().orEmpty()

    if (artist.isBlank() && entityJson != null) {
      val artistsArr = entityJson.optJSONArray("artists")
      if (artistsArr != null && artistsArr.length() > 0) {
        val names = mutableListOf<String>()
        for (i in 0 until artistsArr.length()) {
          val a = artistsArr.optJSONObject(i)?.optString("name")?.trim().orEmpty()
          if (a.isNotBlank()) names.add(a)
        }
        artist = names.joinToString(", ")
      }
    }

    val durationMs = entityJson?.optLong("duration", 0L)?.takeIf { it > 0L }
      ?: entityJson?.optLong("duration_ms", 0L)
      ?: 0L
    val coverUrl = extractSpotifyBestCoverUrl(entityJson, fallbackThumb)

    if (title.isBlank() && fallbackTitle.isNotBlank()) {
      // oEmbed title or OpenGraph title
      title = fallbackTitle
    }

    if (artist.isBlank() && embedHtml.isNotBlank()) {
      val ogDesc = extractHtmlMetaTag(embedHtml, "og:description")
      // Spotify og:description is typically "Artist · Song · YYYY" or "Listen to X on Spotify. Artist · Song · 2024."
      if (ogDesc.contains("·")) {
        val parts = ogDesc.split("·").map { it.trim() }
        if (parts.isNotEmpty()) {
          artist = parts.first().substringAfterLast(". ").trim()
        }
      }
    }

    if (title.isBlank()) return null

    // Clean up "Song - Artist" if oEmbed combined them
    if (artist.isBlank() && title.contains(" - ")) {
      val (parsedT, parsedA) = YoutubeTitleCleaner.parseTitleAndArtist(title, "", cleanEnabled = true)
      if (parsedT.isNotBlank()) title = parsedT
      if (parsedA.isNotBlank()) artist = parsedA
    }

    return ImportedTrackMeta(
      idHint = "sp_track_$entityId",
      title = title,
      artist = artist.ifBlank { "Spotify Artist" },
      artworkUrl = coverUrl,
      durationSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    )
  }

  private data class RawImportedPlaylist(
    val title: String,
    val author: String,
    val thumbnailUrl: String,
    val tracks: List<ImportedTrackMeta>
  )

  private suspend fun parseSpotifyTrackListFromEntity(
    entity: SpotifyEntityRef,
    entityJson: JSONObject?,
    embedHtml: String,
    fallbackTitle: String,
    fallbackThumb: String
  ): RawImportedPlaylist? {
    val playlistTitle = entityJson?.optString("name")?.trim().orEmpty()
      .ifBlank { entityJson?.optString("title")?.trim().orEmpty() }
      .ifBlank { fallbackTitle }
      .ifBlank { "Spotify ${entity.type.replaceFirstChar { it.uppercase() }}" }

    val playlistAuthor = entityJson?.optString("subtitle")?.trim().orEmpty()
      .ifBlank {
        entityJson?.optJSONObject("ownerV2")?.optJSONObject("data")?.optString("name")?.trim().orEmpty()
      }
      .ifBlank { "Spotify" }

    val coverUrl = extractSpotifyBestCoverUrl(entityJson, fallbackThumb)
    val tracks = mutableListOf<ImportedTrackMeta>()

    val trackListArr = entityJson?.optJSONArray("trackList")
      ?: entityJson?.optJSONObject("tracks")?.optJSONArray("items")

    if (trackListArr != null && trackListArr.length() > 0) {
      for (i in 0 until trackListArr.length()) {
        val item = trackListArr.optJSONObject(i) ?: continue
        val trackObj = item.optJSONObject("track") ?: item
        val tTitle = trackObj.optString("title").trim()
          .ifBlank { trackObj.optString("name").trim() }
        if (tTitle.isBlank()) continue

        var tArtist = trackObj.optString("subtitle").trim()
        if (tArtist.isBlank()) {
          val artistsArr = trackObj.optJSONArray("artists")
          if (artistsArr != null && artistsArr.length() > 0) {
            val names = mutableListOf<String>()
            for (j in 0 until artistsArr.length()) {
              val n = artistsArr.optJSONObject(j)?.optString("name")?.trim().orEmpty()
              if (n.isNotBlank()) names.add(n)
            }
            tArtist = names.joinToString(", ")
          }
        }
        // Clean non-breaking spaces (\u00A0) that Spotify embeds in subtitle strings
        tArtist = tArtist.replace('\u00A0', ' ').trim().ifBlank { playlistAuthor }

        val durMs = trackObj.optLong("duration", 0L).takeIf { it > 0L }
          ?: trackObj.optLong("duration_ms", 0L)
        val uri = trackObj.optString("uri").trim()
        val trackId = uri.substringAfterLast(":", "idx_$i")

        tracks.add(
          ImportedTrackMeta(
            idHint = "sp_${entity.id}_$trackId",
            title = tTitle.replace('\u00A0', ' ').trim(),
            artist = tArtist,
            album = playlistTitle,
            artworkUrl = coverUrl,
            durationSeconds = (durMs / 1000L).coerceAtLeast(0L)
          )
        )
      }
    }

    // Fallback: if trackListArr wasn't in embed HTML, check public page meta music:song links or Deezer/iTunes album match
    if (tracks.isEmpty() && playlistTitle.isNotBlank()) {
      val fallbackTracks = searchAlbumOrPlaylistFallbackTracks(playlistTitle, playlistAuthor, coverUrl)
      tracks.addAll(fallbackTracks)
    }

    if (tracks.isEmpty()) return null

    return RawImportedPlaylist(
      title = playlistTitle,
      author = "Spotify • $playlistAuthor",
      thumbnailUrl = coverUrl,
      tracks = tracks
    )
  }

  // ============================================================================
  // 2. DEEZER PUBLIC API IMPORTER (Track, Playlist, Album)
  // ============================================================================

  private suspend fun importFromDeezer(rawUrl: String): UniversalImportOutcome {
    val resolvedUrl = if (rawUrl.contains("deezer.page.link", ignoreCase = true)) {
      resolveFinalRedirectUrl(rawUrl)
    } else {
      rawUrl
    }

    val match = Regex("""deezer\.com/(?:[a-z]{2}/)?(track|playlist|album)/(\d+)""", RegexOption.IGNORE_CASE)
      .find(resolvedUrl)
      ?: return UniversalImportOutcome.Error(
        message = "Could not find a valid Deezer track, playlist, or album ID in this link.",
        platform = MusicImportPlatform.DEEZER
      )

    val type = match.groupValues[1].lowercase(Locale.US)
    val id = match.groupValues[2]

    val apiJsonStr = fetchText("https://api.deezer.com/$type/$id")
      ?: return UniversalImportOutcome.Error(
        message = "Unable to reach Deezer for this $type link.",
        platform = MusicImportPlatform.DEEZER
      )

    val root = runCatching { JSONObject(apiJsonStr) }.getOrNull()
      ?: return UniversalImportOutcome.Error(
        message = "Invalid response from Deezer.",
        platform = MusicImportPlatform.DEEZER
      )

    if (type == "track") {
      val title = root.optString("title").trim()
      val artist = root.optJSONObject("artist")?.optString("name")?.trim().orEmpty()
      val albumObj = root.optJSONObject("album")
      val cover = albumObj?.optString("cover_xl")?.takeIf { it.isNotBlank() }
        ?: albumObj?.optString("cover_big").orEmpty()
      val durSec = root.optLong("duration", 0L)
      if (title.isBlank()) {
        return UniversalImportOutcome.Error("Could not read Deezer track details.", MusicImportPlatform.DEEZER)
      }
      return resolveImportedSingleTrack(
        meta = ImportedTrackMeta(
          idHint = "dz_track_$id",
          title = title,
          artist = artist.ifBlank { "Deezer Artist" },
          album = albumObj?.optString("title").orEmpty(),
          artworkUrl = cover,
          durationSeconds = durSec
        ),
        originalUrl = resolvedUrl,
        platform = MusicImportPlatform.DEEZER
      )
    }

    val playlistTitle = root.optString("title").trim().ifBlank { "Deezer ${type.replaceFirstChar { it.uppercase() }}" }
    val creator = root.optJSONObject("creator")?.optString("name")?.trim()
      ?: root.optJSONObject("artist")?.optString("name")?.trim()
      ?: "Deezer"
    val cover = root.optString("picture_xl").takeIf { it.isNotBlank() }
      ?: root.optString("cover_xl").takeIf { it.isNotBlank() }
      ?: root.optString("picture_big").takeIf { it.isNotBlank() }
      ?: root.optString("cover_big").orEmpty()

    val tracksArr = root.optJSONObject("tracks")?.optJSONArray("data")
    val tracks = mutableListOf<ImportedTrackMeta>()
    if (tracksArr != null) {
      for (i in 0 until tracksArr.length()) {
        val t = tracksArr.optJSONObject(i) ?: continue
        val tId = t.optLong("id", i.toLong())
        val tTitle = t.optString("title").trim()
        if (tTitle.isBlank()) continue
        val tArtist = t.optJSONObject("artist")?.optString("name")?.trim().orEmpty().ifBlank { creator }
        val tAlbumCover = t.optJSONObject("album")?.optString("cover_big")?.takeIf { it.isNotBlank() } ?: cover
        val tDur = t.optLong("duration", 0L)
        tracks.add(
          ImportedTrackMeta(
            idHint = "dz_${id}_$tId",
            title = tTitle,
            artist = tArtist,
            album = playlistTitle,
            artworkUrl = tAlbumCover,
            durationSeconds = tDur
          )
        )
      }
    }

    if (tracks.isEmpty()) {
      return UniversalImportOutcome.Error(
        message = "No tracks found in this Deezer $type.",
        platform = MusicImportPlatform.DEEZER
      )
    }

    val playlistResult = buildPlayablePlaylistResult(
      playlistId = "dz_${type}_$id",
      originalUrl = resolvedUrl,
      title = playlistTitle,
      author = "Deezer • $creator",
      thumbnailUrl = cover,
      rawTracks = tracks,
      sourceTag = "Deezer"
    )
    return UniversalImportOutcome.PlaylistOrAlbum(playlistResult, MusicImportPlatform.DEEZER)
  }

  // ============================================================================
  // 3. APPLE MUSIC IMPORTER (Single Song, Album via iTunes Lookup, Playlist via HTML)
  // ============================================================================

  private suspend fun importFromAppleMusic(rawUrl: String): UniversalImportOutcome {
    val singleTrackId = runCatching { Uri.parse(rawUrl).getQueryParameter("i") }.getOrNull()
      ?: Regex("""music\.apple\.com/[^/]+/song/[^/]+/(\d+)""", RegexOption.IGNORE_CASE)
        .find(rawUrl)?.groupValues?.getOrNull(1)

    if (!singleTrackId.isNullOrBlank()) {
      val lookupJson = fetchText("https://itunes.apple.com/lookup?id=$singleTrackId")
      if (!lookupJson.isNullOrBlank()) {
        val results = runCatching { JSONObject(lookupJson).optJSONArray("results") }.getOrNull()
        val first = results?.optJSONObject(0)
        if (first != null) {
          val title = first.optString("trackName").trim()
          val artist = first.optString("artistName").trim()
          val album = first.optString("collectionName").trim()
          val art = first.optString("artworkUrl100").replace("100x100bb", "600x600bb")
          val durSec = (first.optLong("trackTimeMillis", 0L) / 1000L).coerceAtLeast(0L)
          if (title.isNotBlank()) {
            return resolveImportedSingleTrack(
              meta = ImportedTrackMeta(
                idHint = "am_track_$singleTrackId",
                title = title,
                artist = artist.ifBlank { "Apple Music" },
                album = album,
                artworkUrl = art,
                durationSeconds = durSec
              ),
              originalUrl = rawUrl,
              platform = MusicImportPlatform.APPLE_MUSIC
            )
          }
        }
      }
    }

    // Check if it's an Apple Music Album (/album/.../123456789)
    val albumIdMatch = Regex("""music\.apple\.com/[^/]+/album/(?:[^/]+/)?(\d+)""", RegexOption.IGNORE_CASE)
      .find(rawUrl)?.groupValues?.getOrNull(1)
    if (!albumIdMatch.isNullOrBlank()) {
      val lookupJson = fetchText("https://itunes.apple.com/lookup?id=$albumIdMatch&entity=song&limit=200")
      if (!lookupJson.isNullOrBlank()) {
        val results = runCatching { JSONObject(lookupJson).optJSONArray("results") }.getOrNull()
        if (results != null && results.length() > 0) {
          var collectionTitle = "Apple Music Album"
          var collectionArtist = "Apple Music"
          var collectionArt = ""
          val tracks = mutableListOf<ImportedTrackMeta>()

          for (i in 0 until results.length()) {
            val item = results.optJSONObject(i) ?: continue
            val wrapperType = item.optString("wrapperType")
            if (wrapperType == "collection") {
              collectionTitle = item.optString("collectionName").trim().ifBlank { collectionTitle }
              collectionArtist = item.optString("artistName").trim().ifBlank { collectionArtist }
              collectionArt = item.optString("artworkUrl100").replace("100x100bb", "600x600bb")
            } else if (wrapperType == "track" && item.optString("kind") == "song") {
              val tId = item.optLong("trackId", i.toLong())
              val tName = item.optString("trackName").trim()
              if (tName.isBlank()) continue
              val tArtist = item.optString("artistName").trim().ifBlank { collectionArtist }
              val tArt = item.optString("artworkUrl100").replace("100x100bb", "600x600bb").ifBlank { collectionArt }
              val tDur = (item.optLong("trackTimeMillis", 0L) / 1000L).coerceAtLeast(0L)
              tracks.add(
                ImportedTrackMeta(
                  idHint = "am_${albumIdMatch}_$tId",
                  title = tName,
                  artist = tArtist,
                  album = collectionTitle,
                  artworkUrl = tArt,
                  durationSeconds = tDur
                )
              )
            }
          }

          if (tracks.isNotEmpty()) {
            val playlistResult = buildPlayablePlaylistResult(
              playlistId = "am_album_$albumIdMatch",
              originalUrl = rawUrl,
              title = collectionTitle,
              author = "Apple Music • $collectionArtist",
              thumbnailUrl = collectionArt,
              rawTracks = tracks,
              sourceTag = "Apple Music"
            )
            return UniversalImportOutcome.PlaylistOrAlbum(playlistResult, MusicImportPlatform.APPLE_MUSIC)
          }
        }
      }
    }

    // Apple Music Playlist or fallback HTML OpenGraph / JSON-LD parsing
    val html = fetchText(rawUrl).orEmpty()
    val ogTitle = extractHtmlMetaTag(html, "og:title")
      .replace(" on Apple Music", "", ignoreCase = true)
      .trim()
    val ogImage = extractHtmlMetaTag(html, "og:image")
    if (ogTitle.isNotBlank()) {
      val fallbackTracks = searchAlbumOrPlaylistFallbackTracks(ogTitle, "", ogImage)
      if (fallbackTracks.isNotEmpty()) {
        val plId = rawUrl.substringAfterLast("/").substringBefore("?").ifBlank { "playlist" }
        val playlistResult = buildPlayablePlaylistResult(
          playlistId = "am_pl_$plId",
          originalUrl = rawUrl,
          title = ogTitle,
          author = "Apple Music",
          thumbnailUrl = ogImage,
          rawTracks = fallbackTracks,
          sourceTag = "Apple Music"
        )
        return UniversalImportOutcome.PlaylistOrAlbum(playlistResult, MusicImportPlatform.APPLE_MUSIC)
      }
    }

    return UniversalImportOutcome.Error(
      message = "Could not load tracks from this Apple Music link.",
      platform = MusicImportPlatform.APPLE_MUSIC
    )
  }

  // ============================================================================
  // 4. SOUNDCLOUD IMPORTER (Track & Sets/Playlists via oEmbed & Hydration)
  // ============================================================================

  private suspend fun importFromSoundCloud(rawUrl: String): UniversalImportOutcome {
    val resolvedUrl = if (rawUrl.contains("on.soundcloud.com", ignoreCase = true)) {
      resolveFinalRedirectUrl(rawUrl)
    } else {
      rawUrl
    }

    val oembedUrl = "https://soundcloud.com/oembed?format=json&url=${URLEncoder.encode(resolvedUrl, "UTF-8")}"
    val oembedObj = runCatching { fetchText(oembedUrl)?.let { JSONObject(it) } }.getOrNull()
    val rawTitle = oembedObj?.optString("title")?.trim().orEmpty()
    val author = oembedObj?.optString("author_name")?.trim().orEmpty()
    val thumb = oembedObj?.optString("thumbnail_url")?.trim().orEmpty()

    val cleanTitle = rawTitle.substringBefore(" by ").trim().ifBlank { rawTitle }
    if (cleanTitle.isBlank()) {
      return UniversalImportOutcome.Error(
        message = "Could not read SoundCloud track or set details from this link.",
        platform = MusicImportPlatform.SOUNDCLOUD
      )
    }

    val isSet = resolvedUrl.contains("/sets/", ignoreCase = true)
    if (isSet) {
      val fallbackTracks = searchAlbumOrPlaylistFallbackTracks(cleanTitle, author, thumb)
      if (fallbackTracks.isNotEmpty()) {
        val setId = resolvedUrl.substringAfter("/sets/").substringBefore("?").replace("/", "_")
        val playlistResult = buildPlayablePlaylistResult(
          playlistId = "sc_set_$setId",
          originalUrl = resolvedUrl,
          title = cleanTitle,
          author = "SoundCloud • ${author.ifBlank { "Set" }}",
          thumbnailUrl = thumb,
          rawTracks = fallbackTracks,
          sourceTag = "SoundCloud"
        )
        return UniversalImportOutcome.PlaylistOrAlbum(playlistResult, MusicImportPlatform.SOUNDCLOUD)
      }
    }

    return resolveImportedSingleTrack(
      meta = ImportedTrackMeta(
        idHint = "sc_track_${cleanTitle.hashCode()}",
        title = cleanTitle,
        artist = author.ifBlank { "SoundCloud Artist" },
        artworkUrl = thumb
      ),
      originalUrl = resolvedUrl,
      platform = MusicImportPlatform.SOUNDCLOUD
    )
  }

  // ============================================================================
  // 4B. TIKTOK IMPORTER (Short vt/vm/t links, Video, Photo & Sound URLs)
  // ============================================================================

  private suspend fun importFromTikTok(rawUrl: String): UniversalImportOutcome {
    val expandedUrl = resolveFinalRedirectUrl(rawUrl)
    val canonicalUrl = cleanTikTokCanonicalUrl(expandedUrl).ifBlank { rawUrl }

    val tikId = extractTikTokItemId(canonicalUrl)
      ?: extractTikTokItemId(expandedUrl)
      ?: rawUrl.hashCode().toUInt().toString()

    // 1. Try TikWM metadata + audio API (try canonical first, then original raw short link)
    val tikwmData = queryTikWmData(canonicalUrl)
      ?: if (!canonicalUrl.equals(rawUrl, ignoreCase = true)) queryTikWmData(rawUrl) else null

    // 2. Fallback / supplement via TikTok oEmbed + page hydration JSON
    val oembedObj = if (tikwmData == null) {
      runCatching {
        val oembedUrl = "https://www.tiktok.com/oembed?url=${URLEncoder.encode(canonicalUrl, "UTF-8")}"
        fetchText(oembedUrl)?.let { JSONObject(it) }
      }.getOrNull()
    } else null

    val pageItemStruct = if (tikwmData == null) {
      extractTikTokItemStructFromHtml(canonicalUrl)
        ?: if (!canonicalUrl.equals(expandedUrl, ignoreCase = true)) extractTikTokItemStructFromHtml(expandedUrl) else null
    } else null

    val musicInfoObj = tikwmData?.optJSONObject("music_info")
    val authorObj = tikwmData?.optJSONObject("author")

    val rawCaption = tikwmData?.optString("title")?.trim().orEmpty()
      .ifBlank { pageItemStruct?.optString("desc")?.trim().orEmpty() }
      .ifBlank { oembedObj?.optString("title")?.trim().orEmpty() }

    val musicTitle = musicInfoObj?.optString("title")?.trim().orEmpty()
      .ifBlank { pageItemStruct?.optJSONObject("music")?.optString("title")?.trim().orEmpty() }

    val musicAuthor = musicInfoObj?.optString("author")?.trim().orEmpty()
      .ifBlank { pageItemStruct?.optJSONObject("music")?.optString("authorName")?.trim().orEmpty() }

    val isOriginalSoundFlag = musicInfoObj?.optBoolean("original", false) == true ||
      pageItemStruct?.optJSONObject("music")?.optBoolean("original", false) == true ||
      isGenericTikTokSoundTitle(musicTitle)

    val authorNickname = authorObj?.optString("nickname")?.trim().orEmpty()
      .ifBlank { authorObj?.optString("unique_id")?.trim().orEmpty() }
      .ifBlank { pageItemStruct?.optJSONObject("author")?.optString("nickname")?.trim().orEmpty() }
      .ifBlank { pageItemStruct?.optJSONObject("author")?.optString("uniqueId")?.trim().orEmpty() }
      .ifBlank { oembedObj?.optString("author_name")?.trim().orEmpty() }

    val cleanedCaption = cleanTikTokCaptionTitle(rawCaption)
    val finalTitle = when {
      musicTitle.isNotBlank() && !isGenericTikTokSoundTitle(musicTitle) -> musicTitle
      cleanedCaption.isNotBlank() -> cleanedCaption
      musicTitle.isNotBlank() -> musicTitle
      authorNickname.isNotBlank() -> "TikTok Sound • $authorNickname"
      else -> "TikTok Audio"
    }

    val finalArtist = when {
      musicAuthor.isNotBlank() && !isGenericTikTokArtist(musicAuthor) -> musicAuthor
      authorNickname.isNotBlank() -> authorNickname
      else -> "TikTok"
    }

    val coverUrl = normalizeTikWmUrl(
      musicInfoObj?.optString("cover")?.trim().orEmpty()
        .ifBlank { tikwmData?.optString("origin_cover")?.trim().orEmpty() }
        .ifBlank { tikwmData?.optString("cover")?.trim().orEmpty() }
        .ifBlank { pageItemStruct?.optJSONObject("music")?.optString("coverLarge")?.trim().orEmpty() }
        .ifBlank { pageItemStruct?.optJSONObject("video")?.optString("cover")?.trim().orEmpty() }
        .ifBlank { oembedObj?.optString("thumbnail_url")?.trim().orEmpty() }
    )

    val musicDurSec = (musicInfoObj?.optLong("duration", 0L) ?: 0L)
      .takeIf { it > 0L }
      ?: (pageItemStruct?.optJSONObject("music")?.optLong("duration", 0L) ?: 0L)
    val videoDurSec = (tikwmData?.optLong("duration", 0L) ?: 0L)
      .takeIf { it > 0L }
      ?: (pageItemStruct?.optJSONObject("video")?.optLong("duration", 0L) ?: 0L)
    val durationSec = musicDurSec.takeIf { it > 0L } ?: videoDurSec

    // Collect candidate direct audio URLs (MP3) and fallback video-audio URLs (MP4)
    val rawMp3Candidates = buildList {
      normalizeTikWmUrl(musicInfoObj?.optString("play")?.trim().orEmpty()).takeIf { it.isNotBlank() }?.let(::add)
      normalizeTikWmUrl(tikwmData?.optString("music")?.trim().orEmpty()).takeIf { it.isNotBlank() }?.let(::add)
      pageItemStruct?.optJSONObject("music")?.optString("playUrl")?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
    }.distinct()

    val rawMp4Candidates = buildList {
      normalizeTikWmUrl(tikwmData?.optString("hdplay")?.trim().orEmpty()).takeIf { it.isNotBlank() }?.let(::add)
      normalizeTikWmUrl(tikwmData?.optString("play")?.trim().orEmpty()).takeIf { it.isNotBlank() }?.let(::add)
      pageItemStruct?.optJSONObject("video")?.optString("playAddr")?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
      pageItemStruct?.optJSONObject("video")?.optString("downloadAddr")?.trim()?.takeIf { it.isNotBlank() }?.let(::add)
    }.distinct()

    val verifiedMp3Urls = rawMp3Candidates.mapNotNull { url ->
      val ref = if (url.contains("tiktokcdn", ignoreCase = true) || url.contains("tiktok.com", ignoreCase = true)) {
        "https://www.tiktok.com/"
      } else null
      val sizeOrOk = probeTikTokStream(url, ref)
      if (sizeOrOk != null) url to (ref to sizeOrOk) else null
    }

    val verifiedMp4Urls = rawMp4Candidates.mapNotNull { url ->
      val ref = if (url.contains("tiktokcdn", ignoreCase = true) || url.contains("tiktok.com", ignoreCase = true)) {
        "https://www.tiktok.com/"
      } else null
      val sizeOrOk = probeTikTokStream(url, ref)
      if (sizeOrOk != null) url to (ref to sizeOrOk) else null
    }

    val formats = mutableListOf<AudioFormatOption>()

    if (verifiedMp3Urls.isNotEmpty()) {
      val primary = verifiedMp3Urls.first()
      val primaryUrl = primary.first
      val primaryRef = primary.second.first
      val primarySize = primary.second.second
      verifiedMp3Urls.forEach { (u, meta) -> StreamHeaderRegistry.register(u, DESKTOP_UA, meta.first) }
      verifiedMp4Urls.forEach { (u, meta) -> StreamHeaderRegistry.register(u, DESKTOP_UA, meta.first) }

      val mp3Candidates = verifiedMp3Urls.map { (u, _) ->
        StreamCandidate(url = u, userAgent = DESKTOP_UA, downloadMode = StreamDownloadMode.DIRECT)
      } + verifiedMp4Urls.map { (u, _) ->
        StreamCandidate(url = u, userAgent = DESKTOP_UA, downloadMode = StreamDownloadMode.HEADER_RANGE)
      }

      formats.add(
        AudioFormatOption(
          id = "tt_mp3_$tikId",
          formatLabel = "MP3",
          qualityLabel = "Original TikTok Audio",
          detailLabel = "TikTok Sound • MP3 Audio",
          extension = "mp3",
          mimeType = "audio/mpeg",
          streamUrl = primaryUrl,
          durationSeconds = durationSec,
          contentLengthBytes = primarySize,
          requiredUserAgent = DESKTOP_UA,
          fallbackCandidates = mp3Candidates
        )
      )
      StreamHeaderRegistry.register(primaryUrl, DESKTOP_UA, primaryRef)
    }

    if (verifiedMp4Urls.isNotEmpty()) {
      val primaryMp4 = verifiedMp4Urls.first()
      val mp4Url = primaryMp4.first
      val mp4Ref = primaryMp4.second.first
      val mp4Size = primaryMp4.second.second
      verifiedMp4Urls.forEach { (u, meta) ->
        StreamHeaderRegistry.register(u, DESKTOP_UA, meta.first)
        StreamHeaderRegistry.markVideoUrl(u)
      }
      val hasHdMp4 = !normalizeTikWmUrl(tikwmData?.optString("hdplay")?.trim().orEmpty()).isBlank()

      formats.add(
        AudioFormatOption(
          id = "tt_mp4_$tikId",
          formatLabel = "MP4",
          qualityLabel = if (hasHdMp4) "HD TikTok Video" else "TikTok MP4 Video",
          detailLabel = "MP4 Video • Plays on 4 Video Themes",
          extension = "mp4",
          mimeType = "video/mp4",
          streamUrl = mp4Url,
          durationSeconds = durationSec,
          contentLengthBytes = mp4Size,
          requiredUserAgent = DESKTOP_UA,
          fallbackCandidates = verifiedMp4Urls.map { (u, _) ->
            StreamCandidate(url = u, userAgent = DESKTOP_UA, downloadMode = StreamDownloadMode.HEADER_RANGE)
          }
        )
      )
      StreamHeaderRegistry.register(mp4Url, DESKTOP_UA, mp4Ref)
      StreamHeaderRegistry.markVideoUrl(mp4Url)
    }

    // If direct TikTok streams failed, try matching the identified song cleanly on YouTube
    if (formats.isEmpty() && finalTitle != "TikTok Audio" && !isOriginalSoundFlag) {
      val resolvedYoutube = resolveImportedSingleTrack(
        meta = ImportedTrackMeta(
          idHint = "tt_$tikId",
          title = finalTitle,
          artist = finalArtist,
          artworkUrl = coverUrl,
          durationSeconds = durationSec
        ),
        originalUrl = canonicalUrl,
        platform = MusicImportPlatform.TIKTOK
      )
      if (resolvedYoutube is UniversalImportOutcome.SingleTrack) {
        return resolvedYoutube
      }
    }

    if (formats.isEmpty()) {
      return UniversalImportOutcome.Error(
        message = "Could not extract downloadable audio from this TikTok link. Please verify the post is public and try again.",
        platform = MusicImportPlatform.TIKTOK
      )
    }

    val analysis = YoutubeAnalysisResult(
      videoId = "tt_$tikId",
      originalUrl = canonicalUrl,
      videoTitle = if (finalArtist != "TikTok" && !finalTitle.contains(finalArtist, ignoreCase = true)) {
        "$finalTitle • $finalArtist (TIKTOK)"
      } else {
        "$finalTitle (TIKTOK)"
      },
      channelName = "TikTok • $finalArtist",
      thumbnailUrl = coverUrl,
      matchedTrackTitle = finalTitle,
      matchedArtist = finalArtist,
      durationSeconds = durationSec,
      formats = formats
    )
    return UniversalImportOutcome.SingleTrack(analysis, MusicImportPlatform.TIKTOK)
  }

  private fun cleanTikTokCanonicalUrl(url: String): String {
    val trimmed = url.trim()
    if (trimmed.isBlank()) return ""
    val pathWithItem = Regex("""^https?://(?:www\.|m\.)?tiktok\.com/@[^/?#]+/(?:video|photo)/\d+""", RegexOption.IGNORE_CASE)
      .find(trimmed)?.value
    if (!pathWithItem.isNullOrBlank()) return pathWithItem
    val musicPath = Regex("""^https?://(?:www\.|m\.)?tiktok\.com/music/[^/?#]+""", RegexOption.IGNORE_CASE)
      .find(trimmed)?.value
    if (!musicPath.isNullOrBlank()) return musicPath
    return trimmed.substringBefore('?')
  }

  private fun extractTikTokItemId(url: String): String? {
    val itemMatch = Regex("""/(?:video|photo|v)/(\d+)""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.getOrNull(1)
    if (!itemMatch.isNullOrBlank()) return itemMatch
    val musicMatch = Regex("""/music/[^/?#]*-(\d+)""", RegexOption.IGNORE_CASE).find(url)?.groupValues?.getOrNull(1)
    if (!musicMatch.isNullOrBlank()) return musicMatch
    return null
  }

  private fun queryTikWmData(targetUrl: String): JSONObject? {
    val encoded = runCatching { URLEncoder.encode(targetUrl, "UTF-8") }.getOrNull() ?: return null
    val endpoints = listOf(
      "https://www.tikwm.com/api/?url=$encoded&hd=1",
      "https://tikwm.com/api/?url=$encoded&hd=1"
    )
    for (endpoint in endpoints) {
      val raw = fetchText(endpoint) ?: continue
      val dataObj = runCatching {
        val root = JSONObject(raw)
        if (root.optInt("code", -1) == 0) root.optJSONObject("data") else null
      }.getOrNull()
      if (dataObj != null) return dataObj
    }
    return null
  }

  private fun normalizeTikWmUrl(raw: String): String {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return ""
    if (trimmed.startsWith("//")) return "https:$trimmed"
    if (trimmed.startsWith("/")) return "https://www.tikwm.com$trimmed"
    return trimmed
  }

  private fun extractTikTokItemStructFromHtml(url: String): JSONObject? {
    val html = fetchText(url).orEmpty()
    if (html.isBlank()) return null

    val universalMatch = Regex(
      """<script[^>]*id=["']__UNIVERSAL_DATA_FOR_REHYDRATION__["'][^>]*>(.*?)</script>""",
      setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    ).find(html)?.groupValues?.getOrNull(1)?.trim()

    if (!universalMatch.isNullOrBlank()) {
      val itemStruct = runCatching {
        JSONObject(universalMatch)
          .optJSONObject("__DEFAULT_SCOPE__")
          ?.optJSONObject("webapp.video-detail")
          ?.optJSONObject("itemInfo")
          ?.optJSONObject("itemStruct")
      }.getOrNull()
      if (itemStruct != null) return itemStruct
    }

    val sigiMatch = Regex(
      """<script[^>]*id=["']SIGI_STATE["'][^>]*>(.*?)</script>""",
      setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    ).find(html)?.groupValues?.getOrNull(1)?.trim()

    if (!sigiMatch.isNullOrBlank()) {
      val itemModule = runCatching { JSONObject(sigiMatch).optJSONObject("ItemModule") }.getOrNull()
      val firstKey = itemModule?.keys()?.let { if (it.hasNext()) it.next() else null }
      if (!firstKey.isNullOrBlank()) {
        return itemModule.optJSONObject(firstKey)
      }
    }
    return null
  }

  private fun probeTikTokStream(streamUrl: String, referer: String?): Long? {
    if (!streamUrl.startsWith("http://", ignoreCase = true) && !streamUrl.startsWith("https://", ignoreCase = true)) {
      return null
    }
    return runCatching {
      val reqBuilder = Request.Builder()
        .url(streamUrl)
        .header("User-Agent", DESKTOP_UA)
        .header("Accept", "*/*")
        .header("Range", "bytes=0-1023")
      if (!referer.isNullOrBlank()) {
        reqBuilder.header("Referer", referer)
      }
      httpClient.newCall(reqBuilder.build()).execute().use { resp ->
        if (!resp.isSuccessful && resp.code != 206) return@use null
        val contentType = resp.header("Content-Type")?.lowercase(Locale.US).orEmpty()
        if (contentType.contains("text/html") || contentType.contains("application/json")) return@use null
        val cr = resp.header("Content-Range")
        val totalFromCr = cr?.substringAfterLast('/')?.trim()?.toLongOrNull() ?: -1L
        val len = if (totalFromCr > 0L) totalFromCr else (resp.body?.contentLength() ?: -1L)
        if (resp.code == 200 && len in 0L..1024L) return@use null
        len
      }
    }.getOrNull()
  }

  private fun isGenericTikTokSoundTitle(title: String): Boolean {
    val t = title.trim().lowercase(Locale.US)
    if (t.isBlank()) return true
    return t.startsWith("original sound") ||
      t.startsWith("suara asli") ||
      t.startsWith("nhạc nền") ||
      t.startsWith("សំឡេងដើម") ||
      t.startsWith("sonido original") ||
      t.startsWith("som original") ||
      t.startsWith("son original") ||
      t.startsWith("เสียงต้นฉบับ") ||
      t.startsWith("원본 사운드") ||
      t.startsWith("オリジナル楽曲") ||
      t.startsWith("原声")
  }

  private fun isGenericTikTokArtist(artist: String): Boolean {
    val a = artist.trim().lowercase(Locale.US)
    return a.isBlank() || a == "unknown" || a == "tiktok"
  }

  private fun cleanTikTokCaptionTitle(rawCaption: String): String {
    if (rawCaption.isBlank()) return ""
    val withoutTags = rawCaption
      .replace(Regex("""#\S+"""), " ")
      .replace(Regex("""\s+"""), " ")
      .trim()
      .trim('-', '•', '|', ',')
      .trim()
    return if (withoutTags.length >= 2) {
      withoutTags.take(72)
    } else {
      rawCaption.replace(Regex("""\s+"""), " ").trim().take(72)
    }
  }

  // ============================================================================
  // 5. DIRECT AUDIO URL (.mp3, .flac, .m4a, .wav, .ogg) IMPORTER
  // ============================================================================

  private fun importDirectAudioUrl(rawUrl: String): UniversalImportOutcome {
    val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
    val fileName = uri?.lastPathSegment?.substringBefore('?')?.substringBefore('#').orEmpty()
    val ext = fileName.substringAfterLast('.', "mp3").lowercase(Locale.US)
    val baseName = fileName.substringBeforeLast('.').replace('_', ' ').replace('-', ' ').trim()
      .ifBlank { "Direct Audio Stream" }

    val (parsedTitle, parsedArtist) = YoutubeTitleCleaner.parseTitleAndArtist(baseName, "Direct Stream", cleanEnabled = true)
    val fmt = AudioFormatOption(
      id = "direct_${ext}_0",
      formatLabel = ext.uppercase(Locale.US),
      qualityLabel = "Direct Stream (${ext.uppercase(Locale.US)})",
      detailLabel = "Direct Audio Link",
      extension = ext,
      mimeType = when (ext) {
        "flac" -> "audio/flac"
        "m4a" -> "audio/mp4"
        "wav" -> "audio/wav"
        "ogg", "opus" -> "audio/ogg"
        else -> "audio/mpeg"
      },
      streamUrl = rawUrl,
      durationSeconds = 0L,
      contentLengthBytes = -1L,
      requiredUserAgent = DESKTOP_UA,
      fallbackCandidates = listOf(
        StreamCandidate(url = rawUrl, userAgent = DESKTOP_UA, downloadMode = StreamDownloadMode.DIRECT)
      )
    )

    val analysis = YoutubeAnalysisResult(
      videoId = "direct_${rawUrl.hashCode().toUInt()}",
      originalUrl = rawUrl,
      videoTitle = parsedTitle.ifBlank { baseName },
      channelName = parsedArtist.ifBlank { "Direct Audio Link" },
      thumbnailUrl = "",
      matchedTrackTitle = parsedTitle.ifBlank { baseName },
      matchedArtist = parsedArtist.ifBlank { "Direct Audio" },
      durationSeconds = 0L,
      formats = listOf(fmt)
    )
    return UniversalImportOutcome.SingleTrack(analysis, MusicImportPlatform.DIRECT_AUDIO)
  }

  // ============================================================================
  // 6. MULTI-LINE TRACKLIST / EXPORTIFY CSV / M3U PLAYLIST IMPORTER
  // ============================================================================

  suspend fun importTracklistText(
    rawText: String,
    customTitle: String? = null
  ): UniversalImportOutcome = withContext(Dispatchers.IO) {
    val lines = rawText.lines().map { it.trim() }.filter { it.isNotBlank() }
    if (lines.isEmpty()) {
      return@withContext UniversalImportOutcome.Error(
        message = "Paste at least one song or tracklist line to import.",
        platform = MusicImportPlatform.TRACKLIST_TEXT
      )
    }

    val parsedTracks = mutableListOf<ImportedTrackMeta>()
    var pendingExtInfTitle: String? = null
    var pendingExtInfDurationSec = 0L

    // Detect Exportify / Spotify CSV header
    val firstLineLower = lines.first().lowercase(Locale.US)
    val isCsv = firstLineLower.contains("track name") && firstLineLower.contains("artist")

    if (isCsv) {
      val headerCols = parseCsvRow(lines.first()).map { it.lowercase(Locale.US).trim() }
      val titleIdx = headerCols.indexOfFirst { it == "track name" || it == "title" || it == "song" }.coerceAtLeast(0)
      val artistIdx = headerCols.indexOfFirst { it.contains("artist") }.let { if (it >= 0) it else 1 }
      val albumIdx = headerCols.indexOfFirst { it.contains("album") }
      val durIdx = headerCols.indexOfFirst { it.contains("duration") }

      for (i in 1 until lines.size.coerceAtMost(151)) {
        val cols = parseCsvRow(lines[i])
        val tTitle = cols.getOrNull(titleIdx)?.trim().orEmpty()
        if (tTitle.isBlank()) continue
        val tArtist = cols.getOrNull(artistIdx)?.trim().orEmpty().replace(";", ", ")
        val tAlbum = if (albumIdx >= 0) cols.getOrNull(albumIdx)?.trim().orEmpty() else ""
        val durMs = if (durIdx >= 0) cols.getOrNull(durIdx)?.trim()?.toLongOrNull() ?: 0L else 0L
        parsedTracks.add(
          ImportedTrackMeta(
            idHint = "csv_${i}_${tTitle.hashCode()}",
            title = tTitle,
            artist = tArtist.ifBlank { "Unknown Artist" },
            album = tAlbum,
            durationSeconds = if (durMs > 1000L) durMs / 1000L else durMs
          )
        )
      }
    } else {
      for ((idx, line) in lines.withIndex()) {
        if (parsedTracks.size >= 120) break
        if (line.startsWith("#EXTM3U", ignoreCase = true)) continue
        if (line.startsWith("#EXTINF:", ignoreCase = true)) {
          val afterColon = line.substringAfter(":", "")
          pendingExtInfDurationSec = afterColon.substringBefore(",").trim().toLongOrNull()?.coerceAtLeast(0L) ?: 0L
          pendingExtInfTitle = afterColon.substringAfter(",", "").trim()
          continue
        }
        if (line.startsWith("#")) continue

        // If line is a direct audio URL in an M3U file
        if (isDirectAudioUrl(line.lowercase(Locale.US))) {
          val label = pendingExtInfTitle?.takeIf { it.isNotBlank() }
            ?: line.substringAfterLast('/').substringBefore('?').substringBeforeLast('.')
          val (t, a) = splitArtistAndTitleLine(label)
          parsedTracks.add(
            ImportedTrackMeta(
              idHint = "m3u_${idx}_${t.hashCode()}",
              title = t,
              artist = a.ifBlank { "M3U Stream" },
              durationSeconds = pendingExtInfDurationSec,
              directStreamUrl = line
            )
          )
          pendingExtInfTitle = null
          pendingExtInfDurationSec = 0L
          continue
        }

        // Standard tracklist line: e.g. "1. The Weeknd - Blinding Lights" or "Blinding Lights by The Weeknd"
        val cleanedLine = line
          .replace(Regex("""^\s*\d+[\.\)\-:]\s*"""), "")
          .replace(Regex("""\s*\[\d{1,2}:\d{2}\]\s*$"""), "")
          .trim()
        if (cleanedLine.length < 2) continue

        val (title, artist) = splitArtistAndTitleLine(cleanedLine)
        if (title.isNotBlank()) {
          parsedTracks.add(
            ImportedTrackMeta(
              idHint = "list_${idx}_${title.hashCode()}",
              title = title,
              artist = artist.ifBlank { "Imported Track" }
            )
          )
        }
      }
    }

    if (parsedTracks.isEmpty()) {
      return@withContext UniversalImportOutcome.Error(
        message = "Could not parse any song titles from the pasted text.",
        platform = MusicImportPlatform.TRACKLIST_TEXT
      )
    }

    val listTitle = customTitle?.takeIf { it.isNotBlank() }
      ?: if (isCsv) "Spotify CSV Import (${parsedTracks.size} Songs)"
      else "Imported Tracklist (${parsedTracks.size} Songs)"

    val playlistResult = buildPlayablePlaylistResult(
      playlistId = "tracklist_${System.currentTimeMillis()}",
      originalUrl = "aurix://tracklist/import",
      title = listTitle,
      author = "AURIX Smart Importer • ${parsedTracks.size} tracks",
      thumbnailUrl = "",
      rawTracks = parsedTracks,
      sourceTag = "Spotify"
    )
    UniversalImportOutcome.PlaylistOrAlbum(playlistResult, MusicImportPlatform.TRACKLIST_TEXT)
  }

  private fun splitArtistAndTitleLine(line: String): Pair<String, String> {
    val dashSeparators = listOf(" — ", " – ", " - ", "\t")
    for (sep in dashSeparators) {
      if (line.contains(sep)) {
        val left = line.substringBefore(sep).trim()
        val right = line.substringAfter(sep).trim()
        if (left.isNotBlank() && right.isNotBlank()) {
          return right to left
        }
      }
    }
    if (line.contains(" by ", ignoreCase = true)) {
      val idx = line.indexOf(" by ", ignoreCase = true)
      val title = line.substring(0, idx).trim().trim('"')
      val artist = line.substring(idx + 4).trim()
      if (title.isNotBlank() && artist.isNotBlank()) {
        return title to artist
      }
    }
    return line.trim('"') to ""
  }

  private fun parseCsvRow(line: String): List<String> {
    val result = mutableListOf<String>()
    val sb = StringBuilder()
    var inQuotes = false
    var i = 0
    while (i < line.length) {
      val c = line[i]
      when {
        c == '"' -> {
          if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
            sb.append('"')
            i++
          } else {
            inQuotes = !inQuotes
          }
        }
        c == ',' && !inQuotes -> {
          result.add(sb.toString())
          sb.setLength(0)
        }
        else -> sb.append(c)
      }
      i++
    }
    result.add(sb.toString())
    return result
  }

  private suspend fun importSingleQueryAsTrack(query: String): UniversalImportOutcome {
    val (title, artist) = splitArtistAndTitleLine(query)
    return resolveImportedSingleTrack(
      meta = ImportedTrackMeta(
        idHint = "query_${query.hashCode()}",
        title = title.ifBlank { query },
        artist = artist
      ),
      originalUrl = query,
      platform = MusicImportPlatform.SPOTIFY
    )
  }

  // ============================================================================
  // SHARED RESOLVERS (Single Track -> YoutubeAnalysisResult, Tracklist -> YoutubePlaylistResult)
  // ============================================================================

  private suspend fun resolveImportedSingleTrack(
    meta: ImportedTrackMeta,
    originalUrl: String,
    platform: MusicImportPlatform
  ): UniversalImportOutcome {
    val bestMatch = resolveBestYoutubeVideoForTrack(
      title = meta.title,
      artist = meta.artist,
      targetDurationSec = meta.durationSeconds
    ) ?: return UniversalImportOutcome.Error(
      message = "Found \"${meta.title}\" by ${meta.artist} on ${platform.displayName}, but could not find a matching playable audio stream.",
      platform = platform
    )

    val extracted = YoutubeExtractor.extractFullAudio(bestMatch.videoId)
    val formats = extracted?.audioFormats.orEmpty()
    if (formats.isEmpty()) {
      return UniversalImportOutcome.Error(
        message = "Matched \"${meta.title}\" (${platform.displayName}), but audio stream extraction failed. Please try again.",
        platform = platform
      )
    }

    val durSec = meta.durationSeconds.takeIf { it > 0L }
      ?: extracted?.durationSeconds?.takeIf { it > 0L }
      ?: bestMatch.durationSeconds

    val thumbUrl = meta.artworkUrl.ifBlank {
      extracted?.thumbnailUrl?.takeIf { it.isNotBlank() } ?: bestMatch.thumbnailUrl
    }

    val analysis = YoutubeAnalysisResult(
      videoId = bestMatch.videoId,
      originalUrl = originalUrl,
      videoTitle = "${meta.title} • ${meta.artist} (${platform.badgeLabel})",
      channelName = "${platform.displayName} • ${meta.artist}",
      thumbnailUrl = thumbUrl,
      matchedTrackTitle = meta.title,
      matchedArtist = meta.artist,
      durationSeconds = durSec,
      formats = formats
    )
    return UniversalImportOutcome.SingleTrack(analysis, platform)
  }

  private suspend fun buildPlayablePlaylistResult(
    playlistId: String,
    originalUrl: String,
    title: String,
    author: String,
    thumbnailUrl: String,
    rawTracks: List<ImportedTrackMeta>,
    sourceTag: String
  ): YoutubePlaylistResult = coroutineScope {
    // Pre-resolve the first 6 tracks in parallel so immediate Play All / Shuffle starts instantaneously
    val preResolveCount = minOf(6, rawTracks.size)
    val semaphore = Semaphore(4)

    val resolvedHead = (0 until preResolveCount).map { idx ->
      async(Dispatchers.IO) {
        val meta = rawTracks[idx]
        if (!meta.directStreamUrl.isNullOrBlank()) {
          return@async meta to null
        }
        semaphore.withPermit {
          val match = runCatching {
            resolveBestYoutubeVideoForTrack(meta.title, meta.artist, meta.durationSeconds)
          }.getOrNull()
          meta to match
        }
      }
    }.awaitAll()

    val songs = rawTracks.mapIndexed { idx, meta ->
      val preMatched = if (idx < resolvedHead.size) resolvedHead[idx].second else null
      val directStream = meta.directStreamUrl
      val songId: String
      val streamUrl: String
      val artUrl: String
      val durSec: Long

      when {
        !directStream.isNullOrBlank() -> {
          songId = meta.idHint
          streamUrl = directStream
          artUrl = meta.artworkUrl.ifBlank { thumbnailUrl }
          durSec = meta.durationSeconds
        }
        preMatched != null -> {
          songId = "yt_${preMatched.videoId}"
          streamUrl = "https://www.youtube.com/watch?v=${preMatched.videoId}"
          artUrl = meta.artworkUrl.ifBlank { preMatched.thumbnailUrl.ifBlank { thumbnailUrl } }
          durSec = meta.durationSeconds.takeIf { it > 0L } ?: preMatched.durationSeconds
        }
        else -> {
          songId = "yt_sp_${playlistId}_$idx"
          streamUrl = buildDeferredSearchStreamUrl(meta.title, meta.artist)
          artUrl = meta.artworkUrl.ifBlank { thumbnailUrl }
          durSec = meta.durationSeconds
        }
      }

      TrackMetadataClassifier.enrich(
        Song(
          id = songId,
          title = meta.title,
          artist = meta.artist,
          artworkUrl = artUrl,
          durationSeconds = durSec,
          streamUrl = streamUrl,
          source = sourceTag,
          fullDurationSeconds = durSec,
          album = meta.album.ifBlank { title },
          trackNumber = idx + 1
        )
      )
    }

    val resolvedCover = thumbnailUrl.ifBlank {
      songs.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty()
    }

    YoutubePlaylistResult(
      playlistId = playlistId,
      originalUrl = originalUrl,
      title = title,
      author = author,
      thumbnailUrl = resolvedCover,
      totalCount = songs.size,
      tracks = songs
    )
  }

  private suspend fun searchAlbumOrPlaylistFallbackTracks(
    title: String,
    author: String,
    fallbackCover: String
  ): List<ImportedTrackMeta> {
    val cleanQuery = if (author.isNotBlank() && !author.equals("Spotify", ignoreCase = true)) {
      "$title $author"
    } else {
      title
    }
    val ytResults = runCatching {
      YoutubeExtractor.searchSongs(query = cleanQuery, limit = 20)
    }.getOrNull().orEmpty()

    return ytResults.mapIndexed { idx, item ->
      val (parsedTitle, parsedArtist) = YoutubeTitleCleaner.parseTitleAndArtist(
        rawTitle = item.rawTitle,
        rawAuthor = item.author,
        cleanEnabled = true
      )
      ImportedTrackMeta(
        idHint = "yt_${item.videoId}",
        title = parsedTitle.ifBlank { item.rawTitle },
        artist = parsedArtist.ifBlank { item.author.ifBlank { author } },
        album = title,
        artworkUrl = item.thumbnailUrl.ifBlank { fallbackCover },
        durationSeconds = item.durationSeconds
      )
    }
  }

  private fun extractHtmlMetaTag(html: String, property: String): String {
    if (html.isBlank()) return ""
    val pattern1 = Regex(
      """<meta[^>]+(?:property|name)=["']${Regex.escape(property)}["'][^>]+content=["']([^"']+)["']""",
      RegexOption.IGNORE_CASE
    )
    val match1 = pattern1.find(html)?.groupValues?.getOrNull(1)
    if (!match1.isNullOrBlank()) return decodeHtmlEntities(match1)

    val pattern2 = Regex(
      """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["']${Regex.escape(property)}["']""",
      RegexOption.IGNORE_CASE
    )
    val match2 = pattern2.find(html)?.groupValues?.getOrNull(1)
    if (!match2.isNullOrBlank()) return decodeHtmlEntities(match2)
    return ""
  }

  private fun decodeHtmlEntities(input: String): String {
    return input
      .replace("&amp;", "&")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&#x27;", "'")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
  }
}
