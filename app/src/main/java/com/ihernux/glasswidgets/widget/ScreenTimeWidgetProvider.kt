package com.ihernux.glasswidgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.provider.Settings
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import com.ihernux.glasswidgets.screentime.ScreenTimeSummary
import com.ihernux.glasswidgets.ui.MainActivity
import java.util.Locale

class ScreenTimeWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, manager, id)
        }
    }

    companion object {
        private val MONO_PALETTE = intArrayOf(
            Color.argb(245, 255, 255, 255),
            Color.argb(190, 220, 220, 220),
            Color.argb(135, 190, 190, 190),
            Color.argb(85, 160, 160, 160),
            Color.argb(55, 140, 140, 140),
        )

        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val config = ThemeStore.load(context)
            val card = WidgetSupport.renderCardBackground(context, manager, widgetId, 176, 86, config)
            val hasAccess = ScreenTimeCalculator.hasUsageAccess(context)
            val summary = if (hasAccess) {
                ScreenTimeCalculator.queryTodayScreenTime(context)
            } else {
                ScreenTimeSummary(0L, emptyList())
            }
            val combined = drawScreenTimeOverlay(card, hasAccess, summary)

            val rv = RemoteViews(context.packageName, R.layout.widget_canvas_only)
            rv.setImageViewBitmap(R.id.canvas_image, combined)

            val clickIntent = if (!hasAccess) {
                Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
            } else {
                context.packageManager.getLaunchIntentForPackage("com.samsung.android.forest")
                    ?: Intent(context, MainActivity::class.java)
            }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            rv.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetSupport.activityPendingIntent(context, 400 + widgetId, clickIntent)
            )
            manager.updateAppWidget(widgetId, rv)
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

            val padX = w * 0.10f
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 235, 235, 235)
                textSize = h * 0.175f
            }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = h * 0.255f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }

            if (!hasAccess) {
                canvas.drawText(if (isTr) "Ekran süresi" else "Screen time", padX, h * 0.40f, labelPaint)
                valuePaint.textSize = h * 0.19f
                canvas.drawText(if (isTr) "İzin ver →" else "Grant access →", padX, h * 0.68f, valuePaint)
            } else {
                canvas.drawText(if (isTr) "Ekran süresi" else "Screen time", padX, h * 0.39f, labelPaint)
                val formatted = ScreenTimeCalculator.formatDuration(summary.totalMinutes, isTr)
                canvas.drawText(formatted, padX, h * 0.70f, valuePaint)
            }

            // Monochrome donut ring on right side
            val ringRadius = h * 0.27f
            val strokeW = h * 0.10f
            val cx = w - padX - ringRadius - strokeW * 0.5f
            val cy = h / 2f
            val oval = RectF(cx - ringRadius, cy - ringRadius, cx + ringRadius, cy + ringRadius)

            val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                color = Color.argb(38, 255, 255, 255)
            }
            canvas.drawArc(oval, 0f, 360f, false, trackPaint)

            val shares = if (summary.topShares.isNotEmpty()) summary.topShares else listOf(0.45f, 0.28f, 0.17f, 0.10f)
            var startAngle = -90f
            val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = strokeW
                strokeCap = Paint.Cap.BUTT
            }
            for ((idx, share) in shares.withIndex()) {
                val sweep = (share * 360f - 4f).coerceAtLeast(4f)
                arcPaint.color = MONO_PALETTE[idx.coerceAtMost(MONO_PALETTE.lastIndex)]
                canvas.drawArc(oval, startAngle, sweep, false, arcPaint)
                startAngle += share * 360f
            }
            return card
        }
    }
}
