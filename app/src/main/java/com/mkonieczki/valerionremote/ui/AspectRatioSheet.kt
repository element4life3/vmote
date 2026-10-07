package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.ASPECT_RATIO_LOCKED_MESSAGE
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.net.aspectRatioName
import com.mkonieczki.valerionremote.net.isActive
import com.mkonieczki.valerionremote.ui.components.KeyGrid
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.LocalKeysDimmed
import com.mkonieczki.valerionremote.ui.components.LockedKeyAlpha
import com.mkonieczki.valerionremote.ui.components.PanelLabel
import com.mkonieczki.valerionremote.ui.components.RecessedPanel
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.components.TextKey
import com.mkonieczki.valerionremote.ui.theme.VMote

/** The aspect-ratio row's height: one key at the touch-target minimum, which never shrinks (see optionKeyHeight). */
internal const val AspectRatioRowHeight = 48

/**
 * The Picture tab's Aspect ratio box: one row showing what the projector reports (the dash with no
 * reading; VMote never sets a default) that opens [AspectRatioSheet]. While [locked] (see
 * aspectRatioLocked) the box is tagged "Locked" and the row fades, but it still opens the sheet,
 * where the options show locked and a tap on one says why.
 */
@Composable
fun AspectRatioPanel(reading: String?, locked: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val colors = VMote.colors
    val name = aspectRatioName(reading) ?: NO_VALUE
    RecessedPanel(modifier = modifier, label = "Aspect ratio", tag = if (locked) "Locked" else null) {
        RubberKey(
            onClick = onOpen,
            modifier = Modifier.fillMaxWidth().height(AspectRatioRowHeight.dp).then(if (locked) Modifier.alpha(LockedKeyAlpha) else Modifier),
            shape = RoundedCornerShape(12.dp),
            // One spoken description, so TalkBack neither reads the chevron nor misses "locked"
            // (the tag lives in the panel label, outside the row).
            contentDescription = "Aspect ratio, $name" + if (locked) ", locked" else "",
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Aspect ratio", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(name, style = MaterialTheme.typography.labelLarge, color = colors.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("›", style = MaterialTheme.typography.titleMedium, color = colors.onSurfaceVariant)
                }
            }
        }
    }
}

/**
 * All ten aspect ratios: the current one lit (from [readings], so it moves once the projector
 * confirms, like the picture-mode keys). Tapping a key sends it and leaves the sheet open, so the
 * shapes can be compared; [onSend] sends a setting, [onDismiss] closes (Done, swipe or back).
 * While [locked] (see aspectRatioLocked) the keys fade like Gamma's locked ones and a tap goes to
 * [onLockedTap] instead of [onSend]; [locked] follows the projector live, the sheet stays open.
 */
@Composable
fun AspectRatioSheet(
    readings: Map<String, String>,
    locked: Boolean,
    onSend: (AwolCommand) -> Unit,
    onLockedTap: () -> Unit,
    onDismiss: () -> Unit,
) {
    val tap: (AwolCommand) -> Unit = { if (locked) onLockedTap() else onSend(it) }
    SetupSheet(onDismiss = onDismiss, showsMessages = true) {
        SheetHeading("Aspect ratio", if (locked) ASPECT_RATIO_LOCKED_MESSAGE else "Applies to the HDMI source that's playing.")
        KeyGrid(AwolCommands.ASPECT_RATIOS, columns = 3, spacing = 8.dp) { command, keyModifier ->
            SheetKey(command, readings, tap, locked, keyModifier)
        }
        PanelLabel("Anamorphic lens")
        KeyGrid(AwolCommands.ASPECT_RATIOS_ANAMORPHIC, columns = 4, spacing = 8.dp) { command, keyModifier ->
            SheetKey(command, readings, tap, locked, keyModifier)
        }
        RubberKey(
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            tone = KeyTone.Power,
        ) {
            Text("Done", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun SheetKey(
    command: AwolCommand,
    readings: Map<String, String>,
    onSend: (AwolCommand) -> Unit,
    locked: Boolean,
    modifier: Modifier,
) {
    // Already faded harder while the projector is off (LocalKeysDimmed); fading twice would hide them.
    val fade = if (locked && !LocalKeysDimmed.current) Modifier.alpha(LockedKeyAlpha) else Modifier
    TextKey(command.label, { onSend(command) }, modifier.then(fade), active = isActive(command, readings), height = 48.dp, fontSize = 14.sp)
}
