package com.midey.outreachlab.accessibility

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.midey.outreachlab.data.AutoClickConfig
import com.midey.outreachlab.data.AutoClickPrefs
import com.midey.outreachlab.data.FlowStepType
import java.util.concurrent.CopyOnWriteArraySet

enum class EnginePlayState {
    STOPPED,
    PLAYING,
    PAUSED
}

data class EngineStatus(
    val playState: EnginePlayState = EnginePlayState.STOPPED,
    val currentCycle: Int = 0,
    val totalCycles: Int = 5,
    val activeStepIndex: Int = -1,
    val activeStepLabel: String = "Ready",
    val lastMessage: String = ""
)

object AutoClickEngine {

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val listeners = CopyOnWriteArraySet<(EngineStatus) -> Unit>()

    @Volatile
    var status: EngineStatus = EngineStatus()
        private set

    private var appContext: Context? = null
    private var pausedAtStepIndex: Int = 0
    private var scheduledToken: Long = 0L

    fun addStatusListener(listener: (EngineStatus) -> Unit) {
        listeners.add(listener)
        if (Looper.myLooper() == Looper.getMainLooper()) {
            listener(status)
        } else {
            mainHandler.post { listener(status) }
        }
    }

    fun removeStatusListener(listener: (EngineStatus) -> Unit) {
        listeners.remove(listener)
    }

    fun startOrResume(context: Context) {
        val ctx = context.applicationContext
        appContext = ctx
        val service = RichPasteAccessibilityService.instance
        if (service == null) {
            updateStatus(
                status.copy(
                    playState = EnginePlayState.STOPPED,
                    activeStepIndex = -1,
                    activeStepLabel = "Ready",
                    lastMessage = "Enable Outreach Lab Accessibility Service in Settings first"
                )
            )
            return
        }

        val cfg = AutoClickPrefs.getAutoClickConfig(ctx)
        if (cfg.steps.isEmpty()) {
            updateStatus(
                status.copy(
                    playState = EnginePlayState.STOPPED,
                    activeStepIndex = -1,
                    activeStepLabel = "Ready",
                    lastMessage = "Add at least one step in Settings → 15. Floating Paste"
                )
            )
            return
        }

        val hasAnyClick = cfg.steps.any { it.type == FlowStepType.CLICK }
        if (hasAnyClick && !service.hasGestureCapability()) {
            updateStatus(
                status.copy(
                    playState = EnginePlayState.STOPPED,
                    activeStepIndex = -1,
                    activeStepLabel = "Ready",
                    lastMessage = "Toggle Outreach Lab Accessibility OFF then ON to allow Auto-Click"
                )
            )
            return
        }

        if (status.playState == EnginePlayState.PLAYING) return

        val cycleNum = if (status.playState == EnginePlayState.PAUSED && status.currentCycle > 0) {
            status.currentCycle
        } else {
            1
        }
        val startIndex = if (status.playState == EnginePlayState.PAUSED) {
            pausedAtStepIndex.coerceIn(0, cfg.steps.lastIndex)
        } else {
            0
        }
        val firstStepLabel = stepLabelFor(cfg, startIndex)
        updateStatus(
            EngineStatus(
                playState = EnginePlayState.PLAYING,
                currentCycle = cycleNum,
                totalCycles = cfg.repeatCount,
                activeStepIndex = startIndex,
                activeStepLabel = firstStepLabel,
                lastMessage = "Running"
            )
        )
        val tok = ++scheduledToken
        mainHandler.postDelayed({ runStepAt(startIndex, tok) }, 90L)
    }

    fun pause() {
        if (status.playState != EnginePlayState.PLAYING) return
        scheduledToken++
        mainHandler.removeCallbacksAndMessages(null)
        pausedAtStepIndex = status.activeStepIndex.coerceAtLeast(0)
        updateStatus(status.copy(playState = EnginePlayState.PAUSED, lastMessage = "Paused at ${status.activeStepLabel}"))
    }

    fun stop(message: String = "Stopped") {
        scheduledToken++
        runCatching { mainHandler.removeCallbacksAndMessages(null) }
        pausedAtStepIndex = 0
        val total = appContext?.let { AutoClickPrefs.getAutoClickConfig(it).repeatCount } ?: status.totalCycles
        updateStatus(
            EngineStatus(
                playState = EnginePlayState.STOPPED,
                currentCycle = 0,
                totalCycles = total,
                activeStepIndex = -1,
                activeStepLabel = "Ready",
                lastMessage = message
            )
        )
    }

    fun syncSavedConfig(context: Context): AutoClickConfig {
        val ctx = context.applicationContext
        appContext = ctx
        val cfg = AutoClickPrefs.getAutoClickConfig(ctx)
        val summary = cfg.formatWaitSummary()
        when (status.playState) {
            EnginePlayState.PLAYING -> {
                val safeIdx = status.activeStepIndex.coerceIn(0, (cfg.steps.size - 1).coerceAtLeast(0))
                updateStatus(
                    status.copy(
                        totalCycles = cfg.repeatCount,
                        activeStepIndex = if (cfg.steps.isEmpty()) -1 else safeIdx,
                        activeStepLabel = if (cfg.steps.isEmpty()) "Ready" else stepLabelFor(cfg, safeIdx)
                    )
                )
            }
            EnginePlayState.PAUSED -> {
                val safeIdx = if (cfg.steps.isEmpty()) 0 else pausedAtStepIndex.coerceIn(0, cfg.steps.lastIndex)
                pausedAtStepIndex = safeIdx
                val lbl = if (cfg.steps.isEmpty()) "Ready" else stepLabelFor(cfg, safeIdx)
                updateStatus(
                    status.copy(
                        totalCycles = cfg.repeatCount,
                        activeStepIndex = if (cfg.steps.isEmpty()) -1 else safeIdx,
                        activeStepLabel = lbl,
                        lastMessage = "Synced · $summary"
                    )
                )
            }
            EnginePlayState.STOPPED -> {
                pausedAtStepIndex = 0
                updateStatus(
                    EngineStatus(
                        playState = EnginePlayState.STOPPED,
                        currentCycle = 0,
                        totalCycles = cfg.repeatCount,
                        activeStepIndex = -1,
                        activeStepLabel = "Ready",
                        lastMessage = "Synced · $summary"
                    )
                )
            }
        }
        return cfg
    }

    private fun runStepAt(index: Int, token: Long) {
        if (token != scheduledToken || status.playState != EnginePlayState.PLAYING) return
        val ctx = appContext ?: return
        val service = RichPasteAccessibilityService.instance
        if (service == null) {
            stop("Accessibility Service disconnected")
            return
        }
        val cfg = AutoClickPrefs.getAutoClickConfig(ctx)
        if (index >= cfg.steps.size) {
            advanceCycleOrFinish(cfg, token)
            return
        }

        val step = cfg.steps[index]
        val stepLabel = stepLabelFor(cfg, index)
        updateStatus(status.copy(activeStepIndex = index, activeStepLabel = stepLabel, totalCycles = cfg.repeatCount))

        when (step.type) {
            FlowStepType.CLICK -> {
                service.dispatchTapAt(step.x, step.y) { ok ->
                    if (!ok && !service.hasGestureCapability()) {
                        stop("Toggle Accessibility OFF then ON to allow $stepLabel")
                    } else {
                        scheduleNext(index + 1, 60L, token)
                    }
                }
            }
            FlowStepType.WAIT -> {
                val waitMs = step.delay.toMillis().coerceAtLeast(30L)
                scheduleNext(index + 1, waitMs, token)
            }
            FlowStepType.PASTE -> {
                PasteController.performPasteAsync(ctx, bypassCooldown = true) { res ->
                    if (token != scheduledToken || status.playState != EnginePlayState.PLAYING) return@performPasteAsync
                    val msg = when (res) {
                        is PasteResult.Success -> "Pasted"
                        is PasteResult.Failure -> res.reason
                    }
                    updateStatus(status.copy(lastMessage = msg))
                    scheduleNext(index + 1, 60L, token)
                }
            }
        }
    }

    private fun scheduleNext(nextIndex: Int, delayMs: Long, token: Long) {
        if (token != scheduledToken || status.playState != EnginePlayState.PLAYING) return
        if (delayMs <= 0L) {
            mainHandler.post { runStepAt(nextIndex, token) }
        } else {
            mainHandler.postDelayed({ runStepAt(nextIndex, token) }, delayMs)
        }
    }

    private fun advanceCycleOrFinish(cfg: AutoClickConfig, token: Long) {
        val done = status.currentCycle
        if (cfg.repeatCount > 0 && done >= cfg.repeatCount) {
            stop("Completed $done cycle(s)")
            return
        }
        updateStatus(status.copy(currentCycle = done + 1, activeStepIndex = 0, lastMessage = "Cycle ${done + 1}"))
        runStepAt(0, token)
    }

    private fun stepLabelFor(cfg: AutoClickConfig, index: Int): String {
        val step = cfg.steps.getOrNull(index) ?: return "Step"
        return when (step.type) {
            FlowStepType.CLICK -> {
                val clickOrd = cfg.steps.take(index + 1).count { it.type == FlowStepType.CLICK }
                "Click $clickOrd"
            }
            FlowStepType.WAIT -> "Wait ${step.delay.formatShort()}"
            FlowStepType.PASTE -> "Paste"
        }
    }

    private fun updateStatus(next: EngineStatus) {
        status = next
        if (Looper.myLooper() == Looper.getMainLooper()) {
            listeners.forEach { it(next) }
        } else {
            mainHandler.post { listeners.forEach { it(next) } }
        }
    }
}
