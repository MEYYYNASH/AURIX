package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.recommendation.CustomSmartPlaylistRule
import com.example.ui.motion.aurixSpringSheetEntrance
import java.util.UUID

private val RULE_MOODS = listOf("Chill", "Energetic", "Focus", "Romantic")
private val RULE_GENRES = listOf("Pop", "Lo-fi", "Phonk", "R&B", "Hip-Hop", "Electronic", "Indie")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartRuleBuilderDialog(
  reducedMotion: Boolean = false,
  onSaveRule: (CustomSmartPlaylistRule) -> Unit,
  onDismiss: () -> Unit
) {
  var name by remember { mutableStateOf("") }
  var selectedMood by remember { mutableStateOf<String?>(null) }
  var selectedGenre by remember { mutableStateOf<String?>(null) }
  var bpmPreset by remember { mutableIntStateOf(0) } // 0=Any, 1=<95, 2=96..121, 3=122+
  var favoritesOnly by remember { mutableStateOf(false) }

  val canSave = name.isNotBlank() && (
    selectedMood != null || selectedGenre != null || bpmPreset != 0 || favoritesOnly
  )

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    dragHandle = null
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .aurixSpringSheetEntrance(reducedMotion = reducedMotion)
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 16.dp)
        .testTag("smart_rule_builder_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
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
            tint = MaterialTheme.colorScheme.primary
          )
          Column {
            Text(
              text = stringResource(id = R.string.smart_rule_dialog_title),
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Text(
              text = stringResource(id = R.string.smart_rule_dialog_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.minimumInteractiveComponentSize()
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(id = R.string.cd_close_sheet)
          )
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = { name = it },
        label = { Text(stringResource(id = R.string.smart_rule_name_label)) },
        placeholder = { Text(stringResource(id = R.string.smart_rule_name_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("smart_rule_name_input")
      )

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(id = R.string.smart_rule_mood_label),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          RULE_MOODS.forEach { mood ->
            FilterChip(
              selected = selectedMood == mood,
              onClick = { selectedMood = if (selectedMood == mood) null else mood },
              label = { Text(mood) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(id = R.string.smart_rule_genre_label),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          RULE_GENRES.forEach { genre ->
            FilterChip(
              selected = selectedGenre == genre,
              onClick = { selectedGenre = if (selectedGenre == genre) null else genre },
              label = { Text(genre) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = stringResource(id = R.string.smart_rule_bpm_label),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
        )
        val bpmOptions = listOf(
          0 to stringResource(id = R.string.smart_rule_bpm_any),
          1 to "<95 BPM",
          2 to "96–121 BPM",
          3 to "122+ BPM"
        )
        Row(
          modifier = Modifier.horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          bpmOptions.forEach { (idx, label) ->
            FilterChip(
              selected = bpmPreset == idx,
              onClick = { bpmPreset = idx },
              label = { Text(label) },
              modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            )
          }
        }
      }

      Surface(
        onClick = { favoritesOnly = !favoritesOnly },
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = stringResource(id = R.string.smart_rule_favorites_only),
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
          )
          Switch(checked = favoritesOnly, onCheckedChange = { favoritesOnly = it })
        }
      }

      Button(
        onClick = {
          val (minBpm, maxBpm) = when (bpmPreset) {
            1 -> 0 to 95
            2 -> 96 to 121
            3 -> 122 to 240
            else -> 0 to 240
          }
          onSaveRule(
            CustomSmartPlaylistRule(
              id = UUID.randomUUID().toString().take(8),
              name = name.trim(),
              moodFilter = selectedMood,
              genreFilter = selectedGenre,
              minBpm = minBpm,
              maxBpm = maxBpm,
              favoritesOnly = favoritesOnly
            )
          )
          onDismiss()
        },
        enabled = canSave,
        shape = CircleShape,
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minHeight = 48.dp)
          .testTag("smart_rule_save_button")
      ) {
        Text(
          text = stringResource(id = R.string.smart_rule_save_action),
          fontWeight = FontWeight.Bold
        )
      }
    }
  }
}
