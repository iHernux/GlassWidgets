package com.ihernux.glasswidgets.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.ihernux.glasswidgets.core.ThemeConfig
import com.ihernux.glasswidgets.core.ThemeStore
import com.ihernux.glasswidgets.media.MediaStateStore
import com.ihernux.glasswidgets.screentime.ScreenTimeCalculator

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

    var config by remember { mutableStateOf(ThemeStore.load(context)) }
    var hexInput by remember { mutableStateOf(config.colorHex) }
    var statusBanner by remember { mutableStateOf("") }

    var hasMediaAccess by remember { mutableStateOf(MediaStateStore.isNotificationAccessEnabled(context)) }
    var hasUsageAccess by remember { mutableStateOf(ScreenTimeCalculator.hasUsageAccess(context)) }
    var hasCallPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        )
    }

    val callPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCallPerm = granted
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasMediaAccess = MediaStateStore.isNotificationAccessEnabled(context)
                hasUsageAccess = ScreenTimeCalculator.hasUsageAccess(context)
                hasCallPerm = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CALL_PHONE
                ) == PackageManager.PERMISSION_GRANTED
                ThemeStore.refreshAllWidgets(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0E))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 48.dp),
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
                text = "Unified frosted-glass theme engine for One UI home screens",
                color = Color(0xFF9EA6B2),
                fontSize = 13.sp,
            )
        }

        // Live preview stage
        LiveThemePreviewCard(config = config)

        // Theme Controls
        SectionCard(title = "Shared Theme Engine") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PresetChip("#CCCCCC", "Folder", config.colorHex == "#CCCCCC") {
                    hexInput = "#CCCCCC"
                    config = config.copy(colorHex = "#CCCCCC", opacityPercent = 12)
                }
                PresetChip("#FFFFFF", "Frost", config.colorHex == "#FFFFFF") {
                    hexInput = "#FFFFFF"
                    config = config.copy(colorHex = "#FFFFFF", opacityPercent = 16)
                }
                PresetChip("#181A1F", "Smoke", config.colorHex == "#181A1F") {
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
                label = { Text("Base Hex Color") },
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
                label = "Opacity",
                valueText = "${config.opacityPercent}%",
                value = config.opacityPercent.toFloat(),
                range = ThemeConfig.MIN_OPACITY.toFloat()..ThemeConfig.MAX_OPACITY.toFloat(),
            ) { v ->
                config = config.copy(opacityPercent = v.toInt())
            }

            LabeledSlider(
                label = "Corner Radius",
                valueText = "${config.cornerRadiusDp} dp",
                value = config.cornerRadiusDp.toFloat(),
                range = ThemeConfig.MIN_CORNER_DP.toFloat()..ThemeConfig.MAX_CORNER_DP.toFloat(),
            ) { v ->
                config = config.copy(cornerRadiusDp = v.toInt())
            }

            ToggleRow("Frosted Glass Rim", config.frostedBorder) {
                config = config.copy(frostedBorder = it)
            }
            ToggleRow("Monochrome Album Art", config.monochromeAlbumArt) {
                config = config.copy(monochromeAlbumArt = it)
            }

            Button(
                onClick = {
                    val saved = config.copy(colorHex = ThemeConfig.normalizeHex(hexInput))
                    config = saved
                    hexInput = saved.colorHex
                    ThemeStore.save(context, saved)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = "Applied ${saved.colorHex} @ ${saved.opacityPercent}% to all widgets."
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text("Apply to All Widgets", fontWeight = FontWeight.SemiBold)
            }

            if (statusBanner.isNotEmpty()) {
                Text(statusBanner, color = Color(0xFFB6E3C6), fontSize = 12.sp)
            }
        }

        // Permissions Card
        SectionCard(title = "Permissions (Local-Only)") {
            PermissionRow(
                title = "Media Notification Access",
                subtitle = "Syncs YouTube Music / active media metadata & buttons",
                granted = hasMediaAccess,
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                },
            )
            PermissionRow(
                title = "Usage Access",
                subtitle = "Powers today's screen time total & monochrome donut",
                granted = hasUsageAccess,
                onAction = {
                    context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                },
            )
            PermissionRow(
                title = "Direct Call (Optional)",
                subtitle = "Places instant call on tap instead of opening dialer",
                granted = hasCallPerm,
                onAction = {
                    callPermLauncher.launch(Manifest.permission.CALL_PHONE)
                },
            )
        }

        // Direct Dial Contacts
        SectionCard(title = "Direct Dial Slots (2×1 Widget)") {
            ContactSlotFields(
                slotLabel = "Slot 1",
                name = config.contact1Name,
                phone = config.contact1Phone,
                onNameChange = { config = config.copy(contact1Name = it) },
                onPhoneChange = { config = config.copy(contact1Phone = it) },
            )
            ContactSlotFields(
                slotLabel = "Slot 2",
                name = config.contact2Name,
                phone = config.contact2Phone,
                onNameChange = { config = config.copy(contact2Name = it) },
                onPhoneChange = { config = config.copy(contact2Phone = it) },
            )
            OutlinedButton(
                onClick = {
                    ThemeStore.save(context, config)
                    ThemeStore.refreshAllWidgets(context)
                    statusBanner = "Direct Dial contacts saved."
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Save Contacts & Refresh", color = Color(0xFFCCCCCC))
            }
        }

        // v0.2.0 Roadmap
        SectionCard(title = "Roadmap · v0.2.0") {
            Text(
                text = "Dreame Vacuum Cloud Widget (battery, area m², duration, pause & dock via open Tasshack protocol with on-device encrypted auth).",
                color = Color(0xFF9EA6B2),
                fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun LiveThemePreviewCard(config: ThemeConfig) {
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
                            Text("♪", color = Color.White, fontSize = 16.sp)
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Midnight City", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("YouTube Music", color = Color(0xFFC8CDD5), fontSize = 11.sp)
                        }
                    }
                    Text("⏮   ▶   ⏭", color = Color.White, fontSize = 13.sp)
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
                        Text("DEC", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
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
                        .clip(shape)
                        .background(baseColor)
                        .border(1.dp, rimColor, shape)
                        .padding(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text("Screen time", color = Color(0xFFC8CDD5), fontSize = 10.sp)
                            Text("3h 42m", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Canvas(modifier = Modifier.size(30.dp)) {
                            val stroke = Stroke(width = 6f)
                            drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, style = stroke)
                            drawArc(Color.White, -90f, 165f, false, style = stroke)
                            drawArc(Color(0xFFC8C8C8), 80f, 95f, false, style = stroke)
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
                    Text("G   Search...", color = Color(0xFFE5E7EB), fontSize = 12.sp)
                    Text("🎙   ⌕", color = Color.White, fontSize = 12.sp)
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
private fun PermissionRow(title: String, subtitle: String, granted: Boolean, onAction: () -> Unit) {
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
            onClick = onAction,
            enabled = !granted,
            shape = RoundedCornerShape(10.dp),
        ) {
            Text(
                text = if (granted) "Granted" else "Grant",
                color = if (granted) Color(0xFF9DE2B7) else Color(0xFFCCCCCC),
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun ContactSlotFields(
    slotLabel: String,
    name: String,
    phone: String,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            label = { Text("$slotLabel Name") },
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
            value = phone,
            onValueChange = onPhoneChange,
            label = { Text("Phone") },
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
}
