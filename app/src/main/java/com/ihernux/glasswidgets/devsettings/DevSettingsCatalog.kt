package com.ihernux.glasswidgets.devsettings

import java.time.Instant

enum class SettingNamespace(val prefix: String) {
    GLOBAL("global"),
    SECURE("secure"),
    SYSTEM("system");

    companion object {
        fun fromPrefix(prefix: String): SettingNamespace? =
            entries.firstOrNull { it.prefix.equals(prefix.trim(), ignoreCase = true) }
    }
}

enum class SettingCategory {
    ANIMATION,
    DEVELOPER,
    SYSTEM_TWEAKS,
    LOCK_AND_PANEL,
}

data class SettingSpec(
    val namespace: SettingNamespace,
    val key: String,
    val labelTr: String,
    val labelEn: String,
    val category: SettingCategory,
    val defaultHint: String = "",
) {
    val fullKey: String get() = "${namespace.prefix}/$key"
}

data class DevSettingsSnapshot(
    val capturedAtIso: String,
    val profileName: String,
    val values: Map<String, String>,
) {
    fun toJsonString(): String = buildString {
        append("{")
        append("\"capturedAtIso\":").append(SimpleJson.quote(capturedAtIso)).append(",")
        append("\"profileName\":").append(SimpleJson.quote(profileName)).append(",")
        append("\"values\":{")
        var first = true
        for ((k, v) in values.toSortedMap()) {
            if (!first) append(",")
            first = false
            append(SimpleJson.quote(k)).append(":").append(SimpleJson.quote(v))
        }
        append("}}")
    }

    companion object {
        fun fromJsonString(raw: String): DevSettingsSnapshot? {
            val root = SimpleJson.parseObject(raw) ?: return null
            val captured = root["capturedAtIso"] as? String ?: ""
            val name = root["profileName"] as? String ?: "Profil"
            val valuesRaw = root["values"] as? Map<*, *> ?: return null
            val cleanValues = linkedMapOf<String, String>()
            for ((k, v) in valuesRaw) {
                val keyStr = k as? String ?: continue
                if (DevSettingsCatalog.parseFullKey(keyStr) == null) continue
                val valStr = when (v) {
                    is String -> v
                    is Number, is Boolean -> v.toString()
                    else -> continue
                }
                cleanValues[keyStr] = valStr
            }
            return DevSettingsSnapshot(
                capturedAtIso = captured,
                profileName = name,
                values = cleanValues,
            )
        }
    }
}

object DevSettingsCatalog {

    val ADB_KEYS: Set<String> = setOf(
        "global/adb_enabled",
        "global/adb_wifi_enabled",
    )

    val specs: List<SettingSpec> = listOf(
        // ANIMATION
        SettingSpec(
            SettingNamespace.GLOBAL, "window_animation_scale",
            "Pencere animasyon ölçeği", "Window animation scale",
            SettingCategory.ANIMATION, "0.75",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "transition_animation_scale",
            "Geçiş animasyon ölçeği", "Transition animation scale",
            SettingCategory.ANIMATION, "0.75",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "animator_duration_scale",
            "Animatör süre ölçeği", "Animator duration scale",
            SettingCategory.ANIMATION, "0.75",
        ),

        // DEVELOPER
        SettingSpec(
            SettingNamespace.GLOBAL, "development_settings_enabled",
            "Geliştirici seçenekleri", "Developer options",
            SettingCategory.DEVELOPER, "1",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "stay_on_while_plugged_in",
            "Şarjda uyanık kal", "Stay awake while charging",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "mobile_data_always_on",
            "Mobil veri her zaman etkin", "Mobile data always active",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "always_finish_activities",
            "Etkinlikleri saklama", "Don't keep activities",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "force_resizable_activities",
            "Etkinlikleri yeniden boyutlandır", "Force activities resizable",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "enable_freeform_support",
            "Serbest biçimli pencereler", "Enable freeform windows",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "non_resizable_multi_window",
            "Çoklu pencere zorla", "Force multi-window",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "force_allow_on_external",
            "Harici depolamaya zorla", "Force allow apps on external",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "adb_enabled",
            "USB hata ayıklama", "USB debugging",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "adb_wifi_enabled",
            "Kablosuz hata ayıklama", "Wireless debugging",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "display_density_forced",
            "Ekran yoğunluğu (DPI)", "Forced display density",
            SettingCategory.DEVELOPER, "",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "accessibility_display_daltonizer_enabled",
            "Renk düzeltme etkin", "Color correction enabled",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "accessibility_display_daltonizer",
            "Renk düzeltme modu", "Color correction mode",
            SettingCategory.DEVELOPER, "",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "show_touches",
            "Dokunmaları göster", "Show taps",
            SettingCategory.DEVELOPER, "0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "pointer_location",
            "İşaretçi konumu", "Pointer location",
            SettingCategory.DEVELOPER, "0",
        ),

        // SYSTEM_TWEAKS
        SettingSpec(
            SettingNamespace.GLOBAL, "wifi_scan_always_enabled",
            "Wi-Fi arka plan taraması", "Wi-Fi always scanning",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "ble_scan_always_enabled",
            "Bluetooth LE taraması", "BLE always scanning",
            SettingCategory.SYSTEM_TWEAKS, "1",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "activity_starts_logging_enabled",
            "Etkinlik başlatma günlüğü", "Activity starts logging",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "send_action_app_error",
            "Hata raporu gönder (global)", "Send app error (global)",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "send_action_app_error",
            "Hata raporu gönder (secure)", "Send app error (secure)",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "ram_expand_size",
            "RAM Plus boyutu (MB)", "RAM Plus size (MB)",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "mcf_continuity",
            "Diğer cihazlarda devam", "Continue on other devices",
            SettingCategory.SYSTEM_TWEAKS, "0",
        ),

        // LOCK_AND_PANEL
        SettingSpec(
            SettingNamespace.SECURE, "face_stay_on_lock_screen",
            "Yüz tanımada kilit ekranında kal", "Face stay on lock screen",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "fingerprint_stay_on_lock_screen",
            "Parmak izinde kilit ekranında kal", "Fingerprint stay on lock screen",
            SettingCategory.LOCK_AND_PANEL, "0",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "fingerprint_screen_off_icon_aod",
            "Ekran kapalıyken parmak izi ikonu", "Screen-off fingerprint icon",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "icon_blacklist",
            "Durum çubuğu ikon filtresi", "Status bar icon blacklist",
            SettingCategory.LOCK_AND_PANEL, "",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "sysui_qs_tiles",
            "Hızlı Ayarlar kutucukları", "Quick Settings tiles",
            SettingCategory.LOCK_AND_PANEL, "",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "lockscreen_show_shortcut",
            "Kilit ekranı kısayolları", "Lock screen shortcuts",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "lockscreen_minimizing_notification",
            "Kilit ekranı küçük bildirim", "Lock screen minimized notifications",
            SettingCategory.LOCK_AND_PANEL, "0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "lockscreen_sounds_enabled",
            "Kilit ekranı sesleri", "Lock screen sounds",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "facewidget_music_transparency",
            "Müzik yüzeyi saydamlığı", "FaceWidget music transparency",
            SettingCategory.LOCK_AND_PANEL, "69",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "facewidget_music_transparency_dark_mode",
            "Koyu mod müzik saydamlığı", "Dark mode music transparency",
            SettingCategory.LOCK_AND_PANEL, "40",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "aod_mode",
            "Her zaman açık ekran (AOD)", "Always On Display mode",
            SettingCategory.LOCK_AND_PANEL, "0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "aod_tap_to_show_mode",
            "AOD dokununca göster", "AOD tap to show",
            SettingCategory.LOCK_AND_PANEL, "0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "aod_notifications",
            "AOD bildirimleri", "AOD notifications",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "aod_charging_mode",
            "AOD şarj bilgisi", "AOD charging info",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "display_night_theme_wallpaper",
            "Koyu modda duvar kağıdını karart", "Apply dark mode to wallpaper",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "font_scale",
            "Yazı tipi ölçeği", "Font scale",
            SettingCategory.LOCK_AND_PANEL, "1.0",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "font_size",
            "Yazı tipi boyutu", "Font size",
            SettingCategory.LOCK_AND_PANEL, "",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "screen_brightness_mode",
            "Otomatik parlaklık", "Auto brightness mode",
            SettingCategory.SYSTEM_TWEAKS, "",
        ),
        SettingSpec(
            SettingNamespace.SYSTEM, "screen_off_timeout",
            "Ekran zaman aşımı", "Screen timeout",
            SettingCategory.SYSTEM_TWEAKS, "",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "lock_screen_show_notifications",
            "Kilit ekranı bildirimleri", "Lock screen notifications",
            SettingCategory.LOCK_AND_PANEL, "1",
        ),
        SettingSpec(
            SettingNamespace.SECURE, "lock_screen_allow_private_notifications",
            "Kilit ekranında bildirim içeriği", "Lock screen private notifications",
            SettingCategory.LOCK_AND_PANEL, "",
        ),
        SettingSpec(
            SettingNamespace.GLOBAL, "quickstar_indicator_clock_date_format",
            "Durum çubuğu saat/tarih biçimi", "Status bar clock/date format",
            SettingCategory.LOCK_AND_PANEL, "0",
        ),
    )

    val specsByFullKey: Map<String, SettingSpec> = specs.associateBy { it.fullKey }

    fun parseFullKey(fullKey: String): Pair<SettingNamespace, String>? {
        val slash = fullKey.indexOf('/')
        if (slash <= 0 || slash >= fullKey.lastIndex) return null
        val ns = SettingNamespace.fromPrefix(fullKey.substring(0, slash)) ?: return null
        val key = fullKey.substring(slash + 1).trim()
        if (key.isEmpty()) return null
        return ns to key
    }

    fun defaultA55Preset(nowIso: String = Instant.now().toString()): DevSettingsSnapshot =
        DevSettingsSnapshot(
            capturedAtIso = nowIso,
            profileName = "7 Aralık A55 Optimize",
            values = linkedMapOf(
                "global/development_settings_enabled" to "1",
                "global/window_animation_scale" to "0.75",
                "global/transition_animation_scale" to "0.75",
                "global/animator_duration_scale" to "0.75",
                "global/send_action_app_error" to "0",
                "secure/send_action_app_error" to "0",
                "global/wifi_scan_always_enabled" to "0",
                "global/activity_starts_logging_enabled" to "0",
                "system/mcf_continuity" to "0",
                "global/ble_scan_always_enabled" to "1",
                "global/ram_expand_size" to "0",
            ),
        )
}

/**
 * Minimal RFC-8259 JSON serializer/parser usable on both Android and plain JVM unit tests
 * without relying on mocked org.json stubs.
 */
object SimpleJson {
    fun quote(value: String): String = buildString {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u").append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
        append('"')
    }

    fun encodeObject(map: Map<String, Any?>): String = buildString {
        append('{')
        var first = true
        for ((k, v) in map) {
            if (!first) append(',')
            first = false
            append(quote(k)).append(':').append(encodeValue(v))
        }
        append('}')
    }

    @Suppress("UNCHECKED_CAST")
    private fun encodeValue(value: Any?): String = when (value) {
        null -> "null"
        is Boolean -> if (value) "true" else "false"
        is Number -> value.toString()
        is String -> quote(value)
        is Map<*, *> -> encodeObject(value as Map<String, Any?>)
        else -> quote(value.toString())
    }

    fun parseObject(raw: String): Map<String, Any?>? {
        val parser = Parser(raw)
        return try {
            parser.skipWs()
            val value = parser.parseObject()
            parser.skipWs()
            if (parser.pos != parser.len) null else value
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private class Parser(private val s: String) {
        val len = s.length
        var pos = 0

        fun skipWs() {
            while (pos < len && s[pos].isWhitespace()) pos++
        }

        private fun expect(ch: Char) {
            if (pos >= len || s[pos] != ch) throw IllegalArgumentException("Expected '$ch' at $pos")
            pos++
        }

        fun parseValue(): Any? {
            skipWs()
            if (pos >= len) throw IllegalArgumentException("Unexpected end")
            return when (val ch = s[pos]) {
                '{' -> parseObject()
                '"' -> parseString()
                't' -> parseLiteral("true", true)
                'f' -> parseLiteral("false", false)
                'n' -> parseLiteral("null", null)
                '-', in '0'..'9' -> parseNumber()
                else -> throw IllegalArgumentException("Unexpected char '$ch' at $pos")
            }
        }

        fun parseObject(): Map<String, Any?> {
            expect('{')
            val out = linkedMapOf<String, Any?>()
            skipWs()
            if (pos < len && s[pos] == '}') {
                pos++
                return out
            }
            while (true) {
                skipWs()
                val key = parseString()
                skipWs()
                expect(':')
                val value = parseValue()
                out[key] = value
                skipWs()
                if (pos >= len) throw IllegalArgumentException("Unclosed object")
                when (s[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return out
                    }
                    else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                }
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < len) {
                val ch = s[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= len) throw IllegalArgumentException("Unclosed escape")
                        when (val esc = s[pos++]) {
                            '"' -> sb.append('"')
                            '\\' -> sb.append('\\')
                            '/' -> sb.append('/')
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > len) throw IllegalArgumentException("Short unicode escape")
                                val hex = s.substring(pos, pos + 4)
                                pos += 4
                                sb.append(hex.toInt(16).toChar())
                            }
                            else -> throw IllegalArgumentException("Bad escape \\$esc")
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unclosed string")
        }

        private fun parseLiteral(lit: String, value: Any?): Any? {
            if (!s.startsWith(lit, pos)) throw IllegalArgumentException("Expected $lit at $pos")
            pos += lit.length
            return value
        }

        private fun parseNumber(): Number {
            val start = pos
            if (s[pos] == '-') pos++
            while (pos < len && s[pos].isDigit()) pos++
            var isFloat = false
            if (pos < len && s[pos] == '.') {
                isFloat = true
                pos++
                while (pos < len && s[pos].isDigit()) pos++
            }
            if (pos < len && (s[pos] == 'e' || s[pos] == 'E')) {
                isFloat = true
                pos++
                if (pos < len && (s[pos] == '+' || s[pos] == '-')) pos++
                while (pos < len && s[pos].isDigit()) pos++
            }
            val token = s.substring(start, pos)
            return if (isFloat) {
                token.toDoubleOrNull() ?: throw IllegalArgumentException("Bad number $token")
            } else {
                token.toLongOrNull() ?: token.toDoubleOrNull() ?: throw IllegalArgumentException("Bad number $token")
            }
        }
    }
}
