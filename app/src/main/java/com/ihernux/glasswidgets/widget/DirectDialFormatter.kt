package com.ihernux.glasswidgets.widget

import java.util.Locale

object DirectDialFormatter {

    fun monogram(rawName: String, locale: Locale = Locale.getDefault()): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        val ch = trimmed.firstOrNull { it.isLetterOrDigit() } ?: trimmed.first()
        return ch.toString().uppercase(locale)
    }

    fun sanitizePhone(rawPhone: String): String {
        val trimmed = rawPhone.trim()
        if (trimmed.isEmpty()) return ""
        return buildString(trimmed.length) {
            for ((idx, ch) in trimmed.withIndex()) {
                when {
                    ch.isDigit() || ch == '*' || ch == '#' -> append(ch)
                    ch == '+' && isEmpty() -> append(ch)
                    ch == '+' && idx == 0 -> append(ch)
                }
            }
        }
    }

    fun displayLabel(rawName: String, rawPhone: String, isTurkish: Boolean): String {
        val name = rawName.trim()
        if (name.isNotEmpty()) return name
        val phone = rawPhone.trim()
        if (phone.isNotEmpty()) return phone
        return if (isTurkish) "Kişi ekle" else "Add contact"
    }
}
