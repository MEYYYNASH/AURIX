package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.model.Song
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 120Hz GPU-accelerated dynamic animated background gradient derived from the currently playing
 * album artwork's extracted multi-stop palette.
 *
 * Architecture guarantees zero composition churn per frame:
 * - All animated colors (`State<Color>`) and smooth orbital phase timers (`State<Float>`) are kept
 *   un-delegated and read EXCLUSIVELY inside the `Canvas` draw phase and `graphicsLayer`.
 * - Replaces heavy full-resolution `Modifier.blur(40.dp)` / nested `Haze` passes with lush,
 *   organic multi-orb radial aurora washes + tinted obsidian depth + silky diagonal ambient sheen.
 */
@Composable
fun DynamicPlayerAuroraBackground(
  song: Song?,
  palette: ArtworkGradientPalette,
  isPlaying: Boolean,
  enabled: Boolean = true,
  reducedMotion: Boolean = false,
  dimLevel: Float = 0.44f,
  showSubtleArtworkTexture: Boolean = false,
  showFloatingParticles: Boolean = false,
  modifier: Modifier = Modifier
) {
  val colorSpec = remember(reducedMotion) {
    if (reducedMotion) snap<Color>() else tween<Color>(durationMillis = 720, easing = FastOutSlowInEasing)
  }
  val primaryState = animateColorAsState(
    targetValue = if (enabled) palette.primary else Color(0xFF1D2436),
    animationSpec = colorSpec,
    label = "aurora_primary"
  )
  val secondaryState = animateColorAsState(
    targetValue = if (enabled) palette.secondary else Color(0xFF131826),
    animationSpec = colorSpec,
    label = "aurora_secondary"
  )
  val accentState = animateColorAsState(
    targetValue = if (enabled) palette.accent else Color(0xFF28324A),
    animationSpec = colorSpec,
    label = "aurora_accent"
  )
  val deepBaseState = animateColorAsState(
    targetValue = if (enabled) palette.deepBase else Color(0xFF06080E),
    animationSpec = colorSpec,
    label = "aurora_deep_base"
  )
  val playEnergyState = animateFloatAsState(
    targetValue = if (isPlaying && enabled) 1.0f else 0.62f,
    animationSpec = if (reducedMotion) snap() else tween(durationMillis = 650, easing = FastOutSlowInEasing),
    label = "aurora_play_energy"
  )

  // Continuous, slow, hypnotic Lissajous orbital phases — read strictly in Canvas draw phase
  val phasePrimaryState: State<Float>
  val phaseSecondaryState: State<Float>
  val phaseSheenState: State<Float>
  if (reducedMotion || !enabled) {
    phasePrimaryState = remember { mutableFloatStateOf(0.85f) }
    phaseSecondaryState = remember { mutableFloatStateOf(2.15f) }
    phaseSheenState = remember { mutableFloatStateOf(0.35f) }
  } else {
    val infinite = rememberInfiniteTransition(label = "aurix_player_aurora_motion")
    phasePrimaryState = infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 15000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "aurora_phase_1"
    )
    phaseSecondaryState = infinite.animateFloat(
      initialValue = 0f,
      targetValue = (2.0 * PI).toFloat(),
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 21000, easing = LinearEasing),
        repeatMode = RepeatMode.Restart
      ),
      label = "aurora_phase_2"
    )
    phaseSheenState = infinite.animateFloat(
      initialValue = 0f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(
        animation = tween(durationMillis = 12000, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse
      ),
      label = "aurora_sheen"
    )
  }

  val clampedDim = dimLevel.coerceIn(0.18f, 0.85f)
  val intensityBoost = (1.18f - clampedDim * 0.48f).coerceIn(0.55f, 1.15f)

  Box(modifier = modifier.fillMaxSize()) {
    // Optional ultra-light downsampled artwork wash (96px decode, zero RenderEffect blur cost)
    if (showSubtleArtworkTexture && enabled && song != null) {
      val bgModel = resolveArtworkModel(song.artworkUrl, song.source)
      if (bgModel != null) {
        val context = LocalContext.current
        val lowResReq = remember(context, bgModel) {
          ImageRequest.Builder(context)
            .data(bgModel)
            .size(96)
            .crossfade(320)
            .build()
        }
        AsyncImage(
          model = lowResReq,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              val p1 = phasePrimaryState.value
              val energy = playEnergyState.value
              val scale = 1.48f + 0.08f * sin(p1) * energy
              scaleX = scale
              scaleY = scale
              translationX = cos(p1 * 0.5f) * 18f * density * energy
              translationY = sin(p1 * 0.5f) * 14f * density * energy
              alpha = (0.20f * intensityBoost).coerceIn(0.08f, 0.24f)
            }
        )
      }
    }

    // Pure GPU Canvas: multi-stop base + 3 organic drifting artwork color aurora washes + ambient depth scrim
    Canvas(modifier = Modifier.fillMaxSize()) {
      val w = size.width
      val h = size.height
      if (w <= 2f || h <= 2f) return@Canvas

      val primary = primaryState.value
      val secondary = secondaryState.value
      val accent = accentState.value
      val deepBase = deepBaseState.value
      val energy = playEnergyState.value
      val p1 = phasePrimaryState.value
      val p2 = phaseSecondaryState.value
      val sheen = phaseSheenState.value

      // 1. Rich deep artwork-tinted base gradient
      val topBase = lerp(deepBase, primary, 0.30f * intensityBoost)
      val midBase = lerp(Color(0xFF07080F), secondary, 0.22f * intensityBoost)
      val botBase = lerp(Color(0xFF04050A), deepBase, 0.45f)
      drawRect(
        brush = Brush.linearGradient(
          colors = listOf(topBase, midBase, botBase),
          start = Offset(w * (0.15f + 0.25f * sheen), 0f),
          end = Offset(w * (0.85f - 0.25f * sheen), h)
        )
      )

      // 2. Primary dominant artwork aurora orb (upper-left to upper-center orbital drift)
      val orb1Center = Offset(
        x = w * (0.30f + 0.24f * cos(p1) * energy),
        y = h * (0.22f + 0.11f * sin(p1 * 0.85f) * energy)
      )
      val orb1Radius = (maxOf(w, h) * (0.72f + 0.07f * sin(p2))).coerceAtLeast(120f)
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to primary.copy(alpha = (0.58f * energy * intensityBoost).coerceIn(0.18f, 0.68f)),
            0.46f to primary.copy(alpha = (0.26f * energy * intensityBoost).coerceIn(0.08f, 0.34f)),
            1.0f to Color.Transparent
          ),
          center = orb1Center,
          radius = orb1Radius
        ),
        radius = orb1Radius,
        center = orb1Center
      )

      // 3. Secondary complementary artwork aurora orb (mid-right to lower-center sweep)
      val orb2Center = Offset(
        x = w * (0.76f - 0.25f * sin(p2) * energy),
        y = h * (0.50f + 0.14f * cos(p2 * 0.9f) * energy)
      )
      val orb2Radius = (maxOf(w, h) * (0.68f + 0.06f * cos(p1))).coerceAtLeast(120f)
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to secondary.copy(alpha = (0.48f * energy * intensityBoost).coerceIn(0.14f, 0.58f)),
            0.50f to secondary.copy(alpha = (0.20f * energy * intensityBoost).coerceIn(0.06f, 0.28f)),
            1.0f to Color.Transparent
          ),
          center = orb2Center,
          radius = orb2Radius
        ),
        radius = orb2Radius,
        center = orb2Center
      )

      // 4. Tertiary luminous highlight orb (soft halo behind cover & upper lyrics)
      val orb3Center = Offset(
        x = w * (0.50f + 0.22f * sin(p1 * 0.65f + 1.4f) * energy),
        y = h * (0.34f + 0.12f * cos(p2 * 0.75f + 0.7f) * energy)
      )
      val orb3Radius = (w * (0.78f + 0.10f * sheen)).coerceAtLeast(100f)
      drawCircle(
        brush = Brush.radialGradient(
          colorStops = arrayOf(
            0.0f to accent.copy(alpha = (0.30f * energy * intensityBoost).coerceIn(0.08f, 0.38f)),
            0.55f to accent.copy(alpha = (0.10f * energy * intensityBoost).coerceIn(0.02f, 0.16f)),
            1.0f to Color.Transparent
          ),
          center = orb3Center,
          radius = orb3Radius
        ),
        radius = orb3Radius,
        center = orb3Center,
        blendMode = BlendMode.Plus
      )

      // 5. Optional gentle luminous dust motes (drawn in same GPU pass, zero recompositions)
      if (showFloatingParticles && !reducedMotion && enabled) {
        val baseDotR = 1.7f * density
        for (i in 0 until 8) {
          val seed = i * 0.785398f
          val yFrac = ((1f - ((sheen * 0.75f + i * 0.137f) % 1f)) + 1f) % 1f
          val xFrac = (0.12f + (i * 0.115f) % 0.78f) + 0.03f * sin(p1 + seed)
          val fade = sin(yFrac * PI).toFloat().coerceIn(0f, 1f)
          drawCircle(
            color = accent.copy(alpha = 0.28f * fade * energy),
            radius = baseDotR * (0.8f + (i % 3) * 0.28f),
            center = Offset(w * xFrac, h * yFrac)
          )
        }
      }

      // 6. Smooth cinematic contrast vignette so lyrics, controls, and metadata remain crisp
      drawRect(
        brush = Brush.verticalGradient(
          colorStops = arrayOf(
            0.0f to Color(0xFF04050A).copy(alpha = (0.30f + clampedDim * 0.34f).coerceIn(0.24f, 0.74f)),
            0.42f to Color(0xFF05060C).copy(alpha = (0.18f + clampedDim * 0.30f).coerceIn(0.18f, 0.64f)),
            0.78f to Color(0xFF04050A).copy(alpha = (0.48f + clampedDim * 0.36f).coerceIn(0.45f, 0.86f)),
            1.0f to Color(0xFF030408).copy(alpha = (0.72f + clampedDim * 0.24f).coerceIn(0.68f, 0.94f))
          )
        )
      )
    }
  }
}
