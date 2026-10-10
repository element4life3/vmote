package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.aspectRatioName
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyGridSpacing
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

/** The line under the title while aspect ratio is locked (the tap says ASPECT_RATIO_LOCKED_MESSAGE). */
internal const val ASPECT_RATIO_LOCKED_LINE = "Only works while watching an HDMI source."

/**
 * The Picture tab's Aspect ratio card: all ten ratios as keys, the current one lit and named in the
 * title row (VMote never sets a default). While [locked] (see aspectRatioLocked) the title row says
 * "Locked", a line says why, the keys fade like Gamma's locked ones, and a tap goes to [onLockedTap].
 */
@Composable
fun AspectRatioPanel(
    readings: Map<String, String>,
    locked: Boolean,
    wide: Boolean,
    keyHeight: Dp,
    fontSize: TextUnit,
    onSend: (AwolCommand) -> Unit,
    onLockedTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap: (AwolCommand) -> Unit = { if (locked) onLockedTap() else onSend(it) }
    // Already faded harder while the projector is off (LocalKeysDimmed); fading twice would hide them.
    val fade = if (locked && !LocalKeysDimmed.current) Modifier.alpha(LockedKeyAlpha) else Modifier
    val ratioKey: @Composable (AwolCommand, Modifier) -> Unit = { command, keyModifier ->
        TextKey(command.label, { tap(command) }, keyModifier.then(fade), active = !locked && isActive(command, readings), height = keyHeight, fontSize = fontSize)
    }
    RecessedPanel(
        modifier = modifier,
        label = "Aspect ratio",
        tag = if (locked) "Locked" else aspectRatioName(readings["ASPR"]),
    ) {
        if (locked) {
            Text(
                ASPECT_RATIO_LOCKED_LINE,
                style = MaterialTheme.typography.bodySmall,
                color = VMote.colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
        KeyGrid(AwolCommands.ASPECT_RATIOS, columns = if (wide) 6 else 3, spacing = KeyGridSpacingFor(wide), key = ratioKey)
        PanelLabel("Anamorphic lens")
        KeyGrid(AwolCommands.ASPECT_RATIOS_ANAMORPHIC, columns = 4, spacing = KeyGridSpacingFor(wide), key = ratioKey)
    }
}

/** The gap between option keys: the shared compact spacing folded, 10dp unfolded (as the old mode grids). */
internal fun KeyGridSpacingFor(wide: Boolean): Dp = if (wide) 10.dp else KeyGridSpacing
