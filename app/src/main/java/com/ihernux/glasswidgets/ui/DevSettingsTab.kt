package com.ihernux.glasswidgets.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ihernux.glasswidgets.backup.SamsungShortcutLauncher
import com.ihernux.glasswidgets.devsettings.DevSettingsCatalog
import com.ihernux.glasswidgets.devsettings.DevSettingsManager

@Composable
fun DevSettingsTab(isTr: Boolean, refreshNonce: Int) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasSecure by remember { mutableStateOf(DevSettingsManager.hasWriteSecureSettings(context)) }
    var hasSystem by remember { mutableStateOf(DevSettingsManager.canWriteSystemSettings(context)) }
    var devOn by remember { mutableStateOf(DevSettingsManager.isDeveloperOptionsEnabled(context)) }
    var animScale by remember { mutableStateOf(DevSettingsManager.readAnimationScale(context)) }
    var btAbsVolDisabled by remember { mutableStateOf(DevSettingsManager.isBluetoothAbsVolDisabled()) }
    var savedProfile by remember(refreshNonce) { mutableStateOf(DevSettingsManager.loadProfile(context)) }
    var status by remember { mutableStateOf("") }
    var statusWarning by remember { mutableStateOf(false) }

    fun refreshState() {
        hasSecure = DevSettingsManager.hasWriteSecureSettings(context)
        hasSystem = DevSettingsManager.canWriteSystemSettings(context)
        devOn = DevSettingsManager.isDeveloperOptionsEnabled(context)
        animScale = DevSettingsManager.readAnimationScale(context)
        btAbsVolDisabled = DevSettingsManager.isBluetoothAbsVolDisabled()
        savedProfile = DevSettingsManager.loadProfile(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Big Tami Mode Card
        SectionCard(title = if (isTr) "Tami Modu (Tek Tık)" else "Tami Mode (One-Tap)") {
            Text(
                text = if (devOn) {
                    if (isTr) {
                        "Geliştirici Seçenekleri şu an AÇIK. Basınca mevcut ayarların otomatik yedeklenir, geliştirici modu kapanır ve Tami açılır."
                    } else {
                        "Developer Options are currently ON. Tap to back up settings, disable Developer Options, and launch Tami."
                    }
                } else {
                    if (isTr) {
                        "Geliştirici Seçenekleri şu an KAPALI. Tami'den çıktıktan sonra tek tıkla açıp tüm ayarlarını geri yükleyebilirsin."
                    } else {
                        "Developer Options are currently OFF. Tap to re-enable them and restore your saved profile."
                    }
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )

            Button(
                onClick = {
                    if (!hasSecure) {
                        status = if (isTr) "Önce aşağıdaki WRITE_SECURE_SETTINGS iznini ver." else "Grant WRITE_SECURE_SETTINGS below first."
                        statusWarning = true
                        return@Button
                    }
                    if (devOn) {
                        val res = DevSettingsManager.enterTamiMode(context, launchTami = true)
                        refreshState()
                        status = if (res.failedKeys.isEmpty()) {
                            statusWarning = false
                            if (isTr) "Ayarlar yedeklendi, Geliştirici Modu kapatıldı." else "Backed up & disabled Developer Options."
                        } else {
                            statusWarning = true
                            if (isTr) "Yazılamayan: ${res.failedKeys.joinToString()}" else "Failed: ${res.failedKeys.joinToString()}"
                        }
                    } else {
                        val res = DevSettingsManager.exitTamiModeAndRestore(context)
                        refreshState()
                        statusWarning = res.failedKeys.isNotEmpty() || res.bluetoothAbsVolWarning
                        status = if (isTr) {
                            buildString {
                                append("Geliştirici Modu açıldı, ${res.appliedCount} ayar geri yüklendi.")
                                if (res.skippedSystemCount > 0) append(" (${res.skippedSystemCount} system izni kapalı)")
                                if (res.bluetoothAbsVolWarning) append(" Bluetooth Mutlak Ses ayarını kontrol et.")
                            }
                        } else {
                            "Restored ${res.appliedCount} settings."
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (devOn) Color(0xFFCCCCCC) else Color(0xFF9DE2B7),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(
                    text = if (devOn) {
                        if (isTr) "Ayarları Yedekle, Kapat & Tami'yi Aç" else "Backup, Disable & Open Tami"
                    } else {
                        if (isTr) "Geliştirici Modunu Aç & Geri Yükle" else "Re-enable & Restore All Settings"
                    },
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }

            StatusPillText(status, isWarning = statusWarning)
        }

        // Quick Animation Scale
        SectionCard(title = if (isTr) "Hızlı Animasyon Ölçeği" else "Quick Animation Scale") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val options = listOf(
                    "0.5" to "0.5x",
                    "0.75" to (if (isTr) "0.75x (Önerilen)" else "0.75x (Rec)"),
                    "1.0" to "1.0x",
                )
                for ((value, label) in options) {
                    val selected = animScale == value || (animScale == "1" && value == "1.0")
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFFCCCCCC) else Color(0xFF22252C))
                            .clickable {
                                val ok = DevSettingsManager.applyAnimationScale(context, value)
                                refreshState()
                                statusWarning = !ok
                                status = if (ok) {
                                    if (isTr) "Tüm animasyon ölçekleri ${value}x olarak ayarlandı." else "Animation scales set to ${value}x."
                                } else {
                                    if (isTr) "WRITE_SECURE_SETTINGS izni gerekli." else "WRITE_SECURE_SETTINGS required."
                                }
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF111214) else Color(0xFFE5E7EB),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Permission Card
        SectionCard(title = if (isTr) "Sistem Ayar İzinleri" else "System Setting Permissions") {
            PermissionRow(
                title = "WRITE_SECURE_SETTINGS",
                subtitle = if (isTr) "Animasyon, telemetri, geliştirici modu (kalıcı ADB izni)" else "Animations, telemetry & dev mode (one-time ADB grant)",
                granted = hasSecure,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "Kopyala" else "Copy",
                onAction = {
                    copyToClipboard(context, DevSettingsManager.ADB_GRANT_COMMAND)
                    statusWarning = false
                    status = if (isTr) "ADB komutu kopyalandı." else "ADB command copied."
                },
            )
            if (!hasSecure) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0E1014))
                        .border(1.dp, Color(0xFF262A32), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Text(
                        text = DevSettingsManager.ADB_GRANT_COMMAND,
                        color = Color(0xFFC8CDD5),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                    )
                }
            }
            PermissionRow(
                title = "WRITE_SETTINGS",
                subtitle = if (isTr) "Kilit ekranı, AOD ve FaceWidget ayarları için" else "For lock screen, AOD & FaceWidget system keys",
                granted = hasSystem,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "Aç" else "Grant",
                onAction = { SamsungShortcutLauncher.openWriteSettings(context) },
            )
        }

        // Profile Management
        SectionCard(title = if (isTr) "Geliştirici Profili Yönetimi" else "Developer Profile Management") {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        val cap = DevSettingsManager.captureCurrent(context, profileName = "Kayıtlı Profil")
                        if (cap.devOptionsWereOff) {
                            statusWarning = true
                            status = if (isTr) {
                                "Geliştirici modu kapalıyken sıfırlanmış ayarlar kaydedilmedi. Önce modu aç."
                            } else {
                                "Refused to overwrite while Developer Options are OFF."
                            }
                        } else {
                            DevSettingsManager.saveProfile(context, cap.snapshot)
                            refreshState()
                            statusWarning = false
                            status = if (isTr) {
                                "${cap.snapshot.values.size} ayar profile kaydedildi."
                            } else {
                                "Saved ${cap.snapshot.values.size} settings to profile."
                            }
                        }
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(if (isTr) "Mevcut Ayarları Kaydet" else "Save Current", color = Color(0xFFE5E7EB), fontSize = 11.sp, maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        val preset = DevSettingsCatalog.defaultA55Preset()
                        DevSettingsManager.saveProfile(context, preset)
                        refreshState()
                        statusWarning = false
                        status = if (isTr) "7 Aralık A55 optimizasyon profili yüklendi." else "Loaded Dec 7 A55 preset."
                    },
                    modifier = Modifier.weight(1f).height(40.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(if (isTr) "7 Aralık Profilini Yükle" else "Load Dec 7 Preset", color = Color(0xFFE5E7EB), fontSize = 11.sp, maxLines = 1)
                }
            }

            Button(
                onClick = {
                    val target = savedProfile ?: DevSettingsCatalog.defaultA55Preset()
                    val res = DevSettingsManager.applyProfile(context, target, includeAdbFlags = false)
                    refreshState()
                    statusWarning = res.failedKeys.isNotEmpty() || res.bluetoothAbsVolWarning
                    status = if (isTr) {
                        buildString {
                            append("${res.appliedCount} ayar uygulandı (${target.profileName}).")
                            if (res.skippedSystemCount > 0) append(" ${res.skippedSystemCount} system atlandı.")
                            if (res.bluetoothAbsVolWarning) append(" BT AbsVol elle kontrol.")
                        }
                    } else {
                        "Applied ${res.appliedCount} settings."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF282C34),
                    contentColor = Color(0xFFF3F5F7),
                ),
            ) {
                Text(if (isTr) "Kayıtlı Profili Şimdi Uygula" else "Apply Saved Profile Now", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }

            val profile = savedProfile
            if (profile != null) {
                Text(
                    text = if (isTr) {
                        "Kayıtlı: ${profile.profileName} · ${profile.values.size} ayar"
                    } else {
                        "Saved: ${profile.profileName} · ${profile.values.size} keys"
                    },
                    color = Color(0xFF9EA6B2),
                    fontSize = 11.sp,
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF111317))
                        .border(1.dp, Color(0xFF232730), RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val entries = profile.values.entries.toList().take(12)
                    for ((k, v) in entries) {
                        val spec = DevSettingsCatalog.specsByFullKey[k]
                        val label = if (isTr) spec?.labelTr ?: k else spec?.labelEn ?: k
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                text = label,
                                color = Color(0xFFD0D5DD),
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = v.take(18),
                                color = Color(0xFF9EA6B2),
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 1,
                            )
                        }
                    }
                    if (profile.values.size > 12) {
                        Text(
                            text = if (isTr) "+ ${profile.values.size - 12} ayar daha…" else "+ ${profile.values.size - 12} more keys…",
                            color = Color(0xFF7B8492),
                            fontSize = 10.sp,
                        )
                    }
                }
            }
        }

        // Bluetooth AbsVol check (Baseus H1i)
        SectionCard(title = if (isTr) "Bluetooth Mutlak Ses (Baseus H1i)" else "Bluetooth Absolute Volume (Baseus H1i)") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = if (btAbsVolDisabled) {
                            if (isTr) "Devre dışı (önerilen)" else "Disabled (recommended)"
                        } else {
                            if (isTr) "Kontrol et: kapalı görünmüyor" else "Check: not disabled"
                        },
                        color = if (btAbsVolDisabled) Color(0xFF9DE2B7) else Color(0xFFF3CF95),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = if (isTr) {
                            "Android bu düşük seviye anahtarı 3. parti uygulamalara kapatır; gerekirse 'Mutlak ses düzeyini devre dışı bırak'ı elle aç."
                        } else {
                            "Android locks this property from apps; toggle 'Disable absolute volume' manually if needed."
                        },
                        color = Color(0xFF8B949E),
                        fontSize = 11.sp,
                    )
                }
                OutlinedButton(
                    onClick = { SamsungShortcutLauncher.openDeveloperOptions(context) },
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(if (isTr) "Ayarlar" else "Open", color = Color(0xFFCCCCCC), fontSize = 11.sp)
                }
            }
        }

        SectionCard(title = if (isTr) "Hızlı Ayarlar Kutucuğu" else "Quick Settings Tile") {
            Text(
                text = if (isTr) {
                    "Bildirim panelini indir → Düzenle (kalem) → Kullanılabilir düğmeler içinden 'Tami Modu' kutucuğunu yukarı sürükle. Uygulamayı açmadan tek dokunuşla geçiş yaparsın."
                } else {
                    "Pull down Quick Settings → Edit → drag the 'Tami Mode' tile into your active panel for instant toggling."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("GlassWidgets ADB", text))
}
