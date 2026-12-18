package com.example.ui.screens.studio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.provider.Settings
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.model.LyricLine
import com.example.model.Song
import com.example.playback.EqualizerUiState
import com.example.ui.screens.resolveArtworkModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class PlayerTab {
  PLAYER,
  LYRICS
}

enum class NoirAccent(
  val hex: String,
  val labelEn: String,
  val labelKm: String,
  val color: Color
) {
  RED("#FF3B2F", "SIGNAL RED", "ក្រហមភ្លឺ", Color(0xFFFF3B2F)),
  LIME("#D7FF3F", "ACID LIME", "បៃតងឡាម", Color(0xFFD7FF3F)),
  ICE_BLUE("#4CC9FF", "ICE BLUE", "ខៀវទឹកកក", Color(0xFF4CC9FF)),
  WHITE("#FFFFFF", "STARK WHITE", "សសុទ្ធ", Color(0xFFFFFFFF));

  fun next(): NoirAccent {
    val all = entries
    return all[(ordinal + 1) % all.size]
  }

  companion object {
    fun fromHex(hex: String?): NoirAccent {
      if (hex.isNullOrBlank()) return RED
      return entries.firstOrNull { it.hex.equals(hex.trim(), ignoreCase = true) } ?: RED
    }
  }
}

sealed interface PlayerSkin {
  val id: String
  val labelEn: String
  val labelKm: String
  val isLightSurface: Boolean
  val defaultAccent: Color

  fun labelFor(language: String): String =
    if (language.equals("km", ignoreCase = true)) labelKm else labelEn

  fun next(): PlayerSkin = when (this) {
    NoirPoster -> LiquidGlass
    LiquidGlass -> Cassette
    Cassette -> SwissEditorial
    SwissEditorial -> NoirPoster
  }

  data object NoirPoster : PlayerSkin {
    override val id: String = "noir_poster"
    override val labelEn: String = "Noir Poster"
    override val labelKm: String = "Noir ផ្ទាំង"
    override val isLightSurface: Boolean = false
    override val defaultAccent: Color = Color(0xFFFF3B2F)
  }

  data object LiquidGlass : PlayerSkin {
    override val id: String = "liquid_glass"
    override val labelEn: String = "Liquid Glass"
    override val labelKm: String = "កញ្ចក់រាវ"
    override val isLightSurface: Boolean = false
    override val defaultAccent: Color = Color(0xFF19C3FF)
  }

  data object Cassette : PlayerSkin {
    override val id: String = "cassette"
    override val labelEn: String = "Cassette"
    override val labelKm: String = "កាសែតបុរាណ"
    override val isLightSurface: Boolean = true
    override val defaultAccent: Color = Color(0xFFD9481F)
  }

  data object SwissEditorial : PlayerSkin {
    override val id: String = "swiss_editorial"
    override val labelEn: String = "Swiss Editorial"
    override val labelKm: String = "ទស្សនាវដ្តី Swiss"
    override val isLightSurface: Boolean = true
    override val defaultAccent: Color = Color(0xFFFF3D00)
  }

  companion object {
    val entries: List<PlayerSkin>
      get() = listOf(NoirPoster, LiquidGlass, Cassette, SwissEditorial)

    fun fromId(id: String?): PlayerSkin = when (id?.trim()?.lowercase()) {
      NoirPoster.id -> NoirPoster
      LiquidGlass.id -> LiquidGlass
      Cassette.id -> Cassette
      SwissEditorial.id -> SwissEditorial
      else -> NoirPoster
    }
  }
}

@Immutable
data class ExtractedPaletteColors(
  val dominant: Color = Color(0xFFFF3B2F),
  val vibrant: Color = Color(0xFF7C5CFF),
  val muted: Color = Color(0xFF19C3FF),
  val darkMuted: Color = Color(0xFF151822)
)

@Immutable
data class PlayerUiState(
  val song: Song,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val isPlaying: Boolean = false,
  val shuffleEnabled: Boolean = false,
  val repeatEnabled: Boolean = false,
  val isFavorite: Boolean = song.isFavorite,
  val lyrics: List<LyricLine> = emptyList(),
  val plainLyrics: String? = null,
  val lyricOffsetMs: Long = 0L,
  val activeTab: PlayerTab = PlayerTab.PLAYER,
  val skin: PlayerSkin = PlayerSkin.NoirPoster,
  val noirAccent: NoirAccent = NoirAccent.RED,
  val paletteColors: ExtractedPaletteColors = ExtractedPaletteColors(),
  val playbackSpeed: Float = 1.0f,
  val sleepMinutes: Int = 0,
  val sleepRemainingSeconds: Long = 0L,
  val sleepEndOfTrack: Boolean = false,
  val language: String = "en",
  val beatEnergy: Float = 0f,
  val reducedMotion: Boolean = false,
  val equalizerState: EqualizerUiState = EqualizerUiState(),
  val queue: List<Song> = emptyList()
) {
  val effectiveDurationMs: Long
    get() = durationMs.coerceAtLeast(song.durationSeconds.coerceAtLeast(1L) * 1000L)

  val progress: Float
    get() {
      val dur = effectiveDurationMs.coerceAtLeast(1L)
      return (positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
    }

  val remainingMs: Long
    get() = (effectiveDurationMs - positionMs).coerceAtLeast(0L)
}

val LocalStudioPositionMs = staticCompositionLocalOf<(() -> Long)?> { null }
val LocalStudioBeatEnergy = staticCompositionLocalOf<(() -> Float)?> { null }

@Immutable
data class PlayerCallbacks(
  val onBack: () -> Unit = {},
  val onSelectTab: (PlayerTab) -> Unit = {},
  val onCycleSkin: () -> Unit = {},
  val onSelectSkin: (PlayerSkin) -> Unit = {},
  val onCycleNoirAccent: () -> Unit = {},
  val onSelectNoirAccent: (NoirAccent) -> Unit = {},
  val onTogglePlayPause: () -> Unit = {},
  val onNext: () -> Unit = {},
  val onPrevious: () -> Unit = {},
  val onSeekTo: (Long) -> Unit = {},
  val onRewind10: () -> Unit = {},
  val onFastForward10: () -> Unit = {},
  val onToggleShuffle: () -> Unit = {},
  val onToggleRepeat: () -> Unit = {},
  val onToggleFavorite: () -> Unit = {},
  val onSearchLyrics: () -> Unit = {},
  val onOpenQueue: () -> Unit = {},
  val onOpenEqualizer: () -> Unit = {},
  val onOpenDetails: () -> Unit = {},
  val onOpenAllSkins: () -> Unit = {},
  val onSetLanguage: (String) -> Unit = {},
  val onSetPlaybackSpeed: (Float) -> Unit = {},
  val onSetSleepMinutes: (Int) -> Unit = {},
  val onSetSleepEndOfTrack: () -> Unit = {},
  val onCancelSleep: () -> Unit = {}
)

/**
 * Memory LRU cache for cover art bitmaps and extracted Material Palette swatches.
 */
object StudioPaletteCache {
  private val paletteCache = object : LruCache<String, ExtractedPaletteColors>(48) {}
  private val bitmapCache = object : LruCache<String, Bitmap>(24) {
    override fun sizeOf(key: String, value: Bitmap): Int =
      (value.byteCount / 1024).coerceAtLeast(1)
  }

  fun getCachedPalette(key: String): ExtractedPaletteColors? = paletteCache.get(key)

  fun getCachedBitmap(key: String): Bitmap? =
    bitmapCache.get(key)?.takeUnless { it.isRecycled }

  suspend fun loadPaletteAndBitmap(
    context: Context,
    artworkUrl: String?,
    source: String
  ): Pair<ExtractedPaletteColors, Bitmap?> = withContext(Dispatchers.IO) {
    val model = resolveArtworkModel(artworkUrl ?: "", source) ?: R.mipmap.ic_launcher_round
    val cacheKey = "${source}::${artworkUrl.orEmpty()}"
    val cachedPalette = paletteCache.get(cacheKey)
    val cachedBmp = getCachedBitmap(cacheKey)
    if (cachedPalette != null && cachedBmp != null) {
      return@withContext cachedPalette to cachedBmp
    }

    val loadedBitmap = cachedBmp ?: runCatching {
      val loader = Coil.imageLoader(context)
      val request = ImageRequest.Builder(context)
        .data(model)
        .size(320)
        .allowHardware(false)
        .bitmapConfig(Bitmap.Config.ARGB_8888)
        .build()
      val result = loader.execute(request)
      val drawable = (result as? SuccessResult)?.drawable
      (drawable as? BitmapDrawable)?.bitmap?.also { bmp ->
        if (!bmp.isRecycled) bitmapCache.put(cacheKey, bmp)
      }
    }.getOrNull()

    val extracted = cachedPalette ?: if (loadedBitmap != null && !loadedBitmap.isRecycled) {
      runCatching {
        val p = Palette.from(loadedBitmap).maximumColorCount(16).generate()
        ExtractedPaletteColors(
          dominant = Color(p.getDominantColor(0xFFFF3B2F.toInt())),
          vibrant = Color(p.getVibrantColor(p.getLightVibrantColor(0xFF7C5CFF.toInt()))),
          muted = Color(p.getMutedColor(0xFF19C3FF.toInt())),
          darkMuted = Color(p.getDarkMutedColor(0xFF141824.toInt()))
        )
      }.getOrElse { ExtractedPaletteColors() }.also {
        paletteCache.put(cacheKey, it)
      }
    } else {
      ExtractedPaletteColors()
    }

    extracted to loadedBitmap
  }
}

@Composable
fun rememberStudioPaletteAndBitmap(
  artworkUrl: String?,
  source: String
): Pair<ExtractedPaletteColors, Bitmap?> {
  val context = LocalContext.current
  val key = "${source}::${artworkUrl.orEmpty()}"
  var palette by remember(key) {
    mutableStateOf(StudioPaletteCache.getCachedPalette(key) ?: ExtractedPaletteColors())
  }
  var bitmap by remember(key) {
    mutableStateOf(StudioPaletteCache.getCachedBitmap(key))
  }

  LaunchedEffect(key) {
    val (loadedPalette, loadedBitmap) = StudioPaletteCache.loadPaletteAndBitmap(
      context = context,
      artworkUrl = artworkUrl,
      source = source
    )
    palette = loadedPalette
    if (loadedBitmap != null) bitmap = loadedBitmap
  }
  return palette to bitmap
}

@Composable
fun rememberEffectiveReducedMotion(appReducedMotion: Boolean): Boolean {
  val context = LocalContext.current
  val systemDisabled = remember(context) {
    runCatching {
      Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
      ) == 0f
    }.getOrDefault(false)
  }
  return appReducedMotion || systemDisabled
}

/**
 * Sample preview song + non-copyrighted placeholder lyrics for @Preview composables.
 */
object StudioPreviewFixtures {
  val sampleSong = Song(
    id = "preview_track_01",
    title = "MIDNIGHT SIGNAL",
    artist = "Vannak & Aura",
    artworkUrl = "",
    durationSeconds = 214L,
    streamUrl = "",
    source = "Local",
    isFavorite = true,
    bpm = 118
  )

  val khmerSampleSong = Song(
    id = "preview_track_km",
    title = "រាត្រីភ្លើងពណ៌",
    artist = "សុខុម Studio",
    artworkUrl = "",
    durationSeconds = 228L,
    streamUrl = "",
    source = "Local",
    isFavorite = false,
    bpm = 104
  )

  // Original placeholder sample lyrics (no copyrighted material)
  val sampleLyrics: List<LyricLine> = listOf(
    LyricLine(0L, "Radio static clears into the dawn"),
    LyricLine(12_000L, "ភ្លើងពណ៌រាត្រីបន្លឺតាមផ្លូវស្ងាត់"),
    LyricLine(24_000L, "Tape reels turning slow until we're gone"),
    LyricLine(36_000L, "ចង្វាក់បេះដូងលោតស្មើនឹងសំឡេងភ្លេង"),
    LyricLine(48_000L, "Glass reflections shimmer in the rain"),
    LyricLine(60_000L, "Every chord echoes across the skyline")
  )

  fun sampleState(
    skin: PlayerSkin,
    language: String = "en",
    tab: PlayerTab = PlayerTab.PLAYER
  ): PlayerUiState = PlayerUiState(
    song = if (language == "km") khmerSampleSong else sampleSong,
    positionMs = 28_500L,
    durationMs = 214_000L,
    isPlaying = true,
    shuffleEnabled = true,
    repeatEnabled = false,
    isFavorite = true,
    lyrics = sampleLyrics,
    activeTab = tab,
    skin = skin,
    noirAccent = NoirAccent.RED,
    language = language,
    beatEnergy = 0.68f
  )
}
