package com.ihernux.glasswidgets.core

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.ihernux.glasswidgets.widget.CalendarWidgetProvider
import com.ihernux.glasswidgets.widget.DirectDialWidgetProvider
import com.ihernux.glasswidgets.widget.MediaWidgetProvider
import com.ihernux.glasswidgets.widget.ScreenTimeWidgetProvider
import com.ihernux.glasswidgets.widget.SearchWidgetProvider

object ThemeStore {
    private const val PREFS_NAME = "glass_widgets_prefs"
    private const val KEY_COLOR_HEX = "color_hex"
    private const val KEY_OPACITY = "opacity_percent"
    private const val KEY_CORNER = "corner_dp"
    private const val KEY_FROSTED_BORDER = "frosted_border"
    private const val KEY_MONO_ALBUM = "monochrome_album_art"
    private const val KEY_MEDIA_SOURCE_MODE = "media_source_mode"
    private const val KEY_C1_NAME = "contact1_name"
    private const val KEY_C1_PHONE = "contact1_phone"
    private const val KEY_C2_NAME = "contact2_name"
    private const val KEY_C2_PHONE = "contact2_phone"

    fun load(context: Context): ThemeConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return ThemeConfig(
            colorHex = ThemeConfig.normalizeHex(
                prefs.getString(KEY_COLOR_HEX, ThemeConfig.DEFAULT_COLOR_HEX) ?: ThemeConfig.DEFAULT_COLOR_HEX
            ),
            opacityPercent = ThemeConfig.clampOpacity(
                prefs.getInt(KEY_OPACITY, ThemeConfig.DEFAULT_OPACITY_PERCENT)
            ),
            cornerRadiusDp = ThemeConfig.clampCornerDp(
                prefs.getInt(KEY_CORNER, ThemeConfig.DEFAULT_CORNER_DP)
            ),
            frostedBorder = prefs.getBoolean(KEY_FROSTED_BORDER, false),
            monochromeAlbumArt = prefs.getBoolean(KEY_MONO_ALBUM, true),
            mediaSourceMode = ThemeConfig.normalizeMediaSourceMode(
                prefs.getString(KEY_MEDIA_SOURCE_MODE, ThemeConfig.MEDIA_SOURCE_YT_MUSIC)
            ),
            contact1Name = prefs.getString(KEY_C1_NAME, "") ?: "",
            contact1Phone = prefs.getString(KEY_C1_PHONE, "") ?: "",
            contact2Name = prefs.getString(KEY_C2_NAME, "") ?: "",
            contact2Phone = prefs.getString(KEY_C2_PHONE, "") ?: "",
        )
    }

    fun save(context: Context, config: ThemeConfig) {
        val normalized = config.copy(
            colorHex = ThemeConfig.normalizeHex(config.colorHex),
            opacityPercent = ThemeConfig.clampOpacity(config.opacityPercent),
            cornerRadiusDp = ThemeConfig.clampCornerDp(config.cornerRadiusDp),
            mediaSourceMode = ThemeConfig.normalizeMediaSourceMode(config.mediaSourceMode),
        )
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_COLOR_HEX, normalized.colorHex)
            .putInt(KEY_OPACITY, normalized.opacityPercent)
            .putInt(KEY_CORNER, normalized.cornerRadiusDp)
            .putBoolean(KEY_FROSTED_BORDER, normalized.frostedBorder)
            .putBoolean(KEY_MONO_ALBUM, normalized.monochromeAlbumArt)
            .putString(KEY_MEDIA_SOURCE_MODE, normalized.mediaSourceMode)
            .putString(KEY_C1_NAME, normalized.contact1Name.trim())
            .putString(KEY_C1_PHONE, normalized.contact1Phone.trim())
            .putString(KEY_C2_NAME, normalized.contact2Name.trim())
            .putString(KEY_C2_PHONE, normalized.contact2Phone.trim())
            .apply()
    }

    fun refreshAllWidgets(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val providers = listOf(
            MediaWidgetProvider::class.java,
            CalendarWidgetProvider::class.java,
            ScreenTimeWidgetProvider::class.java,
            DirectDialWidgetProvider::class.java,
            SearchWidgetProvider::class.java,
        )
        for (cls in providers) {
            val cn = ComponentName(context, cls)
            val ids = mgr.getAppWidgetIds(cn)
            if (ids.isNotEmpty()) {
                val intent = Intent(context, cls).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
