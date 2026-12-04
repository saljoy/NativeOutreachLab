package com.midey.outreachlab.data

import java.util.UUID

enum class DelayUnit(val label: String, val shortLabel: String, val millisMultiplier: Long) {
    MS("Milliseconds", "ms", 1L),
    SECONDS("Seconds", "s", 1_000L),
    MINUTES("Minutes", "min", 60_000L);

    fun toMillis(amount: Long): Long = amount.coerceAtLeast(0L) * millisMultiplier

    companion object {
        fun fromName(raw: String?): DelayUnit =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MS
    }
}

data class DelaySpec(
    val amount: Long,
    val unit: DelayUnit
) {
    fun toMillis(): Long = unit.toMillis(amount)

    fun formatShort(): String = "${amount.coerceAtLeast(0L)} ${unit.shortLabel}"

    fun formatCompact(): String = "${amount.coerceAtLeast(0L)}${unit.shortLabel}"
}

enum class OverlayPresetColor(val label: String, val fillHex: String, val strokeHex: String) {
    SKY("Sky Blue", "#0EA5E9", "#E0F2FE"),
    AMBER("Amber Gold", "#F59E0B", "#FEF3C7"),
    EMERALD("Emerald", "#10B981", "#D1FAE5"),
    VIOLET("Violet", "#8B5CF6", "#EDE9FE"),
    SLATE("Dark Slate", "#1E293B", "#94A3B8");

    companion object {
        fun fromName(raw: String?): OverlayPresetColor =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SKY
    }
}

enum class FlowStepType {
    CLICK,
    WAIT,
    PASTE;

    companion object {
        fun fromName(raw: String?): FlowStepType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: WAIT
    }
}

data class FlowStepItem(
    val id: String = UUID.randomUUID().toString(),
    val type: FlowStepType,
    val x: Float = 540f,
    val y: Float = 900f,
    val delay: DelaySpec = DelaySpec(800L, DelayUnit.MS)
)

data class AutoClickConfig(
    val steps: List<FlowStepItem> = defaultSteps(),
    val repeatCount: Int = 5, // 0 = infinite
    val buttonSizeDp: Int = 52,
    val buttonOpacityPercent: Int = 95,
    val buttonColor: OverlayPresetColor = OverlayPresetColor.SKY,
    val autoClickerBarEnabled: Boolean = true,
    val barCollapsed: Boolean = false
) {
    fun clickStepsIndexed(): List<IndexedValue<FlowStepItem>> =
        steps.withIndex().filter { it.value.type == FlowStepType.CLICK }

    fun waitSteps(): List<FlowStepItem> =
        steps.filter { it.type == FlowStepType.WAIT }

    fun formatWaitSummary(): String {
        val waits = waitSteps()
        if (waits.isEmpty()) return "0ms"
        if (waits.size <= 3) return waits.joinToString("·") { it.delay.formatCompact() }
        return waits.take(2).joinToString("·") { it.delay.formatCompact() } + "…(${waits.size})"
    }

    fun withUpdatedStepDelay(stepId: String, newDelay: DelaySpec): AutoClickConfig =
        copy(
            steps = steps.map { step ->
                if (step.id == stepId) step.copy(delay = newDelay) else step
            }
        )

    fun firstClickCoordsOrNull(): Pair<Float, Float>? {
        val c = steps.firstOrNull { it.type == FlowStepType.CLICK } ?: return null
        return c.x to c.y
    }

    companion object {
        fun defaultSteps(): List<FlowStepItem> = listOf(
            FlowStepItem(id = "step_click_1", type = FlowStepType.CLICK, x = 540f, y = 900f),
            FlowStepItem(id = "step_wait_1", type = FlowStepType.WAIT, delay = DelaySpec(700L, DelayUnit.MS)),
            FlowStepItem(id = "step_paste_1", type = FlowStepType.PASTE),
            FlowStepItem(id = "step_wait_2", type = FlowStepType.WAIT, delay = DelaySpec(800L, DelayUnit.MS)),
            FlowStepItem(id = "step_click_2", type = FlowStepType.CLICK, x = 960f, y = 260f),
            FlowStepItem(id = "step_wait_3", type = FlowStepType.WAIT, delay = DelaySpec(2L, DelayUnit.SECONDS))
        )
    }
}
