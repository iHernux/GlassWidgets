package com.ihernux.glasswidgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Bundle
import android.provider.Settings
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.GlassBackgroundRenderer
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import com.ihernux.glasswidgets.screentime.ScreenTimeLayout
import com.ihernux.glasswidgets.screentime.ScreenTimeMetrics
import com.ihernux.glasswidgets.screentime.ScreenTimeSummary
import com.ihernux.glasswidgets.ui.MainActivity
import java.util.Locale

class ScreenTimeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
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
        if (action == ACTION_REFRESH ||
            action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            updateAll(context)
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.ihernux.glasswidgets.SCREENTIME_REFRESH"

        private val MONO_PALETTE = intArrayOf(
            Color.argb(250, 255, 255, 255),
            Color.argb(215, 204, 210, 218),
            Color.argb(180, 148, 155, 165),
            Color.argb(145, 98, 104, 114),
            Color.argb(115, 72, 77, 86),
        )

        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, ScreenTimeWidgetProvider::class.java))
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
            val (wPx, hPx) = WidgetSupport.resolveSizePx(
                context = context,
                manager = manager,
                widgetId = widgetId,
                defaultWidthDp = 176,
                defaultHeightDp = 86,
                optionsOverride = optionsOverride,
            )
            val metrics = ScreenTimeLayout.compute(wPx.toFloat(), hPx.toFloat())
            val radiusPx = if (metrics.isPillShape) {
                hPx / 2f
            } else {
                GlassBackgroundRenderer.dpToPx(context, config.cornerRadiusDp.toFloat()).toFloat()
            }
            val card = GlassBackgroundRenderer.renderCardBitmap(wPx, hPx, radiusPx, config)

            val hasAccess = ScreenTimeCalculator.hasUsageAccess(context)
            val summary = if (hasAccess) {
                ScreenTimeCalculator.queryTodayScreenTime(context)
            } else {
                ScreenTimeSummary(0L, emptyList())
            }
            val combined = drawScreenTimeOverlay(card, metrics, hasAccess, summary)

            val rv = RemoteViews(context.packageName, R.layout.widget_screentime)
            rv.setImageViewBitmap(R.id.canvas_image, combined)

            if (!hasAccess) {
                val accessPi = WidgetSupport.activityPendingIntent(
                    context = context,
                    requestCode = 400 + widgetId,
                    intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                rv.setOnClickPendingIntent(R.id.screentime_open_area, accessPi)
                rv.setOnClickPendingIntent(R.id.screentime_refresh_area, accessPi)
            } else {
                val openIntent = (
                    context.packageManager.getLaunchIntentForPackage("com.samsung.android.forest")
                        ?: Intent(context, MainActivity::class.java)
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                rv.setOnClickPendingIntent(
                    R.id.screentime_open_area,
                    WidgetSupport.activityPendingIntent(context, 400 + widgetId, openIntent),
                )
                rv.setOnClickPendingIntent(
                    R.id.screentime_refresh_area,
                    WidgetSupport.broadcastPendingIntent(
                        context = context,
                        requestCode = 450 + widgetId,
                        receiverClass = ScreenTimeWidgetProvider::class.java,
                        action = ACTION_REFRESH,
                    ),
                )
            }

            manager.updateAppWidget(widgetId, rv)
        }

        private fun fitTextSize(
            paint: Paint,
            text: String,
            initialPx: Float,
            minPx: Float,
            maxWidth: Float,
        ) {
            var size = initialPx.coerceAtLeast(minPx)
            paint.textSize = size
            while (size > minPx && paint.measureText(text) > maxWidth) {
                size = (size - 1f).coerceAtLeast(minPx)
                paint.textSize = size
            }
        }

        private fun drawScreenTimeOverlay(
            card: Bitmap,
            m: ScreenTimeMetrics,
            hasAccess: Boolean,
            summary: ScreenTimeSummary,
        ): Bitmap {
            val w = card.width.toFloat()
            val h = card.height.toFloat()
            val canvas = Canvas(card)
            val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)

            val labelText = if (isTr) "Ekran süresi" else "Screen time"
            val valueText = if (!hasAccess) {
                if (isTr) "İzin ver →" else "Grant access →"
            } else {
                ScreenTimeCalculator.formatDuration(summary.totalMinutes, isTr)
            }

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(205, 210, 216, 224)
            }
            fitTextSize(
                labelPaint,
                labelText,
                initialPx = minOf(h * 0.165f, w * 0.088f),
                minPx = 10f,
                maxWidth = m.maxTextWidth,
            )

            val valueInitial = if (hasAccess) minOf(h * 0.22f, w * 0.115f) else minOf(h * 0.175f, w * 0.095f)
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            fitTextSize(
                valuePaint,
                valueText,
                initialPx = valueInitial,
                minPx = 11f,
                maxWidth = m.maxTextWidth,
            )

            val gapY = (h * 0.055f).coerceIn(4f, 16f)
            val labelH = labelPaint.descent() - labelPaint.ascent()
            val valueH = valuePaint.descent() - valuePaint.ascent()
            val totalTextH = labelH + gapY + valueH
            val topY = ((h - totalTextH) * 0.5f).coerceAtLeast(6f)
            val labelY = topY - labelPaint.ascent()
            val valueY = topY + labelH + gapY - valuePaint.ascent()

            canvas.drawText(labelText, m.textLeftX, labelY, labelPaint)
            canvas.drawText(valueText, m.textLeftX, valueY, valuePaint)

            if (!m.showDonut) return card

            val oval = RectF(
                m.ringCenterX - m.ringRadius,
                m.ringCenterY - m.ringRadius,
                m.ringCenterX + m.ringRadius,
                m.ringCenterY + m.ringRadius,
            )
            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = m.strokeWidth
                color = Color.argb(42, 255, 255, 255)
            }
            canvas.drawArc(oval, 0f, 360f, false, trackPaint)

            if (hasAccess && summary.totalMinutes > 0L && summary.topShares.isNotEmpty()) {
                val shares = summary.topShares
                val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = m.strokeWidth
                    strokeCap = Paint.Cap.BUTT
                }
                if (shares.size == 1) {
                    arcPaint.color = MONO_PALETTE[0]
                    canvas.drawArc(oval, -90f, 360f, false, arcPaint)
                } else {
                    var startAngle = -90f
                    for ((idx, share) in shares.withIndex()) {
                        val sweep = if (idx == shares.lastIndex) {
                            (270f - startAngle).coerceAtLeast(1f)
                        } else {
                            (share * 360f).coerceAtLeast(2f)
                        }
                        arcPaint.color = MONO_PALETTE[idx.coerceAtMost(MONO_PALETTE.lastIndex)]
                        canvas.drawArc(oval, startAngle, sweep, false, arcPaint)
                        startAngle += sweep
                    }
                }
            }

            return card
        }
    }
}
