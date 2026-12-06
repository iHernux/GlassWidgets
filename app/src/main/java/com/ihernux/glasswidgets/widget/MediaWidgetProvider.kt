package com.ihernux.glasswidgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Bundle
import android.provider.Settings
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.media.GlassNotificationListener
import com.ihernux.glasswidgets.media.MediaSessionFilter
import com.ihernux.glasswidgets.media.MediaStateStore
import com.ihernux.glasswidgets.ui.MainActivity
import java.util.Locale

class MediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        GlassNotificationListener.syncFromActiveSessions(context, refreshWidgets = false)
        for (id in appWidgetIds) {
            updateWidget(context, manager, id)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == GlassNotificationListener.ACTION_PREV ||
            action == GlassNotificationListener.ACTION_PLAY_PAUSE ||
            action == GlassNotificationListener.ACTION_NEXT
        ) {
            GlassNotificationListener.dispatchTransportAction(context, action)
            updateAll(context)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, MediaWidgetProvider::class.java))
            for (id in ids) {
                updateWidget(context, mgr, id)
            }
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            optionsOverride: Bundle? = null,
        ) {
            val config = ThemeStore.load(context)
            val rv = RemoteViews(context.packageName, R.layout.widget_media)
            val bg = WidgetSupport.renderCardBackground(
                context = context,
                manager = manager,
                widgetId = widgetId,
                defaultWidthDp = 320,
                defaultHeightDp = 74,
                config = config,
                optionsOverride = optionsOverride,
            )
            rv.setImageViewBitmap(R.id.widget_bg, bg)

            val hasAccess = MediaStateStore.isNotificationAccessEnabled(context)
            val snap = MediaStateStore.load(context)
            val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)

            if (!hasAccess) {
                rv.setTextViewText(R.id.media_title, if (isTr) "Medya Erişimi Aç" else "Enable Media Access")
                rv.setTextViewText(R.id.media_artist, if (isTr) "YouTube Music senkronu için dokun" else "Tap to grant notification access")
                rv.setImageViewResource(R.id.media_art, R.drawable.ic_music_note)
                rv.setImageViewResource(R.id.btn_play_pause, R.drawable.ic_play)
                val settingsIntent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                val settingsPi = WidgetSupport.activityPendingIntent(context, 100 + widgetId, settingsIntent)
                rv.setOnClickPendingIntent(R.id.media_info_area, settingsPi)
                rv.setOnClickPendingIntent(R.id.btn_prev, settingsPi)
                rv.setOnClickPendingIntent(R.id.btn_play_pause, settingsPi)
                rv.setOnClickPendingIntent(R.id.btn_next, settingsPi)
            } else {
                val (idleTitle, idleSubtitle) = idleLabels(config.mediaSourceMode, isTr)
                val title = snap.title.ifBlank { idleTitle }
                val artist = snap.artist.ifBlank { idleSubtitle }
                rv.setTextViewText(R.id.media_title, title)
                rv.setTextViewText(R.id.media_artist, artist)

                val art = if (snap.hasArt) MediaStateStore.loadArtBitmap(context) else null
                if (art != null) {
                    rv.setImageViewBitmap(R.id.media_art, roundCorners(art, 18f))
                } else {
                    rv.setImageViewResource(R.id.media_art, R.drawable.ic_music_note)
                }

                rv.setImageViewResource(
                    R.id.btn_play_pause,
                    if (snap.isPlaying) R.drawable.ic_pause else R.drawable.ic_play,
                )

                val launch = resolveLaunchIntent(context, snap.packageName, config.mediaSourceMode)
                rv.setOnClickPendingIntent(
                    R.id.media_info_area,
                    WidgetSupport.activityPendingIntent(context, 100 + widgetId, launch),
                )
                rv.setOnClickPendingIntent(
                    R.id.btn_prev,
                    WidgetSupport.broadcastPendingIntent(context, 201, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_PREV),
                )
                rv.setOnClickPendingIntent(
                    R.id.btn_play_pause,
                    WidgetSupport.broadcastPendingIntent(context, 202, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_PLAY_PAUSE),
                )
                rv.setOnClickPendingIntent(
                    R.id.btn_next,
                    WidgetSupport.broadcastPendingIntent(context, 203, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_NEXT),
                )
            }

            manager.updateAppWidget(widgetId, rv)
        }

        private fun idleLabels(mode: String, isTr: Boolean): Pair<String, String> = when (mode) {
            ThemeConfig.MEDIA_SOURCE_MUSIC_APPS -> {
                if (isTr) "Müzik Çalar" to "Müzik bekleniyor" else "Music Player" to "Waiting for music"
            }
            ThemeConfig.MEDIA_SOURCE_ANY -> {
                if (isTr) "Medya" to "Aktif oynatma yok" else "Media" to "Nothing playing"
            }
            else -> {
                "YouTube Music" to if (isTr) "Çalmaya hazır" else "Ready to play"
            }
        }

        private fun resolveLaunchIntent(context: Context, snapshotPkg: String, mode: String): Intent {
            val pm = context.packageManager
            val cleanPkg = snapshotPkg.trim()
            val bySnapshot = if (cleanPkg.isNotEmpty()) pm.getLaunchIntentForPackage(cleanPkg) else null
            val fallbackYtm = if (bySnapshot == null && (cleanPkg.isEmpty() || mode == ThemeConfig.MEDIA_SOURCE_YT_MUSIC)) {
                pm.getLaunchIntentForPackage(MediaSessionFilter.YT_MUSIC_PKG)
            } else {
                null
            }
            val intent = bySnapshot ?: fallbackYtm ?: Intent(context, MainActivity::class.java)
            return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        private fun roundCorners(src: Bitmap, radius: Float): Bitmap {
            val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val rect = RectF(0f, 0f, src.width.toFloat(), src.height.toFloat())
            canvas.drawRoundRect(rect, radius, radius, paint)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            canvas.drawBitmap(src, 0f, 0f, paint)
            return out
        }
    }
}
