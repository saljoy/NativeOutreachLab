package com.midey.outreachlab

import com.midey.outreachlab.utils.LifetimeTier
import org.junit.Assert.assertEquals
import org.junit.Test

class LifetimeTierTest {

    @Test
    fun testRookieScoutTier() {
        val tier = LifetimeTier.calculateTier(100)
        assertEquals(1, tier.level)
        assertEquals("Rookie Scout", tier.title)
    }

    @Test
    fun testLevel2AndAscendedTiers() {
        val tier2 = LifetimeTier.calculateTier(5500)
        assertEquals(2, tier2.level)
        assertEquals("Outreach Vanguard", tier2.title)

        val tier26 = LifetimeTier.calculateTier(25 * 5000 + 10)
        assertEquals(26, tier26.level)
        assertEquals("Ascended Apex · Division 2", tier26.title)
    }
}
