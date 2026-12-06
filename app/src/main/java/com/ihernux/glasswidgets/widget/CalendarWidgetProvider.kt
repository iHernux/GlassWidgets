package com.ihernux.glasswidgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.os.Bundle
import android.provider.CalendarContract
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.calendar.CalendarGridBuilder
import com.ihernux.glasswidgets.core.ThemeStore
import java.time.LocalDate
import java.util.Locale

class CalendarWidgetProvider : AppWidgetProvider() {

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
        if (action == Intent.ACTION_DATE_CHANGED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            updateAll(context)
        }
    }

    companion object {
        fun updateAll(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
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
                defaultHeightDp = 176,
                config = config,
                optionsOverride = optionsOverride,
            )
            val combined = drawCalendarOverlay(card)

            val rv = RemoteViews(context.packageName, R.layout.widget_canvas_only)
            rv.setImageViewBitmap(R.id.canvas_image, combined)

            val builder = CalendarContract.CONTENT_URI.buildUpon().appendPath("time")
            ContentUris.appendId(builder, System.currentTimeMillis())
            val calIntent = Intent(Intent.ACTION_VIEW).setData(builder.build())
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            rv.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetSupport.activityPendingIntent(context, 300 + widgetId, calIntent)
            )
            manager.updateAppWidget(widgetId, rv)
        }

        private fun drawCalendarOverlay(card: Bitmap): Bitmap {
            val w = card.width.toFloat()
            val h = card.height.toFloat()
            val canvas = Canvas(card)
            val today = LocalDate.now()
            val grid = CalendarGridBuilder.buildMonth(today.year, today.monthValue, today.dayOfMonth, Locale.getDefault())

            val padX = w * 0.10f
            val padTop = h * 0.12f
            val innerW = w - padX * 2f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = h * 0.105f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(grid.monthLabel, w / 2f, padTop + titlePaint.textSize * 0.85f, titlePaint)

            val colW = innerW / 7f
            val headerY = padTop + h * 0.21f
            val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 235, 235, 235)
                textSize = h * 0.068f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            for (c in 0 until 7) {
                val cx = padX + colW * (c + 0.5f)
                canvas.drawText(grid.dayHeaders[c], cx, headerY, headerPaint)
            }

            val gridTop = headerY + h * 0.085f
            val gridH = h - gridTop - h * 0.08f
            val rowH = gridH / 6f

            val dayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = h * 0.072f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                textAlign = Paint.Align.CENTER
            }
            val todayCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val todayTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(20, 20, 20)
                textSize = h * 0.072f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            for (i in grid.cells.indices) {
                val cell = grid.cells[i]
                val d = cell.day ?: continue
                val r = i / 7
                val c = i % 7
                val cx = padX + colW * (c + 0.5f)
                val cy = gridTop + rowH * (r + 0.5f)

                if (cell.isToday) {
                    val circleR = minOf(colW, rowH) * 0.44f
                    canvas.drawCircle(cx, cy, circleR, todayCirclePaint)
                    val baseline = cy - (todayTextPaint.descent() + todayTextPaint.ascent()) / 2f
                    canvas.drawText(d.toString(), cx, baseline, todayTextPaint)
                } else {
                    dayPaint.color = if (cell.isWeekend) Color.argb(175, 225, 225, 225) else Color.argb(238, 255, 255, 255)
                    val baseline = cy - (dayPaint.descent() + dayPaint.ascent()) / 2f
                    canvas.drawText(d.toString(), cx, baseline, dayPaint)
                }
            }
            return card
        }
    }
}
