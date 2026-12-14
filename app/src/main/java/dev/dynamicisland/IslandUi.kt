package dev.dynamicisland

import android.os.SystemClock
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val IslandBlack = Color.Black
private val Muted = Color(0xFF9AA0A6)
private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The island itself: a compact pill that grows into a small player on tap.
 * Mirrors the Idle / Media / MediaBig states of the original XAML views.
 */
@Composable
fun IslandRoot(
    track: Track?,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    LaunchedEffect(track == null) { if (track == null) expanded = false }

    Box(contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(if (expanded) 28.dp else 18.dp))
                .background(IslandBlack)
                .clickable(enabled = track != null) { expanded = !expanded }
                .animateContentSize(),
        ) {
            Compact(track)
            if (expanded && track != null) Expanded(track, onPlayPause, onNext, onPrevious, onSeek)
        }
    }
}

@Composable
private fun Compact(track: Track?) {
    Row(
        modifier = Modifier.height(36.dp).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (track == null) {
            Text(ClockText(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            return@Row
        }
        Cover(track.cover, 24.dp)
        Spacer(Modifier.width(8.dp))
        Text(
            track.title.ifEmpty { track.artist },
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 150.dp),
        )
        if (track.playing) {
            Spacer(Modifier.width(8.dp))
            Equalizer()
        }
    }
}

@Composable
private fun Expanded(
    track: Track,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Float) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(track.cover, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title.ifEmpty { "Без названия" },
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(track.artist, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (track.durationMs > 0) {
            Spacer(Modifier.height(12.dp))
            Progress(track, onSeek)
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Control(onPrevious) { PreviousGlyph() }
            Control(onPlayPause) { if (track.playing) PauseGlyph() else PlayGlyph() }
            Control(onNext) { NextGlyph() }
        }
    }
}

@Composable
private fun Progress(track: Track, onSeek: (Float) -> Unit) {
    var now by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(track.playing) {
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(500)
        }
    }

    val position = if (track.playing) {
        (track.positionMs + (now - track.updatedAt)).coerceIn(0L, track.durationMs)
    } else {
        track.positionMs
    }
    val fraction = (position.toFloat() / track.durationMs).coerceIn(0f, 1f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .pointerInput(track.durationMs) { detectTapGestures { at -> onSeek(at.x / size.width) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2A2A2A)))
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color.White))
    }
}

@Composable
private fun Equalizer() {
    val transition = rememberInfiniteTransition()
    Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.height(14.dp)) {
        repeat(3) { index ->
            val level by transition.animateFloat(
                initialValue = 0.25f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(durationMillis = 320 + index * 90, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse,
                ),
            )
            Box(
                Modifier
                    .padding(horizontal = 1.dp)
                    .width(2.dp)
                    .fillMaxHeight(level)
                    .background(Color.White, RoundedCornerShape(1.dp)),
            )
        }
    }
}

@Composable
private fun Cover(bitmap: android.graphics.Bitmap?, size: Dp) {
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    val shape = RoundedCornerShape(percent = 25)
    if (image != null) {
        Image(bitmap = image, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(Modifier.size(size).clip(shape).background(Color(0xFF242424)))
    }
}

@Composable
private fun Control(onClick: () -> Unit, glyph: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(percent = 50)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        glyph()
    }
}

@Composable
private fun Glyph(onDraw: DrawScope.() -> Unit) {
    Canvas(Modifier.size(18.dp)) { onDraw() }
}

@Composable
private fun PlayGlyph() = Glyph {
    drawPath(
        Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, size.height / 2)
            lineTo(0f, size.height)
            close()
        },
        Color.White,
    )
}

@Composable
private fun PauseGlyph() = Glyph {
    val bar = size.width / 3.2f
    drawRect(Color.White, size = Size(bar, size.height))
    drawRect(Color.White, topLeft = Offset(size.width - bar, 0f), size = Size(bar, size.height))
}

@Composable
private fun PreviousGlyph() = Glyph {
    drawPath(
        Path().apply {
            moveTo(size.width, 0f)
            lineTo(0f, size.height / 2)
            lineTo(size.width, size.height)
            close()
        },
        Color.White,
    )
}

@Composable
private fun NextGlyph() = Glyph {
    drawPath(
        Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, size.height / 2)
            lineTo(0f, size.height)
            close()
        },
        Color.White,
    )
}

@Composable
private fun ClockText(): String {
    var time by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = LocalTime.now()
            delay(1000)
        }
    }
    return time.format(ClockFormat)
}
