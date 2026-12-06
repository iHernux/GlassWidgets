package com.ihernux.glasswidgets.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.widget.MediaWidgetProvider

class GlassNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            syncCurrentController()
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            syncCurrentController()
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
        sessionManager = mgr
        val cn = ComponentName(this, GlassNotificationListener::class.java)
        try {
            mgr.addOnActiveSessionsChangedListener(sessionsListener, cn)
            bindBestController(mgr.getActiveSessions(cn))
        } catch (_: SecurityException) {
            // Listener permission revoked between callbacks
        }
    }

    override fun onListenerDisconnected() {
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Session listener drives media state updates directly
    }

    private fun bindBestController(controllers: List<MediaController>?) {
        activeController?.unregisterCallback(controllerCallback)
        val chosen = pickController(controllers.orEmpty())
        activeController = chosen
        chosen?.registerCallback(controllerCallback)
        syncCurrentController()
    }

    private fun syncCurrentController() {
        val c = activeController
        if (c == null) {
            MediaStateStore.save(
                context = this,
                title = "",
                artist = "",
                packageName = YT_MUSIC_PKG,
                isPlaying = false,
                artBitmap = null,
                monochromeArt = true,
            )
            MediaWidgetProvider.updateAll(this)
            return
        }
        val meta = c.metadata
        val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val playing = c.playbackState?.state == PlaybackState.STATE_PLAYING
        val mono = ThemeStore.load(this).monochromeAlbumArt

        MediaStateStore.save(
            context = this,
            title = title,
            artist = artist,
            packageName = c.packageName,
            isPlaying = playing,
            artBitmap = art,
            monochromeArt = mono,
        )
        MediaWidgetProvider.updateAll(this)
    }

    companion object {
        const val YT_MUSIC_PKG = "com.google.android.apps.youtube.music"
        const val ACTION_PREV = "com.ihernux.glasswidgets.MEDIA_PREV"
        const val ACTION_PLAY_PAUSE = "com.ihernux.glasswidgets.MEDIA_PLAY_PAUSE"
        const val ACTION_NEXT = "com.ihernux.glasswidgets.MEDIA_NEXT"

        fun pickController(controllers: List<MediaController>): MediaController? {
            if (controllers.isEmpty()) return null
            return controllers.firstOrNull {
                it.packageName == YT_MUSIC_PKG && it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull {
                it.playbackState?.state == PlaybackState.STATE_PLAYING
            } ?: controllers.firstOrNull {
                it.packageName == YT_MUSIC_PKG
            } ?: controllers.firstOrNull()
        }

        fun dispatchTransportAction(context: Context, action: String) {
            if (!MediaStateStore.isNotificationAccessEnabled(context)) return
            val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val cn = ComponentName(context, GlassNotificationListener::class.java)
            val controllers = try {
                mgr.getActiveSessions(cn)
            } catch (_: SecurityException) {
                return
            }
            val controller = pickController(controllers) ?: return
            val controls = controller.transportControls
            when (action) {
                ACTION_PREV -> controls.skipToPrevious()
                ACTION_NEXT -> controls.skipToNext()
                ACTION_PLAY_PAUSE -> {
                    val isPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                    if (isPlaying) controls.pause() else controls.play()
                }
            }
        }
    }
}
