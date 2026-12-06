package com.ihernux.glasswidgets.screentime

data class ScreenTimeMetrics(
    val showDonut: Boolean,
    val isPillShape: Boolean,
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
        val isPillShape = w >= h * 1.60f

        val labelBaselineY = h * 0.42f
        val valueBaselineY = h * 0.68f

        if (!showDonut) {
            val padX = (w * 0.10f).coerceAtLeast(10f)
            return ScreenTimeMetrics(
                showDonut = false,
                isPillShape = isPillShape,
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

        val donutDiameter = minOf(h * 0.78f, w * 0.38f).coerceAtLeast(32f)
        val strokeWidth = (donutDiameter * 0.28f).coerceIn(6f, donutDiameter * 0.34f)
        val ringRadius = ((donutDiameter - strokeWidth) / 2f).coerceAtLeast(8f)
        val padRight = if (isPillShape) {
            ((h - donutDiameter) * 0.5f).coerceAtLeast(8f)
        } else {
            maxOf(w * 0.065f, 14f)
        }
        val ringCenterX = w - padRight - donutDiameter * 0.5f
        val ringCenterY = h * 0.5f
        val ringLeftEdge = ringCenterX - donutDiameter * 0.5f
        val padX = maxOf(w * 0.085f, padRight * 1.1f)
        val gap = maxOf(w * 0.045f, 12f)
        val textLeftX = padX
        val maxTextWidth = (ringLeftEdge - gap - textLeftX).coerceAtLeast(24f)

        return ScreenTimeMetrics(
            showDonut = true,
            isPillShape = isPillShape,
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
