package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.mkonieczki.valerionremote.ui.components.PanelNoteBottomPadding
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.VMote

/**
 * Tablet mode's Remote tab (TabletMode.kt): the Remote, Picture and Advanced tabs on one screen,
 * as the user laid them out (2026-10-27).
 *
 * Upright: the Remote and Picture side by side in the top half, Advanced (wide) in the bottom
 * half with Scenes across the end. Sideways: three columns, the Remote, then Picture with Laser
 * luminance under it, then the rest of Advanced with Scenes at the end.
 * Picture and Advanced are centered top to bottom in their space.
 */
@Composable
fun TabletRemoteScreen(viewModel: ConnectionViewModel) {
    // One poll for the whole screen: each section's own would replace the one before it.
    val presets by viewModel.volumePresetsEnabled.collectAsState()
    PollWhileVisible(viewModel, tabletRemoteQueries(presets))
    CompositionLocalProvider(LocalPollingActive provides false) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth > maxHeight) {
                Row(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxHeight()) { RemoteScreen(viewModel) }
                    SectionDivider(vertical = true)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        PictureScreen(viewModel, TabletPane.Sideways) { TabletLaser(viewModel) }
                    }
                    SectionDivider(vertical = true)
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        AdvancedScreen(viewModel, TabletPane.Sideways) {
                            TabletScenes(viewModel, wide = false, keyHeight = TabletKeyHeight)
                        }
                    }
                }
            } else {
                // The top half a little taller: Picture's three rows of HDR modes need it.
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.weight(UprightTopShare).fillMaxWidth()) {
                        Box(Modifier.weight(1f).fillMaxHeight()) { RemoteScreen(viewModel) }
                        SectionDivider(vertical = true)
                        Box(Modifier.weight(1f).fillMaxHeight()) { PictureScreen(viewModel, TabletPane.Upright) }
                    }
                    SectionDivider(vertical = false)
                    Box(Modifier.weight(1f - UprightTopShare).fillMaxWidth()) {
                        AdvancedScreen(viewModel, TabletPane.Upright) {
                            TabletScenes(viewModel, wide = true, keyHeight = TabletKeyHeight)
                        }
                    }
                }
            }
        }
    }
}

// Upright, the share of the height the Remote and Picture row gets; Advanced and Scenes get the rest.
private const val UprightTopShare = 0.58f

// A hairline between the sections.
@Composable
private fun SectionDivider(vertical: Boolean) {
    val color = VMote.colors.outlineVariant.copy(alpha = 0.35f)
    Box(
        if (vertical) Modifier.fillMaxHeight().width(1.dp).background(color)
        else Modifier.fillMaxWidth().height(1.dp).background(color)
    )
}

// Scenes, here rather than in the Picture section (user 2026-10-27), with its own editor sheet.
// The split Remote (RemoteScreen) shows it too.
@Composable
internal fun TabletScenes(viewModel: ConnectionViewModel, wide: Boolean, keyHeight: Dp) {
    val scenesOn by viewModel.scenesEnabled.collectAsState()
    if (!scenesOn) return
    var editing by remember { mutableStateOf<SceneEdit?>(null) }
    editing?.let { edit -> SceneEditorSheet(viewModel, edit.scene, onDismiss = { editing = null }) }
    val fontSize = if (wide) 13.sp else optionKeyLabelSize(keyHeight.value).sp
    ScenesPanel(viewModel, wide, keyHeight, fontSize, onEdit = { editing = SceneEdit(it) })
}

/**
 * Settings' Tablet mode switch: only on tablets that offer it (see SettingsScreen). On by default.
 * [spotlight]: What's new's Show me sent the user here (see Spotlight.kt).
 */
@Composable
fun TabletModePanel(viewModel: ConnectionViewModel, modifier: Modifier = Modifier, spotlight: Boolean = false) {
    val colors = VMote.colors
    val enabled by viewModel.tabletMode.collectAsState()
    RecessedPanel(modifier = modifier.spotlight(spotlight, viewModel::settingsSpotShown), label = "Tablet mode", highlighted = spotlight) {
        Column(Modifier.padding(bottom = PanelNoteBottomPadding), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("One screen for Remote, Picture and Advanced", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Switch(
                    checked = enabled,
                    onCheckedChange = viewModel::setTabletMode,
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                )
            }
            Text(
                "Uses the tablet's bigger screen to show the Remote, Picture and Advanced tabs together. Turn it off to keep them as separate tabs.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
