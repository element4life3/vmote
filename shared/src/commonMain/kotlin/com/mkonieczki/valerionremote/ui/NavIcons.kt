package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

@Composable
fun RemoteIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val stroke = Stroke(width = size.minDimension * 0.09f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(size.width * 0.28f, size.height * 0.05f),
            size = Size(size.width * 0.44f, size.height * 0.9f),
            cornerRadius = CornerRadius(size.width * 0.12f),
            style = stroke
        )
        drawCircle(color = tint, radius = size.minDimension * 0.06f, center = Offset(size.width * 0.5f, size.height * 0.28f))
        drawLine(
            color = tint,
            start = Offset(size.width * 0.42f, size.height * 0.78f),
            end = Offset(size.width * 0.58f, size.height * 0.78f),
            strokeWidth = size.minDimension * 0.09f
        )
    }
}

@Composable
fun PictureIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        // Contrast: an outlined circle with its right half filled.
        val radius = size.minDimension * 0.4f
        drawCircle(color = tint, radius = radius, style = Stroke(width = size.minDimension * 0.09f))
        drawArc(
            color = tint,
            startAngle = -90f,
            sweepAngle = 180f,
            useCenter = true,
            topLeft = Offset(center.x - radius, center.y - radius),
            size = Size(radius * 2, radius * 2),
        )
    }
}

@Composable
fun AdvancedIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        // Faders: three vertical slider tracks, each with a knob at a different level. Vertical so
        // it doesn't echo the Remote tab's horizontal-sliders Settings key.
        val unit = size.minDimension / 24f
        listOf(5.5f to 13.2f, 12f to 5.6f, 18.5f to 10.4f).forEach { (x, knobTop) ->
            drawLine(
                color = tint,
                start = Offset(x * unit, 2.6f * unit),
                end = Offset(x * unit, 21.4f * unit),
                strokeWidth = size.minDimension * 0.09f,
                cap = StrokeCap.Round,
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset((x - 2.9f) * unit, knobTop * unit),
                size = Size(5.8f * unit, 3.6f * unit),
                cornerRadius = CornerRadius(1.2f * unit),
            )
        }
    }
}

@Composable
fun LensStatusIcon(tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(22.dp)) {
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color = tint, radius = size.minDimension * 0.3f, center = center, style = Stroke(width = size.minDimension * 0.09f))
        drawLine(
            color = tint,
            start = Offset(size.width * 0.64f, size.height * 0.64f),
            end = Offset(size.width * 0.88f, size.height * 0.88f),
            strokeWidth = size.minDimension * 0.1f
        )
    }
}
