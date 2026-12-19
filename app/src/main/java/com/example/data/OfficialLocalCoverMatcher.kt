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

data class OfficialArtworkCandidate(
  val title: String,
  val artist: String,
  val album: String,
  val artworkUrl: String,
  val durationSeconds: Long,
  val provider: String
)

data class ScoredOfficialArtworkCandidate(
  val candidate: OfficialArtworkCandidate,
  val titleSimilarity: Double,
  val artistSimilarity: Double,
  val durationScore: Double,
  val totalScore: Double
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
 * Finds and downloads official cover art for imported local songs that lack embedded artwork:
 * 1. Cleans noisy filenames / tags (including "Artist - Title" filenames).
 * 2. Verifies the song against official/local lyrics via [LyricsMatcher] to confirm the true
 *    official title and artist (preventing random artwork mismatches).
 * 3. Queries iTunes & Deezer official catalogs using the lyrics-verified title & artist,
 *    scores candidates by title/artist/duration closeness, and filters out unofficial covers.
 * 4. Downloads the verified official high-resolution cover to internal app storage
 *    (`context.filesDir/covers`) with zero broad storage permissions required.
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
  private val MULTI_SPACE_REGEX = Regex("""\s+""")

  fun needsOfficialArtwork(artworkUrl: String?): Boolean {
    val trimmed = artworkUrl?.trim().orEmpty()
    return trimmed.isBlank() || trimmed == APP_ICON_ARTWORK
  }

  fun upgradeItunesArtworkUrl(rawUrl: String?): String {
    val trimmed = rawUrl?.trim().orEmpty()
    if (trimmed.isBlank()) return ""
    val httpsUrl = if (trimmed.startsWith("http://")) {
      "https://${trimmed.removePrefix("http://")}"
    } else {
      trimmed
    }
    return httpsUrl
      .replace("100x100bb", "600x600bb")
      .replace("60x60bb", "600x600bb")
      .replace("100x100", "600x600")
  }

  fun extractDeezerArtworkUrl(track: DeezerTrack): String {
    val raw = track.album?.coverXl?.takeIf { it.isNotBlank() }
      ?: track.album?.coverBig?.takeIf { it.isNotBlank() }
      ?: track.album?.coverMedium?.takeIf { it.isNotBlank() }
      ?: ""
    if (raw.isBlank()) return ""
    return if (raw.startsWith("http://")) "https://${raw.removePrefix("http://")}" else raw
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
    candidate: OfficialArtworkCandidate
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
      add(LyricsMatcher.similarity(LyricsMatcher.cleanRelaxedTitleForSearch(targetTitlePrimary), LyricsMatcher.cleanRelaxedTitleForSearch(candidate.title)))
      add(LyricsMatcher.similarity(targetTitleFallback, candidate.title))
      dashPairs.forEach { (pTitle, _) ->
        add(LyricsMatcher.similarity(pTitle, candidate.title))
      }
    }
    val bestTitleSim = titleSims.maxOrNull() ?: 0.0
    if (bestTitleSim < 0.72) return null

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

    if (durationDiff != null && durationDiff > 25L) return null

    val durationScore = if (durationDiff != null) {
      (1.0 - (durationDiff.toDouble() / 25.0)).coerceIn(0.0, 1.0)
    } else {
      0.55
    }

    val effectiveArtistSim = when {
      bestArtistSim >= 0.50 -> bestArtistSim
      !hasVerifiedArtist && !hasOriginalArtist && bestTitleSim >= 0.90 && (durationDiff == null || durationDiff <= 12L) -> 0.65
      else -> return null
    }

    val providerBonus = if (candidate.provider == "iTunes") 0.02 else 0.0
    val totalScore = (bestTitleSim * 0.50) + (effectiveArtistSim * 0.34) + (durationScore * 0.16) + providerBonus
    if (totalScore < 0.72) return null

    return ScoredOfficialArtworkCandidate(
      candidate = candidate,
      titleSimilarity = bestTitleSim,
      artistSimilarity = effectiveArtistSim,
      durationScore = durationScore,
      totalScore = totalScore
    )
  }

  fun selectBestCandidate(
    originalSong: Song,
    verifiedTitle: String,
    verifiedArtist: String,
    candidates: List<OfficialArtworkCandidate>
  ): OfficialArtworkCandidate? {
    return candidates
      .mapNotNull { scoreCandidate(originalSong, verifiedTitle, verifiedArtist, it) }
      .sortedWith(
        compareByDescending<ScoredOfficialArtworkCandidate> { it.totalScore }
          .thenByDescending { it.titleSimilarity }
          .thenByDescending { it.artistSimilarity }
      )
      .firstOrNull()
      ?.candidate
  }

  suspend fun findAndDownloadOfficialCover(
    context: Context,
    song: Song,
    forceWhenArtworkExists: Boolean = false,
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

    // Step 1: Verify against lyrics (cached, embedded/.lrc, or LRCLIB) so we confirm the
    // real official title & artist before fetching cover artwork.
    val probeSong = buildVerificationProbeSong(song)
    val verifiedLyrics: LyricsResult = when {
      cachedLyrics != null &&
        (!cachedLyrics.rawLrc.isNullOrBlank() || !cachedLyrics.plain.isNullOrBlank() || !cachedLyrics.synced.isNullOrEmpty()) -> {
        // If local cache had generic artist, try LRCLIB to see if we get canonical official artist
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
            // If matched from an embedded/sibling file that lacked artist tags, enrich via LRCLIB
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
            // Also try original un-split song if probe altered title significantly
            val retryOutcome = if (probeSong != song) {
              LyricsMatcher.matchWithOutcome(song, context = context, api = lrcLibApi)
            } else {
              LyricsMatchOutcome.NoLyrics
            }
            when (retryOutcome) {
              is LyricsMatchOutcome.Verified -> retryOutcome.lyricsResult
              else -> return@withContext OfficialCoverLookupOutcome.NoLyricsVerified
            }
          }
        }
      }
    }

    val verifiedTitle = verifiedLyrics.matchedTitle
      ?.takeIf { it.isNotBlank() }
      ?: probeSong.title
    val verifiedArtist = verifiedLyrics.matchedArtist
      ?.takeIf { it.isNotBlank() && !LyricsMatcher.isGenericArtistName(it) }
      ?: probeSong.artist

    // Step 2: Query iTunes & Deezer official catalogs using the lyrics-verified title & artist.
    val queries = buildOfficialCatalogQueries(
      originalSong = song,
      verifiedTitle = verifiedTitle,
      verifiedArtist = verifiedArtist
    )
    if (queries.isEmpty()) {
      return@withContext OfficialCoverLookupOutcome.NoOfficialArtworkFound
    }

    val candidates = mutableListOf<OfficialArtworkCandidate>()
    var winner: OfficialArtworkCandidate? = null

    for (query in queries.take(3)) {
      coroutineScope {
        val itunesDeferred = async {
          runCatching { itunesApi.searchTracks(term = query, limit = 15) }
            .getOrNull()
            ?.results
            .orEmpty()
            .mapNotNull { track ->
              val art = upgradeItunesArtworkUrl(track.artworkUrl100)
              if (art.isBlank()) null
              else OfficialArtworkCandidate(
                title = track.trackName.orEmpty(),
                artist = track.artistName.orEmpty(),
                album = track.collectionName.orEmpty(),
                artworkUrl = art,
                durationSeconds = ((track.trackTimeMillis ?: 0L) / 1000L).coerceAtLeast(0L),
                provider = "iTunes"
              )
            }
        }
        val deezerDeferred = async {
          runCatching { deezerApi.searchTracks(query = query, limit = 15) }
            .getOrNull()
            ?.data
            .orEmpty()
            .mapNotNull { track ->
              val art = extractDeezerArtworkUrl(track)
              if (art.isBlank()) null
              else OfficialArtworkCandidate(
                title = track.title.orEmpty(),
                artist = track.artist?.name.orEmpty(),
                album = track.album?.title.orEmpty(),
                artworkUrl = art,
                durationSeconds = track.duration.coerceAtLeast(0L),
                provider = "Deezer"
              )
            }
        }
        candidates.addAll(itunesDeferred.await())
        candidates.addAll(deezerDeferred.await())
      }

      winner = selectBestCandidate(
        originalSong = song,
        verifiedTitle = verifiedTitle,
        verifiedArtist = verifiedArtist,
        candidates = candidates
      )
      if (winner != null) break
    }

    val selected = winner ?: return@withContext OfficialCoverLookupOutcome.NoOfficialArtworkFound

    // Step 3: Download the official cover photo cleanly into app internal storage.
    val localCoverUri = SongDownloader.cacheRemoteArtwork(
      context = context,
      songId = song.id,
      imageUrl = selected.artworkUrl
    ) ?: return@withContext OfficialCoverLookupOutcome.NoOfficialArtworkFound

    OfficialCoverLookupOutcome.Found(
      localArtworkUri = localCoverUri,
      remoteArtworkUrl = selected.artworkUrl,
      officialTitle = selected.title.ifBlank { verifiedTitle },
      officialArtist = selected.artist.ifBlank { verifiedArtist },
      officialAlbum = selected.album,
      lyricsResult = verifiedLyrics,
      provider = selected.provider
    )
  }
}
