package com.ihernux.glasswidgets.media

import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.provider.Settings
import java.io.File
import java.io.FileOutputStream

data class MediaSnapshot(
    val title: String,
    val artist: String,
    val packageName: String,
    val isPlaying: Boolean,
    val hasArt: Boolean,
)

object MediaStateStore {
    private const val PREFS = "glass_media_state"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_PKG = "pkg"
    private const val KEY_PLAYING = "playing"
    private const val KEY_HAS_ART = "has_art"
    private const val KEY_MONO_ART = "mono_art"
    private const val ART_FILE = "media_art_cache.png"

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
            ?: return false
        val expected = ComponentName(context, GlassNotificationListener::class.java).flattenToString()
        return enabled.split(':').any { it.equals(expected, ignoreCase = true) }
    }

    fun load(context: Context): MediaSnapshot {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return MediaSnapshot(
            title = p.getString(KEY_TITLE, "") ?: "",
            artist = p.getString(KEY_ARTIST, "") ?: "",
            packageName = p.getString(KEY_PKG, "") ?: "",
            isPlaying = p.getBoolean(KEY_PLAYING, false),
            hasArt = p.getBoolean(KEY_HAS_ART, false) && artFile(context).exists(),
        )
    }

    fun save(
        context: Context,
        title: String,
        artist: String,
        packageName: String,
        isPlaying: Boolean,
        artBitmap: Bitmap?,
        monochromeArt: Boolean,
    ) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val file = artFile(context)
        val existingHasArt = prefs.getBoolean(KEY_HAS_ART, false) && file.exists()
        val sameMeta = prefs.getString(KEY_TITLE, "") == title &&
            prefs.getString(KEY_ARTIST, "") == artist &&
            prefs.getString(KEY_PKG, "") == packageName &&
            prefs.getBoolean(KEY_MONO_ART, true) == monochromeArt &&
            (artBitmap != null) == existingHasArt

        if (sameMeta) {
            if (prefs.getBoolean(KEY_PLAYING, false) != isPlaying) {
                prefs.edit().putBoolean(KEY_PLAYING, isPlaying).apply()
            }
            return
        }

        var hasArt = false
        if (artBitmap != null) {
            val processed = toSquareArt(artBitmap, monochromeArt)
            FileOutputStream(file).use { out ->
                processed.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
            hasArt = true
        } else if (file.exists()) {
            file.delete()
        }

        prefs.edit()
            .putString(KEY_TITLE, title)
            .putString(KEY_ARTIST, artist)
            .putString(KEY_PKG, packageName)
            .putBoolean(KEY_PLAYING, isPlaying)
            .putBoolean(KEY_HAS_ART, hasArt)
            .putBoolean(KEY_MONO_ART, monochromeArt)
            .apply()
    }

    fun loadArtBitmap(context: Context): Bitmap? {
        val f = artFile(context)
        if (!f.exists()) return null
        return android.graphics.BitmapFactory.decodeFile(f.absolutePath)
    }

    fun setPlaying(context: Context, isPlaying: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_PLAYING, isPlaying)
            .apply()
    }

    private fun artFile(context: Context): File = File(context.filesDir, ART_FILE)

    private fun toSquareArt(src: Bitmap, monochrome: Boolean): Bitmap {
        val size = 192
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = maxOf(size.toFloat() / src.width, size.toFloat() / src.height)
        val dw = src.width * scale
        val dh = src.height * scale
        val left = (size - dw) / 2f
        val top = (size - dh) / 2f

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        if (monochrome) {
            val cm = ColorMatrix().apply { setSaturation(0f) }
            paint.colorFilter = ColorMatrixColorFilter(cm)
        }
        val dest = android.graphics.RectF(left, top, left + dw, top + dh)
        canvas.drawBitmap(src, null, dest, paint)
        return out
    }
}
