package dev.dynamicisland

import android.content.ComponentName
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

/**
 * Media sessions are only visible to a notification listener, so this service
 * relays the currently playing session into MediaHub.
 */
class MediaListener : NotificationListenerService() {
    private var sessions: MediaSessionManager? = null
    private val component get() = ComponentName(this, MediaListener::class.java)
    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { controllers -> pick(controllers) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val manager = getSystemService(MediaSessionManager::class.java) ?: return
        sessions = manager
        runCatching {
            manager.addOnActiveSessionsChangedListener(changed, component)
            pick(manager.getActiveSessions(component))
        }
    }

    override fun onListenerDisconnected() {
        sessions?.let { manager -> runCatching { manager.removeOnActiveSessionsChangedListener(changed) } }
        sessions = null
        MediaHub.attach(null)
        super.onListenerDisconnected()
    }

    private fun pick(controllers: List<MediaController>?) {
        val playing = controllers?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        MediaHub.attach(playing ?: controllers?.firstOrNull())
    }
}
