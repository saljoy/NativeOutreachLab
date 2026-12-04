package com.midey.outreachlab.utils

data class TierInfo(
    val level: Int,
    val title: String,
    val nextTitle: String,
    val currentSends: Int,
    val currentTierProgress: Int,
    val step: Int,
    val remaining: Int,
    val nextTierSends: Int,
    val progress: Float,
    val percent: Int
)

object LifetimeTier {
    private const val STEP = 5000

    val TIER_TITLES = listOf(
        "Rookie Scout",
        "Outreach Vanguard",
        "Pipeline Striker",
        "Cold Blood Pioneer",
        "Inbox Gladiator",
        "Deal Architect",
        "Lead Whisperer",
        "High-Velocity Hunter",
        "Conversion Sovereign",
        "Rainmaker Grandmaster",
        "Apex Outreacher",
        "Dominion Strategist",
        "Cosmic Prospector",
        "Mythic Closer",
        "Titan of Industry",
        "Ironbound Dispatcher",
        "Hyperdrive Operator",
        "Quarter-Million Maestro",
        "Half-Million Sovereign",
        "One-Million Apex Pioneer",
        "Two-Million Luminary",
        "Three-Million Overlord",
        "Four-Million Ascendant",
        "Five-Million Archon",
        "Immortal Outreach Deity"
    )

    fun calculateTier(totalSends: Int): TierInfo {
        val safeSends = totalSends.coerceAtLeast(0)
        val level = (safeSends / STEP) + 1
        val titleIndex = level - 1
        val title = if (titleIndex < TIER_TITLES.size) {
            TIER_TITLES[titleIndex]
        } else {
            "Ascended Apex · Division ${level - TIER_TITLES.size + 1}"
        }
        val nextTitle = if (titleIndex + 1 < TIER_TITLES.size) {
            TIER_TITLES[titleIndex + 1]
        } else {
            "Ascended Apex · Division ${level - TIER_TITLES.size + 2}"
        }
        val currentTierProgress = safeSends % STEP
        val progress = (currentTierProgress.toFloat() / STEP).coerceIn(0f, 1f)
        val percent = ((currentTierProgress.toDouble() / STEP) * 100.0).toInt().coerceIn(0, 100)
        val remaining = STEP - currentTierProgress
        val nextTierSends = level * STEP

        return TierInfo(
            level = level,
            title = title,
            nextTitle = nextTitle,
            currentSends = safeSends,
            currentTierProgress = currentTierProgress,
            step = STEP,
            remaining = remaining,
            nextTierSends = nextTierSends,
            progress = progress,
            percent = percent
        )
    }
}
