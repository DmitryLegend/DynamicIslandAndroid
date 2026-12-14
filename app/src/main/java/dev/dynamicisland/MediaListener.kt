package dev.dynamicisland

import android.content.ComponentName
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService

/**
 * Media sessions are only visible to a notification listener, so this service
 * hands the active sessions to MediaHub.
 */
class MediaListener : NotificationListenerService() {
    private var sessions: MediaSessionManager? = null
    private val component get() = ComponentName(this, MediaListener::class.java)
    private val changed = MediaSessionManager.OnActiveSessionsChangedListener { controllers -> MediaHub.sessions(controllers) }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val manager = getSystemService(MediaSessionManager::class.java) ?: return
        sessions = manager
        runCatching {
            manager.addOnActiveSessionsChangedListener(changed, component)
            MediaHub.sessions(manager.getActiveSessions(component))
        }
    }

    override fun onListenerDisconnected() {
        sessions?.let { manager -> runCatching { manager.removeOnActiveSessionsChangedListener(changed) } }
        sessions = null
        MediaHub.sessions(null)
        super.onListenerDisconnected()
    }
}
