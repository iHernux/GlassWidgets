package com.ihernux.glasswidgets.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.GlassBackgroundRenderer
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.ui.MainActivity

class DirectDialWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            updateWidget(context, manager, id)
        }
    }

    companion object {
        private fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val config = ThemeStore.load(context)
            val (wPx, hPx) = WidgetSupport.resolveSizePx(context, manager, widgetId, 176, 86)
            val slotW = ((wPx - 16) / 2).coerceAtLeast(60)
            val radiusPx = GlassBackgroundRenderer.dpToPx(context, config.cornerRadiusDp.toFloat()).toFloat()

            val bgLeft = GlassBackgroundRenderer.renderCardBitmap(slotW, hPx, radiusPx, config)
            val bgRight = GlassBackgroundRenderer.renderCardBitmap(slotW, hPx, radiusPx, config)

            val rv = RemoteViews(context.packageName, R.layout.widget_direct_dial)
            rv.setImageViewBitmap(R.id.dial_bg_1, bgLeft)
            rv.setImageViewBitmap(R.id.dial_bg_2, bgRight)

            bindSlot(context, rv, widgetId * 10 + 1, R.id.dial_slot_1, R.id.dial_badge_1, R.id.dial_name_1,
                config.contact1Name, config.contact1Phone, "Contact 1")
            bindSlot(context, rv, widgetId * 10 + 2, R.id.dial_slot_2, R.id.dial_badge_2, R.id.dial_name_2,
                config.contact2Name, config.contact2Phone, "Contact 2")

            manager.updateAppWidget(widgetId, rv)
        }

        private fun bindSlot(
            context: Context,
            rv: RemoteViews,
            reqCode: Int,
            slotId: Int,
            badgeId: Int,
            nameId: Int,
            rawName: String,
            rawPhone: String,
            fallbackName: String,
        ) {
            val displayName = rawName.trim().ifBlank { fallbackName }
            val initial = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            rv.setTextViewText(badgeId, initial)
            rv.setTextViewText(nameId, displayName)

            val cleanPhone = rawPhone.trim()
            val intent = if (cleanPhone.isNotEmpty()) {
                val hasCallPerm = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                val action = if (hasCallPerm) Intent.ACTION_CALL else Intent.ACTION_DIAL
                Intent(action, Uri.parse("tel:$cleanPhone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            rv.setOnClickPendingIntent(slotId, WidgetSupport.activityPendingIntent(context, 500 + reqCode, intent))
        }
    }
}
