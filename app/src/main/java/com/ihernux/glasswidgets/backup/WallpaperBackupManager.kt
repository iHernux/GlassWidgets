package com.ihernux.glasswidgets.backup

import android.annotation.SuppressLint
import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class WallpaperSlot(val fileName: String, val archivePath: String) {
    HOME("home.png", "wallpapers/home.png"),
    LOCK("lock.png", "wallpapers/lock.png"),
}

data class WallpaperCaptureResult(
    val homeCapturedLive: Boolean,
    val lockCapturedLive: Boolean,
    val hasHomeSaved: Boolean,
    val hasLockSaved: Boolean,
)

object WallpaperBackupManager {
    private const val DIR_NAME = "wallpapers"
    private const val MAX_DIM = 3072

    fun hasAllFilesAccess(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.R || Environment.isExternalStorageManager()

    fun fileFor(context: Context, slot: WallpaperSlot): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, slot.fileName)
    }

    fun hasSlot(context: Context, slot: WallpaperSlot): Boolean {
        val f = fileFor(context, slot)
        return f.exists() && f.length() > 0L
    }

    @SuppressLint("MissingPermission")
    fun captureFromSystem(context: Context, slot: WallpaperSlot): Boolean {
        val wm = WallpaperManager.getInstance(context)
        val flag = if (slot == WallpaperSlot.HOME) {
            WallpaperManager.FLAG_SYSTEM
        } else {
            WallpaperManager.FLAG_LOCK
        }

        // Primary path: getWallpaperFile (works with MANAGE_EXTERNAL_STORAGE / READ_MEDIA_IMAGES)
        try {
            val pfd = wm.getWallpaperFile(flag)
            if (pfd != null) {
                pfd.use { descriptor ->
                    val rawBytes = FileInputStream(descriptor.fileDescriptor).use { it.readBytes() }
                    if (rawBytes.isNotEmpty() && decodeAndSaveBytes(context, slot, rawBytes)) {
                        return true
                    }
                }
            }
        } catch (_: SecurityException) {
            // Fall through to peekDrawable/drawable for HOME slot
        } catch (_: Throwable) {
            // Fall through
        }

        // Fallback for HOME slot: peekDrawable / drawable
        if (slot == WallpaperSlot.HOME) {
            try {
                val drawable: Drawable? = try {
                    wm.peekDrawable()
                } catch (_: SecurityException) {
                    null
                } ?: try {
                    wm.drawable
                } catch (_: SecurityException) {
                    null
                }
                if (drawable != null && saveDrawableAsPng(context, slot, drawable)) {
                    return true
                }
            } catch (_: Throwable) {
                // Ignore
            }
        }

        return false
    }

    fun captureAllFromSystem(context: Context): WallpaperCaptureResult {
        val homeLive = captureFromSystem(context, WallpaperSlot.HOME)
        val lockLive = captureFromSystem(context, WallpaperSlot.LOCK)
        return WallpaperCaptureResult(
            homeCapturedLive = homeLive,
            lockCapturedLive = lockLive,
            hasHomeSaved = hasSlot(context, WallpaperSlot.HOME),
            hasLockSaved = hasSlot(context, WallpaperSlot.LOCK),
        )
    }

    private fun decodeAndSaveBytes(context: Context, slot: WallpaperSlot, rawBytes: ByteArray): Boolean {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            if (maxSide <= 0) return false
            var sample = 1
            while (maxSide / sample > MAX_DIM) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, opts) ?: return false
            try {
                saveBitmapAsPng(context, slot, bitmap)
            } finally {
                bitmap.recycle()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun saveDrawableAsPng(context: Context, slot: WallpaperSlot, drawable: Drawable): Boolean {
        return try {
            if (drawable is BitmapDrawable && drawable.bitmap != null) {
                val src = drawable.bitmap
                val maxSide = maxOf(src.width, src.height)
                if (maxSide <= 0) return false
                if (maxSide > MAX_DIM) {
                    val scale = MAX_DIM.toFloat() / maxSide.toFloat()
                    val scaled = Bitmap.createScaledBitmap(
                        src,
                        (src.width * scale).toInt().coerceAtLeast(1),
                        (src.height * scale).toInt().coerceAtLeast(1),
                        true,
                    )
                    try {
                        saveBitmapAsPng(context, slot, scaled)
                    } finally {
                        if (scaled !== src) scaled.recycle()
                    }
                } else {
                    saveBitmapAsPng(context, slot, src)
                }
                return true
            }

            val rawW = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 1080
            val rawH = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 2340
            val maxSide = maxOf(rawW, rawH)
            val scale = if (maxSide > MAX_DIM) MAX_DIM.toFloat() / maxSide.toFloat() else 1f
            val w = (rawW * scale).toInt().coerceAtLeast(1)
            val h = (rawH * scale).toInt().coerceAtLeast(1)
            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            try {
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, w, h)
                drawable.draw(canvas)
                saveBitmapAsPng(context, slot, bitmap)
            } finally {
                bitmap.recycle()
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun saveBitmapAsPng(context: Context, slot: WallpaperSlot, bitmap: Bitmap) {
        FileOutputStream(fileFor(context, slot)).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
    }

    fun importFromUri(context: Context, slot: WallpaperSlot, uri: Uri): Boolean {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            decodeAndSaveBytes(context, slot, rawBytes)
        } catch (_: Throwable) {
            false
        }
    }

    fun saveBytes(context: Context, slot: WallpaperSlot, bytes: ByteArray): Boolean = try {
        FileOutputStream(fileFor(context, slot)).use { it.write(bytes) }
        true
    } catch (_: Throwable) {
        false
    }

    fun readBytes(context: Context, slot: WallpaperSlot): ByteArray? {
        val f = fileFor(context, slot)
        if (!f.exists() || f.length() == 0L) return null
        return try {
            f.readBytes()
        } catch (_: Throwable) {
            null
        }
    }

    fun deleteSlot(context: Context, slot: WallpaperSlot): Boolean {
        val f = fileFor(context, slot)
        return !f.exists() || f.delete()
    }

    fun loadPreviewBitmap(context: Context, slot: WallpaperSlot, maxDim: Int = 640): Bitmap? {
        val f = fileFor(context, slot)
        if (!f.exists() || f.length() == 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            FileInputStream(f).use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxSide / sample > maxDim) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            FileInputStream(f).use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Throwable) {
            null
        }
    }

    fun applyWallpaper(context: Context, slot: WallpaperSlot): Boolean {
        val f = fileFor(context, slot)
        if (!f.exists() || f.length() == 0L) return false
        val wm = WallpaperManager.getInstance(context)
        val flag = if (slot == WallpaperSlot.HOME) {
            WallpaperManager.FLAG_SYSTEM
        } else {
            WallpaperManager.FLAG_LOCK
        }
        return try {
            FileInputStream(f).use { fis ->
                wm.setStream(fis, null, true, flag)
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    fun applyAllSavedWallpapers(context: Context): Pair<Int, Int> {
        var applied = 0
        var failed = 0
        for (slot in WallpaperSlot.entries) {
            if (!hasSlot(context, slot)) continue
            if (applyWallpaper(context, slot)) applied++ else failed++
        }
        return applied to failed
    }
}
