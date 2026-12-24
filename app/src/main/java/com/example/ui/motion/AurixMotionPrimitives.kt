package com.example.ui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.launch

@Stable
class AurixElasticPullState(
  val nestedScrollConnection: NestedScrollConnection,
  val pullFractionProvider: () -> Float
)

/**
 * Reusable Telegram-style damped spring elastic pull-down overscroll controller.
 * Reads occur exclusively inside `graphicsLayer` lambdas so 120Hz scrolling triggers
 * zero per-frame Compose recompositions.
 */
@Composable
fun rememberAurixElasticPullState(
  maxPullDp: Dp = 92.dp,
  reducedMotion: Boolean = false
): AurixElasticPullState {
  val density = LocalDensity.current
  val coroutineScope = rememberCoroutineScope()
  val maxPullPx = with(density) { maxPullDp.toPx() }
  val pullPx = remember { Animatable(0f) }

  val pullFractionProvider = remember(maxPullPx, reducedMotion) {
    {
      if (reducedMotion || maxPullPx <= 0f) 0f
      else (pullPx.value / maxPullPx).coerceIn(0f, 1f)
    }
  }

  val nestedScrollConnection = remember(maxPullPx, reducedMotion) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (reducedMotion) return Offset.Zero
        val current = pullPx.value
        if (current > 0f && available.y < 0f) {
          val consumedY = available.y.coerceAtLeast(-current)
          coroutineScope.launch {
            pullPx.snapTo((current + consumedY).coerceAtLeast(0f))
          }
          return Offset(0f, consumedY)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
      ): Offset {
        if (reducedMotion) return Offset.Zero
        if (source == NestedScrollSource.UserInput && available.y > 0f) {
          val current = pullPx.value
          val resistance = (1f - (current / maxPullPx).coerceIn(0f, 0.92f)) * 0.50f
          val next = (current + available.y * resistance).coerceIn(0f, maxPullPx)
          coroutineScope.launch { pullPx.snapTo(next) }
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (pullPx.value > 0.5f) {
          coroutineScope.launch {
            pullPx.animateTo(
              targetValue = 0f,
              animationSpec = spring(dampingRatio = 0.56f, stiffness = 310f)
            )
          }
        }
        return Velocity.Zero
      }

      override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (pullPx.value > 0.5f) {
          coroutineScope.launch {
            pullPx.animateTo(
              targetValue = 0f,
              animationSpec = spring(dampingRatio = 0.56f, stiffness = 310f)
            )
          }
        }
        return Velocity.Zero
      }
    }
  }

  return remember(nestedScrollConnection, pullFractionProvider) {
    AurixElasticPullState(
      nestedScrollConnection = nestedScrollConnection,
      pullFractionProvider = pullFractionProvider
    )
  }
}

/**
 * Telegram-inspired spring entry motion for bottom sheet containers.
 * Runs exclusively on the GPU `graphicsLayer` with zero layout re-measure.
 */
fun Modifier.aurixSpringSheetEntrance(
  reducedMotion: Boolean? = null
): Modifier = composed {
  val isReduced = reducedMotion ?: com.example.ui.glass.LocalAurixReducedMotion.current
  val progress = remember { Animatable(if (isReduced) 1f else 0f) }
  LaunchedEffect(isReduced) {
    if (isReduced) {
      progress.snapTo(1f)
    } else {
      progress.snapTo(0f)
      progress.animateTo(
        targetValue = 1f,
        animationSpec = spring(
          dampingRatio = 0.84f,
          stiffness = Spring.StiffnessMedium
        )
      )
    }
  }
  this.graphicsLayer {
    val p = progress.value.coerceIn(0f, 1.05f)
    val clampedAlpha = progress.value.coerceIn(0f, 1f)
    alpha = clampedAlpha
    translationY = (1f - p) * 26.dp.toPx()
    val scale = 0.968f + 0.032f * p
    scaleX = scale
    scaleY = scale
    transformOrigin = TransformOrigin(0.5f, 1f)
  }
}

/**
 * Drop-in Dialog wrapper applying smooth Telegram-inspired GPU spring pop-in
 * physics while honoring reduced motion preferences.
 */
@Composable
fun AurixSpringDialog(
  onDismissRequest: () -> Unit,
  reducedMotion: Boolean? = null,
  properties: DialogProperties = DialogProperties(),
  content: @Composable () -> Unit
) {
  val isReduced = reducedMotion ?: com.example.ui.glass.LocalAurixReducedMotion.current
  Dialog(
    onDismissRequest = onDismissRequest,
    properties = properties
  ) {
    val progress = remember { Animatable(if (isReduced) 1f else 0f) }
    LaunchedEffect(isReduced) {
      if (isReduced) {
        progress.snapTo(1f)
      } else {
        progress.snapTo(0f)
        progress.animateTo(
          targetValue = 1f,
          animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = 460f
          )
        )
      }
    }
    androidx.compose.foundation.layout.Box(
      modifier = Modifier.graphicsLayer {
        val p = progress.value
        val s = 0.89f + 0.11f * p
        scaleX = s
        scaleY = s
        alpha = p.coerceIn(0f, 1f)
        translationY = (1f - p) * 14.dp.toPx()
      }
    ) {
      content()
    }
  }
}
