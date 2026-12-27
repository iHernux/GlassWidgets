package com.ihernux.glasswidgets.backup

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings

object SamsungShortcutLauncher {
    const val PKG_THEME_PARK = "com.samsung.android.themedesigner"
    const val PKG_HOME_UP = "com.samsung.android.app.homestar"
    const val PKG_LOCK_STAR = "com.samsung.systemui.lockstar"
    const val PKG_GOOD_LOCK = "com.samsung.android.goodlock"
    const val PKG_TAMI = "com.garanti.tami"

    private const val ACT_HOME_UP = "com.samsung.android.app.homestar.v2.ui.SplashActivity"
    private const val ACT_LOCK_STAR = "com.samsung.systemui.lockstar.presentation.settings.launch.LockStarLaunchActivity"

    fun openThemePark(context: Context): Boolean =
        tryLaunchPackage(context, PKG_THEME_PARK) || tryLaunchPackage(context, PKG_GOOD_LOCK)

    fun openHomeUp(context: Context): Boolean =
        tryLaunchPackage(context, PKG_HOME_UP) ||
            tryLaunchComponent(context, PKG_HOME_UP, ACT_HOME_UP) ||
            tryLaunchPackage(context, PKG_GOOD_LOCK)

    fun openLockStar(context: Context): Boolean =
        tryLaunchComponent(context, PKG_LOCK_STAR, ACT_LOCK_STAR) ||
            tryLaunchPackage(context, PKG_LOCK_STAR) ||
            tryLaunchPackage(context, PKG_GOOD_LOCK)

    fun openGoodLock(context: Context): Boolean =
        tryLaunchPackage(context, PKG_GOOD_LOCK)

    fun openLockScreenSettings(context: Context): Boolean =
        tryLaunchAction(context, Settings.ACTION_SECURITY_SETTINGS) ||
            tryLaunchAction(context, Intent.ACTION_SET_WALLPAPER)

    fun openWallpaperPicker(context: Context): Boolean =
        tryLaunchAction(context, Intent.ACTION_SET_WALLPAPER)

    fun openDeveloperOptions(context: Context): Boolean =
        tryLaunchAction(context, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)

    fun openWriteSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStart(context, intent)
    }

    fun openAllFilesAccess(context: Context): Boolean {
        val pkgIntent = Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
            data = android.net.Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStart(context, pkgIntent) ||
            tryLaunchAction(context, Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
    }

    fun openTami(context: Context): Boolean =
        tryLaunchPackage(context, PKG_TAMI)

    private fun tryLaunchPackage(context: Context, pkg: String): Boolean {
        val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return tryStart(context, intent)
    }

    private fun tryLaunchComponent(context: Context, pkg: String, cls: String): Boolean {
        val intent = Intent().apply {
            component = ComponentName(pkg, cls)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStart(context, intent)
    }

    private fun tryLaunchAction(context: Context, action: String): Boolean {
        val intent = Intent(action).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return tryStart(context, intent)
    }

    private fun tryStart(context: Context, intent: Intent): Boolean = try {
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }
}
