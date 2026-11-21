package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.shape.CircleShape
import com.mkonieczki.valerionremote.ui.components.focusRing
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.Scene
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.PanelNoteBottomPadding
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

// [tab]: where the Scenes card is, Picture, or Remote in Tablet mode.
private fun scenesNote(tab: String) = "Buttons on the $tab tab that change several settings in one tap, like a Sports or Movie night setup."

/** The Scenes card's title line with scenes: "SCENES" and a small "Edit" key at the right. */
val ScenesHeaderHeight = 32.dp

// The Picture tab's last card (spec "The Scenes card", mockup 1). One key per scene in the order
// made, then a dashed "+ New" key; with no scenes yet, just the title and that one key (user
// 2026-10-13). Tap applies, long-press or Edit opens the editor.
@Composable
fun ScenesPanel(viewModel: ConnectionViewModel, wide: Boolean, keyHeight: Dp, fontSize: TextUnit, onEdit: (Scene?) -> Unit) {
    val scenes by viewModel.scenes.collectAsState()
    val applying by viewModel.applyingScene.collectAsState()
    val items: List<Scene?> = scenes + null
    RecessedPanel(label = if (scenes.isEmpty()) "Scenes" else null) {
        if (scenes.isNotEmpty()) ScenesHeader("Edit") { onEdit(scenes.first()) }
        KeyGrid(items, columns = if (wide) 4 else 3, spacing = KeyGridSpacingFor(wide)) { scene, keyModifier ->
            if (scene == null) {
                AddKey(if (scenes.isEmpty()) "+ New scene" else "+ New", keyModifier.height(keyHeight), fontSize) { onEdit(null) }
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

// The mockup's add key: no fill, a dashed outline, muted label. It opens the editor and sends
// nothing, so it never dims while the projector is off.
@Composable
private fun AddKey(label: String, modifier: Modifier, fontSize: TextUnit, onClick: () -> Unit) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .drawBehind {
                val stroke = 1.dp.toPx()
                drawRoundRect(
                    color = colors.outline,
                    topLeft = Offset(stroke / 2, stroke / 2),
                    size = Size(size.width - stroke, size.height - stroke),
                    cornerRadius = CornerRadius(10.dp.toPx()),
                    style = Stroke(width = stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                )
            }
            .focusRing(RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge.copy(fontSize = fontSize), color = colors.onSurfaceVariant, maxLines = 1)
    }
}

// The user found the old accent-text "Edit" too small to spot (2026-10-13): now a real key, 32dp
// tall. It opens the editor and sends nothing, so it stays lit while the projector is off.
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
fun ScenesSettingsPanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier, tab: String = "Picture") {
    val colors = VMote.colors
    val enabled by viewModel.scenesEnabled.collectAsState()
    RecessedPanel(modifier = modifier, label = "Scenes") {
        Column(Modifier.padding(bottom = PanelNoteBottomPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Scenes on the $tab tab", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = viewModel::setScenesEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                    modifier = Modifier.focusRing(CircleShape),
                )
            }
            Text(scenesNote(tab), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}
