package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.Song
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min

/**
 * Physics-driven vinyl turntable rotation angle (degrees, 0f..360f).
 *
 * - Smoothly accelerates (motor spin-up ~350ms) when [isPlaying] becomes true.
 * - Smoothly decelerates (platter coast-down friction ~550ms) to a complete stop when paused,
 *   preserving the exact resting angle with zero jump and zero CPU work once stopped.
 * - Scales angular velocity subtly with [playbackSpeed] (0.5x..2.0x).
 * - Returns a [State] object so callers can read `.value` solely inside `Modifier.graphicsLayer`
 *   to achieve 120Hz GPU-only rotation with zero recompositions per frame.
 */
@Composable
fun rememberVinylSpinAngle(
  isPlaying: Boolean,
  playbackSpeed: Float = 1.0f,
  reducedMotion: Boolean = false,
  baseDegPerSec: Float = 66f
): State<Float> {
  val angleState = remember { mutableFloatStateOf(0f) }
  val velocityState = remember { mutableFloatStateOf(0f) }

  LaunchedEffect(isPlaying, playbackSpeed, reducedMotion, baseDegPerSec) {
    if (reducedMotion) {
      velocityState.floatValue = 0f
      return@LaunchedEffect
    }
    val targetVelocity = if (isPlaying) {
      baseDegPerSec * playbackSpeed.coerceIn(0.5f, 2.0f)
    } else {
      0f
    }

    // If paused and already completely at rest, do not run the frame loop.
    if (!isPlaying && velocityState.floatValue <= 0.25f) {
      velocityState.floatValue = 0f
      return@LaunchedEffect
    }

    var lastFrameNanos = withFrameNanos { it }
    while (true) {
      val now = withFrameNanos { it }
      val dtSec = ((now - lastFrameNanos).coerceIn(0L, 50_000_000L)) / 1_000_000_000f
      lastFrameNanos = now

      val currentVel = velocityState.floatValue
      // Faster torque on spin-up, natural gentle coast-down on pause
      val tau = if (targetVelocity > currentVel) 0.24f else 0.38f
      val alpha = 1f - exp((-dtSec / tau).toDouble()).toFloat()
      val nextVel = currentVel + (targetVelocity - currentVel) * alpha
      velocityState.floatValue = nextVel

      if (nextVel > 0.05f) {
        angleState.floatValue = (angleState.floatValue + nextVel * dtSec) % 360f
      }

      // Stop frame loop cleanly once platter has coasted to rest while paused
      if (!isPlaying && abs(nextVel) < 0.25f) {
        velocityState.floatValue = 0f
        break
      }
    }
  }

  return angleState
}

/**
 * High-craft spinning grooved vinyl LP record with:
 * - Precision concentric micro-grooves + silent track divider bands
 * - Spinning circular album-artwork center label + metallic spindle
 * - World-space fixed studio specular reflection so light glides over rotating grooves
 * - Optional reactive color aura while playing
 */
@Composable
fun SpinningVinylDisc(
  song: Song,
  angleState: State<Float>,
  discSize: Dp,
  accentColor: Color,
  secondaryColor: Color,
  isPlaying: Boolean,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
  showAmbientAura: Boolean = true,
  outlineBorderColor: Color? = null,
  outlineBorderWidth: Dp = 0.dp,
  onClick: (() -> Unit)? = null
) {
  val haptic = LocalHapticFeedback.current
  val discCd = stringResource(
    id = if (isPlaying) R.string.np_vinyl_cd_playing else R.string.np_vinyl_cd_paused
  )

  val auraTransition = if (showAmbientAura && !reducedMotion && isPlaying) {
    rememberInfiniteTransition(label = "vinyl_aura_transition")
  } else {
    null
  }
  val auraPulseState = auraTransition?.animateFloat(
    initialValue = 0.96f,
    targetValue = 1.07f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
      repeatMode = RepeatMode.Reverse
    ),
    label = "vinyl_aura_pulse"
  )
  val playingScaleState = animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.965f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = Spring.DampingRatioLowBouncy,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "vinyl_play_scale"
  )

  Box(
    modifier = modifier,
    contentAlignment = Alignment.Center
  ) {
    if (showAmbientAura) {
      Box(
        modifier = Modifier
          .size(discSize + 36.dp)
          .graphicsLayer {
            val s = when {
              !isPlaying -> 0.86f
              reducedMotion -> 1.0f
              else -> auraPulseState?.value ?: 1.0f
            }
            scaleX = s
            scaleY = s
            alpha = if (isPlaying) 0.72f else 0.24f
          }
          .drawBehind {
            if (size.minDimension <= 0f) return@drawBehind
            val center = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(
              brush = Brush.radialGradient(
                colors = listOf(
                  accentColor.copy(alpha = 0.54f),
                  secondaryColor.copy(alpha = 0.24f),
                  Color.Transparent
                ),
                center = center,
                radius = (size.maxDimension * 0.5f).coerceAtLeast(1f)
              ),
              radius = (size.minDimension * 0.5f).coerceAtLeast(1f),
              center = center
            )
          }
      )
    }

    val interactiveModifier = if (onClick != null) {
      Modifier
        .semantics { contentDescription = discCd }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button
        ) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onClick()
        }
    } else {
      Modifier
    }

    Box(
      modifier = Modifier
        .size(discSize)
        .graphicsLayer {
          val s = playingScaleState.value
          scaleX = s
          scaleY = s
        }
        .shadow(22.dp, CircleShape, ambientColor = Color.Black, spotColor = Color.Black)
        .clip(CircleShape)
        .background(Color(0xFF0E0F13))
        .then(
          if (outlineBorderColor != null && outlineBorderWidth > 0.dp) {
            Modifier.border(outlineBorderWidth, outlineBorderColor, CircleShape)
          } else {
            Modifier
          }
        )
        .then(interactiveModifier)
        .testTag("np_vinyl_disc"),
      contentAlignment = Alignment.Center
    ) {
      // 1) Rotating vinyl grooves + subtle organic micro-glint + spinning album-art center label
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { rotationZ = angleState.value },
        contentAlignment = Alignment.Center
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val radius = size.minDimension * 0.5f
          val center = Offset(size.width * 0.5f, size.height * 0.5f)

          // Deep matte-obsidian vinyl body
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(
                Color(0xFF191B22),
                Color(0xFF0E0F14),
                Color(0xFF14161D),
                Color(0xFF0B0C10)
              ),
              center = center,
              radius = radius
            ),
            radius = radius,
            center = center
          )

          // Rotating vinyl sheen streaks (gives unmistakable visual rotation even on peeking outer edge)
          drawCircle(
            brush = Brush.sweepGradient(
              0.00f to Color.Transparent,
              0.07f to Color.White.copy(alpha = 0.20f),
              0.14f to accentColor.copy(alpha = 0.16f),
              0.22f to Color.Transparent,
              0.50f to Color.Transparent,
              0.57f to Color.White.copy(alpha = 0.18f),
              0.64f to secondaryColor.copy(alpha = 0.14f),
              0.72f to Color.Transparent,
              1.00f to Color.Transparent,
              center = center
            ),
            radius = radius * 0.96f,
            center = center
          )

          // Concentric analog LP micro-grooves with realistic track-divider silent bands
          val grooveCount = 22
          for (i in 0 until grooveCount) {
            val t = i.toFloat() / (grooveCount - 1).toFloat()
            val grooveRadius = radius * (0.46f + t * 0.48f)
            val isTrackBreak = (i == 6 || i == 13 || i == 19)
            val strokePx = if (isTrackBreak) 1.6.dp.toPx() else 0.8.dp.toPx()
            val alpha = when {
              isTrackBreak -> 0.18f
              i % 3 == 0 -> 0.11f
              else -> 0.05f
            }
            drawCircle(
              color = if (isTrackBreak) Color.Black.copy(alpha = 0.60f) else Color.White.copy(alpha = alpha),
              radius = grooveRadius,
              center = center,
              style = Stroke(width = strokePx)
            )
            if (isTrackBreak) {
              drawCircle(
                color = Color.White.copy(alpha = 0.12f),
                radius = grooveRadius + 1.2.dp.toPx(),
                center = center,
                style = Stroke(width = 0.7.dp.toPx())
              )
            }
          }

          // Classic Technics-style outer platter strobe speed dots (clearly glide as record spins!)
          val strobeCount = 36
          val strobeRadius = radius * 0.965f
          for (s in 0 until strobeCount) {
            val rad = (s * (360.0 / strobeCount)) * (kotlin.math.PI / 180.0)
            val dx = center.x + (kotlin.math.cos(rad) * strobeRadius).toFloat()
            val dy = center.y + (kotlin.math.sin(rad) * strobeRadius).toFloat()
            val isMajor = (s % 6 == 0)
            drawCircle(
              color = if (isMajor) accentColor.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.34f),
              radius = if (isMajor) 2.2.dp.toPx() else 1.25.dp.toPx(),
              center = Offset(dx, dy)
            )
          }

          // Rotating radial groove catch-arcs on outer & mid tracks (visible even when peeking behind sleeve)
          val arcInset = radius * 0.22f
          drawArc(
            color = Color.White.copy(alpha = 0.22f),
            startAngle = 14f,
            sweepAngle = 42f,
            useCenter = false,
            topLeft = Offset(arcInset, arcInset),
            size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
          )
          drawArc(
            color = accentColor.copy(alpha = 0.32f),
            startAngle = 194f,
            sweepAngle = 42f,
            useCenter = false,
            topLeft = Offset(arcInset, arcInset),
            size = Size(size.width - arcInset * 2f, size.height - arcInset * 2f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
          )

          // Inner deadwax run-out groove ring
          drawCircle(
            color = Color.White.copy(alpha = 0.14f),
            radius = radius * 0.44f,
            center = center,
            style = Stroke(width = 0.9.dp.toPx())
          )

          // Etched catalog markers in deadwax
          drawCircle(
            color = accentColor.copy(alpha = 0.85f),
            radius = 2.6.dp.toPx(),
            center = Offset(center.x + radius * 0.415f, center.y)
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.60f),
            radius = 1.8.dp.toPx(),
            center = Offset(center.x - radius * 0.415f, center.y)
          )

          // Outer raised lead-in rim highlight
          drawCircle(
            color = Color.White.copy(alpha = 0.20f),
            radius = radius - 1.2.dp.toPx(),
            center = center,
            style = Stroke(width = 1.4.dp.toPx())
          )
        }

        // Spinning Circular Album-Art Center Label
        val labelSize = discSize * 0.40f
        Box(
          modifier = Modifier
            .size(labelSize)
            .clip(CircleShape)
            .background(
              Brush.radialGradient(
                listOf(accentColor.copy(alpha = 0.85f), secondaryColor.copy(alpha = 0.92f))
              )
            )
            .border(2.dp, Color(0xFF0A0B0E), CircleShape),
          contentAlignment = Alignment.Center
        ) {
          SongArtwork(
            song = song,
            modifier = Modifier
              .fillMaxSize()
              .padding(3.dp)
              .clip(CircleShape),
            cornerRadius = labelSize,
            iconSize = labelSize * 0.42f
          )

          // Vintage printed label inner ring
          Box(
            modifier = Modifier
              .fillMaxSize()
              .padding(5.dp)
              .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
          )

          // Center Brushed-Metal Spindle Assembly
          Box(
            modifier = Modifier
              .size((discSize * 0.095f).coerceIn(16.dp, 24.dp))
              .clip(CircleShape)
              .background(Color(0xFF1A1C22))
              .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape),
            contentAlignment = Alignment.Center
          ) {
            Box(
              modifier = Modifier
                .size((discSize * 0.042f).coerceIn(7.dp, 11.dp))
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(
                    listOf(Color(0xFFE5E8F0), Color(0xFF6B7280), Color(0xFF1F232A))
                  )
                )
            )
          }
        }
      }

      // 2) World-space FIXED studio specular reflection (does NOT rotate with disc!)
      Canvas(modifier = Modifier.fillMaxSize()) {
        val radius = size.minDimension * 0.5f
        val center = Offset(size.width * 0.5f, size.height * 0.5f)

        // Two diagonal studio light sheen wedges across the spinning grooves
        rotate(degrees = -34f, pivot = center) {
          drawCircle(
            brush = Brush.sweepGradient(
              0.00f to Color.Transparent,
              0.06f to Color.White.copy(alpha = 0.16f),
              0.12f to accentColor.copy(alpha = 0.09f),
              0.19f to Color.Transparent,
              0.50f to Color.Transparent,
              0.56f to Color.White.copy(alpha = 0.12f),
              0.62f to secondaryColor.copy(alpha = 0.07f),
              0.69f to Color.Transparent,
              1.00f to Color.Transparent,
              center = center
            ),
            radius = radius * 0.985f,
            center = center
          )
        }

        // Subtle rim bevel sheen from upper-left key light
        drawCircle(
          brush = Brush.linearGradient(
            colors = listOf(
              Color.White.copy(alpha = 0.24f),
              Color.Transparent,
              Color.Black.copy(alpha = 0.35f)
            ),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
          ),
          radius = radius - 0.8.dp.toPx(),
          center = center,
          style = Stroke(width = 1.6.dp.toPx())
        )
      }
    }
  }
}

/**
 * Precision spring-animated turntable tonearm that:
 * - Swings smoothly from its resting dock (-11 deg) onto the vinyl grooves when playing
 * - Subtly tracks inward (19 deg -> 32 deg) as playback [progress] advances 0f..1f
 * - Displays a softly glowing stylus LED tip when engaged on the record
 * - Supports tap-to-play/pause with tactile haptic feedback and >= 48dp target
 */
@Composable
fun AnimatedTurntableTonearm(
  isPlaying: Boolean,
  progress: Float,
  accentColor: Color,
  reducedMotion: Boolean,
  modifier: Modifier = Modifier,
  metallicTint: Color = Color(0xFFE6E9F0),
  onClick: (() -> Unit)? = null
) {
  val haptic = LocalHapticFeedback.current
  val tonearmCd = stringResource(
    id = if (isPlaying) R.string.np_tonearm_cd_engaged else R.string.np_tonearm_cd_parked
  )

  val targetAngle = if (isPlaying) {
    19f + progress.coerceIn(0f, 1f) * 13f
  } else {
    -11f
  }

  val animatedAngleState = animateFloatAsState(
    targetValue = targetAngle,
    animationSpec = if (reducedMotion) snap() else spring(
      stiffness = Spring.StiffnessLow,
      dampingRatio = 0.76f
    ),
    label = "turntable_tonearm_angle"
  )

  val clickMod = if (onClick != null) {
    Modifier
      .semantics { contentDescription = tonearmCd }
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        role = Role.Button
      ) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .size(width = 68.dp, height = 148.dp)
      .then(clickMod)
      .testTag("np_vinyl_tonearm")
      .graphicsLayer {
        transformOrigin = TransformOrigin(0.70f, 0.16f)
        rotationZ = animatedAngleState.value
      }
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val pivot = Offset(size.width * 0.70f, size.height * 0.16f)
      val counterweightTop = Offset(size.width * 0.74f, size.height * 0.04f)
      val elbow = Offset(size.width * 0.62f, size.height * 0.64f)
      val headshellStart = Offset(size.width * 0.36f, size.height * 0.83f)
      val stylusTip = Offset(size.width * 0.25f, size.height * 0.91f)

      val armPath = Path().apply {
        moveTo(pivot.x, pivot.y)
        cubicTo(
          pivot.x + 2.dp.toPx(), size.height * 0.42f,
          elbow.x + 6.dp.toPx(), elbow.y - 6.dp.toPx(),
          headshellStart.x, headshellStart.y
        )
      }

      // Soft cast shadow for floating 3D height
      val shadowPath = Path().apply {
        moveTo(pivot.x + 3.dp.toPx(), pivot.y + 4.dp.toPx())
        cubicTo(
          pivot.x + 5.dp.toPx(), size.height * 0.42f + 4.dp.toPx(),
          elbow.x + 9.dp.toPx(), elbow.y - 2.dp.toPx(),
          headshellStart.x + 3.dp.toPx(), headshellStart.y + 4.dp.toPx()
        )
      }
      drawPath(
        path = shadowPath,
        color = Color.Black.copy(alpha = 0.38f),
        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round)
      )

      // Rear counterweight shaft & knurled barrel
      drawLine(
        color = metallicTint.copy(alpha = 0.72f),
        start = pivot,
        end = counterweightTop,
        strokeWidth = 3.2.dp.toPx(),
        cap = StrokeCap.Round
      )
      drawLine(
        color = Color(0xFF2B2F3A),
        start = Offset(size.width * 0.715f, size.height * 0.10f),
        end = counterweightTop,
        strokeWidth = 9.dp.toPx(),
        cap = StrokeCap.Butt
      )

      // Main brushed-metal S-curved tonearm tube
      drawPath(
        path = armPath,
        brush = Brush.linearGradient(
          colors = listOf(metallicTint, Color(0xFF9EA6B8), metallicTint.copy(alpha = 0.92f)),
          start = pivot,
          end = headshellStart
        ),
        style = Stroke(width = 3.8.dp.toPx(), cap = StrokeCap.Round)
      )
      // Specular metallic highlight streak along tube
      drawPath(
        path = armPath,
        color = Color.White.copy(alpha = 0.45f),
        style = Stroke(width = 1.1.dp.toPx(), cap = StrokeCap.Round)
      )

      // Angled cartridge headshell + glowing stylus indicator
      drawLine(
        color = Color(0xFF1D2028),
        start = headshellStart,
        end = stylusTip,
        strokeWidth = 8.5.dp.toPx(),
        cap = StrokeCap.Round
      )
      drawLine(
        color = metallicTint.copy(alpha = 0.85f),
        start = headshellStart,
        end = stylusTip,
        strokeWidth = 2.dp.toPx(),
        cap = StrokeCap.Round
      )

      // Glowing stylus LED dot when engaged on grooves
      if (isPlaying) {
        drawCircle(
          color = accentColor.copy(alpha = 0.42f),
          radius = 6.5.dp.toPx(),
          center = stylusTip
        )
      }
      drawCircle(
        color = if (isPlaying) accentColor else Color.White.copy(alpha = 0.35f),
        radius = 2.6.dp.toPx(),
        center = stylusTip
      )

      // Weighted gimbal pivot base
      drawCircle(
        color = Color.Black.copy(alpha = 0.45f),
        radius = 13.5.dp.toPx(),
        center = Offset(pivot.x + 1.5.dp.toPx(), pivot.y + 2.dp.toPx())
      )
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(Color(0xFF3E4352), Color(0xFF181A20)),
          center = pivot,
          radius = 12.5.dp.toPx()
        ),
        radius = 12.5.dp.toPx(),
        center = pivot
      )
      drawCircle(
        color = metallicTint.copy(alpha = 0.65f),
        radius = 12.dp.toPx(),
        center = pivot,
        style = Stroke(width = 1.2.dp.toPx())
      )
      drawCircle(
        color = if (isPlaying) accentColor else metallicTint.copy(alpha = 0.85f),
        radius = 4.2.dp.toPx(),
        center = pivot
      )
    }
  }
}

/**
 * Main Classic Glass Now Playing Stage:
 * Showcases a full-size spinning vinyl turntable record with animated progress-tracking tonearm
 * and a sleek glass mode toggle (`Vinyl` | `Sleeve`) that lets users switch between:
 *  - Full Turntable Platter (default): Large spinning vinyl record + animated tonearm + reactive glow
 *  - Sleeve & Record: Album cover sleeve with the spinning vinyl record smoothly sliding out during playback
 */
@Composable
fun NowPlayingClassicVinylStage(
  song: Song,
  isPlaying: Boolean,
  progress: Float,
  playbackSpeed: Float,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  compactMode: Boolean,
  onPlayPause: () -> Unit,
  modifier: Modifier = Modifier
) {
  var showFullTurntable by rememberSaveable { mutableStateOf(true) }
  val spinAngleState = rememberVinylSpinAngle(
    isPlaying = isPlaying,
    playbackSpeed = playbackSpeed,
    reducedMotion = reducedMotion,
    baseDegPerSec = 66f
  )

  val discSize = if (compactMode) 232.dp else 258.dp
  val stageHeight = if (compactMode) 254.dp else 284.dp

  Column(
    modifier = modifier
      .fillMaxWidth()
      .testTag("np_vinyl_record_stage"),
    horizontalAlignment = Alignment.CenterHorizontally
  ) {
    AnimatedContent(
      targetState = showFullTurntable,
      transitionSpec = {
        if (reducedMotion) {
          fadeIn(snap()) togetherWith fadeOut(snap())
        } else {
          (fadeIn(tween(240)) + scaleIn(initialScale = 0.94f, animationSpec = tween(240))) togetherWith
            (fadeOut(tween(180)) + scaleOut(targetScale = 0.94f, animationSpec = tween(180)))
        }
      },
      label = "classic_vinyl_mode_switch"
    ) { isTurntable ->
      if (isTurntable) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(stageHeight),
          contentAlignment = Alignment.Center
        ) {
          SpinningVinylDisc(
            song = song,
            angleState = spinAngleState,
            discSize = discSize,
            accentColor = c1,
            secondaryColor = c2,
            isPlaying = isPlaying,
            reducedMotion = reducedMotion,
            showAmbientAura = true,
            onClick = onPlayPause
          )

          // Precision tonearm positioned at top-right of platter
          AnimatedTurntableTonearm(
            isPlaying = isPlaying,
            progress = progress,
            accentColor = c1,
            reducedMotion = reducedMotion,
            onClick = onPlayPause,
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(end = 6.dp, top = 4.dp)
          )
        }
      } else {
        NowPlayingSleeveWithVinylStage(
          song = song,
          angleState = spinAngleState,
          isPlaying = isPlaying,
          progress = progress,
          accentColor = c1,
          secondaryColor = c2,
          reducedMotion = reducedMotion,
          stageHeight = stageHeight,
          showTonearm = true,
          onPlayPause = onPlayPause
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Subtle frosted glass Vinyl / Sleeve pill switcher + live RPM/state dot
    Surface(
      shape = RoundedCornerShape(999.dp),
      color = Color.White.copy(alpha = 0.11f),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.18f))
    ) {
      Row(
        modifier = Modifier.padding(3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        val modes = listOf(
          Triple(true, Icons.Rounded.Album, stringResource(id = R.string.np_stage_mode_vinyl)),
          Triple(false, Icons.Rounded.PhotoLibrary, stringResource(id = R.string.np_stage_mode_sleeve))
        )
        modes.forEach { (turntableOption, icon, label) ->
          val selected = showFullTurntable == turntableOption
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(999.dp))
              .background(if (selected) Color.White.copy(alpha = 0.22f) else Color.Transparent)
              .clickable { showFullTurntable = turntableOption }
              .testTag(if (turntableOption) "np_stage_vinyl_btn" else "np_stage_sleeve_btn")
              .padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = if (selected) Color.White else Color.White.copy(alpha = 0.65f),
              modifier = Modifier.size(14.dp)
            )
            Text(
              text = label,
              color = if (selected) Color.White else Color.White.copy(alpha = 0.68f),
              style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                letterSpacing = 0.2.sp
              )
            )
          }
        }
      }
    }
  }
}

/**
 * Album Sleeve + Emerging Spinning Vinyl Record + Optional Tonearm stage.
 * Used by both `VinylTurntablePlayerStage` (Analog skin) and `NowPlayingClassicVinylStage` (Sleeve mode).
 */
@Composable
fun NowPlayingSleeveWithVinylStage(
  song: Song,
  angleState: State<Float>,
  isPlaying: Boolean,
  progress: Float,
  accentColor: Color,
  secondaryColor: Color,
  reducedMotion: Boolean,
  stageHeight: Dp = 276.dp,
  showTonearm: Boolean = true,
  metallicTint: Color = Color(0xFFE7D8BC),
  onPlayPause: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val discPeekFraction by animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.52f,
    animationSpec = if (reducedMotion) snap() else spring(
      stiffness = Spring.StiffnessMediumLow,
      dampingRatio = 0.78f
    ),
    label = "sleeve_vinyl_peek"
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(stageHeight),
    contentAlignment = Alignment.Center
  ) {
    val sleeveSize = min(maxWidth.value * 0.56f, (stageHeight.value * 0.76f)).dp
    val discSize = sleeveSize * 0.94f
    val peekOffset = (sleeveSize * 0.38f) * discPeekFraction

    // Emerging spinning vinyl record (behind sleeve, peeks smoothly to the right)
    SpinningVinylDisc(
      song = song,
      angleState = angleState,
      discSize = discSize,
      accentColor = accentColor,
      secondaryColor = secondaryColor,
      isPlaying = isPlaying,
      reducedMotion = reducedMotion,
      showAmbientAura = false,
      onClick = onPlayPause,
      modifier = Modifier.offset(x = peekOffset)
    )

    // Front-left tactile album sleeve
    Box(
      modifier = Modifier
        .offset(x = -sleeveSize * 0.21f)
        .size(sleeveSize)
        .shadow(22.dp, RoundedCornerShape(18.dp), ambientColor = Color.Black, spotColor = Color.Black)
        .clip(RoundedCornerShape(18.dp))
        .border(1.2.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(18.dp))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button
        ) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPlayPause()
        }
    ) {
      SongArtwork(
        song = song,
        modifier = Modifier.fillMaxSize(),
        cornerRadius = 18.dp,
        iconSize = 56.dp
      )
      // Subtle cardboard sleeve spine crease on left edge
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .fillMaxHeight()
          .width(9.dp)
          .background(
            Brush.horizontalGradient(
              listOf(Color.Black.copy(alpha = 0.36f), Color.Transparent)
            )
          )
      )
      // Subtle vinyl-pocket shadow on right opening edge
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .fillMaxHeight()
          .width(7.dp)
          .background(
            Brush.horizontalGradient(
              listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f))
            )
          )
      )
    }

    if (showTonearm) {
      AnimatedTurntableTonearm(
        isPlaying = isPlaying,
        progress = progress,
        accentColor = accentColor,
        reducedMotion = reducedMotion,
        metallicTint = metallicTint,
        onClick = onPlayPause,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(end = 2.dp, top = 4.dp)
      )
    }
  }
}

/**
 * Neo-Brutalist Pop skin artwork stage with a responsive emerging spinning vinyl record.
 * Matches the Pop skin's bold ink outline & hard offset shadow while sliding the spinning
 * grooved LP record smoothly out when playing and tucking it gracefully back when paused.
 */
@Composable
fun NowPlayingPopPeekingVinylSleeve(
  song: Song,
  isPlaying: Boolean,
  playbackSpeed: Float,
  reducedMotion: Boolean,
  inkColor: Color,
  cardColor: Color,
  accentColor: Color,
  onPlayPause: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptic = LocalHapticFeedback.current
  val spinAngleState = rememberVinylSpinAngle(
    isPlaying = isPlaying,
    playbackSpeed = playbackSpeed,
    reducedMotion = reducedMotion,
    baseDegPerSec = 68f
  )
  val peekFraction by animateFloatAsState(
    targetValue = if (isPlaying) 1.0f else 0.36f,
    animationSpec = if (reducedMotion) snap() else spring(
      dampingRatio = 0.74f,
      stiffness = Spring.StiffnessMediumLow
    ),
    label = "pop_vinyl_peek"
  )

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .testTag("np_pop_vinyl_stage"),
    contentAlignment = Alignment.Center
  ) {
    val sleeveSize = min(maxWidth.value * 0.60f, 218f).dp
    val discSize = sleeveSize * 0.92f
    val discOffsetX = (sleeveSize * 0.42f) * peekFraction
    val sleeveOffsetX = -(sleeveSize * 0.18f) * peekFraction

    // Emerging spinning vinyl record with bold neo-brutalist outline
    SpinningVinylDisc(
      song = song,
      angleState = spinAngleState,
      discSize = discSize,
      accentColor = accentColor,
      secondaryColor = Color(0xFFFF6B9D),
      isPlaying = isPlaying,
      reducedMotion = reducedMotion,
      showAmbientAura = false,
      outlineBorderColor = inkColor,
      outlineBorderWidth = 2.5.dp,
      onClick = onPlayPause,
      modifier = Modifier.offset(x = discOffsetX)
    )

    // Framed Pop Album Cover Sleeve with hard offset ink shadow
    Box(
      modifier = Modifier
        .offset(x = sleeveOffsetX)
        .size(sleeveSize)
        .padding(end = 4.dp, bottom = 4.dp)
        .drawBehind {
          drawRoundRect(
            color = inkColor,
            topLeft = Offset(6.dp.toPx(), 6.dp.toPx()),
            size = Size(size.width, size.height),
            cornerRadius = CornerRadius(24.dp.toPx(), 24.dp.toPx())
          )
        }
        .clip(RoundedCornerShape(24.dp))
        .background(cardColor)
        .border(2.5.dp, inkColor, RoundedCornerShape(24.dp))
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          role = Role.Button
        ) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onPlayPause()
        }
    ) {
      AsyncImage(
        model = song.artworkUrl,
        contentDescription = song.title,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    }
  }
}
