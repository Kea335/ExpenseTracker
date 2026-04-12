package com.example.expensetracker.presentation.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AbstractChart(
    modifier: Modifier = Modifier,
    data: List<Pair<Color, Double>>
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(2000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rotation"
    )

    val total = data.sumOf { it.second }.toFloat()
    val proportions = if (total == 0f) listOf(1f) else data.map { (it.second / total).toFloat() }
    val colors = if (total == 0f) listOf(Color.Gray) else data.map { it.first }

    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2, size.height / 2)
            val baseRadius = size.minDimension / 4
            
            rotate(rotation, center) {
                proportions.forEachIndexed { index, prop ->
                    val color = colors.getOrElse(index) { Color.Gray }
                    val orbitRadius = baseRadius * (1f + index * 0.3f) * pulseScale
                    
                    drawCircle(
                        brush = Brush.sweepGradient(
                            colors = listOf(color.copy(alpha = 0.1f), color, color.copy(alpha = 0.1f)),
                            center = center
                        ),
                        radius = orbitRadius,
                        center = center,
                        style = Stroke(width = 4f)
                    )
                    
                    val angle = (rotation * (1 + index * 0.5f)) % 360f
                    val angleRad = Math.toRadians(angle.toDouble()).toFloat()
                    val dotX = center.x + orbitRadius * cos(angleRad)
                    val dotY = center.y + orbitRadius * sin(angleRad)
                    
                    drawCircle(
                        color = color,
                        radius = 8f,
                        center = Offset(dotX, dotY)
                    )
                    
                    drawCircle(
                        color = color.copy(alpha = 0.3f),
                        radius = 15f * pulseScale,
                        center = Offset(dotX, dotY)
                    )
                }
            }
            
            // Central glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFFF2B6D).copy(alpha = 0.3f), Color.Transparent),
                    center = center,
                    radius = baseRadius * 2f
                ),
                radius = baseRadius * 2f,
                center = center
            )
        }
    }
}
