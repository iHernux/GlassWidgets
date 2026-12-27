package com.ihernux.glasswidgets.devsettings

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.ihernux.glasswidgets.ui.MainActivity
import java.util.Locale

class TamiModeTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)
        if (!DevSettingsManager.hasWriteSecureSettings(this)) {
            Toast.makeText(
                this,
                if (isTr) "Önce GlassWidgets üzerinden güvenli ayar iznini ver." else "Grant WRITE_SECURE_SETTINGS in GlassWidgets first.",
                Toast.LENGTH_LONG,
            ).show()
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
            return
        }

        if (DevSettingsManager.isDeveloperOptionsEnabled(this)) {
            val result = DevSettingsManager.enterTamiMode(this, launchTami = true)
            val msg = if (result.failedKeys.isEmpty()) {
                if (isTr) "Ayarlar yedeklendi, Geliştirici Modu kapatıldı." else "Settings backed up, Developer Options disabled."
            } else {
                if (isTr) "Kısmi hata: ${result.failedKeys.size} ayar yazılamadı." else "Partial error: ${result.failedKeys.size} keys failed."
            }
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        } else {
            val result = DevSettingsManager.exitTamiModeAndRestore(this)
            val msg = if (isTr) {
                buildString {
                    append("Geliştirici Modu açıldı, ${result.appliedCount} ayar geri yüklendi.")
                    if (result.bluetoothAbsVolWarning) append(" (BT AbsVol kontrol et)")
                }
            } else {
                "Developer Options enabled, restored ${result.appliedCount} settings."
            }
            Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
        }
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val isTr = Locale.getDefault().language.equals("tr", ignoreCase = true)
        val devOn = DevSettingsManager.isDeveloperOptionsEnabled(this)
        if (!devOn) {
            tile.state = Tile.STATE_ACTIVE
            tile.label = if (isTr) "Tami Modu Açık" else "Tami Mode On"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isTr) "Geri yüklemek için dokun" else "Tap to restore"
            }
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.label = if (isTr) "Tami Modu" else "Tami Mode"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.subtitle = if (isTr) "Yedekle & kapat" else "Backup & disable"
            }
        }
        tile.updateTile()
    }
}
