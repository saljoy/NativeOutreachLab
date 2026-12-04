package com.midey.outreachlab.accessibility

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import com.midey.outreachlab.data.AutoClickPrefs
import java.util.Locale

sealed class PasteResult {
    data object Success : PasteResult()
    data class Failure(val reason: String) : PasteResult()
}

object PasteController {

    private const val COOLDOWN_MS = 350L
    private const val MAX_DEPTH = 32
    private const val MAX_NODES = 96
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    @Volatile
    private var lastPasteAttemptMs = 0L

    fun performPasteAsync(
        context: Context,
        bypassCooldown: Boolean = false,
        onComplete: (PasteResult) -> Unit
    ) {
        val (immediateResult, fallbackCoords) = attemptImmediateAccessibilityPaste(context, bypassCooldown)
        if (immediateResult is PasteResult.Success) {
            onComplete(immediateResult)
            return
        }

        val service = RichPasteAccessibilityService.instance
        if (service == null || fallbackCoords == null || !service.hasGestureCapability()) {
            onComplete(immediateResult)
            return
        }

        if (tryClickPastePopup(service)) {
            onComplete(PasteResult.Success)
            return
        }

        val launched = service.dispatchLongPressAt(fallbackCoords.first, fallbackCoords.second) { completed ->
            if (!completed) {
                onComplete(immediateResult)
                return@dispatchLongPressAt
            }
            mainHandler.postDelayed({
                if (tryClickPastePopup(service)) {
                    onComplete(PasteResult.Success)
                } else {
                    mainHandler.postDelayed({
                        if (tryClickPastePopup(service)) {
                            onComplete(PasteResult.Success)
                        } else {
                            onComplete(immediateResult)
                        }
                    }, 300L)
                }
            }, 340L)
        }
        if (!launched) {
            onComplete(immediateResult)
        }
    }

    private fun attemptImmediateAccessibilityPaste(
        context: Context,
        bypassCooldown: Boolean
    ): Pair<PasteResult, Pair<Float, Float>?> {
        val now = SystemClock.elapsedRealtime()
        if (!bypassCooldown && now - lastPasteAttemptMs < COOLDOWN_MS) {
            return PasteResult.Failure("Hold on… preventing duplicate paste") to null
        }
        lastPasteAttemptMs = now

        val service = RichPasteAccessibilityService.instance
            ?: return PasteResult.Failure("Enable Outreach Lab Accessibility Service in Settings first") to null

        if (!AutoClickPrefs.isPreferLiveClipboard(context)) {
            AutoClickPrefs.copyFallbackHtmlToClipboard(context)
        }

        val ownPkg = service.packageName
        val candidateRoots = collectActiveApplicationRoots(service, ownPkg)

        val globalFocus = runCatching { service.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }.getOrNull()
        val focused = if (globalFocus != null && globalFocus.packageName?.toString() != ownPkg) {
            globalFocus
        } else {
            candidateRoots.firstNotNullOfOrNull { findFocusedOrEditableNode(it) }
        }

        var anchorCoords: Pair<Float, Float>? = null

        if (focused != null) {
            val viewId = focused.viewIdResourceName
            val desc = focused.contentDescription?.toString()
            val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) focused.hintText?.toString() else null
            if (!focused.isEditable && isNonEditableSendButton(viewId, desc, hint)) {
                return PasteResult.Failure("Tap inside an editable text field or email body first") to null
            }

            val targets = buildTargetCandidates(focused)
            for (node in targets) {
                if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                    return PasteResult.Success to null
                }
            }
            anchorCoords = extractSafeAnchorPoint(targets.firstOrNull() ?: focused)
        }

        for (root in candidateRoots) {
            val bodyNodes = mutableListOf<AccessibilityNodeInfo>()
            collectEditableOrWebViewNodes(root, bodyNodes, depth = 0)
            val prioritized = bodyNodes
                .filterNot { node ->
                    val h = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) node.hintText?.toString() else null
                    isDisallowedHeaderOrSendNode(node.viewIdResourceName, h, node.contentDescription?.toString(), node.isMultiLine, node.isEditable)
                }
                .sortedByDescending { scorePasteCandidate(it) }

            for (node in prioritized) {
                if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                    return PasteResult.Success to null
                }
            }
            if (anchorCoords == null) {
                prioritized.firstOrNull()?.let { anchorCoords = extractSafeAnchorPoint(it) }
            }
        }

        if (anchorCoords == null) {
            val cfg = AutoClickPrefs.getAutoClickConfig(context)
            val firstClick = cfg.firstClickCoordsOrNull()
            if (firstClick != null && firstClick.first > 0f && firstClick.second > 0f) {
                anchorCoords = firstClick
            }
        }

        return PasteResult.Failure("Tap inside the text box so the cursor blinks, or add a Click step") to anchorCoords
    }

    private fun extractSafeAnchorPoint(node: AccessibilityNodeInfo): Pair<Float, Float>? {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.width() <= 10 || rect.height() <= 10) return null
        val x = (rect.left + (rect.width() * 0.35f)).coerceIn(rect.left + 12f, rect.right - 12f)
        val y = (rect.top + minOf(rect.height() * 0.3f, 120f)).coerceIn(rect.top + 12f, rect.bottom - 12f)
        return x to y
    }

    private fun tryClickPastePopup(service: RichPasteAccessibilityService): Boolean {
        val ownPkg = service.packageName
        val allRoots = mutableListOf<AccessibilityNodeInfo>()
        runCatching { service.windows }.getOrNull().orEmpty()
            .mapNotNull { runCatching { it.root }.getOrNull() }
            .filter { it.packageName?.toString() != ownPkg }
            .forEach { allRoots.add(it) }
        runCatching { service.rootInActiveWindow }.getOrNull()
            ?.takeIf { it.packageName?.toString() != ownPkg }
            ?.let { if (!allRoots.contains(it)) allRoots.add(0, it) }

        for (root in allRoots) {
            val pasteBtn = findPasteMenuNode(root, depth = 0) ?: continue
            if (pasteBtn.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
            val r = Rect()
            pasteBtn.getBoundsInScreen(r)
            if (r.width() > 4 && r.height() > 4) {
                service.dispatchTapAt(r.exactCenterX(), r.exactCenterY())
                return true
            }
        }
        return false
    }

    private fun findPasteMenuNode(node: AccessibilityNodeInfo?, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 14) return null
        val txt = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        if ((txt.equals("Paste", ignoreCase = true) || desc.equals("Paste", ignoreCase = true)) &&
            !node.isEditable &&
            (node.isClickable || node.parent?.isClickable == true)
        ) {
            return if (node.isClickable) node else node.parent
        }
        for (i in 0 until node.childCount) {
            val found = findPasteMenuNode(node.getChild(i), depth + 1)
            if (found != null) return found
        }
        return null
    }

    private fun collectActiveApplicationRoots(
        service: RichPasteAccessibilityService,
        ownPkg: String
    ): List<AccessibilityNodeInfo> {
        val list = mutableListOf<AccessibilityNodeInfo>()
        val windows = runCatching { service.windows }.getOrNull().orEmpty()
        windows
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .sortedByDescending { if (it.isActive || it.isFocused) 1 else 0 }
            .mapNotNull { runCatching { it.root }.getOrNull() }
            .filter { it.packageName?.toString() != ownPkg }
            .forEach { list.add(it) }

        val activeRoot = runCatching { service.rootInActiveWindow }.getOrNull()
        if (activeRoot != null && activeRoot.packageName?.toString() != ownPkg && list.none { it == activeRoot }) {
            list.add(0, activeRoot)
        }
        return list
    }

    private fun findFocusedOrEditableNode(node: AccessibilityNodeInfo?, depth: Int = 0): AccessibilityNodeInfo? {
        if (node == null || depth > MAX_DEPTH) return null
        if (node.isFocused && (node.isEditable || supportsActionPaste(node) || isWebView(node))) {
            return node
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val match = findFocusedOrEditableNode(child, depth + 1)
            if (match != null) return match
        }
        return null
    }

    private fun buildTargetCandidates(focused: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val candidates = mutableListOf<AccessibilityNodeInfo>()
        collectEditableOrWebViewNodes(focused, candidates, depth = 0)
        if (!candidates.contains(focused)) {
            candidates.add(focused)
        }
        return candidates.sortedByDescending { scorePasteCandidate(it) }
    }

    private fun scorePasteCandidate(node: AccessibilityNodeInfo): Int {
        var score = 0
        if (supportsActionPaste(node)) score += 8
        if (node.isFocused) score += 4
        if (node.isEditable) score += 3
        if (node.isMultiLine) score += 2
        if (isWebView(node)) score += 1
        return score
    }

    private fun collectEditableOrWebViewNodes(
        node: AccessibilityNodeInfo?,
        out: MutableList<AccessibilityNodeInfo>,
        depth: Int
    ) {
        if (node == null || depth > MAX_DEPTH || out.size >= MAX_NODES) return
        for (i in 0 until node.childCount) {
            collectEditableOrWebViewNodes(node.getChild(i), out, depth + 1)
        }
        if ((supportsActionPaste(node) || node.isEditable || isWebView(node)) &&
            !isNonEditableSendButton(node.viewIdResourceName, node.contentDescription?.toString(), null)
        ) {
            out.add(node)
        }
    }

    private fun supportsActionPaste(node: AccessibilityNodeInfo): Boolean =
        node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_PASTE }

    private fun isWebView(node: AccessibilityNodeInfo): Boolean =
        node.className?.toString()?.contains("WebView", ignoreCase = true) == true

    fun isNonEditableSendButton(viewId: String?, desc: String?, hint: String?): Boolean {
        val combined = listOfNotNull(viewId, desc, hint).joinToString(" ").lowercase(Locale.ROOT)
        return combined.contains("send") && !combined.contains("body")
    }

    fun isDisallowedHeaderOrSendNode(
        viewId: String?,
        hint: String?,
        desc: String?,
        isMultiLine: Boolean,
        isEditable: Boolean
    ): Boolean {
        val combined = listOfNotNull(viewId, hint, desc)
            .joinToString(" ")
            .lowercase(Locale.ROOT)
        if (!isEditable && combined.contains("send")) return true
        if (combined.contains("subject") && !isMultiLine) return true
        val addressTokens = listOf("to_content", "cc_content", "bcc_content", "add recipients", "recipients")
        return addressTokens.any { combined.contains(it) }
    }
}
