package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.media.MediaSessionCandidate
import com.ihernux.glasswidgets.media.MediaSessionFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaSessionFilterTest {

    @Test
    fun isPackageAllowed_enforcesConfiguredSourceFilter() {
        assertTrue(MediaSessionFilter.isPackageAllowed(MediaSessionFilter.YT_MUSIC_PKG, ThemeConfig.MEDIA_SOURCE_YT_MUSIC))
        assertFalse(MediaSessionFilter.isPackageAllowed("com.spotify.music", ThemeConfig.MEDIA_SOURCE_YT_MUSIC))
        assertFalse(MediaSessionFilter.isPackageAllowed("com.sec.android.app.sbrowser", ThemeConfig.MEDIA_SOURCE_YT_MUSIC))
        assertFalse(MediaSessionFilter.isPackageAllowed("", ThemeConfig.MEDIA_SOURCE_YT_MUSIC))

        assertTrue(MediaSessionFilter.isPackageAllowed("com.spotify.music", ThemeConfig.MEDIA_SOURCE_MUSIC_APPS))
        assertFalse(MediaSessionFilter.isPackageAllowed("com.sec.android.app.sbrowser", ThemeConfig.MEDIA_SOURCE_MUSIC_APPS))

        assertTrue(MediaSessionFilter.isPackageAllowed("com.sec.android.app.sbrowser", ThemeConfig.MEDIA_SOURCE_ANY))
        assertFalse(MediaSessionFilter.isPackageAllowed("", ThemeConfig.MEDIA_SOURCE_ANY))
    }

    @Test
    fun ytMusicMode_ignoresOtherPlayingAudioAndReturnsNull() {
        val sessions = listOf(
            MediaSessionCandidate("com.google.android.youtube", isPlaying = true),
            MediaSessionCandidate("com.instagram.android", isPlaying = true),
            MediaSessionCandidate("com.spotify.music", isPlaying = true),
        )
        assertNull(MediaSessionFilter.selectIndex(sessions, ThemeConfig.MEDIA_SOURCE_YT_MUSIC))
    }

    @Test
    fun ytMusicMode_picksYtMusicEvenWhenOtherVideoPlays() {
        val sessions = listOf(
            MediaSessionCandidate("com.google.android.youtube", isPlaying = true),
            MediaSessionCandidate(MediaSessionFilter.YT_MUSIC_PKG, isPlaying = false),
        )
        assertEquals(1, MediaSessionFilter.selectIndex(sessions, ThemeConfig.MEDIA_SOURCE_YT_MUSIC))
    }

    @Test
    fun musicAppsMode_ignoresVideoAppsButAllowsSpotify() {
        val sessions = listOf(
            MediaSessionCandidate("com.google.android.youtube", isPlaying = true),
            MediaSessionCandidate("com.spotify.music", isPlaying = true),
        )
        assertEquals(1, MediaSessionFilter.selectIndex(sessions, ThemeConfig.MEDIA_SOURCE_MUSIC_APPS))

        val videoOnly = listOf(MediaSessionCandidate("com.android.chrome", isPlaying = true))
        assertNull(MediaSessionFilter.selectIndex(videoOnly, ThemeConfig.MEDIA_SOURCE_MUSIC_APPS))
    }

    @Test
    fun anyMode_prefersPlayingYtMusicThenAnyPlayingSession() {
        val sessions = listOf(
            MediaSessionCandidate("com.spotify.music", isPlaying = false),
            MediaSessionCandidate("com.google.android.youtube", isPlaying = true),
            MediaSessionCandidate(MediaSessionFilter.YT_MUSIC_PKG, isPlaying = true),
        )
        assertEquals(2, MediaSessionFilter.selectIndex(sessions, ThemeConfig.MEDIA_SOURCE_ANY))

        val noYtMusic = listOf(
            MediaSessionCandidate("com.spotify.music", isPlaying = false),
            MediaSessionCandidate("com.google.android.youtube", isPlaying = true),
        )
        assertEquals(1, MediaSessionFilter.selectIndex(noYtMusic, ThemeConfig.MEDIA_SOURCE_ANY))
    }
}
