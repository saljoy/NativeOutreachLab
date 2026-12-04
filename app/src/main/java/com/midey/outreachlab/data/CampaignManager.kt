package com.midey.outreachlab.data

import org.json.JSONArray
import org.json.JSONObject

data class CampaignCollection(
    val activeCampaignId: String = "default",
    val campaigns: List<Campaign> = listOf(Campaign(id = "default", name = "Default Campaign"))
) {
    fun getActiveCampaign(): Campaign {
        return campaigns.firstOrNull { it.id == activeCampaignId } ?: campaigns.first()
    }
}

object CampaignSerializer {

    fun serialize(collection: CampaignCollection): String {
        val root = JSONObject()
        root.put("activeCampaignId", collection.activeCampaignId)
        val array = JSONArray()
        for (c in collection.campaigns) {
            val obj = JSONObject()
            obj.put("id", c.id)
            obj.put("name", c.name)
            obj.put("createdAt", c.createdAt)
            array.put(obj)
        }
        root.put("campaigns", array)
        return root.toString()
    }

    fun deserialize(json: String): CampaignCollection {
        if (json.isBlank()) return CampaignCollection()
        return try {
            val root = JSONObject(json)
            val activeId = root.optString("activeCampaignId", "default")
            val campaigns = mutableListOf<Campaign>()
            val array = root.optJSONArray("campaigns")
            if (array != null) {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    campaigns.add(
                        Campaign(
                            id = obj.optString("id", "default"),
                            name = obj.optString("name", "Campaign"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
            if (campaigns.isEmpty()) {
                campaigns.add(Campaign(id = "default", name = "Default Campaign"))
            }
            CampaignCollection(activeId, campaigns)
        } catch (e: Exception) {
            CampaignCollection()
        }
    }
}
