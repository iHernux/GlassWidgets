package com.ihernux.glasswidgets.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.media.GlassNotificationListener
import com.ihernux.glasswidgets.media.MediaStateStore
import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator
import com.ihernux.glasswidgets.screentime.ScreenTimeSummary
import com.ihernux.glasswidgets.widget.DirectDialFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val scheme = darkColorScheme(
                primary = Color(0xFFCCCCCC),
                onPrimary = Color(0xFF111214),
                background = Color(0xFF0B0C0E),
                surface = Color(0xFF16181C),
                onBackground = Color(0xFFF3F5F7),
                onSurface = Color(0xFFF3F5F7),
            )
            MaterialTheme(colorScheme = scheme) {
                GlassWidgetsStudioScreen()
            }
        }
    }
}

@Composable
private fun GlassWidgetsStudioScreen() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isTr = remember { Locale.getDefault().language.equals("tr", ignoreCase = true) }

    var config by remember { mutableStateOf(ThemeStore.load(context)) }
    var hexInput by remember { mutableStateOf(config.colorHex) }
    var statusBanner by remember { mutableStateOf("") }
    var pickingSlot by remember { mutableIntStateOf(1) }

    var hasMediaAccess by remember { mutableStateOf(MediaStateStore.isNotificationAccessEnabled(context)) }
    var hasUsageAccess by remember { mutableStateOf(ScreenTimeCalculator.hasUsageAccess(context)) }
    var hasCallPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        )
    }
    var screenTimeSummary by remember {
        mutableStateOf(
            if (hasUsageAccess) ScreenTimeCalculator.queryTodayScreenTime(context) else ScreenTimeSummary(0L, emptyList())
        )
    }

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCallPerm = granted
        ThemeStore.refreshAllWidgets(context)
    }

    val contactPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        val pickedUri = result.data?.data ?: return@rememberLauncherForActivityResult
        val picked = queryPickedContact(context, pickedUri)
        if (picked == null) {
            statusBanner = if (isTr) "Seçilen kişide telefon numarası bulunamadı." else "Selected contact has no phone number."
            return@rememberLauncherForActivityResult
        }
        val (name, phone) = picked
        val updated = if (pickingSlot == 1) {
            config.copy(contact1Name = name, contact1Phone = phone)
        } else {
            config.copy(contact2Name = name, contact2Phone = phone)
        }
        config = updated
        ThemeStore.save(context, updated)
        ThemeStore.refreshAllWidgets(context)
        statusBanner = if (isTr) {
            "$pickingSlot. slot güncellendi: $name"
        } else {
            "Slot $pickingSlot updated: $name"
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaAccess = MediaStateStore.isNotificationAccessEnabled(context)
                hasUsageAccess = ScreenTimeCalculator.hasUsageAccess(context)
                hasCallPerm = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                screenTimeSummary = if (hasUsageAccess) {
                    ScreenTimeCalculator.queryTodayScreenTime(context)
                } else {
                    ScreenTimeSummary(0L, emptyList())
                }
                GlassNotificationListener.syncFromActiveSessions(context, refreshWidgets = false)
                ThemeStore.refreshAllWidgets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun launchContactPicker(slot: Int) {
        pickingSlot = slot
        val pickIntent = Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)
        try {
            contactPickerLauncher.launch(pickIntent)
        } catch (_: ActivityNotFoundException) {
            statusBanner = if (isTr) "Cihazda rehber seçici bulunamadı." else "No Contacts picker available on device."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0E))
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "GlassWidgets",
                color = Color(0xFFF3F5F7),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (isTr) {
                    "One UI klasörleriyle uyumlu şeffaf buzlu cam widget motoru"
                } else {
                    "Unified frosted-glass theme engine for One UI home screens"
                },
                color = Color(0xFF9EA6B2),
                fontSize = 13.sp,
            )
        }

        // Live preview stage
        LiveThemePreviewCard(
            config = config,
            screenTimeSummary = if (hasUsageAccess) screenTimeSummary else ScreenTimeSummary(222L, listOf(0.50f, 0.30f, 0.20f)),
            isTr = isTr,
        )

        // Theme Controls
        SectionCard(title = if (isTr) "Ortak Tema Motoru" else "Shared Theme Engine") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetChip("#CCCCCC", if (isTr) "Klasör" else "Folder", config.colorHex == "#CCCCCC") {
                    hexInput = "#CCCCCC"
                    config = config.copy(
                        colorHex = "#CCCCCC",
                        opacityPercent = 9,
                        cornerRadiusDp = 20,
                        frostedBorder = false,
                    )
                }
                PresetChip("#FFFFFF", if (isTr) "Buz" else "Frost", config.colorHex == "#FFFFFF") {
                    hexInput = "#FFFFFF"
                    config = config.copy(colorHex = "#FFFFFF", opacityPercent = 16)
                }
                PresetChip("#181A1F", if (isTr) "Duman" else "Smoke", config.colorHex == "#181A1F") {
                    hexInput = "#181A1F"
                    config = config.copy(colorHex = "#181A1F", opacityPercent = 32)
                }
            }

            OutlinedTextField(
                value = hexInput,
                onValueChange = { raw ->
                    hexInput = raw.take(7)
                    val clean = raw.trim().removePrefix("#")
                    if (clean.length == 6 && clean.all { it.uppercaseChar() in "0123456789ABCDEF" }) {
                        config = config.copy(colorHex = "#${clean.uppercase()}")
                    }
                },
                label = { Text(if (isTr) "Temel Hex Rengi" else "Base Hex Color") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0xFFCCCCCC),
                    unfocusedBorderColor = Color(0xFF2D3139),
                    focusedTextColor = Color(0xFFF3F5F7),
                    unfocusedTextColor = Color(0xFFF3F5F7),
                    focusedLabelColor = Color(0xFFCCCCCC),
                    unfocusedLabelColor = Color(0xFF9EA6B2),
                ),
            )

            LabeledSlider(
                label = if (isTr) "Opaklık" else "Opacity",
                valueText = "${config.opacityPercent}%",
                value = config.opacityPercent.toFloat(),
                range = ThemeConfig.MIN_OPACITY.toFloat()..ThemeConfig.MAX_OPACITY.toFloat(),
            ) { v ->
                config = config.copy(opacityPercent = v.toInt())
            }

            LabeledSlider(
                label = if (isTr) "Köşe Yuvarlama" else "Corner Radius",
                valueText = "${config.cornerRadiusDp} dp",
                value = config.cornerRadiusDp.toFloat(),
                range = ThemeConfig.MIN_CORNER_DP.toFloat()..ThemeConfig.MAX_CORNER_DP.toFloat(),
            ) { v ->
                config = config.copy(cornerRadiusDp = v.toInt())
            }

            ToggleRow(if (isTr) "Buzlu Cam Çerçeve" else "Frosted Glass Rim", config.frostedBorder) {
                config = config.copy(frostedBorder = it)
            }
            ToggleRow(if (isTr) "Monokrom Albüm Kapağı" else "Monochrome Album Art", config.monochromeAlbumArt) {
                config = config.copy(monochromeAlbumArt = it)
            }

            Button(
                onClick = {
                    val saved = config.copy(colorHex = ThemeConfig.normalizeHex(hexInput))
                    config = saved
                    hexInput = saved.colorHex
                    ThemeStore.save(context, saved)
                    GlassNotificationListener.syncFromActiveSessions(context, refreshWidgets = false)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = if (isTr) {
                        "${saved.colorHex} @ %${saved.opacityPercent} tüm widgetlara uygulandı."
                    } else {
                        "Applied ${saved.colorHex} @ ${saved.opacityPercent}% to all widgets."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(if (isTr) "Tüm Widgetlara Uygula" else "Apply to All Widgets", fontWeight = FontWeight.SemiBold)
            }

            if (statusBanner.isNotEmpty()) {
                Text(statusBanner, color = Color(0xFFB6E3C6), fontSize = 12.sp)
            }
        }

        // Media Source Selector Card
        SectionCard(title = if (isTr) "Medya Widget Kaynağı" else "Media Widget Source") {
            Text(
                text = if (isTr) {
                    "Arka plandaki YouTube videosu veya Reels seslerinin müzik widgetını ele geçirmesini önler."
                } else {
                    "Prevents background videos or reels from hijacking your music player widget."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val options = listOf(
                    ThemeConfig.MEDIA_SOURCE_YT_MUSIC to "YT Music",
                    ThemeConfig.MEDIA_SOURCE_MUSIC_APPS to (if (isTr) "Müzik" else "Music Apps"),
                    ThemeConfig.MEDIA_SOURCE_ANY to (if (isTr) "Tümü" else "Any Audio"),
                )
                for ((mode, label) in options) {
                    val selected = config.mediaSourceMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFFCCCCCC) else Color(0xFF22252C))
                            .clickable {
                                val updated = config.copy(mediaSourceMode = mode)
                                config = updated
                                ThemeStore.save(context, updated)
                                GlassNotificationListener.syncFromActiveSessions(context, refreshWidgets = false)
                                ThemeStore.refreshAllWidgets(context)
                                statusBanner = if (isTr) "Medya kaynağı: $label" else "Media source: $label"
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            color = if (selected) Color(0xFF111214) else Color(0xFFE5E7EB),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        // Permissions Card
        SectionCard(title = if (isTr) "İzinler (Yalnızca Cihaz İçi)" else "Permissions (Local-Only)") {
            PermissionRow(
                title = if (isTr) "Medya Bildirim Erişimi" else "Media Notification Access",
                subtitle = if (isTr) "Şarkı adı, kapak ve medya tuşlarını senkronize eder" else "Syncs track metadata, album art & media buttons",
                granted = hasMediaAccess,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "Aç" else "Grant",
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
            )
            PermissionRow(
                title = if (isTr) "Kullanım Erişimi (Ekran Süresi)" else "Usage Access (Screen Time)",
                subtitle = if (hasUsageAccess) {
                    val formatted = ScreenTimeCalculator.formatDuration(screenTimeSummary.totalMinutes, isTr)
                    if (isTr) "Bugün ölçülen: $formatted (Yenilemek için sağ halkaya dokunabilirsin)" else "Measured today: $formatted"
                } else {
                    if (isTr) "Bugünkü ekran süresini ve kullanım halkasını hesaplar" else "Powers today's screen time total & monochrome donut"
                },
                granted = hasUsageAccess,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "Aç" else "Grant",
                extraActionLabel = if (hasUsageAccess) (if (isTr) "Yenile" else "Refresh") else null,
                onExtraAction = {
                    screenTimeSummary = ScreenTimeCalculator.queryTodayScreenTime(context)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = if (isTr) {
                        "Ekran süresi yenilendi: ${ScreenTimeCalculator.formatDuration(screenTimeSummary.totalMinutes, true)}"
                    } else {
                        "Screen time refreshed: ${ScreenTimeCalculator.formatDuration(screenTimeSummary.totalMinutes, false)}"
                    }
                },
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                },
            )
            PermissionRow(
                title = if (isTr) "Doğrudan Arama (İsteğe Bağlı)" else "Direct Call (Optional)",
                subtitle = if (isTr) "Kişiye dokununca tuş ekranı yerine anında arar" else "Places instant call on tap instead of opening dialer",
                granted = hasCallPerm,
                grantedText = if (isTr) "Açık" else "Granted",
                grantText = if (isTr) "İzin Ver" else "Grant",
                onAction = {
                    callPermLauncher.launch(Manifest.permission.CALL_PHONE)
                },
            )
        }

        // Direct Dial Contacts
        SectionCard(title = if (isTr) "Hızlı Arama Kişileri (2×1 Widget)" else "Direct Dial Slots (2×1 Widget)") {
            ContactSlotCard(
                slotNumber = 1,
                name = config.contact1Name,
                phone = config.contact1Phone,
                isTr = isTr,
                onPickContact = { launchContactPicker(1) },
                onSaveManual = { newName, newPhone ->
                    val updated = config.copy(contact1Name = newName, contact1Phone = newPhone)
                    config = updated
                    ThemeStore.save(context, updated)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = if (isTr) "1. slot kaydedildi." else "Slot 1 saved."
                },
                onClear = {
                    val updated = config.copy(contact1Name = "", contact1Phone = "")
                    config = updated
                    ThemeStore.save(context, updated)
                    ThemeStore.refreshAllWidgets(context)
                },
            )
            ContactSlotCard(
                slotNumber = 2,
                name = config.contact2Name,
                phone = config.contact2Phone,
                isTr = isTr,
                onPickContact = { launchContactPicker(2) },
                onSaveManual = { newName, newPhone ->
                    val updated = config.copy(contact2Name = newName, contact2Phone = newPhone)
                    config = updated
                    ThemeStore.save(context, updated)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = if (isTr) "2. slot kaydedildi." else "Slot 2 saved."
                },
                onClear = {
                    val updated = config.copy(contact2Name = "", contact2Phone = "")
                    config = updated
                    ThemeStore.save(context, updated)
                    ThemeStore.refreshAllWidgets(context)
                },
            )
        }

        // v0.2.0 Roadmap
        SectionCard(title = if (isTr) "Yol Haritası · v0.2.0" else "Roadmap · v0.2.0") {
            Text(
                text = if (isTr) {
                    "Dreame Robot Süpürge widgetı: pil yüzdesi, süpürülen m², süre, başlat/duraklat ve şarj istasyonuna dönüş (yerel şifreli hesap doğrulamasıyla)."
                } else {
                    "Dreame Vacuum Cloud Widget (battery, area m², duration, pause & dock via open Tasshack protocol with on-device encrypted auth)."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 13.sp,
            )
        }
    }
}

private fun queryPickedContact(context: Context, uri: Uri): Pair<String, String>? {
    val projection = arrayOf(
        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
        ContactsContract.CommonDataKinds.Phone.NUMBER,
    )
    return try {
        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (!cursor.moveToFirst()) return null
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val rawName = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty().trim() else ""
            val rawNumber = if (numIdx >= 0) cursor.getString(numIdx).orEmpty().trim() else ""
            if (rawNumber.isEmpty()) return null
            val displayName = rawName.ifBlank { rawNumber }
            displayName to rawNumber
        }
    } catch (_: SecurityException) {
        null
    }
}

@Composable
private fun ContactSlotCard(
    slotNumber: Int,
    name: String,
    phone: String,
    isTr: Boolean,
    onPickContact: () -> Unit,
    onSaveManual: (String, String) -> Unit,
    onClear: () -> Unit,
) {
    var editing by remember(slotNumber, name, phone) { mutableStateOf(false) }
    var draftName by remember(slotNumber, name) { mutableStateOf(name) }
    var draftPhone by remember(slotNumber, phone) { mutableStateOf(phone) }
    val configured = DirectDialFormatter.sanitizePhone(phone).isNotEmpty()
    val monogram = DirectDialFormatter.monogram(name)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF1E2127))
            .border(1.dp, Color(0xFF2D3139), RoundedCornerShape(14.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = if (configured) 0.14f else 0.08f))
                    .border(1.dp, Color.White.copy(alpha = if (configured) 0.42f else 0.25f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (configured) monogram.ifEmpty { "#" } else "+",
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (configured) {
                        name.ifBlank { phone }
                    } else {
                        if (isTr) "$slotNumber. Kişi Slotu (Boş)" else "Slot $slotNumber (Empty)"
                    },
                    color = Color(0xFFF3F5F7),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (configured) {
                        phone
                    } else {
                        if (isTr) "Tek dokunuşla rehberden ekle" else "Tap Pick Contact to choose from Contacts"
                    },
                    color = Color(0xFF9EA6B2),
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = onPickContact,
                modifier = Modifier.weight(1f).height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(
                    text = if (isTr) "Rehberden Seç" else "Pick Contact",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            OutlinedButton(
                onClick = { editing = !editing },
                modifier = Modifier.height(38.dp),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
            ) {
                Text(
                    text = if (editing) (if (isTr) "Kapat" else "Close") else (if (isTr) "Düzenle" else "Edit"),
                    color = Color(0xFFD0D5DD),
                    fontSize = 12.sp,
                )
            }
            if (configured) {
                OutlinedButton(
                    onClick = onClear,
                    modifier = Modifier.height(38.dp),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                ) {
                    Text(
                        text = if (isTr) "Sil" else "Clear",
                        color = Color(0xFFE5A9A9),
                        fontSize = 12.sp,
                    )
                }
            }
        }

        if (editing) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draftName,
                    onValueChange = { draftName = it },
                    label = { Text(if (isTr) "Görünen Ad" else "Name") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFCCCCCC),
                        unfocusedBorderColor = Color(0xFF2D3139),
                        focusedTextColor = Color(0xFFF3F5F7),
                        unfocusedTextColor = Color(0xFFF3F5F7),
                    ),
                )
                OutlinedTextField(
                    value = draftPhone,
                    onValueChange = { draftPhone = it },
                    label = { Text(if (isTr) "Numara" else "Phone") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFFCCCCCC),
                        unfocusedBorderColor = Color(0xFF2D3139),
                        focusedTextColor = Color(0xFFF3F5F7),
                        unfocusedTextColor = Color(0xFFF3F5F7),
                    ),
                )
            }
            OutlinedButton(
                onClick = {
                    onSaveManual(draftName.trim(), draftPhone.trim())
                    editing = false
                },
                modifier = Modifier.fillMaxWidth().height(38.dp),
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(if (isTr) "Değişiklikleri Kaydet" else "Save Changes", color = Color(0xFFCCCCCC), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun LiveThemePreviewCard(
    config: ThemeConfig,
    screenTimeSummary: ScreenTimeSummary,
    isTr: Boolean,
) {
    val argb = ThemeConfig.resolveArgb(config.colorHex, config.opacityPercent)
    val baseColor = Color(argb)
    val rimColor = if (config.frostedBorder) Color.White.copy(alpha = 0.22f) else Color.Transparent
    val shape = RoundedCornerShape(config.cornerRadiusDp.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040506), Color(0xFF1A1D22), Color(0xFF090A0D))
                )
            )
            .border(1.dp, Color(0xFF262A32), RoundedCornerShape(20.dp))
            .padding(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "LIVE PREVIEW · ${config.colorHex} @ ${config.opacityPercent}%",
                color = Color(0xFF8B949E),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
            )
            // Mini Media Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(shape)
                    .background(baseColor)
                    .border(1.dp, rimColor, shape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Canvas(modifier = Modifier.size(16.dp)) {
                                drawCircle(
                                    color = Color.White,
                                    radius = size.minDimension * 0.22f,
                                    center = Offset(size.width * 0.35f, size.height * 0.74f),
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(size.width * 0.50f, size.height * 0.72f),
                                    end = Offset(size.width * 0.50f, size.height * 0.20f),
                                    strokeWidth = 2.4f,
                                    cap = StrokeCap.Round,
                                )
                                drawLine(
                                    color = Color.White,
                                    start = Offset(size.width * 0.50f, size.height * 0.20f),
                                    end = Offset(size.width * 0.82f, size.height * 0.32f),
                                    strokeWidth = 2.8f,
                                    cap = StrokeCap.Round,
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Midnight City", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = when (config.mediaSourceMode) {
                                    ThemeConfig.MEDIA_SOURCE_MUSIC_APPS -> if (isTr) "Müzik Uygulamaları" else "Music Apps"
                                    ThemeConfig.MEDIA_SOURCE_ANY -> if (isTr) "Tüm Medya" else "Any Media"
                                    else -> "YouTube Music"
                                },
                                color = Color(0xFFC8CDD5),
                                fontSize = 11.sp,
                            )
                        }
                    }
                    // Vector transport icons (Prev | Play | Next)
                    Canvas(modifier = Modifier.width(68.dp).height(18.dp)) {
                        val h = size.height
                        val mid = h / 2f
                        // Prev
                        drawLine(Color.White, Offset(2f, 3f), Offset(2f, h - 3f), strokeWidth = 2.5f, cap = StrokeCap.Round)
                        val prevTri = Path().apply {
                            moveTo(14f, 3f)
                            lineTo(5f, mid)
                            lineTo(14f, h - 3f)
                            close()
                        }
                        drawPath(prevTri, Color.White)
                        // Play
                        val playTri = Path().apply {
                            moveTo(30f, 2f)
                            lineTo(41f, mid)
                            lineTo(30f, h - 2f)
                            close()
                        }
                        drawPath(playTri, Color.White)
                        // Next
                        val nextTri = Path().apply {
                            moveTo(54f, 3f)
                            lineTo(63f, mid)
                            lineTo(54f, h - 3f)
                            close()
                        }
                        drawPath(nextTri, Color.White)
                        drawLine(Color.White, Offset(66f, 3f), Offset(66f, h - 3f), strokeWidth = 2.5f, cap = StrokeCap.Round)
                    }
                }
            }

            // Mini Calendar + Screen Time row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .clip(shape)
                        .background(baseColor)
                        .border(1.dp, rimColor, shape)
                        .padding(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxSize()) {
                        Text(if (isTr) "ARA" else "DEC", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("5", color = Color(0xFFD0D5DD), fontSize = 12.sp)
                            Box(
                                modifier = Modifier.size(20.dp).clip(CircleShape).background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("6", color = Color(0xFF141414), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            Text("7", color = Color(0xFFD0D5DD), fontSize = 12.sp)
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(74.dp)
                        .clip(CircleShape)
                        .background(baseColor)
                        .border(1.dp, rimColor, CircleShape)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(if (isTr) "Ekran süresi" else "Screen time", color = Color(0xFFD0D5DD), fontSize = 10.sp, maxLines = 1)
                            Text(
                                text = ScreenTimeCalculator.formatDuration(screenTimeSummary.totalMinutes, isTr),
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Canvas(modifier = Modifier.size(38.dp)) {
                            val sw = size.minDimension * 0.28f
                            val stroke = Stroke(width = sw)
                            val inset = sw / 2f
                            val arcSize = Size(size.width - sw, size.height - sw)
                            val arcTopLeft = Offset(inset, inset)
                            drawArc(
                                color = Color.White.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = arcTopLeft,
                                size = arcSize,
                                style = stroke,
                            )
                            val palette = listOf(
                                Color(0xFAFFFFFF),
                                Color(0xD7CCD2DA),
                                Color(0xB4949BA5),
                                Color(0x91626872),
                                Color(0x73484D56),
                            )
                            if (screenTimeSummary.totalMinutes > 0L && screenTimeSummary.topShares.isNotEmpty()) {
                                val shares = screenTimeSummary.topShares
                                var start = -90f
                                shares.forEachIndexed { idx, share ->
                                    val sweep = if (idx == shares.lastIndex) (270f - start).coerceAtLeast(1f) else (share * 360f).coerceAtLeast(2f)
                                    drawArc(
                                        color = palette[idx.coerceAtMost(palette.lastIndex)],
                                        startAngle = start,
                                        sweepAngle = sweep,
                                        useCenter = false,
                                        topLeft = arcTopLeft,
                                        size = arcSize,
                                        style = stroke,
                                    )
                                    start += sweep
                                }
                            }
                        }
                    }
                }
            }

            // Mini Search Pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(baseColor)
                    .border(1.dp, rimColor, CircleShape)
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isTr) "G   Ara..." else "G   Search...", color = Color(0xFFE5E7EB), fontSize = 12.sp)
                    // Vector Mic + Lens icons
                    Canvas(modifier = Modifier.width(38.dp).height(16.dp)) {
                        val micStroke = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        // Mic capsule + stand
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(3f, 1.5f),
                            size = Size(5.5f, 8.5f),
                            cornerRadius = CornerRadius(2.75f, 2.75f),
                            style = micStroke,
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(0.5f, 4.5f),
                            size = Size(10.5f, 7.5f),
                            style = micStroke,
                        )
                        drawLine(Color.White, Offset(5.75f, 12f), Offset(5.75f, 15f), strokeWidth = 2.0f, cap = StrokeCap.Round)
                        // Lens frame
                        drawRoundRect(
                            color = Color.White,
                            topLeft = Offset(22f, 2f),
                            size = Size(12f, 12f),
                            cornerRadius = CornerRadius(3.5f, 3.5f),
                            style = micStroke,
                        )
                        drawCircle(Color.White, radius = 2.3f, center = Offset(28f, 8f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF16181C))
            .border(1.dp, Color(0xFF262A32), RoundedCornerShape(18.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(title, color = Color(0xFFF3F5F7), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        content()
    }
}

@Composable
private fun PresetChip(hex: String, label: String, selected: Boolean, onClick: () -> Unit) {
    val bg = if (selected) Color(0xFFCCCCCC) else Color(0xFF22252C)
    val fg = if (selected) Color(0xFF111214) else Color(0xFFE5E7EB)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Text("$label · $hex", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = Color(0xFFE5E7EB), fontSize = 13.sp)
            Text(valueText, color = Color(0xFFCCCCCC), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = Color.White,
                activeTrackColor = Color(0xFFCCCCCC),
                inactiveTrackColor = Color(0xFF2C3038),
            ),
        )
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color(0xFFE5E7EB), fontSize = 13.sp)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF111214),
                checkedTrackColor = Color(0xFFCCCCCC),
                uncheckedThumbColor = Color(0xFF9EA6B2),
                uncheckedTrackColor = Color(0xFF262A32),
            ),
        )
    }
}

@Composable
private fun PermissionRow(
    title: String,
    subtitle: String,
    granted: Boolean,
    grantedText: String,
    grantText: String,
    extraActionLabel: String? = null,
    onExtraAction: (() -> Unit)? = null,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = Color(0xFFF3F5F7), fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = Color(0xFF8B949E), fontSize = 11.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (extraActionLabel != null && onExtraAction != null) {
                OutlinedButton(
                    onClick = onExtraAction,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier.height(34.dp),
                ) {
                    Text(extraActionLabel, color = Color(0xFFCCCCCC), fontSize = 11.sp)
                }
            }
            OutlinedButton(
                onClick = onAction,
                enabled = !granted,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                modifier = Modifier.height(34.dp),
            ) {
                Text(
                    text = if (granted) grantedText else grantText,
                    color = if (granted) Color(0xFF9DE2B7) else Color(0xFFCCCCCC),
                    fontSize = 12.sp,
                )
            }
        }
    }
}
