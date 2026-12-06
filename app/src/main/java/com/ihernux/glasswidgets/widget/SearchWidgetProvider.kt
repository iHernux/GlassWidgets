package com.ihernux.glasswidgets.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.RemoteViews
import com.ihernux.glasswidgets.R
import com.ihernux.glasswidgets.core.ThemeStore
import java.util.Locale

class SearchWidgetProvider : AppWidgetProvider() {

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
            val rv = RemoteViews(context.packageName, R.layout.widget_search)

            // Pill corner radius clamped to half height naturally inside GlassBackgroundRenderer
            val pillConfig = config.copy(cornerRadiusDp = maxOf(config.cornerRadiusDp, 28))
            val bg = WidgetSupport.renderCardBackground(
                context = context,
                manager = manager,
                widgetId = widgetId,
                defaultWidthDp = 320,
                defaultHeightDp = 56,
                config = pillConfig,
                optionsOverride = optionsOverride,
            )
            rv.setImageViewBitmap(R.id.widget_bg, bg)

            val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)
            rv.setTextViewText(R.id.search_hint, if (isTr) "Ara..." else "Search...")

            val searchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
                setPackage("com.google.android.googlequicksearchbox")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val safeSearch = if (searchIntent.resolveActivity(context.packageManager) != null) {
                searchIntent
            } else {
                Intent(Intent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            rv.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetSupport.activityPendingIntent(context, 600 + widgetId, safeSearch)
            )

            val voiceIntent = Intent(RecognizerIntent.ACTION_WEB_SEARCH).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val safeVoice = if (voiceIntent.resolveActivity(context.packageManager) != null) voiceIntent else safeSearch
            rv.setOnClickPendingIntent(
                R.id.btn_voice,
                WidgetSupport.activityPendingIntent(context, 620 + widgetId, safeVoice)
            )

            val lensIntent = context.packageManager.getLaunchIntentForPackage("com.google.ar.lens")
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                ?: safeSearch
            rv.setOnClickPendingIntent(
                R.id.btn_lens,
                WidgetSupport.activityPendingIntent(context, 640 + widgetId, lensIntent)
            )

            manager.updateAppWidget(widgetId, rv)
        }
    }
}
