package com.ihernux.glasswidgets.backup

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

enum class WallpaperSlot(val fileName: String, val archivePath: String) {
    HOME("home.png", "wallpapers/home.png"),
    LOCK("lock.png", "wallpapers/lock.png"),
    LOCK_REFERENCE("lock_ref.png", "wallpapers/lock_ref.png"),
}

object WallpaperBackupManager {
    private const val DIR_NAME = "wallpapers"
    private const val MAX_DIM = 3072

    fun fileFor(context: Context, slot: WallpaperSlot): File {
        val dir = File(context.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, slot.fileName)
    }

    fun hasSlot(context: Context, slot: WallpaperSlot): Boolean {
        val f = fileFor(context, slot)
        return f.exists() && f.length() > 0L
    }

    fun importFromUri(context: Context, slot: WallpaperSlot, uri: Uri): Boolean {
        val outFile = fileFor(context, slot)
        return try {
            // Read bounds first
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return false

            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sample = 1
            while (maxSide / sample > MAX_DIM) sample *= 2

            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            } ?: return false

            try {
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
            } finally {
                bitmap.recycle()
            }
            true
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
        if (slot == WallpaperSlot.LOCK_REFERENCE) return false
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
        for (slot in listOf(WallpaperSlot.HOME, WallpaperSlot.LOCK)) {
            if (!hasSlot(context, slot)) continue
            if (applyWallpaper(context, slot)) applied++ else failed++
        }
        return applied to failed
    }
}
