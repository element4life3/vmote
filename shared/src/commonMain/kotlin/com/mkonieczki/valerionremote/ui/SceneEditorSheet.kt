package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import com.mkonieczki.valerionremote.ui.components.focusRing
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusManager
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
import com.mkonieczki.valerionremote.ui.components.LevelStepper
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RecessedTextField
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote
import com.mkonieczki.valerionremote.net.AwolCommand

// The scene editor (spec "The scene editor", mockup 2026-10-12): a name, then one full-width row
// per setting showing its choice; tapping a row opens the same keys the app uses elsewhere, with
// "Don't change" first, and picking one closes it (laser uses the Advanced tab's stepper). One row open at a time. Picture mode per
// format; gamma under SDR, tone mapping under HDR. No word about where mode names come from.

private const val DONT_CHANGE = "Don't change"

private val SETTING_OPTIONS: Map<String, List<AwolCommand>> = mapOf(
    "GAMA" to AwolCommands.GAMMA_OPTIONS,
    "DYTM" to AwolCommands.DYNAMIC_TONE_MAPPING_OPTIONS,
    "CLTP" to AwolCommands.COLOR_TEMPERATURE_OPTIONS,
    "ENBL" to AwolCommands.ENHANCED_BLACK_LEVELS,
    "MOTN" to AwolCommands.MOTION_ENHANCEMENTS,
)

fun settingValueLabel(key: String, value: String?): String = when {
    value == null -> DONT_CHANGE
    key == "LASL" -> value
    key == "ASPR" -> aspectRatioName(value) ?: value
    else -> SETTING_OPTIONS[key]?.firstOrNull { it.parameter == value }?.label ?: value
}

fun modeValueLabel(value: String?): String = value?.let(::pictureModeLabel) ?: DONT_CHANGE

/**
 * Where the scene editor is: the scene being edited ([original] is its saved name, null for a new
 * one), what the draft started as ([baseline], to tell unsaved changes apart from none) and the [draft].
 */
data class SceneEditorState(val original: String?, val baseline: Scene, val draft: Scene)

/**
 * The scene editor, opened by ConnectionViewModel.openSceneEditor and drawn by AppRoot. It starts
 * from [saved] and reports every change back, so a rebuilt screen picks up where this one was.
 */
@Composable
fun SceneEditorSheet(viewModel: ConnectionViewModel, saved: SceneEditorState, onDismiss: () -> Unit) {
    val scenes by viewModel.scenes.collectAsState()
    val lists by viewModel.learnedPictureLists.collectAsState()
    // Held here while typing (a text field wants its value back at once), and mirrored to the view model.
    var original by remember { mutableStateOf(saved.original) }
    var baseline by remember { mutableStateOf(saved.baseline) }
    var draft by remember { mutableStateOf(saved.draft) }
    SideEffect { viewModel.keepSceneEditor(SceneEditorState(original, baseline, draft)) }
    // Set while "Discard your changes?" shows: what to do if the user says Discard.
    var discardThen by remember { mutableStateOf<(() -> Unit)?>(null) }
    val dirty = draft != baseline
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    // The sheet's own focus manager, set inside it: the sheet is a layer of its own, and clearing
    // focus on the screen behind it did nothing (the keyboard's Done key didn't close it on iPhone).
    val focus = remember { MutableRef<FocusManager?>(null) }

    fun switchTo(scene: Scene?) {
        original = scene?.name; baseline = scene ?: Scene(""); draft = baseline; open = null; confirmDelete = false; problem = null
        discardThen = null
    }
    // Leaving unsaved work by Back or another scene's key asks first; with nothing to lose it just
    // goes. The user lost a scene to an accidental swipe (2026-10-13), so swiping or tapping outside
    // no longer closes the editor at all.
    fun leave(then: () -> Unit) { if (dirty) { discardThen = then; focus.value?.clearFocus() } else then() }
    fun tryClose() = leave(onDismiss)
    fun save() {
        val others = scenes.map { it.name }.filter { it != original }
        problem = sceneProblem(draft, others)
        if (problem == null) { viewModel.saveScene(original, draft); onDismiss() }
    }

    // Back, and Esc on a keyboard: out of the "discard?" question first, then out of the editor.
    val back = { if (discardThen != null) discardThen = null else tryClose() }
    SetupSheet(onDismiss = ::tryClose, fillHeight = true, dismissOnBack = false, swipeToDismiss = false, onEscape = back) {
      focus.value = LocalFocusManager.current
      LocalPlatformUi.current.BackHandler(enabled = true, onBack = back)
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
                    TextKey(s?.name ?: "+ New", { leave { switchTo(s) } }, m, active = if (s == null) original == null else s.name == original, height = 40.dp)
                }
            }
            RecessedTextField(
                value = draft.name,
                onValueChange = { draft = draft.copy(name = it.take(SCENE_NAME_MAX)); problem = null },
                description = "Scene name",
                placeholder = "Name, like Sports",
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                onDone = { focus.value?.clearFocus() },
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
                    ) {
                        OptionKeys(listOf<String?>(null) + editorModes(group, lists), ::modeValueLabel, chosen) {
                            draft = draft.copy(modes = if (it == null) draft.modes - group else draft.modes + (group to it)); open = null
                        }
                    }
                    if (group == PictureGroup.SDR) SettingRow("GAMA", "Gamma", "SDR only", draft, open, { open = it }) { draft = it }
                    if (group == PictureGroup.HDR) SettingRow("DYTM", "Tone mapping", "HDR10 only", draft, open, { open = it }) { draft = it }
                }
            }
            RecessedPanel(label = "Every format") {
                SettingRow("CLTP", "Color temperature", null, draft, open, { open = it }) { draft = it }
                SettingRow("LASL", "Laser brightness", null, draft, open, { open = it }) { draft = it }
                SettingRow("ENBL", "Enhanced black level", null, draft, open, { open = it }) { draft = it }
                SettingRow("MOTN", "Motion enhancement", null, draft, open, { open = it }) { draft = it }
                SettingRow("ASPR", "Aspect ratio", "HDMI only", draft, open, { open = it }) { draft = it }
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
        val then = discardThen
        if (then != null) {
            Text("Discard your changes to this scene?", style = MaterialTheme.typography.bodyMedium)
            SheetKeys(dismissLabel = "Discard", onDismiss = then, confirmLabel = "Keep editing", confirmEnabled = true, onConfirm = { discardThen = null })
        } else {
            SheetKeys(dismissLabel = "Cancel", onDismiss = onDismiss, confirmLabel = "Save", confirmEnabled = true, onConfirm = { save() })
        }
      }
    }
}

// The editor's keys: three to a row everywhere, so "Don't change" fits beside the values.
private const val EDITOR_COLUMNS = 3
// A laser level stepped from "Don't change" starts here (the middle of 0-10).
private const val LASER_START = 5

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
    fun pick(v: String?) = onChange(draft.copy(settings = if (v == null) draft.settings - key else draft.settings + (key to v)))
    EditorRow(
        title = title,
        note = note,
        value = settingValueLabel(key, chosen),
        set = chosen != null,
        isOpen = open == key,
        onToggle = { setOpen(if (open == key) null else key) },
    ) {
        when (key) {
            // Laser: the Advanced tab's stepper, which stays open while it's adjusted.
            "LASL" -> {
                val max = SCENE_SETTING_VALUES.getValue(key).size - 1
                val level = chosen?.toIntOrNull()
                OptionKeys(listOf(null), { DONT_CHANGE }, chosen) { pick(null); setOpen(null) }
                LevelStepper(
                    level = level,
                    max = max,
                    onStep = { delta -> pick(((level ?: (LASER_START - delta)) + delta).coerceIn(0, max).toString()) },
                    decreaseDescription = "Laser brightness down",
                    increaseDescription = "Laser brightness up",
                    onPick = { pick(it.toString()) },
                    stepsWithoutLevel = true,
                )
            }
            // Aspect ratio: the anamorphic ones under their own heading, as on the Picture tab.
            "ASPR" -> {
                val close: (String?) -> Unit = { pick(it); setOpen(null) }
                OptionKeys(listOf<String?>(null) + AwolCommands.ASPECT_RATIOS.map { it.parameter }, { aspectKeyLabel(it) }, chosen, close)
                PanelLabel("Anamorphic lens")
                OptionKeys(AwolCommands.ASPECT_RATIOS_ANAMORPHIC.map { it.parameter }, { aspectKeyLabel(it) }, chosen, close)
            }
            else -> OptionKeys(listOf<String?>(null) + SCENE_SETTING_VALUES.getValue(key), { settingValueLabel(key, it) }, chosen) { pick(it); setOpen(null) }
        }
    }
}

private fun aspectKeyLabel(value: String?): String =
    if (value == null) DONT_CHANGE
    else (AwolCommands.ASPECT_RATIOS + AwolCommands.ASPECT_RATIOS_ANAMORPHIC).first { it.parameter == value }.label

@Composable
private fun OptionKeys(options: List<String?>, label: (String?) -> String, chosen: String?, onPick: (String?) -> Unit) {
    KeyGrid(options, columns = EDITOR_COLUMNS) { option, m ->
        TextKey(label(option), { onPick(option) }, m, active = option == chosen, height = 44.dp, fontSize = 13.sp)
    }
}

// One full-width row (52dp+): title (and note) left, the choice right in the accent (muted for
// Don't change), then a round chevron badge that flips up while open. Open, [body] follows.
@Composable
private fun EditorRow(
    title: String,
    note: String?,
    value: String,
    set: Boolean,
    isOpen: Boolean,
    onToggle: () -> Unit,
    body: @Composable () -> Unit,
) {
    val colors = VMote.colors
    val bringIntoView = remember { BringIntoViewRequester() }
    // Opened near the bottom, the keys would sit behind Cancel/Save: scroll them into view.
    LaunchedEffect(isOpen) { if (isOpen) bringIntoView.bringIntoView() }
    Column(modifier = Modifier.bringIntoViewRequester(bringIntoView), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).focusRing(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onToggle).padding(horizontal = 2.dp),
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
        if (isOpen) body()
    }
}
