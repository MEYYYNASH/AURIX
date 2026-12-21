package com.example.data

import android.content.Context
import com.example.lyrics.LyricsMatchOutcome
import com.example.lyrics.LyricsMatcher
import com.example.model.APP_ICON_ARTWORK
import com.example.model.LyricsResult
import com.example.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs

enum class OfficialCoverQuality(
  val id: String,
  val sizePx: Int,
  val itunesToken: String,
  val labelShort: String
) {
  STANDARD_600(id = "600", sizePx = 600, itunesToken = "600x600bb", labelShort = "600px"),
  HD_1200(id = "1200", sizePx = 1200, itunesToken = "1200x1200bb", labelShort = "HD 1200px"),
  ULTRA_3000(id = "3000", sizePx = 3000, itunesToken = "3000x3000bb", labelShort = "Ultra 3000px");

  companion object {
    fun fromId(id: String?): OfficialCoverQuality {
      return entries.firstOrNull { it.id == id } ?: HD_1200
    }
  }
}

data class OfficialArtworkCandidate(
  val title: String,
  val artist: String,
  val album: String,
  val artworkUrl: String,
  val durationSeconds: Long,
  val provider: String,
  val rawArtworkUrl: String = artworkUrl,
  val resolutionPx: Int = if (provider.equals("Deezer", ignoreCase = true)) 1000 else 600
)

data class ScoredOfficialArtworkCandidate(
  val candidate: OfficialArtworkCandidate,
  val titleSimilarity: Double,
  val artistSimilarity: Double,
  val durationScore: Double,
  val totalScore: Double
)

data class OfficialCoverSearchResult(
  val candidates: List<ScoredOfficialArtworkCandidate>,
  val verifiedLyrics: LyricsResult?,
  val queryUsed: String,
  val resolvedTitle: String,
  val resolvedArtist: String
)

sealed interface OfficialCoverLookupOutcome {
  data class Found(
    val localArtworkUri: String,
    val remoteArtworkUrl: String,
    val officialTitle: String,
    val officialArtist: String,
    val officialAlbum: String,
    val lyricsResult: LyricsResult,
    val provider: String
  ) : OfficialCoverLookupOutcome

  data object NoLyricsVerified : OfficialCoverLookupOutcome
  data object NoOfficialArtworkFound : OfficialCoverLookupOutcome
  data object AlreadyHasArtwork : OfficialCoverLookupOutcome
}

/**
 * Finds, previews, and downloads official high-resolution cover art from iTunes & Deezer:
 * 1. Cleans noisy filenames / tags (including "Artist - Title" filenames).
 * 2. Optionally verifies track title/artist/lyrics via [LyricsMatcher] (and supports catalog fallback
 *    for instrumentals, Khmer/indie releases, or manual user searches).
 * 3. Queries iTunes & Deezer official catalogs in parallel, supports multiple resolution tiers
 *    (600px, HD 1200px, Ultra 3000px with graceful CDN fallback), and returns ranked candidates
 *    so users can browse/pick covers or batch-apply even when a song already has cover art.
 * 4. Downloads the chosen official cover into internal app storage (`context.filesDir/covers`)
 *    with zero broad storage permissions required.
 */
object OfficialLocalCoverMatcher {
  private val FILENAME_NOISE_REGEX = Regex(
    """\b(?:320\s*kbps|256\s*kbps|192\s*kbps|128\s*kbps|mp3|m4a|flac|wav|ogg|aac|opus|lossless|hi-?res)\b""",
    RegexOption.IGNORE_CASE
  )
  private val UNOFFICIAL_COVER_REGEX = Regex(
    """\b(?:karaoke|instrumental\s+version|ringtone|lullaby|originally\s+performed\s+by|made\s+famous\s+by|tribute\s+to|cover\s+version|8d\s+audio|music\s+box\s+version|piano\s+cover)\b""",
    RegexOption.IGNORE_CASE
  )
  private val ITUNES_SIZE_TOKEN_REGEX = Regex("""/\d+x\d+(?:bb)?(?=[./?]|$)""")
  private val DEEZER_SIZE_TOKEN_REGEX = Regex("""/\d+x\d+-""")
  private val MULTI_SPACE_REGEX = Regex("""\s+""")

  fun needsOfficialArtwork(artworkUrl: String?): Boolean {
    val trimmed = artworkUrl?.trim().orEmpty()
    return trimmed.isBlank() || trimmed == APP_ICON_ARTWORK
  }

  fun upgradeItunesArtworkUrl(
    rawUrl: String?,
    quality: OfficialCoverQuality = OfficialCoverQuality.STANDARD_600
  ): String {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    val httpsUrl = if (trimmed.startsWith("http://")) {
      "https://${trimmed.removePrefix("http://")}"
    } else {
      trimmed
    }
    if (ITUNES_SIZE_TOKEN_REGEX.containsMatchIn(httpsUrl)) {
      return ITUNES_SIZE_TOKEN_REGEX.replace(httpsUrl, "/${quality.itunesToken}")
    }
    val tokenNoBb = "${quality.sizePx}x${quality.sizePx}"
    return httpsUrl
      .replace("100x100bb", quality.itunesToken)
      .replace("60x60bb", quality.itunesToken)
      .replace("600x600bb", quality.itunesToken)
      .replace("1200x1200bb", quality.itunesToken)
      .replace("3000x3000bb", quality.itunesToken)
      .replace("100x100", tokenNoBb)
  }

  fun resolveItunesFallbackUrls(
    rawOrUpgradedUrl: String?,
    preferredQuality: OfficialCoverQuality
  ): List<String> {
    val trimmed = rawOrUpgradedUrl?.trim().orEmpty()
    if (trimmed.isBlank()) return emptyList()
    val tiers = when (preferredQuality) {
      OfficialCoverQuality.ULTRA_3000 -> listOf("3000x3000bb", "1400x1400bb", "1200x1200bb", "600x600bb")
      OfficialCoverQuality.HD_1200 -> listOf("1200x1200bb", "1000x1000bb", "600x600bb")
      OfficialCoverQuality.STANDARD_600 -> listOf("600x600bb")
    }
    val httpsUrl = if (trimmed.startsWith("http://")) {
      "https://${trimmed.removePrefix("http://")}"
    } else {
      trimmed
    }
    return tiers.map { token ->
      if (ITUNES_SIZE_TOKEN_REGEX.containsMatchIn(httpsUrl)) {
        ITUNES_SIZE_TOKEN_REGEX.replace(httpsUrl, "/$token")
      } else {
        httpsUrl
          .replace("100x100bb", token)
          .replace("60x60bb", token)
          .replace("600x600bb", token)
          .replace("1200x1200bb", token)
          .replace("1400x1400bb", token)
          .replace("3000x3000bb", token)
      }
    }.distinct()
  }

  fun extractDeezerArtworkUrl(
    track: DeezerTrack,
    quality: OfficialCoverQuality = OfficialCoverQuality.HD_1200
  ): String {
    val raw = when (quality) {
      OfficialCoverQuality.STANDARD_600 ->
        track.album?.coverBig?.takeIf { it.isNotBlank() }
          ?: track.album?.coverXl?.takeIf { it.isNotBlank() }
          ?: track.album?.coverMedium?.takeIf { it.isNotBlank() }
      OfficialCoverQuality.HD_1200,
      OfficialCoverQuality.ULTRA_3000 ->
        track.album?.coverXl?.takeIf { it.isNotBlank() }
          ?: track.album?.coverBig?.takeIf { it.isNotBlank() }
          ?: track.album?.coverMedium?.takeIf { it.isNotBlank() }
    }.orEmpty()
    if (raw.isBlank()) return ""
    val httpsUrl = if (raw.startsWith("http://")) "https://${raw.removePrefix("http://")}" else raw
    return if (quality != OfficialCoverQuality.STANDARD_600 && DEEZER_SIZE_TOKEN_REGEX.containsMatchIn(httpsUrl)) {
      DEEZER_SIZE_TOKEN_REGEX.replace(httpsUrl, "/1000x1000-")
    } else {
      httpsUrl
    }
  }

  fun resolveCandidateArtworkUrls(
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality
  ): List<String> {
    val sourceUrl = candidate.rawArtworkUrl.ifBlank { candidate.artworkUrl }
    if (sourceUrl.isBlank()) return emptyList()
    return if (candidate.provider.equals("iTunes", ignoreCase = true)) {
      resolveItunesFallbackUrls(sourceUrl, quality)
    } else {
      val upgraded = if (quality != OfficialCoverQuality.STANDARD_600 &&
        DEEZER_SIZE_TOKEN_REGEX.containsMatchIn(sourceUrl)
      ) {
        DEEZER_SIZE_TOKEN_REGEX.replace(sourceUrl, "/1000x1000-")
      } else {
        sourceUrl
      }
      listOf(upgraded, candidate.artworkUrl, candidate.rawArtworkUrl)
        .filter { it.isNotBlank() }
        .distinct()
    }
  }

  fun resolveCandidateDisplayResolution(
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality
  ): Int {
    return if (candidate.provider.equals("iTunes", ignoreCase = true)) {
      quality.sizePx
    } else {
      when {
        candidate.artworkUrl.contains("1000x1000") -> 1000
        candidate.artworkUrl.contains("500x500") -> 500
        else -> candidate.resolutionPx.coerceAtLeast(500)
      }
    }
  }

  fun cleanLocalFilenameOrTitle(raw: String?): String {
    val original = raw?.trim().orEmpty()
    if (original.isBlank()) return ""
    val spaceNormalized = original.replace('_', ' ')
    val strippedCodecNoise = FILENAME_NOISE_REGEX.replace(spaceNormalized, " ")
      .replace(MULTI_SPACE_REGEX, " ")
      .trim()
    val cleaned = LyricsMatcher.cleanRelaxedTitleForSearch(strippedCodecNoise)
    return cleaned.ifBlank { LyricsMatcher.cleanForApiQuery(spaceNormalized) }.ifBlank { original }
  }

  /**
   * Builds a normalized search probe [Song] so [LyricsMatcher] can verify the song by title,
   * optional artist (or filename-embedded "Artist - Title"), and duration.
   */
  fun buildVerificationProbeSong(song: Song): Song {
    val cleanedTitle = cleanLocalFilenameOrTitle(song.title).ifBlank { song.title.trim() }
    val dashPairs = LyricsMatcher.extractDashSplitPairs(cleanedTitle)
    val rawArtistClean = LyricsMatcher.cleanArtistNameForSearch(song.artist)
    val resolvedArtist = when {
      !LyricsMatcher.isGenericArtistName(rawArtistClean) -> rawArtistClean
      dashPairs.isNotEmpty() && !LyricsMatcher.isGenericArtistName(dashPairs.first().second) ->
        dashPairs.first().second
      else -> rawArtistClean
    }
    val resolvedTitle = when {
      LyricsMatcher.isGenericArtistName(rawArtistClean) && dashPairs.isNotEmpty() ->
        dashPairs.first().first.ifBlank { cleanedTitle }
      else -> cleanedTitle
    }
    return song.copy(
      title = resolvedTitle,
      artist = resolvedArtist
    )
  }

  fun buildOfficialCatalogQueries(
    originalSong: Song,
    verifiedTitle: String,
    verifiedArtist: String
  ): List<String> {
    val cleanVerifiedTitle = LyricsMatcher.cleanRelaxedTitleForSearch(verifiedTitle)
      .ifBlank { LyricsMatcher.cleanForApiQuery(verifiedTitle) }
      .ifBlank { cleanLocalFilenameOrTitle(originalSong.title) }
    val cleanVerifiedArtist = LyricsMatcher.cleanArtistNameForSearch(verifiedArtist)
      .takeUnless { LyricsMatcher.isGenericArtistName(it) }
      .orEmpty()
    val primaryVerifiedArtist = if (cleanVerifiedArtist.isNotBlank()) {
      LyricsMatcher.primaryArtist(cleanVerifiedArtist)
    } else {
      ""
    }
    val cleanFallbackTitle = cleanLocalFilenameOrTitle(originalSong.title)

    return buildList {
      if (cleanVerifiedTitle.isNotBlank() && cleanVerifiedArtist.isNotBlank()) {
        add("$cleanVerifiedTitle $cleanVerifiedArtist")
      }
      if (cleanVerifiedTitle.isNotBlank() && primaryVerifiedArtist.isNotBlank() && primaryVerifiedArtist != cleanVerifiedArtist) {
        add("$cleanVerifiedTitle $primaryVerifiedArtist")
      }
      if (cleanVerifiedTitle.isNotBlank()) {
        add(cleanVerifiedTitle)
      }
      if (cleanFallbackTitle.isNotBlank() && !cleanFallbackTitle.equals(cleanVerifiedTitle, ignoreCase = true)) {
        if (primaryVerifiedArtist.isNotBlank()) {
          add("$cleanFallbackTitle $primaryVerifiedArtist")
        } else {
          add(cleanFallbackTitle)
        }
      }
    }.map { it.replace(MULTI_SPACE_REGEX, " ").trim() }
      .filter { it.length >= 2 }
      .distinctBy { it.lowercase(Locale.ROOT) }
  }

  fun scoreCandidate(
    originalSong: Song,
    verifiedTitle: String,
    verifiedArtist: String,
    candidate: OfficialArtworkCandidate,
    relaxedManualMode: Boolean = false
  ): ScoredOfficialArtworkCandidate? {
    if (candidate.artworkUrl.isBlank()) return null

    // Skip karaoke / tribute / 8D knock-off covers unless the local song itself asks for them.
    val localCombined = "${originalSong.title} ${originalSong.artist}"
    val candidateCombined = "${candidate.title} ${candidate.artist} ${candidate.album}"
    if (UNOFFICIAL_COVER_REGEX.containsMatchIn(candidateCombined) &&
      !UNOFFICIAL_COVER_REGEX.containsMatchIn(localCombined)
    ) {
      return null
    }

    val targetTitlePrimary = LyricsMatcher.cleanRelaxedTitleForSearch(verifiedTitle).ifBlank { verifiedTitle }
    val targetTitleFallback = cleanLocalFilenameOrTitle(originalSong.title)
    val dashPairs = LyricsMatcher.extractDashSplitPairs(originalSong.title)

    val titleSims = buildList {
      add(LyricsMatcher.similarity(targetTitlePrimary, candidate.title))
      add(
        LyricsMatcher.similarity(
          LyricsMatcher.cleanRelaxedTitleForSearch(targetTitlePrimary),
          LyricsMatcher.cleanRelaxedTitleForSearch(candidate.title)
        )
      )
      add(LyricsMatcher.similarity(targetTitleFallback, candidate.title))
      if (relaxedManualMode) {
        add(LyricsMatcher.similarity(targetTitlePrimary, "${candidate.title} ${candidate.album}"))
      }
      dashPairs.forEach { (pTitle, _) ->
        add(LyricsMatcher.similarity(pTitle, candidate.title))
      }
    }
    val bestTitleSim = titleSims.maxOrNull() ?: 0.0
    val minTitleThreshold = if (relaxedManualMode) 0.28 else 0.72
    if (bestTitleSim < minTitleThreshold) return null

    val hasVerifiedArtist = !LyricsMatcher.isGenericArtistName(verifiedArtist)
    val cleanedVerifiedArtist = LyricsMatcher.cleanArtistNameForSearch(verifiedArtist)
    val primaryVerifiedArtist = LyricsMatcher.primaryArtist(cleanedVerifiedArtist)
    val cleanedOriginalArtist = LyricsMatcher.cleanArtistNameForSearch(originalSong.artist)
    val hasOriginalArtist = !LyricsMatcher.isGenericArtistName(cleanedOriginalArtist)

    val artistSims = buildList {
      if (hasVerifiedArtist) {
        add(LyricsMatcher.similarity(cleanedVerifiedArtist, candidate.artist))
        add(LyricsMatcher.similarity(primaryVerifiedArtist, LyricsMatcher.primaryArtist(candidate.artist)))
      }
      if (hasOriginalArtist) {
        add(LyricsMatcher.similarity(cleanedOriginalArtist, candidate.artist))
        add(LyricsMatcher.similarity(LyricsMatcher.primaryArtist(cleanedOriginalArtist), LyricsMatcher.primaryArtist(candidate.artist)))
      }
      dashPairs.forEach { (_, pArtist) ->
        if (!LyricsMatcher.isGenericArtistName(pArtist)) {
          add(LyricsMatcher.similarity(pArtist, candidate.artist))
        }
      }
    }
    val bestArtistSim = artistSims.maxOrNull() ?: 0.0

    val expectedDuration = originalSong.fullDurationSeconds.takeIf { it > 0L }
      ?: originalSong.durationSeconds.takeIf { it > 0L }
    val candDuration = candidate.durationSeconds.takeIf { it > 0L }
    val durationDiff = if (expectedDuration != null && candDuration != null) {
      abs(expectedDuration - candDuration)
    } else {
      null
    }

    if (!relaxedManualMode && durationDiff != null && durationDiff > 25L) return null

    val durationScore = if (durationDiff != null) {
      (1.0 - (durationDiff.toDouble() / 35.0)).coerceIn(0.0, 1.0)
    } else {
      0.55
    }

    val effectiveArtistSim = when {
      relaxedManualMode -> bestArtistSim.coerceAtLeast(if (!hasVerifiedArtist && !hasOriginalArtist) 0.55 else 0.20)
      bestArtistSim >= 0.50 -> bestArtistSim
      !hasVerifiedArtist && !hasOriginalArtist && bestTitleSim >= 0.90 && (durationDiff == null || durationDiff <= 12L) -> 0.65
      else -> return null
    }

    val providerBonus = if (candidate.provider == "iTunes") 0.02 else 0.0
    val totalScore = (bestTitleSim * 0.50) + (effectiveArtistSim * 0.34) + (durationScore * 0.16) + providerBonus
    val minTotalThreshold = if (relaxedManualMode) 0.28 else 0.72
    if (totalScore < minTotalThreshold) return null

    return ScoredOfficialArtworkCandidate(
      candidate = candidate,
      titleSimilarity = bestTitleSim,
      artistSimilarity = effectiveArtistSim,
      durationScore = durationScore,
      totalScore = totalScore
    )
  }

  fun rankCandidates(
    originalSong: Song,
    verifiedTitle: String,
    verifiedArtist: String,
    candidates: List<OfficialArtworkCandidate>,
    relaxedManualMode: Boolean = false
  ): List<ScoredOfficialArtworkCandidate> {
    val deduped = LinkedHashMap<String, ScoredOfficialArtworkCandidate>()
    candidates
      .mapNotNull { scoreCandidate(originalSong, verifiedTitle, verifiedArtist, it, relaxedManualMode = relaxedManualMode) }
      .sortedWith(
        compareByDescending<ScoredOfficialArtworkCandidate> { it.totalScore }
          .thenByDescending { it.titleSimilarity }
          .thenByDescending { it.artistSimilarity }
      )
      .forEach { scored ->
        val artKey = scored.candidate.artworkUrl.substringBefore('?').lowercase(Locale.ROOT)
        val metaKey = "${scored.candidate.provider}:${scored.candidate.album.lowercase(Locale.ROOT)}:${scored.candidate.artist.lowercase(Locale.ROOT)}"
        val key = if (artKey.isNotBlank()) artKey else metaKey
        if (!deduped.containsKey(key)) {
          deduped[key] = scored
        }
      }
    return deduped.values.toList()
  }

  fun selectBestCandidate(
    originalSong: Song,
    verifiedTitle: String,
    verifiedArtist: String,
    candidates: List<OfficialArtworkCandidate>
  ): OfficialArtworkCandidate? {
    return rankCandidates(
      originalSong = originalSong,
      verifiedTitle = verifiedTitle,
      verifiedArtist = verifiedArtist,
      candidates = candidates,
      relaxedManualMode = false
    ).firstOrNull()?.candidate
  }

  suspend fun searchOfficialCoverCandidates(
    context: Context?,
    song: Song,
    customTitle: String? = null,
    customArtist: String? = null,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000,
    verifyLyricsFirst: Boolean = true,
    allowCatalogFallbackWhenNoLyrics: Boolean = true,
    relaxedManualMode: Boolean = true,
    cachedLyrics: LyricsResult? = null,
    lrcLibApi: LrcLibApiService = NetworkClient.lrcLibApi,
    itunesApi: ItunesApiService = NetworkClient.itunesApi,
    deezerApi: DeezerApiService = NetworkClient.deezerApi
  ): OfficialCoverSearchResult = withContext(Dispatchers.IO) {
    val effectiveSong = song.copy(
      title = customTitle?.trim()?.takeIf { it.isNotBlank() } ?: song.title,
      artist = customArtist?.trim()?.takeIf { it.isNotBlank() } ?: song.artist
    )
    if (effectiveSong.title.isBlank()) {
      return@withContext OfficialCoverSearchResult(
        candidates = emptyList(),
        verifiedLyrics = null,
        queryUsed = "",
        resolvedTitle = "",
        resolvedArtist = ""
      )
    }

    val probeSong = buildVerificationProbeSong(effectiveSong)
    var verifiedLyrics: LyricsResult? = null

    val hasManualOverrideQuery = !customTitle.isNullOrBlank() || !customArtist.isNullOrBlank()
    if (verifyLyricsFirst && !hasManualOverrideQuery) {
      verifiedLyrics = when {
        cachedLyrics != null &&
          (!cachedLyrics.rawLrc.isNullOrBlank() || !cachedLyrics.plain.isNullOrBlank() || !cachedLyrics.synced.isNullOrEmpty()) -> {
          if (LyricsMatcher.isGenericArtistName(cachedLyrics.matchedArtist)) {
            when (val netOutcome = LyricsMatcher.matchWithOutcome(probeSong, context = null, api = lrcLibApi)) {
              is LyricsMatchOutcome.Verified -> netOutcome.lyricsResult
              else -> cachedLyrics
            }
          } else {
            cachedLyrics
          }
        }
        else -> {
          val localOrRemote = LyricsMatcher.matchWithOutcome(probeSong, context = context, api = lrcLibApi)
          when (localOrRemote) {
            is LyricsMatchOutcome.Verified -> {
              if (localOrRemote.isLocal && LyricsMatcher.isGenericArtistName(localOrRemote.lyricsResult.matchedArtist)) {
                when (val onlineOutcome = LyricsMatcher.matchWithOutcome(probeSong, context = null, api = lrcLibApi)) {
                  is LyricsMatchOutcome.Verified -> onlineOutcome.lyricsResult
                  else -> localOrRemote.lyricsResult
                }
              } else {
                localOrRemote.lyricsResult
              }
            }
            LyricsMatchOutcome.NoLyrics,
            LyricsMatchOutcome.NetworkError -> {
              val retryOutcome = if (probeSong != effectiveSong) {
                LyricsMatcher.matchWithOutcome(effectiveSong, context = context, api = lrcLibApi)
              } else {
                LyricsMatchOutcome.NoLyrics
              }
              (retryOutcome as? LyricsMatchOutcome.Verified)?.lyricsResult
            }
          }
        }
      }
    }

    if (verifiedLyrics == null && !allowCatalogFallbackWhenNoLyrics) {
      return@withContext OfficialCoverSearchResult(
        candidates = emptyList(),
        verifiedLyrics = null,
        queryUsed = "",
        resolvedTitle = probeSong.title,
        resolvedArtist = probeSong.artist
      )
    }

    val resolvedTitle = verifiedLyrics?.matchedTitle
      ?.takeIf { it.isNotBlank() }
      ?: probeSong.title
    val resolvedArtist = verifiedLyrics?.matchedArtist
      ?.takeIf { it.isNotBlank() && !LyricsMatcher.isGenericArtistName(it) }
      ?: probeSong.artist

    val queries = buildOfficialCatalogQueries(
      originalSong = effectiveSong,
      verifiedTitle = resolvedTitle,
      verifiedArtist = resolvedArtist
    )
    if (queries.isEmpty()) {
      return@withContext OfficialCoverSearchResult(
        candidates = emptyList(),
        verifiedLyrics = verifiedLyrics,
        queryUsed = "",
        resolvedTitle = resolvedTitle,
        resolvedArtist = resolvedArtist
      )
    }

    val rawCandidates = mutableListOf<OfficialArtworkCandidate>()
    for (query in queries.take(3)) {
      coroutineScope {
        val itunesDeferred = async {
          runCatching { itunesApi.searchTracks(term = query, limit = 15) }
            .getOrNull()
            ?.results
            .orEmpty()
            .mapNotNull { track ->
              val rawArt = track.artworkUrl100?.trim().orEmpty()
              val upgradedArt = upgradeItunesArtworkUrl(rawArt, quality)
              if (upgradedArt.isBlank()) null
              else OfficialArtworkCandidate(
                title = track.trackName.orEmpty(),
                artist = track.artistName.orEmpty(),
                album = track.collectionName.orEmpty(),
                artworkUrl = upgradedArt,
                durationSeconds = ((track.trackTimeMillis ?: 0L) / 1000L).coerceAtLeast(0L),
                provider = "iTunes",
                rawArtworkUrl = rawArt,
                resolutionPx = quality.sizePx
              )
            }
        }
        val deezerDeferred = async {
          runCatching { deezerApi.searchTracks(query = query, limit = 15) }
            .getOrNull()
            ?.data
            .orEmpty()
            .mapNotNull { track ->
              val rawArt = track.album?.coverXl?.takeIf { it.isNotBlank() }
                ?: track.album?.coverBig?.takeIf { it.isNotBlank() }
                ?: track.album?.coverMedium?.takeIf { it.isNotBlank() }
                ?: ""
              val art = extractDeezerArtworkUrl(track, quality)
              if (art.isBlank()) null
              else OfficialArtworkCandidate(
                title = track.title.orEmpty(),
                artist = track.artist?.name.orEmpty(),
                album = track.album?.title.orEmpty(),
                artworkUrl = art,
                durationSeconds = track.duration.coerceAtLeast(0L),
                provider = "Deezer",
                rawArtworkUrl = rawArt,
                resolutionPx = if (art.contains("1000x1000")) 1000 else 500
              )
            }
        }
        rawCandidates.addAll(itunesDeferred.await())
        rawCandidates.addAll(deezerDeferred.await())
      }

      val earlyStrict = rankCandidates(
        originalSong = effectiveSong,
        verifiedTitle = resolvedTitle,
        verifiedArtist = resolvedArtist,
        candidates = rawCandidates,
        relaxedManualMode = false
      )
      if (!relaxedManualMode && earlyStrict.isNotEmpty()) {
        break
      }
      if (relaxedManualMode && rawCandidates.size >= 12) {
        break
      }
    }

    val strictRanked = rankCandidates(
      originalSong = effectiveSong,
      verifiedTitle = resolvedTitle,
      verifiedArtist = resolvedArtist,
      candidates = rawCandidates,
      relaxedManualMode = false
    )
    val finalRanked = if (relaxedManualMode) {
      val relaxed = rankCandidates(
        originalSong = effectiveSong,
        verifiedTitle = resolvedTitle,
        verifiedArtist = resolvedArtist,
        candidates = rawCandidates,
        relaxedManualMode = true
      )
      (strictRanked + relaxed).distinctBy {
        it.candidate.artworkUrl.substringBefore('?').lowercase(Locale.ROOT)
      }
    } else {
      strictRanked
    }.take(18)

    OfficialCoverSearchResult(
      candidates = finalRanked,
      verifiedLyrics = verifiedLyrics,
      queryUsed = queries.first(),
      resolvedTitle = resolvedTitle,
      resolvedArtist = resolvedArtist
    )
  }

  suspend fun downloadAndApplyOfficialCandidate(
    context: Context,
    song: Song,
    candidate: OfficialArtworkCandidate,
    quality: OfficialCoverQuality = OfficialCoverQuality.ULTRA_3000,
    verifiedLyrics: LyricsResult? = null
  ): OfficialCoverLookupOutcome = withContext(Dispatchers.IO) {
    val urlsToTry = resolveCandidateArtworkUrls(candidate, quality)
    var localCoverUri: String? = null
    var usedRemoteUrl = candidate.artworkUrl
    for (url in urlsToTry) {
      val downloaded = SongDownloader.cacheRemoteArtwork(
        context = context,
        songId = song.id,
        imageUrl = url
      )
      if (!downloaded.isNullOrBlank()) {
        localCoverUri = downloaded
        usedRemoteUrl = url
        break
      }
    }
    if (localCoverUri.isNullOrBlank()) {
      return@withContext OfficialCoverLookupOutcome.NoOfficialArtworkFound
    }

    val officialTitle = candidate.title.ifBlank { song.title }
    val officialArtist = candidate.artist.ifBlank { song.artist }
    val resolvedLyrics = verifiedLyrics ?: LyricsResult(
      synced = null,
      plain = null,
      matchedTitle = officialTitle,
      matchedArtist = officialArtist,
      rawLrc = null
    )

    OfficialCoverLookupOutcome.Found(
      localArtworkUri = localCoverUri,
      remoteArtworkUrl = usedRemoteUrl,
      officialTitle = officialTitle,
      officialArtist = officialArtist,
      officialAlbum = candidate.album,
      lyricsResult = resolvedLyrics,
      provider = candidate.provider
    )
  }

  suspend fun findAndDownloadOfficialCover(
    context: Context,
    song: Song,
    forceWhenArtworkExists: Boolean = false,
    quality: OfficialCoverQuality = OfficialCoverQuality.HD_1200,
    allowCatalogFallback: Boolean = false,
    cachedLyrics: LyricsResult? = null,
    lrcLibApi: LrcLibApiService = NetworkClient.lrcLibApi,
    itunesApi: ItunesApiService = NetworkClient.itunesApi,
    deezerApi: DeezerApiService = NetworkClient.deezerApi
  ): OfficialCoverLookupOutcome = withContext(Dispatchers.IO) {
    if (!forceWhenArtworkExists && !needsOfficialArtwork(song.artworkUrl)) {
      return@withContext OfficialCoverLookupOutcome.AlreadyHasArtwork
    }
    if (song.title.isBlank()) {
      return@withContext OfficialCoverLookupOutcome.NoLyricsVerified
    }

    val searchResult = searchOfficialCoverCandidates(
      context = context,
      song = song,
      quality = quality,
      verifyLyricsFirst = true,
      allowCatalogFallbackWhenNoLyrics = allowCatalogFallback,
      relaxedManualMode = false,
      cachedLyrics = cachedLyrics,
      lrcLibApi = lrcLibApi,
      itunesApi = itunesApi,
      deezerApi = deezerApi
    )

    if (searchResult.verifiedLyrics == null && !allowCatalogFallback) {
      return@withContext OfficialCoverLookupOutcome.NoLyricsVerified
    }

    val winner = searchResult.candidates.firstOrNull()?.candidate
      ?: return@withContext OfficialCoverLookupOutcome.NoOfficialArtworkFound

    downloadAndApplyOfficialCandidate(
      context = context,
      song = song,
      candidate = winner,
      quality = quality,
      verifiedLyrics = searchResult.verifiedLyrics
    )
  }
}
