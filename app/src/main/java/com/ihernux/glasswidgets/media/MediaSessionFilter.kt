package com.ihernux.glasswidgets.media

import com.ihernux.glasswidgets.core.ThemeConfig

data class MediaSessionCandidate(
    val packageName: String,
    val isPlaying: Boolean,
)

object MediaSessionFilter {
    const val YT_MUSIC_PKG = "com.google.android.apps.youtube.music"

    val MUSIC_PACKAGES: Set<String> = setOf(
        YT_MUSIC_PKG,
        "com.spotify.music",
        "com.sec.android.app.music",
        "com.apple.android.music",
        "com.soundcloud.android",
        "deezer.android.app",
        "com.aspiro.tidal",
        "com.amazon.mp3",
        "com.maxmpz.audioplayer",
        "in.krosbits.musicolet",
        "com.piyush.music",
    )

    fun isPackageAllowed(packageName: String, mode: String): Boolean {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return false
        return when (ThemeConfig.normalizeMediaSourceMode(mode)) {
            ThemeConfig.MEDIA_SOURCE_YT_MUSIC -> pkg == YT_MUSIC_PKG
            ThemeConfig.MEDIA_SOURCE_MUSIC_APPS -> pkg in MUSIC_PACKAGES
            else -> true
        }
    }

    fun selectIndex(
        candidates: List<MediaSessionCandidate>,
        mode: String = ThemeConfig.MEDIA_SOURCE_YT_MUSIC,
    ): Int? {
        if (candidates.isEmpty()) return null
        return when (ThemeConfig.normalizeMediaSourceMode(mode)) {
            ThemeConfig.MEDIA_SOURCE_YT_MUSIC -> {
                firstIndex(candidates) { it.packageName == YT_MUSIC_PKG && it.isPlaying }
                    ?: firstIndex(candidates) { it.packageName == YT_MUSIC_PKG }
            }
            ThemeConfig.MEDIA_SOURCE_MUSIC_APPS -> {
                firstIndex(candidates) { it.packageName == YT_MUSIC_PKG && it.isPlaying }
                    ?: firstIndex(candidates) { it.packageName in MUSIC_PACKAGES && it.isPlaying }
                    ?: firstIndex(candidates) { it.packageName == YT_MUSIC_PKG }
                    ?: firstIndex(candidates) { it.packageName in MUSIC_PACKAGES }
            }
            else -> {
                firstIndex(candidates) { it.packageName == YT_MUSIC_PKG && it.isPlaying }
                    ?: firstIndex(candidates) { it.isPlaying }
                    ?: firstIndex(candidates) { it.packageName == YT_MUSIC_PKG }
                    ?: 0
            }
        }
    }

    private inline fun firstIndex(
        items: List<MediaSessionCandidate>,
        predicate: (MediaSessionCandidate) -> Boolean,
    ): Int? {
        for (i in items.indices) {
            if (predicate(items[i])) return i
        }
        return null
    }
}
