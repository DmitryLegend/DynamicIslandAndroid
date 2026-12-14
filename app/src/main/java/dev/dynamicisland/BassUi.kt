package dev.dynamicisland

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp

/**
 * A small Bass cat, the mascot of the original app: blinks and twitches an ear when idle,
 * closed eyes on pause, and the eyes become equalizer bars in the accent color under music.
 */
@Composable
fun BassCat(music: Boolean, playing: Boolean, accent: Color) {
    val transition = rememberInfiniteTransition()
    val breathe by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Reverse),
    )
    val twitch by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 5200
                0f at 0
                0f at 4600
                1f at 4750
                0f at 4900
                0f at 5200
            },
        ),
    )
    val blink by transition.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            keyframes {
                durationMillis = 4200
                0f at 0
                0f at 3800
                1f at 3900
                0f at 4000
                0f at 4200
            },
        ),
    )
    val barA by transition.animateFloat(
        0.3f, 1f,
        infiniteRepeatable(tween(280, easing = LinearEasing), RepeatMode.Reverse),
    )
    val barB by transition.animateFloat(
        0.3f, 1f,
        infiniteRepeatable(tween(390, easing = LinearEasing), RepeatMode.Reverse),
    )

    Canvas(Modifier.size(width = 30.dp, height = 24.dp)) {
        val w = size.width
        val h = size.height
        val fur = Color(0xFFEDEDED)
        val dark = Color(0xFF141414)
        val sway = (breathe - 0.5f) * 2f * (if (music && playing) 3f else 1f)

        rotate(sway, pivot = Offset(w / 2, h * 0.75f)) {
            // Ears, the right one twitches now and then.
            drawPath(Path().apply {
                moveTo(w * 0.14f, h * 0.5f)
                lineTo(w * 0.2f, h * 0.06f)
                lineTo(w * 0.42f, h * 0.32f)
                close()
            }, fur)
            drawPath(Path().apply {
                moveTo(w * 0.86f, h * 0.5f)
                lineTo(w * 0.8f - twitch * w * 0.05f, h * 0.06f + twitch * h * 0.04f)
                lineTo(w * 0.58f, h * 0.32f)
                close()
            }, fur)

            // Head and cheeks.
            drawCircle(fur, radius = w * 0.33f, center = Offset(w * 0.5f, h * 0.62f))
            drawCircle(fur, radius = w * 0.17f, center = Offset(w * 0.28f, h * 0.74f))
            drawCircle(fur, radius = w * 0.17f, center = Offset(w * 0.72f, h * 0.74f))

            // Eyes.
            when {
                music && playing -> {
                    eyeBar(w, h, w * 0.36f, barA, accent)
                    eyeBar(w, h, w * 0.64f, barB, accent)
                }
                music -> {
                    for (x in listOf(0.36f, 0.64f)) {
                        drawLine(
                            dark, Offset(w * (x - 0.06f), h * 0.6f), Offset(w * (x + 0.06f), h * 0.6f),
                            strokeWidth = w * 0.03f, cap = StrokeCap.Round,
                        )
                    }
                }
                else -> {
                    val height = h * 0.13f * (1f - blink * 0.9f) + 1f
                    for (x in listOf(0.36f, 0.64f)) {
                        drawOval(
                            dark,
                            topLeft = Offset(w * x - w * 0.045f, h * 0.57f),
                            size = Size(w * 0.09f, height),
                        )
                    }
                }
            }

            // Nose and whiskers.
            drawPath(Path().apply {
                moveTo(w * 0.46f, h * 0.7f)
                lineTo(w * 0.54f, h * 0.7f)
                lineTo(w * 0.5f, h * 0.77f)
                close()
            }, Color(0xFFC07070))
            for (i in 0 until 2) {
                val y = h * (0.68f + i * 0.08f)
                drawLine(Color(0x66FFFFFF), Offset(w * 0.04f, y), Offset(w * 0.24f, y + h * 0.02f), strokeWidth = 1f)
                drawLine(Color(0x66FFFFFF), Offset(w * 0.96f, y), Offset(w * 0.76f, y + h * 0.02f), strokeWidth = 1f)
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.eyeBar(
    w: Float,
    h: Float,
    x: Float,
    level: Float,
    tint: Color,
) {
    val half = h * 0.09f * level
    drawRoundRect(
        tint,
        topLeft = Offset(w * x - w * 0.035f, h * 0.6f - half),
        size = Size(w * 0.07f, half * 2),
        cornerRadius = CornerRadius(w * 0.035f),
    )
}
