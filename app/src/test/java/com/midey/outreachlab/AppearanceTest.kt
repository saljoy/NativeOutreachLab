package com.midey.outreachlab

import com.midey.outreachlab.data.AppearanceConfig
import com.midey.outreachlab.data.ThemeMode
import com.midey.outreachlab.ui.theme.ACCENT_PRESETS
import com.midey.outreachlab.ui.theme.resolveDarkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppearanceTest {

    @Test
    fun testAccentPresetsCount() {
        assertEquals(6, ACCENT_PRESETS.size)
        assertEquals("Default (Sky / Amber)", ACCENT_PRESETS[0].name)
    }

    @Test
    fun testThemeModeResolution() {
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true))
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = false))
    }

    @Test
    fun testThemeModeFromIdAndDefaults() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId(null))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromId("system"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromId("light"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromId("DARK"))
        val defaults = AppearanceConfig()
        assertEquals(ThemeMode.SYSTEM, defaults.themeMode)
        assertFalse(defaults.materialYouEnabled)
    }
}
