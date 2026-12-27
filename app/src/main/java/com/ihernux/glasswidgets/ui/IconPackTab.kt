package com.ihernux.glasswidgets.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ihernux.glasswidgets.backup.SamsungShortcutLauncher
import com.ihernux.glasswidgets.devsettings.SimpleJson

private data class IconPackMeta(
    val iconCount: Int,
    val mappingCount: Int,
    val installedCoverage: Int,
    val hasAutoMask: Boolean,
    val previewDrawables: List<String>,
)

@Composable
fun IconPackTab(isTr: Boolean) {
    val context = LocalContext.current
    val meta = remember { loadIconPackMeta(context) }
    var status by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SectionCard(title = if (isTr) "Birleşik Buzlu Cam İkon Paketi" else "Unified Frosted Glass Icon Pack") {
            Text(
                text = if (isTr) {
                    "White Moonlight glifleri + birebir aynı #CCCCCC cam plaka. Ayarlar ikonu ve yeni indirilen uygulamalar için otomatik maskeleme tek APK içinde."
                } else {
                    "White Moonlight glyphs on a single unified #CCCCCC glass plate, with automatic masking for newly installed apps."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatChip(
                    modifier = Modifier.weight(1f),
                    value = "${meta.iconCount}",
                    label = if (isTr) "Özel ikon" else "Icons",
                )
                StatChip(
                    modifier = Modifier.weight(1f),
                    value = "${meta.mappingCount}",
                    label = if (isTr) "Eşleşme" else "Mappings",
                )
                StatChip(
                    modifier = Modifier.weight(1f),
                    value = if (meta.hasAutoMask) (if (isTr) "Açık" else "On") else "—",
                    label = if (isTr) "Oto maske" else "Auto mask",
                )
            }

            if (meta.installedCoverage > 0) {
                StatusPillText(
                    if (isTr) {
                        "Cihazdaki ${meta.installedCoverage} başlatıcı uygulamasının tamamı tek şablona bağlandı."
                    } else {
                        "All ${meta.installedCoverage} installed launcher apps mapped on one plate."
                    }
                )
            }

            Button(
                onClick = {
                    val ok = SamsungShortcutLauncher.openThemePark(context)
                    status = if (ok) {
                        if (isTr) "Theme Park açıldı. İkon → Yeni Oluştur → GlassWidgets seç." else "Theme Park opened. Select Icon → Create → GlassWidgets."
                    } else {
                        if (isTr) "Theme Park bulunamadı." else "Theme Park not found."
                    }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFCCCCCC),
                    contentColor = Color(0xFF111214),
                ),
            ) {
                Text(
                    text = if (isTr) "Theme Park'ta Uygula" else "Apply in Theme Park",
                    fontWeight = FontWeight.SemiBold,
                )
            }

            StatusPillText(status)
        }

        SectionCard(title = if (isTr) "Örnek İkon Vitrini (Tek Plaka)" else "Sample Icon Grid (Unified Plate)") {
            val samples = meta.previewDrawables.ifEmpty {
                listOf("gw_ic_google_settings", "gw_ic_tami", "gw_ic_glass_iconpack", "gw_ic_diabetes_m")
            }.take(12)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFF06070A), Color(0xFF1C2026), Color(0xFF0A0C10))
                        )
                    )
                    .border(1.dp, Color(0xFF262A32), RoundedCornerShape(16.dp))
                    .padding(14.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (rowItems in samples.chunked(4)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            for (drwName in rowItems) {
                                DrawableIconPreview(context = context, drawableName = drwName)
                            }
                        }
                    }
                }
            }
        }

        SectionCard(title = if (isTr) "2 Adımda Nasıl Uygulanır?" else "How to Apply (2 Steps)") {
            Text(
                text = if (isTr) {
                    "1. Yukarıdaki butonla Theme Park'ı aç → alt sekmeden İkon → Yeni Oluştur'a dokun.\n" +
                        "2. İkon paketi olarak GlassWidgets'ı seçip kaydet ve uygula. Listede olmayan yeni uygulamalar da otomatik cam çerçeveye oturur."
                } else {
                    "1. Open Theme Park above → Icon tab → Create New.\n" +
                        "2. Pick GlassWidgets as the icon pack, save, and apply. Newly installed apps automatically receive the frosted glass mask."
                },
                color = Color(0xFF9EA6B2),
                fontSize = 12.sp,
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun StatChip(modifier: Modifier = Modifier, value: String, label: String) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF20232A))
            .border(1.dp, Color(0xFF2D3139), RoundedCornerShape(12.dp))
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = Color(0xFFF3F5F7), fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(label, color = Color(0xFF9EA6B2), fontSize = 11.sp)
    }
}

@SuppressLint("DiscouragedApi")
@Composable
private fun DrawableIconPreview(context: Context, drawableName: String) {
    val bmp = remember(drawableName) {
        val resId = context.resources.getIdentifier(drawableName, "drawable", context.packageName)
        if (resId != 0) BitmapFactory.decodeResource(context.resources, resId)?.asImageBitmap() else null
    }
    Box(
        modifier = Modifier.size(56.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp,
                contentDescription = drawableName,
                modifier = Modifier.size(54.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.12f)),
            )
        }
    }
}

private fun loadIconPackMeta(context: Context): IconPackMeta {
    return try {
        val raw = context.assets.open("iconpack_meta.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
        val map = SimpleJson.parseObject(raw) ?: return IconPackMeta(0, 0, 0, true, emptyList())
        val preview = mutableListOf<String>()
        val idx = raw.indexOf("\"previewDrawables\"")
        if (idx >= 0) {
            val start = raw.indexOf('[', idx)
            val end = raw.indexOf(']', start)
            if (start >= 0 && end > start) {
                val arr = raw.substring(start + 1, end)
                Regex("\"([^\"]+)\"").findAll(arr).forEach { preview.add(it.groupValues[1]) }
            }
        }
        IconPackMeta(
            iconCount = (map["iconCount"] as? Number)?.toInt() ?: 0,
            mappingCount = (map["mappingCount"] as? Number)?.toInt() ?: 0,
            installedCoverage = (map["installedCoverage"] as? Number)?.toInt() ?: 0,
            hasAutoMask = map["hasAutoMask"] as? Boolean ?: true,
            previewDrawables = preview,
        )
    } catch (_: Throwable) {
        IconPackMeta(0, 0, 0, true, emptyList())
    }
}
