package com.midey.outreachlab.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import com.midey.outreachlab.data.AutoClickPrefs
import com.midey.outreachlab.overlay.FloatingButtonService

class RichPasteAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        if (FloatingButtonService.isRunning && !AutoClickPrefs.isAlwaysShowOverlay(this)) {
            GmailDetection.evaluateWindows(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Avoid synchronous Binder window scans during keyboard/editing when no overlay needs Gmail auto-hide
        if (!FloatingButtonService.isRunning || AutoClickPrefs.isAlwaysShowOverlay(this)) {
            return
        }
        val pkg = event?.packageName?.toString()
        val evType = event?.eventType ?: 0
        if (pkg == packageName &&
            (evType == AccessibilityEvent.TYPE_VIEW_FOCUSED || evType == AccessibilityEvent.TYPE_VIEW_CLICKED)
        ) {
            return
        }
        GmailDetection.evaluateWindows(this, pkg)
    }

    override fun onInterrupt() {
        AutoClickEngine.stop()
    }

    override fun onDestroy() {
        AutoClickEngine.stop()
        if (instance === this) {
            instance = null
        }
        GmailDetection.setGmailActive(false)
        super.onDestroy()
    }

    fun hasGestureCapability(): Boolean {
        val caps = serviceInfo?.capabilities ?: return false
        return (caps and AccessibilityServiceInfo.CAPABILITY_CAN_PERFORM_GESTURES) != 0
    }

    fun dispatchTapAt(x: Float, y: Float, onFinished: ((Boolean) -> Unit)? = null): Boolean {
        return dispatchTimedTouch(x, y, durationMs = 55L, onFinished = onFinished)
    }

    fun dispatchLongPressAt(x: Float, y: Float, onFinished: ((Boolean) -> Unit)? = null): Boolean {
        return dispatchTimedTouch(x, y, durationMs = 600L, onFinished = onFinished)
    }

    private fun dispatchTimedTouch(
        x: Float,
        y: Float,
        durationMs: Long,
        onFinished: ((Boolean) -> Unit)?
    ): Boolean {
        if (!hasGestureCapability()) {
            onFinished?.invoke(false)
            return false
        }
        val safeX = x.coerceAtLeast(1f)
        val safeY = y.coerceAtLeast(1f)
        val path = Path().apply { moveTo(safeX, safeY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, durationMs)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val launched = runCatching {
            dispatchGesture(
                gesture,
                object : GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        onFinished?.invoke(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        onFinished?.invoke(false)
                    }
                },
                null
            )
        }.getOrDefault(false)
        if (!launched) {
            onFinished?.invoke(false)
        }
        return launched
    }

    companion object {
        @Volatile
        var instance: RichPasteAccessibilityService? = null
            private set

        fun isEnabled(): Boolean = instance != null
    }
}
