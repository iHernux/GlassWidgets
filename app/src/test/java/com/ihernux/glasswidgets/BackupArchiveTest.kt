package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.backup.BackupArchiveManager
import com.ihernux.glasswidgets.backup.BackupManifest
import com.ihernux.glasswidgets.backup.BackupPayload
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.devsettings.DevSettingsCatalog
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class BackupArchiveTest {

    @Test
    fun exportAndImport_roundTripsThemeDevProfileAndWallpapers() {
        val theme = ThemeConfig(
            colorHex = "#CCCCCC",
            opacityPercent = 9,
            cornerRadiusDp = 20,
            frostedBorder = true,
            monochromeAlbumArt = true,
            mediaSourceMode = ThemeConfig.MEDIA_SOURCE_MUSIC_APPS,
            contact1Name = "Anne",
            contact1Phone = "+905551112233",
            contact2Name = "Baba",
            contact2Phone = "+905554445566",
        )
        val dev = DevSettingsCatalog.defaultA55Preset("2026-12-27T14:00:00Z")
        val homeBytes = byteArrayOf(1, 2, 3, 4, 5)
        val lockBytes = byteArrayOf(10, 20, 30, 40)
        val manifest = BackupManifest(
            version = BackupManifest.CURRENT_VERSION,
            appVersion = "0.2.2",
            exportedAt = "2026-12-27T14:00:00Z",
            deviceModel = "SM-A556E",
            hasHomeWallpaper = true,
            hasLockWallpaper = true,
            hasDevProfile = true,
        )

        val baos = ByteArrayOutputStream()
        BackupArchiveManager.exportToStream(
            BackupPayload(
                manifest = manifest,
                themeConfig = theme,
                devSettings = dev,
                homeWallpaper = homeBytes,
                lockWallpaper = lockBytes,
            ),
            baos,
        )

        val imported = BackupArchiveManager.importFromStream(ByteArrayInputStream(baos.toByteArray()))
        assertNotNull(imported)
        assertEquals(manifest, imported!!.manifest)
        assertEquals(theme, imported.themeConfig)
        assertEquals(dev, imported.devSettings)
        assertArrayEquals(homeBytes, imported.homeWallpaper)
        assertArrayEquals(lockBytes, imported.lockWallpaper)
    }

    @Test
    fun importFromStream_ignoresLegacyLockRefAndRejectsEmptyArchive() {
        val emptyZip = ByteArrayOutputStream().also {
            ZipOutputStream(it).close()
        }.toByteArray()
        assertNull(BackupArchiveManager.importFromStream(ByteArrayInputStream(emptyZip)))

        val legacyZip = ByteArrayOutputStream().also { out ->
            ZipOutputStream(out).use { zos ->
                zos.putNextEntry(ZipEntry("theme_config.json"))
                zos.write(BackupArchiveManager.encodeThemeConfig(ThemeConfig()).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
                zos.putNextEntry(ZipEntry("wallpapers/lock_ref.png"))
                zos.write(byteArrayOf(7, 8, 9))
                zos.closeEntry()
            }
        }.toByteArray()
        val imported = BackupArchiveManager.importFromStream(ByteArrayInputStream(legacyZip))
        assertNotNull(imported)
        assertEquals(ThemeConfig(), imported!!.themeConfig)
    }
}
