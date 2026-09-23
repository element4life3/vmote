package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mkonieczki.valerionremote.ui.theme.KeyBottom
import com.mkonieczki.valerionremote.ui.theme.KeyTop
import com.mkonieczki.valerionremote.ui.theme.OnInk
import com.mkonieczki.valerionremote.ui.theme.OnInkVariant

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
    Column(
        modifier = modifier
            .size(width, height)
            .shadow(6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(KeyTop, KeyBottom)))
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.07f), Color.Transparent)), shape),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        RockerHalf(topIcon, topDescription, onTop, Modifier.weight(1f))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
            color = OnInkVariant,
        )
        RockerHalf(bottomIcon, bottomDescription, onBottom, Modifier.weight(1f))
    }
}

@Composable
private fun RockerHalf(icon: ImageVector, description: String, onClick: () -> Unit, modifier: Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val haptics = LocalHapticFeedback.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(if (pressed) Color.Black.copy(alpha = 0.35f) else Color.Transparent)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = description, tint = OnInk, modifier = Modifier.size(22.dp))
    }
}
