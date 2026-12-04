package com.midey.outreachlab.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityWindowInfo
import java.util.concurrent.CopyOnWriteArraySet

object GmailDetection {

    const val GMAIL_PACKAGE = "com.google.android.gm"

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }
    private val listeners = CopyOnWriteArraySet<(Boolean) -> Unit>()

    @Volatile
    var isGmailActive: Boolean = false
        private set

    fun addListener(listener: (Boolean) -> Unit) {
        listeners.add(listener)
        mainHandler.post { listener(isGmailActive) }
    }

    fun removeListener(listener: (Boolean) -> Unit) {
        listeners.remove(listener)
    }

    fun evaluateWindows(service: AccessibilityService, eventPackage: String? = null) {
        val windowList = runCatching {
            service.windows?.map { w ->
                val pkg = runCatching { w.root?.packageName?.toString() }.getOrNull()
                WindowSnapshot(
                    type = w.type,
                    isActive = w.isActive || w.isFocused,
                    packageName = pkg
                )
            } ?: emptyList()
        }.getOrDefault(emptyList())

        val rootPkg = runCatching { service.rootInActiveWindow?.packageName?.toString() }.getOrNull()
        val next = resolveGmailActive(
            windows = windowList,
            activeRootPkg = rootPkg,
            eventPackage = eventPackage,
            ownPkg = service.packageName,
            previouslyActive = isGmailActive
        )
        setGmailActive(next)
    }

    fun setGmailActive(active: Boolean) {
        if (isGmailActive != active) {
            isGmailActive = active
            mainHandler.post {
                listeners.forEach { it(active) }
            }
        }
    }

    data class WindowSnapshot(
        val type: Int,
        val isActive: Boolean,
        val packageName: String?
    )

    fun resolveGmailActive(
        windows: List<WindowSnapshot>,
        activeRootPkg: String?,
        eventPackage: String?,
        ownPkg: String,
        previouslyActive: Boolean
    ): Boolean {
        val appWindows = windows.filter {
            it.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                !it.packageName.isNullOrBlank() &&
                it.packageName != ownPkg
        }

        val focusedApp = appWindows.firstOrNull { it.isActive }
        if (focusedApp != null) {
            return focusedApp.packageName == GMAIL_PACKAGE
        }

        if (appWindows.any { it.packageName == GMAIL_PACKAGE }) {
            val otherActive = windows.any {
                it.type == AccessibilityWindowInfo.TYPE_APPLICATION &&
                    it.isActive &&
                    it.packageName != ownPkg &&
                    it.packageName != GMAIL_PACKAGE
            }
            if (!otherActive) return true
        }

        if (!activeRootPkg.isNullOrBlank()) {
            if (activeRootPkg == GMAIL_PACKAGE) return true
            if (activeRootPkg == ownPkg) return previouslyActive
            return false
        }

        if (!eventPackage.isNullOrBlank()) {
            if (eventPackage == GMAIL_PACKAGE) return true
            if (eventPackage == ownPkg) return previouslyActive
            if (isTransientSystemPackage(eventPackage)) return previouslyActive
            return false
        }

        return false
    }

    private fun isTransientSystemPackage(pkg: String): Boolean {
        return pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("gboard", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true)
    }
}
