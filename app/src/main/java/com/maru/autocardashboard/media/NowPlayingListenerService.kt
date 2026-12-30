package com.maru.autocardashboard.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.service.notification.NotificationListenerService

class NowPlayingListenerService : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers: List<MediaController>? ->
        MediaControlBridge.bindActiveSessions(controllers)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        try {
            val manager = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            sessionManager = manager
            val component = ComponentName(this, NowPlayingListenerService::class.java)
            manager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            MediaControlBridge.bindActiveSessions(manager?.getActiveSessions(component))
        } catch (_: SecurityException) {
            // Permission may not be active yet
        }
    }

    override fun onListenerDisconnected() {
        unregisterSafely()
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        unregisterSafely()
        super.onDestroy()
    }

    private fun unregisterSafely() {
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
        MediaControlBridge.clear()
    }
}
