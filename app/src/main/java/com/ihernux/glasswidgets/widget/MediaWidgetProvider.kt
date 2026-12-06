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
import android.provider.Settings
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.media.GlassNotificationListener
import com.ihernux.glasswidgets.media.MediaStateStore
import java.util.Locale

class MediaWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, manager, id)
        }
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

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val config = ThemeStore.load(context)
            val rv = RemoteViews(context.packageName, R.layout.widget_media)
            val bg = WidgetSupport.renderCardBackground(context, manager, widgetId, 320, 74, config)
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
                rv.setOnClickPendingIntent(
                    R.id.widget_root,
                    WidgetSupport.activityPendingIntent(context, 100 + widgetId, settingsIntent)
                )
            } else {
                val title = snap.title.ifBlank { "YouTube Music" }
                val artist = snap.artist.ifBlank { if (isTr) "Çalmaya hazır" else "Ready to play" }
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
                    if (snap.isPlaying) R.drawable.ic_pause else R.drawable.ic_play
                )

                val targetPkg = snap.packageName.ifBlank { GlassNotificationListener.YT_MUSIC_PKG }
                val launch = context.packageManager.getLaunchIntentForPackage(targetPkg)
                    ?: context.packageManager.getLaunchIntentForPackage(GlassNotificationListener.YT_MUSIC_PKG)
                    ?: Intent(context, com.ihernux.glasswidgets.ui.MainActivity::class.java)
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                rv.setOnClickPendingIntent(
                    R.id.widget_root,
                    WidgetSupport.activityPendingIntent(context, 100 + widgetId, launch)
                )
            }

            rv.setOnClickPendingIntent(
                R.id.btn_prev,
                WidgetSupport.broadcastPendingIntent(context, 201, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_PREV)
            )
            rv.setOnClickPendingIntent(
                R.id.btn_play_pause,
                WidgetSupport.broadcastPendingIntent(context, 202, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_PLAY_PAUSE)
            )
            rv.setOnClickPendingIntent(
                R.id.btn_next,
                WidgetSupport.broadcastPendingIntent(context, 203, MediaWidgetProvider::class.java, GlassNotificationListener.ACTION_NEXT)
            )

            manager.updateAppWidget(widgetId, rv)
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
