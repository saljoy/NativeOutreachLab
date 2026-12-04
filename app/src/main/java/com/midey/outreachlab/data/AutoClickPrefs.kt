package com.midey.outreachlab.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.SharedPreferences
import com.midey.outreachlab.utils.TemplateEngine
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

object AutoClickPrefs {

    private const val PREFS_NAME = "outreach_autoclick_prefs"
    private const val KEY_SERVICE_ENABLED = "service_enabled"
    private const val KEY_ALWAYS_SHOW_OVERLAY = "always_show_overlay"
    private const val KEY_PREFER_LIVE_CLIPBOARD = "prefer_live_clipboard"
    private const val KEY_CUSTOM_FALLBACK_HTML = "custom_fallback_html"
    private const val KEY_OVERLAY_X = "overlay_x"
    private const val KEY_OVERLAY_Y = "overlay_y"
    private const val KEY_AUTOCLICK_CONFIG_JSON = "autoclick_config_json"

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isServiceEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SERVICE_ENABLED, false)

    fun setServiceEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SERVICE_ENABLED, enabled).apply()
    }

    fun isAlwaysShowOverlay(context: Context): Boolean = prefs(context).getBoolean(KEY_ALWAYS_SHOW_OVERLAY, true)

    fun setAlwaysShowOverlay(context: Context, alwaysShow: Boolean) {
        prefs(context).edit().putBoolean(KEY_ALWAYS_SHOW_OVERLAY, alwaysShow).apply()
    }

    fun isPreferLiveClipboard(context: Context): Boolean = prefs(context).getBoolean(KEY_PREFER_LIVE_CLIPBOARD, true)

    fun setPreferLiveClipboard(context: Context, prefer: Boolean) {
        prefs(context).edit().putBoolean(KEY_PREFER_LIVE_CLIPBOARD, prefer).apply()
    }

    fun getFallbackHtml(context: Context): String {
        val raw = prefs(context).getString(KEY_CUSTOM_FALLBACK_HTML, "").orEmpty()
        if (raw.isNotBlank()) return raw
        return """<p style="font-family:Arial,sans-serif;font-size:14px;color:#222222;">Hi,</p><p style="font-family:Arial,sans-serif;font-size:14px;color:#222222;">Wanted to follow up on my previous note.</p>"""
    }

    fun setFallbackHtml(context: Context, html: String) {
        prefs(context).edit().putString(KEY_CUSTOM_FALLBACK_HTML, html).apply()
    }

    fun copyFallbackHtmlToClipboard(context: Context): Boolean {
        val html = getFallbackHtml(context).trim()
        if (html.isEmpty()) return false
        val plain = TemplateEngine.htmlToPlainText(html).ifBlank { html }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return false
        cm.setPrimaryClip(ClipData.newHtmlText("Outreach Lab Rich Paste", plain, html))
        return true
    }

    fun getOverlayPosition(context: Context, defaultX: Int, defaultY: Int): Pair<Int, Int> {
        val p = prefs(context)
        return if (p.contains(KEY_OVERLAY_X) && p.contains(KEY_OVERLAY_Y)) {
            p.getInt(KEY_OVERLAY_X, defaultX) to p.getInt(KEY_OVERLAY_Y, defaultY)
        } else {
            defaultX to defaultY
        }
    }

    fun saveOverlayPosition(context: Context, x: Int, y: Int) {
        prefs(context).edit().putInt(KEY_OVERLAY_X, x).putInt(KEY_OVERLAY_Y, y).apply()
    }

    fun resetOverlayPosition(context: Context) {
        prefs(context).edit().remove(KEY_OVERLAY_X).remove(KEY_OVERLAY_Y).apply()
    }

    fun getAutoClickConfig(context: Context): AutoClickConfig {
        val raw = prefs(context).getString(KEY_AUTOCLICK_CONFIG_JSON, "").orEmpty()
        return deserializeAutoClickConfig(raw)
    }

    fun saveAutoClickConfig(context: Context, config: AutoClickConfig) {
        prefs(context).edit().putString(KEY_AUTOCLICK_CONFIG_JSON, serializeAutoClickConfig(config)).commit()
    }

    fun updateAndCommitStepDelay(context: Context, stepId: String, delay: DelaySpec): AutoClickConfig {
        val updated = getAutoClickConfig(context).withUpdatedStepDelay(stepId, delay)
        saveAutoClickConfig(context, updated)
        return updated
    }

    fun serializeAutoClickConfig(c: AutoClickConfig): String {
        val stepsArr = JSONArray()
        for (s in c.steps) {
            stepsArr.put(JSONObject().apply {
                put("id", s.id)
                put("type", s.type.name)
                put("x", s.x.toDouble())
                put("y", s.y.toDouble())
                put("delayAmount", s.delay.amount)
                put("delayUnit", s.delay.unit.name)
            })
        }
        return JSONObject().apply {
            put("steps", stepsArr)
            put("repeatCount", c.repeatCount)
            put("buttonSizeDp", c.buttonSizeDp)
            put("buttonOpacityPercent", c.buttonOpacityPercent)
            put("buttonColor", c.buttonColor.name)
            put("autoClickerBarEnabled", c.autoClickerBarEnabled)
            put("barCollapsed", c.barCollapsed)
        }.toString()
    }

    fun deserializeAutoClickConfig(raw: String): AutoClickConfig {
        if (raw.isBlank()) return AutoClickConfig()
        return runCatching {
            val o = JSONObject(raw)
            val stepsArr = o.optJSONArray("steps")
            val parsedSteps = if (stepsArr != null) {
                buildList {
                    for (i in 0 until stepsArr.length()) {
                        val so = stepsArr.optJSONObject(i) ?: continue
                        add(
                            FlowStepItem(
                                id = so.optString("id").ifBlank { UUID.randomUUID().toString() },
                                type = FlowStepType.fromName(so.optString("type")),
                                x = so.optDouble("x", 540.0).toFloat(),
                                y = so.optDouble("y", 900.0).toFloat(),
                                delay = DelaySpec(
                                    amount = so.optLong("delayAmount", 800L).coerceAtLeast(0L),
                                    unit = DelayUnit.fromName(so.optString("delayUnit"))
                                )
                            )
                        )
                    }
                }
            } else {
                AutoClickConfig.defaultSteps()
            }
            AutoClickConfig(
                steps = parsedSteps.ifEmpty { AutoClickConfig.defaultSteps() },
                repeatCount = o.optInt("repeatCount", 5).coerceAtLeast(0),
                buttonSizeDp = o.optInt("buttonSizeDp", 52).coerceIn(40, 76),
                buttonOpacityPercent = o.optInt("buttonOpacityPercent", 95).coerceIn(30, 100),
                buttonColor = OverlayPresetColor.fromName(o.optString("buttonColor")),
                autoClickerBarEnabled = o.optBoolean("autoClickerBarEnabled", true),
                barCollapsed = o.optBoolean("barCollapsed", false)
            )
        }.getOrDefault(AutoClickConfig())
    }
}
