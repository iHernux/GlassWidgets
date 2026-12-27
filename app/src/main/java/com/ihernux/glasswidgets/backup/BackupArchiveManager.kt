package com.ihernux.glasswidgets.backup

import android.content.Context
import android.net.Uri
import android.os.Build
import com.ihernux.glasswidgets.BuildConfig
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.devsettings.DevSettingsManager
import com.ihernux.glasswidgets.devsettings.DevSettingsSnapshot
import com.ihernux.glasswidgets.devsettings.SimpleJson
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.Instant
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupManifest(
    val version: Int = CURRENT_VERSION,
    val appVersion: String,
    val exportedAt: String,
    val deviceModel: String,
    val hasHomeWallpaper: Boolean,
    val hasLockWallpaper: Boolean,
    val hasDevProfile: Boolean,
) {
    fun toJsonString(): String = SimpleJson.encodeObject(
        linkedMapOf(
            "version" to version,
            "appVersion" to appVersion,
            "exportedAt" to exportedAt,
            "deviceModel" to deviceModel,
            "hasHomeWallpaper" to hasHomeWallpaper,
            "hasLockWallpaper" to hasLockWallpaper,
            "hasDevProfile" to hasDevProfile,
        )
    )

    companion object {
        const val CURRENT_VERSION = 2

        fun fromJsonString(raw: String): BackupManifest? {
            val map = SimpleJson.parseObject(raw) ?: return null
            val version = (map["version"] as? Number)?.toInt() ?: CURRENT_VERSION
            return BackupManifest(
                version = version,
                appVersion = map["appVersion"] as? String ?: "",
                exportedAt = map["exportedAt"] as? String ?: "",
                deviceModel = map["deviceModel"] as? String ?: "",
                hasHomeWallpaper = map["hasHomeWallpaper"] as? Boolean ?: false,
                hasLockWallpaper = map["hasLockWallpaper"] as? Boolean ?: false,
                hasDevProfile = map["hasDevProfile"] as? Boolean ?: false,
            )
        }
    }
}

data class BackupPayload(
    val manifest: BackupManifest,
    val themeConfig: ThemeConfig,
    val devSettings: DevSettingsSnapshot? = null,
    val homeWallpaper: ByteArray? = null,
    val lockWallpaper: ByteArray? = null,
)

data class ExportResult(
    val success: Boolean,
    val devSettingsCount: Int = 0,
    val homeCapturedLive: Boolean = false,
    val lockCapturedLive: Boolean = false,
    val hasHomeWallpaper: Boolean = false,
    val hasLockWallpaper: Boolean = false,
)

data class RestoreSummary(
    val themeRestored: Boolean,
    val devProfileSaved: Boolean,
    val devAppliedCount: Int,
    val wallpapersSaved: Int,
    val wallpapersApplied: Int,
    val bluetoothAbsVolWarning: Boolean = false,
)

object BackupArchiveManager {
    private const val ENTRY_MANIFEST = "manifest.json"
    private const val ENTRY_THEME = "theme_config.json"
    private const val ENTRY_DEV_SETTINGS = "dev_settings.json"
    private const val MAX_ENTRY_BYTES = 25 * 1024 * 1024

    fun encodeThemeConfig(config: ThemeConfig): String = SimpleJson.encodeObject(
        linkedMapOf(
            "colorHex" to config.colorHex,
            "opacityPercent" to config.opacityPercent,
            "cornerRadiusDp" to config.cornerRadiusDp,
            "frostedBorder" to config.frostedBorder,
            "monochromeAlbumArt" to config.monochromeAlbumArt,
            "mediaSourceMode" to config.mediaSourceMode,
            "contact1Name" to config.contact1Name,
            "contact1Phone" to config.contact1Phone,
            "contact2Name" to config.contact2Name,
            "contact2Phone" to config.contact2Phone,
        )
    )

    fun decodeThemeConfig(raw: String): ThemeConfig? {
        val map = SimpleJson.parseObject(raw) ?: return null
        return ThemeConfig(
            colorHex = ThemeConfig.normalizeHex(map["colorHex"] as? String ?: ThemeConfig.DEFAULT_COLOR_HEX),
            opacityPercent = ThemeConfig.clampOpacity(
                (map["opacityPercent"] as? Number)?.toInt() ?: ThemeConfig.DEFAULT_OPACITY_PERCENT
            ),
            cornerRadiusDp = ThemeConfig.clampCornerDp(
                (map["cornerRadiusDp"] as? Number)?.toInt() ?: ThemeConfig.DEFAULT_CORNER_DP
            ),
            frostedBorder = map["frostedBorder"] as? Boolean ?: false,
            monochromeAlbumArt = map["monochromeAlbumArt"] as? Boolean ?: true,
            mediaSourceMode = ThemeConfig.normalizeMediaSourceMode(map["mediaSourceMode"] as? String),
            contact1Name = map["contact1Name"] as? String ?: "",
            contact1Phone = map["contact1Phone"] as? String ?: "",
            contact2Name = map["contact2Name"] as? String ?: "",
            contact2Phone = map["contact2Phone"] as? String ?: "",
        )
    }

    fun exportToStream(payload: BackupPayload, output: OutputStream) {
        ZipOutputStream(output).use { zos ->
            fun putBytes(name: String, data: ByteArray) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
            putBytes(ENTRY_MANIFEST, payload.manifest.toJsonString().toByteArray(Charsets.UTF_8))
            putBytes(ENTRY_THEME, encodeThemeConfig(payload.themeConfig).toByteArray(Charsets.UTF_8))
            payload.devSettings?.let {
                putBytes(ENTRY_DEV_SETTINGS, it.toJsonString().toByteArray(Charsets.UTF_8))
            }
            payload.homeWallpaper?.let { putBytes(WallpaperSlot.HOME.archivePath, it) }
            payload.lockWallpaper?.let { putBytes(WallpaperSlot.LOCK.archivePath, it) }
        }
    }

    fun importFromStream(input: InputStream): BackupPayload? {
        var manifestRaw: String? = null
        var themeRaw: String? = null
        var devRaw: String? = null
        var homeWp: ByteArray? = null
        var lockWp: ByteArray? = null

        ZipInputStream(input).use { zis ->
            while (true) {
                val entry = zis.nextEntry ?: break
                if (entry.isDirectory) {
                    zis.closeEntry()
                    continue
                }
                val bytes = readBounded(zis)
                when (entry.name) {
                    ENTRY_MANIFEST -> manifestRaw = bytes.toString(Charsets.UTF_8)
                    ENTRY_THEME -> themeRaw = bytes.toString(Charsets.UTF_8)
                    ENTRY_DEV_SETTINGS -> devRaw = bytes.toString(Charsets.UTF_8)
                    WallpaperSlot.HOME.archivePath -> homeWp = bytes
                    WallpaperSlot.LOCK.archivePath -> lockWp = bytes
                    // Legacy wallpapers/lock_ref.png entries are ignored cleanly.
                }
                zis.closeEntry()
            }
        }

        val theme = themeRaw?.let(::decodeThemeConfig) ?: return null
        val dev = devRaw?.let(DevSettingsSnapshot::fromJsonString)
        val manifest = manifestRaw?.let(BackupManifest::fromJsonString) ?: BackupManifest(
            appVersion = "",
            exportedAt = "",
            deviceModel = "",
            hasHomeWallpaper = homeWp != null,
            hasLockWallpaper = lockWp != null,
            hasDevProfile = dev != null,
        )
        return BackupPayload(
            manifest = manifest,
            themeConfig = theme,
            devSettings = dev,
            homeWallpaper = homeWp,
            lockWallpaper = lockWp,
        )
    }

    private fun readBounded(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > MAX_ENTRY_BYTES) {
                throw IllegalStateException("Archive entry exceeds size limit")
            }
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }

    private fun buildPayloadWithCapture(
        context: Context,
        captureLive: Boolean,
    ): Pair<BackupPayload, WallpaperCaptureResult> {
        val wpCapture = if (captureLive) {
            WallpaperBackupManager.captureAllFromSystem(context)
        } else {
            WallpaperCaptureResult(
                homeCapturedLive = false,
                lockCapturedLive = false,
                hasHomeSaved = WallpaperBackupManager.hasSlot(context, WallpaperSlot.HOME),
                hasLockSaved = WallpaperBackupManager.hasSlot(context, WallpaperSlot.LOCK),
            )
        }

        val theme = ThemeStore.load(context)
        val devProfile = if (captureLive && DevSettingsManager.isDeveloperOptionsEnabled(context)) {
            val fresh = DevSettingsManager.captureCurrent(context, "Kayıtlı Profil").snapshot
            DevSettingsManager.saveProfile(context, fresh)
            fresh
        } else {
            DevSettingsManager.loadProfile(context)
                ?: DevSettingsManager.loadAutoBackup(context)
                ?: DevSettingsManager.captureCurrent(context, "Kayıtlı Profil").snapshot
        }

        val homeWp = WallpaperBackupManager.readBytes(context, WallpaperSlot.HOME)
        val lockWp = WallpaperBackupManager.readBytes(context, WallpaperSlot.LOCK)
        val manifest = BackupManifest(
            version = BackupManifest.CURRENT_VERSION,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = Instant.now().toString(),
            deviceModel = Build.MODEL.orEmpty(),
            hasHomeWallpaper = homeWp != null,
            hasLockWallpaper = lockWp != null,
            hasDevProfile = true,
        )
        return BackupPayload(
            manifest = manifest,
            themeConfig = theme,
            devSettings = devProfile,
            homeWallpaper = homeWp,
            lockWallpaper = lockWp,
        ) to wpCapture
    }

    fun buildPayload(context: Context, captureLive: Boolean = true): BackupPayload =
        buildPayloadWithCapture(context, captureLive).first

    fun exportToUri(context: Context, uri: Uri, captureLive: Boolean = true): ExportResult {
        return try {
            val (payload, wpCapture) = buildPayloadWithCapture(context, captureLive)
            context.contentResolver.openOutputStream(uri)?.use { out ->
                exportToStream(payload, out)
            } ?: return ExportResult(success = false)
            ExportResult(
                success = true,
                devSettingsCount = payload.devSettings?.values?.size ?: 0,
                homeCapturedLive = wpCapture.homeCapturedLive,
                lockCapturedLive = wpCapture.lockCapturedLive,
                hasHomeWallpaper = payload.homeWallpaper != null,
                hasLockWallpaper = payload.lockWallpaper != null,
            )
        } catch (_: Throwable) {
            ExportResult(success = false)
        }
    }

    fun importFromUri(
        context: Context,
        uri: Uri,
        applyImmediately: Boolean = true,
    ): RestoreSummary? {
        val payload = try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                importFromStream(input)
            }
        } catch (_: Throwable) {
            null
        } ?: return null

        return restorePayload(context, payload, applyImmediately)
    }

    fun restorePayload(
        context: Context,
        payload: BackupPayload,
        applyImmediately: Boolean,
    ): RestoreSummary {
        ThemeStore.save(context, payload.themeConfig)
        if (applyImmediately) {
            ThemeStore.refreshAllWidgets(context)
        }

        var devSaved = false
        var devApplied = 0
        var btWarn = false
        payload.devSettings?.let { snapshot ->
            DevSettingsManager.saveProfile(context, snapshot)
            devSaved = true
            if (applyImmediately && DevSettingsManager.hasWriteSecureSettings(context)) {
                val res = DevSettingsManager.applyProfile(context, snapshot, includeAdbFlags = false)
                devApplied = res.appliedCount
                btWarn = res.bluetoothAbsVolWarning
            }
        }

        var wpSaved = 0
        payload.homeWallpaper?.let {
            if (WallpaperBackupManager.saveBytes(context, WallpaperSlot.HOME, it)) wpSaved++
        }
        payload.lockWallpaper?.let {
            if (WallpaperBackupManager.saveBytes(context, WallpaperSlot.LOCK, it)) wpSaved++
        }

        var wpApplied = 0
        if (applyImmediately) {
            wpApplied = WallpaperBackupManager.applyAllSavedWallpapers(context).first
        }

        return RestoreSummary(
            themeRestored = true,
            devProfileSaved = devSaved,
            devAppliedCount = devApplied,
            wallpapersSaved = wpSaved,
            wallpapersApplied = wpApplied,
            bluetoothAbsVolWarning = btWarn,
        )
    }

    fun restoreEverythingOnDevice(context: Context): RestoreSummary {
        ThemeStore.refreshAllWidgets(context)
        var devApplied = 0
        var btWarn = false
        val profile = DevSettingsManager.loadProfile(context)
            ?: DevSettingsManager.loadAutoBackup(context)
        if (profile != null && DevSettingsManager.hasWriteSecureSettings(context)) {
            val res = DevSettingsManager.applyProfile(context, profile, includeAdbFlags = false)
            devApplied = res.appliedCount
            btWarn = res.bluetoothAbsVolWarning
        }
        val (wpApplied, _) = WallpaperBackupManager.applyAllSavedWallpapers(context)
        return RestoreSummary(
            themeRestored = true,
            devProfileSaved = profile != null,
            devAppliedCount = devApplied,
            wallpapersSaved = 0,
            wallpapersApplied = wpApplied,
            bluetoothAbsVolWarning = btWarn,
        )
    }
}
