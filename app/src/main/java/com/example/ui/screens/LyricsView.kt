package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.*
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.lyrics.LyricsAnimationStyle
import com.example.lyrics.SyncedLyricsView
import com.example.model.LyricsResult
import com.example.ui.glass.aurixLiquidTouch
import java.util.Locale

@Composable
fun LyricsView(
  lyricsResult: LyricsResult?,
  currentPositionMs: Long,
  positionProvider: () -> Long = { currentPositionMs },
  lyricOffsetMs: Long = 0L,
  isPreviewClip: Boolean = false,
  isPlaying: Boolean = true,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerLyricsFont: com.example.ui.theme.KhmerLyricsFont = com.example.ui.theme.KhmerLyricsFont.KANTUMRUY_PRO,
  accentColor: Color = Color.White,
  reducedMotion: Boolean = false,
  onLineClick: (Long) -> Unit,
  onAlignLine: (Long) -> Unit = {},
  onAdjustOffset: (Long) -> Unit = {},
  onResetOffset: () -> Unit = {},
  onRetryLyrics: () -> Unit = {},
  onShareLyrics: (() -> Unit)? = null,
  developerModeEnabled: Boolean = false,
  onOpenLyricsEditor: (() -> Unit)? = null,
  widgetCustomizerConfig: com.example.widget.WidgetCustomizerConfig = com.example.widget.WidgetCustomizerConfig.DEFAULT,
  songArtworkUrl: String? = null,
  khmerTranslationEnabled: Boolean = false,
  khmerTranslationLoading: Boolean = false,
  khmerTranslations: Map<Int, String> = emptyMap(),
  showKhmerFirebaseNotice: Boolean = false,
  allLinesAlreadyKhmer: Boolean = false,
  khmerTranslationFailed: Boolean = false,
  onToggleKhmerTranslation: (() -> Unit)? = null,
  onRetryKhmerTranslation: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val noLyricsLocalized = stringResource(id = R.string.no_lyrics_found)
  if (lyricsResult == null) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = 20.dp),
      contentAlignment = Alignment.Center
    ) {
      StatusRow(
        text = stringResource(id = R.string.finding_lyrics),
        runner = OrbiRunner.Music,
        outcome = OrbiStatusOutcome.Loading,
        reducedMotion = reducedMotion
      )
    }
    return
  }

  val synced = lyricsResult.synced
  val plainText = lyricsResult.plain?.takeIf { it.isNotBlank() }
  val isMissing = synced.isNullOrEmpty() && (
    plainText == null ||
      plainText.startsWith("No lyrics found", ignoreCase = true) ||
      plainText == noLyricsLocalized
    )

  if (isMissing) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .padding(24.dp),
      contentAlignment = Alignment.Center
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(26.dp))
          .background(
            Brush.linearGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.14f),
                Color.White.copy(alpha = 0.07f),
                accentColor.copy(alpha = 0.10f)
              )
            )
          )
          .border(
            1.dp,
            Brush.verticalGradient(
              colors = listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.12f)
              )
            ),
            RoundedCornerShape(26.dp)
          )
          .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Lyrics,
          contentDescription = null,
          tint = Color.White.copy(alpha = 0.78f),
          modifier = Modifier.size(34.dp)
        )
        Text(
          text = noLyricsLocalized,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          color = Color.White,
          textAlign = TextAlign.Center
        )
        Text(
          text = "Tap retry to search again or enjoy the visualizer.",
          style = MaterialTheme.typography.bodySmall,
          color = Color.White.copy(alpha = 0.68f),
          textAlign = TextAlign.Center
        )
        Row(
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          OutlinedButton(
            onClick = onRetryLyrics,
            shape = CircleShape,
            border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("lyrics_retry_button")
          ) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(id = R.string.lyrics_retry_search))
          }
          if (onShareLyrics != null) {
            OutlinedButton(
              onClick = onShareLyrics,
              shape = CircleShape,
              border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("lyrics_empty_share_button")
            ) {
              Icon(Icons.Rounded.Share, contentDescription = "Share lyrics", modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text("Share card")
            }
          }
        }
        if (onOpenLyricsEditor != null) {
          Button(
            onClick = onOpenLyricsEditor,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
              containerColor = Color(0xFF43C7F4),
              contentColor = Color(0xFF080C14)
            ),
            modifier = Modifier
              .padding(top = 4.dp)
              .minimumInteractiveComponentSize()
              .testTag("lyrics_add_custom_button")
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = stringResource(id = R.string.lyrics_add_button),
              style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            )
          }
        }
      }
    }
    return
  }

  val rawLyricsText = lyricsResult.rawLrc?.takeIf { it.isNotBlank() } ?: plainText

  val latestPositionProvider by rememberUpdatedState(positionProvider)
  val latestOnLineClick by rememberUpdatedState(onLineClick)
  val latestOnAlignLine by rememberUpdatedState(onAlignLine)
  val latestOffsetMs by rememberUpdatedState(lyricOffsetMs)
  val latestIsPreview by rememberUpdatedState(isPreviewClip)

  val lifecycleOwner = LocalLifecycleOwner.current
  var isAppForeground by remember {
    mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
  }
  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> isAppForeground = true
        Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> isAppForeground = false
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      if (khmerTranslationEnabled && (showKhmerFirebaseNotice || allLinesAlreadyKhmer || khmerTranslationFailed)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
              Brush.horizontalGradient(
                colors = listOf(
                  Color(0xFF22D3EE).copy(alpha = 0.16f),
                  Color.White.copy(alpha = 0.09f)
                )
              )
            )
            .border(
              1.dp,
              Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.12f))
              ),
              RoundedCornerShape(16.dp)
            )
            .then(
              if (khmerTranslationFailed && onRetryKhmerTranslation != null) {
                Modifier
                  .minimumInteractiveComponentSize()
                  .clickable { onRetryKhmerTranslation() }
              } else {
                Modifier
              }
            )
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag("lyrics_khmer_translation_notice"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          Icon(
            imageVector = if (khmerTranslationFailed) Icons.Rounded.Refresh else Icons.Rounded.Info,
            contentDescription = null,
            tint = Color(0xFF67E8F9),
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = when {
              khmerTranslationFailed -> stringResource(id = R.string.lyrics_khmer_failed_notice)
              allLinesAlreadyKhmer -> stringResource(id = R.string.lyrics_khmer_already_khmer_notice)
              else -> stringResource(id = R.string.lyrics_khmer_firebase_notice)
            },
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.88f)
          )
        }
      }

      AndroidView(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag("synced_lyrics_recycler_host"),
        factory = { context ->
          val lyricsView = SyncedLyricsView(context)
          lyricsView.setKhmerLyricsFont(khmerLyricsFont)
          lyricsView.positionProvider = { latestPositionProvider() }
          lyricsView.onLineClick = { targetSeekMs ->
            if (latestIsPreview) {
              latestOnAlignLine(targetSeekMs + latestOffsetMs)
            } else {
              latestOnLineClick(targetSeekMs)
            }
          }
          lyricsView
        },
        update = { view ->
          view.positionProvider = { latestPositionProvider() }
          view.offsetMs = lyricOffsetMs
          view.setStyleColors(accentColor.toArgb(), android.graphics.Color.WHITE)
          view.setReducedMotion(reducedMotion)
          view.setAnimationStyle(lyricsAnimationStyle)
          view.setKhmerLyricsFont(khmerLyricsFont)
          view.setPlaybackAndForeground(playing = isPlaying, foreground = isAppForeground)
          if (rawLyricsText.isNullOrBlank()) {
            view.clear()
          } else {
            view.setLyrics(rawLyricsText)
            view.setInlineTranslations(if (khmerTranslationEnabled) khmerTranslations else emptyMap())
            if (!isPlaying && isAppForeground) {
              view.syncPositionOnce()
            }
          }
        },
        onRelease = { view ->
          view.clear()
        }
      )
    }

    if (onToggleKhmerTranslation != null || onShareLyrics != null) {
      Row(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 6.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (onToggleKhmerTranslation != null) {
          val translateInteraction = remember { MutableInteractionSource() }
          Surface(
            onClick = onToggleKhmerTranslation,
            interactionSource = translateInteraction,
            shape = CircleShape,
            color = if (khmerTranslationEnabled) {
              Color(0xFF22D3EE).copy(alpha = 0.26f)
            } else {
              Color.White.copy(alpha = 0.14f)
            },
            border = BorderStroke(
              1.dp,
              Brush.verticalGradient(
                colors = if (khmerTranslationEnabled) {
                  listOf(Color(0xFF67E8F9).copy(alpha = 0.88f), Color(0xFF22D3EE).copy(alpha = 0.36f))
                } else {
                  listOf(Color.White.copy(alpha = 0.44f), Color.White.copy(alpha = 0.14f))
                }
              )
            ),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixLiquidTouch(
                interactionSource = translateInteraction,
                pressedScale = 0.92f,
                glowShape = CircleShape
              )
              .testTag("lyrics_khmer_translate_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              if (khmerTranslationLoading) {
                CircularProgressIndicator(
                  strokeWidth = 2.dp,
                  color = Color(0xFF67E8F9),
                  modifier = Modifier.size(15.dp)
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.Translate,
                  contentDescription = stringResource(id = R.string.lyrics_khmer_translate_cd),
                  tint = if (khmerTranslationEnabled) Color(0xFF67E8F9) else Color.White,
                  modifier = Modifier.size(17.dp)
                )
              }
              Text(
                text = stringResource(id = R.string.lyrics_khmer_translate_pill),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = if (khmerTranslationEnabled) Color(0xFFE0F2FE) else Color.White
              )
            }
          }
        }

        if (onShareLyrics != null) {
          val shareInteraction = remember { MutableInteractionSource() }
          Surface(
            onClick = onShareLyrics,
            interactionSource = shareInteraction,
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.14f),
            border = BorderStroke(
              1.dp,
              Brush.verticalGradient(
                colors = listOf(Color.White.copy(alpha = 0.44f), Color.White.copy(alpha = 0.14f))
              )
            ),
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .aurixLiquidTouch(
                interactionSource = shareInteraction,
                pressedScale = 0.92f,
                glowShape = CircleShape
              )
              .testTag("lyrics_share_button")
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = "Share lyrics",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
              )
              Text(
                text = "Share",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
              )
            }
          }
        }
      }
    }
  }
}
