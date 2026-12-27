package com.ihernux.glasswidgets.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                GlassWidgetsApp()
            }
        }
    }
}

private enum class StudioTab(val labelTr: String, val labelEn: String) {
    THEME("Tema", "Theme"),
    ICONS("İkonlar", "Icons"),
    TAMI("Tami", "Tami"),
    BACKUP("Yedek", "Backup"),
}

@Composable
private fun GlassWidgetsApp() {
    val isTr = remember { Locale.getDefault().language.equals("tr", ignoreCase = true) }
    var currentTab by remember { mutableStateOf(StudioTab.THEME) }
    var refreshNonce by remember { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0C0E))
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Shared Header
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GlassWidgets",
                    color = Color(0xFFF3F5F7),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when (currentTab) {
                        StudioTab.THEME -> if (isTr) "One UI klasörleriyle uyumlu şeffaf buzlu cam widget motoru" else "Unified frosted-glass theme engine for One UI"
                        StudioTab.ICONS -> if (isTr) "Tek cam plakada White Moonlight ikon paketi & oto maske" else "Unified White Moonlight glass icon pack & auto mask"
                        StudioTab.TAMI -> if (isTr) "Geliştirici ayarları profili ve tek tık Tami geçişi" else "Developer settings profile & one-tap Tami toggle"
                        StudioTab.BACKUP -> if (isTr) "Tema, duvar kağıdı, profil yedeği ve One UI kısayolları" else "Theme, wallpaper, profile backup & One UI shortcuts"
                    },
                    color = Color(0xFF9EA6B2),
                    fontSize = 13.sp,
                )
            }

            when (currentTab) {
                StudioTab.THEME -> ThemeStudioTab(isTr = isTr, refreshNonce = refreshNonce)
                StudioTab.ICONS -> IconPackTab(isTr = isTr)
                StudioTab.TAMI -> DevSettingsTab(isTr = isTr, refreshNonce = refreshNonce)
                StudioTab.BACKUP -> BackupRestoreTab(isTr = isTr, onDataChanged = { refreshNonce++ })
            }
        }

        // Bottom Frosted Navigation Pill Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF16181C))
                    .border(1.dp, Color(0xFF262A32), RoundedCornerShape(18.dp))
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (tab in StudioTab.entries) {
                    val selected = currentTab == tab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) Color(0xFFCCCCCC) else Color.Transparent)
                            .clickable { currentTab = tab }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (isTr) tab.labelTr else tab.labelEn,
                            color = if (selected) Color(0xFF111214) else Color(0xFF9EA6B2),
                            fontSize = 13.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        )
                    }
                }
            }
        }
    }
}
