package com.ihernux.glasswidgets.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ihernux.glasswidgets.backup.BackupArchiveManager
import com.ihernux.glasswidgets.backup.SamsungShortcutLauncher
import com.ihernux.glasswidgets.backup.WallpaperBackupManager
import com.ihernux.glasswidgets.backup.WallpaperSlot
import java.time.LocalDate

@Composable
fun BackupRestoreTab(isTr: Boolean, onDataChanged: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var status by remember { mutableStateOf("") }
    var statusWarning by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf(WallpaperSlot.HOME) }
    var wpTick by remember { mutableIntStateOf(0) }
    var hasAllFiles by remember { mutableStateOf(WallpaperBackupManager.hasAllFilesAccess()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAllFiles = WallpaperBackupManager.hasAllFilesAccess()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val res = BackupArchiveManager.exportToUri(context, uri, captureLive = true)
        wpTick++
        if (!res.success) {
            statusWarning = true
            status = if (isTr) "Yedek dışa aktarılamadı." else "Failed to export backup."
        } else {
            val missingWp = mutableListOf<String>()
            if (!res.hasHomeWallpaper) missingWp.add(if (isTr) "Ana" else "Home")
            if (!res.hasLockWallpaper) missingWp.add(if (isTr) "Kilit" else "Lock")
            statusWarning = missingWp.isNotEmpty()
            status = if (isTr) {
                buildString {
                    append("Yedeklendi: Tema ✓ · ${res.devSettingsCount} ayar")
                    if (res.homeCapturedLive && res.lockCapturedLive) {
                        append(" · Ana/Kilit duvar kağıdı otomatik alındı")
                    } else {
                        val parts = mutableListOf<String>()
                        if (res.hasHomeWallpaper) parts.add(if (res.homeCapturedLive) "Ana(oto)" else "Ana(kayıtlı)")
                        if (res.hasLockWallpaper) parts.add(if (res.lockCapturedLive) "Kilit(oto)" else "Kilit(kayıtlı)")
                        if (parts.isNotEmpty()) append(" · ${parts.joinToString("/")}")
                        if (missingWp.isNotEmpty()) append(" · Eksik: ${missingWp.joinToString("/")}")
                    }
                }
            } else {
                "Exported: theme ✓ · ${res.devSettingsCount} settings · home=${res.hasHomeWallpaper} lock=${res.hasLockWallpaper}"
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val res = BackupArchiveManager.importFromUri(context, uri, applyImmediately = true)
        if (res == null) {
            statusWarning = true
            status = if (isTr) "Geçersiz veya bozuk yedek dosyası." else "Invalid backup archive."
        } else {
            wpTick++
            onDataChanged()
            statusWarning = res.bluetoothAbsVolWarning
            status = if (isTr) {
                "Yedek yüklendi: Tema ✓ · ${res.devAppliedCount} ayar · ${res.wallpapersApplied}/${res.wallpapersSaved} duvar kağıdı."
            } else {
                "Imported: theme ✓ · ${res.devAppliedCount} settings · ${res.wallpapersApplied}/${res.wallpapersSaved} wallpapers."
            }
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = WallpaperBackupManager.importFromUri(context, pendingSlot, uri)
        if (ok) {
            wpTick++
            statusWarning = false
            status = if (isTr) "Duvar kağıdı yedeğe eklendi." else "Wallpaper saved to backup."
        } else {
            statusWarning = true
            status = if (isTr) "Görsel okunamadı." else "Failed to import image."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Card 1: One-tap backup & restore
        SectionCard(title = if (isTr) "Tek Tıkla Yedekle & Geri Yükle" else "One-Tap Backup & Restore") {
            Text(
                text = if (isTr) {
                    "Tek dokunuşla tema ayarlarını, tüm geliştirici/sistem/kilit ayarlarını ve mevcut duvar kağıtlarını otomatik çekip .zip olarak yedekler."
                } else {
                    "Automatically pulls your theme, developer/system/lock settings, and current wallpapers into one .zip archive."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )

            Button(
                onClick = {
                    exportLauncher.launch("glasswidgets-yedek-${LocalDate.now()}.zip")
                },
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(
                    text = if (isTr) "Mevcut Kurulumu Yedekle (.zip)" else "Backup Current Setup (.zip)",
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                )
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = if (isTr) "Yedekten Geri Yükle (.zip)" else "Restore (.zip)",
                        color = Color(0xFFE5E7EB),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
                OutlinedButton(
                    onClick = {
                        val res = BackupArchiveManager.restoreEverythingOnDevice(context)
                        onDataChanged()
                        statusWarning = res.bluetoothAbsVolWarning
                        status = if (isTr) {
                            buildString {
                                append("Uygulandı: Tema ✓ · ${res.devAppliedCount} ayar · ${res.wallpapersApplied} duvar kağıdı.")
                                if (res.bluetoothAbsVolWarning) append(" BT AbsVol kontrol et.")
                            }
                        } else {
                            "Applied theme, ${res.devAppliedCount} settings, ${res.wallpapersApplied} wallpapers."
                        }
                    },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = if (isTr) "Son Kaydı Şimdi Uygula" else "Re-apply Saved",
                        color = Color(0xFFE5E7EB),
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }

            StatusPillText(status, isWarning = statusWarning)
        }

        // Card 2: Automatic wallpaper capture
        SectionCard(title = if (isTr) "Otomatik Duvar Kağıdı Yakalama" else "Automatic Wallpaper Capture") {
            PermissionRow(
                title = if (isTr) "Tüm Dosyalara Erişim" else "All Files Access",
                subtitle = if (isTr) {
                    "Mevcut ana ve kilit duvar kağıtlarını galeriden seçmeden otomatik okumak için"
                } else {
                    "Reads active home & lock wallpapers automatically without manual picking"
                },
                granted = hasAllFiles,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "İzin Ver" else "Grant",
                onAction = { SamsungShortcutLauncher.openAllFilesAccess(context) },
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                CompactWallpaperBox(
                    modifier = Modifier.weight(1f),
                    slot = WallpaperSlot.HOME,
                    title = if (isTr) "Ana Ekran" else "Home",
                    wpTick = wpTick,
                    isTr = isTr,
                    onCapture = {
                        val ok = WallpaperBackupManager.captureFromSystem(context, WallpaperSlot.HOME)
                        wpTick++
                        statusWarning = !ok
                        status = if (ok) {
                            if (isTr) "Ana ekran duvar kağıdı sistemden çekildi." else "Captured home wallpaper."
                        } else {
                            if (isTr) "Sistem ana duvar kağıdını vermedi; izni kontrol et veya elle seç." else "Could not capture home wallpaper."
                        }
                    },
                    onPickFallback = {
                        pendingSlot = WallpaperSlot.HOME
                        imagePickerLauncher.launch("image/*")
                    },
                )
                CompactWallpaperBox(
                    modifier = Modifier.weight(1f),
                    slot = WallpaperSlot.LOCK,
                    title = if (isTr) "Kilit Ekranı" else "Lock",
                    wpTick = wpTick,
                    isTr = isTr,
                    onCapture = {
                        val ok = WallpaperBackupManager.captureFromSystem(context, WallpaperSlot.LOCK)
                        wpTick++
                        statusWarning = !ok
                        status = if (ok) {
                            if (isTr) "Kilit ekranı duvar kağıdı sistemden çekildi." else "Captured lock wallpaper."
                        } else {
                            if (isTr) "Android kilit duvar kağıdını vermedi; 'Elle Seç' ile bir kez ekleyebilirsin." else "Lock wallpaper unavailable from system; pick once manually."
                        }
                    },
                    onPickFallback = {
                        pendingSlot = WallpaperSlot.LOCK
                        imagePickerLauncher.launch("image/*")
                    },
                )
            }
        }

        // Card 3: One UI Shortcuts (strictly Home Up + Theme Park)
        SectionCard(title = if (isTr) "Samsung One UI Kısayolları" else "Samsung One UI Shortcuts") {
            ShortcutRow(
                title = "Home Up",
                subtitle = if (isTr) "Ana ekran ikon, klasör & widget yerleşimi Backup / Restore" else "Home grid, folders & widget layout backup/restore",
                actionLabel = if (isTr) "Aç" else "Open",
                onClick = {
                    if (!SamsungShortcutLauncher.openHomeUp(context)) {
                        statusWarning = true
                        status = if (isTr) "Home Up veya Good Lock bulunamadı." else "Home Up / Good Lock not found."
                    }
                },
            )
            ShortcutRow(
                title = "Theme Park",
                subtitle = if (isTr) "GlassWidgets ikon paketini uygula" else "Apply the GlassWidgets icon pack",
                actionLabel = if (isTr) "Aç" else "Open",
                onClick = {
                    if (!SamsungShortcutLauncher.openThemePark(context)) {
                        statusWarning = true
                        status = if (isTr) "Theme Park bulunamadı." else "Theme Park not found."
                    }
                },
            )
        }
    }
}

@Composable
private fun CompactWallpaperBox(
    modifier: Modifier = Modifier,
    slot: WallpaperSlot,
    title: String,
    wpTick: Int,
    isTr: Boolean,
    onCapture: () -> Unit,
    onPickFallback: () -> Unit,
) {
    val context = LocalContext.current
    val preview = remember(slot, wpTick) {
        WallpaperBackupManager.loadPreviewBitmap(context, slot, maxDim = 240)?.asImageBitmap()
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1E2127))
            .border(1.dp, Color(0xFF2D3139), RoundedCornerShape(14.dp))
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(84.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF111317))
                .border(1.dp, Color(0xFF262A32), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(84.dp),
                )
            } else {
                Text(if (isTr) "Kayıt yok" else "Empty", color = Color(0xFF6B7280), fontSize = 11.sp)
            }
        }
        Text(title, color = Color(0xFFF3F5F7), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        Button(
            onClick = onCapture,
            modifier = Modifier.fillMaxWidth().height(32.dp),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFFCCCCCC),
                contentColor = Color(0xFF111214),
            ),
        ) {
            Text(
                text = if (isTr) "Sistemden Çek" else "Pull Live",
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        OutlinedButton(
            onClick = onPickFallback,
            modifier = Modifier.fillMaxWidth().height(30.dp),
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
        ) {
            Text(
                text = if (isTr) "Elle Seç" else "Pick",
                color = Color(0xFF9EA6B2),
                fontSize = 10.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ShortcutRow(title: String, subtitle: String, actionLabel: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color(0xFFF3F5F7), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color(0xFF8B949E), fontSize = 11.sp)
        }
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            modifier = Modifier.height(34.dp),
        ) {
            Text(actionLabel, color = Color(0xFFCCCCCC), fontSize = 12.sp)
        }
    }
}
