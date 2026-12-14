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
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs

val IslandBlack = Color.Black
val Muted = Color(0xFF9AA0A6)
val Red = Color(0xFFFF453A)
private val ClockFormat = DateTimeFormatter.ofPattern("HH:mm")

/**
 * The island itself: a compact pill that grows into a player, timer or settings page.
 * Mirrors the view switching of the original XAML MainWindow.
 */
@Composable
fun IslandRoot(host: IslandHost) {
    val page = IslandState.page
    val track = IslandState.track
    val timer = IslandState.timer
    val notice = IslandState.notice
    val expanded = page != IslandPage.Compact

    var stowed by remember { mutableStateOf(false) }
    val idle = page == IslandPage.Compact && track == null && timer == null &&
        notice == null && IslandState.volume == null && IslandState.settings.edge
    LaunchedEffect(idle) {
        if (!idle) {
            stowed = false
            return@LaunchedEffect
        }
        delay(4000)
        stowed = true
    }
    if (stowed) {
        Box(
            Modifier
                .width(64.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF1F1F1F))
                .clickable { stowed = false },
        )
        return
    }

    Box(contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 380.dp)
                .clip(RoundedCornerShape(if (expanded) 28.dp else 18.dp))
                .background(IslandBlack)
                .animateContentSize(),
        ) {
            Header(host)
            when (page) {
                IslandPage.Compact -> Unit
                IslandPage.Player -> PlayerBody(host)
                IslandPage.Karaoke -> KaraokeBody(host)
                IslandPage.Timer -> TimerBody(host)
                IslandPage.Settings -> SettingsBody(host)
                IslandPage.Weather -> WeatherBody(host)
                IslandPage.Shelf -> ShelfBody(host)
            }
        }
    }
}

@Composable
private fun Header(host: IslandHost) {
    val page = IslandState.page
    Row(
        modifier = Modifier
            .height(36.dp)
            .testTag("header")
            .clickable { host.tap() }
            .pointerInput(page) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragEnd = {
                        if (abs(dx) > abs(dy)) {
                            if (dx > 60) host.next() else if (dx < -60) host.previous()
                        } else if (dy > 40) {
                            host.expand()
                        } else if (dy < -40) {
                            host.collapse()
                        }
                    },
                    onDragCancel = { dx = 0f; dy = 0f },
                ) { change, amount ->
                    change.consume()
                    dx += amount.x
                    dy += amount.y
                }
            }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page == IslandPage.Compact || page == IslandPage.Player) PillContent()
        else PageHeaderContent(host, page)
    }
}

@Composable
private fun PillContent() {
    val timer = IslandState.timer
    val track = IslandState.track
    val notice = IslandState.notice
    val volume = IslandState.volume

    when {
        timer?.ringing == true -> RingContent()
        notice != null -> NoticeContent(notice)
        volume != null -> VolumeContent(volume)
        track != null -> {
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
            when {
                timer != null -> {
                    Spacer(Modifier.width(8.dp))
                    TimerChip(timer)
                }
                IslandState.settings.bass -> {
                    Spacer(Modifier.width(8.dp))
                    BassCat(music = true, playing = track.playing, accent = IslandState.accent)
                }
                track.playing -> {
                    Spacer(Modifier.width(8.dp))
                    Equalizer()
                }
            }
        }
        timer != null -> {
            ClockGlyph(Color.White)
            Spacer(Modifier.width(6.dp))
            TimerText(timer)
        }
        else -> {
            if (IslandState.settings.bass) {
                BassCat(music = false, playing = false, accent = IslandState.accent)
                Spacer(Modifier.width(6.dp))
            }
            if (IslandState.settings.clock) {
                if (IslandState.doNotDisturb) {
                    NoticeGlyph(NoticeIcon.Moon, Muted)
                    Spacer(Modifier.width(6.dp))
                }
                Text(ClockText(), color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                IslandState.weather?.let { weather ->
                    Spacer(Modifier.width(6.dp))
                    SkyGlyph(weather.sky, weather.night, Modifier.size(14.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("${weather.degrees}°", color = Muted, fontSize = 12.sp)
                }
            } else if (!IslandState.settings.bass) {
                Text("Dynamic Island", color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun NoticeContent(notice: Notice) {
    NoticeGlyph(notice.icon, Color.White)
    Spacer(Modifier.width(8.dp))
    Column {
        Text(notice.title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(notice.subtitle, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun VolumeContent(volume: VolumeSnapshot) {
    VolumeGlyph(volume.level, Color.White)
    Spacer(Modifier.width(8.dp))
    Box(
        Modifier
            .width(120.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(Color(0xFF2A2A2A)),
    ) {
        Box(Modifier.fillMaxWidth(volume.level).height(4.dp).background(Color.White))
    }
}

@Composable
fun VolumeGlyph(level: Float, tint: Color) {
    Canvas(Modifier.size(16.dp)) {
        val w = size.width
        val h = size.height
        val stroke = h * 0.09f
        drawPath(
            Path().apply {
                moveTo(0f, h * 0.35f)
                lineTo(w * 0.2f, h * 0.35f)
                lineTo(w * 0.45f, h * 0.1f)
                lineTo(w * 0.45f, h * 0.9f)
                lineTo(w * 0.2f, h * 0.65f)
                lineTo(0f, h * 0.65f)
                close()
            },
            tint,
        )
        if (level <= 0f) {
            drawLine(tint, Offset(w * 0.6f, h * 0.25f), Offset(w * 0.95f, h * 0.75f), strokeWidth = stroke, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.95f, h * 0.25f), Offset(w * 0.6f, h * 0.75f), strokeWidth = stroke, cap = StrokeCap.Round)
        } else {
            drawArc(tint, -50f, 100f, false, Offset(w * 0.4f, h * 0.3f), Size(w * 0.35f, h * 0.4f), style = Stroke(stroke, cap = StrokeCap.Round))
            if (level > 0.5f) {
                drawArc(tint, -50f, 100f, false, Offset(w * 0.4f, h * 0.15f), Size(w * 0.55f, h * 0.7f), style = Stroke(stroke, cap = StrokeCap.Round))
            }
        }
    }
}

@Composable
private fun RingContent() {
    val transition = rememberInfiniteTransition()
    val angle by transition.animateFloat(
        initialValue = -14f,
        targetValue = 14f,
        animationSpec = infiniteRepeatable(tween(150, easing = LinearEasing), RepeatMode.Reverse),
    )
    Box(Modifier.rotate(angle)) { NoticeGlyph(NoticeIcon.Bell, Color.White) }
    Spacer(Modifier.width(8.dp))
    Column {
        Text("Таймер", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text("Нажмите, чтобы остановить", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun TimerChip(timer: TimerSnapshot) {
    Box(
        Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xFF1F1F1F))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    ) {
        Text(
            formatTime(timer.remainingMs),
            color = if (timer.remainingMs < 10_000) Red else IslandState.accent,
            fontSize = 10.sp,
            fontFamily = FontFamily.Monospace,
        )
    }
}

@Composable
private fun TimerText(timer: TimerSnapshot) {
    Text(
        formatTime(timer.remainingMs),
        color = if (timer.remainingMs < 10_000) Red else Color.White,
        fontSize = 14.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
    )
    if (!timer.running) {
        Spacer(Modifier.width(6.dp))
        Text("пауза", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun PageHeaderContent(host: IslandHost, page: IslandPage) {
    val title = when (page) {
        IslandPage.Karaoke -> "Текст песни"
        IslandPage.Timer -> "Таймер"
        IslandPage.Settings -> "Настройки"
        IslandPage.Weather -> "Погода"
        IslandPage.Shelf -> "Полка"
        else -> ""
    }
    Box(
        Modifier
            .clip(RoundedCornerShape(percent = 50))
            .clickable { host.back() }
            .padding(4.dp),
    ) { BackGlyph() }
    Spacer(Modifier.width(6.dp))
    Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun PlayerBody(host: IslandHost) {
    val track = IslandState.track
    if (track == null) {
        Hint(if (IslandState.timer != null) "Таймер идёт" else "Нет музыки")
        return
    }

    val accent = IslandState.accent
    val position = rememberPosition(track)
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
                SourceChip(host)
            }
        }

        if (track.durationMs > 0) {
            Spacer(Modifier.height(10.dp))
            ProgressBar(position, track.durationMs, accent) { host.seek(it) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatTime(position), color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                Text(formatTime(track.durationMs), color = Muted, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
            }
        }

        LyricPreview(position)

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Control({ host.previous() }) { PreviousGlyph() }
            Control({ host.playPause() }) { if (track.playing) PauseGlyph() else PlayGlyph() }
            Control({ host.next() }) { NextGlyph() }
        }

        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Action({ host.openPage(IslandPage.Timer) }) { tint -> ClockGlyph(tint) }
            Action({ host.openPage(IslandPage.Karaoke) }) { tint -> LinesGlyph(tint) }
            Action({ host.openPage(IslandPage.Settings) }) { tint -> GearGlyph(tint) }
        }
    }
}

@Composable
private fun SourceChip(host: IslandHost) {
    val name = IslandState.sourceName
    if (name.isEmpty()) return
    Spacer(Modifier.height(2.dp))
    Text(
        name,
        color = Muted,
        fontSize = 10.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xFF1A1A1A))
            .clickable { host.switchSource() }
            .padding(horizontal = 6.dp, vertical = 1.dp),
    )
}

@Composable
private fun LyricPreview(positionMs: Long) {
    val lines = IslandState.lyrics ?: return
    val index = LyricsClient.indexAt(lines, positionMs)
    if (index < 0) return
    Spacer(Modifier.height(8.dp))
    Text(
        lines[index].text,
        color = Color.White.copy(alpha = 0.9f),
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
fun ProgressBar(positionMs: Long, durationMs: Long, accent: Color, onSeek: (Float) -> Unit) {
    val fraction = (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(16.dp)
            .pointerInput(durationMs) { detectTapGestures { at -> onSeek(at.x / size.width) } },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFF2A2A2A)))
        Box(Modifier.fillMaxWidth(fraction).height(4.dp).clip(RoundedCornerShape(2.dp)).background(accent))
    }
}

/** Interpolates the media position between MediaHub updates. */
@Composable
fun rememberPosition(track: Track): Long {
    var position by remember(track) { mutableStateOf(track.positionMs) }
    LaunchedEffect(track) {
        while (track.playing) {
            val now = SystemClock.elapsedRealtime()
            position = if (track.durationMs > 0) {
                (track.positionMs + (now - track.updatedAt)).coerceIn(0L, track.durationMs)
            } else {
                track.positionMs
            }
            delay(250)
        }
        position = track.positionMs
    }
    return position
}

fun formatTime(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

@Composable
fun Cover(bitmap: android.graphics.Bitmap?, size: Dp) {
    val image = remember(bitmap) { bitmap?.asImageBitmap() }
    val shape = RoundedCornerShape(percent = 25)
    if (image != null) {
        Image(bitmap = image, contentDescription = null, modifier = Modifier.size(size).clip(shape))
    } else {
        Box(Modifier.size(size).clip(shape).background(Color(0xFF242424)))
    }
}

@Composable
fun Equalizer() {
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
fun Control(onClick: () -> Unit, glyph: @Composable () -> Unit) {
    Box(
        modifier = Modifier.size(40.dp).clip(RoundedCornerShape(percent = 50)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        glyph()
    }
}

@Composable
fun Action(onClick: () -> Unit, glyph: @Composable (Color) -> Unit) {
    Box(
        modifier = Modifier.size(32.dp).clip(RoundedCornerShape(percent = 50)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        glyph(Muted)
    }
}

@Composable
fun Glyph(onDraw: DrawScope.() -> Unit) {
    Canvas(Modifier.size(18.dp)) { onDraw() }
}

@Composable
fun PlayGlyph() = Glyph {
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
fun PauseGlyph() = Glyph {
    val bar = size.width / 3.2f
    drawRect(Color.White, size = Size(bar, size.height))
    drawRect(Color.White, topLeft = Offset(size.width - bar, 0f), size = Size(bar, size.height))
}

@Composable
fun PreviousGlyph() = Glyph {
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
fun NextGlyph() = Glyph {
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
fun ClockGlyph(tint: Color) {
    Canvas(Modifier.size(14.dp)) {
        val stroke = size.width * 0.09f
        val center = Offset(size.width / 2, size.height / 2)
        drawCircle(tint, radius = size.width / 2 - stroke, center = center, style = Stroke(width = stroke))
        drawLine(tint, center, Offset(center.x, center.y - size.height * 0.26f), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(tint, center, Offset(center.x + size.width * 0.18f, center.y), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun LinesGlyph(tint: Color) {
    Canvas(Modifier.size(16.dp)) {
        val stroke = size.height * 0.1f
        for (i in 0 until 3) {
            val y = size.height * (0.2f + i * 0.3f)
            drawLine(tint, Offset(0f, y), Offset(size.width * if (i == 1) 0.75f else 1f, y), strokeWidth = stroke, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun GearGlyph(tint: Color) {
    Canvas(Modifier.size(16.dp)) {
        val stroke = size.width * 0.09f
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.width * 0.3f
        drawCircle(tint, radius = radius, center = center, style = Stroke(width = stroke))
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val from = radius * 1.25f
            val to = radius * 1.7f
            drawLine(
                tint,
                Offset(center.x + (from * kotlin.math.cos(angle)).toFloat(), center.y + (from * kotlin.math.sin(angle)).toFloat()),
                Offset(center.x + (to * kotlin.math.cos(angle)).toFloat(), center.y + (to * kotlin.math.sin(angle)).toFloat()),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }
    }
}

@Composable
fun BackGlyph() {
    Canvas(Modifier.size(12.dp)) {
        val stroke = size.width * 0.12f
        drawLine(Color.White, Offset(size.width, 0f), Offset(0f, size.height / 2), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(Color.White, Offset(0f, size.height / 2), Offset(size.width, size.height), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
fun ClockText(): String {
    var time by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            time = LocalTime.now()
            delay(1000)
        }
    }
    return time.format(ClockFormat)
}

@Composable
fun NoticeGlyph(icon: NoticeIcon, tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val w = size.width
        val h = size.height
        val line = Stroke(width = h * 0.09f, cap = StrokeCap.Round)
        when (icon) {
            NoticeIcon.Charge -> drawPath(
                Path().apply {
                    moveTo(w * 0.55f, 0f)
                    lineTo(w * 0.2f, h * 0.55f)
                    lineTo(w * 0.45f, h * 0.55f)
                    lineTo(w * 0.4f, h)
                    lineTo(w * 0.8f, h * 0.45f)
                    lineTo(w * 0.55f, h * 0.45f)
                    close()
                },
                tint,
            )
            NoticeIcon.Wifi, NoticeIcon.Offline -> {
                drawArc(tint, -135f, 90f, false, Offset(w * 0.05f, h * 0.15f), Size(w * 0.9f, h * 0.9f), style = line)
                drawArc(tint, -135f, 90f, false, Offset(w * 0.25f, h * 0.4f), Size(w * 0.5f, h * 0.5f), style = line)
                drawCircle(tint, radius = w * 0.06f, center = Offset(w * 0.5f, h * 0.85f))
                if (icon == NoticeIcon.Offline) {
                    drawLine(tint, Offset(w * 0.1f, h * 0.05f), Offset(w * 0.9f, h * 0.95f), strokeWidth = line.width, cap = StrokeCap.Round)
                }
            }
            NoticeIcon.Vpn -> {
                drawPath(
                    Path().apply {
                        moveTo(w * 0.5f, 0f)
                        lineTo(w, h * 0.22f)
                        lineTo(w * 0.9f, h * 0.7f)
                        lineTo(w * 0.5f, h)
                        lineTo(w * 0.1f, h * 0.7f)
                        lineTo(0f, h * 0.22f)
                        close()
                    },
                    tint.copy(alpha = 0.25f),
                )
                drawLine(tint, Offset(w * 0.3f, h * 0.5f), Offset(w * 0.45f, h * 0.65f), strokeWidth = line.width, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.45f, h * 0.65f), Offset(w * 0.72f, h * 0.35f), strokeWidth = line.width, cap = StrokeCap.Round)
            }
            NoticeIcon.Bell -> {
                drawPath(
                    Path().apply {
                        moveTo(w * 0.2f, h * 0.75f)
                        lineTo(w * 0.3f, h * 0.6f)
                        lineTo(w * 0.3f, h * 0.35f)
                        quadraticBezierTo(w * 0.3f, 0f, w * 0.5f, 0f)
                        quadraticBezierTo(w * 0.7f, 0f, w * 0.7f, h * 0.35f)
                        lineTo(w * 0.7f, h * 0.6f)
                        lineTo(w * 0.8f, h * 0.75f)
                        close()
                    },
                    tint,
                )
                drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.86f))
            }
            NoticeIcon.BatteryLow -> {
                drawRoundRect(
                    tint,
                    topLeft = Offset(w * 0.05f, h * 0.28f),
                    size = Size(w * 0.78f, h * 0.45f),
                    cornerRadius = CornerRadius(h * 0.08f),
                    style = line,
                )
                drawRect(tint, topLeft = Offset(w * 0.88f, h * 0.42f), size = Size(w * 0.1f, h * 0.16f))
                drawRect(tint, topLeft = Offset(w * 0.12f, h * 0.36f), size = Size(w * 0.2f, h * 0.28f))
            }
            NoticeIcon.Moon -> {
                drawCircle(tint, radius = h * 0.42f, center = Offset(w * 0.5f, h * 0.5f))
                drawCircle(IslandBlack, radius = h * 0.42f, center = Offset(w * 0.68f, h * 0.32f))
            }
            NoticeIcon.Qr -> {
                val cell = w / 7f
                for ((fx, fy) in listOf(0f to 0f, 1f to 0f, 0f to 1f)) {
                    val x = fx * (w - cell * 2)
                    val y = fy * (h - cell * 2)
                    drawRect(tint, topLeft = Offset(x, y), size = Size(cell * 2, cell * 2), style = Stroke(cell * 0.4f))
                    drawRect(tint, topLeft = Offset(x + cell * 0.6f, y + cell * 0.6f), size = Size(cell * 0.8f, cell * 0.8f))
                }
                drawRect(tint, topLeft = Offset(cell * 3.4f, cell), size = Size(cell, cell))
                drawRect(tint, topLeft = Offset(cell * 5.4f, cell * 3.4f), size = Size(cell, cell))
                drawRect(tint, topLeft = Offset(cell * 1.2f, cell * 4.4f), size = Size(cell, cell))
                drawRect(tint, topLeft = Offset(cell * 3.4f, cell * 5.2f), size = Size(cell, cell))
                drawRect(tint, topLeft = Offset(cell * 5.6f, cell * 5.6f), size = Size(cell, cell))
            }
        }
    }
}
