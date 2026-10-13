package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.Scene
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

private const val SCENES_NOTE = "Buttons on the Picture tab that change several settings in one tap, like a Sports or Movie night setup."

/** The Scenes card's title line: "SCENES" and one small key ("+ New scene" or "Edit") at the right. */
internal val ScenesHeaderHeight = 32.dp

// The Picture tab's last card (spec "The Scenes card"). Empty: just its title line with a
// "+ New scene" key, no key row (the cover screen keeps 52dp keys). With scenes: one key each in
// the order made, then "+ New"; tap applies, long-press or Edit opens the editor.
@Composable
fun ScenesPanel(viewModel: ConnectionViewModel, wide: Boolean, keyHeight: Dp, fontSize: TextUnit, onEdit: (Scene?) -> Unit) {
    val scenes by viewModel.scenes.collectAsState()
    val applying by viewModel.applyingScene.collectAsState()
    if (scenes.isEmpty()) {
        RecessedPanel { ScenesHeader("+ New scene") { onEdit(null) } }
        return
    }
    val items: List<Scene?> = scenes + null
    RecessedPanel {
        ScenesHeader("Edit") { onEdit(scenes.first()) }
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

// The user found the old accent-text "Edit" / "+ New scene" too small to spot (2026-10-13): now a
// real key, 32dp tall so the empty card still adds no scroll on the cover screen. It opens the
// editor and sends nothing, so it stays lit while the projector is off.
@Composable
private fun ScenesHeader(action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "SCENES",
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = VMote.colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        CompositionLocalProvider(LocalKeysDimmed provides false, LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            RubberKey(onClick = onClick, modifier = Modifier.height(ScenesHeaderHeight), shape = RoundedCornerShape(ScenesHeaderHeight / 2)) {
                Text(
                    action,
                    style = MaterialTheme.typography.labelLarge,
                    color = VMote.colors.accent,
                    modifier = Modifier.padding(horizontal = 14.dp),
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
