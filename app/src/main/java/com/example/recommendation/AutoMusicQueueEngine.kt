package com.example.recommendation

import com.example.model.Song
import java.util.Locale
import kotlin.math.abs

/**
 * Result of building or extending an Auto Music continuous queue.
 */
data class AutoMusicQueuePlan(
  val addedTracks: List<Song>,
  val reasonSummary: String,
  val needsOnlineDiscovery: Boolean
)

/**
 * Intelligent Auto Music continuous playback engine:
 * 1. Automatically picks the next song when a track finishes or queue nears its end.
 * 2. Discovers similar songs using artist, genre, mood, energy, BPM, and play-history affinity.
 * 3. Strictly avoids repeating recently played tracks (by ID and normalized title+artist key).
 * 4. Generates a continuous, balanced queue with artist spacing so playback never stalls.
 */
object AutoMusicQueueEngine {

  private val titleNoiseRegex = Regex(
    "\\s*[(\\[](official|audio|video|lyrics?|lyric video|mv|hd|4k|hq|visualizer|sped up|slowed|reverb|feat\\.?[^)\\]]*)[)\\]]",
    RegexOption.IGNORE_CASE
  )
  private val nonAlphaNumRegex = Regex("[^\\p{L}\\p{Nd}]+")

  fun trackSignature(song: Song): String {
    val cleanTitle = titleNoiseRegex.replace(song.title, "")
      .lowercase(Locale.ROOT)
      .replace(nonAlphaNumRegex, " ")
      .trim()
    val primaryArtist = primaryArtistKey(song.artist)
    return "$cleanTitle::$primaryArtist"
  }

  fun primaryArtistKey(artist: String): String {
    return artist
      .split(",", "&", "feat.", "ft.", "featuring", " x ", " X ", "/")
      .firstOrNull()
      .orEmpty()
      .lowercase(Locale.ROOT)
      .replace(nonAlphaNumRegex, " ")
      .trim()
  }

  fun generateContinuousQueue(
    seedSong: Song?,
    currentQueue: List<Song>,
    candidatePool: List<Song>,
    recentTrackIds: Collection<String>,
    recentSongs: List<Song>,
    favoriteIds: Set<String>,
    desiredAdditions: Int = 8
  ): AutoMusicQueuePlan {
    if (desiredAdditions <= 0) {
      return AutoMusicQueuePlan(emptyList(), "Queue ready", false)
    }

    val enrichedSeed = seedSong?.let { TrackMetadataClassifier.enrich(it) }
    val blockedIds = HashSet<String>(recentTrackIds.size + currentQueue.size + 4).apply {
      addAll(recentTrackIds)
      currentQueue.forEach { add(it.id) }
      seedSong?.let { add(it.id) }
    }
    val blockedSignatures = HashSet<String>(recentSongs.size + currentQueue.size + 4).apply {
      recentSongs.take(30).forEach { add(trackSignature(it)) }
      currentQueue.forEach { add(trackSignature(it)) }
      seedSong?.let { add(trackSignature(it)) }
    }

    // Build taste profile from recent listening history
    val artistAffinity = HashMap<String, Float>()
    val genreAffinity = HashMap<String, Float>()
    val moodAffinity = HashMap<String, Float>()
    recentSongs.take(20).forEachIndexed { idx, recent ->
      val decay = (1f - idx * 0.035f).coerceAtLeast(0.25f)
      val enriched = TrackMetadataClassifier.enrich(recent)
      val aKey = primaryArtistKey(enriched.artist)
      if (aKey.isNotBlank()) artistAffinity[aKey] = (artistAffinity[aKey] ?: 0f) + decay
      if (enriched.genre.isNotBlank()) {
        val gKey = enriched.genre.lowercase(Locale.ROOT)
        genreAffinity[gKey] = (genreAffinity[gKey] ?: 0f) + decay
      }
      if (enriched.mood.isNotBlank()) {
        val mKey = enriched.mood.lowercase(Locale.ROOT)
        moodAffinity[mKey] = (moodAffinity[mKey] ?: 0f) + decay
      }
    }

    val uniqueCandidates = candidatePool
      .asSequence()
      .filter { it.streamUrl.isNotBlank() }
      .filter { it.id !in blockedIds }
      .distinctBy { it.id }
      .filter { trackSignature(it) !in blockedSignatures }
      .toList()

    if (uniqueCandidates.isEmpty()) {
      return AutoMusicQueuePlan(
        addedTracks = emptyList(),
        reasonSummary = "Discovering fresh similar tracks online…",
        needsOnlineDiscovery = true
      )
    }

    val seedArtist = enrichedSeed?.let { primaryArtistKey(it.artist) }.orEmpty()
    val seedGenre = enrichedSeed?.genre?.lowercase(Locale.ROOT).orEmpty()
    val seedMood = enrichedSeed?.mood?.lowercase(Locale.ROOT).orEmpty()
    val seedBpm = enrichedSeed?.bpm ?: 0
    val seedEnergy = enrichedSeed?.energy ?: 0.5f

    val scored = uniqueCandidates.map { raw ->
      val song = TrackMetadataClassifier.enrich(raw)
      var score = 0f

      val candArtist = primaryArtistKey(song.artist)
      val candGenre = song.genre.lowercase(Locale.ROOT)
      val candMood = song.mood.lowercase(Locale.ROOT)

      if (seedArtist.isNotBlank() && candArtist == seedArtist) score += 2.6f
      if (seedGenre.isNotBlank() && candGenre == seedGenre) score += 2.2f
      if (seedMood.isNotBlank() && candMood == seedMood) score += 1.8f

      if (enrichedSeed != null) {
        val energyDiff = abs(song.energy - seedEnergy)
        score += (1f - energyDiff).coerceIn(0f, 1f) * 1.4f
        if (seedBpm > 0 && song.bpm > 0) {
          val bpmDiff = abs(song.bpm - seedBpm)
          score += (1f - (bpmDiff / 45f)).coerceIn(0f, 1f) * 1.2f
        }
        if (song.language == enrichedSeed.language) score += 0.55f
      }

      // Listening history affinity
      if (candArtist.isNotBlank()) score += (artistAffinity[candArtist] ?: 0f).coerceAtMost(3f) * 0.7f
      if (candGenre.isNotBlank()) score += (genreAffinity[candGenre] ?: 0f).coerceAtMost(3f) * 0.5f
      if (candMood.isNotBlank()) score += (moodAffinity[candMood] ?: 0f).coerceAtMost(3f) * 0.4f

      // Subtle favorites & novelty boost
      if (song.id in favoriteIds) score += 0.65f
      if (song.artworkUrl.isNotBlank()) score += 0.15f

      song to score
    }.sortedByDescending { it.second }

    // Pick with artist-spacing so the same artist doesn't dominate back-to-back slots
    val chosen = ArrayList<Song>(desiredAdditions)
    val chosenSignatures = HashSet<String>(desiredAdditions * 2)
    val artistCounts = HashMap<String, Int>()
    var lastArtist = seedArtist

    val remaining = scored.toMutableList()
    while (chosen.size < desiredAdditions && remaining.isNotEmpty()) {
      val bestIdx = remaining.indices.firstOrNull { idx ->
        val cand = remaining[idx].first
        val sig = trackSignature(cand)
        if (sig in chosenSignatures) return@firstOrNull false
        val aKey = primaryArtistKey(cand.artist)
        val count = artistCounts[aKey] ?: 0
        aKey != lastArtist && count < 2
      } ?: remaining.indices.firstOrNull { idx ->
        trackSignature(remaining[idx].first) !in chosenSignatures
      } ?: break

      val picked = remaining.removeAt(bestIdx).first
      chosen.add(picked)
      chosenSignatures.add(trackSignature(picked))
      val aKey = primaryArtistKey(picked.artist)
      if (aKey.isNotBlank()) {
        artistCounts[aKey] = (artistCounts[aKey] ?: 0) + 1
        lastArtist = aKey
      }
    }

    val reason = when {
      enrichedSeed != null && chosen.isNotEmpty() -> {
        val vibeLabel = enrichedSeed.genre.ifBlank { enrichedSeed.mood.ifBlank { "Similar vibe" } }
        "Added ${chosen.size} similar $vibeLabel tracks · No repeats"
      }
      chosen.isNotEmpty() -> "Queued ${chosen.size} fresh tracks for continuous playback"
      else -> "Discovering fresh tracks online…"
    }

    return AutoMusicQueuePlan(
      addedTracks = chosen,
      reasonSummary = reason,
      needsOnlineDiscovery = chosen.size < (desiredAdditions / 2).coerceAtLeast(3)
    )
  }

  fun pickNextTrack(
    currentSong: Song?,
    currentQueue: List<Song>,
    candidatePool: List<Song>,
    recentTrackIds: Collection<String>,
    recentSongs: List<Song>,
    favoriteIds: Set<String>
  ): Song? {
    return generateContinuousQueue(
      seedSong = currentSong,
      currentQueue = currentQueue,
      candidatePool = candidatePool,
      recentTrackIds = recentTrackIds,
      recentSongs = recentSongs,
      favoriteIds = favoriteIds,
      desiredAdditions = 1
    ).addedTracks.firstOrNull()
  }

  fun buildOnlineDiscoveryQuery(seedSong: Song?, recentSongs: List<Song>): String {
    val enriched = seedSong?.let { TrackMetadataClassifier.enrich(it) }
    val artist = enriched?.artist
      ?.split(",", "&", "feat.", "ft.")
      ?.firstOrNull()
      ?.trim()
      .orEmpty()
    val genre = enriched?.genre?.trim().orEmpty()
    val mood = enriched?.mood?.trim().orEmpty()

    return when {
      artist.isNotBlank() && !artist.equals("Unknown Artist", ignoreCase = true) && genre.isNotBlank() ->
        "$artist $genre similar songs official audio"
      artist.isNotBlank() && !artist.equals("Unknown Artist", ignoreCase = true) ->
        "$artist similar songs mix audio"
      genre.isNotBlank() ->
        "trending $genre $mood music official audio".trim()
      recentSongs.isNotEmpty() -> {
        val recentArtist = recentSongs.first().artist.split(",").firstOrNull()?.trim().orEmpty()
        if (recentArtist.isNotBlank()) "$recentArtist radio similar songs audio"
        else "trending pop chill music official audio"
      }
      else -> "trending music hits official audio"
    }
  }
}
