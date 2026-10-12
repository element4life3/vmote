package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.PictureGroup
import com.mkonieczki.valerionremote.net.SCENE_NAME_MAX
import com.mkonieczki.valerionremote.net.SCENE_SETTING_VALUES
import com.mkonieczki.valerionremote.net.Scene
import com.mkonieczki.valerionremote.net.aspectRatioName
import com.mkonieczki.valerionremote.net.editorModes
import com.mkonieczki.valerionremote.net.isGameMode
import com.mkonieczki.valerionremote.net.parameter
import com.mkonieczki.valerionremote.net.pictureModeLabel
import com.mkonieczki.valerionremote.net.sceneProblem
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote
import com.mkonieczki.valerionremote.net.AwolCommand

// The scene editor (spec "The scene editor", mockup 2026-10-12): a name, then one full-width row
// per setting showing its choice; tapping a row opens the same keys the app uses elsewhere, with
// "Don't change" first, and picking one closes it. One row open at a time. Picture mode per
// format; gamma under SDR, tone mapping under HDR. No word about where mode names come from.

private const val DONT_CHANGE = "Don't change"

private val SETTING_OPTIONS: Map<String, List<AwolCommand>> = mapOf(
    "GAMA" to AwolCommands.GAMMA_OPTIONS,
    "DYTM" to AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS,
    "CLTP" to AwolCommands.COLOR_TEMPERATURE_OPTIONS,
    "ENBL" to AwolCommands.ENHANCED_BLACK_LEVELS,
    "MOTN" to AwolCommands.MOTION_ENHANCEMENTS,
)

internal fun settingValueLabel(key: String, value: String?): String = when {
    value == null -> DONT_CHANGE
    key == "LASL" -> value
    key == "ASPR" -> aspectRatioName(value) ?: value
    else -> SETTING_OPTIONS[key]?.firstOrNull { it.parameter == value }?.label ?: value
}

internal fun modeValueLabel(value: String?): String = value?.let(::pictureModeLabel) ?: DONT_CHANGE

@Composable
fun SceneEditorSheet(viewModel: ConnectionViewModel, start: Scene?, onDismiss: () -> Unit) {
    val scenes by viewModel.scenes.collectAsState()
    val lists by viewModel.learnedPictureLists.collectAsState()
    var original by remember { mutableStateOf(start?.name) }
    var draft by remember { mutableStateOf(start ?: Scene("")) }
    var open by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }

    fun switchTo(scene: Scene?) {
        original = scene?.name; draft = scene ?: Scene(""); open = null; confirmDelete = false; problem = null
    }
    fun save() {
        val others = scenes.map { it.name }.filter { it != original }
        problem = sceneProblem(draft, others)
        if (problem == null) { viewModel.saveScene(original, draft); onDismiss() }
    }

    val focus = LocalFocusManager.current
    SetupSheet(onDismiss = onDismiss, fillHeight = true) {
      // Nothing here sends a command, and scenes are made ahead of time: keys stay lit when the projector is off.
      CompositionLocalProvider(LocalKeysDimmed provides false) {
        Column(
            modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetHeading(if (original == null) "New scene" else "Edit scene", "Pick only what this scene should change.")
            if (scenes.isNotEmpty()) {
                // Switch between scenes without closing (the card's Edit opens the first one).
                KeyGrid(scenes + listOf<Scene?>(null), columns = 3) { s, m ->
                    TextKey(s?.name ?: "+ New", { switchTo(s) }, m, active = if (s == null) original == null else s.name == original, height = 40.dp)
                }
            }
            RecessedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(SCENE_NAME_MAX)); problem = null },
                description = "Scene name",
                placeholder = "Name, like Sports",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onDone = { focus.clearFocus() },
                isError = problem != null && draft.name.isBlank(),
            )
            RecessedPanel(label = "Picture mode, by what's playing") {
                PictureGroup.entries.forEach { group ->
                    val chosen = draft.modes[group]
                    EditorRow(
                        title = group.label,
                        note = if (chosen != null && isGameMode(chosen)) "HDMI only" else null,
                        value = modeValueLabel(chosen),
                        set = chosen != null,
                        isOpen = open == group.name,
                        onToggle = { open = if (open == group.name) null else group.name },
                        options = listOf<String?>(null) + editorModes(group, lists),
                        optionLabel = ::modeValueLabel,
                        chosen = chosen,
                        onPick = { draft = draft.copy(modes = if (it == null) draft.modes - group else draft.modes + (group to it)); open = null },
                    )
                    if (group == PictureGroup.SDR) SettingRow("GAMA", "Gamma", "SDR only", draft, open, { open = it }) { draft = it; open = null }
                    if (group == PictureGroup.HDR) SettingRow("DYTM", "Tone mapping", "HDR10 only", draft, open, { open = it }) { draft = it; open = null }
                }
            }
            RecessedPanel(label = "Every format") {
                SettingRow("CLTP", "Color temperature", null, draft, open, { open = it }) { draft = it; open = null }
                SettingRow("LASL", "Laser brightness", null, draft, open, { open = it }) { draft = it; open = null }
                SettingRow("ENBL", "Enhanced black level", null, draft, open, { open = it }) { draft = it; open = null }
                SettingRow("MOTN", "Motion enhancement", null, draft, open, { open = it }) { draft = it; open = null }
                SettingRow("ASPR", "Aspect ratio", "HDMI only", draft, open, { open = it }) { draft = it; open = null }
            }
            problem?.let { ErrorText(it) }
            if (original != null) {
                TextKey(
                    if (confirmDelete) "Tap again to delete ${original}" else "Delete scene",
                    {
                        if (confirmDelete) { viewModel.deleteScene(original!!); onDismiss() } else confirmDelete = true
                    },
                    Modifier.fillMaxWidth(),
                    height = 48.dp,
                )
            }
        }
        SheetKeys(dismissLabel = "Cancel", onDismiss = onDismiss, confirmLabel = "Save", confirmEnabled = true, onConfirm = { save() })
      }
    }
}

@Composable
private fun SettingRow(
    key: String,
    title: String,
    note: String?,
    draft: Scene,
    open: String?,
    setOpen: (String?) -> Unit,
    onChange: (Scene) -> Unit,
) {
    val chosen = draft.settings[key]
    val values = SCENE_SETTING_VALUES.getValue(key)
    EditorRow(
        title = title,
        note = note,
        value = settingValueLabel(key, chosen),
        set = chosen != null,
        isOpen = open == key,
        onToggle = { setOpen(if (open == key) null else key) },
        options = listOf<String?>(null) + values,
        optionLabel = { v -> if (v == null) DONT_CHANGE else if (key == "ASPR") (AwolCommands.ASPECT_RATIOS + AwolCommands.ASPECT_RATIOS_ANAMORPHIC).first { it.parameter == v }.label.let { l -> if (v.toInt() >= 6) "Ana. $l" else l } else settingValueLabel(key, v) },
        chosen = chosen,
        onPick = { v -> onChange(draft.copy(settings = if (v == null) draft.settings - key else draft.settings + (key to v))) },
        columns = if (key == "LASL" || key == "GAMA" || key == "CLTP" || key == "ENBL") 4 else 3,
    )
}

// One full-width row (52dp+): title (and note) left, the choice right in the accent (muted for
// Don't change), then a round chevron badge that flips up while open. Open, the keys follow.
@Composable
private fun EditorRow(
    title: String,
    note: String?,
    value: String,
    set: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    options: List<String?>,
    optionLabel: (String?) -> String,
    chosen: String?,
    onPick: (String?) -> Unit,
    columns: Int = 3,
) {
    val colors = VMote.colors
    val bringIntoView = remember { BringIntoViewRequester() }
    // Opened near the bottom, the keys would sit behind Cancel/Save: scroll them into view.
    LaunchedEffect(isOpen) { if (isOpen) bringIntoView.bringIntoView() }
    Column(modifier = Modifier.bringIntoViewRequester(bringIntoView), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
            }
            Text(value, style = MaterialTheme.typography.bodyMedium, color = if (set) colors.accent else colors.onSurfaceVariant)
            RubberKey(onClick = onToggle, modifier = Modifier.size(34.dp), shape = CircleShape) {
                Icon(
                    KeyIcons.Down,
                    contentDescription = if (isOpen) "Close $title" else "Open $title",
                    tint = if (isOpen) colors.accent else colors.onBackground,
                    modifier = Modifier.size(22.dp).rotate(if (isOpen) 180f else 0f),
                )
            }
        }
        if (isOpen) {
            KeyGrid(options, columns = columns) { option, m ->
                TextKey(optionLabel(option), { onPick(option) }, m, active = option == chosen, height = 44.dp, fontSize = 13.sp)
            }
        }
    }
}
