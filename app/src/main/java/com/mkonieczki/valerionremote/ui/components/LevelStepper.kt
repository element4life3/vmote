package com.mkonieczki.valerionremote.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mkonieczki.valerionremote.ui.MinTouchTarget
import com.mkonieczki.valerionremote.ui.theme.InkContainerHigh
import com.mkonieczki.valerionremote.ui.theme.LampOrange
import com.mkonieczki.valerionremote.ui.theme.PowerKeyBottom
import com.mkonieczki.valerionremote.ui.theme.PowerKeyTop

private val LevelStepperKeySize = 44.dp

/**
 * [LevelStepper]'s laid-out height: its −/+ keys are drawn 44dp but, like every RubberKey, padded
 * to the 48dp touch target, so the row takes 48dp.
 */
val LevelStepperHeight: Dp = maxOf(LevelStepperKeySize, MinTouchTarget.dp)

/**
 * − [level bar] N +. [level] null means unknown: both keys are disabled rather than stepping
 * from a made-up value.
 */
@Composable
fun LevelStepper(
    level: Int?,
    max: Int,
    onStep: (delta: Int) -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
    modifier: Modifier = Modifier,
) {
    val keyShape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        RubberKey(onClick = { onStep(-1) }, modifier = Modifier.size(LevelStepperKeySize), shape = keyShape, enabled = level != null) {
            Icon(KeyIcons.Minus, contentDescription = decreaseDescription, modifier = Modifier.size(20.dp))
        }
        // The ladder isn't a RubberKey (it's not clickable), so it dims itself; the −/+ keys dim
        // via RubberKey, and the number stays full-strength like the other readouts.
        val dimmed = LocalKeysDimmed.current
        Row(
            modifier = Modifier.weight(1f).height(16.dp).alpha(if (dimmed) DimmedKeyAlpha else 1f),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            repeat(max) { index ->
                val lit = level != null && index < level
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(3.dp))
                        .background(
                            if (lit) Brush.verticalGradient(listOf(PowerKeyTop, PowerKeyBottom))
                            else SolidColor(InkContainerHigh)
                        )
                )
            }
        }
        Text(
            level?.toString() ?: "—",
            style = MaterialTheme.typography.titleLarge,
            color = LampOrange,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 28.dp),
        )
        RubberKey(onClick = { onStep(+1) }, modifier = Modifier.size(LevelStepperKeySize), shape = keyShape, enabled = level != null) {
            Icon(KeyIcons.Plus, contentDescription = increaseDescription, modifier = Modifier.size(20.dp))
        }
    }
}
