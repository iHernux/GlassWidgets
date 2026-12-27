package com.ihernux.glasswidgets

import com.ihernux.glasswidgets.devsettings.DevSettingsCatalog
import com.ihernux.glasswidgets.devsettings.DevSettingsSnapshot
import com.ihernux.glasswidgets.devsettings.SettingNamespace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DevSettingsProfileTest {

    @Test
    fun parseFullKey_handlesValidAndInvalidInputs() {
        val parsed = DevSettingsCatalog.parseFullKey("global/window_animation_scale")
        assertEquals(SettingNamespace.GLOBAL to "window_animation_scale", parsed)
        assertNull(DevSettingsCatalog.parseFullKey("invalid"))
        assertNull(DevSettingsCatalog.parseFullKey("unknown/key"))
        assertNull(DevSettingsCatalog.parseFullKey("global/"))
    }

    @Test
    fun snapshotJson_roundTripsCleanly() {
        val original = DevSettingsSnapshot(
            capturedAtIso = "2026-12-27T14:00:00Z",
            profileName = "Tami \"Öncesi\" Yedek",
            values = linkedMapOf(
                "global/window_animation_scale" to "0.75",
                "global/transition_animation_scale" to "0.75",
                "global/animator_duration_scale" to "0.75",
                "secure/icon_blacklist" to "rotate,headset",
                "system/mcf_continuity" to "0",
            ),
        )
        val encoded = original.toJsonString()
        val decoded = DevSettingsSnapshot.fromJsonString(encoded)
        assertNotNull(decoded)
        assertEquals(original.capturedAtIso, decoded!!.capturedAtIso)
        assertEquals(original.profileName, decoded.profileName)
        assertEquals(original.values, decoded.values)
    }

    @Test
    fun snapshotJson_ignoresInvalidNamespacesAndHandlesBadJson() {
        assertNull(DevSettingsSnapshot.fromJsonString("{not valid json"))
        val decoded = DevSettingsSnapshot.fromJsonString(
            """{"capturedAtIso":"2026-12-27T00:00:00Z","profileName":"Test","values":{"global/ram_expand_size":"0","badns/foo":"1"}}"""
        )
        assertNotNull(decoded)
        assertEquals(mapOf("global/ram_expand_size" to "0"), decoded!!.values)
    }

    @Test
    fun defaultA55Preset_containsOptimizedDec7Values() {
        val preset = DevSettingsCatalog.defaultA55Preset("2026-12-27T00:00:00Z")
        assertEquals("0.75", preset.values["global/window_animation_scale"])
        assertEquals("0.75", preset.values["global/transition_animation_scale"])
        assertEquals("0.75", preset.values["global/animator_duration_scale"])
        assertEquals("0", preset.values["global/send_action_app_error"])
        assertEquals("0", preset.values["secure/send_action_app_error"])
        assertEquals("0", preset.values["global/wifi_scan_always_enabled"])
        assertEquals("0", preset.values["global/activity_starts_logging_enabled"])
        assertEquals("0", preset.values["system/mcf_continuity"])
        assertEquals("1", preset.values["global/ble_scan_always_enabled"])
        assertEquals("0", preset.values["global/ram_expand_size"])
        assertTrue(DevSettingsCatalog.ADB_KEYS.contains("global/adb_wifi_enabled"))
    }
}
