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
            val radiusPx = GlassBackgroundRenderer.dpToPx(context, config.cornerRadiusDp.toFloat()).toFloat()

            val bmp1 = renderSlotBitmap(slotW, slotH, radiusPx, config, config.contact1Name, config.contact1Phone, isTr)
            val bmp2 = renderSlotBitmap(slotW, slotH, radiusPx, config, config.contact2Name, config.contact2Phone, isTr)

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
            radiusPx: Float,
            config: ThemeConfig,
            rawName: String,
            rawPhone: String,
            isTr: Boolean,
        ): Bitmap {
            val bmp = GlassBackgroundRenderer.renderCardBitmap(slotW, slotH, radiusPx, config)
            val canvas = Canvas(bmp)
            val w = slotW.toFloat()
            val h = slotH.toFloat()

            val cleanPhone = DirectDialFormatter.sanitizePhone(rawPhone)
            val configured = cleanPhone.isNotEmpty()
            val monogram = DirectDialFormatter.monogram(rawName)
            val label = DirectDialFormatter.displayLabel(rawName, rawPhone, isTr)

            val isWide = w >= h * 1.45f
            val r = if (isWide) {
                (h * 0.28f).coerceIn(14f, 44f)
            } else {
                (minOf(w, h) * 0.21f).coerceIn(14f, 38f)
            }
            val cx = if (isWide) maxOf(h * 0.14f, 12f) + r else w * 0.5f
            val cy = if (isWide) h * 0.5f else h * 0.37f

            val badgeFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.FILL
                color = Color.argb(if (configured) 36 else 22, 255, 255, 255)
            }
            val badgeRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = maxOf(1.5f, r * 0.085f)
                color = Color.argb(if (configured) 115 else 72, 255, 255, 255)
            }
            canvas.drawCircle(cx, cy, r, badgeFill)
            canvas.drawCircle(cx, cy, r, badgeRim)

            if (configured) {
                if (monogram.isNotEmpty()) {
                    val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = r * 1.05f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    val baseY = cy - (monoPaint.descent() + monoPaint.ascent()) / 2f
                    canvas.drawText(monogram, cx, baseY, monoPaint)
                } else {
                    val plusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = r * 0.95f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    val baseY = cy - (plusPaint.descent() + plusPaint.ascent()) / 2f
                    canvas.drawText("#", cx, baseY, plusPaint)
                }
            } else {
                val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = maxOf(2f, r * 0.11f)
                    strokeCap = Paint.Cap.ROUND
                    color = Color.argb(185, 255, 255, 255)
                }
                val arm = r * 0.42f
                canvas.drawLine(cx - arm, cy, cx + arm, cy, crossPaint)
                canvas.drawLine(cx, cy - arm, cx, cy + arm, crossPaint)
            }

            val namePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (configured) Color.WHITE else Color.argb(180, 235, 235, 235)
                textSize = (h * 0.155f).coerceIn(14f, 34f)
                typeface = Typeface.create(Typeface.DEFAULT, if (configured) Typeface.BOLD else Typeface.NORMAL)
            }

            if (isWide) {
                val pad = maxOf(h * 0.14f, 12f)
                val textX = cx + r + pad * 0.70f
                val maxW = (w - pad - textX).coerceAtLeast(20f)
                val fitted = TextUtils.ellipsize(label, namePaint, maxW, TextUtils.TruncateAt.END).toString()
                namePaint.textAlign = Paint.Align.LEFT
                val baseY = cy - (namePaint.descent() + namePaint.ascent()) / 2f
                canvas.drawText(fitted, textX, baseY, namePaint)
            } else {
                val maxW = (w * 0.84f).coerceAtLeast(20f)
                val fitted = TextUtils.ellipsize(label, namePaint, maxW, TextUtils.TruncateAt.END).toString()
                namePaint.textAlign = Paint.Align.CENTER
                val baseY = h * 0.79f - (namePaint.descent() + namePaint.ascent()) / 2f
                canvas.drawText(fitted, cx, baseY, namePaint)
            }

            return bmp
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
