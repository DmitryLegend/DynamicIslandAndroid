package dev.dynamicisland

import android.content.Context
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Countdown that lives with the service. It updates IslandState.timer so the UI
 * only ever reads one state object (the Android counterpart of Countdown + Alarm + Ring).
 */
class TimerController(private val context: Context, private val scope: CoroutineScope) {
    private var totalMs = 0L
    private var remainingMs = 0L
    private var endAt = 0L
    private var running = false
    private var ringing = false
    private var job: Job? = null
    private var ringtone: Ringtone? = null

    fun start(minutes: Int) {
        if (minutes <= 0) return
        stopRing()
        totalMs = minutes * 60_000L
        remainingMs = totalMs
        running = true
        endAt = SystemClock.elapsedRealtime() + remainingMs
        publish()
        tick()
    }

    fun toggle() {
        if (ringing) {
            silence()
            return
        }
        if (totalMs == 0L) return
        if (running) {
            remainingMs = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
            running = false
            job?.cancel()
        } else {
            endAt = SystemClock.elapsedRealtime() + remainingMs
            running = true
            tick()
        }
        publish()
    }

    fun stop() {
        job?.cancel()
        running = false
        totalMs = 0
        remainingMs = 0
        stopRing()
        publish()
    }

    fun silence() {
        ringing = false
        stopRing()
        totalMs = 0
        remainingMs = 0
        publish()
    }

    private fun tick() {
        job?.cancel()
        job = scope.launch {
            while (running) {
                remainingMs = (endAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
                if (remainingMs == 0L) {
                    running = false
                    ring()
                } else {
                    publish()
                    delay(200)
                }
            }
        }
    }

    private fun ring() {
        ringing = true
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        ringtone = RingtoneManager.getRingtone(context, uri)?.apply { play() }
        publish()
    }

    private fun stopRing() {
        ringtone?.stop()
        ringtone = null
    }

    private fun publish() {
        IslandState.timer = if (totalMs == 0L) null else TimerSnapshot(remainingMs, totalMs, running, ringing)
    }
}
