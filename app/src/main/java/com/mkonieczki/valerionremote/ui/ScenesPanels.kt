package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.Scene
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

private const val SCENES_NOTE = "Buttons on the Picture tab that change several settings in one tap, like a Sports or Movie night setup."

// The Picture tab's last card (spec "The Scenes card"). Empty: just its label line, the whole card
// tappable, so it costs no key row (the cover screen keeps 52dp keys). With scenes: one key each in
// the order made, then "+ New"; tap applies, long-press or Edit opens the editor.
@Composable
fun ScenesPanel(viewModel: ConnectionViewModel, wide: Boolean, keyHeight: Dp, fontSize: TextUnit, onEdit: (Scene?) -> Unit) {
    val scenes by viewModel.scenes.collectAsState()
    val applying by viewModel.applyingScene.collectAsState()
    if (scenes.isEmpty()) {
        RecessedPanel(
            modifier = Modifier.clickable(role = Role.Button) { onEdit(null) },
            label = "Scenes",
            tag = "+ New scene",
            onTagClick = { onEdit(null) },
        ) {}
        return
    }
    val items: List<Scene?> = scenes + null
    RecessedPanel(label = "Scenes", tag = "Edit", onTagClick = { onEdit(scenes.first()) }) {
        KeyGrid(items, columns = if (wide) 4 else 3, spacing = KeyGridSpacingFor(wide)) { scene, keyModifier ->
            if (scene == null) {
                // Opens the editor, sends nothing: stays lit while the projector is off.
                CompositionLocalProvider(LocalKeysDimmed provides false) {
                    TextKey("+ New", { onEdit(null) }, keyModifier, height = keyHeight, fontSize = fontSize)
                }
            } else {
                TextKey(
                    scene.name,
                    { viewModel.applyScene(scene) },
                    keyModifier,
                    active = applying == scene.name,
                    height = keyHeight,
                    fontSize = fontSize,
                    onLongClick = { onEdit(scene) },
                )
            }
        }
    }
}

/** The Settings tab's Scenes box, next to Volume presets. */
@Composable
fun ScenesSettingsPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier) {
    val colors = VMote.colors
    val enabled by viewModel.scenesEnabled.collectAsState()
    RecessedPanel(modifier = modifier, label = "Scenes") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Scenes on the Picture tab", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = viewModel::setScenesEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                )
            }
            Text(SCENES_NOTE, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
