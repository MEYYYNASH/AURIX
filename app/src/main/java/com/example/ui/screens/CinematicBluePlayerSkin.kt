package com.example.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterFrames
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import com.example.R
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixReducedMotion
import com.example.ui.image.AurixImagePipeline
import com.example.ui.theme.KhmerLyricsFont
import com.example.ui.theme.rememberKhmerLyricsText
import com.example.ui.theme.rememberKhmerTitleText
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

private val CinematicOutfitFamily = FontFamily(
  Font(R.font.outfit, FontWeight.Normal),
  Font(R.font.outfit, FontWeight.Medium),
  Font(R.font.outfit_semibold, FontWeight.SemiBold),
  Font(R.font.outfit_bold, FontWeight.Bold),
  Font(R.font.outfit_bold, FontWeight.ExtraBold)
)

private val CinematicPeriwinkle = Color(0xFF7B95D6)
private val CinematicSteelBlue = Color(0xFF3E5685)
private val CinematicDeepNavy = Color(0xFF0A142B)
private val CinematicDeepestNavy = Color(0xFF060C1C)
private val CinematicHeartPink = Color(0xFFFF7AA8)

private const val PREF_CINEMATIC_VIDEO = "aurix_cinematic_blue_prefs"
private const val KEY_VIDEO_BG_URI = "video_bg_uri"
private const val KEY_PHOTO_BG_URI = "photo_bg_uri"
private const val KEY_TINT_MODE = "tint_mode"
private const val KEY_POSTER_FOCUS = "poster_focus_enabled"
private const val KEY_CINEMA_FX = "cinema_fx_enabled"

private enum class CinematicTintMode(val id: String, val swatchColor: Color) {
  PERIWINKLE("periwinkle", Color(0xFF7B95D6)),
  COVER_AUTO("cover_auto", Color(0xFF63D2FF)),
  NOIR_SILVER("noir_silver", Color(0xFFC4CCD9)),
  WARM_SUNSET("warm_sunset", Color(0xFFE69B78));

  companion object {
    fun fromId(id: String?): CinematicTintMode =
      entries.firstOrNull { it.id == id } ?: PERIWINKLE
  }
}

private data class CinematicMoodColors(
  val sky: Color,
  val mid: Color,
  val deep: Color,
  val deepest: Color,
  val rim: Color
)

private fun buildMoodColors(
  mode: CinematicTintMode,
  coverPrimary: Color,
  coverSecondary: Color
): CinematicMoodColors = when (mode) {
  CinematicTintMode.PERIWINKLE -> CinematicMoodColors(
    sky = CinematicPeriwinkle,
    mid = CinematicSteelBlue,
    deep = CinematicDeepNavy,
    deepest = CinematicDeepestNavy,
    rim = Color(0xFFDCE7FF)
  )
  CinematicTintMode.COVER_AUTO -> CinematicMoodColors(
    sky = lerp(coverPrimary, Color.White, 0.22f),
    mid = lerp(coverSecondary, Color(0xFF19243B), 0.42f),
    deep = lerp(coverSecondary, Color(0xFF070B14), 0.78f),
    deepest = lerp(coverSecondary, Color(0xFF03050A), 0.90f),
    rim = lerp(coverPrimary, Color.White, 0.56f)
  )
  CinematicTintMode.NOIR_SILVER -> CinematicMoodColors(
    sky = Color(0xFFB5C0D4),
    mid = Color(0xFF3E4756),
    deep = Color(0xFF0D1118),
    deepest = Color(0xFF05070B),
    rim = Color(0xFFF0F4FF)
  )
  CinematicTintMode.WARM_SUNSET -> CinematicMoodColors(
    sky = Color(0xFFE8A07A),
    mid = Color(0xFF754347),
    deep = Color(0xFF1A0F17),
    deepest = Color(0xFF0B0509),
    rim = Color(0xFFFFE5D4)
  )
}

private fun buildCinemaColorFilter(
  mode: CinematicTintMode,
  blurred: Boolean,
  coverPrimary: Color
): ColorFilter {
  val desat = ColorMatrix()
  val grade = when (mode) {
    CinematicTintMode.PERIWINKLE -> {
      desat.setToSaturation(if (blurred) 0.68f else 0.84f)
      if (blurred) {
        ColorMatrix(
          floatArrayOf(
            0.70f, 0f, 0.06f, 0f, 0f,
            0f, 0.78f, 0.08f, 0f, 4f,
            0.04f, 0.12f, 1.16f, 0f, 18f,
            0f, 0f, 0f, 1f, 0f
          )
        )
      } else {
        ColorMatrix(
          floatArrayOf(
            0.88f, 0f, 0.05f, 0f, 2f,
            0f, 0.95f, 0.06f, 0f, 5f,
            0.03f, 0.09f, 1.14f, 0f, 16f,
            0f, 0f, 0f, 1f, 0f
          )
        )
      }
    }
    CinematicTintMode.COVER_AUTO -> {
      desat.setToSaturation(if (blurred) 0.88f else 0.96f)
      val rBias = (coverPrimary.red * 14f)
      val gBias = (coverPrimary.green * 12f)
      val bBias = (coverPrimary.blue * 16f)
      val mul = if (blurred) 0.78f else 0.96f
      ColorMatrix(
        floatArrayOf(
          mul, 0f, 0f, 0f, rBias * (if (blurred) 0.5f else 0.35f),
          0f, mul, 0f, 0f, gBias * (if (blurred) 0.5f else 0.35f),
          0f, 0f, mul, 0f, bBias * (if (blurred) 0.5f else 0.35f),
          0f, 0f, 0f, 1f, 0f
        )
      )
    }
    CinematicTintMode.NOIR_SILVER -> {
      desat.setToSaturation(0.10f)
      val c = if (blurred) 0.74f else 0.98f
      ColorMatrix(
        floatArrayOf(
          c, 0f, 0f, 0f, 2f,
          0f, c, 0f, 0f, 4f,
          0f, 0f, c * 1.06f, 0f, 8f,
          0f, 0f, 0f, 1f, 0f
        )
      )
    }
    CinematicTintMode.WARM_SUNSET -> {
      desat.setToSaturation(if (blurred) 0.72f else 0.88f)
      val m = if (blurred) 0.76f else 0.96f
      ColorMatrix(
        floatArrayOf(
          m * 1.08f, 0.04f, 0f, 0f, 12f,
          0.02f, m * 0.94f, 0f, 0f, 4f,
          0f, 0.03f, m * 0.86f, 0f, 4f,
          0f, 0f, 0f, 1f, 0f
        )
      )
    }
  }
  desat.timesAssign(grade)
  return ColorFilter.colorMatrix(desat)
}

private data class ArcCircleGeometry(
  val cx: Float,
  val cy: Float,
  val radius: Float,
  val leftAngleDeg: Float,
  val rightAngleDeg: Float
)

private fun computeCircumcircleGeometry(width: Float, height: Float): ArcCircleGeometry {
  if (width <= 1f || height <= 1f) {
    return ArcCircleGeometry(0f, -100f, 500f, 88f, 56f)
  }
  val x1 = 0f
  val y1 = height * 0.568f
  val x2 = width * 0.52f
  val y2 = height * 0.506f
  val x3 = width
  val y3 = height * 0.386f

  val d = 2f * (x1 * (y2 - y3) + x2 * (y3 - y1) + x3 * (y1 - y2))
  if (abs(d) < 1e-2f) {
    val fallbackCx = -width * 0.12f
    val fallbackCy = -height * 0.65f
    val fallbackR = hypot(x1 - fallbackCx, y1 - fallbackCy)
    val a1 = Math.toDegrees(atan2((y1 - fallbackCy).toDouble(), (x1 - fallbackCx).toDouble())).toFloat()
    val a3 = Math.toDegrees(atan2((y3 - fallbackCy).toDouble(), (x3 - fallbackCx).toDouble())).toFloat()
    return ArcCircleGeometry(fallbackCx, fallbackCy, fallbackR, a1, a3)
  }

  val sq1 = x1 * x1 + y1 * y1
  val sq2 = x2 * x2 + y2 * y2
  val sq3 = x3 * x3 + y3 * y3
  val cx = (sq1 * (y2 - y3) + sq2 * (y3 - y1) + sq3 * (y1 - y2)) / d
  val cy = (sq1 * (x3 - x2) + sq2 * (x1 - x3) + sq3 * (x2 - x1)) / d
  val radius = hypot(x1 - cx, y1 - cy)
  val leftDeg = Math.toDegrees(atan2((y1 - cy).toDouble(), (x1 - cx).toDouble())).toFloat()
  val rightDeg = Math.toDegrees(atan2((y3 - cy).toDouble(), (x3 - cx).toDouble())).toFloat()
  return ArcCircleGeometry(cx, cy, radius, leftDeg, rightDeg)
}

/**
 * 8. CINEMATIC BLUE LYRIC-VIDEO SKIN ("K-LYRIC")
 * Cool periwinkle & steel-blue graded full-bleed stage with a giant concentric curved edge,
 * radial scrolling ruler tick marks + inner playhead arc, oversized karaoke word swell,
 * frosted right-edge pill stack, minimalist artist/title footer, and top-right frosted utility menu.
 */
@Composable
fun CinematicBluePlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long = { currentPositionMs },
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  playbackSpeed: Float,
  repeatEnabled: Boolean,
  reducedMotion: Boolean,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onClose: () -> Unit,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  coverPrimaryColor: Color = CinematicPeriwinkle,
  coverSecondaryColor: Color = CinematicSteelBlue,
  beatEnergy: Float = 0f,
  spectrumBars: FloatArray = FloatArray(20),
  onOpenQueue: () -> Unit = {},
  onOpenShareLyrics: () -> Unit = {}
) {
  val context = LocalContext.current
  val density = LocalDensity.current
  val haptic = LocalHapticFeedback.current
  val prefs = remember(context) {
    context.getSharedPreferences(PREF_CINEMATIC_VIDEO, Context.MODE_PRIVATE)
  }

  var customVideoUri by remember {
    val saved = prefs.getString(KEY_VIDEO_BG_URI, null)?.takeIf { it.isNotBlank() }
    mutableStateOf(saved?.let { Uri.parse(it) })
  }
  var customPhotoUri by remember {
    val saved = prefs.getString(KEY_PHOTO_BG_URI, null)?.takeIf { it.isNotBlank() }
    mutableStateOf(saved?.let { Uri.parse(it) })
  }
  var tintMode by remember {
    mutableStateOf(CinematicTintMode.fromId(prefs.getString(KEY_TINT_MODE, null)))
  }
  var posterFocusEnabled by remember {
    mutableStateOf(prefs.getBoolean(KEY_POSTER_FOCUS, false))
  }
  var cinemaFxEnabled by remember {
    mutableStateOf(prefs.getBoolean(KEY_CINEMA_FX, true))
  }
  var showOptionsSheet by remember { mutableStateOf(false) }

  val videoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { pickedUri ->
    if (pickedUri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          pickedUri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      customVideoUri = pickedUri
      customPhotoUri = null
      prefs.edit()
        .putString(KEY_VIDEO_BG_URI, pickedUri.toString())
        .remove(KEY_PHOTO_BG_URI)
        .apply()
    }
  }

  val photoPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { pickedUri ->
    if (pickedUri != null) {
      runCatching {
        context.contentResolver.takePersistableUriPermission(
          pickedUri,
          android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
      }
      customPhotoUri = pickedUri
      customVideoUri = null
      prefs.edit()
        .putString(KEY_PHOTO_BG_URI, pickedUri.toString())
        .remove(KEY_VIDEO_BG_URI)
        .apply()
    }
  }

  val targetMood = remember(tintMode, coverPrimaryColor, coverSecondaryColor) {
    buildMoodColors(tintMode, coverPrimaryColor, coverSecondaryColor)
  }
  val moodSky by animateColorAsState(
    targetValue = targetMood.sky,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "cinematic_mood_sky"
  )
  val moodMid by animateColorAsState(
    targetValue = targetMood.mid,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "cinematic_mood_mid"
  )
  val moodDeep by animateColorAsState(
    targetValue = targetMood.deep,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "cinematic_mood_deep"
  )
  val moodDeepest by animateColorAsState(
    targetValue = targetMood.deepest,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "cinematic_mood_deepest"
  )
  val moodRim by animateColorAsState(
    targetValue = targetMood.rim,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "cinematic_mood_rim"
  )

  val coolBlueColorFilter = remember(tintMode, coverPrimaryColor) {
    buildCinemaColorFilter(tintMode, blurred = false, coverPrimary = coverPrimaryColor)
  }

  val blurredLowerColorFilter = remember(tintMode, coverPrimaryColor) {
    buildCinemaColorFilter(tintMode, blurred = true, coverPrimary = coverPrimaryColor)
  }

  // Smooth beat energy for curved rim & playhead glow
  val liveBeat by animateFloatAsState(
    targetValue = if (isPlaying && !reducedMotion) beatEnergy.coerceIn(0f, 1f) else 0f,
    animationSpec = if (reducedMotion) snap() else tween(90, easing = LinearEasing),
    label = "cinematic_beat_energy"
  )

  // Lightweight gyroscope parallax for cover depth (disabled cleanly if Reduced Motion or missing sensor)
  var rawTiltX by remember { mutableFloatStateOf(0f) }
  var rawTiltY by remember { mutableFloatStateOf(0f) }
  DisposableEffect(context, cinemaFxEnabled, reducedMotion) {
    if (!cinemaFxEnabled || reducedMotion) {
      rawTiltX = 0f
      rawTiltY = 0f
      onDispose {}
    } else {
      val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
      val gyroSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
      if (sensorManager == null || gyroSensor == null) {
        onDispose {}
      } else {
        val listener = object : SensorEventListener {
          override fun onSensorChanged(event: SensorEvent) {
            rawTiltX = (rawTiltX * 0.94f + event.values[1] * 0.16f).coerceIn(-1f, 1f)
            rawTiltY = (rawTiltY * 0.94f + event.values[0] * 0.16f).coerceIn(-1f, 1f)
          }
          override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        sensorManager.registerListener(listener, gyroSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose {
          sensorManager.unregisterListener(listener)
        }
      }
    }
  }
  val parallaxX by animateFloatAsState(
    targetValue = if (cinemaFxEnabled && !reducedMotion) rawTiltX else 0f,
    animationSpec = if (reducedMotion) snap() else tween(110, easing = FastOutSlowInEasing),
    label = "cinematic_gyro_x"
  )
  val parallaxY by animateFloatAsState(
    targetValue = if (cinemaFxEnabled && !reducedMotion) rawTiltY else 0f,
    animationSpec = if (reducedMotion) snap() else tween(110, easing = FastOutSlowInEasing),
    label = "cinematic_gyro_y"
  )

  // Subtle 35mm film grain cadence (~11fps only when playing & enabled)
  var grainTick by remember { mutableIntStateOf(1) }
  LaunchedEffect(cinemaFxEnabled, isPlaying, reducedMotion) {
    if (!cinemaFxEnabled || !isPlaying || reducedMotion) return@LaunchedEffect
    while (true) {
      delay(90L)
      grainTick = (grainTick + 1) and 0x7FFF
    }
  }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val scrubState = remember(song.id) { CinematicScrubState() }

  val hazeState = remember { HazeState() }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(moodDeepest)
      .pointerInput(Unit) {
        var totalDragY = 0f
        detectVerticalDragGestures(
          onDragStart = { totalDragY = 0f },
          onVerticalDrag = { _, dragAmount ->
            totalDragY += dragAmount
          },
          onDragEnd = {
            if (totalDragY > 140f) {
              onClose()
            }
          }
        )
      }
      .testTag("np_skin_cinematic_blue_root")
  ) {
    val stageMaxHeight = maxHeight
    val stageMaxWidth = maxWidth
    val widthPx = with(density) { stageMaxWidth.toPx() }
    val heightPx = with(density) { stageMaxHeight.toPx() }
    val arcGeo = remember(widthPx, heightPx) {
      computeCircumcircleGeometry(widthPx, heightPx)
    }

    val topCurvedClipShape = remember(arcGeo) {
      GenericShape { size, _ ->
        val w = size.width
        val rightRad = Math.toRadians(arcGeo.rightAngleDeg.toDouble())
        val rightY = arcGeo.cy + (sin(rightRad) * arcGeo.radius).toFloat()
        moveTo(0f, 0f)
        lineTo(w, 0f)
        lineTo(w, rightY)
        arcTo(
          rect = Rect(
            left = arcGeo.cx - arcGeo.radius,
            top = arcGeo.cy - arcGeo.radius,
            right = arcGeo.cx + arcGeo.radius,
            bottom = arcGeo.cy + arcGeo.radius
          ),
          startAngleDegrees = arcGeo.rightAngleDeg,
          sweepAngleDegrees = arcGeo.leftAngleDeg - arcGeo.rightAngleDeg,
          forceMoveTo = false
        )
        close()
      }
    }

    // Cover cinema breath & tap feedback (60fps GPU transform, honors reducedMotion)
    val coverTransition = rememberInfiniteTransition(label = "cinematic_cover_breath")
    val kenBurnsScale by coverTransition.animateFloat(
      initialValue = 1.00f,
      targetValue = if (isPlaying && !reducedMotion) 1.045f else 1.00f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 14_000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "cinematic_ken_burns_scale"
    )
    val kenBurnsDriftY by coverTransition.animateFloat(
      initialValue = -3f,
      targetValue = if (isPlaying && !reducedMotion) 3f else -3f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 11_000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "cinematic_ken_burns_drift_y"
    )
    var coverTapPulseToggle by remember { mutableStateOf(false) }
    val playStateCoverScale by animateFloatAsState(
      targetValue = when {
        reducedMotion -> 1.00f
        !isPlaying -> 0.985f
        coverTapPulseToggle -> 1.012f
        else -> 1.00f
      },
      animationSpec = if (reducedMotion) snap() else spring(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
      ),
      label = "cinematic_cover_play_scale"
    )
    LaunchedEffect(coverTapPulseToggle) {
      if (coverTapPulseToggle) {
        delay(140L)
        coverTapPulseToggle = false
      }
    }

    val effectivePhotoOverride = customPhotoUri?.toString()
    val effectiveArtModel = effectivePhotoOverride ?: song.artworkUrl
    val (effectiveVideoUri, isTrackVideo) = remember(song.id, song.streamUrl, song.source, customVideoUri) {
      resolveSongVideoUri(song, customVideoUri)
    }

    // 1. BACKGROUND LAYER (marked as Haze source so pill buttons & menu blur the live scene)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .haze(state = hazeState)
    ) {
      // Lower blurred darkened continuation fading into deep navy (crossfade per track / custom photo)
      AnimatedContent(
        targetState = "${song.id}_${effectivePhotoOverride.orEmpty()}",
        transitionSpec = {
          if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
          else fadeIn(tween(420)) togetherWith fadeOut(tween(360))
        },
        label = "cinematic_lower_bg_crossfade",
        modifier = Modifier.fillMaxSize()
      ) { _ ->
        CinematicBlueMediaStage(
          artworkUrl = effectiveArtModel,
          songSource = if (effectivePhotoOverride != null) "" else song.source,
          videoUri = effectiveVideoUri,
          isTrackVideo = isTrackVideo,
          isPlaying = isPlaying,
          currentPositionMs = currentPositionMs,
          positionProvider = positionProvider,
          playbackSpeed = playbackSpeed,
          colorFilter = blurredLowerColorFilter,
          blurred = true,
          isPrimaryVideoSurface = false,
          fallbackSky = moodSky,
          fallbackMid = moodMid,
          fallbackDeep = moodDeep,
          modifier = Modifier.fillMaxSize()
        )
      }

      // Dynamic mood atmospheric gradient over the blurred lower half
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.verticalGradient(
              0.0f to moodSky.copy(alpha = 0.20f),
              0.42f to moodMid.copy(alpha = 0.56f),
              0.68f to moodDeep.copy(alpha = 0.88f),
              1.0f to moodDeepest
            )
          )
      )

      // Soft dark drop shadow along the underside of the giant curved edge
      Canvas(modifier = Modifier.fillMaxSize()) {
        val steps = 8
        for (s in 0 until steps) {
          val fraction = s.toFloat() / (steps - 1).toFloat()
          val shadowOffset = (1.5.dp.toPx() + fraction * 24.dp.toPx())
          val strokeW = (18.dp.toPx() * (1f - fraction * 0.45f))
          val alpha = 0.34f * (1f - fraction) * (1f - fraction)
          val rShadow = arcGeo.radius + shadowOffset
          drawArc(
            color = Color(0xFF020714).copy(alpha = alpha),
            startAngle = arcGeo.rightAngleDeg - 2f,
            sweepAngle = (arcGeo.leftAngleDeg - arcGeo.rightAngleDeg) + 4f,
            useCenter = false,
            topLeft = Offset(arcGeo.cx - rShadow, arcGeo.cy - rShadow),
            size = androidx.compose.ui.geometry.Size(rShadow * 2f, rShadow * 2f),
            style = Stroke(width = strokeW, cap = StrokeCap.Round)
          )
        }
      }

      // Sharp top photo/video clipped to the giant circle curve
      Box(
        modifier = Modifier
          .fillMaxSize()
          .clip(topCurvedClipShape)
          .background(moodDeep)
          .testTag("np_cinematic_cover_stage")
      ) {
        val topCoverBoxHeight = stageMaxHeight * 0.585f
        val showPosterFocus = posterFocusEnabled && effectiveVideoUri == null

        AnimatedContent(
          targetState = "${song.id}_${effectivePhotoOverride.orEmpty()}_${showPosterFocus}",
          transitionSpec = {
            if (reducedMotion) {
              fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
              (fadeIn(tween(420, easing = FastOutSlowInEasing)) + scaleIn(
                initialScale = 1.055f,
                animationSpec = tween(520, easing = FastOutSlowInEasing)
              )) togetherWith fadeOut(tween(300))
            }
          },
          label = "cinematic_top_cover_transition",
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(topCoverBoxHeight)
        ) { _ ->
          if (showPosterFocus) {
            // Dual-layer Poster Focus Mode: softly diffused ambient backdrop + crisp uncropped 1:1 album poster
            Box(modifier = Modifier.fillMaxSize()) {
              CinematicBlueMediaStage(
                artworkUrl = effectiveArtModel,
                songSource = if (effectivePhotoOverride != null) "" else song.source,
                videoUri = null,
                isPlaying = isPlaying,
                colorFilter = blurredLowerColorFilter,
                blurred = true,
                isPrimaryVideoSurface = false,
                fallbackSky = moodSky,
                fallbackMid = moodMid,
                fallbackDeep = moodDeep,
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer {
                    scaleX = 1.12f
                    scaleY = 1.12f
                    translationX = -parallaxX * 6.dp.toPx()
                    translationY = -parallaxY * 5.dp.toPx()
                  }
              )

              val posterSize = minOf(stageMaxWidth * 0.62f, stageMaxHeight * 0.30f)
              Box(
                modifier = Modifier
                  .align(Alignment.Center)
                  .padding(top = 12.dp, bottom = 30.dp)
                  .size(posterSize)
                  .graphicsLayer {
                    val activeScale = if (isPlaying && !reducedMotion) {
                      (1f + (kenBurnsScale - 1f) * 0.45f) * playStateCoverScale
                    } else {
                      playStateCoverScale
                    }
                    scaleX = activeScale
                    scaleY = activeScale
                    translationX = parallaxX * 10.dp.toPx()
                    translationY = parallaxY * 7.dp.toPx() +
                      (if (isPlaying && !reducedMotion) kenBurnsDriftY.dp.toPx() * 0.6f else 0f)
                  }
                  .shadow(
                    elevation = (18f + 10f * liveBeat).dp,
                    shape = RoundedCornerShape(22.dp),
                    ambientColor = moodSky.copy(alpha = 0.55f),
                    spotColor = Color.Black.copy(alpha = 0.65f)
                  )
                  .clip(RoundedCornerShape(22.dp))
                  .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                      listOf(Color.White.copy(alpha = 0.36f), moodRim.copy(alpha = 0.14f))
                    ),
                    shape = RoundedCornerShape(22.dp)
                  )
              ) {
                CinematicBlueMediaStage(
                  artworkUrl = effectiveArtModel,
                  songSource = if (effectivePhotoOverride != null) "" else song.source,
                  videoUri = null,
                  isPlaying = isPlaying,
                  colorFilter = coolBlueColorFilter,
                  blurred = false,
                  isPrimaryVideoSurface = false,
                  fallbackSky = moodSky,
                  fallbackMid = moodMid,
                  fallbackDeep = moodDeep,
                  modifier = Modifier.fillMaxSize()
                )
              }
            }
          } else {
            CinematicBlueMediaStage(
              artworkUrl = effectiveArtModel,
              songSource = if (effectivePhotoOverride != null) "" else song.source,
              videoUri = effectiveVideoUri,
              isTrackVideo = isTrackVideo,
              isPlaying = isPlaying,
              currentPositionMs = currentPositionMs,
              positionProvider = positionProvider,
              playbackSpeed = playbackSpeed,
              colorFilter = coolBlueColorFilter,
              blurred = false,
              isPrimaryVideoSurface = true,
              fallbackSky = moodSky,
              fallbackMid = moodMid,
              fallbackDeep = moodDeep,
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  val activeScale = if (isPlaying && !reducedMotion && effectiveVideoUri == null) {
                    kenBurnsScale * playStateCoverScale * (if (cinemaFxEnabled) 1.025f else 1f)
                  } else if (effectiveVideoUri == null) {
                    playStateCoverScale * (if (cinemaFxEnabled && !reducedMotion) 1.02f else 1f)
                  } else {
                    1f
                  }
                  scaleX = activeScale
                  scaleY = activeScale
                  translationX = if (cinemaFxEnabled && !reducedMotion && effectiveVideoUri == null) parallaxX * 10.dp.toPx() else 0f
                  translationY = (if (isPlaying && !reducedMotion && effectiveVideoUri == null) kenBurnsDriftY.dp.toPx() else 0f) +
                    (if (cinemaFxEnabled && !reducedMotion && effectiveVideoUri == null) parallaxY * 7.dp.toPx() else 0f)
                }
            )
          }
        }

        // Subtle 35mm cinema film grain when Cinema FX is active
        if (cinemaFxEnabled && !reducedMotion && effectiveVideoUri == null) {
          Canvas(
            modifier = Modifier
              .align(Alignment.TopCenter)
              .fillMaxWidth()
              .height(topCoverBoxHeight)
          ) {
            var rng = (grainTick * 747796405 + 2891336453L).toInt()
            val dotRadius = 0.85.dp.toPx()
            val count = if (isPlaying) 110 else 65
            for (g in 0 until count) {
              rng = rng * 1664525 + 1013904223
              val rx = ((rng ushr 16) and 0xFFFF) / 65535f
              rng = rng * 1664525 + 1013904223
              val ry = ((rng ushr 16) and 0xFFFF) / 65535f
              val isLight = (rng and 1) == 0
              drawCircle(
                color = if (isLight) Color.White.copy(alpha = 0.042f) else Color.Black.copy(alpha = 0.045f),
                radius = dotRadius,
                center = Offset(rx * size.width, ry * size.height)
              )
            }
          }
        }

        // Cinema skylight bloom + clean edge-only contrast protection (keeps cover center crystal clear)
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(topCoverBoxHeight)
            .background(
              Brush.radialGradient(
                colors = listOf(
                  moodRim.copy(alpha = 0.14f + 0.06f * liveBeat),
                  Color.Transparent
                ),
                center = Offset(widthPx * 0.78f, heightPx * 0.08f),
                radius = widthPx * 0.85f
              )
            )
        )

        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .fillMaxWidth()
            .height(topCoverBoxHeight)
            .background(
              Brush.verticalGradient(
                0.00f to moodDeep.copy(alpha = 0.34f),
                0.18f to Color.Transparent,
                0.68f to Color.Transparent,
                0.88f to moodDeep.copy(alpha = 0.24f),
                1.00f to moodDeep.copy(alpha = 0.44f)
              )
            )
        )
      }

      // Beat-reactive luminous curved rim gleam along the bottom cut of the sharp cover
      Canvas(modifier = Modifier.fillMaxSize()) {
        if (size.width <= 4f || size.height <= 4f) return@Canvas
        val rimRadius = arcGeo.radius - 0.6.dp.toPx()
        val beatBoost = liveBeat * 0.26f
        drawArc(
          brush = Brush.horizontalGradient(
            0.00f to moodRim.copy(alpha = (0.12f + beatBoost * 0.4f).coerceAtMost(0.75f)),
            0.35f to moodRim.copy(alpha = (0.36f + beatBoost).coerceAtMost(0.85f)),
            0.75f to Color.White.copy(alpha = (0.44f + beatBoost).coerceAtMost(0.92f)),
            1.00f to moodSky.copy(alpha = (0.20f + beatBoost * 0.5f).coerceAtMost(0.75f))
          ),
          startAngle = arcGeo.rightAngleDeg - 1f,
          sweepAngle = (arcGeo.leftAngleDeg - arcGeo.rightAngleDeg) + 2f,
          useCenter = false,
          topLeft = Offset(arcGeo.cx - rimRadius, arcGeo.cy - rimRadius),
          size = androidx.compose.ui.geometry.Size(rimRadius * 2f, rimRadius * 2f),
          style = Stroke(width = (1.25f + 0.65f * liveBeat).dp.toPx(), cap = StrokeCap.Round)
        )
      }

      // 2. CURVED INNER PROGRESS ARC + ROTATED TIME + ORDERED BEAT-REACTIVE RADIAL TICK DIAL (leaf-isolated 60fps clock)
      CinematicLiveCurvedDial(
        songId = song.id,
        initialPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        scrubState = scrubState,
        arcGeo = arcGeo,
        durationMs = safeDuration,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        beatEnergy = liveBeat,
        spectrumBars = spectrumBars,
        bpm = song.bpm.takeIf { it in 55..200 } ?: 122,
        glowColor = moodRim,
        onCoverTap = {
          coverTapPulseToggle = true
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPlayPause()
        },
        onCoverSwipeNext = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onNext()
        },
        onCoverSwipePrevious = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPrevious()
        },
        onSeek = onSeek,
        modifier = Modifier.fillMaxSize()
      )
    }

    // 3. TOP BAR: Minimal Frosted Minimize Chevron & Three-Dot Menu Orbs
    Row(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        .padding(horizontal = 14.dp, vertical = 8.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      CinematicTopGlassOrb(
        icon = Icons.Rounded.KeyboardArrowDown,
        contentDescription = stringResource(id = R.string.cd_close_player),
        hazeState = hazeState,
        reducedMotion = reducedMotion,
        testTag = "np_cinematic_close_button",
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClose()
        }
      )

      CinematicTopGlassOrb(
        icon = Icons.Rounded.MoreVert,
        contentDescription = stringResource(id = R.string.cd_more_menu),
        hazeState = hazeState,
        reducedMotion = reducedMotion,
        testTag = "np_cinematic_more_button",
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          showOptionsSheet = true
        }
      )
    }

    // 4. LOWER-THIRD FOREGROUND STAGE: FULL-WIDTH LYRICS + TRACK HEADER ROW + FLOATING GLASS TRANSPORT DOCK
    val currentLyricSp = (stageMaxWidth.value * 0.068f).coerceIn(22f, 29f).sp
    val nextLyricSp = (stageMaxWidth.value * 0.056f).coerceIn(18f, 23f).sp

    Column(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .fillMaxWidth()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
        .padding(start = 22.dp, end = 22.dp, bottom = 18.dp),
      verticalArrangement = Arrangement.Bottom
    ) {
      // Full-width Karaoke Lyrics Block (leaf-isolated position ticker so video stage never recomposes)
      CinematicLiveKaraokeLyrics(
        songId = song.id,
        initialPositionMs = currentPositionMs,
        positionProvider = positionProvider,
        scrubState = scrubState,
        safeDurationMs = safeDuration,
        isPlaying = isPlaying,
        lyricsResult = lyricsResult,
        lyricOffsetMs = lyricOffsetMs,
        currentFontSize = currentLyricSp,
        nextFontSize = nextLyricSp,
        glowColor = moodRim,
        reducedMotion = reducedMotion,
        khmerTranslationState = khmerTranslationState,
        khmerLyricsFont = khmerLyricsFont,
        onSeekToLine = { timestampMs ->
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSeek(timestampMs)
        },
        onRetryLyrics = onRetryLyrics,
        modifier = Modifier.fillMaxWidth()
      )

      Spacer(modifier = Modifier.height(18.dp))

      // Track Info + Lightweight Heart & Queue Actions Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenQueue()
              }
            )
            .pointerInput(Unit) {
              var dragY = 0f
              detectVerticalDragGestures(
                onDragStart = { dragY = 0f },
                onVerticalDrag = { _, amount -> dragY += amount },
                onDragEnd = {
                  if (dragY < -44f) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenQueue()
                  }
                }
              )
            }
            .testTag("np_cinematic_footer_info")
        ) {
          val artistIsKhmer = remember(song.artist) { containsKhmerScript(song.artist) }
          if (artistIsKhmer) {
            Text(
              text = rememberKhmerTitleText(
                text = song.artist,
                baseFontSize = 13.5.sp,
                isBold = false,
                fontWeight = FontWeight.Medium
              ),
              style = TextStyle(
                fontSize = 13.5.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.sp
              ),
              color = Color.White.copy(alpha = 0.78f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          } else {
            Text(
              text = song.artist,
              style = TextStyle(
                fontFamily = CinematicOutfitFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp,
                lineHeight = 17.sp
              ),
              color = Color.White.copy(alpha = 0.70f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          Spacer(modifier = Modifier.height(2.dp))
          val titleIsKhmer = remember(song.title) { containsKhmerScript(song.title) }
          if (titleIsKhmer) {
            Text(
              text = rememberKhmerTitleText(
                text = song.title,
                baseFontSize = 19.sp,
                isBold = false,
                fontWeight = FontWeight.SemiBold
              ),
              style = TextStyle(
                fontSize = 19.sp,
                lineHeight = 27.sp,
                letterSpacing = 0.sp
              ),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          } else {
            Text(
              text = song.title,
              style = TextStyle(
                fontFamily = CinematicOutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 19.sp,
                lineHeight = 24.sp
              ),
              color = Color.White,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }

        val heartPulse by animateFloatAsState(
          targetValue = if (song.isFavorite) 1.18f else 1.0f,
          animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
          ),
          label = "cinematic_heart_pulse"
        )
        val heartColor by animateColorAsState(
          targetValue = if (song.isFavorite) CinematicHeartPink else Color.White.copy(alpha = 0.90f),
          animationSpec = if (reducedMotion) snap() else tween(220),
          label = "cinematic_heart_tint"
        )

        CinematicDockIconButton(
          icon = Icons.Rounded.Favorite,
          contentDescription = stringResource(id = R.string.cd_favorite),
          iconTint = heartColor,
          iconScale = heartPulse,
          isActive = song.isFavorite,
          activeTint = CinematicHeartPink,
          reducedMotion = reducedMotion,
          testTag = "np_cinematic_heart",
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onFavorite()
          }
        )

        CinematicDockIconButton(
          icon = Icons.Rounded.QueueMusic,
          contentDescription = stringResource(id = R.string.cinematic_menu_queue),
          iconTint = Color.White.copy(alpha = 0.88f),
          reducedMotion = reducedMotion,
          testTag = "np_cinematic_queue_btn",
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenQueue()
          }
        )
      }

      Spacer(modifier = Modifier.height(14.dp))

      // Clean Horizontal Floating Frosted Glass Transport Dock
      CinematicGlassControlDock(
        isPlaying = isPlaying,
        repeatEnabled = repeatEnabled,
        khmerEnabled = khmerTranslationState.enabled,
        moodDeep = moodDeep,
        moodDeepest = moodDeepest,
        moodRim = moodRim,
        beatEnergy = liveBeat,
        hazeState = hazeState,
        reducedMotion = reducedMotion,
        onToggleRepeat = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleRepeat()
        },
        onPrevious = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPrevious()
        },
        onPlayPause = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPlayPause()
        },
        onNext = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onNext()
        },
        onToggleKhmer = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onToggleKhmerTranslation()
        }
      )
    }

    // 5. FROSTED CRYSTAL GLASS OPTIONS POPOVER (Synced with System Liquid Glass & Blur)
    AnimatedVisibility(
      visible = showOptionsSheet,
      enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(200)) + scaleIn(
        initialScale = 0.88f,
        transformOrigin = TransformOrigin(0.92f, 0.02f),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
      ),
      exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(140)) + scaleOut(
        targetScale = 0.90f,
        transformOrigin = TransformOrigin(0.92f, 0.02f),
        animationSpec = tween(150)
      )
    ) {
      CinematicFrostedOptionsOverlay(
        context = context,
        hazeState = hazeState,
        playbackSpeed = playbackSpeed,
        tintMode = tintMode,
        coverPrimaryColor = coverPrimaryColor,
        posterFocusEnabled = posterFocusEnabled,
        cinemaFxEnabled = cinemaFxEnabled,
        hasCustomMedia = customVideoUri != null || customPhotoUri != null,
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onSelectTintMode = { selected ->
          tintMode = selected
          prefs.edit().putString(KEY_TINT_MODE, selected.id).apply()
        },
        onTogglePosterFocus = { enabled ->
          posterFocusEnabled = enabled
          prefs.edit().putBoolean(KEY_POSTER_FOCUS, enabled).apply()
        },
        onToggleCinemaFx = { enabled ->
          cinemaFxEnabled = enabled
          prefs.edit().putBoolean(KEY_CINEMA_FX, enabled).apply()
        },
        onLoadVideoBackground = {
          videoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
          )
        },
        onLoadPhotoBackground = {
          photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
          )
        },
        onClearCustomMedia = {
          customVideoUri = null
          customPhotoUri = null
          prefs.edit()
            .remove(KEY_VIDEO_BG_URI)
            .remove(KEY_PHOTO_BG_URI)
            .apply()
        },
        onOpenShareLyrics = {
          showOptionsSheet = false
          onOpenShareLyrics()
        },
        onOpenSkinPicker = {
          showOptionsSheet = false
          onOpenSkinPicker()
        },
        onDismiss = { showOptionsSheet = false }
      )
    }
  }
}

@Composable
private fun CinematicBlueMediaStage(
  artworkUrl: String?,
  songSource: String = "",
  videoUri: Uri?,
  isTrackVideo: Boolean = false,
  isPlaying: Boolean,
  currentPositionMs: Long = 0L,
  positionProvider: () -> Long = { currentPositionMs },
  playbackSpeed: Float = 1f,
  colorFilter: ColorFilter,
  blurred: Boolean,
  isPrimaryVideoSurface: Boolean,
  fallbackSky: Color = CinematicPeriwinkle,
  fallbackMid: Color = CinematicSteelBlue,
  fallbackDeep: Color = CinematicDeepNavy,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current

  if (videoUri != null && isPrimaryVideoSurface) {
    Box(modifier = modifier) {
      AurixSyncedVideoPlayerSurface(
        videoUri = videoUri,
        isTrackVideo = isTrackVideo,
        isPlaying = isPlaying,
        positionProvider = positionProvider,
        playbackSpeed = playbackSpeed,
        cropToFill = true,
        modifier = Modifier.fillMaxSize()
      )
      // Subtle mood-tinted cinema grade over live video
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(fallbackMid.copy(alpha = 0.16f))
      )
    }
  } else {
    val resolvedModel = remember(artworkUrl, songSource) {
      resolveArtworkModel(artworkUrl.orEmpty(), songSource)
    }
    val imageRequest = remember(context, resolvedModel, blurred) {
      if (resolvedModel == null) null
      else if (blurred) {
        // Low-res sampled request guarantees dreamy blur even below Android 12 (API < 31)
        AurixImagePipeline.buildColorSamplingRequest(
          context = context,
          model = resolvedModel,
          sampleSizePx = 72
        )
      } else {
        AurixImagePipeline.buildCrispArtworkRequest(
          context = context,
          model = resolvedModel,
          allowHardware = true,
          crossfade = true
        )
      }
    }

    val imageModifier = if (blurred && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      modifier.blur(38.dp)
    } else {
      modifier
    }

    Box(
      modifier = imageModifier.background(
        Brush.verticalGradient(listOf(fallbackSky, fallbackMid, fallbackDeep))
      )
    ) {
      if (imageRequest != null) {
        AsyncImage(
          model = imageRequest,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          filterQuality = if (blurred) FilterQuality.Low else AurixImagePipeline.ARTWORK_FILTER_QUALITY,
          colorFilter = colorFilter,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        // Studio ambient vinyl/prism placeholder when song has no cover art
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width * 0.5f
          val cy = size.height * 0.46f
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                fallbackSky.copy(alpha = 0.36f),
                fallbackMid.copy(alpha = 0.16f),
                Color.Transparent
              ),
              center = Offset(cx, cy),
              radius = size.minDimension * 0.52f
            ),
            radius = size.minDimension * 0.52f,
            center = Offset(cx, cy)
          )
          val ringRadii = listOf(0.18f, 0.28f, 0.38f)
          ringRadii.forEachIndexed { idx, frac ->
            drawCircle(
              color = Color.White.copy(alpha = 0.16f - idx * 0.04f),
              radius = size.minDimension * frac,
              center = Offset(cx, cy),
              style = Stroke(width = 1.4.dp.toPx())
            )
          }
        }
      }
    }
  }
}

@Stable
private class CinematicScrubState {
  var isScrubbing by mutableStateOf(false)
  var scrubFraction by mutableFloatStateOf(0f)
}

@Composable
private fun rememberCinematicLeafPositionMs(
  songId: String,
  isPlaying: Boolean,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  reducedMotion: Boolean
): Long {
  val latestProvider by rememberUpdatedState(positionProvider)
  var livePositionMs by remember(songId) { mutableLongStateOf(initialPositionMs.coerceAtLeast(0L)) }
  LaunchedEffect(songId, isPlaying, reducedMotion) {
    if (!isPlaying || reducedMotion) {
      while (true) {
        val current = latestProvider().coerceAtLeast(0L)
        if (current != livePositionMs) {
          livePositionMs = current
        }
        delay(200L)
      }
    } else {
      while (true) {
        withFrameNanos {
          livePositionMs = latestProvider().coerceAtLeast(0L)
        }
      }
    }
  }
  return livePositionMs
}

@Composable
private fun CinematicLiveCurvedDial(
  songId: String,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  scrubState: CinematicScrubState,
  arcGeo: ArcCircleGeometry,
  durationMs: Long,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  beatEnergy: Float,
  spectrumBars: FloatArray,
  bpm: Int,
  glowColor: Color,
  onCoverTap: () -> Unit,
  onCoverSwipeNext: () -> Unit,
  onCoverSwipePrevious: () -> Unit,
  onSeek: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  val livePositionMs = rememberCinematicLeafPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    reducedMotion = reducedMotion
  )
  val playbackFraction = (livePositionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
  val displayedFraction = if (scrubState.isScrubbing) scrubState.scrubFraction else playbackFraction
  val displayedPositionMs = if (scrubState.isScrubbing) {
    (scrubState.scrubFraction * durationMs).roundToLong()
  } else {
    livePositionMs
  }
  CinematicCurvedDialLayer(
    arcGeo = arcGeo,
    progress = displayedFraction,
    displayedPositionMs = displayedPositionMs,
    durationMs = durationMs,
    isPlaying = isPlaying,
    isScrubbing = scrubState.isScrubbing,
    reducedMotion = reducedMotion,
    beatEnergy = beatEnergy,
    spectrumBars = spectrumBars,
    bpm = bpm,
    glowColor = glowColor,
    onCoverTap = onCoverTap,
    onCoverSwipeNext = onCoverSwipeNext,
    onCoverSwipePrevious = onCoverSwipePrevious,
    onScrubStart = { frac ->
      scrubState.isScrubbing = true
      scrubState.scrubFraction = frac
    },
    onScrubMove = { frac ->
      scrubState.scrubFraction = frac
    },
    onScrubCommit = { frac ->
      scrubState.isScrubbing = false
      onSeek((frac * durationMs).roundToLong())
    },
    modifier = modifier
  )
}

@Composable
private fun CinematicLiveKaraokeLyrics(
  songId: String,
  initialPositionMs: Long,
  positionProvider: () -> Long,
  scrubState: CinematicScrubState,
  safeDurationMs: Long,
  isPlaying: Boolean,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  currentFontSize: TextUnit,
  nextFontSize: TextUnit,
  glowColor: Color,
  reducedMotion: Boolean,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  khmerLyricsFont: KhmerLyricsFont,
  onSeekToLine: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  modifier: Modifier = Modifier
) {
  val livePositionMs = rememberCinematicLeafPositionMs(
    songId = songId,
    isPlaying = isPlaying,
    initialPositionMs = initialPositionMs,
    positionProvider = positionProvider,
    reducedMotion = reducedMotion
  )
  val displayedPositionMs = if (scrubState.isScrubbing) {
    (scrubState.scrubFraction * safeDurationMs).roundToLong()
  } else {
    livePositionMs
  }
  CinematicKaraokeLyricsBlock(
    lyricsResult = lyricsResult,
    positionMs = displayedPositionMs,
    lyricOffsetMs = lyricOffsetMs,
    currentFontSize = currentFontSize,
    nextFontSize = nextFontSize,
    glowColor = glowColor,
    reducedMotion = reducedMotion,
    khmerTranslationState = khmerTranslationState,
    khmerLyricsFont = khmerLyricsFont,
    onSeekToLine = onSeekToLine,
    onRetryLyrics = onRetryLyrics,
    modifier = modifier
  )
}

@Composable
private fun CinematicCurvedDialLayer(
  arcGeo: ArcCircleGeometry,
  progress: Float,
  displayedPositionMs: Long,
  durationMs: Long,
  isPlaying: Boolean = false,
  isScrubbing: Boolean,
  reducedMotion: Boolean = false,
  beatEnergy: Float = 0f,
  spectrumBars: FloatArray = FloatArray(20),
  bpm: Int = 122,
  glowColor: Color = Color(0xFFDCE7FF),
  onCoverTap: () -> Unit,
  onCoverSwipeNext: () -> Unit,
  onCoverSwipePrevious: () -> Unit,
  onScrubStart: (Float) -> Unit,
  onScrubMove: (Float) -> Unit,
  onScrubCommit: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val textMeasurer = rememberTextMeasurer()
  val smoothedTickLevels = remember { FloatArray(135) }
  val latestProgress by rememberUpdatedState(progress)
  val latestIsScrubbing by rememberUpdatedState(isScrubbing)
  val latestOnCoverTap by rememberUpdatedState(onCoverTap)
  val latestOnCoverSwipeNext by rememberUpdatedState(onCoverSwipeNext)
  val latestOnCoverSwipePrevious by rememberUpdatedState(onCoverSwipePrevious)
  val latestOnScrubStart by rememberUpdatedState(onScrubStart)
  val latestOnScrubMove by rememberUpdatedState(onScrubMove)
  val latestOnScrubCommit by rememberUpdatedState(onScrubCommit)

  var lastHapticStep by remember { mutableIntStateOf(-1) }
  var dragFrac by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
  var draggingTarget by remember { mutableIntStateOf(0) } // 0=none, 1=dial, 2=cover-swipe
  var coverSwipeAccumX by remember { mutableFloatStateOf(0f) }

  val timeCurrentText = remember(displayedPositionMs) { formatCinematicTime(displayedPositionMs) }
  val timeTotalText = remember(durationMs) { formatCinematicTime(durationMs) }

  val currentTimeStyle = remember {
    TextStyle(
      fontFamily = CinematicOutfitFamily,
      fontWeight = FontWeight.Bold,
      fontSize = 12.5.sp,
      color = Color.White
    )
  }
  val totalTimeStyle = remember {
    TextStyle(
      fontFamily = CinematicOutfitFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.sp,
      color = Color.White.copy(alpha = 0.72f)
    )
  }

  val dialTouchHalfBandPx = with(density) { 64.dp.toPx() }
  val coverSwipeThresholdPx = with(density) { 72.dp.toPx() }

  Box(
    modifier = modifier.pointerInput(arcGeo) {
      detectHorizontalDragGestures(
        onDragStart = { startOffset ->
          val distFromArc = hypot(startOffset.x - arcGeo.cx, startOffset.y - arcGeo.cy)
          if (abs(distFromArc - arcGeo.radius) <= dialTouchHalfBandPx) {
            draggingTarget = 1
            dragFrac = latestProgress.coerceIn(0f, 1f)
            lastHapticStep = (dragFrac * 40f).roundToInt()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            latestOnScrubStart(dragFrac)
          } else if (distFromArc < arcGeo.radius - dialTouchHalfBandPx) {
            draggingTarget = 2
            coverSwipeAccumX = 0f
          } else {
            draggingTarget = 0
          }
        },
        onHorizontalDrag = { change, dragAmount ->
          when (draggingTarget) {
            1 -> {
              if (!latestIsScrubbing) return@detectHorizontalDragGestures
              change.consume()
              // Pulling the ruler ticks left advances forward through the track; dragging on arc seeks cleanly
              val deltaFrac = -dragAmount / (size.width * 1.15f).coerceAtLeast(1f)
              val next = (dragFrac + deltaFrac).coerceIn(0f, 1f)
              dragFrac = next
              val step = (next * 40f).roundToInt()
              if (step != lastHapticStep) {
                lastHapticStep = step
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              latestOnScrubMove(next)
            }
            2 -> {
              change.consume()
              coverSwipeAccumX += dragAmount
            }
          }
        },
        onDragEnd = {
          when (draggingTarget) {
            1 -> if (latestIsScrubbing) latestOnScrubCommit(dragFrac)
            2 -> {
              if (coverSwipeAccumX <= -coverSwipeThresholdPx) {
                latestOnCoverSwipeNext()
              } else if (coverSwipeAccumX >= coverSwipeThresholdPx) {
                latestOnCoverSwipePrevious()
              }
            }
          }
          draggingTarget = 0
          coverSwipeAccumX = 0f
        },
        onDragCancel = {
          if (draggingTarget == 1 && latestIsScrubbing) {
            latestOnScrubCommit(dragFrac)
          }
          draggingTarget = 0
          coverSwipeAccumX = 0f
        }
      )
    }.pointerInput(arcGeo) {
      detectTapGestures { tapOffset ->
        val distFromArc = hypot(tapOffset.x - arcGeo.cx, tapOffset.y - arcGeo.cy)
        if (abs(distFromArc - arcGeo.radius) <= dialTouchHalfBandPx) {
          val tapDeg = Math.toDegrees(
            atan2((tapOffset.y - arcGeo.cy).toDouble(), (tapOffset.x - arcGeo.cx).toDouble())
          ).toFloat()
          val startDeg = arcGeo.leftAngleDeg - 1.8f
          val endDeg = arcGeo.rightAngleDeg + 2.4f
          val frac = ((tapDeg - startDeg) / (endDeg - startDeg)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          latestOnScrubStart(frac)
          latestOnScrubCommit(frac)
        } else if (distFromArc < arcGeo.radius - dialTouchHalfBandPx) {
          latestOnCoverTap()
        }
      }
    }.testTag("np_cinematic_arc_dial")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (size.width <= 4f || size.height <= 4f) return@Canvas

      // 1. Thin inner progress arc just inside the curved edge
      val innerProgressRadius = (arcGeo.radius - 26.dp.toPx()).coerceAtLeast(40f)
      val arcStartDeg = arcGeo.leftAngleDeg - 2.2f
      val arcEndDeg = arcGeo.rightAngleDeg + 3.0f
      val totalSweepDeg = arcEndDeg - arcStartDeg // negative: rises up-right
      val clampedProgress = progress.coerceIn(0f, 1f)
      val playheadDeg = arcStartDeg + totalSweepDeg * clampedProgress
      val playheadRad = Math.toRadians(playheadDeg.toDouble())

      // Dim remaining arc
      drawArc(
        color = Color.White.copy(alpha = 0.28f),
        startAngle = arcStartDeg,
        sweepAngle = totalSweepDeg,
        useCenter = false,
        topLeft = Offset(arcGeo.cx - innerProgressRadius, arcGeo.cy - innerProgressRadius),
        size = androidx.compose.ui.geometry.Size(innerProgressRadius * 2f, innerProgressRadius * 2f),
        style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
      )

      // Bright white played arc
      drawArc(
        color = Color.White,
        startAngle = arcStartDeg,
        sweepAngle = totalSweepDeg * clampedProgress,
        useCenter = false,
        topLeft = Offset(arcGeo.cx - innerProgressRadius, arcGeo.cy - innerProgressRadius),
        size = androidx.compose.ui.geometry.Size(innerProgressRadius * 2f, innerProgressRadius * 2f),
        style = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round)
      )

      // Small beat-reactive glowing dot at playhead
      val dotCenter = Offset(
        arcGeo.cx + (cos(playheadRad) * innerProgressRadius).toFloat(),
        arcGeo.cy + (sin(playheadRad) * innerProgressRadius).toFloat()
      )
      val haloAlpha = if (isScrubbing) 0.76f else (0.42f + 0.30f * beatEnergy).coerceAtMost(0.86f)
      val haloRadius = (if (isScrubbing) 10.5f else 7.4f + 4.5f * beatEnergy).dp.toPx()
      drawCircle(
        color = glowColor.copy(alpha = haloAlpha),
        radius = haloRadius,
        center = dotCenter
      )
      drawCircle(
        color = Color.White,
        radius = (if (isScrubbing) 4.4f else 3.4f + 0.8f * beatEnergy).dp.toPx(),
        center = dotCenter
      )

      // 2. Rotated playhead time riding along the arc + total time at arc end
      val labelRadius = innerProgressRadius + 13.dp.toPx()
      val clampedLabelDeg = playheadDeg.coerceIn(arcEndDeg + 4.8f, arcStartDeg - 2.6f)
      val clampedLabelRad = Math.toRadians(clampedLabelDeg.toDouble())
      val curMeasure = textMeasurer.measure(timeCurrentText, style = currentTimeStyle)
      val labelPivot = Offset(
        arcGeo.cx + (cos(clampedLabelRad) * labelRadius).toFloat(),
        arcGeo.cy + (sin(clampedLabelRad) * labelRadius).toFloat()
      )
      withTransform({
        rotate(degrees = clampedLabelDeg - 90f, pivot = labelPivot)
      }) {
        drawText(
          textLayoutResult = curMeasure,
          topLeft = Offset(
            labelPivot.x - curMeasure.size.width * 0.5f,
            labelPivot.y - curMeasure.size.height * 0.5f
          )
        )
      }

      if (abs(clampedLabelDeg - arcEndDeg) > 4.2f) {
        val endRad = Math.toRadians((arcEndDeg + 0.6f).toDouble())
        val totalMeasure = textMeasurer.measure(timeTotalText, style = totalTimeStyle)
        val endPivot = Offset(
          arcGeo.cx + (cos(endRad) * labelRadius).toFloat(),
          arcGeo.cy + (sin(endRad) * labelRadius).toFloat()
        )
        withTransform({
          rotate(degrees = (arcEndDeg + 0.6f) - 90f, pivot = endPivot)
        }) {
          drawText(
            textLayoutResult = totalMeasure,
            topLeft = Offset(
              endPivot.x - totalMeasure.size.width * 0.72f,
              endPivot.y - totalMeasure.size.height * 0.5f
            )
          )
        }
      }

      // 3. Larger concentric radial ruler tick marks with ordered sequential beat bounce ("ញាក់ មាន លំដាប់លំដោយ")
      val tickStartRadius = arcGeo.radius + 14.dp.toPx()
      val shortTickLen = 15.dp.toPx()
      val fifthTickLen = 25.dp.toPx()
      val tickStrokePx = 2.4.dp.toPx()

      val totalVirtualTicks = 135
      val visibleTickSpan = 23f
      val arcLeftRad = Math.toRadians(arcGeo.leftAngleDeg.toDouble()).toFloat()
      val arcRightRad = Math.toRadians(arcGeo.rightAngleDeg.toDouble()).toFloat()
      val arcRadRange = (arcLeftRad - arcRightRad).coerceAtLeast(0.01f)
      val midAngleRad = (arcLeftRad + arcRightRad) * 0.5f
      val tickAngleStep = (arcRadRange / visibleTickSpan).coerceAtLeast(0.012f)
      val scrollTickIndex = clampedProgress * (totalVirtualTicks - 1)

      val minDrawAngle = arcRightRad - 0.08f
      val maxDrawAngle = arcLeftRad + 0.08f

      val beatCycle = (displayedPositionMs / 1000f) * (bpm.coerceIn(55, 200) / 60f)
      val waveHead = (beatCycle * 0.55f) % 1.36f - 0.18f
      val downbeatDecay = (1f - (beatCycle % 1f)).coerceIn(0f, 1f)
      val downbeatSnap = downbeatDecay * downbeatDecay * downbeatDecay

      for (i in 0 until totalVirtualTicks) {
        val angleRad = midAngleRad - (i - scrollTickIndex) * tickAngleStep
        if (angleRad < minDrawAngle || angleRad > maxDrawAngle) continue

        val isFifth = i % 5 == 0
        val baseTickLen = if (isFifth) fifthTickLen else shortTickLen
        val cosA = cos(angleRad)
        val sinA = sin(angleRad)

        val screenPosT = ((arcLeftRad - angleRad) / arcRadRange).coerceIn(0f, 1f)

        var specEnergy = 0f
        if (isPlaying && !reducedMotion && spectrumBars.isNotEmpty()) {
          val lastBar = (spectrumBars.size - 1).coerceAtLeast(1)
          val posF = screenPosT * lastBar.toFloat()
          val bCenter = posF.roundToInt().coerceIn(0, lastBar)
          val bLeft = (bCenter - 1).coerceAtLeast(0)
          val bRight = (bCenter + 1).coerceAtMost(lastBar)
          specEnergy = (spectrumBars[bLeft] * 0.24f + spectrumBars[bCenter] * 0.52f + spectrumBars[bRight] * 0.24f)
            .coerceIn(0f, 1f)
        }

        val targetBounce = if (isPlaying && !reducedMotion) {
          val distWave = screenPosT - waveHead
          val cascadeCrest = exp((-distWave * distWave) / 0.036f)
          val orderedContour = specEnergy * (0.52f + 0.48f * cascadeCrest)
          val rhythmicSweep = (0.28f + 0.72f * beatEnergy) * (cascadeCrest * 0.56f + downbeatSnap * 0.44f)
          (orderedContour * 0.68f + rhythmicSweep * 0.58f).coerceIn(0f, 1.32f)
        } else {
          0f
        }

        val prevLevel = smoothedTickLevels[i]
        val smoothLevel = if (targetBounce > prevLevel) {
          prevLevel + (targetBounce - prevLevel) * 0.44f
        } else {
          prevLevel + (targetBounce - prevLevel) * 0.16f
        }
        smoothedTickLevels[i] = smoothLevel

        val distFromCenter = abs(angleRad - midAngleRad) / (arcRadRange * 0.55f).coerceAtLeast(0.1f)
        val edgeFade = (1f - distFromCenter * 0.24f).coerceIn(0.45f, 1f)
        val baseAlpha = if (isFifth) 0.90f else 0.70f

        val extraLen = (if (isFifth) 18.dp.toPx() else 13.dp.toPx()) * smoothLevel
        val radialKick = 2.6.dp.toPx() * smoothLevel
        val rStart = tickStartRadius + radialKick
        val rEnd = rStart + baseTickLen + extraLen

        val startPt = Offset(
          arcGeo.cx + cosA * rStart,
          arcGeo.cy + sinA * rStart
        )
        val endPt = Offset(
          arcGeo.cx + cosA * rEnd,
          arcGeo.cy + sinA * rEnd
        )

        if (smoothLevel > 0.14f) {
          drawLine(
            color = glowColor.copy(alpha = (0.34f * smoothLevel * edgeFade).coerceAtMost(0.42f)),
            start = startPt,
            end = endPt,
            strokeWidth = tickStrokePx * 2.4f,
            cap = StrokeCap.Round
          )
        }

        drawLine(
          color = Color.White.copy(alpha = ((baseAlpha + 0.26f * smoothLevel) * edgeFade).coerceIn(0.28f, 1f)),
          start = startPt,
          end = endPt,
          strokeWidth = tickStrokePx + 0.55.dp.toPx() * smoothLevel,
          cap = StrokeCap.Round
        )
      }
    }
  }
}

@Composable
private fun CinematicKaraokeLyricsBlock(
  lyricsResult: LyricsResult?,
  positionMs: Long,
  lyricOffsetMs: Long,
  currentFontSize: TextUnit,
  nextFontSize: TextUnit,
  glowColor: Color = Color(0xFFDCE7FF),
  reducedMotion: Boolean,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  khmerLyricsFont: KhmerLyricsFont,
  onSeekToLine: (Long) -> Unit = {},
  onRetryLyrics: () -> Unit,
  modifier: Modifier = Modifier
) {
  val syncedLines: List<LyricLine> = lyricsResult?.synced.orEmpty()
  val plainLines = remember(lyricsResult?.plain) {
    lyricsResult?.plain
      .orEmpty()
      .lines()
      .map { it.trim() }
      .filter { it.isNotEmpty() && !it.startsWith("No lyrics found", ignoreCase = true) }
  }

  val effectivePos = (positionMs + lyricOffsetMs).coerceAtLeast(0L)
  val activeIndex = remember(syncedLines, effectivePos) {
    if (syncedLines.isEmpty()) -1
    else syncedLines.indexOfLast { it.timestampMs <= effectivePos + 140L }.coerceAtLeast(0)
  }

  if (lyricsResult == null) {
    Row(
      modifier = modifier,
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(18.dp),
        strokeWidth = 2.dp,
        color = Color.White.copy(alpha = 0.8f)
      )
      Text(
        text = stringResource(id = R.string.finding_lyrics),
        style = TextStyle(
          fontFamily = CinematicOutfitFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 18.sp
        ),
        color = Color.White.copy(alpha = 0.72f)
      )
    }
    return
  }

  if (syncedLines.isEmpty() && plainLines.isEmpty()) {
    Row(
      modifier = modifier
        .clip(RoundedCornerShape(50))
        .clickable(onClick = onRetryLyrics)
        .padding(vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Icon(
        imageVector = Icons.Rounded.Refresh,
        contentDescription = stringResource(id = R.string.lyrics_retry_search),
        tint = Color.White.copy(alpha = 0.72f),
        modifier = Modifier.size(18.dp)
      )
      Text(
        text = stringResource(id = R.string.lyrics_retry_search),
        style = TextStyle(
          fontFamily = CinematicOutfitFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 18.sp
        ),
        color = Color.White.copy(alpha = 0.72f)
      )
    }
    return
  }

  if (syncedLines.isEmpty()) {
    val line1 = plainLines.getOrNull(0).orEmpty()
    val line2 = plainLines.getOrNull(1).orEmpty()
    val line1IsKhmer = remember(line1) { containsKhmerScript(line1) }
    val line2IsKhmer = remember(line2) { containsKhmerScript(line2) }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
      if (line1IsKhmer) {
        Text(
          text = rememberKhmerLyricsText(
            text = line1,
            khmerLyricsFont = khmerLyricsFont,
            baseFontSize = currentFontSize,
            isBold = false,
            fontWeight = FontWeight.SemiBold
          ),
          style = TextStyle(
            fontSize = currentFontSize,
            lineHeight = currentFontSize * 1.48f,
            letterSpacing = 0.sp
          ),
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      } else {
        Text(
          text = line1,
          style = TextStyle(
            fontFamily = CinematicOutfitFamily,
            fontWeight = FontWeight.Bold,
            fontSize = currentFontSize,
            lineHeight = currentFontSize * 1.18f,
            letterSpacing = (-0.4).sp
          ),
          color = Color.White,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
      if (line2.isNotEmpty()) {
        if (line2IsKhmer) {
          Text(
            text = rememberKhmerLyricsText(
              text = line2,
              khmerLyricsFont = khmerLyricsFont,
              baseFontSize = nextFontSize,
              isBold = false,
              fontWeight = FontWeight.Normal
            ),
            style = TextStyle(
              fontSize = nextFontSize,
              lineHeight = nextFontSize * 1.42f,
              letterSpacing = 0.sp
            ),
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
          )
        } else {
          val nextMod = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(0.6.dp)
          } else {
            Modifier
          }
          Text(
            text = line2,
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = nextFontSize,
              lineHeight = nextFontSize * 1.16f,
              letterSpacing = (-0.3).sp
            ),
            color = Color.White.copy(alpha = 0.38f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = nextMod
          )
        }
      }
    }
    return
  }

  val lyricConveyorEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  var lastActiveIdx by remember(syncedLines) { mutableIntStateOf(activeIndex) }
  var outgoingLineIdx by remember(syncedLines) { mutableIntStateOf(-1) }
  var transitionDir by remember(syncedLines) { mutableIntStateOf(1) }
  val conveyorAnim = remember(syncedLines) { Animatable(1f) }

  LaunchedEffect(activeIndex, reducedMotion) {
    if (reducedMotion || activeIndex == lastActiveIdx) {
      lastActiveIdx = activeIndex
      outgoingLineIdx = -1
      conveyorAnim.snapTo(1f)
    } else {
      outgoingLineIdx = lastActiveIdx
      transitionDir = if (activeIndex > lastActiveIdx) 1 else -1
      lastActiveIdx = activeIndex
      conveyorAnim.snapTo(0f)
      conveyorAnim.animateTo(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 480, easing = lyricConveyorEasing)
      )
      outgoingLineIdx = -1
    }
  }

  val conveyorP = conveyorAnim.value.coerceIn(0f, 1f)
  val currentLine = syncedLines.getOrNull(activeIndex) ?: return
  val nextLine = syncedLines.getOrNull(activeIndex + 1)
  val prevLine = if (outgoingLineIdx in syncedLines.indices && outgoingLineIdx != activeIndex) {
    syncedLines[outgoingLineIdx]
  } else {
    null
  }

  val nextTs = nextLine?.timestampMs ?: (currentLine.timestampMs + 3400L)
  val lineDuration = (nextTs - currentLine.timestampMs).coerceIn(650L, 9000L)
  val lineProgress = if (effectivePos < currentLine.timestampMs) {
    0f
  } else {
    ((effectivePos - currentLine.timestampMs).toFloat() / lineDuration.toFloat()).coerceIn(0f, 1f)
  }

  val khmerSub = remember(activeIndex, currentLine.text, khmerTranslationState) {
    if (!khmerTranslationState.enabled) null
    else {
      khmerTranslationState.translationsByLineIndex[activeIndex]?.takeIf { it.isNotBlank() }
        ?: khmerTranslationState.translationsByOriginalLine[currentLine.text.trim()]?.takeIf { it.isNotBlank() }
    }
  }

  val currentIsKhmer = remember(currentLine.text) { containsKhmerScript(currentLine.text) }
  val wordTokens = remember(currentLine.text) {
    buildCinematicWordTokens(currentLine.text)
  }
  val useFlowWords = remember(currentLine.text, wordTokens, currentIsKhmer) {
    wordTokens.size > 1 && !currentIsKhmer
  }

  Box(
    modifier = modifier
      .clipToBounds()
      .padding(vertical = 4.dp)
  ) {
    // Outgoing previous line smoothly drifting upward and dissolving out of the spotlight
    if (prevLine != null && conveyorP < 0.96f && !reducedMotion) {
      val prevIsKhmer = remember(prevLine.text) { containsKhmerScript(prevLine.text) }
      val exitAlpha = ((1f - conveyorP) * (1f - conveyorP)).coerceIn(0f, 1f) * 0.72f
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer {
            alpha = exitAlpha
            translationY = -transitionDir * conveyorP * 34.dp.toPx()
          }
      ) {
        if (prevIsKhmer) {
          Text(
            text = rememberKhmerLyricsText(
              text = prevLine.text,
              khmerLyricsFont = khmerLyricsFont,
              baseFontSize = currentFontSize,
              isBold = false,
              fontWeight = FontWeight.SemiBold
            ),
            style = TextStyle(
              fontSize = currentFontSize,
              lineHeight = currentFontSize * 1.48f,
              letterSpacing = 0.sp
            ),
            color = Color.White,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
          )
        } else {
          Text(
            text = prevLine.text,
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.Bold,
              fontSize = currentFontSize,
              lineHeight = currentFontSize * 1.20f,
              letterSpacing = (-0.3).sp
            ),
            color = Color.White,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }

    Column(
      verticalArrangement = Arrangement.spacedBy(10.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      // Current hero line physically gliding upward from the next-line slot into active focus
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .graphicsLayer {
            if (!reducedMotion) {
              alpha = 0.48f + 0.52f * conveyorP
              translationY = transitionDir * (1f - conveyorP) * 32.dp.toPx()
            }
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { onSeekToLine(currentLine.timestampMs) }
          )
      ) {
        if (useFlowWords) {
          CinematicFlowKaraokeLine(
            tokens = wordTokens,
            lineProgress = lineProgress,
            fontSize = currentFontSize,
            glowColor = glowColor,
            reducedMotion = reducedMotion
          )
        } else if (currentIsKhmer) {
          // Crisp bundled Khmer typography with accent-to-white luminance sweep (0sp spacing, zero blur)
          val wipeBrush = remember(lineProgress, glowColor, reducedMotion) {
            buildCinematicWipeBrush(
              wordProgress = if (reducedMotion) 1f else lineProgress,
              glowColor = glowColor,
              unlitAlpha = 0.56f
            )
          }
          val khmerLineText = rememberKhmerLyricsText(
            text = currentLine.text,
            khmerLyricsFont = khmerLyricsFont,
            baseFontSize = currentFontSize,
            isBold = false,
            fontWeight = FontWeight.SemiBold
          )
          val activeBuoyancy = if (reducedMotion) 0f else sin(lineProgress * PI).toFloat().coerceIn(0f, 1f)
          Text(
            text = khmerLineText,
            style = TextStyle(
              fontSize = currentFontSize,
              lineHeight = currentFontSize * 1.48f,
              letterSpacing = 0.sp,
              brush = wipeBrush
            ),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
              translationY = (-1.6f * activeBuoyancy).dp.toPx()
            }
          )
        } else {
          val wipeBrush = remember(lineProgress, glowColor, reducedMotion) {
            buildCinematicWipeBrush(
              wordProgress = if (reducedMotion) 1f else lineProgress,
              glowColor = glowColor,
              unlitAlpha = 0.36f
            )
          }
          val activeGlow = if (reducedMotion) 0f else sin(lineProgress * PI).toFloat().coerceIn(0f, 1f)
          Text(
            text = currentLine.text,
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.Bold,
              fontSize = currentFontSize,
              lineHeight = currentFontSize * 1.24f,
              letterSpacing = (-0.3).sp,
              brush = wipeBrush,
              shadow = if (activeGlow > 0.05f) {
                Shadow(
                  color = glowColor.copy(alpha = 0.46f * activeGlow),
                  offset = Offset.Zero,
                  blurRadius = 16f * activeGlow
                )
              } else null
            ),
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.graphicsLayer {
              translationY = (-2.0f * activeGlow).dp.toPx()
            }
          )
        }
      }

      if (!khmerSub.isNullOrBlank()) {
        val khmerText = rememberKhmerLyricsText(
          text = khmerSub,
          khmerLyricsFont = khmerLyricsFont,
          baseFontSize = 15.5.sp,
          isBold = false,
          fontWeight = FontWeight.Normal
        )
        Text(
          text = khmerText,
          style = TextStyle(
            fontSize = 15.5.sp,
            lineHeight = 23.sp,
            letterSpacing = 0.sp
          ),
          color = Color.White.copy(alpha = 0.86f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.graphicsLayer {
            if (!reducedMotion) {
              alpha = 0.50f + 0.50f * conveyorP
              translationY = transitionDir * (1f - conveyorP) * 26.dp.toPx()
            }
          }
        )
      }

      if (nextLine != null && nextLine.text.isNotBlank()) {
        val nextIsKhmer = remember(nextLine.text) { containsKhmerScript(nextLine.text) }
        val baseNextModifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .graphicsLayer {
            if (!reducedMotion) {
              alpha = 0.22f + 0.78f * conveyorP
              translationY = transitionDir * (1f - conveyorP) * 20.dp.toPx()
            }
          }
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = { onSeekToLine(nextLine.timestampMs) }
          )
        if (nextIsKhmer) {
          Text(
            text = rememberKhmerLyricsText(
              text = nextLine.text,
              khmerLyricsFont = khmerLyricsFont,
              baseFontSize = nextFontSize,
              isBold = false,
              fontWeight = FontWeight.Normal
            ),
            style = TextStyle(
              fontSize = nextFontSize,
              lineHeight = nextFontSize * 1.42f,
              letterSpacing = 0.sp
            ),
            color = Color.White.copy(alpha = 0.56f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = baseNextModifier
          )
        } else {
          val nextModifier = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(0.5.dp)
          } else {
            Modifier
          }).then(baseNextModifier)
          Text(
            text = nextLine.text,
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = nextFontSize,
              lineHeight = nextFontSize * 1.18f,
              letterSpacing = (-0.25).sp
            ),
            color = Color.White.copy(alpha = 0.42f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = nextModifier
          )
        }
      }
    }
  }
}

private fun containsKhmerScript(text: String): Boolean {
  return text.any { ch -> ch in '\u1780'..'\u17FF' || ch in '\u19E0'..'\u19FF' }
}

private data class CinematicWordToken(
  val text: String,
  val startFrac: Float,
  val endFrac: Float
)

private fun buildCinematicWordTokens(line: String): List<CinematicWordToken> {
  val trimmed = line.trim()
  if (trimmed.isEmpty()) return emptyList()
  val matches = Regex("\\S+").findAll(trimmed).toList()
  if (matches.isEmpty()) return emptyList()
  val totalLen = trimmed.length.coerceAtLeast(1).toFloat()
  return matches.map { match ->
    val start = (match.range.first / totalLen).coerceIn(0f, 0.96f)
    val end = ((match.range.last + 1) / totalLen).coerceIn(start + 0.03f, 1f)
    CinematicWordToken(
      text = match.value,
      startFrac = start,
      endFrac = end
    )
  }
}

private fun buildCinematicWipeBrush(
  wordProgress: Float,
  glowColor: Color = Color(0xFFDCE7FF),
  unlitAlpha: Float = 0.36f
): Brush {
  val clamped = wordProgress.coerceIn(0f, 1f)
  val crestTint = lerp(glowColor, Color.White, 0.34f)
  return when {
    clamped <= 0.01f -> SolidColor(Color.White.copy(alpha = unlitAlpha))
    clamped >= 0.99f -> SolidColor(Color.White)
    else -> {
      val feather = 0.22f
      val s0 = (clamped - feather).coerceIn(0.01f, 0.90f)
      val sMid = (clamped - feather * 0.15f).coerceIn(s0 + 0.02f, 0.95f)
      val s1 = (clamped + feather * 0.65f).coerceIn(sMid + 0.02f, 0.99f)
      Brush.horizontalGradient(
        0.0f to Color.White,
        s0 to Color.White,
        sMid to crestTint,
        s1 to Color.White.copy(alpha = unlitAlpha),
        1.0f to Color.White.copy(alpha = unlitAlpha)
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CinematicFlowKaraokeLine(
  tokens: List<CinematicWordToken>,
  lineProgress: Float,
  fontSize: TextUnit,
  glowColor: Color,
  reducedMotion: Boolean
) {
  val spaceBetweenWords = remember(fontSize) { (fontSize.value * 0.28f).dp }

  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(spaceBetweenWords),
    verticalArrangement = Arrangement.spacedBy(2.dp),
    modifier = Modifier.fillMaxWidth()
  ) {
    tokens.forEach { token ->
      val span = (token.endFrac - token.startFrac).coerceAtLeast(0.02f)
      val wordProgress = if (reducedMotion) 1f else ((lineProgress - token.startFrac) / span).coerceIn(0f, 1f)
      val wordCenter = (token.startFrac + token.endFrac) * 0.5f
      val waveDist = lineProgress - wordCenter
      // Smooth continuous Gaussian wave across neighboring words (pure vertical float — ZERO word zoom collision)
      val waveCrest = if (reducedMotion || lineProgress <= 0.005f || lineProgress >= 0.995f) {
        0f
      } else {
        exp((-waveDist * waveDist) / 0.020f).coerceIn(0f, 1f)
      }
      val brush = remember(wordProgress, glowColor) {
        buildCinematicWipeBrush(wordProgress, glowColor = glowColor, unlitAlpha = 0.36f)
      }

      Text(
        text = token.text,
        style = TextStyle(
          fontFamily = CinematicOutfitFamily,
          fontWeight = FontWeight.Bold,
          fontSize = fontSize,
          lineHeight = fontSize * 1.22f,
          letterSpacing = (-0.25).sp,
          brush = brush,
          shadow = if (waveCrest > 0.06f) {
            Shadow(
              color = glowColor.copy(alpha = 0.56f * waveCrest),
              offset = Offset.Zero,
              blurRadius = 18f * waveCrest
            )
          } else null
        ),
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.graphicsLayer {
          translationY = (-3.2f * waveCrest).dp.toPx()
        }
      )
    }
  }
}

@Composable
private fun CinematicTopGlassOrb(
  icon: ImageVector,
  contentDescription: String,
  hazeState: HazeState,
  reducedMotion: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.88f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.68f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "cinematic_top_orb_press"
  )
  val liquidGlass = LocalAurixLiquidGlass.current
  val effectiveBlurDp = (if (reducedMotion) liquidGlass.blurRadiusDp.coerceIn(0f, 10f) else liquidGlass.blurRadiusDp.coerceIn(0f, 40f)).dp
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val frostStyle = remember(effectiveBlurDp, glassFraction) {
    HazeStyle(
      backgroundColor = Color.Black.copy(alpha = androidx.compose.ui.util.lerp(0.05f, 0.34f, glassFraction)),
      tint = HazeTint(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.04f, 0.18f, glassFraction))),
      blurRadius = effectiveBlurDp
    )
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .size(38.dp)
      .clip(CircleShape)
      .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
          Modifier.hazeChild(state = hazeState, style = frostStyle)
        } else {
          Modifier
        }
      )
      .background(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.05f, 0.18f, glassFraction)))
      .border(
        width = 0.85.dp,
        brush = Brush.verticalGradient(
          listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.08f))
        ),
        shape = CircleShape
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
      )
      .testTag(testTag)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White.copy(alpha = 0.92f),
      modifier = Modifier.size(20.dp)
    )
  }
}

@Composable
private fun CinematicDockIconButton(
  icon: ImageVector,
  contentDescription: String,
  iconTint: Color,
  iconScale: Float = 1f,
  isActive: Boolean = false,
  activeTint: Color = Color.White,
  reducedMotion: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.86f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.66f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "cinematic_dock_btn_press"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .size(40.dp)
      .clip(CircleShape)
      .background(
        if (isActive) activeTint.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.08f)
      )
      .border(
        width = 0.75.dp,
        color = if (isActive) activeTint.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.14f),
        shape = CircleShape
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
      )
      .testTag(testTag)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = iconTint,
      modifier = Modifier
        .size(19.dp)
        .graphicsLayer {
          scaleX = iconScale
          scaleY = iconScale
        }
    )
  }
}

@Composable
private fun CinematicGlassControlDock(
  isPlaying: Boolean,
  repeatEnabled: Boolean,
  khmerEnabled: Boolean,
  moodDeep: Color,
  moodDeepest: Color,
  moodRim: Color,
  beatEnergy: Float,
  hazeState: HazeState,
  reducedMotion: Boolean,
  onToggleRepeat: () -> Unit,
  onPrevious: () -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onToggleKhmer: () -> Unit
) {
  val liquidGlass = LocalAurixLiquidGlass.current
  val effectiveBlurDp = (if (reducedMotion) liquidGlass.blurRadiusDp.coerceIn(0f, 10f) else liquidGlass.blurRadiusDp.coerceIn(0f, 40f)).dp
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val dockFrostStyle = remember(moodDeep, effectiveBlurDp, glassFraction) {
    HazeStyle(
      backgroundColor = moodDeep.copy(alpha = androidx.compose.ui.util.lerp(0.08f, 0.56f, glassFraction)),
      tint = HazeTint(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.04f, 0.18f, glassFraction))),
      blurRadius = effectiveBlurDp
    )
  }

  val playInteraction = remember { MutableInteractionSource() }
  val isPlayPressed by playInteraction.collectIsPressedAsState()
  val playScale by animateFloatAsState(
    targetValue = if (isPlayPressed) 0.90f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.64f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "cinematic_play_orb_press"
  )

  val repeatTint by animateColorAsState(
    targetValue = if (repeatEnabled) moodRim else Color.White.copy(alpha = 0.68f),
    animationSpec = if (reducedMotion) snap() else tween(200),
    label = "cinematic_repeat_tint"
  )
  val khmerTint by animateColorAsState(
    targetValue = if (khmerEnabled) moodRim else Color.White.copy(alpha = 0.68f),
    animationSpec = if (reducedMotion) snap() else tween(200),
    label = "cinematic_khmer_tint"
  )

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(66.dp)
      .shadow(
        elevation = 16.dp,
        shape = CircleShape,
        ambientColor = moodRim.copy(alpha = 0.18f),
        spotColor = Color.Black.copy(alpha = 0.55f)
      )
      .clip(CircleShape)
      .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
          Modifier.hazeChild(state = hazeState, style = dockFrostStyle)
        } else {
          Modifier
        }
      )
      .background(
        Brush.verticalGradient(
          listOf(
            Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.06f, 0.22f, glassFraction)),
            moodDeep.copy(alpha = androidx.compose.ui.util.lerp(0.14f, 0.64f, glassFraction))
          )
        )
      )
      .border(
        width = 0.9.dp,
        brush = Brush.verticalGradient(
          listOf(
            Color.White.copy(alpha = 0.38f),
            moodRim.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.08f)
          )
        ),
        shape = CircleShape
      )
      .padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    // 1. Repeat toggle
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(44.dp)
        .clip(CircleShape)
        .background(if (repeatEnabled) moodRim.copy(alpha = 0.18f) else Color.Transparent)
        .clickable(onClick = onToggleRepeat)
        .testTag("np_cinematic_repeat_btn")
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.Repeat,
          contentDescription = stringResource(id = R.string.cinematic_menu_repeat),
          tint = repeatTint,
          modifier = Modifier.size(20.dp)
        )
        if (repeatEnabled) {
          Spacer(modifier = Modifier.height(2.dp))
          Box(
            modifier = Modifier
              .size(4.dp)
              .clip(CircleShape)
              .background(moodRim)
          )
        }
      }
    }

    // 2. Previous Track
    CinematicTransportSkipButton(
      icon = Icons.Rounded.SkipPrevious,
      contentDescription = stringResource(id = R.string.cd_previous_track),
      reducedMotion = reducedMotion,
      testTag = "np_cinematic_rewind",
      onClick = onPrevious
    )

    // 3. Hero Luminous Play/Pause Orb
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .graphicsLayer {
          val beatScale = if (isPlaying && !reducedMotion) 1f + beatEnergy * 0.045f else 1f
          scaleX = playScale * beatScale
          scaleY = playScale * beatScale
        }
        .size(50.dp)
        .shadow(
          elevation = (10f + 8f * beatEnergy).dp,
          shape = CircleShape,
          ambientColor = moodRim.copy(alpha = 0.65f),
          spotColor = moodRim.copy(alpha = 0.55f)
        )
        .clip(CircleShape)
        .background(
          Brush.radialGradient(
            listOf(
              Color.White,
              lerp(Color.White, moodRim, 0.24f)
            )
          )
        )
        .clickable(
          interactionSource = playInteraction,
          indication = null,
          onClick = onPlayPause
        )
        .testTag("np_cinematic_play_pause")
    ) {
      Icon(
        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
        contentDescription = stringResource(id = if (isPlaying) R.string.cd_pause else R.string.cd_play),
        tint = moodDeepest,
        modifier = Modifier.size(27.dp)
      )
    }

    // 4. Next Track
    CinematicTransportSkipButton(
      icon = Icons.Rounded.SkipNext,
      contentDescription = stringResource(id = R.string.cd_next_track),
      reducedMotion = reducedMotion,
      testTag = "np_cinematic_forward",
      onClick = onNext
    )

    // 5. Khmer Inline Translate Toggle
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(44.dp)
        .clip(CircleShape)
        .background(if (khmerEnabled) moodRim.copy(alpha = 0.18f) else Color.Transparent)
        .clickable(onClick = onToggleKhmer)
        .testTag("np_cinematic_translate_btn")
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        Icon(
          imageVector = Icons.Rounded.Translate,
          contentDescription = stringResource(id = R.string.lyrics_khmer_translate_cd),
          tint = khmerTint,
          modifier = Modifier.size(19.dp)
        )
        if (khmerEnabled) {
          Spacer(modifier = Modifier.height(2.dp))
          Box(
            modifier = Modifier
              .size(4.dp)
              .clip(CircleShape)
              .background(moodRim)
          )
        }
      }
    }
  }
}

@Composable
private fun CinematicTransportSkipButton(
  icon: ImageVector,
  contentDescription: String,
  reducedMotion: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val pressScale by animateFloatAsState(
    targetValue = if (isPressed) 0.84f else 1f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.65f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "cinematic_skip_press"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .graphicsLayer {
        scaleX = pressScale
        scaleY = pressScale
      }
      .size(44.dp)
      .clip(CircleShape)
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
      )
      .testTag(testTag)
  ) {
    Icon(
      imageVector = icon,
      contentDescription = contentDescription,
      tint = Color.White,
      modifier = Modifier.size(26.dp)
    )
  }
}

@Composable
private fun CinematicFrostedOptionsOverlay(
  context: Context,
  hazeState: HazeState,
  playbackSpeed: Float,
  tintMode: CinematicTintMode,
  coverPrimaryColor: Color,
  posterFocusEnabled: Boolean,
  cinemaFxEnabled: Boolean,
  hasCustomMedia: Boolean,
  onSetPlaybackSpeed: (Float) -> Unit,
  onSelectTintMode: (CinematicTintMode) -> Unit,
  onTogglePosterFocus: (Boolean) -> Unit,
  onToggleCinemaFx: (Boolean) -> Unit,
  onLoadVideoBackground: () -> Unit,
  onLoadPhotoBackground: () -> Unit,
  onClearCustomMedia: () -> Unit,
  onOpenShareLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onDismiss: () -> Unit
) {
  BackHandler(enabled = true, onBack = onDismiss)

  val liquidGlass = LocalAurixLiquidGlass.current
  val glassStyle = liquidGlass.style
  val reducedMotion = LocalAurixReducedMotion.current
  val customTint = liquidGlass.tintPreset.fixedColor
  val opacityScale = liquidGlass.resolvedOpacityScale()
  val rawBlur = if (reducedMotion) liquidGlass.blurRadiusDp.coerceIn(0f, 10f) else liquidGlass.blurRadiusDp.coerceIn(0f, 40f)
  val effectiveBlurDp = (if (rawBlur > 0.2f) maxOf(rawBlur, if (reducedMotion) 10f else 18f) else 0f).dp
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp

  val openAnim = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      openAnim.snapTo(1f)
    } else {
      openAnim.snapTo(0f)
      openAnim.animateTo(1f, tween(durationMillis = 320, easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)))
    }
  }
  val animP = openAnim.value.coerceIn(0f, 1f)

  val audioManager = remember(context) {
    context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  }
  val maxVolume = remember(audioManager) {
    (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15).coerceAtLeast(1)
  }
  var volumeFrac by remember(audioManager) {
    val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: (maxVolume / 2)
    mutableFloatStateOf((cur.toFloat() / maxVolume.toFloat()).coerceIn(0f, 1f))
  }

  val cardShape = RoundedCornerShape(26.dp)
  val tintMix = if (customTint != null) glassStyle.tintStrength else if (glassStyle.isPrism) 0.14f else 0f
  val tintForHaze = if (customTint != null) {
    customTint.copy(alpha = (liquidGlass.surfaceOpacity * glassStyle.tintStrength * 0.40f).coerceIn(0.02f, 0.20f))
  } else if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) {
    Color(0xFF060A16).copy(alpha = 0.22f)
  } else {
    Color.Transparent
  }
  val sheetHazeStyle = remember(effectiveBlurDp, tintForHaze) {
    HazeStyle(
      backgroundColor = Color(0xFF080F22).copy(alpha = 0.10f),
      tint = HazeTint(tintForHaze),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }
  val panelFillBrush = remember(opacityScale, coverPrimaryColor, supportsBlur, customTint, glassStyle) {
    val baseTop = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF070C1A) else Color(0xFF132242)
    val baseMid = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF050812) else Color(0xFF0B1429)
    val baseBot = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF070B17) else lerp(Color(0xFF0E1A36), coverPrimaryColor, 0.16f)
    val topC = if (customTint != null) lerp(baseTop, customTint, tintMix) else baseTop
    val midC = if (customTint != null) lerp(baseMid, customTint, tintMix * 0.72f) else baseMid
    val botC = if (customTint != null) lerp(baseBot, customTint, tintMix * 0.84f) else baseBot
    val floor = if (!supportsBlur) 0.54f else 0.04f
    val topA = ((if (supportsBlur) 0.24f else 0.58f) * opacityScale).coerceIn(floor, 0.76f)
    val midA = ((if (supportsBlur) 0.16f else 0.52f) * opacityScale).coerceIn(floor * 0.9f, 0.70f)
    val botA = ((if (supportsBlur) 0.20f else 0.56f) * opacityScale).coerceIn(floor, 0.74f)
    Brush.linearGradient(
      colors = listOf(topC.copy(alpha = topA), midC.copy(alpha = midA), botC.copy(alpha = botA)),
      start = Offset.Zero,
      end = Offset(720f, 980f)
    )
  }
  val borderScale = (opacityScale * glassStyle.borderBoost).coerceIn(0.50f, 1.45f)
  val borderBrush = when {
    glassStyle.isPrism -> Brush.linearGradient(
      listOf(
        Color(0xFF67E8F9).copy(alpha = (0.72f * borderScale).coerceIn(0.30f, 0.95f)),
        Color.White.copy(alpha = (0.64f * borderScale).coerceIn(0.28f, 0.92f)),
        Color(0xFFC084FC).copy(alpha = (0.58f * borderScale).coerceIn(0.24f, 0.88f)),
        Color(0xFFF472B6).copy(alpha = (0.52f * borderScale).coerceIn(0.22f, 0.84f))
      )
    )
    customTint != null -> Brush.verticalGradient(
      listOf(
        lerp(customTint, Color.White, 0.40f).copy(alpha = (0.72f * borderScale).coerceIn(0.24f, 0.92f)),
        customTint.copy(alpha = (0.34f * borderScale).coerceIn(0.12f, 0.65f))
      )
    )
    else -> Brush.linearGradient(
      colors = listOf(
        Color.White.copy(alpha = (0.44f * borderScale).coerceIn(0.20f, 0.72f)),
        Color.White.copy(alpha = (0.14f * borderScale).coerceIn(0.06f, 0.30f)),
        CinematicPeriwinkle.copy(alpha = (0.32f * borderScale).coerceIn(0.14f, 0.56f))
      )
    )
  }
  val pillIdleAlpha = androidx.compose.ui.util.lerp(0.08f, 0.16f, glassFraction)
  val pillActiveAlpha = androidx.compose.ui.util.lerp(0.18f, 0.28f, glassFraction)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xFF040814).copy(alpha = 0.22f * animP))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      )
      .testTag("np_cinematic_options_scrim")
  ) {
    Column(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        .padding(top = 56.dp, end = 16.dp, start = 20.dp)
        .width(304.dp)
        .heightIn(max = 540.dp)
        .graphicsLayer {
          val sc = androidx.compose.ui.util.lerp(0.86f, 1f, animP)
          scaleX = sc
          scaleY = sc
          alpha = animP
          transformOrigin = TransformOrigin(1f, 0f)
        }
        .clip(cardShape)
        .then(
          if (supportsBlur) {
            Modifier.hazeChild(state = hazeState, style = sheetHazeStyle)
          } else {
            Modifier
          }
        )
        .background(panelFillBrush)
        .drawBehind {
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.Transparent,
                Color.White.copy(alpha = 0.06f)
              ),
              start = Offset.Zero,
              end = Offset(size.width, size.height)
            )
          )
          val lineInset = size.width * 0.14f
          drawLine(
            brush = Brush.horizontalGradient(
              colors = listOf(
                Color.Transparent,
                Color.White.copy(alpha = 0.72f),
                Color.Transparent
              ),
              startX = lineInset,
              endX = size.width - lineInset
            ),
            start = Offset(lineInset, 1.dp.toPx()),
            end = Offset(size.width - lineInset, 1.dp.toPx()),
            strokeWidth = 1.4.dp.toPx()
          )
        }
        .border(
          width = 1.dp,
          brush = borderBrush,
          shape = cardShape
        )
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .verticalScroll(rememberScrollState())
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Speed selector
      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Speed,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_speed),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.5.sp
            ),
            color = Color.White
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
            val selected = abs(playbackSpeed - spd) < 0.04f
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(36.dp)
                .clip(CircleShape)
                .background(
                  if (selected) Color.White else Color.White.copy(alpha = pillIdleAlpha)
                )
                .border(
                  width = 0.8.dp,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
                  shape = CircleShape
                )
                .clickable { onSetPlaybackSpeed(spd) }
            ) {
              Text(
                text = "${if (spd == 1.0f) "1" else spd}×",
                style = TextStyle(
                  fontFamily = CinematicOutfitFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                ),
                color = if (selected) CinematicDeepestNavy else Color.White
              )
            }
          }
        }
      }

      // Adaptive Color Mood swatches
      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_tint),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.5.sp
            ),
            color = Color.White
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          CinematicTintMode.entries.forEach { mode ->
            val selected = tintMode == mode
            val labelRes = when (mode) {
              CinematicTintMode.PERIWINKLE -> R.string.cinematic_tint_periwinkle
              CinematicTintMode.COVER_AUTO -> R.string.cinematic_tint_auto
              CinematicTintMode.NOIR_SILVER -> R.string.cinematic_tint_noir
              CinematicTintMode.WARM_SUNSET -> R.string.cinematic_tint_sunset
            }
            val dotColor = if (mode == CinematicTintMode.COVER_AUTO) coverPrimaryColor else mode.swatchColor
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(4.dp),
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(14.dp))
                .background(Color.White.copy(alpha = if (selected) pillActiveAlpha else pillIdleAlpha))
                .border(
                  width = if (selected) 1.dp else 0.75.dp,
                  color = if (selected) Color.White.copy(alpha = 0.68f) else Color.White.copy(alpha = 0.14f),
                  shape = RoundedCornerShape(14.dp)
                )
                .clickable { onSelectTintMode(mode) }
                .padding(vertical = 8.dp, horizontal = 4.dp)
                .testTag("np_cinematic_tint_${mode.id}")
            ) {
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .clip(CircleShape)
                  .background(dotColor)
                  .border(1.dp, Color.White.copy(alpha = 0.68f), CircleShape)
              )
              Text(
                text = stringResource(id = labelRes),
                style = TextStyle(
                  fontFamily = CinematicOutfitFamily,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  fontSize = 10.5.sp
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }

      // Cover Framing toggle (Full bleed vs Poster focus)
      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.FilterFrames,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(17.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_framing),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.5.sp
            ),
            color = Color.White
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(false to R.string.cinematic_framing_full, true to R.string.cinematic_framing_poster).forEach { (isPoster, labelRes) ->
            val selected = posterFocusEnabled == isPoster
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(36.dp)
                .clip(CircleShape)
                .background(if (selected) Color.White else Color.White.copy(alpha = pillIdleAlpha))
                .border(
                  width = 0.8.dp,
                  color = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
                  shape = CircleShape
                )
                .clickable { onTogglePosterFocus(isPoster) }
                .testTag(if (isPoster) "np_cinematic_framing_poster" else "np_cinematic_framing_full")
            ) {
              Text(
                text = stringResource(id = labelRes),
                style = TextStyle(
                  fontFamily = CinematicOutfitFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                ),
                color = if (selected) CinematicDeepestNavy else Color.White
              )
            }
          }
        }
      }

      // Volume slider
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Icon(
              imageVector = Icons.Rounded.VolumeUp,
              contentDescription = null,
              tint = Color.White.copy(alpha = 0.85f),
              modifier = Modifier.size(17.dp)
            )
            Text(
              text = stringResource(id = R.string.cinematic_menu_volume),
              style = TextStyle(
                fontFamily = CinematicOutfitFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
              ),
              color = Color.White
            )
          }
          Text(
            text = "${(volumeFrac * 100f).roundToInt()}%",
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 12.sp
            ),
            color = Color.White.copy(alpha = 0.72f)
          )
        }
        Slider(
          value = volumeFrac,
          onValueChange = { next ->
            volumeFrac = next
            val targetVol = (next * maxVolume).roundToInt().coerceIn(0, maxVolume)
            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
          },
          colors = SliderDefaults.colors(
            thumbColor = Color.White,
            activeTrackColor = Color.White,
            inactiveTrackColor = Color.White.copy(alpha = 0.22f)
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }

      // Gyro parallax & 35mm film grain toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.White.copy(alpha = if (cinemaFxEnabled) pillActiveAlpha else pillIdleAlpha))
          .border(
            width = 0.8.dp,
            color = if (cinemaFxEnabled) CinematicPeriwinkle.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f),
            shape = RoundedCornerShape(16.dp)
          )
          .clickable { onToggleCinemaFx(!cinemaFxEnabled) }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("np_cinematic_fx_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_cinema_fx),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.5.sp
            ),
            color = Color.White
          )
        }
        Text(
          text = stringResource(
            id = if (cinemaFxEnabled) R.string.cinematic_repeat_on else R.string.cinematic_repeat_off
          ),
          style = TextStyle(
            fontFamily = CinematicOutfitFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 12.5.sp
          ),
          color = if (cinemaFxEnabled) CinematicPeriwinkle else Color.White.copy(alpha = 0.65f)
        )
      }

      // Load custom cover photo background
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.White.copy(alpha = pillIdleAlpha))
          .border(0.8.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
          .clickable { onLoadPhotoBackground() }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("np_cinematic_load_photo"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Image,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = stringResource(id = R.string.cinematic_menu_load_photo),
          style = TextStyle(
            fontFamily = CinematicOutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp
          ),
          color = Color.White
        )
      }

      // Load video background
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(16.dp))
          .background(Color.White.copy(alpha = pillIdleAlpha))
          .border(0.8.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp))
          .clickable { onLoadVideoBackground() }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("np_cinematic_load_video"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Movie,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(18.dp)
        )
        Text(
          text = stringResource(id = R.string.cinematic_menu_load_video),
          style = TextStyle(
            fontFamily = CinematicOutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp
          ),
          color = Color.White
        )
      }

      if (hasCustomMedia) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = pillIdleAlpha))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
            .clickable { onClearCustomMedia() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(18.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_clear_video),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 13.5.sp
            ),
            color = Color.White.copy(alpha = 0.88f)
          )
        }
      }

      // Clean 2-action footer (Share Lyric Card · Player Themes; Repeat/Translate/Queue/Minimize removed as duplicates)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .height(42.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = pillIdleAlpha))
            .border(0.8.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable { onOpenShareLyrics() }
            .padding(horizontal = 10.dp)
            .testTag("np_cinematic_share_card")
        ) {
          Icon(
            imageVector = Icons.Rounded.Share,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_share_card),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .height(42.dp)
            .clip(CircleShape)
            .background(CinematicPeriwinkle.copy(alpha = 0.22f))
            .border(0.8.dp, CinematicPeriwinkle.copy(alpha = 0.45f), CircleShape)
            .clickable { onOpenSkinPicker() }
            .padding(horizontal = 10.dp)
            .testTag("np_cinematic_skin_picker")
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
          )
          Text(
            text = stringResource(id = R.string.cinematic_menu_skin_picker),
            style = TextStyle(
              fontFamily = CinematicOutfitFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

private fun formatCinematicTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
