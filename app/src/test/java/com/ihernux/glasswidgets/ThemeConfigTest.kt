package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.core.ThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeConfigTest {

    @Test
    fun resolveArgb_matchesDefaultFolderToneAt12Percent() {
        val argb = ThemeConfig.resolveArgb("#CCCCCC", 12)
        // round(12 * 255 / 100) = 31 = 0x1F
        assertEquals(0x1FCCCCCC, argb)
    }

    @Test
    fun normalizeHex_fallsBackOnInvalidInput() {
        assertEquals("#CCCCCC", ThemeConfig.normalizeHex("not-a-hex"))
        assertEquals("#CCCCCC", ThemeConfig.normalizeHex("#123"))
        assertEquals("#181A1F", ThemeConfig.normalizeHex(" 181a1f "))
    }

    @Test
    fun clampBounds_enforcesSafeRanges() {
        assertEquals(0, ThemeConfig.clampOpacity(-10))
        assertEquals(45, ThemeConfig.clampOpacity(90))
        assertEquals(8, ThemeConfig.clampCornerDp(2))
        assertEquals(36, ThemeConfig.clampCornerDp(64))
    }

    @Test
    fun normalizeMediaSourceMode_defaultsToYtMusicAndAcceptsValidModes() {
        assertEquals(ThemeConfig.MEDIA_SOURCE_YT_MUSIC, ThemeConfig.normalizeMediaSourceMode(null))
        assertEquals(ThemeConfig.MEDIA_SOURCE_YT_MUSIC, ThemeConfig.normalizeMediaSourceMode("unknown"))
        assertEquals(ThemeConfig.MEDIA_SOURCE_YT_MUSIC, ThemeConfig.normalizeMediaSourceMode("yt_music"))
        assertEquals(ThemeConfig.MEDIA_SOURCE_MUSIC_APPS, ThemeConfig.normalizeMediaSourceMode(" music_apps "))
        assertEquals(ThemeConfig.MEDIA_SOURCE_ANY, ThemeConfig.normalizeMediaSourceMode("ANY"))
    }
}
