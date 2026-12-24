package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.ColorUtils
import coil.compose.AsyncImage
import com.example.R
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.LocalAurixReducedMotion
import com.example.ui.theme.AurixFontFamilies
import com.example.ui.theme.KhmerLyricsFont
import com.example.ui.theme.rememberKhmerLyricsText
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sin

private val RadialOutfitFamily = FontFamily(
  Font(R.font.outfit, FontWeight.Normal),
  Font(R.font.outfit, FontWeight.Medium),
  Font(R.font.outfit_semibold, FontWeight.SemiBold),
  Font(R.font.outfit_bold, FontWeight.Bold),
  Font(R.font.outfit_bold, FontWeight.ExtraBold)
)

private val RadialBilingualFamily = FontFamily(
  Font(R.font.kantumruy_pro, FontWeight.Normal),
  Font(R.font.kantumruy_pro_semibold, FontWeight.Medium),
  Font(R.font.kantumruy_pro_semibold, FontWeight.SemiBold),
  Font(R.font.kantumruy_pro_bold, FontWeight.Bold),
  Font(R.font.kantumruy_pro_bold, FontWeight.ExtraBold)
)

private val RadialHeartBurstPink = Color(0xFFFF5C93)

private val RadialPresetColors = listOf(
  Color(0xFF63D2FF), // Cyan
  Color(0xFFC48CFF), // Orchid
  Color(0xFFFF7AA8), // Rose
  Color(0xFFFFBE5C)  // Amber
)

private data class RadialFloatingParticle(
  val xFrac: Float,
  val yPhase: Float,
  val speed: Float,
  val radiusDp: Float,
  val baseAlpha: Float
)

private fun normalizeVividAccent74(source: Color): Color {
  val hsl = FloatArray(3)
  val r = (source.red * 255f).roundToInt().coerceIn(0, 255)
  val g = (source.green * 255f).roundToInt().coerceIn(0, 255)
  val b = (source.blue * 255f).roundToInt().coerceIn(0, 255)
  ColorUtils.RGBToHSL(r, g, b, hsl)
  // Keep cover hue, push saturation & ~74% lightness for high AMOLED contrast
  hsl[1] = hsl[1].coerceAtLeast(0.58f).coerceAtMost(0.92f)
  hsl[2] = 0.74f
  val argb = ColorUtils.HSLToColor(hsl)
  return Color(argb)
}

/**
 * 7. RADIAL ARC LYRICS PLAYER SKIN ("LYRIC")
 * AMOLED dark stage with safe-area insets, dynamic vivid cover accent,
 * floating cover card (tap play/pause, swipe next/prev, pop-in), 73-tick radial arc scrubber
 * with pulsing glowing knob, animated artist sound bars + burst heart, glass synced lyrics card
 * with shimmer, rotating-ring white play/pause button with ripple, 3-icon bottom capsule,
 * KH / EN switch, and compact top-right popover settings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RadialArcLyricsPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  positionProvider: () -> Long = { currentPositionMs },
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  shuffleEnabled: Boolean = false,
  repeatEnabled: Boolean = false,
  playbackSpeed: Float = 1.0f,
  dynamicBg: Boolean = true,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit = {},
  onToggleRepeat: () -> Unit = {},
  onSetPlaybackSpeed: (Float) -> Unit = {},
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit = {},
  onClose: () -> Unit,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  // Language state: Khmer default with KH / EN toggle
  var isKhmerUi by rememberSaveable { mutableStateOf(true) }
  // Color selection: -1 = Auto from cover, 0..3 = fixed accent dots
  var selectedColorMode by rememberSaveable { mutableIntStateOf(-1) }
  var showSettingsPopover by remember { mutableStateOf(false) }
  var showFullLyricsSheet by remember { mutableStateOf(false) }

  val targetAccent = remember(c1, dynamicBg, selectedColorMode) {
    when {
      selectedColorMode in RadialPresetColors.indices -> RadialPresetColors[selectedColorMode]
      dynamicBg -> normalizeVividAccent74(c1)
      else -> Color(0xFF63D2FF)
    }
  }
  val targetTint = remember(c2, targetAccent, dynamicBg, selectedColorMode) {
    if (selectedColorMode in RadialPresetColors.indices || !dynamicBg) {
      lerp(targetAccent, Color(0xFF1D4ED8), 0.30f)
    } else {
      normalizeVividAccent74(lerp(c1, c2, 0.45f))
    }
  }

  val accentColor by animateColorAsState(
    targetValue = targetAccent,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "radial_acc_color"
  )
  val tintGlowColor by animateColorAsState(
    targetValue = targetTint,
    animationSpec = if (reducedMotion) snap() else tween(520),
    label = "radial_tint_color"
  )

  // Live 60fps clock for smooth scrubber, sound bars & lyric shimmer
  var livePositionMs by remember(song.id) { mutableLongStateOf(currentPositionMs) }
  LaunchedEffect(song.id, currentPositionMs) {
    if (currentPositionMs > 0L) livePositionMs = currentPositionMs
  }
  LaunchedEffect(isPlaying, song.id, reducedMotion) {
    if (!isPlaying || reducedMotion) {
      while (true) {
        val pos = positionProvider().coerceAtLeast(0L)
        if (pos != livePositionMs) livePositionMs = pos
        delay(220L)
      }
    } else {
      while (true) {
        withFrameNanos {
          livePositionMs = positionProvider().coerceAtLeast(0L)
        }
      }
    }
  }

  val safeDuration = durationMs.coerceAtLeast(1L)
  val playbackFraction = (livePositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
  var isScrubbing by remember { mutableStateOf(false) }
  var scrubFraction by remember { mutableFloatStateOf(playbackFraction) }
  val displayedFraction = if (isScrubbing) scrubFraction else playbackFraction
  val displayedPositionMs = if (isScrubbing) {
    (scrubFraction * safeDuration).roundToLong()
  } else {
    livePositionMs
  }

  // Staggered load entrance animations
  var stagedVisible by remember { mutableStateOf(reducedMotion) }
  LaunchedEffect(Unit) {
    stagedVisible = true
  }
  val dialAlpha by animateFloatAsState(
    targetValue = if (stagedVisible) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(380, delayMillis = 60),
    label = "radial_stagger_dial"
  )
  val metaAlpha by animateFloatAsState(
    targetValue = if (stagedVisible) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(380, delayMillis = 120),
    label = "radial_stagger_meta"
  )
  val controlsAlpha by animateFloatAsState(
    targetValue = if (stagedVisible) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(380, delayMillis = 180),
    label = "radial_stagger_ctrl"
  )
  val capsuleAlpha by animateFloatAsState(
    targetValue = if (stagedVisible) 1f else 0f,
    animationSpec = if (reducedMotion) snap() else tween(380, delayMillis = 240),
    label = "radial_stagger_cap"
  )

  val hazeState = remember { HazeState() }

  // Ambient drifting glows & upward particles
  val particles = remember {
    listOf(
      RadialFloatingParticle(0.14f, 0.12f, 0.08f, 1.8f, 0.34f),
      RadialFloatingParticle(0.28f, 0.56f, 0.11f, 2.2f, 0.28f),
      RadialFloatingParticle(0.42f, 0.84f, 0.07f, 1.5f, 0.30f),
      RadialFloatingParticle(0.58f, 0.34f, 0.10f, 2.0f, 0.24f),
      RadialFloatingParticle(0.73f, 0.72f, 0.09f, 1.7f, 0.32f),
      RadialFloatingParticle(0.88f, 0.22f, 0.12f, 2.4f, 0.26f),
      RadialFloatingParticle(0.22f, 0.92f, 0.06f, 1.4f, 0.22f),
      RadialFloatingParticle(0.66f, 0.08f, 0.085f, 1.9f, 0.25f)
    )
  }

  val ambientTransition = if (reducedMotion) null else rememberInfiniteTransition(label = "radial_bg_motion")
  val driftPhase = if (ambientTransition != null) {
    val p by ambientTransition.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(14000, easing = LinearEasing)),
      label = "radial_ambient_drift"
    )
    p
  } else {
    0f
  }
  val particleClock = if (ambientTransition != null) {
    val p by ambientTransition.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing)),
      label = "radial_particles"
    )
    p
  } else {
    0f
  }

  BoxWithConstraints(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black) // Pure AMOLED black
      .testTag("np_skin_radial_root")
  ) {
    val appWidth = maxWidth
    val appHeight = maxHeight
    val coverCorner = (appWidth * 0.09f).coerceIn(24.dp, 38.dp)
    val coverSize = (appWidth * 0.74f).coerceAtMost((appHeight * 0.34f).coerceAtLeast(180.dp))

    // 1. BACKGROUND MOTION LAYER (Blurred darkened cover + 2 drifting glows + floating particles)
    Box(
      modifier = Modifier
        .fillMaxSize()
        .haze(state = hazeState)
    ) {
      if (!song.artworkUrl.isNullOrBlank()) {
        val blurMod = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
          Modifier.blur(40.dp)
        } else {
          Modifier
        }
        AsyncImage(
          model = song.artworkUrl,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .alpha(0.24f)
            .then(blurMod)
        )
      }

      // AMOLED dark scrim + drifting glows + tiny upward particles
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          Brush.verticalGradient(
            0.0f to Color.Black.copy(alpha = 0.68f),
            0.45f to Color.Black.copy(alpha = 0.78f),
            1.0f to Color.Black.copy(alpha = 0.96f)
          )
        )

        val g1Center = Offset(
          size.width * (0.28f + 0.14f * cos(driftPhase)),
          size.height * (0.24f + 0.08f * sin(driftPhase * 0.8f))
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent),
            center = g1Center,
            radius = size.width * 0.65f
          ),
          radius = size.width * 0.65f,
          center = g1Center
        )

        val g2Center = Offset(
          size.width * (0.74f - 0.14f * sin(driftPhase * 0.7f)),
          size.height * (0.64f + 0.10f * cos(driftPhase * 0.9f))
        )
        drawCircle(
          brush = Brush.radialGradient(
            colors = listOf(tintGlowColor.copy(alpha = 0.18f), Color.Transparent),
            center = g2Center,
            radius = size.width * 0.62f
          ),
          radius = size.width * 0.62f,
          center = g2Center
        )

        if (!reducedMotion) {
          particles.forEach { pt ->
            val yProgress = (pt.yPhase - particleClock * pt.speed * 10f).let { raw ->
              ((raw % 1f) + 1f) % 1f
            }
            val px = size.width * (pt.xFrac + 0.025f * sin(yProgress * 6.28f + pt.yPhase * 5f))
            val py = size.height * yProgress
            val fadeEdge = sin(yProgress * PI).toFloat().coerceIn(0f, 1f)
            drawCircle(
              color = accentColor.copy(alpha = pt.baseAlpha * fadeEdge),
              radius = pt.radiusDp.dp.toPx(),
              center = Offset(px, py)
            )
          }
        }
      }
    }

    // 2. MAIN VERTICAL FOREGROUND STACK (Safe Area Insets)
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Bottom))
        .padding(horizontal = (appWidth * 0.055f).coerceIn(16.dp, 26.dp))
        .padding(top = 6.dp, bottom = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween
    ) {
      // SECTION 1: Top bar (Frosted Back Circle · "Now playing" · Frosted ⋯ Settings Circle)
      val topOrbGlass = LocalAurixLiquidGlass.current
      val topOrbBlurDp = (
        if (reducedMotion) topOrbGlass.blurRadiusDp.coerceIn(0f, 10f)
        else topOrbGlass.blurRadiusDp.coerceIn(0f, 40f)
      ).dp
      val topOrbFraction = ((topOrbGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
      val topOrbStyle = remember(topOrbBlurDp, topOrbFraction) {
        HazeStyle(
          backgroundColor = Color.Black.copy(alpha = androidx.compose.ui.util.lerp(0.05f, 0.34f, topOrbFraction)),
          tint = HazeTint(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.04f, 0.14f, topOrbFraction))),
          blurRadius = topOrbBlurDp
        )
      }
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .then(
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && topOrbBlurDp > 0.5.dp) {
                Modifier.hazeChild(state = hazeState, style = topOrbStyle)
              } else {
                Modifier
              }
            )
            .background(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.05f, 0.14f, topOrbFraction)))
            .border(
              1.dp,
              Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.08f))),
              CircleShape
            )
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onClose()
            }
            .testTag("np_radial_close")
        ) {
          Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = stringResource(id = R.string.cd_close_player),
            tint = Color.White,
            modifier = Modifier.size(21.dp)
          )
        }

        Text(
          text = if (isKhmerUi) "កំពុងចាក់" else "NOW PLAYING",
          style = TextStyle(
            fontFamily = if (isKhmerUi) RadialBilingualFamily else RadialOutfitFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp,
            letterSpacing = if (isKhmerUi) 0.6.sp else 2.6.sp
          ),
          color = Color.White.copy(alpha = 0.68f)
        )

        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(40.dp)
            .clip(CircleShape)
            .then(
              if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && topOrbBlurDp > 0.5.dp) {
                Modifier.hazeChild(state = hazeState, style = topOrbStyle)
              } else {
                Modifier
              }
            )
            .background(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.05f, 0.14f, topOrbFraction)))
            .border(
              1.dp,
              Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.08f))),
              CircleShape
            )
            .clickable {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              showSettingsPopover = !showSettingsPopover
            }
            .testTag("np_radial_settings_btn")
        ) {
          Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = stringResource(id = R.string.cd_more_menu),
            tint = Color.White,
            modifier = Modifier.size(20.dp)
          )
        }
      }

      // SECTION 2: Large Flat Floating Square Cover Card (rounded 9cqw, thin edge line, accent glow, tap & swipe)
      RadialFloatingCoverCard(
        song = song,
        coverSize = coverSize,
        cornerRadius = coverCorner,
        accentColor = accentColor,
        tintColor = tintGlowColor,
        isPlaying = isPlaying,
        reducedMotion = reducedMotion,
        onTapPlayPause = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPlayPause()
        },
        onSwipeNext = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onNext()
        },
        onSwipePrevious = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          if (displayedPositionMs > 3000L) onSeek(0L) else onPrevious()
        }
      )

      // SECTION 3: 73-Tick Curved Scrubber + Pulsing Glowing Knob + Times Below
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = dialAlpha },
        horizontalAlignment = Alignment.CenterHorizontally
      ) {
        RadialArc73TickScrubber(
          progress = displayedFraction,
          isPlaying = isPlaying,
          isScrubbing = isScrubbing,
          reducedMotion = reducedMotion,
          accentColor = accentColor,
          onScrubStart = { frac ->
            isScrubbing = true
            scrubFraction = frac
          },
          onScrubMove = { frac ->
            scrubFraction = frac
          },
          onScrubCommit = { frac ->
            isScrubbing = false
            onSeek((frac * safeDuration).roundToLong())
          },
          modifier = Modifier.fillMaxWidth()
        )
        Text(
          text = "${formatRadialTime(displayedPositionMs)} / ${formatRadialTime(safeDuration)}",
          style = TextStyle(
            fontFamily = RadialOutfitFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 11.5.sp,
            letterSpacing = 0.6.sp
          ),
          color = Color.White.copy(alpha = 0.56f),
          modifier = Modifier.padding(top = 2.dp)
        )
      }

      // SECTION 4: Title + Artist (spaced capitals, accent color) + 4 Animated Sound Bars + Heart (no circle, pink burst)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = metaAlpha },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(
          modifier = Modifier
            .weight(1f)
            .padding(end = 12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = com.example.ui.theme.rememberKhmerTitleText(
              text = song.title,
              baseFontSize = 21.sp,
              isBold = true
            ),
            style = TextStyle(
              fontFamily = RadialOutfitFamily,
              fontWeight = FontWeight.ExtraBold,
              fontSize = 21.sp,
              lineHeight = 26.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = song.artist.uppercase(),
              style = TextStyle(
                fontFamily = RadialOutfitFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.5.sp,
                letterSpacing = 1.8.sp
              ),
              color = accentColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false)
            )
            RadialAnimatedSoundBars(
              isPlaying = isPlaying,
              reducedMotion = reducedMotion,
              accentColor = accentColor
            )
          }
        }

        RadialBurstHeartButton(
          isFavorite = song.isFavorite,
          reducedMotion = reducedMotion,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onFavorite()
          }
        )
      }

      // SECTION 5: Soft Rounded Glass Lyrics Card (Not Found + Search pill -> Spinner -> Synced Shimmer)
      RadialGlassLyricsCard(
        lyricsResult = lyricsResult,
        positionMs = displayedPositionMs,
        lyricOffsetMs = lyricOffsetMs,
        accentColor = accentColor,
        hazeState = hazeState,
        isKhmerUi = isKhmerUi,
        reducedMotion = reducedMotion,
        khmerTranslationState = khmerTranslationState,
        khmerLyricsFont = khmerLyricsFont,
        onRetryLyrics = onRetryLyrics,
        onOpenFullLyrics = { showFullLyricsSheet = true },
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = metaAlpha }
      )

      // SECTION 6: Controls (Shuffle · Previous · White Play/Pause with Rotating Accent Ring + Ripple · Next · Repeat)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .graphicsLayer { alpha = controlsAlpha },
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleShuffle()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_shuffle")
        ) {
          Icon(
            imageVector = Icons.Rounded.Shuffle,
            contentDescription = if (isKhmerUi) "ចាក់ចម្រុះ" else "Shuffle",
            tint = if (shuffleEnabled) accentColor else Color.White.copy(alpha = 0.44f),
            modifier = Modifier.size(21.dp)
          )
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            if (displayedPositionMs > 3000L) onSeek(0L) else onPrevious()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_prev")
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipPrevious,
            contentDescription = stringResource(id = R.string.cd_previous_track),
            tint = Color.White,
            modifier = Modifier.size(31.dp)
          )
        }

        RadialHeroPlayPauseButton(
          isPlaying = isPlaying,
          accentColor = accentColor,
          reducedMotion = reducedMotion,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onPlayPause()
          }
        )

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onNext()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_next")
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = stringResource(id = R.string.cd_next_track),
            tint = Color.White,
            modifier = Modifier.size(31.dp)
          )
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleRepeat()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_repeat")
        ) {
          Icon(
            imageVector = if (repeatEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = if (isKhmerUi) "ចាក់ឡើងវិញ" else "Repeat",
            tint = if (repeatEnabled) accentColor else Color.White.copy(alpha = 0.44f),
            modifier = Modifier.size(21.dp)
          )
        }
      }

      // SECTION 7: Bottom Capsule with 3 icons (Lyrics · Equalizer · Queue)
      val capsuleGlass = LocalAurixLiquidGlass.current
      val capsuleBlurDp = (
        if (reducedMotion) capsuleGlass.blurRadiusDp.coerceIn(0f, 10f)
        else capsuleGlass.blurRadiusDp.coerceIn(0f, 40f)
      ).dp
      val capsuleFraction = ((capsuleGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
      val capsuleHazeStyle = remember(capsuleBlurDp, capsuleFraction) {
        HazeStyle(
          backgroundColor = Color(0xFF14161D).copy(alpha = androidx.compose.ui.util.lerp(0.07f, 0.62f, capsuleFraction)),
          tint = HazeTint(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.03f, 0.14f, capsuleFraction))),
          blurRadius = capsuleBlurDp
        )
      }
      Row(
        modifier = Modifier
          .graphicsLayer { alpha = capsuleAlpha }
          .clip(CircleShape)
          .then(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && capsuleBlurDp > 0.5.dp) {
              Modifier.hazeChild(state = hazeState, style = capsuleHazeStyle)
            } else {
              Modifier
            }
          )
          .background(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.04f, 0.14f, capsuleFraction)))
          .border(
            1.dp,
            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.07f))),
            CircleShape
          )
          .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(18.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showFullLyricsSheet = true
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_lyrics_pill")
        ) {
          Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = if (isKhmerUi) "ទំនុកច្រៀង" else "Lyrics",
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenEqualizer()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_eq")
        ) {
          Icon(
            imageVector = Icons.Rounded.Equalizer,
            contentDescription = stringResource(id = R.string.equalizer),
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(20.dp)
          )
        }

        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onOpenQueue()
          },
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .testTag("np_radial_queue")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
            contentDescription = stringResource(id = R.string.up_next),
            tint = Color.White.copy(alpha = 0.88f),
            modifier = Modifier.size(20.dp)
          )
        }
      }
    }

    // TOP-RIGHT CRYSTAL LIQUID GLASS SETTINGS POPOVER
    AnimatedVisibility(
      visible = showSettingsPopover,
      enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(180)) + scaleIn(
        initialScale = 0.86f,
        transformOrigin = TransformOrigin(0.95f, 0.02f),
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
      ),
      exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(140)) + scaleOut(
        targetScale = 0.88f,
        transformOrigin = TransformOrigin(0.95f, 0.02f),
        animationSpec = tween(140)
      )
    ) {
      RadialTopRightSettingsPopover(
        popoverWidth = (appWidth * 0.68f).coerceIn(244.dp, 296.dp),
        hazeState = hazeState,
        accentColor = accentColor,
        isKhmerUi = isKhmerUi,
        selectedColorMode = selectedColorMode,
        playbackSpeed = playbackSpeed,
        khmerTranslationEnabled = khmerTranslationState.enabled,
        onToggleLanguage = { isKhmerUi = it },
        onSelectColorMode = { selectedColorMode = it },
        onSetPlaybackSpeed = onSetPlaybackSpeed,
        onToggleKhmerTranslation = onToggleKhmerTranslation,
        onOpenSkinPicker = {
          showSettingsPopover = false
          onOpenSkinPicker()
        },
        onOpenDetails = {
          showSettingsPopover = false
          onOpenDetails()
        },
        onDismiss = { showSettingsPopover = false }
      )
    }

    // FULL SYNCED LYRICS MODAL SHEET (opened from bottom capsule Lyrics icon or lyrics card tap)
    if (showFullLyricsSheet) {
      ModalBottomSheet(
        onDismissRequest = { showFullLyricsSheet = false },
        containerColor = Color(0xFF0B0D12),
        contentColor = Color.White
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.72f)
            .aurixSpringSheetEntrance()
            .padding(horizontal = 20.dp, vertical = 6.dp)
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (isKhmerUi) "ទំនុកច្រៀង" else "Synced Lyrics",
                style = TextStyle(
                  fontFamily = RadialBilingualFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 18.sp
                ),
                color = Color.White
              )
              Text(
                text = "${song.title} · ${song.artist}",
                style = TextStyle(
                  fontFamily = RadialOutfitFamily,
                  fontWeight = FontWeight.Medium,
                  fontSize = 12.5.sp
                ),
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Surface(
              onClick = onToggleKhmerTranslation,
              shape = CircleShape,
              color = if (khmerTranslationState.enabled) accentColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.10f),
              border = BorderStroke(
                1.dp,
                if (khmerTranslationState.enabled) accentColor else Color.White.copy(alpha = 0.18f)
              ),
              modifier = Modifier.minimumInteractiveComponentSize()
            ) {
              Text(
                text = "ខ្មែរ",
                style = TextStyle(
                  fontFamily = RadialBilingualFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                ),
                color = if (khmerTranslationState.enabled) accentColor else Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
              )
            }
          }

          GlowingSyncedLyricsPane(
            lyricsResult = lyricsResult,
            currentPositionMs = displayedPositionMs,
            lyricOffsetMs = lyricOffsetMs,
            skin = AurixPlayerSkin.RADIAL,
            glowColor = accentColor,
            reducedMotion = reducedMotion,
            onLineClick = { ts ->
              onLineClick(ts)
            },
            onRetryLyrics = onRetryLyrics,
            khmerTranslationState = khmerTranslationState,
            onToggleKhmerTranslation = onToggleKhmerTranslation,
            onRetryKhmerTranslation = onRetryKhmerTranslation,
            khmerLyricsFont = khmerLyricsFont,
            modifier = Modifier
              .weight(1f)
              .fillMaxWidth()
          )
        }
      }
    }
  }
}

@Composable
private fun RadialFloatingCoverCard(
  song: Song,
  coverSize: Dp,
  cornerRadius: Dp,
  accentColor: Color,
  tintColor: Color,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  onTapPlayPause: () -> Unit,
  onSwipeNext: () -> Unit,
  onSwipePrevious: () -> Unit
) {
  var popArmed by remember(song.id) { mutableStateOf(reducedMotion) }
  LaunchedEffect(song.id) {
    if (!reducedMotion) {
      popArmed = false
      delay(16)
      popArmed = true
    }
  }

  val popScale by animateFloatAsState(
    targetValue = if (popArmed) 1f else 0.84f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.68f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "radial_cover_pop_scale"
  )
  val popRotation by animateFloatAsState(
    targetValue = if (popArmed) 0f else -3.5f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.72f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "radial_cover_pop_rot"
  )
  val pauseScale by animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.92f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.76f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "radial_cover_pause_scale"
  )

  val floatY = if (isPlaying && !reducedMotion) {
    val floatTrans = rememberInfiniteTransition(label = "radial_cover_float")
    val dy by floatTrans.animateFloat(
      initialValue = -3.5f,
      targetValue = 3.5f,
      animationSpec = infiniteRepeatable(
        animation = tween(2800, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "radial_cover_float_y"
    )
    dy
  } else {
    0f
  }

  var dragAccumX by remember { mutableFloatStateOf(0f) }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(coverSize + 24.dp, coverSize + 18.dp)
  ) {
    // Soft accent glow beneath the flat cover card
    Canvas(
      modifier = Modifier
        .size(coverSize + 24.dp)
        .graphicsLayer {
          translationY = floatY + 14f
          scaleX = pauseScale
          scaleY = pauseScale
        }
    ) {
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(
            lerp(accentColor, tintColor, 0.4f).copy(alpha = if (isPlaying) 0.42f else 0.22f),
            Color.Transparent
          )
        ),
        radius = size.minDimension * 0.56f
      )
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
      modifier = Modifier
        .size(coverSize)
        .aspectRatio(1f)
        .graphicsLayer {
          val totalScale = popScale * pauseScale
          scaleX = totalScale
          scaleY = totalScale
          rotationZ = popRotation
          translationY = floatY
        }
        .clip(shape)
        .background(Color(0xFF141821))
        .border(1.dp, Color.White.copy(alpha = 0.16f), shape)
        .pointerInput(song.id) {
          detectTapGestures(onTap = { onTapPlayPause() })
        }
        .pointerInput(song.id) {
          detectHorizontalDragGestures(
            onDragStart = { dragAccumX = 0f },
            onHorizontalDrag = { change, dragAmount ->
              change.consume()
              dragAccumX += dragAmount
            },
            onDragEnd = {
              if (dragAccumX < -72f) {
                onSwipeNext()
              } else if (dragAccumX > 72f) {
                onSwipePrevious()
              }
              dragAccumX = 0f
            },
            onDragCancel = { dragAccumX = 0f }
          )
        }
        .testTag("np_radial_cover_card")
    ) {
      if (!song.artworkUrl.isNullOrBlank()) {
        AsyncImage(
          model = song.artworkUrl,
          contentDescription = song.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.linearGradient(
                listOf(accentColor.copy(alpha = 0.35f), Color(0xFF111520))
              )
            )
        ) {
          Icon(
            imageVector = Icons.Rounded.Lyrics,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.7f),
            modifier = Modifier.size(48.dp)
          )
        }
      }
    }
  }
}

@Composable
private fun RadialArc73TickScrubber(
  progress: Float,
  isPlaying: Boolean,
  isScrubbing: Boolean,
  reducedMotion: Boolean,
  accentColor: Color,
  onScrubStart: (Float) -> Unit,
  onScrubMove: (Float) -> Unit,
  onScrubCommit: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  var lastHapticTick by remember { mutableIntStateOf(-1) }
  var dragFrac by remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }

  val pulseVal = if (reducedMotion) {
    0.5f
  } else {
    val pulseTrans = rememberInfiniteTransition(label = "radial_knob_pulse")
    val p by pulseTrans.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(if (isPlaying) 760 else 1400, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "radial_knob_pulse_val"
    )
    p
  }

  Box(
    modifier = modifier
      .minimumInteractiveComponentSize()
      .height(54.dp)
      .pointerInput(Unit) {
        detectTapGestures { offset ->
          val w = (size.width * 0.45f).coerceAtLeast(1f)
          val cx = size.width * 0.5f
          val frac = ((offset.x - (cx - w)) / (2f * w)).coerceIn(0f, 1f)
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onScrubStart(frac)
          onScrubCommit(frac)
        }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = { offset ->
            val w = (size.width * 0.45f).coerceAtLeast(1f)
            val cx = size.width * 0.5f
            val frac = ((offset.x - (cx - w)) / (2f * w)).coerceIn(0f, 1f)
            dragFrac = frac
            lastHapticTick = (frac * 36f).roundToInt()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onScrubStart(frac)
          },
          onHorizontalDrag = { change, dragAmount ->
            change.consume()
            val w = (size.width * 0.45f).coerceAtLeast(1f)
            val next = (dragFrac + dragAmount / (2f * w)).coerceIn(0f, 1f)
            dragFrac = next
            val step = (next * 36f).roundToInt()
            if (step != lastHapticTick) {
              lastHapticTick = step
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            onScrubMove(next)
          },
          onDragEnd = { onScrubCommit(dragFrac) },
          onDragCancel = { onScrubCommit(dragFrac) }
        )
      }
      .testTag("np_radial_arc_scrubber")
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      if (size.width <= 4f || size.height <= 4f) return@Canvas
      val w = size.width * 0.45f
      val h = (size.height * 0.42f).coerceAtLeast(12f)
      val arcR = (w * w + h * h) / (2f * h)
      val thetaMax = asin((w / arcR).coerceIn(-0.99f, 0.99f))
      // Smile arc curving down gently under the square cover
      val bottomY = size.height * 0.72f
      val cx = size.width * 0.5f
      val cy = bottomY - arcR

      val tickCount = 73
      val clampedProgress = progress.coerceIn(0f, 1f)
      val exactHeadPos = clampedProgress * (tickCount - 1)
      val activeIdx = exactHeadPos.roundToInt()

      val baseTickLen = 6.5.dp.toPx()
      val peakTickBoost = 9.5.dp.toPx()
      val strokeW = 1.6.dp.toPx()

      for (i in 0 until tickCount) {
        val t = i.toFloat() / (tickCount - 1).toFloat()
        val theta = -thetaMax + (2f * thetaMax) * t
        // Outward radial along bottom smile arc
        val dirX = sin(theta)
        val dirY = cos(theta)

        val distFromHead = abs(i - exactHeadPos)
        val proximity = (1f - (distFromHead / 6.5f)).coerceIn(0f, 1f)
        val bellBoost = proximity * proximity * peakTickBoost
        val tickLen = baseTickLen + bellBoost

        val innerR = arcR - tickLen * 0.45f
        val outerR = arcR + tickLen * 0.55f

        val start = Offset(cx + dirX * innerR, cy + dirY * innerR)
        val end = Offset(cx + dirX * outerR, cy + dirY * outerR)

        val isPassed = i <= activeIdx
        val tickColor = if (isPassed) {
          accentColor.copy(alpha = 0.75f + 0.25f * proximity)
        } else {
          Color.White.copy(alpha = 0.20f + 0.16f * proximity)
        }

        drawLine(
          color = tickColor,
          start = start,
          end = end,
          strokeWidth = if (distFromHead < 0.8f) strokeW * 1.35f else strokeW,
          cap = StrokeCap.Round
        )
      }

      // Glowing pulsing knob at playhead
      val headTheta = -thetaMax + (2f * thetaMax) * clampedProgress
      val knobCenter = Offset(
        cx + sin(headTheta) * arcR,
        cy + cos(headTheta) * arcR
      )
      val haloRadius = (if (isScrubbing) 12.dp else 9.5.dp).toPx() * (0.85f + 0.25f * pulseVal)
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(accentColor.copy(alpha = 0.56f), Color.Transparent),
          center = knobCenter,
          radius = haloRadius
        ),
        radius = haloRadius,
        center = knobCenter
      )
      drawCircle(
        color = accentColor,
        radius = (if (isScrubbing) 5.2.dp else 4.2.dp).toPx(),
        center = knobCenter
      )
      drawCircle(
        color = Color.White,
        radius = 2.dp.toPx(),
        center = knobCenter
      )
    }
  }
}

@Composable
private fun RadialAnimatedSoundBars(
  isPlaying: Boolean,
  reducedMotion: Boolean,
  accentColor: Color
) {
  val phase = if (isPlaying && !reducedMotion) {
    val barTrans = rememberInfiniteTransition(label = "radial_eq_bars")
    val p by barTrans.animateFloat(
      initialValue = 0f,
      targetValue = (2f * PI).toFloat(),
      animationSpec = infiniteRepeatable(tween(950, easing = LinearEasing)),
      label = "radial_eq_phase"
    )
    p
  } else {
    0f
  }

  Row(
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = Modifier.height(11.dp)
  ) {
    listOf(0f, 1.4f, 2.7f, 4.1f).forEachIndexed { idx, offset ->
      val targetFrac = if (!isPlaying) {
        0.24f
      } else if (reducedMotion) {
        listOf(0.45f, 0.85f, 0.62f, 0.78f)[idx]
      } else {
        0.28f + 0.72f * (0.5f + 0.5f * sin(phase + offset))
      }
      Box(
        modifier = Modifier
          .width(2.2.dp)
          .fillMaxHeight(targetFrac)
          .clip(CircleShape)
          .background(accentColor.copy(alpha = if (isPlaying) 0.95f else 0.45f))
      )
    }
  }
}

@Composable
private fun RadialBurstHeartButton(
  isFavorite: Boolean,
  reducedMotion: Boolean,
  onClick: () -> Unit
) {
  var burstTrigger by remember { mutableIntStateOf(0) }
  var prevFav by remember { mutableStateOf(isFavorite) }
  LaunchedEffect(isFavorite) {
    if (isFavorite && !prevFav && !reducedMotion) {
      burstTrigger++
    }
    prevFav = isFavorite
  }

  val burstProgress = remember { androidx.compose.animation.core.Animatable(1f) }
  LaunchedEffect(burstTrigger) {
    if (burstTrigger > 0 && !reducedMotion) {
      burstProgress.snapTo(0f)
      burstProgress.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
    }
  }

  val heartScale by animateFloatAsState(
    targetValue = if (isFavorite) 1.18f else 1.0f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "radial_heart_scale"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .size(48.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onClick
      )
      .testTag("np_radial_favorite")
  ) {
    if (!reducedMotion && burstProgress.value < 0.99f) {
      Canvas(modifier = Modifier.size(44.dp)) {
        val p = burstProgress.value
        val maxR = size.minDimension * 0.46f
        val ringAlpha = (1f - p).coerceIn(0f, 1f)
        drawCircle(
          color = RadialHeartBurstPink.copy(alpha = ringAlpha * 0.6f),
          radius = maxR * p,
          style = Stroke(width = 2.dp.toPx() * (1f - p * 0.5f))
        )
        for (dotIdx in 0 until 6) {
          val ang = (dotIdx * 60f) * (PI / 180f).toFloat()
          val dist = maxR * (0.35f + 0.65f * p)
          val center = Offset(size.width * 0.5f + cos(ang) * dist, size.height * 0.5f + sin(ang) * dist)
          drawCircle(
            color = RadialHeartBurstPink.copy(alpha = ringAlpha),
            radius = 2.2.dp.toPx() * (1f - p * 0.4f),
            center = center
          )
        }
      }
    }

    Icon(
      imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
      contentDescription = stringResource(id = R.string.cd_favorite),
      tint = if (isFavorite) RadialHeartBurstPink else Color.White.copy(alpha = 0.85f),
      modifier = Modifier
        .size(25.dp)
        .graphicsLayer {
          scaleX = heartScale
          scaleY = heartScale
        }
    )
  }
}

@Composable
private fun RadialGlassLyricsCard(
  lyricsResult: LyricsResult?,
  positionMs: Long,
  lyricOffsetMs: Long,
  accentColor: Color,
  hazeState: HazeState,
  isKhmerUi: Boolean,
  reducedMotion: Boolean,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState,
  khmerLyricsFont: KhmerLyricsFont,
  onRetryLyrics: () -> Unit,
  onOpenFullLyrics: () -> Unit,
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

  val cardShape = RoundedCornerShape(22.dp)
  val liquidGlass = LocalAurixLiquidGlass.current
  val effectiveBlurDp = (
    if (reducedMotion) liquidGlass.blurRadiusDp.coerceIn(0f, 10f)
    else liquidGlass.blurRadiusDp.coerceIn(0f, 40f)
  ).dp
  val glassFraction = ((liquidGlass.surfaceOpacity - 0.05f) / 0.75f).coerceIn(0f, 1f)
  val glassStyle = remember(effectiveBlurDp, glassFraction) {
    HazeStyle(
      backgroundColor = Color(0xFF12141B).copy(alpha = androidx.compose.ui.util.lerp(0.07f, 0.56f, glassFraction)),
      tint = HazeTint(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.03f, 0.14f, glassFraction))),
      blurRadius = effectiveBlurDp
    )
  }

  Box(
    modifier = modifier
      .clip(cardShape)
      .then(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && effectiveBlurDp > 0.5.dp) {
          Modifier.hazeChild(state = hazeState, style = glassStyle)
        } else {
          Modifier
        }
      )
      .background(Color.White.copy(alpha = androidx.compose.ui.util.lerp(0.035f, 0.12f, glassFraction)))
      .border(
        1.dp,
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))),
        cardShape
      )
      .clickable(enabled = syncedLines.isNotEmpty() || plainLines.isNotEmpty()) { onOpenFullLyrics() }
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("np_radial_lyrics_card")
  ) {
    when {
      lyricsResult == null -> {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.2.dp,
            color = accentColor
          )
          Spacer(modifier = Modifier.width(10.dp))
          Text(
            text = if (isKhmerUi) "កំពុងស្វែងរកទំនុកច្រៀង…" else stringResource(id = R.string.finding_lyrics),
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 13.5.sp
            ),
            color = Color.White.copy(alpha = 0.78f)
          )
        }
      }

      syncedLines.isEmpty() && plainLines.isEmpty() -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = if (isKhmerUi) "រកមិនឃើញទំនុកច្រៀង" else "Lyrics not found",
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.5.sp
            ),
            color = Color.White.copy(alpha = 0.72f),
            modifier = Modifier
              .weight(1f)
              .padding(end = 10.dp)
          )
          Surface(
            onClick = onRetryLyrics,
            shape = CircleShape,
            color = accentColor,
            modifier = Modifier.minimumInteractiveComponentSize()
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = null,
                tint = Color(0xFF06080D),
                modifier = Modifier.size(14.dp)
              )
              Text(
                text = if (isKhmerUi) "ស្វែងរកទំនុកច្រៀង" else "Search lyrics",
                style = TextStyle(
                  fontFamily = RadialBilingualFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                ),
                color = Color(0xFF06080D)
              )
            }
          }
        }
      }

      syncedLines.isEmpty() -> {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = plainLines.getOrNull(0).orEmpty(),
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 16.sp,
              lineHeight = 22.sp
            ),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          plainLines.getOrNull(1)?.let { second ->
            Text(
              text = second,
              style = TextStyle(
                fontFamily = RadialBilingualFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 13.sp
              ),
              color = Color.White.copy(alpha = 0.42f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      else -> {
        val effectivePos = (positionMs + lyricOffsetMs).coerceAtLeast(0L)
        val activeIndex = remember(syncedLines, effectivePos) {
          syncedLines.indexOfLast { it.timestampMs <= effectivePos + 140L }.coerceAtLeast(0)
        }

        val radialEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
        var lastRadialIdx by remember(syncedLines) { mutableIntStateOf(activeIndex) }
        var radialDir by remember(syncedLines) { mutableIntStateOf(1) }
        val radialConveyor = remember(syncedLines) { Animatable(1f) }

        LaunchedEffect(activeIndex, reducedMotion) {
          if (reducedMotion || activeIndex == lastRadialIdx) {
            lastRadialIdx = activeIndex
            radialConveyor.snapTo(1f)
          } else {
            radialDir = if (activeIndex > lastRadialIdx) 1 else -1
            lastRadialIdx = activeIndex
            radialConveyor.snapTo(0f)
            radialConveyor.animateTo(
              targetValue = 1f,
              animationSpec = tween(durationMillis = 380, easing = radialEase)
            )
          }
        }

        val radialP = radialConveyor.value.coerceIn(0f, 1f)
        val current = syncedLines.getOrNull(activeIndex) ?: return@Box
        val next = syncedLines.getOrNull(activeIndex + 1)
        val nextTs = next?.timestampMs ?: (current.timestampMs + 3400L)
        val lineDur = (nextTs - current.timestampMs).coerceIn(650L, 9000L)
        val sweep = ((effectivePos - current.timestampMs).toFloat() / lineDur.toFloat()).coerceIn(0f, 1f)

        val currentIsKhmer = remember(current.text) {
          current.text.any { ch -> ch in '\u1780'..'\u17FF' || ch in '\u19E0'..'\u19FF' }
        }

        val khmerSub = if (khmerTranslationState.enabled) {
          khmerTranslationState.translationsByLineIndex[activeIndex]?.takeIf { it.isNotBlank() }
            ?: khmerTranslationState.translationsByOriginalLine[current.text.trim()]?.takeIf { it.isNotBlank() }
        } else {
          null
        }

        val clamped = if (reducedMotion) 1f else sweep.coerceIn(0f, 1f)
        val crestColor = lerp(accentColor, Color.White, 0.28f)
        val sweepBrush = when {
          clamped <= 0.02f -> SolidColor(Color.White.copy(alpha = if (currentIsKhmer) 0.56f else 0.44f))
          clamped >= 0.98f -> SolidColor(Color.White)
          else -> {
            val s0 = (clamped - 0.18f).coerceIn(0.01f, 0.90f)
            val sMid = (clamped - 0.02f).coerceIn(s0 + 0.02f, 0.95f)
            val s1 = (clamped + 0.14f).coerceIn(sMid + 0.02f, 0.99f)
            Brush.horizontalGradient(
              0.0f to Color.White,
              s0 to Color.White,
              sMid to crestColor,
              s1 to Color.White.copy(alpha = if (currentIsKhmer) 0.56f else 0.44f),
              1.0f to Color.White.copy(alpha = if (currentIsKhmer) 0.56f else 0.44f)
            )
          }
        }

        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          if (currentIsKhmer) {
            Text(
              text = rememberKhmerLyricsText(
                text = current.text,
                khmerLyricsFont = khmerLyricsFont,
                baseFontSize = 17.sp,
                isBold = false,
                fontWeight = FontWeight.SemiBold
              ),
              style = TextStyle(
                fontSize = 17.sp,
                lineHeight = 26.sp,
                letterSpacing = 0.sp,
                brush = sweepBrush
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.graphicsLayer {
                if (!reducedMotion) {
                  alpha = 0.48f + 0.52f * radialP
                  translationY = radialDir * (1f - radialP) * 14.dp.toPx()
                }
              }
            )
          } else {
            val glowAlpha = if (reducedMotion) 0f else sin(clamped * PI).toFloat().coerceIn(0f, 1f)
            Text(
              text = current.text,
              style = TextStyle(
                fontFamily = RadialBilingualFamily,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 17.sp,
                lineHeight = 23.sp,
                brush = sweepBrush,
                shadow = if (glowAlpha > 0.06f) {
                  Shadow(
                    color = accentColor.copy(alpha = 0.62f * glowAlpha),
                    offset = Offset.Zero,
                    blurRadius = 14f * glowAlpha
                  )
                } else null
              ),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.graphicsLayer {
                if (!reducedMotion) {
                  alpha = 0.48f + 0.52f * radialP
                  translationY = radialDir * (1f - radialP) * 14.dp.toPx()
                }
              }
            )
          }
          if (!khmerSub.isNullOrBlank()) {
            Text(
              text = rememberKhmerLyricsText(
                text = khmerSub,
                khmerLyricsFont = khmerLyricsFont,
                baseFontSize = 12.5.sp,
                isBold = false
              ),
              style = TextStyle(fontSize = 12.5.sp, lineHeight = 19.sp, letterSpacing = 0.sp),
              color = accentColor.copy(alpha = 0.88f),
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.graphicsLayer {
                if (!reducedMotion) {
                  alpha = 0.50f + 0.50f * radialP
                  translationY = radialDir * (1f - radialP) * 11.dp.toPx()
                }
              }
            )
          }
          if (next != null && next.text.isNotBlank()) {
            val nextIsKhmer = remember(next.text) {
              next.text.any { ch -> ch in '\u1780'..'\u17FF' || ch in '\u19E0'..'\u19FF' }
            }
            val nextMotionMod = Modifier.graphicsLayer {
              if (!reducedMotion) {
                alpha = 0.28f + 0.72f * radialP
                translationY = radialDir * (1f - radialP) * 10.dp.toPx()
              }
            }
            if (nextIsKhmer) {
              Text(
                text = rememberKhmerLyricsText(
                  text = next.text,
                  khmerLyricsFont = khmerLyricsFont,
                  baseFontSize = 13.5.sp,
                  isBold = false,
                  fontWeight = FontWeight.Normal
                ),
                style = TextStyle(
                  fontSize = 13.5.sp,
                  lineHeight = 20.sp,
                  letterSpacing = 0.sp
                ),
                color = Color.White.copy(alpha = 0.52f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = nextMotionMod
              )
            } else {
              Text(
                text = next.text,
                style = TextStyle(
                  fontFamily = RadialBilingualFamily,
                  fontWeight = FontWeight.Medium,
                  fontSize = 13.5.sp,
                  lineHeight = 18.sp
                ),
                color = Color.White.copy(alpha = 0.38f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = nextMotionMod
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RadialHeroPlayPauseButton(
  isPlaying: Boolean,
  accentColor: Color,
  reducedMotion: Boolean,
  onClick: () -> Unit
) {
  val spinAngle = if (isPlaying && !reducedMotion) {
    val ringTrans = rememberInfiniteTransition(label = "radial_play_ring")
    val a by ringTrans.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing)),
      label = "radial_play_spin"
    )
    a
  } else {
    0f
  }

  val rippleFrac = if (isPlaying && !reducedMotion) {
    val ripTrans = rememberInfiniteTransition(label = "radial_play_ripple")
    val r by ripTrans.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing)),
      label = "radial_play_rip"
    )
    r
  } else {
    0f
  }

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier.size(80.dp)
  ) {
    // Rotating accent ring + pulsing ripple visible only while playing
    if (isPlaying) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val btnRadius = 31.dp.toPx()

        if (!reducedMotion) {
          val rippleRadius = btnRadius + rippleFrac * 11.dp.toPx()
          drawCircle(
            color = accentColor.copy(alpha = (1f - rippleFrac) * 0.45f),
            radius = rippleRadius,
            center = center,
            style = Stroke(width = 1.6.dp.toPx())
          )
        }

        val ringR = btnRadius + 5.dp.toPx()
        drawArc(
          brush = Brush.sweepGradient(
            colors = listOf(
              accentColor,
              accentColor.copy(alpha = 0.25f),
              Color.White.copy(alpha = 0.85f),
              accentColor
            )
          ),
          startAngle = spinAngle,
          sweepAngle = 290f,
          useCenter = false,
          topLeft = Offset(center.x - ringR, center.y - ringR),
          size = androidx.compose.ui.geometry.Size(ringR * 2f, ringR * 2f),
          style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round)
        )
      }
    }

    Surface(
      onClick = onClick,
      shape = CircleShape,
      color = Color.White,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(62.dp)
        .testTag("np_radial_play_pause")
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
          contentDescription = stringResource(id = if (isPlaying) R.string.cd_pause else R.string.cd_play),
          tint = Color(0xFF06070A),
          modifier = Modifier.size(30.dp)
        )
      }
    }
  }
}

@Composable
private fun RadialTopRightSettingsPopover(
  popoverWidth: Dp,
  hazeState: HazeState,
  accentColor: Color,
  isKhmerUi: Boolean,
  selectedColorMode: Int,
  playbackSpeed: Float,
  khmerTranslationEnabled: Boolean,
  onToggleLanguage: (Boolean) -> Unit,
  onSelectColorMode: (Int) -> Unit,
  onSetPlaybackSpeed: (Float) -> Unit,
  onToggleKhmerTranslation: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onOpenDetails: () -> Unit,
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

  val popoverShape = RoundedCornerShape(24.dp)
  val tintMix = if (customTint != null) glassStyle.tintStrength else if (glassStyle.isPrism) 0.14f else 0f
  val hazeTintColor = if (customTint != null) {
    customTint.copy(alpha = (liquidGlass.surfaceOpacity * glassStyle.tintStrength * 0.42f).coerceIn(0.02f, 0.22f))
  } else if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) {
    Color(0xFF060812).copy(alpha = 0.22f)
  } else {
    Color.Transparent
  }
  val popoverHazeStyle = remember(effectiveBlurDp, hazeTintColor) {
    HazeStyle(
      backgroundColor = Color(0xFF0B0E18).copy(alpha = 0.10f),
      tint = HazeTint(hazeTintColor),
      blurRadius = effectiveBlurDp,
      noiseFactor = 0f
    )
  }
  val frostedFillBrush = remember(opacityScale, accentColor, supportsBlur, customTint, glassStyle) {
    val baseTop = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF070912) else Color(0xFF191D2B)
    val baseMid = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF05060D) else Color(0xFF0E1019)
    val baseBot = if (glassStyle == com.example.ui.glass.AurixGlassStyle.SMOKED) Color(0xFF070912) else lerp(Color(0xFF121520), accentColor, 0.14f)
    val topC = if (customTint != null) lerp(baseTop, customTint, tintMix) else baseTop
    val midC = if (customTint != null) lerp(baseMid, customTint, tintMix * 0.72f) else baseMid
    val botC = if (customTint != null) lerp(baseBot, customTint, tintMix * 0.84f) else baseBot
    val floor = if (!supportsBlur) 0.54f else 0.04f
    val aTop = ((if (supportsBlur) 0.24f else 0.58f) * opacityScale).coerceIn(floor, 0.76f)
    val aMid = ((if (supportsBlur) 0.16f else 0.52f) * opacityScale).coerceIn(floor * 0.9f, 0.70f)
    val aBot = ((if (supportsBlur) 0.20f else 0.56f) * opacityScale).coerceIn(floor, 0.74f)
    Brush.linearGradient(
      colors = listOf(topC.copy(alpha = aTop), midC.copy(alpha = aMid), botC.copy(alpha = aBot)),
      start = Offset.Zero,
      end = Offset(620f, 760f)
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
        Color.White.copy(alpha = (0.42f * borderScale).coerceIn(0.18f, 0.70f)),
        Color.White.copy(alpha = (0.12f * borderScale).coerceIn(0.06f, 0.28f)),
        accentColor.copy(alpha = (0.32f * borderScale).coerceIn(0.14f, 0.56f))
      )
    )
  }
  val pillIdleAlpha = androidx.compose.ui.util.lerp(0.07f, 0.14f, glassFraction)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color.Black.copy(alpha = 0.20f * animP))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      )
      .testTag("np_radial_popover_scrim")
  ) {
    Column(
      modifier = Modifier
        .align(Alignment.TopEnd)
        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
        .padding(top = 56.dp, end = 16.dp)
        .width(popoverWidth)
        .graphicsLayer {
          val sc = androidx.compose.ui.util.lerp(0.86f, 1f, animP)
          scaleX = sc
          scaleY = sc
          alpha = animP
          transformOrigin = TransformOrigin(1f, 0f)
        }
        .clip(popoverShape)
        .then(
          if (supportsBlur) {
            Modifier.hazeChild(state = hazeState, style = popoverHazeStyle)
          } else {
            Modifier
          }
        )
        .background(frostedFillBrush)
        .drawBehind {
          // 135° frosted crystal specular gloss + crisp top catch-light rim
          val sheenAlpha = (0.12f * opacityScale).coerceIn(0.04f, 0.22f)
          drawRect(
            brush = Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = sheenAlpha),
                Color.Transparent,
                Color.White.copy(alpha = sheenAlpha * 0.5f)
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
                Color.White.copy(alpha = (0.68f * borderScale).coerceIn(0.28f, 0.88f)),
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
          shape = popoverShape
        )
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .padding(14.dp)
        .testTag("np_radial_settings_popover"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      // Language segmented pills: KH / EN
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = if (isKhmerUi) "ភាសា" else "Language",
          style = TextStyle(
            fontFamily = RadialBilingualFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp
          ),
          color = Color.White.copy(alpha = 0.68f)
        )
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(Color.White.copy(alpha = pillIdleAlpha))
            .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
            .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          listOf(true to "KH", false to "EN").forEach { (khOption, label) ->
            val selected = isKhmerUi == khOption
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(CircleShape)
                .background(if (selected) accentColor else Color.Transparent)
                .clickable { onToggleLanguage(khOption) }
                .testTag(if (khOption) "np_radial_lang_kh" else "np_radial_lang_en")
            ) {
              Text(
                text = label,
                style = TextStyle(
                  fontFamily = RadialOutfitFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 12.sp
                ),
                color = if (selected) Color(0xFF07090F) else Color.White.copy(alpha = 0.85f)
              )
            }
          }
        }
      }

      // Color dots: Auto from cover + 4 fixed accents
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = if (isKhmerUi) "ពណ៌ភ្លឺ" else "Accent",
          style = TextStyle(
            fontFamily = RadialBilingualFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp
          ),
          color = Color.White.copy(alpha = 0.68f)
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          // Auto from cover dot
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(30.dp)
              .clip(CircleShape)
              .background(
                Brush.sweepGradient(
                  listOf(Color(0xFF63D2FF), Color(0xFFC48CFF), Color(0xFFFF7AA8), Color(0xFF63D2FF))
                )
              )
              .border(
                width = if (selectedColorMode == -1) 2.dp else 1.dp,
                color = if (selectedColorMode == -1) Color.White else Color.White.copy(alpha = 0.25f),
                shape = CircleShape
              )
              .clickable { onSelectColorMode(-1) }
              .testTag("np_radial_color_auto")
          ) {
            if (selectedColorMode == -1) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = if (isKhmerUi) "ស្វ័យប្រវត្តិពីគម្រប" else "Auto from cover",
                tint = Color(0xFF07090F),
                modifier = Modifier.size(14.dp)
              )
            }
          }

          RadialPresetColors.forEachIndexed { idx, preset ->
            val active = selectedColorMode == idx
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(28.dp)
                .clip(CircleShape)
                .background(preset)
                .border(
                  width = if (active) 2.dp else 0.dp,
                  color = if (active) Color.White else Color.Transparent,
                  shape = CircleShape
                )
                .clickable { onSelectColorMode(idx) }
                .testTag("np_radial_color_$idx")
            ) {
              if (active) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = Color(0xFF07090F),
                  modifier = Modifier.size(13.dp)
                )
              }
            }
          }
        }
      }

      // Speed pills: 0.75x, 1x, 1.25x, 1.5x
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = if (isKhmerUi) "ល្បឿន" else "Speed",
          style = TextStyle(
            fontFamily = RadialBilingualFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 11.5.sp
          ),
          color = Color.White.copy(alpha = 0.68f)
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          listOf(0.75f, 1.0f, 1.25f, 1.5f).forEach { spd ->
            val selected = abs(playbackSpeed - spd) < 0.04f
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .weight(1f)
                .minimumInteractiveComponentSize()
                .height(34.dp)
                .clip(CircleShape)
                .background(if (selected) accentColor else Color.White.copy(alpha = pillIdleAlpha))
                .border(
                  width = 0.75.dp,
                  color = if (selected) accentColor else Color.White.copy(alpha = 0.16f),
                  shape = CircleShape
                )
                .clickable { onSetPlaybackSpeed(spd) }
            ) {
              Text(
                text = if (spd == 1.0f) "1x" else "${spd}x",
                style = TextStyle(
                  fontFamily = RadialOutfitFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 11.sp
                ),
                color = if (selected) Color(0xFF07090F) else Color.White.copy(alpha = 0.88f)
              )
            }
          }
        }
      }

      // Crisp labeled crystal action pills (Translate · Themes · Details)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(CircleShape)
            .background(if (khmerTranslationEnabled) accentColor.copy(alpha = 0.24f) else Color.White.copy(alpha = pillIdleAlpha))
            .border(
              0.8.dp,
              if (khmerTranslationEnabled) accentColor.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.16f),
              CircleShape
            )
            .clickable { onToggleKhmerTranslation() }
            .padding(horizontal = 6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Translate,
            contentDescription = stringResource(id = R.string.lyrics_khmer_translate_cd),
            tint = if (khmerTranslationEnabled) accentColor else Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = if (isKhmerUi) "ប្រែ" else "KH",
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp
            ),
            color = if (khmerTranslationEnabled) accentColor else Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = pillIdleAlpha))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onOpenSkinPicker() }
            .padding(horizontal = 6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = stringResource(id = R.string.cd_choose_player_skin),
            tint = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = if (isKhmerUi) "រចនា" else "Themes",
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp
            ),
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
          modifier = Modifier
            .weight(1f)
            .minimumInteractiveComponentSize()
            .height(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = pillIdleAlpha))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable { onOpenDetails() }
            .padding(horizontal = 6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.MoreHoriz,
            contentDescription = stringResource(id = R.string.cd_song_details),
            tint = Color.White.copy(alpha = 0.90f),
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = if (isKhmerUi) "បន្ថែម" else "Info",
            style = TextStyle(
              fontFamily = RadialBilingualFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 11.sp
            ),
            color = Color.White.copy(alpha = 0.90f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

private fun formatRadialTime(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
