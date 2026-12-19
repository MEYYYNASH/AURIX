package com.example.lyrics

import android.content.Context
import android.net.Uri
import com.example.data.LrcLibApiService
import com.example.data.LrcLibResponse
import com.example.data.NetworkClient
import com.example.data.YoutubeTitleCleaner
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.File
import java.io.IOException
import java.nio.charset.Charset
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

sealed interface LyricsMatchOutcome {
  data class Verified(val lyricsResult: LyricsResult, val isLocal: Boolean = false) : LyricsMatchOutcome
  data object NoLyrics : LyricsMatchOutcome
  data object NetworkError : LyricsMatchOutcome
}

data class ScoredLyricsMatch(
  val candidate: LrcLibResponse,
  val titleSimilarity: Double,
  val artistSimilarity: Double,
  val durationScore: Double,
  val totalScore: Double,
  val hasSynced: Boolean
)

object LyricsMatcher {
  private val BRACKET_CONTENT_REGEX = Regex("""\([^)]*\)|\[[^\]]*]|\{[^}]*\}|【[^】]*】|「[^」]*」|『[^』]*』""")
  private val FEAT_WORD_REGEX = Regex("""\b(?:feat|ft)\.?\b""", RegexOption.IGNORE_CASE)
  private val FEAT_TAIL_REGEX = Regex("""\s+(?:feat|ft|featuring)\.?\s+.*$""", RegexOption.IGNORE_CASE)
  private val NOISE_WORDS_REGEX = Regex(
    """\b(?:official|video|audio|lyrics|lyric|mv|m/v|hd|4k|hq|visualizer|remastered|remaster)\b""",
    RegexOption.IGNORE_CASE
  )
  private val EXTRA_STREAM_NOISE_REGEX = Regex(
    """\b(?:sped\s*up|slowed(?:\s*(?:\+|&|and)?\s*reverb)?|reverb|nightcore|8d|bass\s*boosted|tiktok(?:\s*version)?|explicit|clean(?:\s*version)?|full\s*version|lyric\s*video|music\s*video|color\s*coded|sub\s*(?:indo|eng|khmer))\b""",
    RegexOption.IGNORE_CASE
  )
  private val HASHTAG_REGEX = Regex("""#[^\s#]+""")
  private val TRAILING_PIPE_REGEX = Regex("""\s*\|\s*[^|]+$""")
  private val LEADING_TRACK_NUM_REGEX = Regex("""^\d{1,3}\s*[-._)]\s+""")
  private val ARTIST_SPLIT_REGEX = Regex("""\s*(?:,|&|/|×|\+|\bx\b|\bfeat\.?\b|\bft\.?\b|\bwith\b)\s*""", RegexOption.IGNORE_CASE)
  // Keeps Unicode letters (\p{L}), combining marks (\p{M}) needed for Khmer vowels/coeng, digits (\p{N}), and spaces
  private val PUNCTUATION_REGEX = Regex("""[^\p{L}\p{M}\p{N}\s]""")
  private val MULTI_SPACE_REGEX = Regex("""\s+""")

  private val GENERIC_ARTISTS = setOf(
    "",
    "unknown",
    "unknown artist",
    "<unknown>",
    "various artists",
    "various",
    "artist",
    "youtube",
    "youtube audio",
    "youtube music",
    "tiktok",
    "tiktok audio",
    "tiktok sound",
    "direct audio",
    "imported track",
    "m3u stream",
    "local audio",
    "local audio track",
    "soundcloud",
    "original sound",
    "aurix"
  )

  private val CHANNEL_UPLOADER_HINT_REGEX = Regex(
    """\b(?:vevo|topic|official|lyrics?|music|channel|records|entertainment|studio|tv|beats|nightcore|chill|remix|mixes)\b|^@""",
    RegexOption.IGNORE_CASE
  )

  fun normalizeText(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    var cleaned = raw.lowercase(Locale.ROOT)
    // Remove (...) and [...] sections iteratively in case of nested brackets
    var prev: String
    do {
      prev = cleaned
      cleaned = BRACKET_CONTENT_REGEX.replace(cleaned, " ")
    } while (cleaned != prev)

    cleaned = HASHTAG_REGEX.replace(cleaned, " ")
    cleaned = FEAT_WORD_REGEX.replace(cleaned, " ")
    cleaned = NOISE_WORDS_REGEX.replace(cleaned, " ")
    cleaned = PUNCTUATION_REGEX.replace(cleaned, " ")
    cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
    return cleaned
  }

  fun cleanForApiQuery(raw: String?): String {
    val nonNullRaw = raw?.takeIf { it.isNotBlank() } ?: return ""
    var cleaned = nonNullRaw
    var prev: String
    do {
      prev = cleaned
      cleaned = BRACKET_CONTENT_REGEX.replace(cleaned, " ")
    } while (cleaned != prev)
    cleaned = HASHTAG_REGEX.replace(cleaned, " ")
    cleaned = TRAILING_PIPE_REGEX.replace(cleaned, "")
    cleaned = FEAT_TAIL_REGEX.replace(cleaned, " ")
    cleaned = NOISE_WORDS_REGEX.replace(cleaned, " ")
    cleaned = MULTI_SPACE_REGEX.replace(cleaned, " ").trim()
    cleaned = cleaned.trim('-', '–', '—', '|', ' ')
    return cleaned.ifBlank { nonNullRaw.trim() }
  }

  internal fun cleanRelaxedTitleForSearch(raw: String?): String {
    val base = cleanForApiQuery(raw)
    if (base.isBlank()) return ""
    var relaxed = LEADING_TRACK_NUM_REGEX.replace(base, "")
    relaxed = EXTRA_STREAM_NOISE_REGEX.replace(relaxed, " ")
    relaxed = MULTI_SPACE_REGEX.replace(relaxed, " ").trim('-', '–', '—', '|', ' ')
    return relaxed.ifBlank { base }
  }

  internal fun cleanArtistNameForSearch(rawArtist: String?): String {
    val raw = rawArtist?.trim().orEmpty()
    if (raw.isBlank()) return ""
    val channelCleaned = YoutubeTitleCleaner.cleanChannelAuthor(raw)
      .removePrefix("@")
      .replace(Regex("""^(?:TikTok|YouTube)\s*[•·|-]\s*""", RegexOption.IGNORE_CASE), "")
      .trim()
    val apiCleaned = cleanForApiQuery(channelCleaned)
    return apiCleaned.ifBlank { channelCleaned }
  }

  fun isGenericArtistName(rawArtist: String?): Boolean {
    val trimmed = rawArtist?.trim().orEmpty()
    if (trimmed.isBlank()) return true
    val lower = trimmed.lowercase(Locale.ROOT)
    if (lower in GENERIC_ARTISTS) return true
    if (lower.startsWith("original sound") || lower.startsWith("som original") || lower.startsWith("suara asli")) {
      return true
    }
    val norm = normalizeText(trimmed)
    return norm.isBlank() || norm in GENERIC_ARTISTS
  }

  private fun isSocialOrUploaderSource(song: Song): Boolean {
    val src = song.source.lowercase(Locale.ROOT)
    return song.id.startsWith("yt_") ||
      song.id.startsWith("tt_") ||
      src.contains("youtube") ||
      src.contains("tiktok") ||
      src.contains("soundcloud") ||
      src.contains("m3u") ||
      src.contains("direct")
  }

  private fun isLikelyChannelOrMissingArtist(song: Song): Boolean {
    if (isGenericArtistName(song.artist)) return true
    val trimmed = song.artist.trim()
    if (CHANNEL_UPLOADER_HINT_REGEX.containsMatchIn(trimmed)) return true
    // If title explicitly encodes "Artist - Song", the title contains stronger artist attribution
    if (extractDashSplitPairs(song.title).isNotEmpty()) return true
    return false
  }

  internal fun extractDashSplitPairs(rawTitle: String): List<Pair<String, String>> {
    val cleanedNoise = YoutubeTitleCleaner.stripNoiseTags(
      HASHTAG_REGEX.replace(rawTitle, " ").trim(),
      enabled = true
    )
    if (cleanedNoise.isBlank()) return emptyList()
    val withoutTrackNum = LEADING_TRACK_NUM_REGEX.replace(cleanedNoise, "").trim()
    val out = mutableListOf<Pair<String, String>>()
    val seps = listOf(" - ", " – ", " — ", " : ")
    for (sep in seps) {
      val idx = withoutTrackNum.indexOf(sep)
      if (idx > 0 && idx + sep.length < withoutTrackNum.length) {
        val left = cleanArtistNameForSearch(withoutTrackNum.substring(0, idx))
        val right = cleanRelaxedTitleForSearch(withoutTrackNum.substring(idx + sep.length))
        if (left.isNotBlank() && right.isNotBlank()) {
          // Standard YouTube pattern: "Artist - Title"
          out.add(right to left)
          // Also keep "Title - Artist" as secondary interpretation
          val leftAsTrack = cleanRelaxedTitleForSearch(withoutTrackNum.substring(0, idx))
          val rightAsArtist = cleanArtistNameForSearch(withoutTrackNum.substring(idx + sep.length))
          if (leftAsTrack.isNotBlank() && rightAsArtist.isNotBlank()) {
            out.add(leftAsTrack to rightAsArtist)
          }
          break
        }
      }
    }
    return out
  }

  fun songIdentityKey(song: Song): String = songIdentityKey(song.title, song.artist, song.id)

  fun songIdentityKey(title: String, artist: String, fallbackId: String = ""): String {
    val normArtist = normalizeText(artist)
    val normTitle = normalizeText(title)
    val key = "$normArtist|$normTitle"
    return if (normArtist.isBlank() && normTitle.isBlank()) fallbackId else key
  }

  fun similarity(rawA: String?, rawB: String?): Double {
    val a = normalizeText(rawA)
    val b = normalizeText(rawB)
    if (a.isBlank() || b.isBlank()) return 0.0
    if (a == b) return 1.0
    if (a.contains(b) || b.contains(a)) return 0.85

    val wordsA = a.split(' ').filter { it.isNotEmpty() }.toSet()
    val wordsB = b.split(' ').filter { it.isNotEmpty() }.toSet()
    if (wordsA.isEmpty() || wordsB.isEmpty()) return 0.0

    val intersection = wordsA.intersect(wordsB).size.toDouble()
    val union = wordsA.union(wordsB).size.toDouble()
    return if (union > 0.0) intersection / union else 0.0
  }

  private fun titleSimilarityRelaxed(rawA: String?, rawB: String?): Double {
    val base = similarity(rawA, rawB)
    if (base >= 0.85) return base
    val relaxedA = cleanRelaxedTitleForSearch(rawA)
    val relaxedB = cleanRelaxedTitleForSearch(rawB)
    val relaxed = similarity(relaxedA, relaxedB)
    return maxOf(base, relaxed)
  }

  internal fun primaryArtist(rawArtist: String): String {
    return ARTIST_SPLIT_REGEX.split(rawArtist).firstOrNull()?.trim().orEmpty().ifBlank { rawArtist.trim() }
  }

  fun resolveKnownFullDurationSeconds(song: Song): Double? {
    val isLocalOrFull = song.source == "Local" ||
      song.source == "Imported" ||
      song.source == "Downloaded" ||
      song.streamUrl.startsWith("file://") ||
      song.streamUrl.startsWith("content://")
    return if (isLocalOrFull) {
      song.fullDurationSeconds.takeIf { it > 0L }?.toDouble()
        ?: song.durationSeconds.takeIf { it > 0L }?.toDouble()
    } else {
      song.fullDurationSeconds.takeIf { it > 35L }?.toDouble()
        ?: song.durationSeconds.takeIf { it > 35L }?.toDouble()
    }
  }

  fun evaluateCandidate(
    song: Song,
    candidate: LrcLibResponse,
    overrideDurationSec: Double? = null
  ): ScoredLyricsMatch? {
    if (candidate.instrumental) return null
    val hasSynced = !candidate.syncedLyrics.isNullOrBlank()
    val hasPlain = !candidate.plainLyrics.isNullOrBlank()
    if (!hasSynced && !hasPlain) return null

    val candTrack = candidate.trackName
    val candArtist = candidate.artistName

    // Build candidate comparison pairs: direct metadata plus any embedded "Artist - Title" pairs
    val dashPairs = extractDashSplitPairs(song.title)
    val directTitleSim = similarity(song.title, candTrack)
    val relaxedDirectTitleSim = titleSimilarityRelaxed(song.title, candTrack)
    val cleanedSongArtist = cleanArtistNameForSearch(song.artist)
    val directArtistSim = maxOf(
      similarity(song.artist, candArtist),
      similarity(cleanedSongArtist, candArtist),
      similarity(primaryArtist(cleanedSongArtist), candArtist)
    )

    var bestTitleSim = directTitleSim
    var bestArtistSim = directArtistSim
    var matchedViaEmbeddedPair = false

    // Evaluate title-embedded "Artist - Title" interpretations (very common on YouTube & local files)
    for ((pTitle, pArtist) in dashPairs) {
      val pTitleSim = maxOf(similarity(pTitle, candTrack), titleSimilarityRelaxed(pTitle, candTrack))
      val pArtistSim = maxOf(
        similarity(pArtist, candArtist),
        similarity(primaryArtist(pArtist), candArtist)
      )
      val bestPossibleArtist = maxOf(pArtistSim, directArtistSim)
      if (pTitleSim >= 0.6 && bestPossibleArtist >= 0.4) {
        if (pTitleSim + bestPossibleArtist > bestTitleSim + bestArtistSim) {
          bestTitleSim = pTitleSim
          bestArtistSim = bestPossibleArtist
          matchedViaEmbeddedPair = true
        }
      } else if (isGenericArtistName(song.artist) && pTitleSim > bestTitleSim) {
        bestTitleSim = pTitleSim
      }
    }

    // Use relaxed title similarity (ignoring sped up / slowed / remix noise) if it improves match
    if (!matchedViaEmbeddedPair && relaxedDirectTitleSim > bestTitleSim) {
      bestTitleSim = relaxedDirectTitleSim
    }

    val songDurSec = overrideDurationSec?.takeIf { it > 0.0 } ?: resolveKnownFullDurationSeconds(song)
    val candDurSec = candidate.duration?.takeIf { it > 0.0 }
    val maxAllowedDiff = if (isSocialOrUploaderSource(song)) 20.0 else 12.0

    val diffSec = if (songDurSec != null && candDurSec != null) {
      abs(songDurSec - candDurSec)
    } else null

    if (diffSec != null && diffSec > maxAllowedDiff) return null

    val durationScore = if (diffSec != null) {
      (1.0 - diffSec / maxAllowedDiff).coerceIn(0.0, 1.0)
    } else {
      0.5
    }

    // Check artist threshold:
    // - Strict when song has a genuine non-channel artist (e.g., Taylor Swift vs Bananarama is rejected)
    // - Relaxed ONLY when artist is missing/generic, channel/uploader, or social source (YouTube/TikTok) with strong title + duration
    val genericArtist = isGenericArtistName(song.artist)
    val channelArtist = isLikelyChannelOrMissingArtist(song)
    val socialUploader = isSocialOrUploaderSource(song)

    val effectiveArtistSim = when {
      bestArtistSim >= 0.4 -> bestArtistSim
      genericArtist && bestTitleSim >= 0.85 && (diffSec == null || diffSec <= 12.0) -> 0.65
      channelArtist && bestTitleSim >= 0.90 && (diffSec == null || diffSec <= 10.0) -> 0.60
      socialUploader && bestTitleSim >= 0.92 && (diffSec != null && diffSec <= 8.0) -> 0.58
      socialUploader && bestTitleSim >= 0.98 && diffSec == null -> 0.55
      else -> return null
    }

    if (bestTitleSim < 0.6) return null

    val totalScore = (bestTitleSim * 0.50) + (effectiveArtistSim * 0.30) + (durationScore * 0.20)
    if (totalScore < 0.75) return null

    return ScoredLyricsMatch(
      candidate = candidate,
      titleSimilarity = bestTitleSim,
      artistSimilarity = effectiveArtistSim,
      durationScore = durationScore,
      totalScore = totalScore,
      hasSynced = hasSynced
    )
  }

  fun selectBestCandidate(
    song: Song,
    candidates: List<LrcLibResponse>,
    overrideDurationSec: Double? = null
  ): LrcLibResponse? {
    return candidates
      .mapNotNull { evaluateCandidate(song, it, overrideDurationSec) }
      .sortedWith(
        compareByDescending<ScoredLyricsMatch> { it.totalScore }
          .thenByDescending { it.hasSynced }
      )
      .firstOrNull()
      ?.candidate
  }

  fun toLyricsResult(
    candidate: LrcLibResponse,
    fallbackTitle: String,
    fallbackArtist: String
  ): LyricsResult? {
    val syncedRaw = candidate.syncedLyrics?.takeIf { it.isNotBlank() }
    val plainRaw = candidate.plainLyrics?.takeIf { it.isNotBlank() }

    if (syncedRaw != null) {
      val doc = LrcParser.parse(syncedRaw)
      if (doc.isSynced && doc.lines.isNotEmpty()) {
        return LyricsResult(
          synced = doc.lines.map { LyricLine(it.timestampMs, it.text) },
          plain = plainRaw,
          matchedTitle = candidate.trackName ?: fallbackTitle,
          matchedArtist = candidate.artistName ?: fallbackArtist,
          rawLrc = syncedRaw
        )
      }
    }

    if (plainRaw != null) {
      return LyricsResult(
        synced = null,
        plain = plainRaw,
        matchedTitle = candidate.trackName ?: fallbackTitle,
        matchedArtist = candidate.artistName ?: fallbackArtist,
        rawLrc = plainRaw
      )
    }

    return null
  }

  suspend fun findVerifiedLyrics(song: Song): LyricsResult? {
    return (matchWithOutcome(song) as? LyricsMatchOutcome.Verified)?.lyricsResult
  }

  suspend fun matchWithOutcome(
    song: Song,
    context: Context? = null,
    overrideDurationSec: Double? = null,
    api: LrcLibApiService = NetworkClient.lrcLibApi
  ): LyricsMatchOutcome = withContext(Dispatchers.IO) {
    if (context != null) {
      val localLyrics = readLocalLyricsIfPresent(context, song)
      if (localLyrics != null) {
        return@withContext LyricsMatchOutcome.Verified(localLyrics, isLocal = true)
      }
    }

    val cleanTrack = cleanForApiQuery(song.title)
    val relaxedTrack = cleanRelaxedTitleForSearch(song.title)
    val rawArtist = song.artist.trim()
    val cleanedArtist = cleanArtistNameForSearch(rawArtist)
    val hasUsableArtist = !isGenericArtistName(cleanedArtist)
    val primaryQueryArtist = if (hasUsableArtist) primaryArtist(cleanedArtist) else ""
    val dashPairs = extractDashSplitPairs(song.title)

    if (cleanTrack.isBlank() && dashPairs.isEmpty()) {
      return@withContext LyricsMatchOutcome.NoLyrics
    }

    val allCandidates = mutableListOf<LrcLibResponse>()
    var sawNetworkFailure = false
    val seenTrackArtistQueries = HashSet<String>()
    val seenBroadQueries = HashSet<String>()

    suspend fun queryTrackAndArtist(track: String, artist: String) {
      val t = track.trim()
      val a = artist.trim()
      if (t.isBlank() || a.isBlank()) return
      val dedupKey = "${t.lowercase(Locale.ROOT)}||${a.lowercase(Locale.ROOT)}"
      if (!seenTrackArtistQueries.add(dedupKey)) return
      try {
        val res = api.searchLyricsByTrackAndArtist(trackName = t, artistName = a)
        if (!res.isNullOrEmpty()) {
          allCandidates.addAll(res)
        }
      } catch (http: HttpException) {
        if (http.code() != 404) {
          sawNetworkFailure = true
        }
      } catch (_: IOException) {
        sawNetworkFailure = true
      } catch (_: Exception) {
        sawNetworkFailure = true
      }
    }

    suspend fun queryExactGet(track: String, artist: String, durSec: Long) {
      val t = track.trim()
      val a = artist.trim()
      if (t.isBlank() || a.isBlank() || durSec <= 35L) return
      try {
        val res = api.getLyrics(artist = a, track = t, duration = durSec)
        if (res != null && (!res.syncedLyrics.isNullOrBlank() || !res.plainLyrics.isNullOrBlank())) {
          allCandidates.add(res)
        }
      } catch (http: HttpException) {
        if (http.code() != 404) {
          sawNetworkFailure = true
        }
      } catch (_: IOException) {
        sawNetworkFailure = true
      } catch (_: Exception) {
        sawNetworkFailure = true
      }
    }

    suspend fun queryBroad(q: String) {
      val cleanedQ = q.replace(MULTI_SPACE_REGEX, " ").trim()
      if (cleanedQ.length < 2) return
      if (!seenBroadQueries.add(cleanedQ.lowercase(Locale.ROOT))) return
      try {
        val res = api.searchLyrics(query = cleanedQ)
        if (!res.isNullOrEmpty()) {
          allCandidates.addAll(res)
        }
      } catch (http: HttpException) {
        if (http.code() != 404) {
          sawNetworkFailure = true
        }
      } catch (_: IOException) {
        sawNetworkFailure = true
      } catch (_: Exception) {
        sawNetworkFailure = true
      }
    }

    fun bestAcceptedNow(): LrcLibResponse? {
      if (allCandidates.isEmpty()) return null
      val unique = allCandidates.distinctBy {
        "${it.id}_${it.trackName.orEmpty()}_${it.artistName.orEmpty()}_${it.duration ?: 0.0}"
      }
      return selectBestCandidate(song, unique, overrideDurationSec)
    }

    // 1. Primary clean track + artist lookup (exact /api/get when duration known, then /api/search)
    val knownDurSec = (overrideDurationSec?.takeIf { it > 35.0 } ?: resolveKnownFullDurationSeconds(song))
      ?.roundToLong()
      ?: 0L

    if (hasUsableArtist) {
      if (knownDurSec > 35L) {
        queryExactGet(cleanTrack, cleanedArtist, knownDurSec)
      }
      if (bestAcceptedNow() == null) {
        queryTrackAndArtist(cleanTrack, cleanedArtist)
      }
      if (bestAcceptedNow() == null && primaryQueryArtist.isNotBlank() && primaryQueryArtist != cleanedArtist) {
        queryTrackAndArtist(cleanTrack, primaryQueryArtist)
      }
      if (bestAcceptedNow() == null && relaxedTrack.isNotBlank() && relaxedTrack != cleanTrack) {
        queryTrackAndArtist(relaxedTrack, primaryQueryArtist.ifBlank { cleanedArtist })
      }
      if (bestAcceptedNow() == null && (cleanTrack != song.title.trim() || cleanedArtist != rawArtist)) {
        queryTrackAndArtist(song.title.trim(), rawArtist)
      }
    }

    // 2. Title-embedded "Artist - Song" interpretations (essential for YouTube/TikTok/Local files)
    if (bestAcceptedNow() == null && dashPairs.isNotEmpty()) {
      for ((pTitle, pArtist) in dashPairs) {
        if (!isGenericArtistName(pArtist)) {
          if (knownDurSec > 35L) {
            queryExactGet(pTitle, pArtist, knownDurSec)
            if (bestAcceptedNow() != null) break
          }
          queryTrackAndArtist(pTitle, pArtist)
          if (bestAcceptedNow() != null) break
        }
      }
    }

    // 3. Broad /api/search?q=... fallback when structured track+artist failed or artist is generic/channel
    if (bestAcceptedNow() == null) {
      if (hasUsableArtist && !isLikelyChannelOrMissingArtist(song)) {
        queryBroad("$cleanTrack $primaryQueryArtist")
      }
      if (bestAcceptedNow() == null && dashPairs.isNotEmpty()) {
        val firstPair = dashPairs.first()
        queryBroad("${firstPair.first} ${firstPair.second}")
      }
      if (bestAcceptedNow() == null && relaxedTrack.isNotBlank()) {
        queryBroad(relaxedTrack)
      }
      if (bestAcceptedNow() == null && dashPairs.isNotEmpty()) {
        queryBroad(dashPairs.first().first)
      }
    }

    val best = bestAcceptedNow()
    if (best != null) {
      val parsed = toLyricsResult(best, song.title, song.artist)
      if (parsed != null) {
        return@withContext LyricsMatchOutcome.Verified(parsed, isLocal = false)
      }
    }

    // 4. Plain-lyrics web fallback (only against live NetworkClient, never during injected mock API tests)
    if (api === NetworkClient.lrcLibApi && !sawNetworkFailure) {
      val fallbackPairs = buildList {
        for ((pTitle, pArtist) in dashPairs) {
          if (!isGenericArtistName(pArtist) && pTitle.isNotBlank()) {
            add(pTitle to primaryArtist(pArtist))
          }
        }
        if (hasUsableArtist && relaxedTrack.isNotBlank()) {
          add(relaxedTrack to primaryQueryArtist.ifBlank { cleanedArtist })
        }
      }.distinctBy { "${it.first.lowercase(Locale.ROOT)}|${it.second.lowercase(Locale.ROOT)}" }

      for ((fbTrack, fbArtist) in fallbackPairs.take(2)) {
        val plain = NetworkClient.fetchPlainLyricsFallback(fbArtist, fbTrack)
        if (!plain.isNullOrBlank()) {
          return@withContext LyricsMatchOutcome.Verified(
            LyricsResult(
              synced = null,
              plain = plain,
              matchedTitle = fbTrack,
              matchedArtist = fbArtist,
              rawLrc = plain
            ),
            isLocal = false
          )
        }
      }
    }

    if (allCandidates.isEmpty() && sawNetworkFailure) {
      LyricsMatchOutcome.NetworkError
    } else {
      LyricsMatchOutcome.NoLyrics
    }
  }

  fun readLocalLyricsIfPresent(context: Context, song: Song): LyricsResult? {
    val url = song.streamUrl
    if (!url.startsWith("file://") && !url.startsWith("content://")) return null

    // 1. Check sibling .lrc or .txt file when streamUrl is file://
    if (url.startsWith("file://")) {
      runCatching {
        val path = Uri.parse(url).path ?: return@runCatching
        val audioFile = File(path)
        val parent = audioFile.parentFile
        val baseName = audioFile.nameWithoutExtension
        val siblingCandidates = listOf(
          File(parent, "$baseName.lrc"),
          File(parent, "$baseName.txt")
        )
        for (lyricsFile in siblingCandidates) {
          if (lyricsFile.exists() && lyricsFile.isFile && lyricsFile.length() in 1L..512_000L) {
            val raw = lyricsFile.readText(Charsets.UTF_8)
            parseRawLyricsText(raw, song)?.let { return it }
          }
        }
      }
    }

    // 2. Check embedded ID3v2 USLT (MP3) or MP4/M4A ©lyr atom safely (first 1 MB)
    return runCatching {
      val uri = Uri.parse(url)
      val stream = if (url.startsWith("file://")) {
        uri.path?.let { File(it).inputStream() }
      } else {
        context.contentResolver.openInputStream(uri)
      }
      stream?.use { input ->
        val header = ByteArray(10)
        if (input.read(header) != 10) return@use null
        if (header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()) {
          val versionMajor = header[3].toInt() and 0xFF
          val tagSize = ((header[6].toInt() and 0x7F) shl 21) or
            ((header[7].toInt() and 0x7F) shl 14) or
            ((header[8].toInt() and 0x7F) shl 7) or
            (header[9].toInt() and 0x7F)
          val readLen = tagSize.coerceIn(0, 768_000)
          if (readLen <= 0) return@use null
          val bytes = readBytesLimited(input, readLen)
          val extracted = extractUsltLyrics(bytes, bytes.size, isV24 = versionMajor >= 4)
          return@use extracted?.let { parseRawLyricsText(it, song) }
        }

        // Check MP4/M4A ftyp header -> scan up to 1.5 MB for ©lyr atom
        if (header[4] == 'f'.code.toByte() && header[5] == 't'.code.toByte() && header[6] == 'y'.code.toByte() && header[7] == 'p'.code.toByte()) {
          val rest = readBytesLimited(input, 1_500_000)
          val extracted = extractMp4LyricsAtom(rest)
          return@use extracted?.let { parseRawLyricsText(it, song) }
        }

        null
      }
    }.getOrNull()
  }

  private fun readBytesLimited(input: java.io.InputStream, maxBytes: Int): ByteArray {
    val buffer = ByteArray(maxBytes)
    var offset = 0
    while (offset < maxBytes) {
      val n = input.read(buffer, offset, maxBytes - offset)
      if (n <= 0) break
      offset += n
    }
    return if (offset == maxBytes) buffer else buffer.copyOf(offset)
  }

  private fun parseRawLyricsText(raw: String, song: Song): LyricsResult? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val doc = LrcParser.parse(trimmed)
    return if (doc.isSynced && doc.lines.isNotEmpty()) {
      LyricsResult(
        synced = doc.lines.map { LyricLine(it.timestampMs, it.text) },
        plain = doc.lines.joinToString("\n") { it.text },
        matchedTitle = song.title,
        matchedArtist = song.artist,
        rawLrc = trimmed
      )
    } else if (doc.lines.isNotEmpty()) {
      LyricsResult(
        synced = null,
        plain = doc.lines.joinToString("\n") { it.text },
        matchedTitle = song.title,
        matchedArtist = song.artist,
        rawLrc = trimmed
      )
    } else null
  }

  private fun extractUsltLyrics(data: ByteArray, length: Int, isV24: Boolean): String? {
    var pos = 0
    while (pos + 10 <= length) {
      val frameId = String(data, pos, 4, Charsets.ISO_8859_1)
      if (frameId.all { it == '\u0000' }) break
      val rawSize = if (isV24) {
        ((data[pos + 4].toInt() and 0x7F) shl 21) or
          ((data[pos + 5].toInt() and 0x7F) shl 14) or
          ((data[pos + 6].toInt() and 0x7F) shl 7) or
          (data[pos + 7].toInt() and 0x7F)
      } else {
        ((data[pos + 4].toInt() and 0xFF) shl 24) or
          ((data[pos + 5].toInt() and 0xFF) shl 16) or
          ((data[pos + 6].toInt() and 0xFF) shl 8) or
          (data[pos + 7].toInt() and 0xFF)
      }
      val frameSize = if (rawSize > 0 && pos + 10 + rawSize <= length) {
        rawSize
      } else {
        val altSize = ((data[pos + 4].toInt() and 0xFF) shl 24) or
          ((data[pos + 5].toInt() and 0xFF) shl 16) or
          ((data[pos + 6].toInt() and 0xFF) shl 8) or
          (data[pos + 7].toInt() and 0xFF)
        altSize
      }
      if (frameSize <= 0 || pos + 10 + frameSize > length) break
      if (frameId == "USLT" && frameSize > 5) {
        val payloadStart = pos + 10
        val encoding = data[payloadStart].toInt() and 0xFF
        val charset: Charset = when (encoding) {
          1 -> Charsets.UTF_16
          2 -> Charsets.UTF_16BE
          3 -> Charsets.UTF_8
          else -> Charsets.ISO_8859_1
        }
        // Skip encoding (1 byte) + language (3 bytes) + content descriptor null-terminated string
        var textStart = payloadStart + 4
        if (encoding == 1 || encoding == 2) {
          while (textStart + 1 < payloadStart + frameSize) {
            if (data[textStart] == 0.toByte() && data[textStart + 1] == 0.toByte()) {
              textStart += 2
              break
            }
            textStart += 2
          }
        } else {
          while (textStart < payloadStart + frameSize) {
            if (data[textStart] == 0.toByte()) {
              textStart += 1
              break
            }
            textStart += 1
          }
        }
        val textLen = (payloadStart + frameSize) - textStart
        if (textLen > 0) {
          val decoded = String(data, textStart, textLen, charset)
            .trim('\uFEFF', '\u0000', ' ', '\n', '\r')
          if (decoded.isNotBlank()) return decoded
        }
      }
      pos += 10 + frameSize
    }
    return null
  }

  private fun extractMp4LyricsAtom(data: ByteArray): String? {
    val target0 = 0xA9.toByte()
    val target1 = 'l'.code.toByte()
    val target2 = 'y'.code.toByte()
    val target3 = 'r'.code.toByte()

    var i = 4
    while (i + 20 < data.size) {
      if (data[i] == target0 && data[i + 1] == target1 && data[i + 2] == target2 && data[i + 3] == target3) {
        val atomSize = readInt32BE(data, i - 4)
        if (atomSize in 20..512_000 && i - 4 + atomSize <= data.size) {
          val dataPos = i + 4
          if (dataPos + 16 <= data.size &&
            data[dataPos + 4] == 'd'.code.toByte() &&
            data[dataPos + 5] == 'a'.code.toByte() &&
            data[dataPos + 6] == 't'.code.toByte() &&
            data[dataPos + 7] == 'a'.code.toByte()
          ) {
            val innerSize = readInt32BE(data, dataPos)
            val textStart = dataPos + 16 // 4(size) + 4("data") + 4(type/flags) + 4(locale)
            val textEnd = (dataPos + innerSize).coerceAtMost(i - 4 + atomSize)
            if (textEnd > textStart) {
              val decoded = String(data, textStart, textEnd - textStart, Charsets.UTF_8)
                .trim('\uFEFF', '\u0000', ' ', '\n', '\r')
              if (decoded.isNotBlank()) return decoded
            }
          }
        }
      }
      i++
    }
    return null
  }

  private fun readInt32BE(data: ByteArray, offset: Int): Int {
    if (offset < 0 || offset + 4 > data.size) return -1
    return ((data[offset].toInt() and 0xFF) shl 24) or
      ((data[offset + 1].toInt() and 0xFF) shl 16) or
      ((data[offset + 2].toInt() and 0xFF) shl 8) or
      (data[offset + 3].toInt() and 0xFF)
  }
}
