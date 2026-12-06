package com.ihernux.glasswidgets.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import androidx.core.os.BundleCompat
import com.ihernux.glasswidgets.core.GlassBackgroundRenderer
import com.ihernux.glasswidgets.core.ThemeConfig

object WidgetSupport {

    fun hasWidgets(context: Context, providerClass: Class<*>): Boolean {
        val mgr = AppWidgetManager.getInstance(context)
        return mgr.getAppWidgetIds(ComponentName(context, providerClass)).isNotEmpty()
    }

    fun resolveWidgetDp(
        isLandscape: Boolean,
        minW: Int,
        maxW: Int,
        minH: Int,
        maxH: Int,
        defaultW: Int,
        defaultH: Int,
    ): Pair<Int, Int> {
        val wDp = if (isLandscape) {
            if (maxW > 0) maxW else if (minW > 0) minW else defaultW
        } else {
            if (minW > 0) minW else defaultW
        }
        val hDp = if (isLandscape) {
            if (minH > 0) minH else defaultH
        } else {
            if (maxH > 0) maxH else if (minH > 0) minH else defaultH
        }
        return wDp.coerceAtLeast(64) to hDp.coerceAtLeast(48)
    }

    fun selectPreferredSizeDp(
        sizes: List<Pair<Float, Float>>,
        isLandscape: Boolean,
    ): Pair<Float, Float>? {
        val valid = sizes.filter { it.first > 10f && it.second > 10f }
        if (valid.isEmpty()) return null
        if (valid.size == 1) return valid.first()
        return if (isLandscape) {
            valid.maxByOrNull { it.first / it.second.coerceAtLeast(1f) }
        } else {
            valid.minByOrNull { it.first / it.second.coerceAtLeast(1f) }
        }
    }

    fun resolveSizePx(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        defaultWidthDp: Int,
        defaultHeightDp: Int,
        optionsOverride: Bundle? = null,
    ): Pair<Int, Int> {
        val opts: Bundle = optionsOverride ?: manager.getAppWidgetOptions(widgetId)
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var resolvedDp: Pair<Float, Float>? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val rawSizes: ArrayList<SizeF>? = BundleCompat.getParcelableArrayList(
                opts,
                AppWidgetManager.OPTION_APPWIDGET_SIZES,
                SizeF::class.java,
            )
            if (!rawSizes.isNullOrEmpty()) {
                resolvedDp = selectPreferredSizeDp(
                    rawSizes.map { it.width to it.height },
                    isLandscape = isLandscape,
                )
            }
        }

        val (wDpF, hDpF) = resolvedDp ?: run {
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            val maxW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            val maxH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            val (w, h) = resolveWidgetDp(isLandscape, minW, maxW, minH, maxH, defaultWidthDp, defaultHeightDp)
            w.toFloat() to h.toFloat()
        }

        val wPx = GlassBackgroundRenderer.dpToPx(context, wDpF).coerceIn(120, 1200)
        val hPx = GlassBackgroundRenderer.dpToPx(context, hDpF).coerceIn(80, 1200)
        return wPx to hPx
    }

    fun renderCardBackground(
        context: Context,
        manager: AppWidgetManager,
        widgetId: Int,
        defaultWidthDp: Int,
        defaultHeightDp: Int,
        config: ThemeConfig,
        optionsOverride: Bundle? = null,
    ): Bitmap {
        val (wPx, hPx) = resolveSizePx(
            context = context,
            manager = manager,
            widgetId = widgetId,
            defaultWidthDp = defaultWidthDp,
            defaultHeightDp = defaultHeightDp,
            optionsOverride = optionsOverride,
        )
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
