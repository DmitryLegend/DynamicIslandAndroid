package dev.dynamicisland

import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class Track(
    val title: String,
    val artist: String,
    val cover: Bitmap?,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val updatedAt: Long,
)

/**
 * One shared source of truth between the notification listener and the island overlay.
 * The original DynamicIsland.MediaService does the same job on Windows.
 */
object MediaHub {
    private val _track = MutableStateFlow<Track?>(null)
    val track: StateFlow<Track?> = _track.asStateFlow()

    private var controller: MediaController? = null
    private var callback: MediaController.Callback? = null

    fun attach(next: MediaController?) {
        runCatching { callback?.let { controller?.unregisterCallback(it) } }
        controller = next
        callback = null
        if (next == null) {
            _track.value = null
            return
        }

        val listener = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
            override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
            override fun onSessionDestroyed() = attach(null)
        }
        callback = listener
        runCatching { next.registerCallback(listener) }
        publish()
    }

    private fun publish() {
        val media = controller ?: return
        runCatching {
            val metadata = media.metadata ?: return
            val state = media.playbackState
            _track.value = Track(
                title = metadata.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
                    ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                cover = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                    ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART),
                playing = state?.state == PlaybackState.STATE_PLAYING,
                positionMs = state?.position ?: 0L,
                durationMs = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION),
                updatedAt = SystemClock.elapsedRealtime(),
            )
        }
    }

    fun toggle() {
        val media = controller ?: return
        runCatching {
            if (media.playbackState?.state == PlaybackState.STATE_PLAYING) media.transportControls.pause()
            else media.transportControls.play()
        }
    }

    fun next() {
        runCatching { controller?.transportControls?.skipToNext() }
    }

    fun previous() {
        runCatching { controller?.transportControls?.skipToPrevious() }
    }

    fun seek(fraction: Float) {
        val media = controller ?: return
        runCatching {
            val duration = media.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: return
            if (duration > 0) media.transportControls.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
        }
    }
}
