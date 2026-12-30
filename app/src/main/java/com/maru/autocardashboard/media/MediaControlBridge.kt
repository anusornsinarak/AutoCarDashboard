package com.maru.autocardashboard.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import com.maru.autocardashboard.util.CarLauncherUtils

data class NowPlayingState(
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val packageName: String = "",
    val hasActiveSession: Boolean = false
)

object MediaControlBridge {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var activeController: MediaController? = null
    private var uiListener: ((NowPlayingState) -> Unit)? = null

    @Volatile
    var currentState: NowPlayingState = NowPlayingState()
        private set

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            publishFromController(activeController)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            publishFromController(activeController)
        }

        override fun onSessionDestroyed() {
            activeController = null
            publish(NowPlayingState())
        }
    }

    fun setListener(listener: ((NowPlayingState) -> Unit)?) {
        uiListener = listener
        listener?.let { cb ->
            mainHandler.post { cb(currentState) }
        }
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val flat = ComponentName(context, NowPlayingListenerService::class.java).flattenToString()
        return enabled.contains(flat) || enabled.contains(context.packageName)
    }

    fun bindActiveSessions(sessions: List<MediaController>?) {
        val preferred = sessions?.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: sessions?.firstOrNull()

        if (activeController?.sessionToken != preferred?.sessionToken) {
            try {
                activeController?.unregisterCallback(controllerCallback)
            } catch (_: Exception) {
                // Ignore stale callback unregister
            }
            activeController = preferred
            try {
                activeController?.registerCallback(controllerCallback, mainHandler)
            } catch (_: Exception) {
                // Ignore callback register errors
            }
        }
        publishFromController(activeController)
    }

    fun refreshFromSystem(context: Context) {
        if (!isNotificationAccessGranted(context)) {
            publish(NowPlayingState())
            return
        }
        try {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            val component = ComponentName(context, NowPlayingListenerService::class.java)
            bindActiveSessions(manager?.getActiveSessions(component))
        } catch (_: SecurityException) {
            publish(NowPlayingState())
        }
    }

    fun playPause(context: Context) {
        val controller = activeController
        if (controller != null) {
            val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
            if (isPlaying) controller.transportControls.pause()
            else controller.transportControls.play()
        } else {
            sendMediaKeyFallback(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun skipNext(context: Context) {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            sendMediaKeyFallback(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun skipPrevious(context: Context) {
        val controller = activeController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            sendMediaKeyFallback(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    fun openActiveMusicApp(context: Context) {
        val pkg = currentState.packageName
        if (pkg.isNotBlank()) {
            val launch = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                try {
                    context.startActivity(launch)
                    return
                } catch (_: Exception) {
                    // Fall through to generic music launcher
                }
            }
        }
        CarLauncherUtils.openMusic(context)
    }

    fun clear() {
        try {
            activeController?.unregisterCallback(controllerCallback)
        } catch (_: Exception) {
            // Ignore cleanup failure
        }
        activeController = null
        publish(NowPlayingState())
    }

    private fun publishFromController(controller: MediaController?) {
        if (controller == null) {
            publish(NowPlayingState())
            return
        }
        val meta = controller.metadata
        val pb = controller.playbackState
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val duration = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val position = pb?.position ?: 0L
        val isPlaying = pb?.state == PlaybackState.STATE_PLAYING

        publish(
            NowPlayingState(
                title = title,
                artist = artist,
                albumArt = art,
                isPlaying = isPlaying,
                positionMs = position.coerceAtLeast(0L),
                durationMs = duration.coerceAtLeast(0L),
                packageName = controller.packageName.orEmpty(),
                hasActiveSession = true
            )
        )
    }

    private fun publish(newState: NowPlayingState) {
        currentState = newState
        mainHandler.post { uiListener?.invoke(newState) }
    }

    private fun sendMediaKeyFallback(context: Context, keyCode: Int) {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val eventTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }
}
