package dev.dynamicisland

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun WeatherBody(host: IslandHost) {
    val weather = IslandState.weather
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        if (weather == null) {
            Hint("Нет данных о погоде")
            Text("Разрешите местоположение в настройках приложения.", color = Muted, fontSize = 11.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SkyGlyph(weather.sky, weather.night, Modifier.size(44.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("${weather.degrees}°", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "Ощущается как ${weather.feels}° · ветер ${weather.wind} м/с",
                        color = Muted,
                        fontSize = 11.sp,
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (hour in weather.hours) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${hour.at}:00", color = Muted, fontSize = 10.sp)
                        SkyGlyph(hour.sky, hour.night, Modifier.size(18.dp))
                        Text("${hour.degrees}°", color = Color.White, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SmallButton("Обновить") { host.openPage(IslandPage.Weather) }
    }
}

@Composable
fun SkyGlyph(sky: Sky, night: Boolean, modifier: Modifier = Modifier.size(20.dp)) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = w * 0.07f, cap = StrokeCap.Round)
        when (sky) {
            Sky.Clear -> if (night) {
                drawCircle(Color.White, radius = w * 0.3f, center = Offset(w * 0.45f, h * 0.5f))
                drawCircle(IslandBlack, radius = w * 0.3f, center = Offset(w * 0.62f, h * 0.35f))
            } else {
                sun(Offset(w * 0.5f, h * 0.5f), w * 0.2f)
            }
            Sky.Cloudy -> {
                sun(Offset(w * 0.4f, h * 0.35f), w * 0.16f)
                cloud(h * 0.12f)
            }
            Sky.Overcast -> {
                cloud(-h * 0.08f)
                cloud(h * 0.12f)
            }
            Sky.Fog -> for (i in 0 until 3) {
                val y = h * (0.3f + i * 0.2f)
                drawLine(
                    Color.White,
                    Offset(w * (0.15f + i * 0.05f), y),
                    Offset(w * (0.85f - i * 0.05f), y),
                    strokeWidth = stroke.width,
                    cap = StrokeCap.Round,
                )
            }
            Sky.Rain -> {
                cloud(-h * 0.1f)
                for (i in 0 until 3) {
                    drawLine(
                        Color.White,
                        Offset(w * (0.3f + i * 0.2f), h * 0.78f),
                        Offset(w * (0.25f + i * 0.2f), h * 0.95f),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round,
                    )
                }
            }
            Sky.Snow -> {
                cloud(-h * 0.1f)
                for (i in 0 until 3) drawCircle(Color.White, radius = w * 0.04f, center = Offset(w * (0.3f + i * 0.2f), h * 0.85f))
            }
            Sky.Storm -> {
                cloud(-h * 0.1f)
                drawPath(
                    Path().apply {
                        moveTo(w * 0.52f, h * 0.68f)
                        lineTo(w * 0.38f, h * 0.9f)
                        lineTo(w * 0.5f, h * 0.9f)
                        lineTo(w * 0.44f, h)
                        lineTo(w * 0.62f, h * 0.82f)
                        lineTo(w * 0.5f, h * 0.82f)
                        close()
                    },
                    Color.White,
                )
            }
        }
    }
}

private fun DrawScope.sun(center: Offset, radius: Float) {
    drawCircle(Color.White, radius = radius, center = center)
    for (i in 0 until 8) {
        val angle = Math.toRadians((i * 45).toDouble())
        val from = radius * 1.5f
        val to = radius * 2.1f
        drawLine(
            Color.White,
            Offset(center.x + (from * kotlin.math.cos(angle)).toFloat(), center.y + (from * kotlin.math.sin(angle)).toFloat()),
            Offset(center.x + (to * kotlin.math.cos(angle)).toFloat(), center.y + (to * kotlin.math.sin(angle)).toFloat()),
            strokeWidth = radius * 0.22f,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.cloud(offsetY: Float = 0f) {
    val w = size.width
    val h = size.height
    drawCircle(Color.White, radius = w * 0.15f, center = Offset(w * 0.32f, h * 0.55f + offsetY))
    drawCircle(Color.White, radius = w * 0.2f, center = Offset(w * 0.52f, h * 0.46f + offsetY))
    drawCircle(Color.White, radius = w * 0.13f, center = Offset(w * 0.7f, h * 0.56f + offsetY))
    drawRoundRect(
        Color.White,
        topLeft = Offset(w * 0.18f, h * 0.55f + offsetY),
        size = Size(w * 0.62f, h * 0.16f),
        cornerRadius = CornerRadius(h * 0.08f),
    )
}
