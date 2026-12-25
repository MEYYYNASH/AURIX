package com.example.data

import com.example.model.AlbumInfo
import com.example.model.Song
import com.example.recommendation.TrackMetadataClassifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit

data class ArtistDiscographyRelease(
  val id: String,
  val title: String,
  val artist: String,
  val artworkUrl: String,
  val year: Int,
  val trackCount: Int,
  val isSingle: Boolean,
  val localAlbumId: String? = null,
  val itunesCollectionId: Long? = null,
  val tracks: List<Song> = emptyList()
)

data class ArtistPageUiState(
  val artistName: String = "",
  val avatarUrl: String = "",
  val localTracks: List<Song> = emptyList(),
  val topTracks: List<Song> = emptyList(),
  val albums: List<ArtistDiscographyRelease> = emptyList(),
  val singles: List<ArtistDiscographyRelease> = emptyList(),
  val similarArtists: List<String> = emptyList(),
  val totalPlayCount: Int = 0,
  val isLoadingOnline: Boolean = false,
  val selectedRelease: ArtistDiscographyRelease? = null,
  val selectedReleaseTracks: List<Song> = emptyList(),
  val isLoadingReleaseTracks: Boolean = false
)

object ArtistPageRepository {
  private val httpClient = OkHttpClient.Builder()
    .connectTimeout(10, TimeUnit.SECONDS)
    .readTimeout(15, TimeUnit.SECONDS)
    .followRedirects(true)
    .build()

  fun normalizeArtistKey(raw: String): String {
    return raw.trim()
      .lowercase(Locale.US)
      .replace(Regex("""\s+(feat\.|ft\.|featuring|&|,|x)\s+.*$"""), "")
      .replace(Regex("""\s+"""), " ")
      .trim()
  }

  fun matchesArtist(candidateArtist: String, targetArtist: String): Boolean {
    val normTarget = normalizeArtistKey(targetArtist)
    if (normTarget.isBlank()) return false
    val normCandidate = normalizeArtistKey(candidateArtist)
    if (normCandidate == normTarget) return true
    val lowerFull = candidateArtist.lowercase(Locale.US)
    return lowerFull.contains(normTarget) && (
      lowerFull.startsWith(normTarget) ||
        lowerFull.contains(", $normTarget") ||
        lowerFull.contains("& $normTarget") ||
        lowerFull.contains("feat. $normTarget") ||
        lowerFull.contains("ft. $normTarget")
      )
  }

  fun buildLocalSnapshot(
    artistName: String,
    allLibrarySongs: List<Song>,
    localAlbums: List<AlbumInfo>,
    playCountBySongId: Map<String, Int>
  ): ArtistPageUiState {
    val matchingSongs = allLibrarySongs
      .filter { matchesArtist(it.artist, artistName) }
      .distinctBy { it.id }
      .sortedWith(
        compareByDescending<Song> { playCountBySongId[it.id] ?: 0 }
          .thenByDescending { it.isFavorite }
          .thenBy { it.title.lowercase(Locale.US) }
      )

    val matchingLocalAlbums = localAlbums
      .filter { album ->
        matchesArtist(album.artist, artistName) ||
          album.tracks.any { matchesArtist(it.artist, artistName) }
      }
      .map { album ->
        val trackCount = album.tracks.size
        ArtistDiscographyRelease(
          id = "local_${album.albumId}",
          title = album.title,
          artist = album.artist,
          artworkUrl = album.coverUrl.orEmpty(),
          year = album.year.toIntOrNull() ?: 0,
          trackCount = trackCount,
          isSingle = trackCount <= 3,
          localAlbumId = album.albumId,
          tracks = album.tracks
        )
      }

    // Group loose local tracks that have album tags into synthetic releases if not already in localAlbums
    val existingAlbumTitles = matchingLocalAlbums.map { it.title.lowercase(Locale.US) }.toSet()
    val groupedTagReleases = matchingSongs
      .filter { it.album.isNotBlank() && it.album.lowercase(Locale.US) !in existingAlbumTitles }
      .groupBy { it.album.trim() }
      .map { (albumTitle, songs) ->
        ArtistDiscographyRelease(
          id = "tag_${albumTitle.lowercase(Locale.US).hashCode()}",
          title = albumTitle,
          artist = artistName,
          artworkUrl = songs.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl.orEmpty(),
          year = songs.maxOfOrNull { it.year.toIntOrNull() ?: 0 } ?: 0,
          trackCount = songs.size,
          isSingle = songs.size <= 3,
          tracks = songs
        )
      }

    val allReleases = (matchingLocalAlbums + groupedTagReleases)
      .sortedWith(compareByDescending<ArtistDiscographyRelease> { it.year }.thenByDescending { it.trackCount })

    val targetGenres = matchingSongs.mapNotNull { it.genre.takeIf(String::isNotBlank) }.toSet()
    val similar = allLibrarySongs
      .asSequence()
      .filter { !matchesArtist(it.artist, artistName) && it.artist.isNotBlank() && !it.artist.equals("Unknown Artist", true) }
      .groupBy { it.artist.trim() }
      .entries
      .sortedWith(
        compareByDescending<Map.Entry<String, List<Song>>> { entry ->
          if (targetGenres.isEmpty()) 0 else entry.value.count { it.genre in targetGenres }
        }.thenByDescending { it.value.size }
      )
      .map { it.key }
      .distinctBy { normalizeArtistKey(it) }
      .take(10)

    val avatar = matchingSongs.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
      ?: allReleases.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
      ?: ""

    val totalPlays = matchingSongs.sumOf { playCountBySongId[it.id] ?: 0 }

    return ArtistPageUiState(
      artistName = artistName.trim(),
      avatarUrl = avatar,
      localTracks = matchingSongs,
      topTracks = matchingSongs.take(10),
      albums = allReleases.filter { !it.isSingle },
      singles = allReleases.filter { it.isSingle },
      similarArtists = similar,
      totalPlayCount = totalPlays,
      isLoadingOnline = true
    )
  }

  suspend fun enrichOnlineCatalog(
    base: ArtistPageUiState
  ): ArtistPageUiState = withContext(Dispatchers.IO) {
    val query = base.artistName.trim()
    if (query.isBlank() || query.equals("Unknown Artist", ignoreCase = true)) {
      return@withContext base.copy(isLoadingOnline = false)
    }

    coroutineScope {
      val albumsDeferred = async { fetchItunesAlbums(query) }
      val tracksDeferred = async { fetchItunesTopTracks(query) }
      val ytDeferred = async {
        runCatching { YoutubeExtractor.searchSongs("$query official audio", limit = 8) }.getOrDefault(emptyList())
      }

      val onlineReleases = albumsDeferred.await()
      val itunesTracks = tracksDeferred.await()
      val ytTracks = ytDeferred.await()

      // Merge top tracks: local favorites/most-played + YouTube full-playable + iTunes catalog
      val seenKeys = mutableSetOf<String>()
      val mergedTop = mutableListOf<Song>()

      fun addUnique(song: Song) {
        val key = "${song.title.lowercase(Locale.US).replace(Regex("""[^a-z0-9]"""), "")}_${normalizeArtistKey(song.artist)}"
        if (key.isNotBlank() && seenKeys.add(key)) {
          mergedTop.add(song)
        }
      }

      base.localTracks.take(5).forEach(::addUnique)
      ytTracks.forEach { item ->
        val cleaned = TrackMetadataClassifier.enrich(
          Song(
            id = "yt_${item.videoId}",
            title = item.rawTitle,
            artist = item.author.ifBlank { query },
            artworkUrl = item.thumbnailUrl,
            durationSeconds = item.durationSeconds.coerceAtLeast(30L),
            streamUrl = "https://www.youtube.com/watch?v=${item.videoId}",
            source = "YouTube",
            fullDurationSeconds = item.durationSeconds.coerceAtLeast(30L)
          )
        )
        addUnique(cleaned)
      }
      itunesTracks.forEach(::addUnique)

      // Merge discography albums & singles (keeping local releases first, deduping by title)
      val existingTitles = (base.albums + base.singles)
        .map { it.title.lowercase(Locale.US).replace(Regex("""\s*\(.*?\)\s*"""), "").trim() }
        .toMutableSet()

      val extraAlbums = mutableListOf<ArtistDiscographyRelease>()
      val extraSingles = mutableListOf<ArtistDiscographyRelease>()
      for (rel in onlineReleases) {
        val normTitle = rel.title.lowercase(Locale.US).replace(Regex("""\s*\(.*?\)\s*"""), "").trim()
        if (normTitle.isBlank() || !existingTitles.add(normTitle)) continue
        if (rel.isSingle) extraSingles.add(rel) else extraAlbums.add(rel)
      }

      val finalAvatar = base.avatarUrl.ifBlank {
        onlineReleases.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
          ?: mergedTop.firstOrNull { it.artworkUrl.isNotBlank() }?.artworkUrl
          ?: ""
      }

      base.copy(
        avatarUrl = finalAvatar,
        topTracks = mergedTop.take(15),
        albums = (base.albums + extraAlbums).sortedByDescending { it.year },
        singles = (base.singles + extraSingles).sortedByDescending { it.year },
        isLoadingOnline = false
      )
    }
  }

  suspend fun fetchReleaseTracks(collectionId: Long): List<Song> = withContext(Dispatchers.IO) {
    runCatching {
      val url = "https://itunes.apple.com/lookup?id=$collectionId&entity=song&limit=100"
      val req = Request.Builder().url(url).header("User-Agent", "AURIX-Android").build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use emptyList()
        val body = resp.body?.string().orEmpty()
        val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
        val songs = mutableListOf<Song>()
        for (i in 0 until results.length()) {
          val obj = results.optJSONObject(i) ?: continue
          if (obj.optString("wrapperType") != "track") continue
          val trackId = obj.optLong("trackId", 0L)
          val title = obj.optString("trackName").trim()
          val artist = obj.optString("artistName").trim()
          if (title.isBlank()) continue
          val durSec = (obj.optLong("trackTimeMillis", 0L) / 1000L).coerceAtLeast(30L)
          val artwork = obj.optString("artworkUrl100").replace("100x100bb", "600x600bb")
          val previewUrl = obj.optString("previewUrl").trim()
          val albumName = obj.optString("collectionName").trim()
          val trackNumber = obj.optInt("trackNumber", 0)
          val releaseYear = obj.optString("releaseDate").take(4).toIntOrNull() ?: 0
          songs.add(
            TrackMetadataClassifier.enrich(
              Song(
                id = "itunes_rel_${collectionId}_${if (trackId > 0L) trackId else i}",
                title = title,
                artist = artist,
                artworkUrl = artwork,
                durationSeconds = durSec,
                streamUrl = previewUrl,
                source = "Discography",
                album = albumName,
                trackNumber = trackNumber,
                year = if (releaseYear > 0) releaseYear.toString() else "",
                fullDurationSeconds = durSec
              )
            )
          )
        }
        songs
      }
    }.getOrDefault(emptyList())
  }

  private fun fetchItunesAlbums(artistName: String): List<ArtistDiscographyRelease> {
    return runCatching {
      val encoded = URLEncoder.encode(artistName, "UTF-8")
      val url = "https://itunes.apple.com/search?term=$encoded&entity=album&attribute=artistTerm&limit=25"
      val req = Request.Builder().url(url).header("User-Agent", "AURIX-Android").build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use emptyList()
        val body = resp.body?.string().orEmpty()
        val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
        val out = mutableListOf<ArtistDiscographyRelease>()
        for (i in 0 until results.length()) {
          val obj = results.optJSONObject(i) ?: continue
          val colArtist = obj.optString("artistName").trim()
          if (!matchesArtist(colArtist, artistName)) continue
          val colId = obj.optLong("collectionId", 0L)
          val title = obj.optString("collectionName").trim()
          if (title.isBlank() || colId <= 0L) continue
          val trackCount = obj.optInt("trackCount", 1).coerceAtLeast(1)
          val year = obj.optString("releaseDate").take(4).toIntOrNull() ?: 0
          val artwork = obj.optString("artworkUrl100").replace("100x100bb", "600x600bb")
          val isSingle = trackCount <= 3 || title.contains(" - Single", ignoreCase = true) || title.contains(" - EP", ignoreCase = true)
          out.add(
            ArtistDiscographyRelease(
              id = "itunes_alb_$colId",
              title = title.removeSuffix(" - Single").removeSuffix(" - EP").trim(),
              artist = colArtist,
              artworkUrl = artwork,
              year = year,
              trackCount = trackCount,
              isSingle = isSingle,
              itunesCollectionId = colId
            )
          )
        }
        out.distinctBy { it.itunesCollectionId }
      }
    }.getOrDefault(emptyList())
  }

  private fun fetchItunesTopTracks(artistName: String): List<Song> {
    return runCatching {
      val encoded = URLEncoder.encode(artistName, "UTF-8")
      val url = "https://itunes.apple.com/search?term=$encoded&entity=song&attribute=artistTerm&limit=15"
      val req = Request.Builder().url(url).header("User-Agent", "AURIX-Android").build()
      httpClient.newCall(req).execute().use { resp ->
        if (!resp.isSuccessful) return@use emptyList()
        val body = resp.body?.string().orEmpty()
        val results = JSONObject(body).optJSONArray("results") ?: return@use emptyList()
        val out = mutableListOf<Song>()
        for (i in 0 until results.length()) {
          val obj = results.optJSONObject(i) ?: continue
          val trackArtist = obj.optString("artistName").trim()
          if (!matchesArtist(trackArtist, artistName)) continue
          val trackId = obj.optLong("trackId", 0L)
          val title = obj.optString("trackName").trim()
          if (title.isBlank()) continue
          val durSec = (obj.optLong("trackTimeMillis", 0L) / 1000L).coerceAtLeast(30L)
          val artwork = obj.optString("artworkUrl100").replace("100x100bb", "600x600bb")
          val previewUrl = obj.optString("previewUrl").trim()
          val album = obj.optString("collectionName").trim()
          val year = obj.optString("releaseDate").take(4).toIntOrNull() ?: 0
          out.add(
            TrackMetadataClassifier.enrich(
              Song(
                id = "itunes_top_${if (trackId > 0L) trackId else i}",
                title = title,
                artist = trackArtist,
                artworkUrl = artwork,
                durationSeconds = durSec,
                streamUrl = previewUrl,
                source = "Catalog",
                album = album,
                year = if (year > 0) year.toString() else "",
                fullDurationSeconds = durSec
              )
            )
          )
        }
        out
      }
    }.getOrDefault(emptyList())
  }
}
