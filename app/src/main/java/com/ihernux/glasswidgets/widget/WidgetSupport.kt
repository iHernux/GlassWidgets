package com.ihernux.glasswidgets.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import com.ihernux.glasswidgets.core.GlassBackgroundRenderer
import com.ihernux.glasswidgets.core.ThemeConfig

object WidgetSupport {

    fun resolveSizePx(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        defaultWidthDp: Int,
        defaultHeightDp: Int,
    ): Pair<Int, Int> {
        val opts: Bundle = manager.getAppWidgetOptions(widgetId)
        val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val wDp = (if (minW > 0) minW else defaultWidthDp).coerceAtLeast(80)
        val hDp = (if (minH > 0) minH else defaultHeightDp).coerceAtLeast(48)
        val wPx = GlassBackgroundRenderer.dpToPx(context, wDp.toFloat()).coerceIn(120, 1080)
        val hPx = GlassBackgroundRenderer.dpToPx(context, hDp.toFloat()).coerceIn(80, 900)
        return wPx to hPx
    }

    fun renderCardBackground(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        defaultWidthDp: Int,
        defaultHeightDp: Int,
        config: ThemeConfig,
    ): Bitmap {
        val (wPx, hPx) = resolveSizePx(context, manager, widgetId, defaultWidthDp, defaultHeightDp)
        val radiusPx = GlassBackgroundRenderer.dpToPx(context, config.cornerRadiusDp.toFloat()).toFloat()
        return GlassBackgroundRenderer.renderCardBitmap(wPx, hPx, radiusPx, config)
    }

    fun activityPendingIntent(
        context: Context,
        requestCode: Int,
        intent: Intent,
    ): PendingIntent {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getActivity(context, requestCode, intent, flags)
    }

    fun broadcastPendingIntent(
        context: Context,
        requestCode: Int,
        receiverClass: Class<*>,
        action: String,
    ): PendingIntent {
        val intent = Intent(context, receiverClass).setAction(action)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }
}
