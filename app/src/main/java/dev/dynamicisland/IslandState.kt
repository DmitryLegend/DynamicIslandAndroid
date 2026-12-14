package dev.dynamicisland

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class IslandPage { Compact, Player, Karaoke, Timer, Settings, Weather, Shelf }

enum class NoticeIcon { Charge, Wifi, Offline, Vpn, Bell, BatteryLow, Moon, Qr }

data class Notice(val icon: NoticeIcon, val title: String, val subtitle: String)

data class TimerSnapshot(val remainingMs: Long, val totalMs: Long, val running: Boolean, val ringing: Boolean)

data class Lyric(val timeMs: Long, val text: String)

data class UpdateSnapshot(val stage: Stage, val version: String = "", val percent: Int = 0) {
    enum class Stage { Idle, Checking, Latest, Available, Loading, Failed }
}

data class VolumeSnapshot(val level: Float)

/**
 * One observable state shared by the service (writer) and the Compose overlay (reader).
 * Keeping it in one object is the short Android equivalent of the many WPF views.
 */
object IslandState {
    var page by mutableStateOf(IslandPage.Compact)
    var track by mutableStateOf<Track?>(null)
    var sourceName by mutableStateOf("")
    var notice by mutableStateOf<Notice?>(null)
    var timer by mutableStateOf<TimerSnapshot?>(null)
    var lyrics by mutableStateOf<List<Lyric>?>(null)
    var accent by mutableStateOf(Color.White)
    var settings by mutableStateOf(SettingsSnapshot())
    var battery by mutableStateOf(-1)
    var charging by mutableStateOf(false)
    var volume by mutableStateOf<VolumeSnapshot?>(null)
    var doNotDisturb by mutableStateOf(false)
    var weather by mutableStateOf<WeatherReport?>(null)
    var shelf by mutableStateOf<List<ShelfItem>>(emptyList())
    var update by mutableStateOf(UpdateSnapshot(UpdateSnapshot.Stage.Idle))
}
