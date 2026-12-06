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
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import com.ihernux.glasswidgets.screentime.ScreenTimeLayout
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
            Color.argb(245, 255, 255, 255),
            Color.argb(190, 220, 220, 220),
            Color.argb(135, 190, 190, 190),
            Color.argb(85, 160, 160, 160),
            Color.argb(55, 140, 140, 140),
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
            val card = WidgetSupport.renderCardBackground(
                context = context,
                manager = manager,
                widgetId = widgetId,
                defaultWidthDp = 176,
                defaultHeightDp = 86,
                config = config,
                optionsOverride = optionsOverride,
            )
            val hasAccess = ScreenTimeCalculator.hasUsageAccess(context)
            val summary = if (hasAccess) {
                ScreenTimeCalculator.queryTodayScreenTime(context)
            } else {
                ScreenTimeSummary(0L, emptyList())
            }
            val combined = drawScreenTimeOverlay(card, hasAccess, summary)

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
            hasAccess: Boolean,
            summary: ScreenTimeSummary,
        ): Bitmap {
            val w = card.width.toFloat()
            val h = card.height.toFloat()
            val canvas = Canvas(card)
            val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)
            val m = ScreenTimeLayout.compute(w, h)

            val labelText = if (isTr) "Ekran süresi" else "Screen time"
            val valueText = if (!hasAccess) {
                if (isTr) "İzin ver →" else "Grant access →"
            } else {
                ScreenTimeCalculator.formatDuration(summary.totalMinutes, isTr)
            }

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 235, 235, 235)
            }
            fitTextSize(labelPaint, labelText, initialPx = h * 0.165f, minPx = 10f, maxWidth = m.maxTextWidth)

            val valueInitial = if (hasAccess) h * 0.24f else h * 0.18f
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            fitTextSize(valuePaint, valueText, initialPx = valueInitial, minPx = 11f, maxWidth = m.maxTextWidth)

            var labelY = m.labelBaselineY
            var valueY = m.valueBaselineY
            val labelBottom = labelY + labelPaint.descent()
            val valueTop = valueY + valuePaint.ascent()
            if (valueTop < labelBottom + 4f) {
                labelY = (h * 0.34f).coerceAtLeast(-labelPaint.ascent() + 6f)
                valueY = (labelY + labelPaint.descent() + 4f - valuePaint.ascent()).coerceAtMost(h - valuePaint.descent() - 4f)
            }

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
                color = Color.argb(38, 255, 255, 255)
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
                    canvas.drawArc(oval, -90f, 354f, false, arcPaint)
                } else {
                    var startAngle = -90f
                    for ((idx, share) in shares.withIndex()) {
                        val rawSweep = share * 360f
                        val sweep = (rawSweep - 4f).coerceAtLeast(2f)
                        arcPaint.color = MONO_PALETTE[idx.coerceAtMost(MONO_PALETTE.lastIndex)]
                        canvas.drawArc(oval, startAngle, sweep, false, arcPaint)
                        startAngle += rawSweep
                    }
                }
            }

            // Minimalist refresh cue at center of ring
            val refreshR = (m.ringRadius * 0.30f).coerceIn(5f, 14f)
            val refreshPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(1.6f, refreshR * 0.22f)
                strokeCap = Paint.Cap.ROUND
                color = Color.argb(125, 255, 255, 255)
            }
            val refreshOval = RectF(
                m.ringCenterX - refreshR,
                m.ringCenterY - refreshR,
                m.ringCenterX + refreshR,
                m.ringCenterY + refreshR,
            )
            canvas.drawArc(refreshOval, -315f, 270f, false, refreshPaint)
            val tipX = m.ringCenterX + refreshR * 0.7071f
            val tipY = m.ringCenterY - refreshR * 0.7071f
            val wing = maxOf(2.5f, refreshR * 0.44f)
            canvas.drawLine(tipX, tipY, tipX - wing, tipY, refreshPaint)
            canvas.drawLine(tipX, tipY, tipX, tipY - wing, refreshPaint)

            return card
        }
    }
}
