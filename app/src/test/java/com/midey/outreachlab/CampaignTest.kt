package com.midey.outreachlab

import com.midey.outreachlab.data.Campaign
import com.midey.outreachlab.data.CampaignCollection
import com.midey.outreachlab.data.CampaignSerializer
import org.junit.Assert.assertEquals
import org.junit.Test

class CampaignTest {

    @Test
    fun testCampaignSerialization() {
        val collection = CampaignCollection(
            activeCampaignId = "c2",
            campaigns = listOf(
                Campaign("c1", "Campaign 1"),
                Campaign("c2", "Campaign 2")
            )
        )

        val json = CampaignSerializer.serialize(collection)
        val restored = CampaignSerializer.deserialize(json)

        assertEquals("c2", restored.activeCampaignId)
        assertEquals(2, restored.campaigns.size)
        assertEquals("Campaign 2", restored.getActiveCampaign().name)
    }
}
