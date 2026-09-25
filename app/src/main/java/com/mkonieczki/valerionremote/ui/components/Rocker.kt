package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.KeyBottom
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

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
) {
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
            .background(Brush.verticalGradient(listOf(KeyTop, KeyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(topIcon, topDescription, onTop, Modifier.height(halfHeight))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = OnInkVariant,
            modifier = Modifier.height(RockerLabelHeight).wrapContentHeight(Alignment.CenterVertically),
        )
        RockerHalf(bottomIcon, bottomDescription, onBottom, Modifier.height(halfHeight))
    }
}

@Composable
private fun RockerHalf(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier) {
    val press = rememberKeyPress()
    val haptics = LocalHapticFeedback.current
    // Dimming is applied once, to the whole rocker in Rocker — not here too, which would double it up.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (press.pressed) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .keyClickable(press, haptics, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = OnInk, modifier = Modifier.size(22.dp))
    }
}
