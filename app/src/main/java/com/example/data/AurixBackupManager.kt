package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class AurixBackupSummary(
  val favoritesCount: Int,
  val albumsCount: Int,
  val albumTracksCount: Int,
  val customLyricsCount: Int,
  val historyCount: Int,
  val settingsRestored: Boolean
)

/**
 * Zero-permission Storage Access Framework (SAF) Backup & Restore engine for AURIX.
 * Serializes user favorites, custom albums & tracks, custom synced lyrics, lyric offsets,
 * play history, and appearance/audio preferences into a portable `.aurix` JSON archive.
 */
object AurixBackupManager {
  private const val BACKUP_SCHEMA_VERSION = 1

  suspend fun exportToUri(
    context: Context,
    uri: Uri,
    dao: AurixDao,
    prefs: PreferencesManager
  ): AurixBackupSummary = withContext(Dispatchers.IO) {
    val favorites = dao.getFavorites().first()
    val customAlbums = dao.observeCustomAlbums().first()
    val albumTracks = dao.observeAllAlbumTracks().first()
    val customLyrics = dao.observeAllCustomLyrics().first()
    val lyricOffsets = dao.getAllLyricOffsets()
    val history = dao.getPlayHistory().first()

    val root = JSONObject().apply {
      put("format", "AURIX_BACKUP")
      put("schemaVersion", BACKUP_SCHEMA_VERSION)
      put("exportedAtMs", System.currentTimeMillis())

      put("settings", JSONObject().apply {
        put("themeMode", prefs.themeMode.first())
        put("accentColor", prefs.accentColor.first())
        put("dynamicAlbumTheme", prefs.dynamicAlbumTheme.first())
        put("language", prefs.language.first())
        put("dynamicBg", prefs.dynamicBg.first())
        put("dynamicBgDim", prefs.dynamicBgDim.first().toDouble())
        put("dynamicBgGlass", prefs.dynamicBgGlass.first().toDouble())
        put("dynamicBgBlur", prefs.dynamicBgBlur.first().toDouble())
        put("reducedMotion", prefs.reducedMotion.first())
        put("performanceMode", prefs.performanceMode.first())
        put("navGlassBlur", prefs.navGlassBlur.first().toDouble())
        put("glassSurfaceOpacity", prefs.glassSurfaceOpacity.first().toDouble())
        put("glassStyle", prefs.glassStyle.first())
        put("glassTint", prefs.glassTint.first())
        put("playerSkin", prefs.playerSkin.first())
        put("eqEnabled", prefs.eqEnabled.first())
        put("eqPreset", prefs.eqPreset.first())
        put("eqBands", prefs.eqBands.first().joinToString(","))
        put("eqBassBoost", prefs.eqBassBoost.first())
        put("eqVirtualizer", prefs.eqVirtualizer.first())
        put("crossfadeSeconds", prefs.crossfadeSeconds.first())
        put("crossfadeManualSkip", prefs.crossfadeManualSkip.first())
        put("loudnessNormEnabled", prefs.loudnessNormEnabled.first())
        put("replayGainMode", prefs.replayGainMode.first())
        put("replayGainPreampDb", prefs.replayGainPreampDb.first().toDouble())
        put("replayGainPreventClipping", prefs.replayGainPreventClipping.first())
        put("gaplessPlaybackEnabled", prefs.gaplessPlaybackEnabled.first())
        put("skipSilenceEnabled", prefs.skipSilenceEnabled.first())
        put("customSmartRulesJson", prefs.customSmartRulesJson.first())
        put("sleepTimerFadeOut", prefs.sleepTimerFadeOut.first())
        put("khmerLyricsFont", prefs.khmerLyricsFont.first())
        put("lyricsAnim", prefs.lyricsAnim.first())
        put("nowPlayingVisualizerEnabled", prefs.nowPlayingVisualizerEnabled.first())
        put("autoCleanYoutubeTitles", prefs.autoCleanYoutubeTitles.first())
      })

      put("favorites", JSONArray().apply {
        favorites.forEach { fav ->
          put(JSONObject().apply {
            put("id", fav.id)
            put("title", fav.title)
            put("artist", fav.artist)
            put("artworkUrl", fav.artworkUrl)
            put("durationSeconds", fav.durationSeconds)
            put("streamUrl", fav.streamUrl)
            put("source", fav.source)
            put("timestamp", fav.timestamp)
          })
        }
      })

      put("customAlbums", JSONArray().apply {
        customAlbums.forEach { album ->
          put(JSONObject().apply {
            put("albumId", album.albumId)
            put("title", album.title)
            put("artist", album.artist)
            put("year", album.year)
            put("createdAt", album.createdAt)
          })
        }
      })

      put("albumTracks", JSONArray().apply {
        albumTracks.forEach { tr ->
          put(JSONObject().apply {
            put("albumId", tr.albumId)
            put("songId", tr.songId)
            put("title", tr.title)
            put("artist", tr.artist)
            put("artworkUrl", tr.artworkUrl)
            put("durationSeconds", tr.durationSeconds)
            put("streamUrl", tr.streamUrl)
            put("source", tr.source)
            put("genre", tr.genre)
            put("bpm", tr.bpm)
            put("mood", tr.mood)
            put("albumName", tr.albumName)
            put("trackNumber", tr.trackNumber)
            put("year", tr.year)
            put("addedAt", tr.addedAt)
          })
        }
      })

      put("customLyrics", JSONArray().apply {
        customLyrics.forEach { lyr ->
          put(JSONObject().apply {
            put("songId", lyr.songId)
            put("lrcText", lyr.lrcText)
            put("source", lyr.source)
            put("title", lyr.title)
            put("artist", lyr.artist)
            put("updatedAt", lyr.updatedAt)
          })
        }
      })

      put("lyricOffsets", JSONArray().apply {
        lyricOffsets.forEach { off ->
          put(JSONObject().apply {
            put("songId", off.songId)
            put("offsetMs", off.offsetMs)
          })
        }
      })

      put("playHistory", JSONArray().apply {
        history.take(50).forEach { h ->
          put(JSONObject().apply {
            put("songId", h.songId)
            put("title", h.title)
            put("artist", h.artist)
            put("artworkUrl", h.artworkUrl)
            put("durationSeconds", h.durationSeconds)
            put("streamUrl", h.streamUrl)
            put("source", h.source)
            put("playedAt", h.playedAt)
          })
        }
      })
    }

    val bytes = root.toString(2).toByteArray(Charsets.UTF_8)
    context.contentResolver.openOutputStream(uri)?.use { out ->
      out.write(bytes)
      out.flush()
    } ?: error("Unable to open destination file for backup")

    AurixBackupSummary(
      favoritesCount = favorites.size,
      albumsCount = customAlbums.size,
      albumTracksCount = albumTracks.size,
      customLyricsCount = customLyrics.size,
      historyCount = history.size,
      settingsRestored = true
    )
  }

  suspend fun importFromUri(
    context: Context,
    uri: Uri,
    dao: AurixDao,
    prefs: PreferencesManager
  ): AurixBackupSummary = withContext(Dispatchers.IO) {
    val raw = context.contentResolver.openInputStream(uri)?.use { input ->
      input.bufferedReader(Charsets.UTF_8).readText()
    } ?: error("Unable to read backup file")

    val root = JSONObject(raw)
    if (root.optString("format") != "AURIX_BACKUP") {
      error("Invalid AURIX backup file")
    }

    var favCount = 0
    root.optJSONArray("favorites")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val id = obj.optString("id").trim()
        if (id.isEmpty()) continue
        dao.insertFavorite(
          FavoriteSongEntity(
            id = id,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            artworkUrl = obj.optString("artworkUrl"),
            durationSeconds = obj.optLong("durationSeconds", 0L),
            streamUrl = obj.optString("streamUrl"),
            source = obj.optString("source", "YouTube"),
            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
          )
        )
        favCount++
      }
    }

    var albumsCount = 0
    root.optJSONArray("customAlbums")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val albumId = obj.optString("albumId").trim()
        if (albumId.isEmpty()) continue
        dao.unmarkAlbumDeleted(albumId)
        dao.upsertCustomAlbum(
          CustomAlbumEntity(
            albumId = albumId,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            year = obj.optString("year"),
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
          )
        )
        albumsCount++
      }
    }

    val importedAlbumTracks = mutableListOf<AlbumTrackEntity>()
    root.optJSONArray("albumTracks")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val albumId = obj.optString("albumId").trim()
        val songId = obj.optString("songId").trim()
        if (albumId.isEmpty() || songId.isEmpty()) continue
        importedAlbumTracks.add(
          AlbumTrackEntity(
            albumId = albumId,
            songId = songId,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            artworkUrl = obj.optString("artworkUrl"),
            durationSeconds = obj.optLong("durationSeconds", 0L),
            streamUrl = obj.optString("streamUrl"),
            source = obj.optString("source", "YouTube"),
            genre = obj.optString("genre"),
            bpm = obj.optInt("bpm", 0),
            mood = obj.optString("mood"),
            albumName = obj.optString("albumName"),
            trackNumber = obj.optInt("trackNumber", 0),
            year = obj.optString("year"),
            addedAt = obj.optLong("addedAt", System.currentTimeMillis())
          )
        )
      }
    }
    if (importedAlbumTracks.isNotEmpty()) {
      dao.insertAlbumTracks(importedAlbumTracks)
    }

    var lyricsCount = 0
    root.optJSONArray("customLyrics")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val songId = obj.optString("songId").trim()
        val lrcText = obj.optString("lrcText")
        if (songId.isEmpty() || lrcText.isBlank()) continue
        dao.upsertCustomLyrics(
          CustomLyricsEntity(
            songId = songId,
            lrcText = lrcText,
            source = obj.optString("source", "custom"),
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
          )
        )
        lyricsCount++
      }
    }

    root.optJSONArray("lyricOffsets")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val songId = obj.optString("songId").trim()
        if (songId.isEmpty()) continue
        dao.saveLyricOffset(
          LyricOffsetEntity(
            songId = songId,
            offsetMs = obj.optLong("offsetMs", 0L)
          )
        )
      }
    }

    var historyCount = 0
    root.optJSONArray("playHistory")?.let { arr ->
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        val songId = obj.optString("songId").trim()
        if (songId.isEmpty()) continue
        dao.recordPlay(
          PlayHistoryEntity(
            songId = songId,
            title = obj.optString("title"),
            artist = obj.optString("artist"),
            artworkUrl = obj.optString("artworkUrl"),
            durationSeconds = obj.optLong("durationSeconds", 0L),
            streamUrl = obj.optString("streamUrl"),
            source = obj.optString("source", "YouTube"),
            playedAt = obj.optLong("playedAt", System.currentTimeMillis())
          )
        )
        historyCount++
      }
    }

    var restoredSettings = false
    root.optJSONObject("settings")?.let { s ->
      if (s.has("themeMode")) prefs.setThemeMode(s.optString("themeMode", "system"))
      if (s.has("accentColor")) prefs.setAccentColor(s.optString("accentColor", "#007AFF"))
      if (s.has("dynamicAlbumTheme")) prefs.setDynamicAlbumTheme(s.optBoolean("dynamicAlbumTheme", true))
      if (s.has("language")) prefs.setLanguage(s.optString("language", "en"))
      if (s.has("dynamicBg")) prefs.setDynamicBg(s.optBoolean("dynamicBg", true))
      if (s.has("dynamicBgDim")) prefs.setDynamicBgDim(s.optDouble("dynamicBgDim", PreferencesManager.DEFAULT_DYNAMIC_BG_DIM.toDouble()).toFloat())
      if (s.has("dynamicBgGlass")) prefs.setDynamicBgGlass(s.optDouble("dynamicBgGlass", PreferencesManager.DEFAULT_DYNAMIC_BG_GLASS.toDouble()).toFloat())
      if (s.has("dynamicBgBlur")) prefs.setDynamicBgBlur(s.optDouble("dynamicBgBlur", PreferencesManager.DEFAULT_DYNAMIC_BG_BLUR.toDouble()).toFloat())
      if (s.has("reducedMotion")) prefs.setReducedMotion(s.optBoolean("reducedMotion", false))
      if (s.has("performanceMode")) prefs.setPerformanceMode(s.optBoolean("performanceMode", false))
      if (s.has("navGlassBlur")) prefs.setNavGlassBlur(s.optDouble("navGlassBlur", PreferencesManager.DEFAULT_GLASS_BLUR_DP.toDouble()).toFloat())
      if (s.has("glassSurfaceOpacity")) prefs.setGlassSurfaceOpacity(s.optDouble("glassSurfaceOpacity", PreferencesManager.DEFAULT_GLASS_SURFACE_OPACITY.toDouble()).toFloat())
      if (s.has("glassStyle")) prefs.setGlassStyle(s.optString("glassStyle", PreferencesManager.DEFAULT_GLASS_STYLE))
      if (s.has("glassTint")) prefs.setGlassTint(s.optString("glassTint", PreferencesManager.DEFAULT_GLASS_TINT))
      if (s.has("playerSkin")) prefs.setPlayerSkin(s.optString("playerSkin", "pop"))
      if (s.has("eqEnabled") || s.has("eqPreset") || s.has("eqBassBoost") || s.has("eqVirtualizer")) {
        val restoredBands = s.optString("eqBands", "")
          .split(",")
          .mapNotNull { it.trim().toIntOrNull() }
        prefs.saveEqualizerSettings(
          enabled = s.optBoolean("eqEnabled", false),
          presetId = s.optString("eqPreset", "flat"),
          bandsMb = restoredBands,
          bassBoostStrength = s.optInt("eqBassBoost", 0),
          virtualizerStrength = s.optInt("eqVirtualizer", 0)
        )
      }
      if (s.has("crossfadeSeconds") || s.has("crossfadeManualSkip")) {
        prefs.saveCrossfadeSettings(
          durationSeconds = s.optInt("crossfadeSeconds", 0),
          fadeOnManualSkip = s.optBoolean("crossfadeManualSkip", true)
        )
      }
      if (s.has("loudnessNormEnabled")) prefs.setLoudnessNormEnabled(s.optBoolean("loudnessNormEnabled", false))
      if (s.has("replayGainMode")) prefs.setReplayGainMode(s.optString("replayGainMode", "off"))
      if (s.has("replayGainPreampDb")) prefs.setReplayGainPreampDb(s.optDouble("replayGainPreampDb", 0.0).toFloat())
      if (s.has("replayGainPreventClipping")) prefs.setReplayGainPreventClipping(s.optBoolean("replayGainPreventClipping", true))
      if (s.has("gaplessPlaybackEnabled")) prefs.setGaplessPlaybackEnabled(s.optBoolean("gaplessPlaybackEnabled", true))
      if (s.has("skipSilenceEnabled")) prefs.setSkipSilenceEnabled(s.optBoolean("skipSilenceEnabled", false))
      if (s.has("customSmartRulesJson")) prefs.setCustomSmartRulesJson(s.optString("customSmartRulesJson", ""))
      if (s.has("sleepTimerFadeOut")) prefs.setSleepTimerFadeOut(s.optBoolean("sleepTimerFadeOut", true))
      if (s.has("khmerLyricsFont")) prefs.setKhmerLyricsFont(s.optString("khmerLyricsFont", "kantumruy_pro"))
      if (s.has("lyricsAnim")) prefs.setLyricsAnimBoth(s.optString("lyricsAnim", "slide_up"))
      if (s.has("nowPlayingVisualizerEnabled")) prefs.setNowPlayingVisualizerEnabled(s.optBoolean("nowPlayingVisualizerEnabled", true))
      if (s.has("autoCleanYoutubeTitles")) prefs.setAutoCleanYoutubeTitles(s.optBoolean("autoCleanYoutubeTitles", true))
      restoredSettings = true
    }

    AurixBackupSummary(
      favoritesCount = favCount,
      albumsCount = albumsCount,
      albumTracksCount = importedAlbumTracks.size,
      customLyricsCount = lyricsCount,
      historyCount = historyCount,
      settingsRestored = restoredSettings
    )
  }
}
