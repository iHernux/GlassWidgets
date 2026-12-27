package com.ihernux.glasswidgets.devsettings

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.ihernux.glasswidgets.backup.SamsungShortcutLauncher
import java.time.Instant

data class CaptureResult(
    val snapshot: DevSettingsSnapshot,
    val devOptionsWereOff: Boolean,
)

data class ApplyResult(
    val appliedCount: Int,
    val skippedSystemCount: Int,
    val failedKeys: List<String>,
    val bluetoothAbsVolWarning: Boolean = false,
)

object DevSettingsManager {
    private const val PREFS_NAME = "glass_dev_settings_prefs"
    private const val KEY_PROFILE_JSON = "saved_profile_json"
    private const val KEY_AUTO_BACKUP_JSON = "auto_backup_json"

    const val PROP_BT_DISABLE_ABS_VOL = "persist.bluetooth.disableabsvol"
    const val ADB_GRANT_COMMAND =
        "adb shell pm grant com.ihernux.glasswidgets android.permission.WRITE_SECURE_SETTINGS"

    fun hasWriteSecureSettings(context: Context): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS,
        ) == PackageManager.PERMISSION_GRANTED

    fun canWriteSystemSettings(context: Context): Boolean = Settings.System.canWrite(context)

    fun isDeveloperOptionsEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(
            context.contentResolver,
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,
            0,
        ) == 1
    } catch (_: Throwable) {
        false
    }

    @SuppressLint("PrivateApi")
    fun readSystemProperty(name: String): String = try {
        val clazz = Class.forName("android.os.SystemProperties")
        val method = clazz.getMethod("get", String::class.java, String::class.java)
        (method.invoke(null, name, "") as? String).orEmpty()
    } catch (_: Throwable) {
        ""
    }

    fun isBluetoothAbsVolDisabled(): Boolean =
        readSystemProperty(PROP_BT_DISABLE_ABS_VOL).equals("true", ignoreCase = true)

    fun readAnimationScale(context: Context): String = try {
        Settings.Global.getString(context.contentResolver, "animator_duration_scale").orEmpty()
    } catch (_: Throwable) {
        ""
    }

    fun captureCurrent(
        context: Context,
        profileName: String = "Kayıtlı Profil",
    ): CaptureResult {
        val resolver = context.contentResolver
        val values = linkedMapOf<String, String>()
        for (spec in DevSettingsCatalog.specs) {
            val raw = try {
                when (spec.namespace) {
                    SettingNamespace.GLOBAL -> Settings.Global.getString(resolver, spec.key)
                    SettingNamespace.SECURE -> Settings.Secure.getString(resolver, spec.key)
                    SettingNamespace.SYSTEM -> Settings.System.getString(resolver, spec.key)
                }
            } catch (_: Throwable) {
                null
            }
            if (!raw.isNullOrBlank()) {
                values[spec.fullKey] = raw
            }
        }
        val snapshot = DevSettingsSnapshot(
            capturedAtIso = Instant.now().toString(),
            profileName = profileName,
            values = values,
        )
        return CaptureResult(
            snapshot = snapshot,
            devOptionsWereOff = !isDeveloperOptionsEnabled(context),
        )
    }

    fun saveProfile(context: Context, snapshot: DevSettingsSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROFILE_JSON, snapshot.toJsonString())
            .apply()
    }

    fun loadProfile(context: Context): DevSettingsSnapshot? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_PROFILE_JSON, null) ?: return null
        return DevSettingsSnapshot.fromJsonString(raw)
    }

    fun saveAutoBackup(context: Context, snapshot: DevSettingsSnapshot) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_AUTO_BACKUP_JSON, snapshot.toJsonString())
            .apply()
    }

    fun loadAutoBackup(context: Context): DevSettingsSnapshot? {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_AUTO_BACKUP_JSON, null) ?: return null
        return DevSettingsSnapshot.fromJsonString(raw)
    }

    fun applyProfile(
        context: Context,
        snapshot: DevSettingsSnapshot,
        includeAdbFlags: Boolean = false,
    ): ApplyResult {
        val hasSecure = hasWriteSecureSettings(context)
        val hasSystem = canWriteSystemSettings(context)
        val resolver = context.contentResolver

        var applied = 0
        var skippedSystem = 0
        val failed = mutableListOf<String>()

        // Ensure developer options are enabled first when applying a profile.
        val devKey = "global/development_settings_enabled"
        val wantsDevOn = snapshot.values[devKey] == "1" || snapshot.values[devKey] == null
        if (hasSecure && wantsDevOn) {
            try {
                Settings.Global.putString(resolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, "1")
                applied++
            } catch (_: Throwable) {
                failed.add(devKey)
            }
        }

        for ((fullKey, value) in snapshot.values) {
            if (fullKey == devKey) {
                if (!wantsDevOn && hasSecure) {
                    if (writeSetting(resolver, SettingNamespace.GLOBAL, "development_settings_enabled", value)) {
                        applied++
                    } else {
                        failed.add(fullKey)
                    }
                }
                continue
            }
            if (!includeAdbFlags && fullKey in DevSettingsCatalog.ADB_KEYS) continue
            val parsed = DevSettingsCatalog.parseFullKey(fullKey) ?: continue
            val (ns, key) = parsed
            when (ns) {
                SettingNamespace.GLOBAL, SettingNamespace.SECURE -> {
                    if (!hasSecure) {
                        failed.add(fullKey)
                        continue
                    }
                    if (writeSetting(resolver, ns, key, value)) {
                        applied++
                    } else {
                        failed.add(fullKey)
                    }
                }
                SettingNamespace.SYSTEM -> {
                    if (!hasSystem) {
                        skippedSystem++
                        continue
                    }
                    if (writeSetting(resolver, ns, key, value)) {
                        applied++
                    } else {
                        failed.add(fullKey)
                    }
                }
            }
        }

        return ApplyResult(
            appliedCount = applied,
            skippedSystemCount = skippedSystem,
            failedKeys = failed,
            bluetoothAbsVolWarning = !isBluetoothAbsVolDisabled(),
        )
    }

    fun applyAnimationScale(context: Context, scale: String): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        val resolver = context.contentResolver
        val keys = listOf(
            "window_animation_scale",
            "transition_animation_scale",
            "animator_duration_scale",
        )
        var allOk = true
        for (key in keys) {
            if (!writeSetting(resolver, SettingNamespace.GLOBAL, key, scale)) {
                allOk = false
            }
        }
        val existing = loadProfile(context) ?: DevSettingsCatalog.defaultA55Preset()
        val updatedValues = existing.values.toMutableMap().apply {
            for (key in keys) put("global/$key", scale)
        }
        saveProfile(
            context,
            existing.copy(
                capturedAtIso = Instant.now().toString(),
                values = updatedValues,
            ),
        )
        return allOk
    }

    fun enterTamiMode(context: Context, launchTami: Boolean): ApplyResult {
        if (!hasWriteSecureSettings(context)) {
            return ApplyResult(
                appliedCount = 0,
                skippedSystemCount = 0,
                failedKeys = listOf("WRITE_SECURE_SETTINGS"),
            )
        }
        if (isDeveloperOptionsEnabled(context)) {
            val captured = captureCurrent(context, profileName = "Tami Öncesi Otomatik Yedek")
            saveAutoBackup(context, captured.snapshot)
            if (loadProfile(context) == null) {
                saveProfile(context, captured.snapshot.copy(profileName = "Kayıtlı Profil"))
            }
        }
        val resolver = context.contentResolver
        val failed = mutableListOf<String>()
        var applied = 0
        for ((key, value) in listOf(
            "adb_enabled" to "0",
            "adb_wifi_enabled" to "0",
            Settings.Global.DEVELOPMENT_SETTINGS_ENABLED to "0",
        )) {
            if (writeSetting(resolver, SettingNamespace.GLOBAL, key, value)) {
                applied++
            } else {
                failed.add("global/$key")
            }
        }
        if (launchTami) {
            SamsungShortcutLauncher.openTami(context)
        }
        return ApplyResult(
            appliedCount = applied,
            skippedSystemCount = 0,
            failedKeys = failed,
        )
    }

    fun exitTamiModeAndRestore(context: Context): ApplyResult {
        if (!hasWriteSecureSettings(context)) {
            return ApplyResult(
                appliedCount = 0,
                skippedSystemCount = 0,
                failedKeys = listOf("WRITE_SECURE_SETTINGS"),
            )
        }
        val target = loadAutoBackup(context)
            ?: loadProfile(context)
            ?: DevSettingsCatalog.defaultA55Preset()
        return applyProfile(context, target, includeAdbFlags = false)
    }

    private fun writeSetting(
        resolver: android.content.ContentResolver,
        ns: SettingNamespace,
        key: String,
        value: String,
    ): Boolean = try {
        when (ns) {
            SettingNamespace.GLOBAL -> Settings.Global.putString(resolver, key, value)
            SettingNamespace.SECURE -> Settings.Secure.putString(resolver, key, value)
            SettingNamespace.SYSTEM -> Settings.System.putString(resolver, key, value)
        }
    } catch (_: Throwable) {
        false
    }
}
