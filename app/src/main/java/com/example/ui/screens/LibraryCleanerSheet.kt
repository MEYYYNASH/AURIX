package com.example.ui.screens

import com.example.ui.motion.aurixSpringSheetEntrance
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.LibraryCleanerEngine
import com.example.data.LibraryScanReport
import com.example.model.Song

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryCleanerSheet(
  localSongs: List<Song>,
  autoCleanEnabled: Boolean,
  accentColor: Color,
  onToggleAutoClean: (Boolean) -> Unit,
  onRunCleanNow: (LibraryScanReport) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val surfaceColor = MaterialTheme.colorScheme.surface
  val bgColor = MaterialTheme.colorScheme.background
  val isDark = surfaceColor.luminance() < 0.5f
  val isAmoled = isDark && bgColor == Color.Black
  val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

  val sheetFill = when {
    isAmoled -> Color(0xFF070A12)
    isDark -> Color(0xFF0B101B)
    else -> surfaceColor.copy(alpha = 0.98f)
  }
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
  val secondaryText = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
  val cardBg = if (isDark) Color.White.copy(alpha = 0.07f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
  val cardBorder = if (isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
  val topBorderBrush = Brush.verticalGradient(
    if (isDark) {
      listOf(Color.White.copy(alpha = 0.25f), Color.White.copy(alpha = 0.05f))
    } else {
      listOf(Color.White.copy(alpha = 0.95f), Color.Black.copy(alpha = 0.08f))
    }
  )

  val greenTint = if (isDark) Color(0xFF4ADE80) else Color(0xFF15803D)
  val greenAccent = if (isDark) Color(0xFF22C55E) else Color(0xFF16A34A)
  val amberAccent = if (isDark) Color(0xFFF59E0B) else Color(0xFFD97706)
  val redAccent = if (isDark) Color(0xFFEF4444) else Color(0xFFDC2626)

  val report = remember(localSongs) {
    LibraryCleanerEngine.scanLibrary(localSongs)
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = sheetShape,
    containerColor = Color.Transparent,
    contentColor = primaryText,
    scrimColor = Color.Black.copy(alpha = if (isDark) 0.62f else 0.42f),
    tonalElevation = 0.dp,
    dragHandle = null
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance()
        .clip(sheetShape)
        .background(sheetFill)
        .background(
          Brush.radialGradient(
            colors = listOf(accentColor.copy(alpha = if (isDark) 0.22f else 0.10f), Color.Transparent),
            radius = 750f
          )
        )
        .border(1.dp, topBorderBrush, sheetShape)
        .testTag("library_cleaner_sheet")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(top = 12.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // Drag Handle
        Box(
          modifier = Modifier
            .align(Alignment.CenterHorizontally)
            .width(38.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(secondaryText.copy(alpha = 0.42f))
        )

        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(id = R.string.library_cleaner_title),
              style = MaterialTheme.typography.titleMedium.copy(
                fontSize = 19.sp,
                fontWeight = FontWeight.ExtraBold
              ),
              color = primaryText
            )
            Text(
              text = stringResource(id = R.string.library_cleaner_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = secondaryText
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .testTag("library_cleaner_close_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(id = R.string.cd_close_sheet),
              tint = secondaryText
            )
          }
        }

        // 3 Metric Stat Cards
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          CleanerStatTile(
            icon = Icons.Rounded.ContentCopy,
            value = report.duplicateTracks.size.toString(),
            label = stringResource(id = R.string.library_cleaner_duplicates_label),
            accent = if (report.duplicateTracks.isNotEmpty()) amberAccent else accentColor,
            isDark = isDark,
            modifier = Modifier.weight(1f)
          )
          CleanerStatTile(
            icon = Icons.Rounded.BrokenImage,
            value = report.missingFileTracks.size.toString(),
            label = stringResource(id = R.string.library_cleaner_missing_label),
            accent = if (report.missingFileTracks.isNotEmpty()) redAccent else accentColor,
            isDark = isDark,
            modifier = Modifier.weight(1f)
          )
          CleanerStatTile(
            icon = Icons.Rounded.Storage,
            value = report.reclaimableMbFormatted,
            label = stringResource(id = R.string.library_cleaner_reclaim_label),
            accent = greenAccent,
            isDark = isDark,
            modifier = Modifier.weight(1f)
          )
        }

        // Auto-Clean on Startup Switch Card
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = cardBg,
          border = BorderStroke(1.dp, cardBorder),
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = stringResource(id = R.string.library_cleaner_auto_title),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = primaryText
              )
              Text(
                text = stringResource(id = R.string.library_cleaner_auto_sub),
                style = MaterialTheme.typography.labelSmall,
                color = secondaryText
              )
            }
            Switch(
              checked = autoCleanEnabled,
              onCheckedChange = onToggleAutoClean,
              modifier = Modifier.testTag("library_cleaner_auto_switch")
            )
          }
        }

        // Preview of Detected Issues or Spotless Banner
        if (!report.hasIssues) {
          Surface(
            shape = RoundedCornerShape(18.dp),
            color = greenAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
            border = BorderStroke(1.dp, greenAccent.copy(alpha = if (isDark) 0.48f else 0.36f)),
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
              Icon(
                imageVector = Icons.Rounded.Verified,
                contentDescription = null,
                tint = greenTint,
                modifier = Modifier.size(24.dp)
              )
              Text(
                text = stringResource(id = R.string.library_cleaner_all_clean),
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = primaryText
              )
            }
          }
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 200.dp)
              .clip(RoundedCornerShape(16.dp))
              .background(if (isDark) Color.White.copy(alpha = 0.05f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
              .border(1.dp, cardBorder, RoundedCornerShape(16.dp)),
            contentPadding = PaddingValues(vertical = 6.dp)
          ) {
            items(report.missingFileTracks, key = { "missing_${it.id}" }) { song ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.ErrorOutline,
                  contentDescription = null,
                  tint = redAccent,
                  modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${song.artist} · ${stringResource(id = R.string.library_cleaner_missing_label)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = redAccent.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
            items(report.duplicateTracks, key = { "dup_${it.id}" }) { song ->
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
              ) {
                Icon(
                  imageVector = Icons.Rounded.ContentCopy,
                  contentDescription = null,
                  tint = amberAccent,
                  modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                    color = primaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Text(
                    text = "${song.artist} · ${stringResource(id = R.string.library_cleaner_duplicates_label)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = amberAccent.copy(alpha = 0.90f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
              }
            }
          }
        }

        // Action Button
        val doneToastTemplate = stringResource(
          id = R.string.library_cleaner_done_toast,
          report.duplicateTracks.size,
          report.missingFileTracks.size
        )
        val onAccentText = if (accentColor.luminance() > 0.55f) Color(0xFF07101C) else Color.White
        Button(
          onClick = {
            if (report.hasIssues) {
              onRunCleanNow(report)
              Toast.makeText(context, doneToastTemplate, Toast.LENGTH_SHORT).show()
            } else {
              onDismiss()
            }
          },
          colors = ButtonDefaults.buttonColors(
            containerColor = if (report.hasIssues) {
              accentColor
            } else if (isDark) {
              Color.White.copy(alpha = 0.14f)
            } else {
              MaterialTheme.colorScheme.surfaceVariant
            },
            contentColor = if (report.hasIssues) onAccentText else primaryText
          ),
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 50.dp)
            .testTag("library_cleaner_clean_now_button")
        ) {
          Icon(
            imageVector = if (report.hasIssues) Icons.Rounded.CleaningServices else Icons.Rounded.CheckCircle,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = if (report.hasIssues) {
              stringResource(id = R.string.library_cleaner_clean_now, report.totalIssuesCount)
            } else {
              stringResource(id = R.string.library_cleaner_all_clean)
            },
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
      }
    }
  }
}

@Composable
private fun CleanerStatTile(
  icon: ImageVector,
  value: String,
  label: String,
  accent: Color,
  isDark: Boolean,
  modifier: Modifier = Modifier
) {
  val primaryText = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
  val secondaryText = if (isDark) Color.White.copy(alpha = 0.72f) else MaterialTheme.colorScheme.onSurfaceVariant
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = accent.copy(alpha = if (isDark) 0.12f else 0.09f),
    border = BorderStroke(1.dp, accent.copy(alpha = if (isDark) 0.42f else 0.30f)),
    modifier = modifier
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 10.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = accent,
        modifier = Modifier.size(20.dp)
      )
      Text(
        text = value,
        style = MaterialTheme.typography.titleMedium.copy(
          fontWeight = FontWeight.ExtraBold,
          fontSize = 17.sp
        ),
        color = primaryText,
        maxLines = 1
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
        color = secondaryText,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
  }
}
