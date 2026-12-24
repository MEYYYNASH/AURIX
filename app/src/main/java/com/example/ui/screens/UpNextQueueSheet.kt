package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.R
import com.example.model.Song
import com.example.recommendation.SmartPlaylistEngine
import com.example.recommendation.TrackMetadataClassifier
import com.example.ui.glass.LocalAurixLiquidGlass
import com.example.ui.glass.aurixLiquidTouch

private data class QueuedTrackEntry(
  val queueIndex: Int,
  val song: Song,
  val stableKey: String
)

@Composable
fun UpNextQueueContent(
  currentSong: Song?,
  queue: List<Song>,
  isPlaying: Boolean,
  reducedMotion: Boolean = false,
  djAutoMixEnabled: Boolean = false,
  beatfadeSeconds: Int = 4,
  bpmMatchPercent: Int = 92,
  listMaxHeight: androidx.compose.ui.unit.Dp? = 360.dp,
  isDarkOverride: Boolean? = null,
  onToggleDjAutoMix: (Boolean) -> Unit = {},
  onOptimizeQueueForDj: () -> Unit = {},
  onJumpToIndex: (Int) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (Int) -> Unit,
  modifier: Modifier = Modifier
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val isDark = isDarkOverride ?: (surfaceColor.luminance() < 0.5f)
  val accent = MaterialTheme.colorScheme.primary
  val djCyan = Color(0xFF43C7F4)
  val haptics = LocalHapticFeedback.current
  val liquidGlass = LocalAurixLiquidGlass.current
  val clampedOpacity = liquidGlass.surfaceOpacity.coerceIn(0.05f, 0.80f)
  val opacityScale = (clampedOpacity / 0.30f).coerceIn(0.35f, 2.0f)

  val activeIndex = remember(queue, currentSong?.id) {
    if (currentSong == null) -1 else queue.indexOfFirst { it.id == currentSong.id }
  }
  val upcomingEntries = remember(queue, activeIndex) {
    val startIdx = if (activeIndex >= 0) activeIndex + 1 else 0
    if (startIdx >= queue.size) emptyList()
    else {
      val counts = HashMap<String, Int>()
      (startIdx until queue.size).map { idx ->
        val track = queue[idx]
        val occ = counts[track.id] ?: 0
        counts[track.id] = occ + 1
        QueuedTrackEntry(
          queueIndex = idx,
          song = track,
          stableKey = "${track.id}#$occ"
        )
      }
    }
  }

  val listState = rememberLazyListState()
  var draggedItemKey by remember { mutableStateOf<String?>(null) }
  var dragOffsetY by remember { mutableFloatStateOf(0f) }
  var lastSwapLayoutInfo by remember { mutableStateOf<Any?>(null) }
  val latestUpcoming by rememberUpdatedState(upcomingEntries)
  val latestOnMove by rememberUpdatedState(onMoveItem)

  Column(modifier = modifier.fillMaxWidth()) {
    val topSpecHighlight = if (isDark) Color.White.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.96f)
    val bottomSpecEdge = if (isDark) Color.White.copy(alpha = 0.10f) else accent.copy(alpha = 0.16f)

    // DJ Auto-Mix Crystal Glass Strip
    val djStripFill = if (djAutoMixEnabled) {
      lerp(if (isDark) Color(0xFF142136) else Color(0xFFF4FBFF), djCyan, if (isDark) 0.22f else 0.16f)
        .copy(alpha = (0.64f * opacityScale).coerceIn(0.42f, 0.86f))
    } else {
      if (isDark) Color(0xFF161F33).copy(alpha = (0.56f * opacityScale).coerceIn(0.36f, 0.82f))
      else Color.White.copy(alpha = (0.72f * opacityScale).coerceIn(0.52f, 0.92f))
    }
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = djStripFill,
      border = BorderStroke(
        1.dp,
        Brush.verticalGradient(
          colors = if (djAutoMixEnabled) {
            listOf(lerp(djCyan, Color.White, 0.45f).copy(alpha = 0.80f), djCyan.copy(alpha = 0.28f))
          } else {
            listOf(topSpecHighlight, bottomSpecEdge)
          }
        )
      ),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("queue_dj_automix_card")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.GraphicEq,
          contentDescription = null,
          tint = if (djAutoMixEnabled) djCyan else if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(id = R.string.dj_mode_title),
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
            color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
          )
          Text(
            text = if (djAutoMixEnabled) {
              stringResource(id = R.string.dj_mode_beatfade_badge, beatfadeSeconds.coerceIn(2, 6), bpmMatchPercent)
            } else {
              stringResource(id = R.string.dj_mode_subtitle)
            },
            style = MaterialTheme.typography.labelSmall,
            color = if (djAutoMixEnabled) djCyan else if (isDark) Color.White.copy(alpha = 0.68f) else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        if (upcomingEntries.size >= 2) {
          val bpmSortInteraction = remember { MutableInteractionSource() }
          OutlinedButton(
            onClick = {
              haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onOptimizeQueueForDj()
            },
            interactionSource = bpmSortInteraction,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
            border = BorderStroke(
              1.dp,
              if (isDark) Color.White.copy(alpha = 0.24f) else accent.copy(alpha = 0.35f)
            ),
            colors = ButtonDefaults.outlinedButtonColors(
              containerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.80f),
              contentColor = if (isDark) Color.White else accent
            ),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixLiquidTouch(
                interactionSource = bpmSortInteraction,
                pressedScale = 0.92f,
                glowShape = CircleShape
              )
              .testTag("queue_dj_bpm_sort_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = stringResource(id = R.string.dj_mode_optimize_queue_cd),
              modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text = stringResource(id = R.string.dj_mode_optimize_queue),
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
            )
          }
        }
        Switch(
          checked = djAutoMixEnabled,
          onCheckedChange = { enabled ->
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleDjAutoMix(enabled)
          },
          modifier = Modifier.testTag("queue_dj_automix_switch")
        )
      }
    }

    if (currentSong != null) {
      val curBpm = remember(currentSong.id, currentSong.bpm) {
        if (currentSong.bpm > 0) currentSong.bpm else TrackMetadataClassifier.enrich(currentSong).bpm
      }
      Spacer(modifier = Modifier.height(12.dp))
      Text(
        text = stringResource(id = R.string.queue_now_playing),
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.4.sp
        ),
        color = accent
      )
      Spacer(modifier = Modifier.height(6.dp))
      Surface(
        shape = RoundedCornerShape(18.dp),
        color = lerp(if (isDark) Color(0xFF141D32) else Color.White, accent, if (isDark) 0.24f else 0.12f)
          .copy(alpha = (0.68f * opacityScale).coerceIn(0.46f, 0.88f)),
        border = BorderStroke(
          1.dp,
          Brush.verticalGradient(
            listOf(
              lerp(accent, Color.White, 0.45f).copy(alpha = 0.78f),
              accent.copy(alpha = 0.26f)
            )
          )
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("queue_now_playing_card")
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          SongArtwork(
            song = currentSong,
            modifier = Modifier.size(46.dp),
            cornerRadius = 12.dp,
            iconSize = 20.dp
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = currentSong.title,
              style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
              color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
            Text(
              text = if (djAutoMixEnabled) "${currentSong.artist} · $curBpm BPM" else currentSong.artist,
              style = MaterialTheme.typography.bodySmall,
              color = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
          EqualizerBars(
            isPlaying = isPlaying,
            color = accent,
            reducedMotion = reducedMotion,
            barWidth = 3.dp,
            maxHeight = 14.dp
          )
        }
      }
    }

    Spacer(modifier = Modifier.height(14.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically
    ) {
      Text(
        text = stringResource(id = R.string.queue_up_next),
        style = MaterialTheme.typography.labelMedium.copy(
          fontWeight = FontWeight.Bold,
          letterSpacing = 0.4.sp
        ),
        color = if (isDark) Color.White.copy(alpha = 0.76f) else MaterialTheme.colorScheme.onSurfaceVariant
      )
      if (upcomingEntries.isNotEmpty()) {
        Text(
          text = stringResource(id = R.string.queue_gesture_hint),
          style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
          color = (if (isDark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.72f),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
    Spacer(modifier = Modifier.height(8.dp))

    if (upcomingEntries.isEmpty()) {
      Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (isDark) {
          Color(0xFF161E31).copy(alpha = (0.48f * opacityScale).coerceIn(0.30f, 0.76f))
        } else {
          Color.White.copy(alpha = (0.66f * opacityScale).coerceIn(0.46f, 0.88f))
        },
        border = BorderStroke(
          1.dp,
          Brush.verticalGradient(listOf(topSpecHighlight, bottomSpecEdge))
        ),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("queue_empty_state")
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = (if (isDark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.7f),
            modifier = Modifier.size(28.dp)
          )
          Text(
            text = stringResource(id = R.string.queue_empty_title),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
          )
          Text(
            text = stringResource(id = R.string.queue_empty_sub),
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
            color = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
          )
        }
      }
    } else {
      val cardFill = if (isDark) {
        Color(0xFF161F34).copy(alpha = (0.66f * opacityScale).coerceIn(0.46f, 0.88f))
      } else {
        Color.White.copy(alpha = (0.78f * opacityScale).coerceIn(0.58f, 0.94f))
      }
      val draggedCardFill = lerp(
        if (isDark) Color(0xFF1D273D) else Color.White,
        accent,
        if (isDark) 0.30f else 0.16f
      ).copy(alpha = 0.92f)
      val cardBorderBrush = Brush.verticalGradient(
        listOf(
          if (isDark) Color.White.copy(alpha = (0.38f * opacityScale).coerceIn(0.20f, 0.56f)) else Color.White,
          if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFCBD5E1).copy(alpha = 0.45f)
        )
      )

      val listModifier = if (listMaxHeight != null) {
        Modifier
          .fillMaxWidth()
          .heightIn(max = listMaxHeight)
      } else {
        Modifier
          .fillMaxWidth()
          .weight(1f, fill = false)
      }

      LazyColumn(
        state = listState,
        userScrollEnabled = draggedItemKey == null,
        modifier = listModifier.testTag("queue_upcoming_list"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        itemsIndexed(
          items = upcomingEntries,
          key = { _, item -> item.stableKey }
        ) { listIdx, entry ->
          val qIdx = entry.queueIndex
          val itemKey = entry.stableKey
          val track = entry.song
          val isBeingDragged = draggedItemKey == itemKey
          val latestQIdx by rememberUpdatedState(qIdx)
          val prevSong = if (listIdx == 0) currentSong else upcomingEntries.getOrNull(listIdx - 1)?.song
          val transition = remember(djAutoMixEnabled, prevSong?.id, track.id) {
            if (djAutoMixEnabled && prevSong != null) {
              SmartPlaylistEngine.describeTransition(prevSong, track)
            } else null
          }

          val dismissState = rememberSwipeToDismissBoxState(
            confirmValueChange = { value ->
              if (value == SwipeToDismissBoxValue.EndToStart) {
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                onRemoveItem(latestQIdx)
                true
              } else {
                false
              }
            }
          )

          Column(
            modifier = Modifier
              .fillMaxWidth()
              .zIndex(if (isBeingDragged) 10f else 0f)
              .graphicsLayer {
                translationY = if (isBeingDragged) dragOffsetY else 0f
                scaleX = if (isBeingDragged) 1.02f else 1f
                scaleY = if (isBeingDragged) 1.02f else 1f
              }
              .animateItem(
                fadeInSpec = null,
                fadeOutSpec = null,
                placementSpec = if (isBeingDragged || reducedMotion) null else spring(
                  dampingRatio = Spring.DampingRatioNoBouncy,
                  stiffness = Spring.StiffnessMediumLow
                )
              ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            if (transition != null) {
              Row(
                modifier = Modifier.padding(start = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.GraphicEq,
                  contentDescription = null,
                  tint = djCyan.copy(alpha = 0.85f),
                  modifier = Modifier.size(12.dp)
                )
                Text(
                  text = stringResource(
                    id = R.string.dj_mode_beatfade_badge,
                    transition.beatfadeSeconds,
                    transition.bpmMatchPercent
                  ),
                  style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold
                  ),
                  color = djCyan.copy(alpha = 0.90f)
                )
              }
            }

            SwipeToDismissBox(
              state = dismissState,
              enableDismissFromStartToEnd = false,
              enableDismissFromEndToStart = draggedItemKey == null,
              backgroundContent = {
                val isSwipingToRemove = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart ||
                  dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
                if (isSwipingToRemove) {
                  val bgColorAnim by animateColorAsState(
                    targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) {
                      MaterialTheme.colorScheme.error.copy(alpha = 0.92f)
                    } else {
                      MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                    },
                    label = "queue_swipe_bg"
                  )
                  Box(
                    modifier = Modifier
                      .fillMaxSize()
                      .clip(RoundedCornerShape(16.dp))
                      .background(bgColorAnim)
                      .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterEnd
                  ) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Text(
                        text = stringResource(id = R.string.queue_swipe_remove_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                      )
                      Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = stringResource(id = R.string.queue_remove_cd),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                      )
                    }
                  }
                } else {
                  Box(modifier = Modifier.fillMaxSize())
                }
              }
            ) {
              val queueRowInteraction = remember(itemKey) { MutableInteractionSource() }
              Surface(
                onClick = {
                  if (draggedItemKey == null) {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onJumpToIndex(latestQIdx)
                  }
                },
                interactionSource = queueRowInteraction,
                shape = RoundedCornerShape(16.dp),
                color = if (isBeingDragged) draggedCardFill else cardFill,
                shadowElevation = if (isBeingDragged) 10.dp else 0.dp,
                border = BorderStroke(
                  width = if (isBeingDragged) 1.5.dp else 1.dp,
                  brush = if (isBeingDragged) {
                    Brush.verticalGradient(listOf(accent.copy(alpha = 0.92f), accent.copy(alpha = 0.42f)))
                  } else {
                    cardBorderBrush
                  }
                ),
                modifier = Modifier
                  .fillMaxWidth()
                  .aurixLiquidTouch(
                    interactionSource = queueRowInteraction,
                    pressedScale = 0.972f,
                    hoveredScale = 1.012f,
                    glowShape = RoundedCornerShape(16.dp),
                    touchGlowAlpha = 0.12f
                  )
                  .testTag("queue_item_$qIdx")
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .size(44.dp)
                      .pointerInput(itemKey) {
                        detectDragGestures(
                          onDragStart = {
                            draggedItemKey = itemKey
                            dragOffsetY = 0f
                            lastSwapLayoutInfo = null
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                          },
                          onDragEnd = {
                            draggedItemKey = null
                            dragOffsetY = 0f
                            lastSwapLayoutInfo = null
                          },
                          onDragCancel = {
                            draggedItemKey = null
                            dragOffsetY = 0f
                            lastSwapLayoutInfo = null
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            val activeKey = draggedItemKey ?: return@detectDragGestures
                            val entries = latestUpcoming
                            if (entries.size <= 1) return@detectDragGestures

                            dragOffsetY += dragAmount.y

                            val layoutInfo = listState.layoutInfo
                            if (layoutInfo === lastSwapLayoutInfo) return@detectDragGestures
                            val visibleItems = layoutInfo.visibleItemsInfo
                            val vIdx = visibleItems.indexOfFirst { it.key == activeKey }
                            if (vIdx < 0) return@detectDragGestures
                            val currentItemInfo = visibleItems[vIdx]
                            val currentEntry = entries.firstOrNull { it.stableKey == activeKey }
                              ?: return@detectDragGestures
                            val draggedCenterY = currentItemInfo.offset + dragOffsetY + currentItemInfo.size * 0.5f

                            if (dragOffsetY > 0f && vIdx < visibleItems.lastIndex) {
                              val nextInfo = visibleItems[vIdx + 1]
                              val nextEntry = entries.firstOrNull { it.stableKey == nextInfo.key }
                              if (nextEntry != null &&
                                nextEntry.queueIndex > currentEntry.queueIndex &&
                                draggedCenterY > nextInfo.offset + nextInfo.size * 0.5f
                              ) {
                                lastSwapLayoutInfo = layoutInfo
                                val delta = (nextInfo.offset - currentItemInfo.offset).toFloat()
                                latestOnMove(currentEntry.queueIndex, nextEntry.queueIndex)
                                dragOffsetY -= delta
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              }
                            } else if (dragOffsetY < 0f && vIdx > 0) {
                              val prevInfo = visibleItems[vIdx - 1]
                              val prevEntry = entries.firstOrNull { it.stableKey == prevInfo.key }
                              if (prevEntry != null &&
                                prevEntry.queueIndex < currentEntry.queueIndex &&
                                draggedCenterY < prevInfo.offset + prevInfo.size * 0.5f
                              ) {
                                lastSwapLayoutInfo = layoutInfo
                                val delta = (currentItemInfo.offset - prevInfo.offset).toFloat()
                                latestOnMove(currentEntry.queueIndex, prevEntry.queueIndex)
                                dragOffsetY += delta
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                              }
                            }
                          }
                        )
                      }
                      .testTag("queue_drag_handle_$qIdx"),
                    contentAlignment = Alignment.Center
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.DragHandle,
                      contentDescription = stringResource(id = R.string.queue_drag_handle_cd),
                      tint = if (isBeingDragged) accent else (if (isDark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.7f),
                      modifier = Modifier.size(20.dp)
                    )
                  }

                  SongArtwork(
                    song = track,
                    modifier = Modifier.size(42.dp),
                    cornerRadius = 11.dp,
                    iconSize = 18.dp
                  )
                  Spacer(modifier = Modifier.width(10.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = track.title,
                      style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                    val trackBpm = remember(track.id, track.bpm) {
                      if (track.bpm > 0) track.bpm else TrackMetadataClassifier.enrich(track).bpm
                    }
                    Text(
                      text = if (djAutoMixEnabled) "${track.artist} · $trackBpm BPM" else track.artist,
                      style = MaterialTheme.typography.bodySmall,
                      color = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                  IconButton(
                    onClick = { onRemoveItem(latestQIdx) },
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .testTag("queue_remove_$qIdx")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Close,
                      contentDescription = stringResource(id = R.string.queue_remove_cd),
                      tint = (if (isDark) Color.White else MaterialTheme.colorScheme.onSurfaceVariant).copy(alpha = 0.78f),
                      modifier = Modifier.size(18.dp)
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpNextQueueSheet(
  currentSong: Song?,
  queue: List<Song>,
  isPlaying: Boolean,
  reducedMotion: Boolean = false,
  djAutoMixEnabled: Boolean = false,
  beatfadeSeconds: Int = 4,
  bpmMatchPercent: Int = 92,
  onToggleDjAutoMix: (Boolean) -> Unit = {},
  onOptimizeQueueForDj: () -> Unit = {},
  onJumpToIndex: (Int) -> Unit,
  onMoveItem: (Int, Int) -> Unit,
  onRemoveItem: (Int) -> Unit,
  onClearUpcoming: () -> Unit,
  onDismiss: () -> Unit
) {
  val surfaceColor = MaterialTheme.colorScheme.surface
  val bgColor = MaterialTheme.colorScheme.background
  val isDark = surfaceColor.luminance() < 0.5f
  val isAmoled = isDark && bgColor == Color.Black
  val accent = MaterialTheme.colorScheme.primary
  val djCyan = Color(0xFF43C7F4)
  val liquidGlass = LocalAurixLiquidGlass.current
  val clampedOpacity = liquidGlass.surfaceOpacity.coerceIn(0.05f, 0.80f)
  val opacityScale = (clampedOpacity / 0.30f).coerceIn(0.35f, 2.0f)

  val sheetBaseColor = when {
    isAmoled -> Color(0xFF0A0D16)
    isDark -> lerp(Color(0xFF101624), surfaceColor, 0.45f)
    else -> lerp(Color(0xFFF6F9FF), surfaceColor, 0.45f)
  }
  val sheetAlpha = if (isDark) {
    (0.93f + clampedOpacity * 0.08f).coerceIn(0.92f, 0.99f)
  } else {
    (0.95f + clampedOpacity * 0.06f).coerceIn(0.94f, 0.99f)
  }
  val sheetBrush = Brush.verticalGradient(
    colors = listOf(
      lerp(sheetBaseColor, Color.White, if (isDark) 0.06f else 0.35f).copy(alpha = sheetAlpha),
      sheetBaseColor.copy(alpha = (sheetAlpha + 0.02f).coerceAtMost(0.99f))
    )
  )
  val topBorderBrush = Brush.verticalGradient(
    colors = if (isDark) {
      listOf(Color.White.copy(alpha = (0.30f * opacityScale.coerceIn(0.6f, 1.3f)).coerceIn(0.16f, 0.48f)), Color.White.copy(alpha = 0.06f))
    } else {
      listOf(Color.White.copy(alpha = 0.98f), Color(0xFF94A3B8).copy(alpha = 0.18f))
    }
  )
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  val activeIndex = remember(queue, currentSong?.id) {
    if (currentSong == null) -1 else queue.indexOfFirst { it.id == currentSong.id }
  }
  val hasUpcoming = remember(queue, activeIndex) {
    val startIdx = if (activeIndex >= 0) activeIndex + 1 else 0
    startIdx < queue.size
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = MaterialTheme.colorScheme.onSurface,
    scrimColor = Color.Black.copy(alpha = 0.62f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(max = 680.dp)
        .aurixSpringSheetEntrance()
        .clip(sheetShape)
        .background(sheetBrush)
        .background(
          Brush.radialGradient(
            colors = listOf(
              (if (djAutoMixEnabled) djCyan else accent).copy(alpha = if (isDark) 0.16f else 0.08f),
              Color.Transparent
            ),
            center = Offset(260f, 90f),
            radius = 700f
          )
        )
        .border(1.dp, topBorderBrush, sheetShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 10.dp, bottom = 18.dp)
      ) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .padding(bottom = 14.dp)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.weight(1f)
          ) {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = accent.copy(alpha = 0.16f),
              border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
              modifier = Modifier.size(44.dp)
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                  contentDescription = null,
                  tint = accent,
                  modifier = Modifier.size(22.dp)
                )
              }
            }
            Column {
              Text(
                text = stringResource(id = R.string.queue_title),
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = 18.sp,
                  fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
              )
              Text(
                text = stringResource(id = R.string.queue_subtitle, queue.size),
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            if (hasUpcoming) {
              TextButton(
                onClick = onClearUpcoming,
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .testTag("queue_clear_button")
              ) {
                Text(
                  text = stringResource(id = R.string.queue_clear_upcoming),
                  style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                  color = accent
                )
              }
            }
            IconButton(
              onClick = onDismiss,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("queue_close_button")
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(id = R.string.cd_close_sheet),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        UpNextQueueContent(
          currentSong = currentSong,
          queue = queue,
          isPlaying = isPlaying,
          reducedMotion = reducedMotion,
          djAutoMixEnabled = djAutoMixEnabled,
          beatfadeSeconds = beatfadeSeconds,
          bpmMatchPercent = bpmMatchPercent,
          listMaxHeight = 360.dp,
          onToggleDjAutoMix = onToggleDjAutoMix,
          onOptimizeQueueForDj = onOptimizeQueueForDj,
          onJumpToIndex = onJumpToIndex,
          onMoveItem = onMoveItem,
          onRemoveItem = onRemoveItem
        )
      }
    }
  }
}
