package com.midey.outreachlab

import com.midey.outreachlab.ui.theme.ACCENT_PRESETS
import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceTest {

    @Test
    fun testAccentPresetsCount() {
        assertEquals(6, ACCENT_PRESETS.size)
        assertEquals("Default (Sky / Amber)", ACCENT_PRESETS[0].name)
    }
}
