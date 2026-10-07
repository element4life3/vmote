package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.net.AwolCommand
import com.mkonieczki.valerionremote.net.AwolCommands
import com.mkonieczki.valerionremote.ui.components.DPad
import com.mkonieczki.valerionremote.ui.components.KeyIcons
import com.mkonieczki.valerionremote.ui.components.KeyTone
import com.mkonieczki.valerionremote.ui.components.RoundIconKey
import com.mkonieczki.valerionremote.ui.components.RubberKey
import com.mkonieczki.valerionremote.ui.theme.VMote

/** Keeps the open panel (and so its projector menu) across folding and unfolding. */
val LensPanelSaver: Saver<LensPanelState?, Any> = Saver(
    save = { state -> state?.let { listOf(it.mode.name, it.zoomPosition) } },
    restore = { saved ->
        val (mode, zoomPosition) = saved as List<*>
        LensPanelState(LensMode.valueOf(mode as String), zoomPosition as Boolean)
    },
)

internal val LensMode.icon: ImageVector
    get() = when (this) {
        LensMode.Shift -> KeyIcons.LensShift
        LensMode.Zoom -> KeyIcons.Zoom
        LensMode.Focus -> KeyIcons.Focus
    }

private val LensMode.label: String
    get() = when (this) {
        LensMode.Shift -> "Shift"
        LensMode.Zoom -> "Zoom"
        LensMode.Focus -> "Focus"
    }

/**
 * The lens panel: the projector's lens menu is open while this shows, and this is how you work it
 * (see LensPanel.kt for the rules). [onStep] sends a step's commands and returns whether they were
 * let through; the caller keeps the state. Every way of closing it (Done, swipe, back) goes through
 * [LensPanelState.close], so the projector's menu closes with it. [modes] are the mode keys this
 * projector gets (see lensModesFor). The arrows repeat while held ([onHold] on press, [onRelease] on
 * release; see KeyRepeater), so zoom and focus can be walked in steps without tapping each one.
 */
@Composable
fun LensSheet(
    state: LensPanelState,
    modes: List<LensMode>,
    onStep: (LensStep) -> Unit,
    onSend: (List<AwolCommand>) -> Unit,
    onHold: (AwolCommand) -> Unit,
    onRelease: () -> Unit,
) {
    SetupSheet(onDismiss = { onStep(state.close()) }, showsMessages = true) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val side = maxWidth >= 520.dp
            val pad: @Composable () -> Unit = {
                val lit = state.litArrows
                DPad(
                    onUp = { onHold(AwolCommands.NAV_UP) },
                    onDown = { onHold(AwolCommands.NAV_DOWN) },
                    onLeft = { onHold(AwolCommands.NAV_LEFT) },
                    onRight = { onHold(AwolCommands.NAV_RIGHT) },
                    onOk = { onSend(listOf(AwolCommands.NAV_OK)) },
                    diameter = if (side) 220.dp else 200.dp,
                    upLit = LensArrow.Up in lit,
                    downLit = LensArrow.Down in lit,
                    leftLit = LensArrow.Left in lit,
                    rightLit = LensArrow.Right in lit,
                    onArrowRelease = onRelease,
                )
            }
            if (side) {
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    pad()
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { LensControls(state, modes, onStep) }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LensHeading(state)
                    ModeKeys(state, modes, onStep)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) { pad() }
                    BottomKeys(state, onStep)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.LensControls(state: LensPanelState, modes: List<LensMode>, onStep: (LensStep) -> Unit) {
    LensHeading(state)
    ModeKeys(state, modes, onStep)
    BottomKeys(state, onStep)
}

// Every state's heading is laid out in the same spot and only the current one shows, so the heading
// is always as tall as the longest instruction and the sheet keeps one height as you switch modes.
// The hidden ones are cleared from TalkBack.
@Composable
private fun LensHeading(state: LensPanelState) {
    Box {
        AllLensPanelStates.forEach { candidate ->
            val current = candidate == state
            Box(
                modifier = if (current) Modifier else Modifier.alpha(0f).clearAndSetSemantics {},
            ) { LensHeadingText(candidate) }
        }
    }
}

// SheetHeading's look, with the note (if any) run on after the instruction in the secondary color.
@Composable
private fun LensHeadingText(state: LensPanelState) {
    val colors = VMote.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(state.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            buildAnnotatedString {
                append(state.instruction)
                state.note?.let { note -> withStyle(SpanStyle(color = colors.secondary)) { append(" "); append(note) } }
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ModeKeys(state: LensPanelState, modes: List<LensMode>, onStep: (LensStep) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        modes.forEach { mode ->
            RubberKey(
                onClick = { onStep(state.switchTo(mode)) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(12.dp),
                active = mode == state.mode,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(mode.icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(mode.label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun BottomKeys(state: LensPanelState, onStep: (LensStep) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (state.showsMenuKey) {
            RoundIconKey(KeyIcons.Menu, "Menu", { onStep(state.pressMenu()) }, size = 52.dp)
        }
        RubberKey(
            onClick = { onStep(state.close()) },
            modifier = Modifier.weight(1f).height(52.dp),
            shape = RoundedCornerShape(14.dp),
            tone = KeyTone.Power,
        ) {
            Text("Done", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}
