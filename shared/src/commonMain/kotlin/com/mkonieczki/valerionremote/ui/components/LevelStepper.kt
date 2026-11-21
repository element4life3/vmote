package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.VMote

private val LevelStepperKeySize = 44.dp

/**
 * [LevelStepper]'s laid-out height: its −/+ keys are drawn 44dp but, like every RubberKey, padded
 * to the 48dp touch target, so the row takes 48dp.
 */
val LevelStepperHeight: Dp = maxOf(LevelStepperKeySize, MinTouchTarget.dp)

/**
 * − [level bar] N +. [level] null means unknown: both keys are disabled rather than stepping
 * from a made-up value, unless [stepsWithoutLevel] (the scene editor, where null is "Don't
 * change"). With [onPick], tapping a bar's segment picks that level directly.
 */
@Composable
fun LevelStepper(
    level: Int?,
    max: Int,
    onStep: (delta: Int) -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
    onPick: ((Int) -> Unit)? = null,
    stepsWithoutLevel: Boolean = false,
) {
    val colors = VMote.colors
    val keyShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RubberKey(onClick = { onStep(-1) }, modifier = Modifier.size(LevelStepperKeySize), shape = keyShape, enabled = level != null || stepsWithoutLevel) {
            Icon(KeyIcons.Minus, contentDescription = decreaseDescription, modifier = Modifier.size(20.dp))
        }
        // The ladder isn't a RubberKey (it's not clickable), so it dims itself; the −/+ keys dim
        // via RubberKey, and the number stays full-strength like the other readouts.
        val dimmed = LocalKeysDimmed.current
        Row(
            // Pickable, each segment's touch area is the row's full height, the bar drawn 16dp in its middle.
            modifier = Modifier.weight(1f).height(if (onPick != null) LevelStepperKeySize else 16.dp).alpha(if (dimmed) DimmedKeyAlpha else 1f),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(max) { index ->
                val lit = level != null && index < level
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .then(if (onPick != null) Modifier.focusRing(RoundedCornerShape(4.dp)).clickable(role = Role.Button) { onPick(index + 1) } else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (lit) Brush.verticalGradient(listOf(colors.powerKeyTop, colors.powerKeyBottom))
                                else SolidColor(colors.containerHigh)
                            )
                    )
                }
            }
        }
        Text(
            level?.toString() ?: "—",
            style = MaterialTheme.typography.titleLarge,
            color = colors.accent,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        RubberKey(onClick = { onStep(+1) }, modifier = Modifier.size(LevelStepperKeySize), shape = keyShape, enabled = level != null || stepsWithoutLevel) {
            Icon(KeyIcons.Plus, contentDescription = increaseDescription, modifier = Modifier.size(20.dp))
        }
    }
}
