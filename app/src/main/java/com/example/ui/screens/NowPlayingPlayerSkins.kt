package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import coil.compose.AsyncImage
import com.example.R
import com.example.lyrics.LyricsAnimationStyle
import com.example.model.LyricLine
import com.example.model.LyricsResult
import com.example.model.Song
import com.example.ui.theme.HeartRed
import com.example.ui.theme.KhmerLyricsFont
import com.example.ui.theme.rememberKhmerLyricsText
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin

/**
 * Unified 6 Now Playing Skins & Coordinated App Themes:
 * Each theme declares honest Dynamic Background and Ambient Glow (app + home screen widgets)
 * compatibility so high-contrast themes stay crisp while immersive themes get live album glow.
 */
enum class AurixPlayerSkin(
  val id: String,
  val title: String,
  val subtitle: String,
  val badge: String,
  val themeMode: String,
  val accentHex: String,
  val supportsDynamicBg: Boolean,
  val supportsAmbientGlow: Boolean,
  val glowSupportBadge: String,
  val glowSupportDetail: String,
  val supportsVideo: Boolean = false
) {
  NOIR_POSTER(
    id = "noir_poster",
    title = "Noir Poster",
    subtitle = "B&W glitch poster, Anton blend type & 64-bar waveform",
    badge = "NOIR",
    themeMode = "amoled",
    accentHex = "#FF3B2F",
    supportsDynamicBg = false,
    supportsAmbientGlow = true,
    glowSupportBadge = "Cinema Grain · Waveform",
    glowSupportDetail = "Stark B&W brutalist poster cover, tilted tape marquee, 64-bar waveform & cycleable accents"
  ),
  LIQUID_GLASS(
    id = "liquid_glass",
    title = "Liquid Glass",
    subtitle = "Drifting aurora blobs, RenderEffect glass & light sweep",
    badge = "AURORA",
    themeMode = "dark",
    accentHex = "#19C3FF",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "Aurora · RenderEffect",
    glowSupportDetail = "Three drifting aurora blobs, frosted glass capsules & shimmering squircle cover frame"
  ),
  CASSETTE(
    id = "cassette",
    title = "Cassette",
    subtitle = "Retro Canvas deck, spinning tape reels, LCD & VU needle",
    badge = "TAPE",
    themeMode = "light",
    accentHex = "#D9481F",
    supportsDynamicBg = false,
    supportsAmbientGlow = true,
    glowSupportBadge = "Analog Deck · Tick Dial",
    glowSupportDetail = "Cream scanline paper, Canvas tape spools, VT323 green LCD, VU meter & latched keys"
  ),
  SWISS_EDITORIAL(
    id = "swiss_editorial",
    title = "Swiss Editorial",
    subtitle = "Paper #F2EFE8 grid, tabular clock & vertical ruler",
    badge = "SWISS",
    themeMode = "light",
    accentHex = "#FF3D00",
    supportsDynamicBg = false,
    supportsAmbientGlow = true,
    glowSupportBadge = "Swiss Grid · Paper",
    glowSupportDetail = "Editorial paper grid, huge Space Grotesk tabular timer, B&W cover & ruled 5-cell deck"
  ),
  CLASSIC(
    id = "classic",
    title = "Classic Glass",
    subtitle = "Liquid glass aura & beat visualizer",
    badge = "AURIX",
    themeMode = "dark",
    accentHex = "#38BDF8",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "Dynamic BG · Ambient Glow",
    glowSupportDetail = "Full blurred album backdrop + ambient glow across app & home screen widgets"
  ),
  POP(
    id = "pop",
    title = "Pop Sticker",
    subtitle = "Crisp ink borders, hard shadows & neon lime lyrics",
    badge = "POP",
    themeMode = "light",
    accentHex = "#8B5CF6",
    supportsDynamicBg = false,
    supportsAmbientGlow = true,
    glowSupportBadge = "Crisp Paper · Widget Glow",
    glowSupportDetail = "Clean ink-contrast player surface (no muddy photo blur); Ambient Glow stays live on widgets"
  ),
  IMMERSIVE(
    id = "immersive",
    title = "Full-Bleed",
    subtitle = "Edge-to-edge cover art & luminous glow lyrics",
    badge = "CLEAN",
    themeMode = "dark",
    accentHex = "#9D7BFF",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "Dynamic BG · Ambient Glow",
    glowSupportDetail = "Edge-to-edge cover gradient + ambient blurred album glow across app & widgets"
  ),
  ARC(
    id = "arc",
    title = "Arc Halo",
    subtitle = "Curved artwork frame & interactive arc scrubber",
    badge = "STUDIO",
    themeMode = "amoled",
    accentHex = "#34D399",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "Dynamic BG · Ambient Glow",
    glowSupportDetail = "Curved halo player + live dynamic album backdrop across app & home screen widgets"
  ),
  VINYL(
    id = "vinyl",
    title = "Vinyl Turntable",
    subtitle = "Spinning record sleeve, tonearm & warm glow",
    badge = "ANALOG",
    themeMode = "dark",
    accentHex = "#F59E0B",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "Dynamic BG · Ambient Glow",
    glowSupportDetail = "Spinning analog platter with warm blurred album backdrop & ambient widget glow"
  ),
  EDITORIAL(
    id = "editorial",
    title = "Editorial Mono",
    subtitle = "Swiss gallery frame, MP4 video & edge aura",
    badge = "MINIMAL",
    themeMode = "amoled",
    accentHex = "#E5E7EB",
    supportsDynamicBg = false,
    supportsAmbientGlow = true,
    glowSupportBadge = "Video Frame · Mono",
    glowSupportDetail = "Matte obsidian typography with gallery MP4 video frame, top-edge aura & widget glow",
    supportsVideo = true
  ),
  RADIAL(
    id = "radial",
    title = "Radial Arc",
    subtitle = "AMOLED cover glow, 73-tick arc & KH/EN lyrics",
    badge = "LYRIC",
    themeMode = "amoled",
    accentHex = "#63D2FF",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "AMOLED · Auto Color",
    glowSupportDetail = "AMOLED dark stage, vivid cover accent, 73-tick curved dial, glass lyrics & popover controls"
  ),
  CINEMATIC_BLUE(
    id = "cinematic_blue",
    title = "Cinematic Blue",
    subtitle = "Periwinkle curve, radial ruler ticks & MP4 video",
    badge = "K-LYRIC",
    themeMode = "dark",
    accentHex = "#7B95D6",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "MP4 Video · Periwinkle",
    glowSupportDetail = "Cool steel-blue grade, curved concentric tick dial, karaoke swell & synced TikTok/local MP4 video",
    supportsVideo = true
  ),
  THEATER_CINEMA(
    id = "theater_cinema",
    title = "Theater Cinema",
    subtitle = "16:9 widescreen video stage & subtitle lyrics",
    badge = "CINEMA",
    themeMode = "amoled",
    accentHex = "#60A5FA",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "16:9 MP4 · Subtitles",
    glowSupportDetail = "Widescreen cinema frame with synced TikTok/local MP4 video, fit/fill toggle & subtitle lyrics",
    supportsVideo = true
  ),
  REELS_VERTICAL(
    id = "reels_vertical",
    title = "Reels Stage",
    subtitle = "9:16 edge-to-edge vertical video & floating rail",
    badge = "REELS",
    themeMode = "dark",
    accentHex = "#FF4D6D",
    supportsDynamicBg = true,
    supportsAmbientGlow = true,
    glowSupportBadge = "9:16 MP4 · Vertical",
    glowSupportDetail = "Full-bleed vertical TikTok MP4 video stage with floating action rail & translucent lyrics",
    supportsVideo = true
  );

  companion object {
    fun fromId(id: String?): AurixPlayerSkin =
      entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: CLASSIC
  }
}

private val PopInk = Color(0xFF111216)
private val PopLime = Color(0xFFD9FF4A)
private val PopLilacBg = Color(0xFFEBE2F6)
private val PopCreamCard = Color(0xFFF9F7F2)
private val PopSubText = Color(0xFF4F4B58)

/**
 * Helper modifier drawing crisp Neo-Brutalist hard offset shadows (no blurry muddiness).
 */
private fun Modifier.neoBrutalistShadow(
  cornerRadius: Dp = 20.dp,
  offsetX: Dp = 4.dp,
  offsetY: Dp = 4.dp,
  shadowColor: Color = PopInk
): Modifier = this.drawBehind {
  val rx = cornerRadius.toPx()
  drawRoundRect(
    color = shadowColor,
    topLeft = Offset(offsetX.toPx(), offsetY.toPx()),
    size = size,
    cornerRadius = CornerRadius(rx, rx)
  )
}

/**
 * Glowing & Pop-Sticker Synced Lyrics list shared across Pop, Full-Bleed, Arc, and Sideways studio modes.
 */
@Composable
fun GlowingSyncedLyricsPane(
  lyricsResult: LyricsResult?,
  currentPositionMs: Long,
  lyricOffsetMs: Long,
  skin: AurixPlayerSkin,
  glowColor: Color,
  reducedMotion: Boolean,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: (() -> Unit)? = null,
  onRetryKhmerTranslation: (() -> Unit)? = null,
  khmerLyricsFont: KhmerLyricsFont = KhmerLyricsFont.KANTUMRUY_PRO,
  compactMode: Boolean = false,
  modifier: Modifier = Modifier
) {
  val syncedLines: List<LyricLine> = lyricsResult?.synced.orEmpty()
  val plainText = lyricsResult?.plain.orEmpty()
  val noLyricsLocalized = stringResource(id = R.string.no_lyrics_found)
  val effectivePos = (currentPositionMs + lyricOffsetMs).coerceAtLeast(0L)
  val activeIndex = remember(syncedLines, effectivePos) {
    if (syncedLines.isEmpty()) -1
    else syncedLines.indexOfLast { it.timestampMs <= effectivePos + 160L }
  }
  val listState = rememberLazyListState()

  LaunchedEffect(activeIndex) {
    if (activeIndex >= 0 && syncedLines.isNotEmpty()) {
      val target = (activeIndex - 2).coerceAtLeast(0)
      if (reducedMotion) {
        listState.scrollToItem(target)
      } else {
        listState.animateScrollToItem(target)
      }
    }
  }

  val isPop = skin == AurixPlayerSkin.POP
  val isArc = skin == AurixPlayerSkin.ARC
  val inactiveColor = if (isPop) PopInk.copy(alpha = 0.42f) else Color.White.copy(alpha = 0.36f)
  val activeTextColor = if (isPop) PopInk else Color.White
  val activeKhmerColor = if (isPop) PopInk.copy(alpha = 0.84f) else Color(0xFF8BE9FD)
  val inactiveKhmerColor = if (isPop) PopInk.copy(alpha = 0.48f) else Color(0xFF8BE9FD).copy(alpha = 0.56f)

  fun translatedKhmerFor(index: Int, originalText: String): String? {
    if (!khmerTranslationState.enabled) return null
    val trimmed = originalText.trim()
    return khmerTranslationState.translationsByLineIndex[index]?.takeIf { it.isNotBlank() }
      ?: khmerTranslationState.translationsByOriginalLine[trimmed]?.takeIf { it.isNotBlank() }
  }

  if (lyricsResult == null) {
    Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.Center
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp)
      ) {
        CircularProgressIndicator(
          modifier = Modifier.size(28.dp),
          strokeWidth = 2.5.dp,
          color = if (isPop) PopInk else glowColor
        )
        Text(
          text = stringResource(id = R.string.finding_lyrics),
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (isPop) PopInk else Color.White,
          textAlign = TextAlign.Center
        )
      }
    }
    return
  }

  val isMissingLyrics = syncedLines.isEmpty() && (
    plainText.isBlank() ||
      plainText.startsWith("No lyrics found", ignoreCase = true) ||
      plainText == noLyricsLocalized
    )

  if (isMissingLyrics) {
    Box(
      modifier = modifier.fillMaxSize(),
      contentAlignment = Alignment.Center
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(24.dp)
      ) {
        Icon(
          imageVector = Icons.Rounded.Lyrics,
          contentDescription = null,
          tint = if (isPop) PopInk.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.65f),
          modifier = Modifier.size(34.dp)
        )
        Text(
          text = noLyricsLocalized,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = if (isPop) PopInk else Color.White,
          textAlign = TextAlign.Center
        )
        OutlinedButton(
          onClick = onRetryLyrics,
          border = BorderStroke(
            if (isPop) 2.dp else 1.dp,
            if (isPop) PopInk else Color.White.copy(alpha = 0.35f)
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Text(
            text = stringResource(id = R.string.lyrics_retry_search),
            color = if (isPop) PopInk else Color.White,
            fontWeight = FontWeight.Bold
          )
        }
      }
    }
    return
  }

  Box(modifier = modifier.fillMaxSize()) {
    Column(modifier = Modifier.fillMaxSize()) {
      // Status / retry notice bar when Khmer translation is enabled
      if (khmerTranslationState.enabled && (khmerTranslationState.translationFailed || khmerTranslationState.allLinesAlreadyKhmer)) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
              if (isPop) PopCreamCard.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.11f)
            )
            .border(
              if (isPop) 1.5.dp else 1.dp,
              if (isPop) PopInk else Color.White.copy(alpha = 0.22f),
              RoundedCornerShape(12.dp)
            )
            .then(
              if (khmerTranslationState.translationFailed && onRetryKhmerTranslation != null) {
                Modifier.clickable { onRetryKhmerTranslation() }
              } else {
                Modifier
              }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("lyrics_khmer_translation_notice"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
          Icon(
            imageVector = if (khmerTranslationState.translationFailed) Icons.Rounded.Refresh else Icons.Rounded.Info,
            contentDescription = null,
            tint = if (isPop) PopInk else Color(0xFF67E8F9),
            modifier = Modifier.size(15.dp)
          )
          Text(
            text = if (khmerTranslationState.translationFailed) {
              stringResource(id = R.string.lyrics_khmer_failed_notice)
            } else {
              stringResource(id = R.string.lyrics_khmer_already_khmer_notice)
            },
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (isPop) PopInk else Color.White.copy(alpha = 0.88f)
          )
        }
      }

      if (syncedLines.isEmpty()) {
        val plainLines = remember(plainText) {
          plainText.lines().map { it.trim() }.filter { it.isNotEmpty() }
        }
        LazyColumn(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(top = 16.dp, bottom = 68.dp, start = 8.dp, end = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          itemsIndexed(plainLines) { idx, line ->
            val khmerLine = translatedKhmerFor(idx, line)
            val plainSize = if (compactMode) 16.sp else 19.sp
            val styledLine = rememberKhmerLyricsText(
              text = line,
              khmerLyricsFont = khmerLyricsFont,
              baseFontSize = plainSize,
              isBold = false,
              fontWeight = FontWeight.SemiBold
            )
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
              Text(
                text = styledLine,
                style = MaterialTheme.typography.titleMedium.copy(
                  fontSize = plainSize,
                  fontWeight = FontWeight.SemiBold,
                  lineHeight = if (compactMode) 24.sp else 28.sp
                ),
                color = if (isPop) PopInk.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.88f),
                textAlign = if (isArc) TextAlign.Center else TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
              )
              if (!khmerLine.isNullOrBlank()) {
                val khmerPlainSize = if (compactMode) 13.5.sp else 15.sp
                val styledKhmerLine = rememberKhmerLyricsText(
                  text = khmerLine,
                  khmerLyricsFont = khmerLyricsFont,
                  baseFontSize = khmerPlainSize,
                  isBold = false,
                  fontWeight = FontWeight.Medium
                )
                Text(
                  text = styledKhmerLine,
                  style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = khmerPlainSize,
                    fontWeight = FontWeight.Medium,
                    lineHeight = if (compactMode) 20.sp else 23.sp
                  ),
                  color = activeKhmerColor,
                  textAlign = if (isArc) TextAlign.Center else TextAlign.Start,
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }
        }
      } else {
        LazyColumn(
          state = listState,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          contentPadding = PaddingValues(
            top = if (compactMode) 16.dp else 28.dp,
            bottom = 72.dp,
            start = 4.dp,
            end = 4.dp
          ),
          verticalArrangement = Arrangement.spacedBy(if (compactMode) 10.dp else 14.dp)
        ) {
          itemsIndexed(syncedLines, key = { idx, item -> "${idx}_${item.timestampMs}" }) { index, line ->
            val isActive = index == activeIndex
            val khmerLine = translatedKhmerFor(index, line.text)
            val nextLineMs = syncedLines.getOrNull(index + 1)?.timestampMs ?: (line.timestampMs + 3600L)
            val lineDurationMs = (nextLineMs - line.timestampMs).coerceIn(700L, 12_000L)
            val lineProgress = if (isActive) {
              ((effectivePos - line.timestampMs).toFloat() / lineDurationMs.toFloat()).coerceIn(0f, 1f)
            } else if (index < activeIndex) {
              1f
            } else {
              0f
            }

            // Style-specific per-line motion (Slide Up, Blur Fade, Karaoke Fill, Typewriter, Pop Zoom)
            val targetScale = when {
              !isActive && lyricsAnimationStyle == LyricsAnimationStyle.POP_ZOOM -> 0.90f
              !isActive -> 0.96f
              lyricsAnimationStyle == LyricsAnimationStyle.POP_ZOOM -> 1.07f
              else -> 1.03f
            }
            val scale by animateFloatAsState(
              targetValue = targetScale,
              animationSpec = if (reducedMotion) snap() else when (lyricsAnimationStyle) {
                LyricsAnimationStyle.POP_ZOOM -> spring(
                  dampingRatio = Spring.DampingRatioMediumBouncy,
                  stiffness = 380f
                )
                else -> spring(dampingRatio = 0.82f, stiffness = 420f)
              },
              label = "glow_lyric_scale"
            )
            val targetOffsetY = when {
              reducedMotion -> 0f
              lyricsAnimationStyle == LyricsAnimationStyle.SLIDE_UP && isActive -> -4f
              lyricsAnimationStyle == LyricsAnimationStyle.SLIDE_UP && index > activeIndex -> 8f
              else -> 0f
            }
            val offsetY by animateFloatAsState(
              targetValue = targetOffsetY,
              animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.78f, stiffness = 360f),
              label = "glow_lyric_slide_y"
            )
            val targetAlpha = when {
              isActive -> 1f
              lyricsAnimationStyle == LyricsAnimationStyle.BLUR_FADE -> 0.34f
              else -> 0.85f
            }
            val lineAlpha by animateFloatAsState(
              targetValue = targetAlpha,
              animationSpec = if (reducedMotion) snap() else tween(260),
              label = "glow_lyric_alpha"
            )
            val blurRadiusDp by animateDpAsState(
              targetValue = if (!reducedMotion && !isActive && lyricsAnimationStyle == LyricsAnimationStyle.BLUR_FADE) 2.5.dp else 0.dp,
              animationSpec = if (reducedMotion) snap() else tween(280),
              label = "glow_lyric_blur"
            )
            val textColor by animateColorAsState(
              targetValue = if (isActive) activeTextColor else inactiveColor,
              animationSpec = if (reducedMotion) snap() else tween(220),
              label = "glow_lyric_color"
            )

            // Build animated lyric string for Karaoke Fill & Typewriter on the active line
            val displayedLyric = remember(line.text, isActive, lyricsAnimationStyle, lineProgress, textColor, glowColor, isPop) {
              when {
                !isActive || reducedMotion -> buildAnnotatedString { append(line.text) }
                lyricsAnimationStyle == LyricsAnimationStyle.KARAOKE_FILL -> {
                  val fillIdx = (line.text.length * lineProgress).toInt().coerceIn(0, line.text.length)
                  val highlight = if (isPop) PopInk else Color.White
                  val unfilled = if (isPop) PopInk.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.34f)
                  buildAnnotatedString {
                    withStyle(SpanStyle(color = highlight)) {
                      append(line.text.substring(0, fillIdx))
                    }
                    withStyle(SpanStyle(color = unfilled)) {
                      append(line.text.substring(fillIdx))
                    }
                  }
                }
                lyricsAnimationStyle == LyricsAnimationStyle.TYPEWRITER -> {
                  val revealCount = (line.text.length * (lineProgress * 1.15f).coerceAtMost(1f))
                    .toInt()
                    .coerceIn(1, line.text.length.coerceAtLeast(1))
                  val shown = line.text.take(revealCount)
                  buildAnnotatedString {
                    append(shown)
                    if (revealCount < line.text.length) {
                      withStyle(SpanStyle(color = if (isPop) PopInk else glowColor)) {
                        append("▎")
                      }
                    }
                  }
                }
                else -> buildAnnotatedString { append(line.text) }
              }
            }

            if (isPop && isActive) {
              // Signature Pop Neo-Brutalist Neon Lime Sticker Highlight Box (with inline Khmer translation)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = offsetY * density
                    alpha = lineAlpha
                  }
                  .padding(end = 6.dp, bottom = 4.dp)
                  .neoBrutalistShadow(cornerRadius = 14.dp, offsetX = 4.dp, offsetY = 4.dp, shadowColor = PopInk)
                  .clip(RoundedCornerShape(14.dp))
                  .background(PopLime)
                  .border(2.dp, PopInk, RoundedCornerShape(14.dp))
                  .clickable { onLineClick(line.timestampMs) }
                  .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Text(
                  text = displayedLyric,
                  style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = if (compactMode) 16.sp else 20.sp,
                    fontWeight = FontWeight.Black,
                    lineHeight = if (compactMode) 22.sp else 27.sp
                  ),
                  color = PopInk
                )
                if (!khmerLine.isNullOrBlank()) {
                  Text(
                    text = khmerLine,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontSize = if (compactMode) 13.5.sp else 15.5.sp,
                      fontWeight = FontWeight.Bold,
                      lineHeight = if (compactMode) 20.sp else 23.sp
                    ),
                    color = PopInk.copy(alpha = 0.84f)
                  )
                }
              }
            } else {
              // Radiant Glowing Lyrics (with inline Khmer translation & all 5 LyricsAnimationStyle effects)
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationY = offsetY * density
                    alpha = lineAlpha
                  }
                  .then(if (blurRadiusDp > 0.dp) Modifier.blur(blurRadiusDp) else Modifier)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onLineClick(line.timestampMs) }
                  .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
              ) {
                Text(
                  text = displayedLyric,
                  style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = when {
                      compactMode && isActive -> 18.sp
                      compactMode -> 15.sp
                      isActive -> 23.sp
                      else -> 18.sp
                    },
                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                    lineHeight = when {
                      compactMode && isActive -> 25.sp
                      compactMode -> 21.sp
                      isActive -> 31.sp
                      else -> 25.sp
                    },
                    shadow = if (isActive && !isPop) {
                      Shadow(
                        color = glowColor.copy(alpha = 0.85f),
                        offset = Offset(0f, 0f),
                        blurRadius = 26f
                      )
                    } else {
                      null
                    }
                  ),
                  color = textColor,
                  textAlign = if (isArc) TextAlign.Center else TextAlign.Start,
                  modifier = Modifier.fillMaxWidth()
                )
                if (!khmerLine.isNullOrBlank()) {
                  Text(
                    text = khmerLine,
                    style = MaterialTheme.typography.bodyMedium.copy(
                      fontSize = when {
                        compactMode && isActive -> 13.5.sp
                        compactMode -> 12.sp
                        isActive -> 16.sp
                        else -> 13.5.sp
                      },
                      fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                      lineHeight = when {
                        compactMode && isActive -> 20.sp
                        compactMode -> 18.sp
                        isActive -> 24.sp
                        else -> 20.sp
                      }
                    ),
                    color = if (isActive) activeKhmerColor else inactiveKhmerColor,
                    textAlign = if (isArc) TextAlign.Center else TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                  )
                }
              }
            }
          }
        }
      }
    }

    // Floating Khmer Translate Pill Button (visible on EVERY skin: Pop, Immersive, Arc, Vinyl, Editorial, Sideways)
    if (onToggleKhmerTranslation != null) {
      val enabled = khmerTranslationState.enabled
      val loading = khmerTranslationState.isLoading
      Surface(
        onClick = onToggleKhmerTranslation,
        shape = CircleShape,
        color = when {
          isPop && enabled -> PopLime
          isPop -> PopCreamCard
          enabled -> Color(0xFF22D3EE).copy(alpha = 0.26f)
          else -> Color.Black.copy(alpha = 0.44f)
        },
        border = BorderStroke(
          width = if (isPop) 2.dp else 1.dp,
          color = when {
            isPop -> PopInk
            enabled -> Color(0xFF67E8F9).copy(alpha = 0.80f)
            else -> Color.White.copy(alpha = 0.28f)
          }
        ),
        shadowElevation = if (isPop) 4.dp else 6.dp,
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(end = 6.dp, bottom = 8.dp)
          .minimumInteractiveComponentSize()
          .testTag("lyrics_khmer_translate_button")
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          if (loading) {
            CircularProgressIndicator(
              strokeWidth = 2.dp,
              color = if (isPop) PopInk else Color(0xFF67E8F9),
              modifier = Modifier.size(15.dp)
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.Translate,
              contentDescription = stringResource(id = R.string.lyrics_khmer_translate_cd),
              tint = when {
                isPop -> PopInk
                enabled -> Color(0xFF67E8F9)
                else -> Color.White
              },
              modifier = Modifier.size(17.dp)
            )
          }
          Text(
            text = stringResource(id = R.string.lyrics_khmer_translate_pill),
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = when {
              isPop -> PopInk
              enabled -> Color(0xFFE0F2FE)
              else -> Color.White
            }
          )
        }
      }
    }
  }
}

/**
 * Interactive Curved Arc Progress Scrubber (Video 00:12–00:13 & 00:17).
 * Draws a sleek concave/convex arc beneath the album art with a glowing draggable thumb.
 */
@Composable
private fun CurvedArcProgressScrubber(
  progress: Float,
  accentColor: Color,
  trackColor: Color,
  onSeekFraction: (Float) -> Unit,
  modifier: Modifier = Modifier
) {
  var dragFraction by remember { mutableStateOf<Float?>(null) }
  val displayFraction = (dragFraction ?: progress).coerceIn(0f, 1f)

  Canvas(
    modifier = modifier
      .fillMaxWidth()
      .height(34.dp)
      .pointerInput(Unit) {
        detectTapGestures { offset ->
          val frac = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
          onSeekFraction(frac)
        }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragEnd = {
            dragFraction?.let { onSeekFraction(it) }
            dragFraction = null
          },
          onDragCancel = { dragFraction = null },
          onHorizontalDrag = { change, _ ->
            change.consume()
            val frac = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
            dragFraction = frac
          }
        )
      }
  ) {
    val padX = 18.dp.toPx()
    val startX = padX
    val endX = size.width - padX
    val midX = size.width / 2f
    val topY = 6.dp.toPx()
    val sagY = size.height - 6.dp.toPx()

    // Helper for quadratic Bezier point at t in [0..1]
    fun bezierPoint(t: Float): Offset {
      val inv = 1f - t
      val x = inv * inv * startX + 2f * inv * t * midX + t * t * endX
      val y = inv * inv * topY + 2f * inv * t * sagY + t * t * topY
      return Offset(x, y)
    }

    val fullPath = Path().apply {
      moveTo(startX, topY)
      quadraticTo(midX, sagY, endX, topY)
    }
    drawPath(
      path = fullPath,
      color = trackColor,
      style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
    )

    // Active progress arc sampled cleanly
    val steps = 40
    val activePath = Path()
    val maxStep = (steps * displayFraction).toInt().coerceAtLeast(1)
    val firstPt = bezierPoint(0f)
    activePath.moveTo(firstPt.x, firstPt.y)
    for (i in 1..maxStep) {
      val t = (i.toFloat() / steps.toFloat()).coerceAtMost(displayFraction)
      val pt = bezierPoint(t)
      activePath.lineTo(pt.x, pt.y)
    }
    drawPath(
      path = activePath,
      color = accentColor,
      style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
    )

    // Glowing thumb along the arc
    val thumb = bezierPoint(displayFraction)
    drawCircle(
      color = accentColor.copy(alpha = 0.35f),
      radius = 11.dp.toPx(),
      center = thumb
    )
    drawCircle(
      color = Color.White,
      radius = 5.5.dp.toPx(),
      center = thumb
    )
  }
}

/**
 * 1. POP NEO-BRUTALIST PLAYER SKIN ("MEET POP" — Video 00:08–00:10 & 00:15)
 */
@Composable
fun PopNeoBrutalistPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  playbackSpeed: Float = 1.0f,
  reducedMotion: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(PopLilacBg, PopCreamCard)
        )
      )
      .testTag("np_skin_pop_root")
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 22.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      // Top Pop Header Bar
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        PopSquareIconButton(
          icon = Icons.Rounded.KeyboardArrowDown,
          contentDescription = "Close Player",
          onClick = onClose,
          modifier = Modifier.testTag("np_close_button")
        )

        // Pop Pill Switch: Player | Lyrics
        Row(
          modifier = Modifier
            .neoBrutalistShadow(cornerRadius = 16.dp, offsetX = 3.dp, offsetY = 3.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(PopCreamCard)
            .border(2.dp, PopInk, RoundedCornerShape(16.dp))
            .padding(3.dp),
          horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          listOf(false to "Player", true to "Lyrics").forEach { (isLyricsTab, label) ->
            val selected = showLyrics == isLyricsTab
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(if (selected) PopLime else Color.Transparent)
                .then(
                  if (selected) Modifier.border(1.5.dp, PopInk, RoundedCornerShape(12.dp))
                  else Modifier
                )
                .clickable { onToggleLyrics(isLyricsTab) }
                .padding(horizontal = 14.dp, vertical = 7.dp)
            ) {
              Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Black),
                color = PopInk
              )
            }
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          PopSquareIconButton(
            icon = Icons.Rounded.ScreenRotation,
            contentDescription = "Sideways Studio Mode",
            onClick = onToggleSideways,
            modifier = Modifier.testTag("np_sideways_toggle_button")
          )
          PopSquareIconButton(
            icon = Icons.Rounded.Palette,
            contentDescription = "Pick Player Skin",
            containerColor = PopLime,
            onClick = onOpenSkinPicker,
            modifier = Modifier.testTag("np_skin_picker_button")
          )
        }
      }

      Spacer(Modifier.height(14.dp))

      // Main Stage: Framed Pop Album Art OR Glowing Pop Sticker Lyrics
      AnimatedContent(
        targetState = showLyrics,
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        transitionSpec = {
          if (reducedMotion) fadeIn(snap()) togetherWith fadeOut(snap())
          else fadeIn(tween(240)) togetherWith fadeOut(tween(180))
        },
        label = "pop_stage_content"
      ) { lyricsMode ->
        if (lyricsMode) {
          Column(modifier = Modifier.fillMaxSize()) {
            // Compact mini track banner above lyrics (Video 00:15)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
              AsyncImage(
                model = song.artworkUrl,
                contentDescription = song.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(2.dp, PopInk, RoundedCornerShape(10.dp))
              )
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = song.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Black),
                  color = PopInk,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
                Text(
                  text = song.artist,
                  style = MaterialTheme.typography.labelMedium,
                  color = PopSubText,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
            GlowingSyncedLyricsPane(
              lyricsResult = lyricsResult,
              currentPositionMs = currentPositionMs,
              lyricOffsetMs = lyricOffsetMs,
              skin = AurixPlayerSkin.POP,
              glowColor = PopLime,
              reducedMotion = reducedMotion,
              onLineClick = onLineClick,
              onRetryLyrics = onRetryLyrics,
              lyricsAnimationStyle = lyricsAnimationStyle,
              khmerTranslationState = khmerTranslationState,
              onToggleKhmerTranslation = onToggleKhmerTranslation,
              onRetryKhmerTranslation = onRetryKhmerTranslation,
              modifier = Modifier.weight(1f)
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
          ) {
            // Framed Pop Artwork Sleeve + Emerging Spinning Vinyl Record (responds to playback state)
            NowPlayingPopPeekingVinylSleeve(
              song = song,
              isPlaying = isPlaying,
              playbackSpeed = playbackSpeed,
              reducedMotion = reducedMotion,
              inkColor = PopInk,
              cardColor = PopCreamCard,
              accentColor = PopLime,
              onPlayPause = onPlayPause
            )
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      // Track Title, Artist & Favorite Sticker Button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
            color = PopInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = PopSubText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        PopSquareIconButton(
          icon = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
          contentDescription = "Favorite",
          iconTint = if (song.isFavorite) HeartRed else PopInk,
          containerColor = if (song.isFavorite) PopLime else PopCreamCard,
          onClick = onFavorite
        )
      }

      Spacer(Modifier.height(12.dp))

      // Chunky Pop Neo-Brutalist Progress Bar
      Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
          value = progress,
          onValueChange = { frac -> onSeek((frac * safeDuration).roundToLong()) },
          colors = SliderDefaults.colors(
            thumbColor = PopInk,
            activeTrackColor = PopInk,
            inactiveTrackColor = PopInk.copy(alpha = 0.16f)
          ),
          modifier = Modifier.fillMaxWidth()
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = formatSkinTimeMs(currentPositionMs),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = PopSubText
          )
          Text(
            text = formatSkinTimeMs(durationMs),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = PopSubText
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // Signature Floating Pop Control Capsule (Video 00:09–00:10)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 5.dp, bottom = 5.dp)
          .neoBrutalistShadow(cornerRadius = 22.dp, offsetX = 5.dp, offsetY = 5.dp, shadowColor = PopInk)
          .clip(RoundedCornerShape(22.dp))
          .background(PopCreamCard)
          .border(2.2.dp, PopInk, RoundedCornerShape(22.dp))
          .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = onToggleShuffle,
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (shuffleEnabled) PopLime else Color.Transparent)
            .then(if (shuffleEnabled) Modifier.border(1.5.dp, PopInk, RoundedCornerShape(12.dp)) else Modifier)
        ) {
          Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = PopInk)
        }

        IconButton(
          onClick = onPrevious,
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.8.dp, PopInk, RoundedCornerShape(14.dp))
        ) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = PopInk, modifier = Modifier.size(28.dp))
        }

        Surface(
          onClick = onPlayPause,
          shape = RoundedCornerShape(16.dp),
          color = PopInk,
          modifier = Modifier
            .width(68.dp)
            .height(54.dp)
            .testTag("np_pop_play_pause")
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = PopLime,
              modifier = Modifier.size(34.dp)
            )
          }
        }

        IconButton(
          onClick = onNext,
          modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(1.8.dp, PopInk, RoundedCornerShape(14.dp))
        ) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = PopInk, modifier = Modifier.size(28.dp))
        }

        IconButton(
          onClick = onToggleRepeat,
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (repeatEnabled) PopLime else Color.Transparent)
            .then(if (repeatEnabled) Modifier.border(1.5.dp, PopInk, RoundedCornerShape(12.dp)) else Modifier)
        ) {
          Icon(
            imageVector = if (repeatEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = PopInk
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // Clean Minimal Utility Footer
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
      ) {
        TextButton(onClick = onOpenEqualizer) {
          Icon(Icons.Rounded.Equalizer, contentDescription = null, tint = PopInk, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("Audio Pro", color = PopInk, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onOpenQueue) {
          Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, tint = PopInk, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("Queue", color = PopInk, fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = onOpenDetails) {
          Icon(Icons.Rounded.MoreHoriz, contentDescription = null, tint = PopInk, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(5.dp))
          Text("More", color = PopInk, fontWeight = FontWeight.Bold)
        }
      }
    }
  }
}

@Composable
private fun PopSquareIconButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  contentDescription: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  containerColor: Color = PopCreamCard,
  iconTint: Color = PopInk
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = modifier
      .size(42.dp)
      .neoBrutalistShadow(cornerRadius = 13.dp, offsetX = 2.5.dp, offsetY = 2.5.dp, shadowColor = PopInk)
      .clip(RoundedCornerShape(13.dp))
      .background(containerColor)
      .border(2.dp, PopInk, RoundedCornerShape(13.dp))
      .clickable(onClick = onClick)
  ) {
    Icon(icon, contentDescription = contentDescription, tint = iconTint, modifier = Modifier.size(22.dp))
  }
}

/**
 * 2. FULL-BLEED EDITORIAL SKIN ("PICK YOUR PLAYER" — Video 00:11 & 00:14)
 */
@Composable
fun FullBleedImmersivePlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  dynamicBg: Boolean = true,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val deepBase = if (dynamicBg) lerp(c1, Color(0xFF07080D), 0.72f) else Color(0xFF090B10)
  val deepSecondary = if (dynamicBg) lerp(c2, Color(0xFF0A0C14), 0.78f) else Color(0xFF06070B)
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(deepBase, deepSecondary)))
      .testTag("np_skin_immersive_root")
  ) {
    // Full-Bleed Edge-to-Edge Top Artwork dissolving seamlessly into the background with zero seam
    if (!showLyrics) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.64f)
      ) {
        AsyncImage(
          model = song.artworkUrl,
          contentDescription = song.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
              drawContent()
              drawRect(
                brush = Brush.verticalGradient(
                  0.0f to Color.Black,
                  0.42f to Color.Black,
                  0.66f to Color.Black.copy(alpha = 0.62f),
                  0.82f to Color.Black.copy(alpha = 0.22f),
                  0.93f to Color.Black.copy(alpha = 0.04f),
                  1.0f to Color.Transparent
                ),
                blendMode = BlendMode.DstIn
              )
            }
        )
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(124.dp)
            .background(
              Brush.verticalGradient(
                0.0f to Color.Black.copy(alpha = 0.38f),
                1.0f to Color.Transparent
              )
            )
        )
      }
    } else {
      // Glowing atmospheric backdrop behind Lyrics (Video 00:14)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(
            Brush.radialGradient(
              colors = listOf(c1.copy(alpha = 0.45f), deepBase, Color(0xFF07080D)),
              radius = 1200f
            )
          )
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
      // Top Frosted Header Bar
      DarkSkinTopHeaderBar(
        showLyrics = showLyrics,
        onToggleLyrics = onToggleLyrics,
        onOpenSkinPicker = onOpenSkinPicker,
        onToggleSideways = onToggleSideways,
        onClose = onClose
      )

      if (showLyrics) {
        Spacer(Modifier.height(12.dp))
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.IMMERSIVE,
          glowColor = c1,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          lyricsAnimationStyle = lyricsAnimationStyle,
          khmerTranslationState = khmerTranslationState,
          onToggleKhmerTranslation = onToggleKhmerTranslation,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        )
      } else {
        Spacer(Modifier.weight(1f))
      }

      // Editorial Track Meta Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
          Text(
            text = song.artist,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.72f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        IconButton(onClick = onFavorite) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else Color.White
          )
        }
        IconButton(onClick = onOpenDetails) {
          Icon(Icons.Rounded.MoreHoriz, contentDescription = "More", tint = Color.White)
        }
      }

      Spacer(Modifier.height(8.dp))

      // Clean Slim Scrubber
      Slider(
        value = progress,
        onValueChange = { frac -> onSeek((frac * safeDuration).roundToLong()) },
        colors = SliderDefaults.colors(
          thumbColor = Color.White,
          activeTrackColor = Color.White,
          inactiveTrackColor = Color.White.copy(alpha = 0.22f)
        ),
        modifier = Modifier.fillMaxWidth()
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(formatSkinTimeMs(currentPositionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
        Text(formatSkinTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
      }

      Spacer(Modifier.height(10.dp))

      // Spacious Clean Transport Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(onClick = onToggleShuffle) {
          Icon(
            Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.45f)
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(54.dp)) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(34.dp))
        }
        Surface(
          onClick = onPlayPause,
          shape = CircleShape,
          color = Color.White,
          modifier = Modifier.size(66.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color(0xFF0A0C12),
              modifier = Modifier.size(36.dp)
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(54.dp)) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(34.dp))
        }
        IconButton(onClick = onToggleRepeat) {
          Icon(
            if (repeatEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = if (repeatEnabled) Color.White else Color.White.copy(alpha = 0.45f)
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      // Minimal Bottom Utility Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        IconButton(onClick = onOpenEqualizer) {
          Icon(Icons.Rounded.Equalizer, contentDescription = "Audio Pro", tint = Color.White.copy(alpha = 0.78f))
        }
        IconButton(onClick = { onToggleLyrics(!showLyrics) }) {
          Icon(
            Icons.Rounded.Lyrics,
            contentDescription = "Lyrics",
            tint = if (showLyrics) Color.White else Color.White.copy(alpha = 0.72f)
          )
        }
        IconButton(onClick = onOpenQueue) {
          Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue", tint = Color.White.copy(alpha = 0.78f))
        }
      }
    }
  }
}

/**
 * 3. ARC HALO PLAYER SKIN ("PICK YOUR PLAYER" + "LYRICS THAT GLOW" — Video 00:12–00:13 & 00:17)
 */
@Composable
fun ArcHaloPlayerStage(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  showLyrics: Boolean,
  shuffleEnabled: Boolean,
  repeatEnabled: Boolean,
  dynamicBg: Boolean = true,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onToggleRepeat: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenEqualizer: () -> Unit,
  onOpenDetails: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val deepBase = if (dynamicBg) lerp(c1, Color(0xFF06070B), 0.70f) else Color(0xFF07080C)
  val deepBottom = if (dynamicBg) lerp(c2, Color(0xFF050609), 0.82f) else Color(0xFF050608)
  val glowAccent = if (dynamicBg) lerp(c1, Color.White, 0.35f) else Color(0xFF34D399)
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  val curvedBottomShape = remember {
    GenericShape { size, _ ->
      moveTo(0f, 0f)
      lineTo(size.width, 0f)
      lineTo(size.width, size.height * 0.84f)
      quadraticTo(
        size.width * 0.5f,
        size.height * 1.06f,
        0f,
        size.height * 0.84f
      )
      close()
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(deepBase, deepBottom)
        )
      )
      .testTag("np_skin_arc_root")
  ) {
    // Curved Artwork Portrait on Top (Video 00:13) OR Atmospheric Blurred Glow Behind Lyrics (Video 00:17)
    if (!showLyrics) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .fillMaxHeight(0.50f)
          .clip(curvedBottomShape)
      ) {
        AsyncImage(
          model = song.artworkUrl,
          contentDescription = song.title,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                0f to Color.Black.copy(alpha = 0.32f),
                0.5f to Color.Transparent,
                1f to deepBase.copy(alpha = 0.50f)
              )
            )
        )
      }
    } else {
      AsyncImage(
        model = song.artworkUrl,
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier
          .fillMaxSize()
          .alpha(0.28f)
          .blur(24.dp)
      )
    }

    Column(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 22.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally
    ) {
      DarkSkinTopHeaderBar(
        showLyrics = showLyrics,
        onToggleLyrics = onToggleLyrics,
        onOpenSkinPicker = onOpenSkinPicker,
        onToggleSideways = onToggleSideways,
        onClose = onClose
      )

      if (!showLyrics) {
        Spacer(Modifier.weight(0.95f))
      } else {
        Spacer(Modifier.height(10.dp))
      }

      // Signature Interactive Curved Arc Scrubber (Video 00:13 & 00:17)
      CurvedArcProgressScrubber(
        progress = progress,
        accentColor = glowAccent,
        trackColor = Color.White.copy(alpha = 0.20f),
        onSeekFraction = { frac -> onSeek((frac * safeDuration).roundToLong()) }
      )
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(formatSkinTimeMs(currentPositionMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.66f))
        Text(formatSkinTimeMs(durationMs), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.66f))
      }

      if (showLyrics) {
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = AurixPlayerSkin.ARC,
          glowColor = glowAccent,
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          lyricsAnimationStyle = lyricsAnimationStyle,
          khmerTranslationState = khmerTranslationState,
          onToggleKhmerTranslation = onToggleKhmerTranslation,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
        )
      } else {
        Spacer(Modifier.height(18.dp))
      }

      // Centered Title & Artist
      Text(
        text = song.artist,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
        color = Color.White.copy(alpha = 0.70f),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
      )
      Text(
        text = song.title,
        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Black),
        color = Color.White,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp)
      )

      Spacer(Modifier.height(12.dp))

      // Subtle Heart + Details Pills
      Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Surface(
          onClick = onFavorite,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
              contentDescription = "Favorite",
              tint = if (song.isFavorite) HeartRed else Color.White,
              modifier = Modifier.size(19.dp)
            )
          }
        }
        Surface(
          onClick = onOpenEqualizer,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Equalizer, contentDescription = "Audio Pro", tint = Color.White, modifier = Modifier.size(19.dp))
          }
        }
        Surface(
          onClick = onOpenQueue,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "Queue", tint = Color.White, modifier = Modifier.size(19.dp))
          }
        }
        Surface(
          onClick = onOpenDetails,
          shape = CircleShape,
          color = Color.White.copy(alpha = 0.12f),
          modifier = Modifier.size(40.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MoreHoriz, contentDescription = "More", tint = Color.White, modifier = Modifier.size(19.dp))
          }
        }
      }

      Spacer(Modifier.height(18.dp))

      // Signature Frosted Pill Transport Controls (Video 00:13 & 00:17)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
      ) {
        IconButton(onClick = onToggleShuffle) {
          Icon(
            Icons.Rounded.Shuffle,
            contentDescription = "Shuffle",
            tint = if (shuffleEnabled) Color.White else Color.White.copy(alpha = 0.42f)
          )
        }
        IconButton(onClick = onPrevious, modifier = Modifier.size(52.dp)) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(32.dp))
        }
        Surface(
          onClick = onPlayPause,
          shape = RoundedCornerShape(22.dp),
          color = Color.White.copy(alpha = 0.24f),
          border = BorderStroke(1.2.dp, Color.White.copy(alpha = 0.34f)),
          modifier = Modifier
            .width(86.dp)
            .height(56.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color.White,
              modifier = Modifier.size(34.dp)
            )
          }
        }
        IconButton(onClick = onNext, modifier = Modifier.size(52.dp)) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(32.dp))
        }
        IconButton(onClick = onToggleRepeat) {
          Icon(
            if (repeatEnabled) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = "Repeat",
            tint = if (repeatEnabled) Color.White else Color.White.copy(alpha = 0.42f)
          )
        }
      }

      Spacer(Modifier.height(12.dp))
    }
  }
}

/**
 * 4. TRUE SIDEWAYS / LANDSCAPE STUDIO PLAYER ("TURN IT SIDEWAYS" — Video 00:18–00:21)
 * 3-Column Widescreen Studio Card:
 *  - Left: Framed Cover Art + Track Title/Artist + Scrubber
 *  - Center: Full-height Auto-Scrolling Glowing / Pop-Sticker Lyrics
 *  - Right: Vertical Tactile Transport Rail (Prev | Play/Pause | Next | Like | Exit Sideways)
 */
@Composable
fun SidewaysLandscapeStudioPlayer(
  song: Song,
  isPlaying: Boolean,
  currentPositionMs: Long,
  durationMs: Long,
  lyricsResult: LyricsResult?,
  lyricOffsetMs: Long,
  skin: AurixPlayerSkin,
  c1: Color,
  c2: Color,
  reducedMotion: Boolean,
  onPlayPause: () -> Unit,
  onNext: () -> Unit,
  onPrevious: () -> Unit,
  onSeek: (Long) -> Unit,
  onFavorite: () -> Unit,
  onLineClick: (Long) -> Unit,
  onRetryLyrics: () -> Unit,
  onOpenSkinPicker: () -> Unit,
  onExitSideways: () -> Unit,
  onClose: () -> Unit,
  lyricsAnimationStyle: LyricsAnimationStyle = LyricsAnimationStyle.SLIDE_UP,
  khmerTranslationState: com.example.viewmodel.LyricsKhmerTranslationState = com.example.viewmodel.LyricsKhmerTranslationState(),
  onToggleKhmerTranslation: () -> Unit = {},
  onRetryKhmerTranslation: () -> Unit = {}
) {
  val isPop = skin == AurixPlayerSkin.POP
  val safeDuration = durationMs.coerceAtLeast(1L)
  val progress = (currentPositionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
  val bgBrush = if (isPop) {
    Brush.horizontalGradient(listOf(PopCreamCard, PopLilacBg))
  } else {
    Brush.horizontalGradient(
      listOf(
        lerp(c1, Color(0xFF07080C), 0.72f),
        lerp(c2, Color(0xFF0A0C12), 0.80f)
      )
    )
  }
  val primaryText = if (isPop) PopInk else Color.White
  val secondaryText = if (isPop) PopSubText else Color.White.copy(alpha = 0.70f)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(bgBrush)
      .testTag("np_sideways_studio_root")
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 18.dp, vertical = 14.dp),
      horizontalArrangement = Arrangement.spacedBy(18.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      // LEFT PANE: Framed Album Art + Track Info + Scrubber
      Column(
        modifier = Modifier
          .weight(0.36f)
          .fillMaxHeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
      ) {
        val artShape = when (skin) {
          AurixPlayerSkin.ARC, AurixPlayerSkin.VINYL -> CircleShape
          AurixPlayerSkin.POP -> RoundedCornerShape(22.dp)
          AurixPlayerSkin.EDITORIAL -> RoundedCornerShape(6.dp)
          else -> RoundedCornerShape(20.dp)
        }
        Box(
          modifier = Modifier
            .fillMaxWidth(0.86f)
            .aspectRatio(1f)
            .then(
              if (isPop) {
                Modifier
                  .neoBrutalistShadow(cornerRadius = 22.dp, offsetX = 5.dp, offsetY = 5.dp, shadowColor = PopInk)
                  .clip(artShape)
                  .border(2.2.dp, PopInk, artShape)
              } else {
                Modifier
                  .clip(artShape)
                  .border(1.2.dp, Color.White.copy(alpha = 0.20f), artShape)
              }
            )
        ) {
          AsyncImage(
            model = song.artworkUrl,
            contentDescription = song.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
          )
        }

        Spacer(Modifier.height(12.dp))

        Text(
          text = song.title,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Black),
          color = primaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )
        Text(
          text = song.artist,
          style = MaterialTheme.typography.labelMedium,
          color = secondaryText,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(6.dp))

        Slider(
          value = progress,
          onValueChange = { frac -> onSeek((frac * safeDuration).roundToLong()) },
          colors = SliderDefaults.colors(
            thumbColor = if (isPop) PopInk else Color.White,
            activeTrackColor = if (isPop) PopInk else Color.White,
            inactiveTrackColor = primaryText.copy(alpha = 0.18f)
          ),
          modifier = Modifier.fillMaxWidth()
        )
      }

      // CENTER PANE: Full-Height Glowing / Pop-Sticker Synced Lyrics
      Box(
        modifier = Modifier
          .weight(0.50f)
          .fillMaxHeight()
          .then(
            if (isPop) {
              Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(PopCreamCard.copy(alpha = 0.85f))
                .border(2.dp, PopInk, RoundedCornerShape(22.dp))
                .padding(horizontal = 12.dp)
            } else {
              Modifier
                .clip(RoundedCornerShape(22.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(22.dp))
                .padding(horizontal = 14.dp)
            }
          )
      ) {
        GlowingSyncedLyricsPane(
          lyricsResult = lyricsResult,
          currentPositionMs = currentPositionMs,
          lyricOffsetMs = lyricOffsetMs,
          skin = skin,
          glowColor = if (isPop) PopLime else lerp(c1, Color.White, 0.35f),
          reducedMotion = reducedMotion,
          onLineClick = onLineClick,
          onRetryLyrics = onRetryLyrics,
          lyricsAnimationStyle = lyricsAnimationStyle,
          khmerTranslationState = khmerTranslationState,
          onToggleKhmerTranslation = onToggleKhmerTranslation,
          onRetryKhmerTranslation = onRetryKhmerTranslation,
          compactMode = true
        )
      }

      // RIGHT PANE: Vertical Tactile Transport Rail (Video 00:19–00:21)
      Column(
        modifier = Modifier
          .width(64.dp)
          .fillMaxHeight()
          .then(
            if (isPop) {
              Modifier
                .neoBrutalistShadow(cornerRadius = 22.dp, offsetX = 4.dp, offsetY = 4.dp, shadowColor = PopInk)
                .clip(RoundedCornerShape(22.dp))
                .background(PopCreamCard)
                .border(2.dp, PopInk, RoundedCornerShape(22.dp))
            } else {
              Modifier
                .clip(RoundedCornerShape(24.dp))
                .background(Color.White.copy(alpha = 0.10f))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(24.dp))
            }
          )
          .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(onClick = onExitSideways, modifier = Modifier.testTag("np_sideways_exit_button")) {
          Icon(Icons.Rounded.ScreenRotation, contentDescription = "Portrait Mode", tint = primaryText)
        }
        IconButton(onClick = onOpenSkinPicker) {
          Icon(Icons.Rounded.Palette, contentDescription = "Player Skin", tint = primaryText)
        }
        IconButton(onClick = onPrevious) {
          Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = primaryText, modifier = Modifier.size(28.dp))
        }
        Surface(
          onClick = onPlayPause,
          shape = RoundedCornerShape(16.dp),
          color = if (isPop) PopInk else Color.White,
          modifier = Modifier.size(48.dp)
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = if (isPop) PopLime else Color(0xFF0A0C12),
              modifier = Modifier.size(28.dp)
            )
          }
        }
        IconButton(onClick = onNext) {
          Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = primaryText, modifier = Modifier.size(28.dp))
        }
        IconButton(onClick = onFavorite) {
          Icon(
            imageVector = if (song.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            contentDescription = "Favorite",
            tint = if (song.isFavorite) HeartRed else primaryText
          )
        }
        IconButton(onClick = onClose) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = primaryText)
        }
      }
    }
  }
}

@Composable
private fun DarkSkinTopHeaderBar(
  showLyrics: Boolean,
  onToggleLyrics: (Boolean) -> Unit,
  onOpenSkinPicker: () -> Unit,
  onToggleSideways: () -> Unit,
  onClose: () -> Unit
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    IconButton(
      onClick = onClose,
      modifier = Modifier
        .minimumInteractiveComponentSize()
        .size(42.dp)
        .clip(CircleShape)
        .background(Color.Black.copy(alpha = 0.28f))
        .testTag("np_close_button")
    ) {
      Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White)
    }

    Surface(
      shape = CircleShape,
      color = Color.Black.copy(alpha = 0.30f),
      border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f))
    ) {
      Row(modifier = Modifier.padding(3.dp)) {
        listOf(false to "Player", true to "Lyrics").forEach { (isLyricsTab, label) ->
          val selected = showLyrics == isLyricsTab
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(if (selected) Color.White.copy(alpha = 0.26f) else Color.Transparent)
              .clickable { onToggleLyrics(isLyricsTab) }
              .padding(horizontal = 16.dp, vertical = 7.dp)
          ) {
            Text(
              text = label,
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
              color = if (selected) Color.White else Color.White.copy(alpha = 0.70f)
            )
          }
        }
      }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
      IconButton(
        onClick = onToggleSideways,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(42.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.28f))
          .testTag("np_sideways_toggle_button")
      ) {
        Icon(Icons.Rounded.ScreenRotation, contentDescription = "Sideways Mode", tint = Color.White, modifier = Modifier.size(20.dp))
      }
      IconButton(
        onClick = onOpenSkinPicker,
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .size(42.dp)
          .clip(CircleShape)
          .background(Color.Black.copy(alpha = 0.28f))
          .testTag("np_skin_picker_button")
      ) {
        Icon(Icons.Rounded.Palette, contentDescription = "Pick Player Skin", tint = Color.White, modifier = Modifier.size(20.dp))
      }
    }
  }
}

/**
 * Clean 2×4 Visual Theme & Player Skin Picker Bottom Sheet ("Player Themes · 8 Styles").
 * Features smooth spring card physics, edge-to-edge live miniature art previews, and uncluttered labels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerSkinPickerBottomSheet(
  currentSkin: AurixPlayerSkin,
  darkTheme: Boolean,
  onSelectSkin: (AurixPlayerSkin) -> Unit,
  onApplyFullTheme: ((AurixPlayerSkin) -> Unit)? = null,
  onDismiss: () -> Unit
) {
  var syncAppTheme by remember { mutableStateOf(onApplyFullTheme != null) }
  val accent = MaterialTheme.colorScheme.primary
  val haptic = LocalHapticFeedback.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val revealEase = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
  val revealAnim = remember { Animatable(0f) }

  LaunchedEffect(Unit) {
    revealAnim.animateTo(
      targetValue = 1f,
      animationSpec = tween(durationMillis = 360, easing = revealEase)
    )
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (darkTheme) Color(0xFF0C1018) else Color(0xFFF6F7FB),
    contentColor = if (darkTheme) Color.White else PopInk,
    dragHandle = {
      Box(
        modifier = Modifier
          .padding(top = 12.dp, bottom = 6.dp)
          .width(38.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(
            if (darkTheme) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.18f)
          )
      )
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp)
        .padding(top = 4.dp, bottom = 26.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Minimal, crisp header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Text(
            text = "Player Themes",
            style = MaterialTheme.typography.titleLarge.copy(
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = (-0.3).sp
            )
          )
          Text(
            text = "Ambient album glow syncs across player & widgets",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Surface(
          shape = CircleShape,
          color = accent.copy(alpha = 0.14f)
        ) {
          Text(
            text = "${AurixPlayerSkin.entries.size} styles",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
          )
        }
      }

      // Streamlined Sync Toggle Pill
      if (onApplyFullTheme != null) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = if (darkTheme) Color.White.copy(alpha = 0.055f) else Color.White,
          border = BorderStroke(
            width = 0.8.dp,
            color = if (syncAppTheme) accent.copy(alpha = 0.35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
          ),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clickable {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                syncAppTheme = !syncAppTheme
              }
              .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(
              modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
              verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
              Text(
                text = "Sync full app theme",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
              )
              Text(
                text = "Match app dark/light surface & widget accent",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
              )
            }
            Switch(
              checked = syncAppTheme,
              onCheckedChange = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                syncAppTheme = it
              },
              modifier = Modifier.testTag("skin_picker_sync_theme_toggle")
            )
          }
        }
      }

      // Organized 2-column gallery: Video-Capable MP4 Themes vs Studio Collection vs Classic & Lyric Collection
      val videoSkins = remember {
        listOf(
          AurixPlayerSkin.CINEMATIC_BLUE,
          AurixPlayerSkin.EDITORIAL,
          AurixPlayerSkin.THEATER_CINEMA,
          AurixPlayerSkin.REELS_VERTICAL
        )
      }
      val studioSkins = remember {
        listOf(
          AurixPlayerSkin.NOIR_POSTER,
          AurixPlayerSkin.LIQUID_GLASS,
          AurixPlayerSkin.CASSETTE,
          AurixPlayerSkin.SWISS_EDITORIAL
        )
      }
      val classicSkins = remember {
        AurixPlayerSkin.entries.filterNot { it in studioSkins || it in videoSkins }
      }
      val sections = listOf(
        "Video-Capable Themes (MP4)" to videoSkins,
        "Studio Collection" to studioSkins,
        "Classic & Lyric Collection" to classicSkins
      )
      var runningRowIdx = 0
      sections.forEach { (sectionTitle, sectionSkins) ->
        Text(
          text = sectionTitle,
          style = MaterialTheme.typography.labelLarge.copy(
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
          ),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(top = if (runningRowIdx == 0) 2.dp else 6.dp)
        )
        sectionSkins.chunked(2).forEach { rowSkins ->
          val rowIdx = runningRowIdx++
          val rowProgress = ((revealAnim.value * 1.35f) - rowIdx * 0.08f).coerceIn(0f, 1f)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .graphicsLayer {
                alpha = rowProgress
                translationY = (1f - rowProgress) * 14.dp.toPx()
              },
            horizontalArrangement = Arrangement.spacedBy(12.dp)
          ) {
            rowSkins.forEach { skin ->
              val selected = skin == currentSkin
              PlayerSkinPreviewCard(
                skin = skin,
                selected = selected,
                darkTheme = darkTheme,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (syncAppTheme && onApplyFullTheme != null) {
                    onApplyFullTheme(skin)
                  } else {
                    onSelectSkin(skin)
                  }
                  onDismiss()
                },
                modifier = Modifier
                  .weight(1f)
                  .testTag("skin_card_${skin.id}")
              )
            }
            if (rowSkins.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlayerSkinPreviewCard(
  skin: AurixPlayerSkin,
  selected: Boolean,
  darkTheme: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val accent = MaterialTheme.colorScheme.primary
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val cardScale by animateFloatAsState(
    targetValue = if (isPressed) 0.965f else 1f,
    animationSpec = spring(
      dampingRatio = 0.70f,
      stiffness = Spring.StiffnessMedium
    ),
    label = "skin_card_press_${skin.id}"
  )
  val borderColor by animateColorAsState(
    targetValue = if (selected) accent else if (darkTheme) {
      Color.White.copy(alpha = 0.10f)
    } else {
      Color.Black.copy(alpha = 0.08f)
    },
    animationSpec = tween(240),
    label = "skin_card_border_${skin.id}"
  )
  val cardSurfaceColor by animateColorAsState(
    targetValue = when {
      selected && darkTheme -> lerp(Color(0xFF141A26), accent, 0.08f)
      selected && !darkTheme -> lerp(Color.White, accent, 0.05f)
      darkTheme -> Color(0xFF141925)
      else -> Color.White
    },
    animationSpec = tween(240),
    label = "skin_card_bg_${skin.id}"
  )
  val cardShape = RoundedCornerShape(22.dp)

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = cardScale
        scaleY = cardScale
      }
      .then(
        if (selected) {
          Modifier.shadow(
            elevation = 12.dp,
            shape = cardShape,
            ambientColor = accent.copy(alpha = 0.35f),
            spotColor = accent.copy(alpha = 0.25f)
          )
        } else {
          Modifier
        }
      )
      .clip(cardShape)
      .background(cardSurfaceColor)
      .border(
        width = if (selected) 1.6.dp else 0.8.dp,
        color = borderColor,
        shape = cardShape
      )
      .clickable(
        interactionSource = interactionSource,
        indication = null,
        onClick = onClick
      )
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Full-bleed edge-to-edge artistic preview canvas (no inner double-box padding)
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(92.dp)
          .background(
            when (skin) {
              AurixPlayerSkin.NOIR_POSTER -> Brush.verticalGradient(listOf(Color(0xFF151518), Color(0xFF070709)))
              AurixPlayerSkin.LIQUID_GLASS -> Brush.linearGradient(listOf(Color(0xFF2B1C54), Color(0xFF0B273A), Color(0xFF180B24)))
              AurixPlayerSkin.CASSETTE -> Brush.verticalGradient(listOf(Color(0xFFF6EFE2), Color(0xFFE7DEC9)))
              AurixPlayerSkin.SWISS_EDITORIAL -> Brush.verticalGradient(listOf(Color(0xFFF2EFE8), Color(0xFFE8E3D8)))
              AurixPlayerSkin.POP -> Brush.verticalGradient(listOf(PopLilacBg, PopCreamCard))
              AurixPlayerSkin.IMMERSIVE -> Brush.verticalGradient(listOf(Color(0xFF6B2D86), Color(0xFF140D20)))
              AurixPlayerSkin.ARC -> Brush.verticalGradient(listOf(Color(0xFF1E523D), Color(0xFF0A1612)))
              AurixPlayerSkin.CLASSIC -> Brush.verticalGradient(listOf(Color(0xFF20345D), Color(0xFF0A101E)))
              AurixPlayerSkin.VINYL -> Brush.verticalGradient(listOf(Color(0xFF3A2715), Color(0xFF110E0B)))
              AurixPlayerSkin.EDITORIAL -> Brush.verticalGradient(listOf(Color(0xFF22252E), Color(0xFF0A0B0E)))
              AurixPlayerSkin.RADIAL -> Brush.verticalGradient(listOf(Color(0xFF0D1420), Color(0xFF020305)))
              AurixPlayerSkin.CINEMATIC_BLUE -> Brush.verticalGradient(listOf(Color(0xFF6483C9), Color(0xFF0B1630)))
              AurixPlayerSkin.THEATER_CINEMA -> Brush.verticalGradient(listOf(Color(0xFF0E1729), Color(0xFF04060B)))
              AurixPlayerSkin.REELS_VERTICAL -> Brush.linearGradient(listOf(Color(0xFF5B1B3B), Color(0xFF1A0F2E), Color(0xFF08080D)))
            }
          )
          .padding(horizontal = 12.dp, vertical = 10.dp)
      ) {
        when (skin) {
          AurixPlayerSkin.NOIR_POSTER -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(34.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Brush.verticalGradient(listOf(Color(0xFF333339), Color(0xFF111115))))
                  .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(6.dp))
              ) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .align(Alignment.TopCenter)
                    .graphicsLayer { rotationZ = -2f }
                    .background(Color(0xFFFF3B2F))
                )
              }
              Canvas(modifier = Modifier.fillMaxWidth().height(16.dp)) {
                val count = 18
                val slot = size.width / count
                for (i in 0 until count) {
                  val amp = 0.35f + ((i * 37) % 10) * 0.06f
                  val h = size.height * amp
                  drawLine(
                    color = if (i < 9) Color(0xFFFF3B2F) else Color.White.copy(alpha = 0.28f),
                    start = Offset(i * slot + slot * 0.5f, size.height * 0.5f - h * 0.5f),
                    end = Offset(i * slot + slot * 0.5f, size.height * 0.5f + h * 0.5f),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round
                  )
                }
              }
              Box(
                modifier = Modifier
                  .size(16.dp)
                  .align(Alignment.CenterHorizontally)
                  .clip(CircleShape)
                  .background(Color.White)
                  .border(2.dp, Color(0xFFFF3B2F), CircleShape)
              )
            }
          }
          AurixPlayerSkin.LIQUID_GLASS -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(36.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(Brush.linearGradient(listOf(Color(0xFF7C5CFF), Color(0xFF19C3FF), Color(0xFFFF5FA2))))
                  .border(1.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
              )
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.84f)
                  .height(10.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.16f))
                  .border(0.6.dp, Color.White.copy(alpha = 0.28f), CircleShape)
              )
              Box(
                modifier = Modifier
                  .size(15.dp)
                  .clip(CircleShape)
                  .background(Brush.linearGradient(listOf(Color.White, Color(0xFF8BE5FF))))
              )
            }
          }
          AurixPlayerSkin.CASSETTE -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(38.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Color(0xFF211E1B))
                  .padding(horizontal = 8.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFF6EFE2)).border(2.dp, Color(0xFFD9481F), CircleShape))
                  Box(Modifier.size(14.dp).clip(CircleShape).background(Color(0xFFF6EFE2)).border(2.dp, Color(0xFFD9481F), CircleShape))
                }
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.88f)
                  .height(11.dp)
                  .clip(RoundedCornerShape(3.dp))
                  .background(Color(0xFF132619))
              )
              Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(4) { idx ->
                  Box(
                    Modifier
                      .width(14.dp)
                      .height(10.dp)
                      .clip(RoundedCornerShape(2.dp))
                      .background(if (idx == 1) Color(0xFFD9481F) else Color(0xFF1F1C18))
                  )
                }
              }
            }
          }
          AurixPlayerSkin.SWISS_EDITORIAL -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(Modifier.width(42.dp).height(16.dp).background(Color(0xFF0D0D0D)))
                Box(Modifier.width(18.dp).height(16.dp).background(Color(0xFFFF3D00)))
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(Modifier.size(28.dp).background(Color(0xFF3A3A3A)).border(1.dp, Color(0xFF0D0D0D)))
                Box(Modifier.width(3.dp).height(26.dp).background(Color(0xFFFF3D00)))
              }
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(12.dp)
                  .border(1.dp, Color(0xFF0D0D0D))
              ) {
                Box(Modifier.weight(1f).fillMaxHeight())
                Box(Modifier.weight(1.2f).fillMaxHeight().background(Color(0xFF0D0D0D)))
                Box(Modifier.weight(1f).fillMaxHeight())
              }
            }
          }
          AurixPlayerSkin.POP -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .neoBrutalistShadow(cornerRadius = 9.dp, offsetX = 2.5.dp, offsetY = 2.5.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(Color(0xFFFFA6C9))
                  .border(1.5.dp, PopInk, RoundedCornerShape(9.dp))
              )
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.86f)
                  .height(19.dp)
                  .neoBrutalistShadow(cornerRadius = 7.dp, offsetX = 2.dp, offsetY = 2.dp)
                  .clip(RoundedCornerShape(7.dp))
                  .background(PopLime)
                  .border(1.5.dp, PopInk, RoundedCornerShape(7.dp))
              )
            }
          }
          AurixPlayerSkin.IMMERSIVE -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(42.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(Brush.horizontalGradient(listOf(Color(0xFFC85AE0), Color(0xFF5E3CE8))))
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
              ) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
                Box(Modifier.size(18.dp).clip(CircleShape).background(Color.White))
                Box(Modifier.size(8.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
              }
            }
          }
          AurixPlayerSkin.ARC -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .clip(CircleShape)
                  .background(Brush.radialGradient(listOf(Color(0xFF52E5A8), Color(0xFF174534))))
                  .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
              )
              Box(
                modifier = Modifier
                  .width(52.dp)
                  .height(16.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.28f))
              )
            }
          }
          AurixPlayerSkin.CLASSIC -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(38.dp)
                  .clip(RoundedCornerShape(11.dp))
                  .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1))))
              )
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.90f)
                  .height(20.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.16f))
                  .border(0.6.dp, Color.White.copy(alpha = 0.22f), CircleShape)
              )
            }
          }
          AurixPlayerSkin.VINYL -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(contentAlignment = Alignment.Center, modifier = Modifier.height(44.dp)) {
                Box(
                  modifier = Modifier
                    .offset(x = 12.dp)
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF151519))
                    .border(1.dp, Color(0xFFF5B942).copy(alpha = 0.60f), CircleShape),
                  contentAlignment = Alignment.Center
                ) {
                  Box(Modifier.size(12.dp).clip(CircleShape).background(Color(0xFFF5B942)))
                }
                Box(
                  modifier = Modifier
                    .offset(x = (-10).dp)
                    .size(38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFE08E3B), Color(0xFF6B3A1E))))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(8.dp))
                )
              }
              Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFFF5B942)))
            }
          }
          AurixPlayerSkin.EDITORIAL -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              Box(
                modifier = Modifier
                  .size(40.dp)
                  .align(Alignment.CenterHorizontally)
                  .clip(RoundedCornerShape(5.dp))
                  .background(Color(0xFF23262F))
                  .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(5.dp))
              )
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(Color.White.copy(alpha = 0.85f))
                )
                Box(
                  modifier = Modifier
                    .width(28.dp)
                    .height(10.dp)
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Color.White)
                )
              }
            }
          }
          AurixPlayerSkin.RADIAL -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .size(32.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(
                    Brush.linearGradient(listOf(Color(0xFF63D2FF), Color(0xFF3B82F6)))
                  )
                  .border(0.8.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(9.dp))
              )
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(11.dp)
              ) {
                val ticks = 15
                val cx = size.width * 0.5f
                val r = size.width * 0.72f
                val cy = 2.dp.toPx() - r
                for (i in 0 until ticks) {
                  val frac = i.toFloat() / (ticks - 1).toFloat()
                  val theta = -0.45f + 0.90f * frac
                  val dx = sin(theta)
                  val dy = cos(theta)
                  val len = if (i in 6..8) 5.5.dp.toPx() else 3.dp.toPx()
                  val start = Offset(cx + dx * r, cy + dy * r)
                  val end = Offset(cx + dx * (r + len), cy + dy * (r + len))
                  drawLine(
                    color = if (i <= 7) Color(0xFF63D2FF) else Color.White.copy(alpha = 0.26f),
                    start = start,
                    end = end,
                    strokeWidth = 1.3.dp.toPx(),
                    cap = StrokeCap.Round
                  )
                }
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.78f)
                  .height(9.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.14f))
              )
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(Color.White)
                  .border(1.5.dp, Color(0xFF63D2FF), CircleShape)
              )
            }
          }
          AurixPlayerSkin.CINEMATIC_BLUE -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween
            ) {
              // Top curved cinema frame
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(26.dp)
                  .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 6.dp, topStart = 7.dp, topEnd = 7.dp))
                  .background(
                    Brush.linearGradient(
                      listOf(Color(0xFFA9C0FF), Color(0xFF5673B3), Color(0xFF283D6D))
                    )
                  )
                  .border(
                    width = 0.7.dp,
                    brush = Brush.verticalGradient(
                      listOf(Color.Transparent, Color.White.copy(alpha = 0.42f))
                    ),
                    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 6.dp, topStart = 7.dp, topEnd = 7.dp)
                  )
              )
              // Concentric radial ticks
              Canvas(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(9.dp)
              ) {
                val count = 11
                for (i in 0 until count) {
                  val x = size.width * (i.toFloat() / (count - 1).toFloat())
                  val yTop = (1f - i.toFloat() / count.toFloat()) * 3.5.dp.toPx()
                  val len = if (i % 5 == 0) 5.5.dp.toPx() else 3.dp.toPx()
                  drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(x, yTop),
                    end = Offset(x, yTop + len),
                    strokeWidth = 1.1.dp.toPx(),
                    cap = StrokeCap.Round
                  )
                }
              }
              // Full-width lyric line + Clean Horizontal Frosted Glass Control Dock
              Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Box(
                  modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(4.5.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                )
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .border(0.5.dp, Color.White.copy(alpha = 0.24f), CircleShape)
                    .padding(horizontal = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
                  Box(Modifier.size(9.dp).clip(CircleShape).background(Color.White))
                  Box(Modifier.size(4.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.55f)))
                }
              }
            }
          }
          AurixPlayerSkin.THEATER_CINEMA -> {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.SpaceBetween,
              horizontalAlignment = Alignment.CenterHorizontally
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .height(34.dp)
                  .clip(RoundedCornerShape(6.dp))
                  .background(Brush.linearGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0F172A))))
                  .border(0.8.dp, Color(0xFF60A5FA).copy(alpha = 0.60f), RoundedCornerShape(6.dp)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = Icons.Rounded.PlayArrow,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(16.dp)
                )
              }
              Box(
                modifier = Modifier
                  .fillMaxWidth(0.76f)
                  .height(8.dp)
                  .clip(CircleShape)
                  .background(Color.White.copy(alpha = 0.16f))
              )
              Box(
                modifier = Modifier
                  .size(15.dp)
                  .clip(CircleShape)
                  .background(Color.White)
              )
            }
          }
          AurixPlayerSkin.REELS_VERTICAL -> {
            Box(modifier = Modifier.fillMaxSize()) {
              Box(
                modifier = Modifier
                  .width(34.dp)
                  .fillMaxHeight()
                  .align(Alignment.Center)
                  .clip(RoundedCornerShape(7.dp))
                  .background(Brush.verticalGradient(listOf(Color(0xFFFF4D6D), Color(0xFF6D28D9))))
                  .border(0.8.dp, Color.White.copy(alpha = 0.45f), RoundedCornerShape(7.dp))
              )
              Column(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(end = 2.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFFFF4D6D)))
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.78f)))
                Box(Modifier.size(6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.56f)))
              }
            }
          }
        }

        // Subtle style tag + MP4 indicator at top-left
        Row(
          modifier = Modifier.align(Alignment.TopStart),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(
                if (skin == AurixPlayerSkin.POP) PopInk.copy(alpha = 0.85f)
                else Color.Black.copy(alpha = 0.36f)
              )
              .padding(horizontal = 6.dp, vertical = 2.dp)
          ) {
            Text(
              text = skin.badge,
              style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp
              ),
              color = if (skin == AurixPlayerSkin.POP) PopLime else Color.White.copy(alpha = 0.92f)
            )
          }
          if (skin.supportsVideo) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(Color(0xFF0EA5E9).copy(alpha = 0.85f))
                .padding(horizontal = 5.dp, vertical = 2.dp)
            ) {
              Text(
                text = "VIDEO",
                style = MaterialTheme.typography.labelSmall.copy(
                  fontSize = 7.5.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.4.sp
                ),
                color = Color.White
              )
            }
          }
        }

        // Smooth animated checkmark badge on active selection
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
          androidx.compose.animation.AnimatedVisibility(
            visible = selected,
            enter = scaleIn(
              animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium)
            ) + fadeIn(tween(180)),
            exit = scaleOut(tween(120)) + fadeOut(tween(120))
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(accent)
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = Color.White,
                modifier = Modifier.size(13.dp)
              )
            }
          }
        }
      }

      // Clean uncluttered footer (Title + 1-line descriptor + subtle capability dot)
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
      ) {
        Text(
          text = skin.title,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
          Box(
            modifier = Modifier
              .size(5.dp)
              .clip(CircleShape)
              .background(
                if (skin.supportsDynamicBg) accent else Color(0xFFF59E0B)
              )
          )
          Text(
            text = skin.glowSupportBadge,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

private fun formatSkinTimeMs(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return "%d:%02d".format(min, sec)
}
