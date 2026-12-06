package com.ihernux.glasswidgets.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

object GlassBackgroundRenderer {

    fun dpToPx(context: Context, dp: Float): Int =
        Math.round(dp * context.resources.displayMetrics.density).coerceAtLeast(1)

    fun renderCardBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        config: ThemeConfig,
    ): Bitmap {
        val w = widthPx.coerceAtLeast(24)
        val h = heightPx.coerceAtLeast(24)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val rect = RectF(0.75f, 0.75f, w - 0.75f, h - 0.75f)
        val radius = cornerRadiusPx.coerceAtMost(minOf(w, h) / 2f)

        val baseArgb = ThemeConfig.resolveArgb(config.colorHex, config.opacityPercent)
        val r = Color.red(baseArgb)
        val g = Color.green(baseArgb)
        val b = Color.blue(baseArgb)
        val aTop = (Color.alpha(baseArgb) * 1.12f).toInt().coerceIn(0, 255)
        val aBottom = (Color.alpha(baseArgb) * 0.88f).toInt().coerceIn(0, 255)

        val topColor = Color.argb(aTop, r, g, b)
        val bottomColor = Color.argb(aBottom, r, g, b)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        if (config.frostedBorder) {
            val baseAlpha = Color.alpha(baseArgb).coerceAtLeast(10)
            val rimTopAlpha = (baseAlpha + 22).coerceIn(18, 84)
            val rimBottomAlpha = (baseAlpha / 2).coerceIn(8, 36)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                shader = LinearGradient(
                    0f, 0f, w.toFloat(), h.toFloat(),
                    Color.argb(rimTopAlpha, 255, 255, 255),
                    Color.argb(rimBottomAlpha, 220, 220, 220),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
        }
        return bmp
    }
}
