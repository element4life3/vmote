package com.mkonieczki.valerionremote.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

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
        drawCircle(color = tint, radius = size.minDimension * 0.16f, style = Stroke(width = size.minDimension * 0.09f))
        val center = Offset(size.width * 0.5f, size.height * 0.5f)
        val outerRadius = size.minDimension * 0.44f
        val innerRadius = size.minDimension * 0.34f
        for (i in 0 until 8) {
            val angle = (i * 45.0) * (Math.PI / 180.0)
            val start = Offset(
                center.x + (innerRadius * cos(angle)).toFloat(),
                center.y + (innerRadius * sin(angle)).toFloat()
            )
            val end = Offset(
                center.x + (outerRadius * cos(angle)).toFloat(),
                center.y + (outerRadius * sin(angle)).toFloat()
            )
            drawLine(color = tint, start = start, end = end, strokeWidth = size.minDimension * 0.09f)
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
