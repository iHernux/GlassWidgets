package com.ihernux.glasswidgets.widget

import com.ihernux.glasswidgets.core.ThemeConfig

data class DirectDialMetrics(
    val pillRadius: Float,
    val circleDiameter: Float,
    val circleRadius: Float,
    val cx1: Float,
    val cx2: Float,
    val cy: Float,
)

object DirectDialLayout {

    fun resolveLayerOpacities(baseOpacityPercent: Int): Pair<Int, Int> {
        val outer = baseOpacityPercent.coerceIn(6, 36)
        val inner = (outer + 7).coerceIn(13, ThemeConfig.MAX_OPACITY)
        return outer to inner
    }

    fun compute(widthPx: Float, heightPx: Float): DirectDialMetrics {
        val w = widthPx.coerceAtLeast(80f)
        val h = heightPx.coerceAtLeast(48f)
        val isPill = w >= h * 1.40f
        val pillRadius = if (isPill) h * 0.5f else minOf(w, h) * 0.25f
        val pad = (minOf(w, h) * 0.085f).coerceIn(6f, 24f)
        val circleDiameter = minOf(h - pad * 2f, (w - pad * 3f) * 0.5f).coerceAtLeast(24f)
        val circleRadius = circleDiameter * 0.5f
        val cy = h * 0.5f

        val (cx1, cx2) = if (isPill) {
            val sidePad = ((h - circleDiameter) * 0.5f).coerceAtLeast(pad)
            if (sidePad * 2f + circleDiameter * 2f + pad <= w) {
                (sidePad + circleRadius) to (w - sidePad - circleRadius)
            } else {
                (w * 0.25f) to (w * 0.75f)
            }
        } else {
            (w * 0.25f) to (w * 0.75f)
        }

        return DirectDialMetrics(
            pillRadius = pillRadius,
            circleDiameter = circleDiameter,
            circleRadius = circleRadius,
            cx1 = cx1,
            cx2 = cx2,
            cy = cy,
        )
    }
}
