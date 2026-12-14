package dev.dynamicisland

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.location.Location
import android.location.LocationManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Keeps the floating island alive as a foreground service and owns every piece of
 * app state: media, timer, notices, lyrics, settings and updates.
 * It is the Android counterpart of App.xaml.cs + MainWindow.xaml.cs.
 */
class IslandService : LifecycleService(), SavedStateRegistryOwner, IslandHost {
    companion object {
        const val ACTION_STOP = "dev.dynamicisland.STOP"
        private const val CHANNEL = "island"
        private const val NOTIFICATION_ID = 1
    }

    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private lateinit var window: WindowManager
    private lateinit var settings: SettingsStore
    private lateinit var timer: TimerController
    private lateinit var notices: NoticeCenter
    private lateinit var shelf: Shelf
    private var view: ComposeView? = null
    private var lyricsJob: Job? = null
    private var updateJob: Job? = null
    private var volumeJob: Job? = null
    private var weatherJob: Job? = null
    private var lastWeatherAt = 0L
    private var currentUpdate: Update? = null
    private var lastVolume = -1

    private val volumeWatcher = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) = readVolume()
    }

    private val dndWatcher = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            IslandState.doNotDisturb =
                getSystemService(NotificationManager::class.java).currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        window = getSystemService(WindowManager::class.java)
        settings = SettingsStore(this)
        IslandState.settings = settings.read()
        shelf = Shelf(this)
        IslandState.shelf = shelf.items()
        timer = TimerController(this, lifecycleScope)
        notices = NoticeCenter(this, lifecycleScope)
        notices.start()
        lifecycleScope.launch { MediaHub.track.collect { onTrack(it) } }
        contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, volumeWatcher)
        readVolume(show = false)
        IslandState.doNotDisturb =
            getSystemService(NotificationManager::class.java).currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        registerReceiver(dndWatcher, IntentFilter(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED))

        lifecycleScope.launch {
            while (true) {
                refreshWeather()
                delay(15 * 60_000)
            }
        }

        createChannel()
        startForeground(NOTIFICATION_ID, notification())
        if (Settings.canDrawOverlays(this)) show()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_STOP) stopSelf()
        return START_STICKY
    }

    private fun show() {
        if (view != null) return
        val compose = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@IslandService)
            setViewTreeSavedStateRegistryOwner(this@IslandService)
            setContent {
                MaterialTheme(colorScheme = darkColorScheme()) { IslandRoot(this@IslandService) }
            }
        }
        val layout = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = statusBarHeight()
        }
        try {
            window.addView(compose, layout)
            view = compose
        } catch (ex: Exception) {
            Log.e("IslandService", "Cannot show the island overlay", ex)
            stopSelf()
        }
    }

    private fun statusBarHeight(): Int {
        val id = resources.getIdentifier("status_bar_height", "dimen", "android")
        val bar = if (id > 0) resources.getDimensionPixelSize(id) else 0
        return bar + (8 * resources.displayMetrics.density).toInt()
    }

    private fun onTrack(track: Track?) {
        IslandState.track = track
        if (track == null) {
            IslandState.lyrics = null
            IslandState.sourceName = ""
            return
        }
        IslandState.sourceName = runCatching {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(track.source, 0)).toString()
        }.getOrDefault("")
        refreshAccent()

        lyricsJob?.cancel()
        IslandState.lyrics = null
        if (!IslandState.settings.lyrics || track.title.isEmpty()) return
        lyricsJob = lifecycleScope.launch {
            val lines = LyricsClient.find(track.title, track.artist, track.durationMs)
            if (IslandState.track === track) IslandState.lyrics = lines
        }
    }

    private fun refreshAccent() {
        IslandState.accent = if (IslandState.settings.accent) accentOf(IslandState.track?.cover) else Color.White
    }

    private fun readVolume(show: Boolean = true) {
        val audio = getSystemService(AudioManager::class.java)
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val level = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (level == lastVolume) return
        lastVolume = level
        if (!show) return
        IslandState.volume = VolumeSnapshot(level.toFloat() / max)
        volumeJob?.cancel()
        volumeJob = lifecycleScope.launch {
            delay(1500)
            IslandState.volume = null
        }
    }

    private fun refreshWeather(force: Boolean = false) {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        if (!force && SystemClock.elapsedRealtime() - lastWeatherAt < 15 * 60_000) return
        lastWeatherAt = SystemClock.elapsedRealtime()
        weatherJob?.cancel()
        weatherJob = lifecycleScope.launch {
            val place = withContext(Dispatchers.IO) { lastLocation() } ?: return@launch
            IslandState.weather = WeatherClient.fetch(place.latitude, place.longitude)
        }
    }

    private fun lastLocation(): Location? {
        val manager = getSystemService(LocationManager::class.java)
        for (provider in listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.PASSIVE_PROVIDER)) {
            val found = runCatching { manager.getLastKnownLocation(provider) }.getOrNull()
            if (found != null) return found
        }
        return null
    }

    // IslandHost: everything the Compose island can ask for.

    override fun tap() {
        if (IslandState.timer?.ringing == true) {
            timer.silence()
            return
        }
        IslandState.page = when (IslandState.page) {
            IslandPage.Compact ->
                if (IslandState.track != null || IslandState.timer != null) IslandPage.Player else IslandPage.Compact
            else -> IslandPage.Compact
        }
    }

    override fun expand() {
        if (IslandState.page == IslandPage.Compact && (IslandState.track != null || IslandState.timer != null)) {
            IslandState.page = IslandPage.Player
        }
    }

    override fun collapse() {
        IslandState.page = IslandPage.Compact
    }

    override fun playPause() = MediaHub.toggle()

    override fun next() = MediaHub.next()

    override fun previous() = MediaHub.previous()

    override fun seek(fraction: Float) = MediaHub.seek(fraction)

    override fun seekTo(timeMs: Long) {
        val duration = IslandState.track?.durationMs ?: return
        if (duration > 0) MediaHub.seek(timeMs.toFloat() / duration)
    }

    override fun switchSource() = MediaHub.switch()

    override fun openPage(page: IslandPage) {
        IslandState.page = page
        if (page == IslandPage.Weather) refreshWeather(force = true)
        if (page == IslandPage.Shelf) IslandState.shelf = shelf.items()
    }

    override fun back() {
        IslandState.page = when {
            IslandState.page == IslandPage.Weather || IslandState.page == IslandPage.Shelf -> IslandPage.Settings
            IslandState.track != null || IslandState.timer != null -> IslandPage.Player
            else -> IslandPage.Compact
        }
    }

    override fun startTimer(minutes: Int) = timer.start(minutes)

    override fun toggleTimer() = timer.toggle()

    override fun stopTimer() = timer.stop()

    override fun silenceTimer() = timer.silence()

    override fun toggleSetting(setting: Setting) {
        IslandState.settings = settings.toggle(setting)
        when (setting) {
            Setting.Accent -> refreshAccent()
            Setting.Lyrics ->
                if (IslandState.settings.lyrics) onTrack(IslandState.track)
                else {
                    lyricsJob?.cancel()
                    IslandState.lyrics = null
                }
            else -> Unit
        }
    }

    override fun checkUpdate() {
        val stage = IslandState.update.stage
        if (stage == UpdateSnapshot.Stage.Checking || stage == UpdateSnapshot.Stage.Loading) return

        IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Checking)
        updateJob?.cancel()
        updateJob = lifecycleScope.launch {
            try {
                val found = Updater.check(BuildConfig.VERSION_NAME)
                currentUpdate = found
                IslandState.update = if (found == null) {
                    UpdateSnapshot(UpdateSnapshot.Stage.Latest)
                } else {
                    UpdateSnapshot(UpdateSnapshot.Stage.Available, found.version)
                }
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: Exception) {
                Log.w("IslandService", "Update check failed", ex)
                IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Failed)
            }
        }
    }

    override fun installUpdate() {
        val update = currentUpdate ?: return
        IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Loading, update.version)
        updateJob?.cancel()
        updateJob = lifecycleScope.launch {
            val file = Updater.download(this@IslandService, update) { percent ->
                IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Loading, update.version, percent)
            }
            if (file == null) {
                IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Failed, update.version)
                return@launch
            }
            IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Available, update.version)
            runCatching { Updater.install(this@IslandService, file) }
                .onFailure { IslandState.update = UpdateSnapshot(UpdateSnapshot.Stage.Failed, update.version) }
        }
    }

    override fun openShelfItem(item: ShelfItem) {
        runCatching {
            val uri = FileProvider.getUriForFile(this, packageName + ".files", File(item.path))
            startActivity(Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    override fun shareShelfItem(item: ShelfItem) {
        runCatching {
            val uri = FileProvider.getUriForFile(this, packageName + ".files", File(item.path))
            val send = Intent(Intent.ACTION_SEND).apply {
                type = item.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(send, "Поделиться").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    override fun removeShelfItem(item: ShelfItem) {
        shelf.remove(item)
        IslandState.shelf = shelf.items()
    }

    override fun scanQr() {
        runCatching {
            startActivity(Intent(this, QrCaptureActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Остров", NotificationManager.IMPORTANCE_LOW))
    }

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val stop = PendingIntent.getService(
            this, 1, Intent(this, IslandService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE,
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Dynamic Island")
            .setContentText("Остров работает")
            .setContentIntent(open)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Стоп", stop,
                ).build(),
            )
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        notices.stop()
        runCatching { contentResolver.unregisterContentObserver(volumeWatcher) }
        runCatching { unregisterReceiver(dndWatcher) }
        view?.let { window.removeView(it) }
        view = null
        stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
