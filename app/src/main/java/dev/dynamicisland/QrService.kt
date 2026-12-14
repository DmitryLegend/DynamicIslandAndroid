package dev.dynamicisland

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.Image
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.widget.Toast

/**
 * Takes one screenshot through MediaProjection and looks for a QR code in it.
 * On success the text goes to the clipboard and to an island notice.
 * Runs as a short-lived foreground service, as Android 14 requires for capture.
 */
class QrService : Service() {
    companion object {
        const val EXTRA_RESULT = "result"
        const val EXTRA_DATA = "data"
        private const val ID = 2
        private const val CHANNEL = "qr"
        private const val MaxFrames = 6
    }

    private val main = Handler(Looper.getMainLooper())
    private val worker = HandlerThread("qr-scan").apply { start() }
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var reader: ImageReader? = null
    private var frames = 0
    private var done = false

    private val stopCallback = object : MediaProjection.Callback() {
        override fun onStop() = stopSelf()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = intent?.getIntExtra(EXTRA_RESULT, Activity.RESULT_CANCELED) ?: Activity.RESULT_CANCELED
        @Suppress("DEPRECATION")
        val data = intent?.getParcelableExtra<Intent>(EXTRA_DATA)

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
        } else {
            startForeground(ID, notification())
        }
        if (result != Activity.RESULT_OK || data == null) {
            stopSelf()
            return START_NOT_STICKY
        }
        capture(result, data)
        return START_NOT_STICKY
    }

    private fun capture(result: Int, data: Intent) {
        val metrics = resources.displayMetrics
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val image = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 3)
        reader = image

        val manager = getSystemService(MediaProjectionManager::class.java)
        val media = manager.getMediaProjection(result, data) ?: run {
            stopSelf()
            return
        }
        projection = media
        media.registerCallback(stopCallback, main)
        display = media.createVirtualDisplay(
            "qr", width, height, metrics.densityDpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, image.surface, null, Handler(worker.looper),
        )

        image.setOnImageAvailableListener({ source ->
            if (done) return@setOnImageAvailableListener
            val frame = source.acquireLatestImage() ?: return@setOnImageAvailableListener
            val bitmap = try {
                toBitmap(frame, width, height)
            } finally {
                frame.close()
            }
            val text = decode(bitmap)
            frames++
            if (text != null || frames >= MaxFrames) finish(text)
        }, Handler(worker.looper))
    }

    private fun toBitmap(frame: Image, width: Int, height: Int): Bitmap {
        val plane = frame.planes[0]
        val buffer = plane.buffer
        val pixelStride = plane.pixelStride
        val rowStride = plane.rowStride
        val rowPadding = rowStride - pixelStride * width
        val padded = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
        padded.copyPixelsFromBuffer(buffer)
        val bitmap = Bitmap.createBitmap(padded, 0, 0, width, height)
        padded.recycle()
        return bitmap
    }

    private fun decode(bitmap: Bitmap): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        bitmap.recycle()
        return QrDecoder.decode(pixels, width, height)
    }

    private fun finish(text: String?) {
        done = true
        main.post {
            if (text != null) {
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("QR", text))
                IslandState.notice = Notice(NoticeIcon.Qr, "QR-код скопирован", text.replace('\n', ' ').take(40))
                Toast.makeText(this, "QR-код скопирован", Toast.LENGTH_SHORT).show()
            } else {
                IslandState.notice = Notice(NoticeIcon.Qr, "QR-код не найден", "Попробуйте ещё раз")
                Toast.makeText(this, "QR-код не найден", Toast.LENGTH_SHORT).show()
            }
            stopSelf()
        }
    }

    private fun notification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "QR с экрана", NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_menu_search)
            .setContentTitle("QR-код с экрана")
            .setContentText("Снимаю экран…")
            .setOngoing(true)
            .build()
    }

    override fun onDestroy() {
        display?.release()
        projection?.unregisterCallback(stopCallback)
        projection?.stop()
        reader?.close()
        worker.quitSafely()
        super.onDestroy()
    }
}
