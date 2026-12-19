package com.midey.outreachlab.utils

import android.content.Context
import android.content.ContentValues
import android.os.Environment
import android.provider.MediaStore
import android.os.Build
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CrashReport(
    val timestamp: Long,
    val summary: String,
    val stackTrace: String,
    val consecutiveStartupCrashes: Int
)

object CrashRecoveryManager {
    private const val PREFS_NAME = "outreach_crash_recovery"
    private const val KEY_LAST_TS = "last_crash_ts"
    private const val KEY_LAST_SUMMARY = "last_crash_summary"
    private const val KEY_LAST_STACK = "last_crash_stack"
    private const val KEY_STARTUP_STREAK = "startup_crash_streak"
    private const val KEY_APP_BOOT_TS = "app_boot_ts"

    private fun writeCrashDiagnostic(context: Context, now: Long, summary: String, stackTrace: String) {
        val reportName = "OutreachLab_crash_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))}.txt"
        val packageInfo = runCatching { context.packageManager.getPackageInfo(context.packageName, 0) }.getOrNull()
        val report = buildString {
            appendLine("NativeOutreachLab automatic crash diagnostics")
            appendLine("Timestamp: ${formatTimestamp(now)}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
            appendLine("App: ${packageInfo?.versionName ?: "unknown"} (${packageInfo?.longVersionCode ?: 0})")
            appendLine()
            appendLine(summary)
            appendLine()
            appendLine(stackTrace)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, reportName)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            uri?.let {
                context.contentResolver.openOutputStream(it)?.use { out ->
                    out.write(report.toByteArray(Charsets.UTF_8))
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                context.contentResolver.update(it, values, null, null)
            }
        } else {
            runCatching {
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloads.exists()) downloads.mkdirs()
                java.io.File(downloads, reportName).writeText(report)
            }
        }
    }

    fun install(context: Context) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putLong(KEY_APP_BOOT_TS, System.currentTimeMillis()).apply()

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                val now = System.currentTimeMillis()
                val bootTs = prefs.getLong(KEY_APP_BOOT_TS, now)
                val isStartupCrash = (now - bootTs) < 15_000L
                val prevStreak = prefs.getInt(KEY_STARTUP_STREAK, 0)
                val newStreak = if (isStartupCrash) prevStreak + 1 else 1
                val header = "${throwable::class.java.simpleName}: ${throwable.message ?: "Unknown error"} (thread=${thread.name}, Android ${Build.VERSION.RELEASE})"
                prefs.edit()
                    .putLong(KEY_LAST_TS, now)
                    .putString(KEY_LAST_SUMMARY, header)
                    .putString(KEY_LAST_STACK, sw.toString().take(12_000))
                    .putInt(KEY_STARTUP_STREAK, newStreak)
                    .commit()
                writeCrashDiagnostic(context = appCtx, now = now, summary = header, stackTrace = sw.toString())
            }
            previousHandler?.uncaughtException(thread, throwable)
        }
    }

    fun markHealthyStartup(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_STARTUP_STREAK, 0).apply()
    }

    fun getLastCrashReport(context: Context): CrashReport? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ts = prefs.getLong(KEY_LAST_TS, 0L)
        if (ts == 0L) return null
        return CrashReport(
            timestamp = ts,
            summary = prefs.getString(KEY_LAST_SUMMARY, "Unexpected error") ?: "Unexpected error",
            stackTrace = prefs.getString(KEY_LAST_STACK, "") ?: "",
            consecutiveStartupCrashes = prefs.getInt(KEY_STARTUP_STREAK, 0)
        )
    }

    fun shouldEnterRecoveryMode(context: Context): Boolean {
        val report = getLastCrashReport(context) ?: return false
        return report.consecutiveStartupCrashes >= 2
    }

    fun clearCrashLogs(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }

    fun formatTimestamp(ts: Long): String =
        SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(Date(ts))
}
