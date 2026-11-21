package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.shape.CircleShape
import com.mkonieczki.valerionremote.ui.components.focusRing
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.MAX_VOLUME_PRESETS
import com.mkonieczki.valerionremote.net.PresetInput
import com.mkonieczki.valerionremote.net.parsePresetBoxes
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.PanelNoteBottomPadding
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote

// No receiver warning here: if the sound goes to a receiver, the first LEVEL press notices and says so.
private const val OFF_NOTE = "Adds a LEVEL key to the Remote tab that jumps between set volume levels. " +
    "Only for the projector's built-in speakers."
private const val ON_NOTE = "For the projector's built-in speakers only."
private const val LOUDNESS_WARNING =
    "Over 30 is fairly loud on the built-in speakers. 90–100 could potentially damage them over time."

/** The Settings tab's Volume presets box: the switch and, while on, the levels and Edit levels. */
@Composable
fun VolumePresetsPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    val colors = VMote.colors
    val enabled by viewModel.volumePresetsEnabled.collectAsState()
    val levels by viewModel.volumePresetLevels.collectAsState()
    var editing by rememberSaveable { mutableStateOf(false) }
    if (editing) {
        VolumePresetsSheet(
            levels = levels,
            onSave = { viewModel.saveVolumePresetLevels(it); editing = false },
            onDismiss = { editing = false },
        )
    }
    RecessedPanel(modifier = modifier, label = "Volume presets") {
        Column(Modifier.padding(bottom = PanelNoteBottomPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Preset levels", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = viewModel::setVolumePresetsEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                    modifier = Modifier.focusRing(CircleShape),
                )
            }
            if (enabled) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    levels.forEach { level ->
                        Text(
                            "$level",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.accent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.keyBottom)
                                .border(1.dp, colors.outlineVariant, RoundedCornerShape(10.dp))
                                .padding(vertical = 8.dp),
                        )
                    }
                    // Keep chips the same width whatever the count.
                    repeat(MAX_VOLUME_PRESETS - levels.size) { Spacer(Modifier.weight(1f)) }
                }
                RubberKey(
                    onClick = { editing = true },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text("Edit levels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                }
            }
            Text(if (enabled) ON_NOTE else OFF_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

/** Five number boxes; Save only while parsePresetBoxes accepts them. Swipe, back or Cancel discards. */
@Composable
private fun VolumePresetsSheet(levels: List<Int>, onSave: (List<Int>) -> Unit, onDismiss: () -> Unit) {
    val colors = VMote.colors
    var boxes by rememberSaveable {
        mutableStateOf(List(MAX_VOLUME_PRESETS) { i -> levels.getOrNull(i)?.toString() ?: "" })
    }
    val parsed = parsePresetBoxes(boxes)
    val save = { (parsed as? PresetInput.Valid)?.let { onSave(it.levels) } }
    SetupSheet(onDismiss = onDismiss) {
        SheetHeading("Volume levels", "Up to 5 levels, from 1 to 100. Leave a box empty to use fewer.")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            boxes.forEachIndexed { index, text ->
                RecessedTextField(
                    value = text,
                    // Digits only, at most three ("100").
                    onValueChange = { new -> boxes = boxes.toMutableList().also { it[index] = new.filter(Char::isDigit).take(3) } },
                    description = "Level ${index + 1}",
                    isError = (parsed as? PresetInput.Invalid)?.badBox == index,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    onDone = { save() },
                    centered = true,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        if (parsed is PresetInput.Invalid) ErrorText(parsed.message)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(colors.accent.copy(alpha = 0.12f))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(KeyIcons.Warning, contentDescription = null, tint = colors.accent, modifier = Modifier.size(18.dp))
            Text(LOUDNESS_WARNING, style = MaterialTheme.typography.bodySmall, color = colors.secondary)
        }
        Text(ON_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        SheetKeys(
            dismissLabel = "Cancel",
            onDismiss = onDismiss,
            confirmLabel = "Save",
            confirmEnabled = parsed is PresetInput.Valid,
            onConfirm = { save() },
        )
    }
}
