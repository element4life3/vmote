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
        val stroke = Stroke(width = size.minDimension * 0.09f)
        drawCircle(color = tint, radius = size.minDimension * 0.42f, style = stroke)
        val dotRadius = size.minDimension * 0.06f
        listOf(0.5f to 0.22f, 0.75f to 0.42f, 0.65f to 0.68f, 0.35f to 0.68f, 0.25f to 0.42f).forEach { (fx, fy) ->
            drawCircle(color = tint, radius = dotRadius, center = Offset(size.width * fx, size.height * fy))
        }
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
