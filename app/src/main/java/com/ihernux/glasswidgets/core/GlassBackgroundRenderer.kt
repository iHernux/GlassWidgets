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
        drawFrostedShape(canvas, rect, cornerRadiusPx, config)
        return bmp
    }

    fun drawFrostedShape(
        canvas: Canvas,
        rect: RectF,
        cornerRadiusPx: Float,
        config: ThemeConfig,
        topAlphaFactor: Float = 1.12f,
        bottomAlphaFactor: Float = 0.88f,
        minAlpha: Int = 0,
    ) {
        val w = rect.width().coerceAtLeast(1f)
        val h = rect.height().coerceAtLeast(1f)
        val radius = cornerRadiusPx.coerceAtMost(minOf(w, h) / 2f)

        val baseArgb = ThemeConfig.resolveArgb(config.colorHex, config.opacityPercent)
        val r = Color.red(baseArgb)
        val g = Color.green(baseArgb)
        val b = Color.blue(baseArgb)
        val effectiveAlpha = Color.alpha(baseArgb).coerceAtLeast(minAlpha)
        val aTop = (effectiveAlpha * topAlphaFactor).toInt().coerceIn(0, 255)
        val aBottom = (effectiveAlpha * bottomAlphaFactor).toInt().coerceIn(0, 255)

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                Color.argb(aTop, r, g, b),
                Color.argb(aBottom, r, g, b),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        if (config.frostedBorder) {
            val rimAlpha = effectiveAlpha.coerceAtLeast(10)
            val rimTopAlpha = (rimAlpha + 22).coerceIn(18, 84)
            val rimBottomAlpha = (rimAlpha / 2).coerceIn(8, 36)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5f
                shader = LinearGradient(
                    rect.left, rect.top, rect.right, rect.bottom,
                    Color.argb(rimTopAlpha, 255, 255, 255),
                    Color.argb(rimBottomAlpha, 220, 220, 220),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
        }
    }
}
