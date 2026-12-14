package dev.dynamicisland

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * Keeps the floating island alive as a foreground service.
 * The Compose overlay is the Android counterpart of the WPF MainWindow.
 */
class IslandService : LifecycleService(), SavedStateRegistryOwner {
    companion object {
        const val ACTION_STOP = "dev.dynamicisland.STOP"
        private const val CHANNEL = "island"
        private const val NOTIFICATION_ID = 1
    }

    private val savedState = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private lateinit var window: WindowManager
    private var view: ComposeView? = null

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        window = getSystemService(WindowManager::class.java)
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
                val track by MediaHub.track.collectAsState()
                MaterialTheme(colorScheme = darkColorScheme()) {
                    IslandRoot(
                        track = track,
                        onPlayPause = MediaHub::toggle,
                        onNext = MediaHub::next,
                        onPrevious = MediaHub::previous,
                        onSeek = MediaHub::seek,
                    )
                }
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
        view?.let { window.removeView(it) }
        view = null
        stopForeground(android.app.Service.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
