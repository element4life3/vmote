package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.VMote

/** The round navigation pad: four accent-colored arrow zones around a raised OK key. */
@Composable
fun DPad(
    onUp: () -> Unit,
    onDown: () -> Unit,
    onLeft: () -> Unit,
    onRight: () -> Unit,
    onOk: () -> Unit,
    modifier: Modifier = Modifier,
    diameter: Dp = 188.dp,
    // Arrows the current screen doesn't use are drawn faint (still pressable); see the lens panel.
    upLit: Boolean = true,
    downLit: Boolean = true,
    leftLit: Boolean = true,
    rightLit: Boolean = true,
    // When set, the arrows repeat while held (onUp etc. fire on press, this on release); see KeyRepeater.
    onArrowRelease: (() -> Unit)? = null,
) {
    val colors = VMote.colors
    val arrow = (diameter * 0.27f).coerceAtLeast(48.dp)
    val inset = diameter * 0.02f
    // Dims the whole disc (backdrop, arrows and OK together) as one group, matching the mockup —
    // not per-arrow (see DPadArrow), so the backdrop doesn't stay bright while the arrows dim.
    val dimmed = LocalKeysDimmed.current
    Box(
        modifier = modifier
            .size(diameter)
            .alpha(if (dimmed) DimmedKeyAlpha else 1f)
            .shadow(8.dp, CircleShape)
            .clip(CircleShape)
            .drawBehind {
                // Lit from slightly above centre, like the mockup's rubber disc.
                drawCircle(
                    Brush.radialGradient(
                        listOf(colors.keyTop, colors.dPadEdge),
                        center = Offset(size.width / 2, size.height * 0.35f),
                        radius = size.minDimension * 0.7f,
                    )
                )
            },
    ) {
        DPadArrow(KeyIcons.Up, "Up", onUp, onArrowRelease, upLit, Modifier.align(Alignment.TopCenter).padding(top = inset).size(arrow))
        DPadArrow(KeyIcons.Down, "Down", onDown, onArrowRelease, downLit, Modifier.align(Alignment.BottomCenter).padding(bottom = inset).size(arrow))
        DPadArrow(KeyIcons.Left, "Left", onLeft, onArrowRelease, leftLit, Modifier.align(Alignment.CenterStart).padding(start = inset).size(arrow))
        DPadArrow(KeyIcons.Right, "Right", onRight, onArrowRelease, rightLit, Modifier.align(Alignment.CenterEnd).padding(end = inset).size(arrow))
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
private fun DPadArrow(icon: ImageVector, description: String, onClick: () -> Unit, onRelease: (() -> Unit)?, lit: Boolean, modifier: Modifier) {
    val colors = VMote.colors
    val press = rememberKeyPress()
    val haptics = LocalHapticFeedback.current
    // Dimming is applied once, to the whole disc in DPad — not here too, which would double it up.
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (press.pressed) colors.accent.copy(alpha = 0.12f) else Color.Transparent)
            .focusRing(CircleShape)
            .then(if (onRelease != null) Modifier.holdToRepeat(press, onClick, onRelease) else Modifier.keyClickable(press, haptics, onClick = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = if (lit) colors.accent else colors.accent.copy(alpha = 0.22f), modifier = Modifier.size(24.dp))
    }
}
