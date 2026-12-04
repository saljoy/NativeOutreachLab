package com.midey.outreachlab

import android.view.accessibility.AccessibilityWindowInfo
import com.midey.outreachlab.accessibility.GmailDetection
import com.midey.outreachlab.accessibility.PasteController
import com.midey.outreachlab.data.AutoClickConfig
import com.midey.outreachlab.data.AutoClickPrefs
import com.midey.outreachlab.data.DelaySpec
import com.midey.outreachlab.data.DelayUnit
import com.midey.outreachlab.data.FlowStepItem
import com.midey.outreachlab.data.FlowStepType
import com.midey.outreachlab.data.HomepageLayoutConfig
import com.midey.outreachlab.data.OverlayPresetColor
import com.midey.outreachlab.data.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoClickMergedTest {

    @Test
    fun delaySpecConvertsMillisSecondsAndMinutes() {
        assertEquals(650L, DelaySpec(650L, DelayUnit.MS).toMillis())
        assertEquals(4_000L, DelaySpec(4L, DelayUnit.SECONDS).toMillis())
        assertEquals(180_000L, DelaySpec(3L, DelayUnit.MINUTES).toMillis())
    }

    @Test
    fun autoClickConfigRoundtripPreservesDynamicStepsAndCollapsedState() {
        val cfg = AutoClickConfig(
            steps = listOf(
                FlowStepItem(id = "s1", type = FlowStepType.CLICK, x = 220f, y = 480f),
                FlowStepItem(id = "s2", type = FlowStepType.WAIT, delay = DelaySpec(1L, DelayUnit.SECONDS)),
                FlowStepItem(id = "s3", type = FlowStepType.PASTE)
            ),
            repeatCount = 9,
            buttonSizeDp = 60,
            buttonOpacityPercent = 85,
            buttonColor = OverlayPresetColor.AMBER,
            autoClickerBarEnabled = true,
            barCollapsed = true
        )

        val json = AutoClickPrefs.serializeAutoClickConfig(cfg)
        val restored = AutoClickPrefs.deserializeAutoClickConfig(json)

        assertEquals(3, restored.steps.size)
        assertEquals(1, restored.clickStepsIndexed().size)
        assertEquals(220f, restored.steps[0].x, 0.01f)
        assertEquals(1_000L, restored.steps[1].delay.toMillis())
        assertEquals(FlowStepType.PASTE, restored.steps[2].type)
        assertEquals(9, restored.repeatCount)
        assertEquals(60, restored.buttonSizeDp)
        assertEquals(85, restored.buttonOpacityPercent)
        assertEquals(OverlayPresetColor.AMBER, restored.buttonColor)
        assertTrue(restored.barCollapsed)
    }

    @Test
    fun gmailDetectionAndPasteGuardsBehaveCleanly() {
        val gmailWindow = GmailDetection.WindowSnapshot(
            type = AccessibilityWindowInfo.TYPE_APPLICATION,
            isActive = true,
            packageName = GmailDetection.GMAIL_PACKAGE
        )
        assertTrue(
            GmailDetection.resolveGmailActive(
                windows = listOf(gmailWindow),
                activeRootPkg = GmailDetection.GMAIL_PACKAGE,
                eventPackage = GmailDetection.GMAIL_PACKAGE,
                ownPkg = "com.midey.outreachlab",
                previouslyActive = false
            )
        )
        assertTrue(PasteController.isNonEditableSendButton("com.google.android.gm:id/send", "Send", null))
        assertFalse(PasteController.isNonEditableSendButton("com.google.android.gm:id/compose_body", "Compose", null))
    }

    @Test
    fun waitSummaryFormatsAndStepDelayUpdateSticksThroughRoundtrip() {
        val base = AutoClickConfig(
            steps = listOf(
                FlowStepItem(id = "c1", type = FlowStepType.CLICK, x = 100f, y = 200f),
                FlowStepItem(id = "w1", type = FlowStepType.WAIT, delay = DelaySpec(700L, DelayUnit.MS)),
                FlowStepItem(id = "p1", type = FlowStepType.PASTE),
                FlowStepItem(id = "w2", type = FlowStepType.WAIT, delay = DelaySpec(2L, DelayUnit.SECONDS))
            ),
            repeatCount = 4
        )
        assertEquals("700ms·2s", base.formatWaitSummary())

        val updated = base.withUpdatedStepDelay("w2", DelaySpec(5L, DelayUnit.MINUTES))
        val json = AutoClickPrefs.serializeAutoClickConfig(updated)
        val restored = AutoClickPrefs.deserializeAutoClickConfig(json)

        assertEquals("700ms·5min", restored.formatWaitSummary())
        assertEquals(300_000L, restored.steps[3].delay.toMillis())
        assertEquals(700L, restored.steps[1].delay.toMillis())
        assertEquals(4, restored.repeatCount)
    }

    @Test
    fun homepageLayoutVisibilityAndVisualFlagsRoundtrip() {
        val cfg = HomepageLayoutConfig(
            showHtmlModeTabs = false,
            preferVisualHtmlEditor = true,
            showFormattingTools = false,
            showSignaturesSection = false,
            showLiveHtmlPreview = false
        )
        val json = SettingsRepository.serializeLayoutConfig(cfg)
        val restored = SettingsRepository.deserializeLayoutConfig(json)

        assertFalse(restored.showHtmlModeTabs)
        assertTrue(restored.preferVisualHtmlEditor)
        assertFalse(restored.showFormattingTools)
        assertFalse(restored.showSignaturesSection)
        assertFalse(restored.showLiveHtmlPreview)
    }
}
