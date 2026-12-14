package dev.dynamicisland

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun KaraokeBody(host: IslandHost) {
    val track = IslandState.track
    val lines = IslandState.lyrics
    if (track == null || lines == null || lines.isEmpty()) {
        Hint(if (track == null) "Включите музыку" else "Текст не найден")
        return
    }

    val position = rememberPosition(track)
    val current = LyricsClient.indexAt(lines, position)
    val list = rememberLazyListState()
    LaunchedEffect(current) {
        if (current >= 0) list.animateScrollToItem((current - 2).coerceAtLeast(0))
    }
    LazyColumn(
        state = list,
        modifier = Modifier.fillMaxWidth().height(300.dp).padding(horizontal = 12.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        itemsIndexed(lines) { index, line ->
            Text(
                line.text,
                color = if (index == current) Color.White else Muted,
                fontSize = if (index == current) 16.sp else 14.sp,
                fontWeight = if (index == current) FontWeight.SemiBold else FontWeight.Normal,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { host.seekTo(line.timeMs) }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun TimerBody(host: IslandHost) {
    val timer = IslandState.timer
    var minutes by remember { mutableStateOf(25) }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        if (timer != null) {
            Text(
                formatTime(timer.remainingMs),
                color = if (timer.remainingMs < 10_000) Red else Color.White,
                fontSize = 34.sp,
                fontFamily = FontFamily.Monospace,
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SmallButton(if (timer.running) "Пауза" else "Продолжить") { host.toggleTimer() }
                SmallButton("Стоп") { host.stopTimer() }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (preset in listOf(5, 10, 25, 60)) {
                    val selected = preset == minutes
                    Box(
                        Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color.White else Color(0xFF1F1F1F))
                            .clickable { minutes = preset }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Text("$preset", color = if (selected) Color.Black else Color.White, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StepButton("−") { minutes = (minutes - 1).coerceAtLeast(1) }
                Text("$minutes мин", color = Color.White, fontSize = 18.sp, modifier = Modifier.padding(horizontal = 16.dp))
                StepButton("+") { minutes = (minutes + 1).coerceAtMost(99) }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = { host.startTimer(minutes) }, modifier = Modifier.fillMaxWidth()) {
                Text("Запустить")
            }
        }
    }
}

@Composable
fun SettingsBody(host: IslandHost) {
    val settings = IslandState.settings
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 12.dp)) {
        SettingRow("Акцент из обложки", settings.accent) { host.toggleSetting(Setting.Accent) }
        SettingRow("Текст песен", settings.lyrics) { host.toggleSetting(Setting.Lyrics) }
        SettingRow("Уведомления", settings.notices) { host.toggleSetting(Setting.Notices) }
        SettingRow("Часы", settings.clock) { host.toggleSetting(Setting.Clock) }
        SettingRow("Скрывать без музыки", settings.edge) { host.toggleSetting(Setting.Edge) }
        SettingRow("Кот Бас", settings.bass) { host.toggleSetting(Setting.Bass) }
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Погода", color = Color.White, modifier = Modifier.weight(1f))
            SmallButton("Открыть") { host.openPage(IslandPage.Weather) }
        }
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Полка", color = Color.White, modifier = Modifier.weight(1f))
            SmallButton("Открыть") { host.openPage(IslandPage.Shelf) }
        }
        Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("QR-код с экрана", color = Color.White, modifier = Modifier.weight(1f))
            SmallButton("Сканировать") { host.scanQr() }
        }
        Spacer(Modifier.height(6.dp))
        UpdateRow(host)
    }
}

@Composable
private fun SettingRow(label: String, checked: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(40.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun UpdateRow(host: IslandHost) {
    val update = IslandState.update
    Row(Modifier.fillMaxWidth().height(44.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                when (update.stage) {
                    UpdateSnapshot.Stage.Idle -> "Версия ${BuildConfig.VERSION_NAME}"
                    UpdateSnapshot.Stage.Checking -> "Проверяю обновление…"
                    UpdateSnapshot.Stage.Latest -> "Последняя версия"
                    UpdateSnapshot.Stage.Available -> "Доступна ${update.version}"
                    UpdateSnapshot.Stage.Loading -> "Загрузка ${update.percent}%"
                    UpdateSnapshot.Stage.Failed -> "Не удалось проверить"
                },
                color = Color.White,
                fontSize = 13.sp,
            )
        }
        when (update.stage) {
            UpdateSnapshot.Stage.Available -> SmallButton("Обновить") { host.installUpdate() }
            UpdateSnapshot.Stage.Loading -> Text("${update.percent}%", color = Muted, fontSize = 12.sp)
            UpdateSnapshot.Stage.Checking -> Text("…", color = Muted, fontSize = 12.sp)
            else -> SmallButton("Проверить") { host.checkUpdate() }
        }
    }
}

@Composable
fun SmallButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF1F1F1F))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(label, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(percent = 50))
            .background(Color(0xFF1F1F1F))
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 18.sp)
    }
}

@Composable
fun Hint(text: String) {
    Box(Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
        Text(text, color = Muted, fontSize = 13.sp)
    }
}
