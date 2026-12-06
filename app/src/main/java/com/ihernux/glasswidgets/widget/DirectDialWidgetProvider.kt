package com.ihernux.glasswidgets.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.TextPaint
import android.text.TextUtils
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.GlassBackgroundRenderer
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.ui.MainActivity
import java.util.Locale

class DirectDialWidgetProvider : AppWidgetProvider() {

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

    companion object {
        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
            optionsOverride: Bundle? = null,
        ) {
            val config = ThemeStore.load(context)
            val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)
            val (wPx, hPx) = WidgetSupport.resolveSizePx(
                context = context,
                manager = manager,
                widgetId = widgetId,
                defaultWidthDp = 176,
                defaultHeightDp = 86,
                optionsOverride = optionsOverride,
            )

            val bitmap = renderDualDialBitmap(wPx, hPx, config, isTr)
            val rv = RemoteViews(context.packageName, R.layout.widget_direct_dial)
            rv.setImageViewBitmap(R.id.dial_canvas, bitmap)

            bindSlotIntent(context, rv, widgetId * 10 + 1, R.id.dial_slot_1, config.contact1Phone)
            bindSlotIntent(context, rv, widgetId * 10 + 2, R.id.dial_slot_2, config.contact2Phone)

            manager.updateAppWidget(widgetId, rv)
        }

        private fun renderDualDialBitmap(
            widthPx: Int,
            heightPx: Int,
            config: ThemeConfig,
            isTr: Boolean,
        ): Bitmap {
            val w = widthPx.coerceAtLeast(80)
            val h = heightPx.coerceAtLeast(48)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val m = DirectDialLayout.compute(w.toFloat(), h.toFloat())

            // Outer pill base slightly lighter than the two inner circles
            val baseOpacity = (config.opacityPercent + 10).coerceIn(14, ThemeConfig.MAX_OPACITY)
            val baseConfig = config.copy(opacityPercent = baseOpacity)
            val innerOpacity = (config.opacityPercent - 2).coerceIn(5, (baseOpacity - 8).coerceAtLeast(4))
            val innerConfig = config.copy(opacityPercent = innerOpacity)

            val pillRect = RectF(0.75f, 0.75f, w - 0.75f, h - 0.75f)
            GlassBackgroundRenderer.drawFrostedShape(
                canvas = canvas,
                rect = pillRect,
                cornerRadiusPx = m.pillRadius,
                config = baseConfig,
                topAlphaFactor = 1.14f,
                bottomAlphaFactor = 0.88f,
                minAlpha = 34,
            )

            // Carve out circle interiors cleanly so inner circles stay deeper than outer pill base
            val carvePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
            }
            canvas.drawCircle(m.cx1, m.cy, m.circleRadius, carvePaint)
            canvas.drawCircle(m.cx2, m.cy, m.circleRadius, carvePaint)

            drawDialCircleSlot(
                canvas = canvas,
                cx = m.cx1,
                cy = m.cy,
                radius = m.circleRadius,
                innerConfig = innerConfig,
                rawName = config.contact1Name,
                rawPhone = config.contact1Phone,
                isTr = isTr,
            )
            drawDialCircleSlot(
                canvas = canvas,
                cx = m.cx2,
                cy = m.cy,
                radius = m.circleRadius,
                innerConfig = innerConfig,
                rawName = config.contact2Name,
                rawPhone = config.contact2Phone,
                isTr = isTr,
            )

            return bmp
        }

        private fun drawDialCircleSlot(
            canvas: Canvas,
            cx: Float,
            cy: Float,
            radius: Float,
            innerConfig: ThemeConfig,
            rawName: String,
            rawPhone: String,
            isTr: Boolean,
        ) {
            val circleRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)
            GlassBackgroundRenderer.drawFrostedShape(
                canvas = canvas,
                rect = circleRect,
                cornerRadiusPx = radius,
                config = innerConfig,
                topAlphaFactor = 1.15f,
                bottomAlphaFactor = 0.85f,
                minAlpha = 18,
            )

            val configured = DirectDialFormatter.sanitizePhone(rawPhone).isNotEmpty()
            val diameter = radius * 2f

            if (!configured) {
                val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(2.5f, diameter * 0.024f)
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(190, 255, 255, 255)
                }
                val arm = diameter * 0.14f
                canvas.drawLine(cx - arm, cy, cx + arm, cy, crossPaint)
                canvas.drawLine(cx, cy - arm, cx, cy + arm, crossPaint)
                return
            }

            val label = DirectDialFormatter.displayLabel(rawName, rawPhone, isTr)
            val maxTextW = (diameter * 0.80f).coerceAtLeast(24f)
            val maxFont = (diameter * 0.25f).coerceIn(14f, 52f)
            val minFont = (diameter * 0.15f).coerceIn(11f, maxFont)

            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }

            var fontSize = maxFont
            namePaint.textSize = fontSize
            while (fontSize > minFont && namePaint.measureText(label) > maxTextW) {
                fontSize = (fontSize - 1f).coerceAtLeast(minFont)
                namePaint.textSize = fontSize
            }

            if (namePaint.measureText(label) <= maxTextW) {
                val baseY = cy - (namePaint.descent() + namePaint.ascent()) * 0.5f
                canvas.drawText(label, cx, baseY, namePaint)
            } else if (' ' in label) {
                val spaceIdx = findMiddleSpace(label)
                val line1 = TextUtils.ellipsize(
                    label.substring(0, spaceIdx).trim(),
                    namePaint,
                    maxTextW,
                    TextUtils.TruncateAt.END,
                ).toString()
                val line2 = TextUtils.ellipsize(
                    label.substring(spaceIdx + 1).trim(),
                    namePaint,
                    maxTextW,
                    TextUtils.TruncateAt.END,
                ).toString()
                val lineH = namePaint.descent() - namePaint.ascent()
                val lineGap = (lineH * 0.12f).coerceAtLeast(2f)
                val top = cy - (lineH * 2f + lineGap) * 0.5f
                val base1 = top - namePaint.ascent()
                val base2 = base1 + lineH + lineGap
                canvas.drawText(line1, cx, base1, namePaint)
                canvas.drawText(line2, cx, base2, namePaint)
            } else {
                val fitted = TextUtils.ellipsize(label, namePaint, maxTextW, TextUtils.TruncateAt.END).toString()
                val baseY = cy - (namePaint.descent() + namePaint.ascent()) * 0.5f
                canvas.drawText(fitted, cx, baseY, namePaint)
            }
        }

        private fun findMiddleSpace(text: String): Int {
            val mid = text.length / 2
            var best = -1
            var bestDist = Int.MAX_VALUE
            for (i in text.indices) {
                if (text[i] == ' ') {
                    val d = kotlin.math.abs(i - mid)
                    if (d < bestDist) {
                        bestDist = d
                        best = i
                    }
                }
            }
            return if (best > 0) best else text.indexOf(' ')
        }

        private fun bindSlotIntent(
            context: Context,
            rv: RemoteViews,
            reqCode: Int,
            slotViewId: Int,
            rawPhone: String,
        ) {
            val cleanPhone = DirectDialFormatter.sanitizePhone(rawPhone)
            val intent = if (cleanPhone.isNotEmpty()) {
                val hasCallPerm = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                Intent(action, Uri.fromParts("tel", cleanPhone, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            rv.setOnClickPendingIntent(slotViewId, WidgetSupport.activityPendingIntent(context, 500 + reqCode, intent))
        }
    }
}
