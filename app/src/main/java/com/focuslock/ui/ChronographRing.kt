package com.focuslock.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.*

@Composable
fun ChronographRing(progress: Float, color: Color, pulse: Boolean, content: @Composable ColumnScope.() -> Unit) {
    val p by animateFloatAsState(progress, tween(400), label = "progress")
    val beat by rememberInfiniteTransition(label = "pulse").animateFloat(
        0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "beat")
    Box(Modifier.widthIn(max = 330.dp).fillMaxWidth(0.9f).aspectRatio(1f), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val a = if (pulse) beat else 1f
            val r = size.minDimension / 2
            drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.18f * a), Color.Transparent),
                center, r * 1.25f), r * 1.25f)
            repeat(60) { i ->
                val angle = i * PI.toFloat() / 30
                val dir = Offset(sin(angle), -cos(angle))
                val major = i % 5 == 0
                drawLine(Color.White.copy(alpha = if (major) 0.32f else 0.12f),
                    center + dir * (r - if (major) 10.dp.toPx() else 6.dp.toPx()), center + dir * r, 1.dp.toPx())
            }
            val arc = r - 22.dp.toPx()
            val box = Size(arc * 2, arc * 2)
            val corner = center - Offset(arc, arc)
            drawCircle(Hairline, arc, style = Stroke(5.dp.toPx()))
            if (p > 0f) {
                rotate(-90f) {
                    drawArc(Brush.sweepGradient(0f to color.copy(alpha = 0.15f), p to color.copy(alpha = a),
                        1f to color.copy(alpha = a), center = center),
                        0f, 360f * p, false, corner, box, style = Stroke(5.dp.toPx()))
                }
                val end = p * 2 * PI.toFloat()
                val tip = center + Offset(sin(end), -cos(end)) * arc
                drawCircle(color.copy(alpha = 0.25f * a), 11.dp.toPx(), tip)
                drawCircle(color.copy(alpha = a), 5.dp.toPx(), tip)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, content = content)
    }
}
