package com.ihernux.glasswidgets.ui

import android.graphics.BitmapFactory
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihernux.glasswidgets.backup.BackupArchiveManager
import com.ihernux.glasswidgets.backup.SamsungShortcutLauncher
import com.ihernux.glasswidgets.backup.WallpaperBackupManager
import com.ihernux.glasswidgets.backup.WallpaperSlot
import java.time.LocalDate

@Composable
fun BackupRestoreTab(isTr: Boolean, onDataChanged: () -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf("") }
    var statusWarning by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf(WallpaperSlot.HOME) }
    var wpTick by remember { mutableIntStateOf(0) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val ok = BackupArchiveManager.exportToUri(context, uri)
        statusWarning = !ok
        status = if (ok) {
            if (isTr) "Tüm kurulum .zip yedeği olarak dışa aktarıldı." else "Backup exported to .zip."
        } else {
            if (isTr) "Yedek dışa aktarılamadı." else "Failed to export backup."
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
            status = if (isTr) "Görsel yedeğe eklendi." else "Image saved to backup."
        } else {
            statusWarning = true
            status = if (isTr) "Görsel okunamadı." else "Failed to import image."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // One-tap full restore
        SectionCard(title = if (isTr) "Tek Tıkla Geri Yükle" else "One-Tap Full Restore") {
            Text(
                text = if (isTr) {
                    "Kayıtlı widget temasını, geliştirici ayarlarını ve eklediğin duvar kağıtlarını tek dokunuşla geri uygular."
                } else {
                    "Re-applies your saved widget theme, developer settings profile, and saved wallpapers in one tap."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )
            Button(
                onClick = {
                    val res = BackupArchiveManager.restoreEverythingOnDevice(context)
                    onDataChanged()
                    statusWarning = res.bluetoothAbsVolWarning
                    status = if (isTr) {
                        buildString {
                            append("Geri yüklendi: Tema ✓ · ${res.devAppliedCount} ayar · ${res.wallpapersApplied} duvar kağıdı.")
                            if (res.bluetoothAbsVolWarning) append(" BT AbsVol kontrol et.")
                        }
                    } else {
                        "Restored theme, ${res.devAppliedCount} settings, ${res.wallpapersApplied} wallpapers."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(if (isTr) "Tek Tıkla Her Şeyi Geri Yükle" else "Restore Everything Now", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        exportLauncher.launch("glasswidgets-yedek-${LocalDate.now()}.zip")
                    },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (isTr) "Dışa Aktar (.zip)" else "Export (.zip)", color = Color(0xFFE5E7EB), fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        importLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                    },
                    modifier = Modifier.weight(1f).height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(if (isTr) "İçe Aktar (.zip)" else "Import (.zip)", color = Color(0xFFE5E7EB), fontSize = 12.sp)
                }
            }

            StatusPillText(status, isWarning = statusWarning)
        }

        // Wallpapers & Lock screen reference
        SectionCard(title = if (isTr) "Duvar Kağıtları & Kilit Ekranı Referansı" else "Wallpapers & Lock Screen Reference") {
            WallpaperSlotRow(
                slot = WallpaperSlot.HOME,
                title = if (isTr) "Ana Ekran Duvar Kağıdı" else "Home Screen Wallpaper",
                wpTick = wpTick,
                isTr = isTr,
                onPick = {
                    pendingSlot = WallpaperSlot.HOME
                    imagePickerLauncher.launch("image/*")
                },
                onApply = {
                    val ok = WallpaperBackupManager.applyWallpaper(context, WallpaperSlot.HOME)
                    statusWarning = !ok
                    status = if (ok) {
                        if (isTr) "Ana ekran duvar kağıdı uygulandı." else "Home wallpaper applied."
                    } else {
                        if (isTr) "Uygulanamadı." else "Failed to apply."
                    }
                },
                onDelete = {
                    WallpaperBackupManager.deleteSlot(context, WallpaperSlot.HOME)
                    wpTick++
                },
            )
            WallpaperSlotRow(
                slot = WallpaperSlot.LOCK,
                title = if (isTr) "Kilit Ekranı Duvar Kağıdı" else "Lock Screen Wallpaper",
                wpTick = wpTick,
                isTr = isTr,
                onPick = {
                    pendingSlot = WallpaperSlot.LOCK
                    imagePickerLauncher.launch("image/*")
                },
                onApply = {
                    val ok = WallpaperBackupManager.applyWallpaper(context, WallpaperSlot.LOCK)
                    statusWarning = !ok
                    status = if (ok) {
                        if (isTr) "Kilit ekranı duvar kağıdı uygulandı." else "Lock screen wallpaper applied."
                    } else {
                        if (isTr) "Uygulanamadı." else "Failed to apply."
                    }
                },
                onDelete = {
                    WallpaperBackupManager.deleteSlot(context, WallpaperSlot.LOCK)
                    wpTick++
                },
            )
            WallpaperSlotRow(
                slot = WallpaperSlot.LOCK_REFERENCE,
                title = if (isTr) "Saat Tasarımı Referans Görseli" else "Clock Layout Reference Screenshot",
                wpTick = wpTick,
                isTr = isTr,
                allowApply = false,
                onPick = {
                    pendingSlot = WallpaperSlot.LOCK_REFERENCE
                    imagePickerLauncher.launch("image/*")
                },
                onApply = {},
                onDelete = {
                    WallpaperBackupManager.deleteSlot(context, WallpaperSlot.LOCK_REFERENCE)
                    wpTick++
                },
            )
        }

        // Samsung One UI Layout Shortcuts
        SectionCard(title = if (isTr) "Samsung Düzen Kısayolları (One UI)" else "Samsung Layout Shortcuts (One UI)") {
            Text(
                text = if (isTr) {
                    "One UI ana ekran yerleşimi ve dinamik kilit ekranı saati sistem korumalı olduğu için aşağıdan ilgili Samsung ekranına tek dokunuşla atlayabilirsin."
                } else {
                    "One UI home layouts and dynamic lock screen clocks are protected by Samsung; jump straight to them below."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )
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
            ShortcutRow(
                title = if (isTr) "LockStar / Kilit Ekranı" else "LockStar / Lock Screen",
                subtitle = if (isTr) "Dinamik saat boyutu, konumu ve kısayollar" else "Dynamic clock size, position & shortcuts",
                actionLabel = if (isTr) "Aç" else "Open",
                onClick = {
                    if (!SamsungShortcutLauncher.openLockStar(context)) {
                        SamsungShortcutLauncher.openLockScreenSettings(context)
                    }
                },
            )
        }
    }
}

@Composable
private fun WallpaperSlotRow(
    slot: WallpaperSlot,
    title: String,
    wpTick: Int,
    isTr: Boolean,
    allowApply: Boolean = true,
    onPick: () -> Unit,
    onApply: () -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val preview = remember(slot, wpTick) {
        WallpaperBackupManager.loadPreviewBitmap(context, slot, maxDim = 240)?.asImageBitmap()
    }
    val hasImage = remember(slot, wpTick) { WallpaperBackupManager.hasSlot(context, slot) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1E2127))
            .border(1.dp, Color(0xFF2D3139), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0xFF121418))
                .border(1.dp, Color(0xFF2D3139), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center,
        ) {
            if (preview != null) {
                Image(
                    bitmap = preview,
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(48.dp),
                )
            } else {
                Text("—", color = Color(0xFF6B7280), fontSize = 14.sp)
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color(0xFFF3F5F7), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                OutlinedButton(
                    onClick = onPick,
                    modifier = Modifier.height(32.dp),
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                ) {
                    Text(if (hasImage) (if (isTr) "Değiştir" else "Replace") else (if (isTr) "Seç" else "Pick"), color = Color(0xFFE5E7EB), fontSize = 11.sp)
                }
                if (hasImage && allowApply) {
                    Button(
                        onClick = onApply,
                        modifier = Modifier.height(32.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFCCCCCC),
                            contentColor = Color(0xFF111214),
                        ),
                    ) {
                        Text(if (isTr) "Uygula" else "Apply", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                if (hasImage) {
                    OutlinedButton(
                        onClick = onDelete,
                        modifier = Modifier.height(32.dp),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    ) {
                        Text(if (isTr) "Sil" else "Del", color = Color(0xFFE5A9A9), fontSize = 11.sp)
                    }
                }
            }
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
