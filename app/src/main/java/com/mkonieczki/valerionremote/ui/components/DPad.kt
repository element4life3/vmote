package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.DPadEdge
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.LampOrange

/** The round navigation pad: four orange arrow zones around a raised OK key. */
@Composable
fun DPad(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 188.dp,
) {
    val arrow = diameter * 0.27f
    val inset = diameter * 0.02f
    Box(
        modifier = modifier
            .size(diameter)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .drawBehind {
                // Lit from slightly above centre, like the mockup's rubber disc.
                drawCircle(
                    Brush.radialGradient(
                        listOf(KeyTop, DPadEdge),
                        center = Offset(size.width / 2, size.height * 0.35f),
                        radius = size.minDimension * 0.7f,
                    )
                )
            },
    ) {
        DPadArrow(KeyIcons.Up, "Up", onUp, Modifier.align(Alignment.TopCenter).padding(top = inset).size(arrow))
        DPadArrow(KeyIcons.Down, "Down", onDown, Modifier.align(Alignment.BottomCenter).padding(bottom = inset).size(arrow))
        DPadArrow(KeyIcons.Left, "Left", onLeft, Modifier.align(Alignment.CenterStart).padding(start = inset).size(arrow))
        DPadArrow(KeyIcons.Right, "Right", onRight, Modifier.align(Alignment.CenterEnd).padding(end = inset).size(arrow))
        RubberKey(
            onClick = onOk,
            modifier = Modifier.align(Alignment.Center).size(diameter * 0.43f),
            shape = CircleShape,
            tone = KeyTone.Ok,
        ) {
            Text("OK", fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, fontSize = (diameter.value * 0.075f).sp)
        }
    }
}

@Composable
private fun DPadArrow(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (pressed) LampOrange.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = LampOrange, modifier = Modifier.size(24.dp))
    }
}
