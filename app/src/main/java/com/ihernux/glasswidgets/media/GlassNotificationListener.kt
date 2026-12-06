package com.ihernux.glasswidgets.media

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.content.ContextCompat
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.widget.CalendarWidgetProvider
import com.ihernux.glasswidgets.widget.MediaWidgetProvider
import com.ihernux.glasswidgets.widget.ScreenTimeWidgetProvider
import java.lang.ref.WeakReference

class GlassNotificationListener : NotificationListenerService() {

    private var sessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var receiverRegistered = false
    private var lastUnlockRefreshMs = 0L

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        bindBestController(controllers, refreshWidgets = true)
    }

    private val controllerCallback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) {
            syncCurrentController(refreshWidgets = true)
        }

        override fun onMetadataChanged(metadata: MediaMetadata?) {
            syncCurrentController(refreshWidgets = true)
        }
    }

    private val systemEventsReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            val now = System.currentTimeMillis()
            when (action) {
                Intent.ACTION_USER_PRESENT -> {
                    if (now - lastUnlockRefreshMs >= 90_000L) {
                        lastUnlockRefreshMs = now
                        ScreenTimeWidgetProvider.updateAll(this@GlassNotificationListener)
                        CalendarWidgetProvider.updateAll(this@GlassNotificationListener)
                    }
                }
                Intent.ACTION_DATE_CHANGED -> {
                    ScreenTimeWidgetProvider.updateAll(this@GlassNotificationListener)
                    CalendarWidgetProvider.updateAll(this@GlassNotificationListener)
                }
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        activeInstance = WeakReference(this)
        val mgr = getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
        sessionManager = mgr
        val cn = ComponentName(this, GlassNotificationListener::class.java)
        if (mgr != null) {
            try {
                mgr.addOnActiveSessionsChangedListener(sessionsListener, cn)
                bindBestController(mgr.getActiveSessions(cn), refreshWidgets = true)
            } catch (_: SecurityException) {
                // Listener permission revoked between callbacks
            }
        }
        registerSystemReceiver()
    }

    override fun onListenerDisconnected() {
        activeInstance = null
        unregisterSystemReceiver()
        activeController?.unregisterCallback(controllerCallback)
        activeController = null
        try {
            sessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        super.onListenerDisconnected()
    }

    override fun onDestroy() {
        activeInstance = null
        unregisterSystemReceiver()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        // Session listener drives media state updates directly
    }

    private fun registerSystemReceiver() {
        if (receiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        try {
            ContextCompat.registerReceiver(
                this,
                systemEventsReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            receiverRegistered = true
        } catch (_: Exception) {
        }
    }

    private fun unregisterSystemReceiver() {
        if (!receiverRegistered) return
        try {
            unregisterReceiver(systemEventsReceiver)
        } catch (_: Exception) {
        } finally {
            receiverRegistered = false
        }
    }

    private fun rebindFromManager(refreshWidgets: Boolean) {
        val mgr = sessionManager
            ?: (getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager)
            ?: return
        sessionManager = mgr
        val cn = ComponentName(this, GlassNotificationListener::class.java)
        val controllers = try {
            mgr.getActiveSessions(cn)
        } catch (_: SecurityException) {
            return
        }
        bindBestController(controllers, refreshWidgets)
    }

    private fun bindBestController(controllers: List<MediaController>?, refreshWidgets: Boolean) {
        activeController?.unregisterCallback(controllerCallback)
        val config = ThemeStore.load(this)
        val chosen = pickController(controllers.orEmpty(), config.mediaSourceMode)
        activeController = chosen
        chosen?.registerCallback(controllerCallback)
        syncControllerState(this, chosen, config, refreshWidgets)
    }

    private fun syncCurrentController(refreshWidgets: Boolean) {
        val config = ThemeStore.load(this)
        syncControllerState(this, activeController, config, refreshWidgets)
    }

    companion object {
        const val YT_MUSIC_PKG = MediaSessionFilter.YT_MUSIC_PKG
        const val ACTION_PREV = "com.ihernux.glasswidgets.MEDIA_PREV"
        const val ACTION_PLAY_PAUSE = "com.ihernux.glasswidgets.MEDIA_PLAY_PAUSE"
        const val ACTION_NEXT = "com.ihernux.glasswidgets.MEDIA_NEXT"

        @Volatile
        private var activeInstance: WeakReference<GlassNotificationListener>? = null

        fun pickController(
            controllers: List<MediaController>,
            mode: String = ThemeConfig.MEDIA_SOURCE_YT_MUSIC,
        ): MediaController? {
            if (controllers.isEmpty()) return null
            val candidates = controllers.map {
                MediaSessionCandidate(
                    packageName = it.packageName.orEmpty(),
                    isPlaying = it.playbackState?.state == PlaybackState.STATE_PLAYING,
                )
            }
            val idx = MediaSessionFilter.selectIndex(candidates, mode) ?: return null
            return controllers.getOrNull(idx)
        }

        fun syncFromActiveSessions(context: Context, refreshWidgets: Boolean = false) {
            if (!MediaStateStore.isNotificationAccessEnabled(context)) return
            val listener = activeInstance?.get()
            if (listener != null) {
                listener.rebindFromManager(refreshWidgets)
                return
            }
            val mgr = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager ?: return
            val cn = ComponentName(context, GlassNotificationListener::class.java)
            val controllers = try {
                mgr.getActiveSessions(cn)
            } catch (_: SecurityException) {
                return
            }
            val config = ThemeStore.load(context)
            val chosen = pickController(controllers, config.mediaSourceMode)
            syncControllerState(context, chosen, config, refreshWidgets)
        }

        private fun syncControllerState(
            context: Context,
            controller: MediaController?,
            config: ThemeConfig,
            refreshWidgets: Boolean,
        ) {
            if (controller == null) {
                val defaultPkg = if (config.mediaSourceMode == ThemeConfig.MEDIA_SOURCE_YT_MUSIC) YT_MUSIC_PKG else ""
                MediaStateStore.save(
                    context = context,
                    title = "",
                    artist = "",
                    packageName = defaultPkg,
                    isPlaying = false,
                    artBitmap = null,
                    monochromeArt = config.monochromeAlbumArt,
                )
                if (refreshWidgets) {
                    MediaWidgetProvider.updateAll(context)
                }
                return
            }

            val meta = controller.metadata
            val title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
            val artist = meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
                ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                ?: ""
            val art = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
                ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
            val playing = controller.playbackState?.state == PlaybackState.STATE_PLAYING

            MediaStateStore.save(
                context = context,
                title = title,
                artist = artist,
                packageName = controller.packageName.orEmpty(),
                isPlaying = playing,
                artBitmap = art,
                monochromeArt = config.monochromeAlbumArt,
            )
            if (refreshWidgets) {
                MediaWidgetProvider.updateAll(context)
            }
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
            val mode = ThemeStore.load(context).mediaSourceMode
            val controller = pickController(controllers, mode) ?: return
            val controls = controller.transportControls
            when (action) {
                ACTION_PREV -> controls.skipToPrevious()
                ACTION_NEXT -> controls.skipToNext()
                ACTION_PLAY_PAUSE -> {
                    val wasPlaying = controller.playbackState?.state == PlaybackState.STATE_PLAYING
                    if (wasPlaying) controls.pause() else controls.play()
                    MediaStateStore.setPlaying(context, !wasPlaying)
                }
            }
        }
    }
}
