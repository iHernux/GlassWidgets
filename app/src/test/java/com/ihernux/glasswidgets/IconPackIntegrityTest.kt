package com.ihernux.glasswidgets

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IconPackIntegrityTest {

    private fun resolveAppMainDir(): File {
        val candidates = listOf(
            File("src/main"),
            File("app/src/main"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate app/src/main from ${File(".").absolutePath}")
    }

    @Test
    fun appfilter_containsMaskingTagsAndAllReferencedDrawablesExist() {
        val mainDir = resolveAppMainDir()
        val drawableDir = File(mainDir, "res/drawable-nodpi")
        val appfilterRes = File(mainDir, "res/xml/appfilter.xml")
        val appfilterAssets = File(mainDir, "assets/appfilter.xml")

        assertTrue("res/xml/appfilter.xml missing", appfilterRes.exists())
        assertTrue("assets/appfilter.xml missing", appfilterAssets.exists())

        val xml = appfilterRes.readText(Charsets.UTF_8)
        assertTrue(xml.contains("""<iconback img1="gw_iconback" />"""))
        assertTrue(xml.contains("""<iconmask img1="gw_iconmask" />"""))
        assertTrue(xml.contains("""<iconupon img1="gw_iconupon" />"""))
        assertTrue(File(drawableDir, "gw_iconback.png").exists())
        assertTrue(File(drawableDir, "gw_iconmask.png").exists())
        assertTrue(File(drawableDir, "gw_iconupon.png").exists())

        val drawables = Regex("""drawable="([^"]+)"""").findAll(xml)
            .map { it.groupValues[1] }
            .toSet()
        assertTrue("Expected at least 119 mapped icons, got ${drawables.size}", drawables.size >= 119)

        val missing = drawables.filter { !File(drawableDir, "$it.png").exists() }
        assertTrue("Missing drawables referenced by appfilter.xml: $missing", missing.isEmpty())

        // Verify key apps are explicitly mapped
        assertTrue(xml.contains("com.android.settings/com.android.settings.Settings"))
        assertTrue(xml.contains("com.garanti.tami/"))
        assertTrue(xml.contains("com.ihernux.glasswidgets/"))
        assertTrue(xml.contains("com.glucowise.app/"))
        assertTrue(xml.contains("com.freestylelibre.app.tr/"))
        assertTrue(xml.contains("com.google.android.apps.antigravity/"))
    }
}
