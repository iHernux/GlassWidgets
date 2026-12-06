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
            val gapPx = GlassBackgroundRenderer.dpToPx(context, 8f)
            val slotW = ((wPx - gapPx) / 2).coerceAtLeast(60)
            val slotH = hPx.coerceAtLeast(60)

            val bmp1 = renderSlotBitmap(slotW, slotH, config, config.contact1Name, config.contact1Phone, isTr)
            val bmp2 = renderSlotBitmap(slotW, slotH, config, config.contact2Name, config.contact2Phone, isTr)

            val rv = RemoteViews(context.packageName, R.layout.widget_direct_dial)
            rv.setImageViewBitmap(R.id.dial_slot_1, bmp1)
            rv.setImageViewBitmap(R.id.dial_slot_2, bmp2)

            bindSlotIntent(context, rv, widgetId * 10 + 1, R.id.dial_slot_1, config.contact1Phone)
            bindSlotIntent(context, rv, widgetId * 10 + 2, R.id.dial_slot_2, config.contact2Phone)

            manager.updateAppWidget(widgetId, rv)
        }

        private fun renderSlotBitmap(
            slotW: Int,
            slotH: Int,
            config: ThemeConfig,
            rawName: String,
            rawPhone: String,
            isTr: Boolean,
        ): Bitmap {
            val bmp = Bitmap.createBitmap(slotW, slotH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val w = slotW.toFloat()
            val h = slotH.toFloat()
            val minDim = minOf(w, h)

            val isCircle = w <= h * 1.25f
            val shapeRect: RectF
            val radiusPx: Float
            if (isCircle) {
                val diameter = minDim * 0.92f
                radiusPx = diameter * 0.5f
                val left = (w - diameter) * 0.5f
                val top = (h - diameter) * 0.5f
                shapeRect = RectF(left, top, left + diameter, top + diameter)
            } else {
                shapeRect = RectF(4f, 4f, w - 4f, h - 4f)
                radiusPx = minOf(shapeRect.width(), shapeRect.height()) * 0.5f
            }

            GlassBackgroundRenderer.drawFrostedShape(
                canvas = canvas,
                rect = shapeRect,
                cornerRadiusPx = radiusPx,
                config = config,
                topAlphaFactor = 1.22f,
                bottomAlphaFactor = 0.85f,
                minAlpha = 26,
            )

            val cx = shapeRect.centerX()
            val cy = shapeRect.centerY()
            val configured = DirectDialFormatter.sanitizePhone(rawPhone).isNotEmpty()

            if (!configured) {
                val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(2.5f, minDim * 0.022f)
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(185, 255, 255, 255)
                }
                val arm = minDim * 0.13f
                canvas.drawLine(cx - arm, cy, cx + arm, cy, crossPaint)
                canvas.drawLine(cx, cy - arm, cx, cy + arm, crossPaint)
                return bmp
            }

            val label = DirectDialFormatter.displayLabel(rawName, rawPhone, isTr)
            val maxTextW = if (isCircle) {
                (shapeRect.width() * 0.78f).coerceAtLeast(24f)
            } else {
                (shapeRect.width() * 0.82f).coerceAtLeast(24f)
            }
            val maxFont = (minDim * 0.24f).coerceIn(14f, 56f)
            val minFont = (minDim * 0.145f).coerceIn(11f, maxFont)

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

            return bmp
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
