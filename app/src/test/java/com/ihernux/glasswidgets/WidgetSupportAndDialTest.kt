package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.widget.DirectDialFormatter
import com.ihernux.glasswidgets.widget.DirectDialLayout
import com.ihernux.glasswidgets.widget.WidgetSupport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class WidgetSupportAndDialTest {

    @Test
    fun directDialLayout_placesTwoConcentricNonOverlappingCirclesInsidePill() {
        val sizes = listOf(440f to 219f, 690f to 219f, 940f to 219f, 440f to 498f)
        for ((w, h) in sizes) {
            val m = DirectDialLayout.compute(w, h)
            assertTrue("Left circle out of bounds for ${w}x${h}", m.cx1 - m.circleRadius >= 0f)
            assertTrue("Right circle out of bounds for ${w}x${h}", m.cx2 + m.circleRadius <= w)
            assertTrue("Vertical top out of bounds for ${w}x${h}", m.cy - m.circleRadius >= 0f)
            assertTrue("Vertical bottom out of bounds for ${w}x${h}", m.cy + m.circleRadius <= h)
            assertTrue("Circles overlap for ${w}x${h}", m.cx1 + m.circleRadius < m.cx2 - m.circleRadius)
        }
    }

    @Test
    fun directDialLayout_keepsOuterPillVisibleAndInnerCirclesBrighter() {
        for (input in listOf(0, 6, 9, 12, 36, 45)) {
            val (outer, inner) = DirectDialLayout.resolveLayerOpacities(input)
            assertTrue("Expected visible outer pill for input=$input", outer >= 6)
            assertTrue("Expected inner circles brighter than outer pill for input=$input", inner > outer)
        }
        assertEquals(6 to 13, DirectDialLayout.resolveLayerOpacities(6))
        assertEquals(9 to 16, DirectDialLayout.resolveLayerOpacities(9))
    }

    @Test
    fun resolveWidgetDp_respectsOrientationDimensions() {
        val portrait = WidgetSupport.resolveWidgetDp(
            isLandscape = false,
            minW = 160,
            maxW = 240,
            minH = 60,
            maxH = 92,
            defaultW = 176,
            defaultH = 86,
        )
        assertEquals(160 to 92, portrait)

        val landscape = WidgetSupport.resolveWidgetDp(
            isLandscape = true,
            minW = 160,
            maxW = 240,
            minH = 60,
            maxH = 92,
            defaultW = 176,
            defaultH = 86,
        )
        assertEquals(240 to 60, landscape)
    }

    @Test
    fun selectPreferredSizeDp_picksOrientationAppropriateEntry() {
        val sizes = listOf(160f to 84f, 240f to 64f)
        assertEquals(160f to 84f, WidgetSupport.selectPreferredSizeDp(sizes, isLandscape = false))
        assertEquals(240f to 64f, WidgetSupport.selectPreferredSizeDp(sizes, isLandscape = true))
        assertNull(WidgetSupport.selectPreferredSizeDp(emptyList(), isLandscape = false))
    }

    @Test
    fun directDialFormatter_handlesTurkishMonogramAndPhoneSanitization() {
        val tr = Locale.forLanguageTag("tr-TR")
        assertEquals("İ", DirectDialFormatter.monogram("  ismail ", tr))
        assertEquals("Ç", DirectDialFormatter.monogram("çağrı", tr))
        assertEquals("", DirectDialFormatter.monogram("   ", tr))
        assertEquals("+905321234567", DirectDialFormatter.sanitizePhone(" +90 (532) 123-45 67 "))
        assertEquals("*100#", DirectDialFormatter.sanitizePhone("*100#"))
        assertEquals("Kişi ekle", DirectDialFormatter.displayLabel("", "", isTurkish = true))
        assertEquals("Add contact", DirectDialFormatter.displayLabel("", "", isTurkish = false))
    }
}
