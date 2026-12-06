package com.ihernux.glasswidgets.core

data class ThemeConfig(
    val colorHex: String = DEFAULT_COLOR_HEX,
    val opacityPercent: Int = DEFAULT_OPACITY_PERCENT,
    val cornerRadiusDp: Int = DEFAULT_CORNER_DP,
    val frostedBorder: Boolean = false,
    val monochromeAlbumArt: Boolean = true,
    val mediaSourceMode: String = MEDIA_SOURCE_YT_MUSIC,
    val contact1Name: String = "",
    val contact1Phone: String = "",
    val contact2Name: String = "",
    val contact2Phone: String = "",
) {
    companion object {
        const val DEFAULT_COLOR_HEX = "#CCCCCC"
        const val DEFAULT_OPACITY_PERCENT = 9
        const val DEFAULT_CORNER_DP = 20
        const val MIN_OPACITY = 0
        const val MAX_OPACITY = 45
        const val MIN_CORNER_DP = 8
        const val MAX_CORNER_DP = 36

        const val MEDIA_SOURCE_YT_MUSIC = "YT_MUSIC"
        const val MEDIA_SOURCE_MUSIC_APPS = "MUSIC_APPS"
        const val MEDIA_SOURCE_ANY = "ANY"

        private const val DEFAULT_RGB = 0xCCCCCC

        fun normalizeMediaSourceMode(raw: String?): String = when (raw?.trim()?.uppercase()) {
            MEDIA_SOURCE_MUSIC_APPS -> MEDIA_SOURCE_MUSIC_APPS
            MEDIA_SOURCE_ANY -> MEDIA_SOURCE_ANY
            else -> MEDIA_SOURCE_YT_MUSIC
        }

        fun clampOpacity(value: Int): Int = value.coerceIn(MIN_OPACITY, MAX_OPACITY)

        fun clampCornerDp(value: Int): Int = value.coerceIn(MIN_CORNER_DP, MAX_CORNER_DP)

        fun normalizeHex(raw: String): String {
            val cleaned = raw.trim().removePrefix("#").uppercase()
            if (cleaned.length != 6 || cleaned.any { it !in "0123456789ABCDEF" }) {
                return DEFAULT_COLOR_HEX
            }
            return "#$cleaned"
        }

        fun parseColorHex(hex: String): Int {
            val normalized = normalizeHex(hex).removePrefix("#")
            val rgb = normalized.toIntOrNull(16) ?: DEFAULT_RGB
            return (0xFF shl 24) or (rgb and 0xFFFFFF)
        }

        fun resolveArgb(colorHex: String, opacityPercent: Int): Int {
            val rgb = parseColorHex(colorHex) and 0xFFFFFF
            val clamped = clampOpacity(opacityPercent)
            val alpha = Math.round(clamped * 255f / 100f).coerceIn(0, 255)
            return (alpha shl 24) or rgb
        }
    }
}
