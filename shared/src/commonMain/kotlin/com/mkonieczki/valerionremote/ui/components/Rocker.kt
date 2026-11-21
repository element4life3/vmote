package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.VMote

private val RockerLabelHeight = 16.dp
private val RockerMinHalfHeight = MinTouchTarget.dp

/** The shortest a [Rocker] ever lays out, whatever height it's given: two 48dp halves plus the label. */
val RockerMinHeight: Dp = RockerMinHalfHeight * 2 + RockerLabelHeight

/** A two-way rocker, like a remote's VOL key: top and bottom halves are separate buttons. */
@Composable
fun Rocker(
    label: String,
    topIcon: ImageVector,
    topDescription: String,
    onTop: () -> Unit,
    bottomIcon: ImageVector,
    bottomDescription: String,
    onBottom: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 108.dp,
    // When set, both halves repeat while held (onTop/onBottom fire on press, this on release); see KeyRepeater.
    onRelease: (() -> Unit)? = null,
) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(percent = 50)
    // Each half is never shorter than 48dp, even if that makes the rocker taller than [height].
    val halfHeight = ((height - RockerLabelHeight) / 2).coerceAtLeast(RockerMinHalfHeight)
    // Dims the whole rocker (body, both halves and the VOL/SOUND label together) as one group,
    // matching the mockup — not per-half (see RockerHalf), so the body doesn't stay bright.
    val dimmed = LocalKeysDimmed.current
    Column(
        modifier = modifier
            .width(width)
            .alpha(if (dimmed) DimmedKeyAlpha else 1f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.keyTop, colors.keyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(topIcon, topDescription, onTop, onRelease, Modifier.height(halfHeight))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.height(RockerLabelHeight).wrapContentHeight(Alignment.CenterVertically),
        )
        RockerHalf(bottomIcon, bottomDescription, onBottom, onRelease, Modifier.height(halfHeight))
    }
}

// The LEVEL rocker's middle: the volume number above the LEVEL label (one labelLarge and one
// labelSmall line, 20 + 16sp line heights).
private val LevelMiddleHeight = 36.dp

/** The shortest a [LevelRocker] lays out: two 48dp halves plus the number and label. */
val LevelRockerMinHeight: Dp = RockerMinHalfHeight * 2 + LevelMiddleHeight

/**
 * The volume-presets rocker: ▲/▼ halves (one step per tap, no repeat) around the projector's current
 * [value] (e.g. "10", or "—") above the word LEVEL.
 */
@Composable
fun LevelRocker(
    value: String,
    onUp: () -> Unit,
    onDown: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 108.dp,
    // Fades like a locked setting (audio going to a receiver); the taps still go to onUp/onDown,
    // which say why.
    locked: Boolean = false,
) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(percent = 50)
    val halfHeight = ((height - LevelMiddleHeight) / 2).coerceAtLeast(RockerMinHalfHeight)
    val dimmed = LocalKeysDimmed.current
    Column(
        modifier = modifier
            .width(width)
            .alpha(if (dimmed) DimmedKeyAlpha else if (locked) LockedKeyAlpha else 1f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.keyTop, colors.keyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(KeyIcons.Up, "Volume level $value. Next level up", onUp, null, Modifier.height(halfHeight))
        Column(
            modifier = Modifier.height(LevelMiddleHeight).clearAndSetSemantics { },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(value, style = MaterialTheme.typography.labelLarge, color = colors.accent)
            Text("LEVEL", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = colors.onSurfaceVariant)
        }
        RockerHalf(KeyIcons.Down, "Volume level $value. Next level down", onDown, null, Modifier.height(halfHeight))
    }
}

@Composable
private fun RockerHalf(icon: ImageVector, description: String, onClick: () -> Unit, onRelease: (() -> Unit)?, modifier: Modifier) {
    val colors = VMote.colors
    val press = rememberKeyPress()
    val haptics = LocalHapticFeedback.current
    // Dimming is applied once, to the whole rocker in Rocker — not here too, which would double it up.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (press.pressed) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .focusRing(RoundedCornerShape(percent = 50))
            .then(if (onRelease != null) Modifier.holdToRepeat(press, onClick, onRelease) else Modifier.keyClickable(press, haptics, onClick = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = colors.onBackground, modifier = Modifier.size(22.dp))
    }
}

/**
 * A one-piece pill the size of a [Rocker], for an on/off key (Sound): [icon] sits where the
 * rocker's top key does, [label] lines up with the rocker's label, and [state] sits right under
 * it. [on] lights the icon, both words and the outline in the accent color. TalkBack reads [description] (what
 * a tap does) and [state].
 */
@Composable
fun TogglePill(
    icon: ImageVector,
    label: String,
    state: String,
    on: Boolean,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    width: Dp = 56.dp,
    height: Dp = 108.dp,
) {
    val colors = VMote.colors
    val shape = RoundedCornerShape(percent = 50)
    val halfHeight = ((height - RockerLabelHeight) / 2).coerceAtLeast(RockerMinHalfHeight)
    val dimmed = LocalKeysDimmed.current
    val press = rememberKeyPress()
    val haptics = LocalHapticFeedback.current
    val tint = if (on) colors.accent else colors.onBackground
    val wordTint = if (on) colors.accent else colors.onSurfaceVariant
    val edge = if (on) {
        Brush.verticalGradient(listOf(colors.accent, colors.accent))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent))
    }
    Column(
        modifier = modifier
            .width(width)
            .height(halfHeight * 2 + RockerLabelHeight)
            .alpha(if (dimmed) DimmedKeyAlpha else 1f)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(colors.keyTop, colors.keyBottom)))
            .focusRing(shape)
            .border(if (on) 1.5.dp else 1.dp, edge, shape)
            .background(if (press.pressed) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .semantics {
                contentDescription = description
                stateDescription = state
                role = Role.Button
            }
            .keyClickable(press, haptics, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.height(halfHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = wordTint,
            modifier = Modifier.height(RockerLabelHeight).wrapContentHeight(Alignment.CenterVertically).clearAndSetSemantics {},
        )
        Text(
            state,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 1.2.sp),
            color = wordTint,
            modifier = Modifier.padding(top = 2.dp).clearAndSetSemantics {},
        )
    }
}
