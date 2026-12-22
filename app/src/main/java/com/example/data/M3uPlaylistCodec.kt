package com.example.data

import com.example.lyrics.LyricsMatcher
import com.example.model.Song
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale
import kotlin.math.abs

data class M3uTrackEntry(
  val title: String,
  val artist: String,
  val durationSeconds: Long,
  val location: String,
  val artworkUrl: String = ""
)

data class ParsedM3uPlaylist(
  val playlistTitle: String,
  val entries: List<M3uTrackEntry>
)

data class M3uImportResolution(
  val playlistTitle: String,
  val resolvedSongs: List<Song>,
  val matchedCount: Int,
  val externalStreamCount: Int,
  val unmatchedCount: Int
)

/**
 * Offline `.m3u` / `.m3u8` Extended M3U parser, serializer, and smart local library matcher.
 */
object M3uPlaylistCodec {

  private val LEADING_INDEX_REGEX = Regex("""^\d{1,3}\s*[-._)]\s+""")
  private val EXTINF_REGEX = Regex("""^#EXTINF:\s*(-?\d+(?:\.\d+)?)(?:\s+[^,]*)?\s*,(.*)$""", RegexOption.IGNORE_CASE)
  private val AUDIO_EXT_REGEX = Regex("""\.(?:mp3|flac|wav|m4a|aac|ogg|opus|wma|aiff|alac)$""", RegexOption.IGNORE_CASE)
  private val SAFE_FILENAME_REGEX = Regex("""[^\p{L}\p{N}\s._-]""")

  fun parseM3u(rawContent: String, fallbackPlaylistName: String = "Imported Playlist"): ParsedM3uPlaylist {
    val normalized = rawContent
      .removePrefix("\uFEFF")
      .replace("\r\n", "\n")
      .replace('\r', '\n')

    var detectedTitle = sanitizePlaylistTitle(fallbackPlaylistName)
    var pendingDurationSec = 0L
    var pendingDisplay = ""
    var pendingArt = ""
    val entries = mutableListOf<M3uTrackEntry>()

    for (rawLine in normalized.lineSequence()) {
      val line = rawLine.trim()
      if (line.isBlank()) continue

      if (line.startsWith("#")) {
        when {
          line.startsWith("#PLAYLIST:", ignoreCase = true) -> {
            val rawName = line.substringAfter(':', "").trim()
            if (rawName.isNotBlank()) {
              detectedTitle = sanitizePlaylistTitle(rawName)
            }
          }
          line.startsWith("#EXTALBUMARTURL:", ignoreCase = true) -> {
            val art = line.substringAfter(':', "").trim()
            if (art.isNotBlank()) pendingArt = art
          }
          line.startsWith("#EXTINF:", ignoreCase = true) -> {
            val m = EXTINF_REGEX.matchEntire(line)
            if (m != null) {
              val sec = m.groupValues[1].toDoubleOrNull()?.toLong()?.coerceAtLeast(0L) ?: 0L
              pendingDurationSec = sec
              pendingDisplay = m.groupValues[2].trim()
            } else {
              pendingDurationSec = 0L
              pendingDisplay = line.substringAfter(',', "").trim()
            }
          }
          // Skip #EXTM3U, #EXTVLCOPT, #EXT-X-*, comments
        }
        continue
      }

      val entry = buildEntry(
        location = line,
        extInfDisplay = pendingDisplay,
        extInfDuration = pendingDurationSec,
        extArt = pendingArt
      )
      if (entry != null) {
        entries.add(entry)
      }
      pendingDurationSec = 0L
      pendingDisplay = ""
      pendingArt = ""
    }

    // Handle files that only contain #EXTINF without trailing URI lines? Rarely valid, skip safely.
    return ParsedM3uPlaylist(
      playlistTitle = detectedTitle.ifBlank { "Imported Playlist" },
      entries = entries
    )
  }

  private fun buildEntry(
    location: String,
    extInfDisplay: String,
    extInfDuration: Long,
    extArt: String
  ): M3uTrackEntry? {
    val cleanLocation = location.trim().trim('"')
    if (cleanLocation.isBlank()) return null

    val fallbackFromLocation = extractTitleArtistFromLocation(cleanLocation)
    val parsedFromExtInf = if (extInfDisplay.isNotBlank()) splitArtistAndTitle(extInfDisplay) else null

    val title = parsedFromExtInf?.second?.takeIf { it.isNotBlank() }
      ?: fallbackFromLocation.second.ifBlank { extInfDisplay.trim() }
      ?: return null

    val artist = parsedFromExtInf?.first?.takeIf { it.isNotBlank() }
      ?: fallbackFromLocation.first

    return M3uTrackEntry(
      title = title.trim(),
      artist = artist.trim(),
      durationSeconds = extInfDuration.coerceAtLeast(0L),
      location = cleanLocation,
      artworkUrl = extArt.trim()
    )
  }

  fun matchTracksToLibrary(
    parsed: ParsedM3uPlaylist,
    libraryPool: List<Song>
  ): M3uImportResolution {
    if (parsed.entries.isEmpty()) {
      return M3uImportResolution(
        playlistTitle = parsed.playlistTitle,
        resolvedSongs = emptyList(),
        matchedCount = 0,
        externalStreamCount = 0,
        unmatchedCount = 0
      )
    }

    val dedupPool = libraryPool.distinctBy { it.id }
    val byStreamUrl = HashMap<String, Song>(dedupPool.size)
    val byFileName = HashMap<String, MutableList<Song>>(dedupPool.size)
    val byNormPair = HashMap<String, Song>(dedupPool.size)

    for (song in dedupPool) {
      if (song.streamUrl.isNotBlank()) {
        byStreamUrl[song.streamUrl.trim()] = song
        val fileName = extractDecodedFileName(song.streamUrl)
        if (fileName.isNotBlank()) {
          byFileName.getOrPut(fileName.lowercase(Locale.ROOT)) { mutableListOf() }.add(song)
        }
      }
      val key = LyricsMatcher.songIdentityKey(song)
      if (key.isNotBlank() && key != "|") {
        byNormPair.putIfAbsent(key, song)
      }
    }

    val resolved = mutableListOf<Song>()
    val seenIds = HashSet<String>()
    var matchedCount = 0
    var externalCount = 0
    var unmatchedCount = 0

    for ((idx, entry) in parsed.entries.withIndex()) {
      val matchedSong = findBestLibraryMatch(
        entry = entry,
        pool = dedupPool,
        byStreamUrl = byStreamUrl,
        byFileName = byFileName,
        byNormPair = byNormPair
      )

      if (matchedSong != null) {
        if (seenIds.add(matchedSong.id)) {
          resolved.add(matchedSong)
        }
        matchedCount++
      } else if (isRemoteStreamUrl(entry.location)) {
        val streamId = "m3u_${abs(entry.location.hashCode())}_$idx"
        if (seenIds.add(streamId)) {
          resolved.add(
            Song(
              id = streamId,
              title = entry.title.ifBlank { "Stream ${idx + 1}" },
              artist = entry.artist.ifBlank { "M3U Stream" },
              artworkUrl = entry.artworkUrl,
              durationSeconds = entry.durationSeconds,
              fullDurationSeconds = entry.durationSeconds,
              streamUrl = entry.location,
              source = "M3U",
              album = parsed.playlistTitle,
              trackNumber = idx + 1
            )
          )
        }
        externalCount++
      } else {
        unmatchedCount++
      }
    }

    return M3uImportResolution(
      playlistTitle = parsed.playlistTitle,
      resolvedSongs = resolved,
      matchedCount = matchedCount,
      externalStreamCount = externalCount,
      unmatchedCount = unmatchedCount
    )
  }

  private fun findBestLibraryMatch(
    entry: M3uTrackEntry,
    pool: List<Song>,
    byStreamUrl: Map<String, Song>,
    byFileName: Map<String, List<Song>>,
    byNormPair: Map<String, Song>
  ): Song? {
    // 1. Exact URI / path match
    byStreamUrl[entry.location]?.let { return it }

    // 2. Exact filename match (case-insensitive, stripped of directories & URL-encoding)
    val entryFile = extractDecodedFileName(entry.location).lowercase(Locale.ROOT)
    if (entryFile.isNotBlank()) {
      val candidates = byFileName[entryFile].orEmpty()
      if (candidates.size == 1) return candidates.first()
      if (candidates.size > 1) {
        val bestFile = candidates.maxByOrNull { s ->
          LyricsMatcher.similarity(entry.title, s.title) + LyricsMatcher.similarity(entry.artist, s.artist)
        }
        if (bestFile != null) return bestFile
      }
    }

    // 3. Exact normalized artist + title identity key
    val entryKey = LyricsMatcher.songIdentityKey(entry.title, entry.artist)
    byNormPair[entryKey]?.let { return it }

    // 4. Fuzzy match across library
    val normEntryTitle = LyricsMatcher.normalizeText(entry.title)
    val hasUsefulArtist = entry.artist.isNotBlank() && !LyricsMatcher.isGenericArtistName(entry.artist)
    if (normEntryTitle.isBlank()) return null

    var bestSong: Song? = null
    var bestScore = 0.0
    for (song in pool) {
      val titleSim = LyricsMatcher.similarity(entry.title, song.title)
      if (titleSim < 0.72) continue

      val artistSim = if (hasUsefulArtist && song.artist.isNotBlank()) {
        LyricsMatcher.similarity(entry.artist, song.artist)
      } else {
        0.55
      }
      if (hasUsefulArtist && artistSim < 0.45 && titleSim < 0.99) continue

      val durationBonus = if (entry.durationSeconds > 0L && song.durationSeconds > 0L) {
        val diff = abs(entry.durationSeconds - song.durationSeconds)
        if (diff <= 4L) 0.15 else 0.0
      } else {
        0.0
      }

      val total = (titleSim * 0.65) + (artistSim * 0.35) + durationBonus
      if (total > bestScore && total >= 0.78) {
        bestScore = total
        bestSong = song
      }
    }
    return bestSong
  }

  fun serializeToM3u8(playlistTitle: String, songs: List<Song>): String {
    val cleanTitle = playlistTitle.replace('\n', ' ').replace('\r', ' ').trim().ifBlank { "AURIX Playlist" }
    return buildString {
      append("#EXTM3U\n")
      append("#PLAYLIST:").append(cleanTitle).append('\n')
      for (song in songs) {
        val dur = (song.fullDurationSeconds.takeIf { it > 0L } ?: song.durationSeconds).coerceAtLeast(0L)
        val cleanArtist = song.artist.replace('\n', ' ').replace('\r', ' ').trim()
        val cleanTrack = song.title.replace('\n', ' ').replace('\r', ' ').trim().ifBlank { "Untitled" }
        val extTitle = if (cleanArtist.isNotBlank() && !LyricsMatcher.isGenericArtistName(cleanArtist)) {
          "$cleanArtist - $cleanTrack"
        } else {
          cleanTrack
        }
        append("#EXTINF:").append(dur).append(',').append(extTitle).append('\n')
        if (song.artworkUrl.startsWith("http", ignoreCase = true)) {
          append("#EXTALBUMARTURL:").append(song.artworkUrl.trim()).append('\n')
        }
        val location = song.streamUrl.trim().ifBlank {
          val safeName = SAFE_FILENAME_REGEX.replace(extTitle, "").trim().ifBlank { song.id }
          "$safeName.mp3"
        }
        append(location).append('\n')
      }
    }
  }

  fun suggestedM3uFileName(playlistTitle: String): String {
    val base = SAFE_FILENAME_REGEX.replace(playlistTitle.trim(), "")
      .replace(Regex("""\s+"""), "_")
      .trim('_', '.')
      .ifBlank { "aurix_playlist" }
    return "$base.m3u8"
  }

  internal fun splitArtistAndTitle(raw: String): Pair<String, String> {
    val trimmed = LEADING_INDEX_REGEX.replace(raw.trim(), "").trim()
    val seps = listOf(" - ", " – ", " — ")
    for (sep in seps) {
      val idx = trimmed.indexOf(sep)
      if (idx > 0 && idx + sep.length < trimmed.length) {
        val artist = trimmed.substring(0, idx).trim()
        val title = trimmed.substring(idx + sep.length).trim()
        if (artist.isNotBlank() && title.isNotBlank()) {
          return artist to title
        }
      }
    }
    return "" to trimmed
  }

  private fun extractTitleArtistFromLocation(location: String): Pair<String, String> {
    val fileName = extractDecodedFileName(location)
    val withoutExt = AUDIO_EXT_REGEX.replace(fileName, "").trim()
    val clean = withoutExt.replace('_', ' ').trim()
    return splitArtistAndTitle(clean)
  }

  private fun extractDecodedFileName(location: String): String {
    val withoutQuery = location.substringBefore('?').substringBefore('#')
    val slashName = withoutQuery.replace('\\', '/').substringAfterLast('/')
    val decoded = runCatching {
      URLDecoder.decode(slashName, StandardCharsets.UTF_8.name())
    }.getOrDefault(slashName)
    return decoded.substringAfterLast('/').trim()
  }

  private fun sanitizePlaylistTitle(raw: String): String {
    val withoutExt = raw.trim()
      .substringAfterLast('/')
      .substringAfterLast('\\')
      .replace(Regex("""\.(?:m3u8?|txt)$""", RegexOption.IGNORE_CASE), "")
      .trim()
    return withoutExt.ifBlank { "Imported Playlist" }
  }

  private fun isRemoteStreamUrl(location: String): Boolean {
    val lower = location.trim().lowercase(Locale.ROOT)
    return lower.startsWith("http://") || lower.startsWith("https://")
  }
}
