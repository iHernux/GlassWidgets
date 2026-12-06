package com.ihernux.glasswidgets.screentime

data class ScreenTimeMetrics(
    val showDonut: Boolean,
    val padX: Float,
    val textLeftX: Float,
    val maxTextWidth: Float,
    val labelBaselineY: Float,
    val valueBaselineY: Float,
    val donutDiameter: Float,
    val strokeWidth: Float,
    val ringRadius: Float,
    val ringCenterX: Float,
    val ringCenterY: Float,
    val ringLeftEdge: Float,
)

object ScreenTimeLayout {

    fun compute(widthPx: Float, heightPx: Float): ScreenTimeMetrics {
        val w = widthPx.coerceAtLeast(48f)
        val h = heightPx.coerceAtLeast(48f)
        val showDonut = w >= h * 1.25f

        val padX = if (showDonut) {
            (w * 0.085f).coerceAtLeast(10f)
        } else {
            (w * 0.10f).coerceAtLeast(8f)
        }

        val labelBaselineY = h * 0.38f
        val valueBaselineY = h * 0.72f

        if (!showDonut) {
            return ScreenTimeMetrics(
                showDonut = false,
                padX = padX,
                textLeftX = padX,
                maxTextWidth = (w - padX * 2f).coerceAtLeast(24f),
                labelBaselineY = labelBaselineY,
                valueBaselineY = valueBaselineY,
                donutDiameter = 0f,
                strokeWidth = 0f,
                ringRadius = 0f,
                ringCenterX = w,
                ringCenterY = h * 0.5f,
                ringLeftEdge = w,
            )
        }

        val donutDiameter = minOf(h * 0.64f, w * 0.28f).coerceAtLeast(24f)
        val strokeWidth = (donutDiameter * 0.17f).coerceIn(4f, 16f)
        val ringRadius = ((donutDiameter - strokeWidth) / 2f).coerceAtLeast(8f)
        val ringCenterX = w - padX - donutDiameter / 2f
        val ringCenterY = h * 0.5f
        val ringLeftEdge = ringCenterX - donutDiameter / 2f
        val gap = maxOf(w * 0.055f, 12f)
        val textLeftX = padX
        val maxTextWidth = (ringLeftEdge - gap - textLeftX).coerceAtLeast(24f)

        return ScreenTimeMetrics(
            showDonut = true,
            padX = padX,
            textLeftX = textLeftX,
            maxTextWidth = maxTextWidth,
            labelBaselineY = labelBaselineY,
            valueBaselineY = valueBaselineY,
            donutDiameter = donutDiameter,
            strokeWidth = strokeWidth,
            ringRadius = ringRadius,
            ringCenterX = ringCenterX,
            ringCenterY = ringCenterY,
            ringLeftEdge = ringLeftEdge,
        )
    }
}
