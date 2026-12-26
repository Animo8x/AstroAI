package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Crisp geometric AstroAI celestial emblem rendered natively in Compose Canvas.
 */
@Composable
fun AstroBrandMark(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.42f
        val inner = r * 0.24f

        val starPath = Path().apply {
            moveTo(cx, cy - r)
            lineTo(cx + inner, cy - inner)
            lineTo(cx + r, cy)
            lineTo(cx + inner, cy + inner)
            lineTo(cx, cy + r)
            lineTo(cx - inner, cy + inner)
            lineTo(cx - r, cy)
            lineTo(cx - inner, cy - inner)
            close()
        }
        drawPath(starPath, color = tint)

        rotate(degrees = -28f, pivot = Offset(cx, cy)) {
            drawOval(
                color = tint.copy(alpha = 0.72f),
                topLeft = Offset(cx - r * 1.15f, cy - r * 0.38f),
                size = Size(r * 2.3f, r * 0.76f),
                style = Stroke(width = maxOf(1.5f, w * 0.06f), cap = StrokeCap.Round)
            )
        }
    }
}
