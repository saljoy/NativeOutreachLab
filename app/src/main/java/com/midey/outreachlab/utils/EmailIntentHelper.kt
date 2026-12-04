package com.midey.outreachlab.utils

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper

object EmailIntentHelper {

    fun launchMailto(
        context: Context,
        to: String,
        subject: String = "",
        body: String = "",
        bcc: String = ""
    ): Boolean {
        val uriString = TemplateEngine.buildMailto(to = to, subject = subject, body = body, bcc = bcc)
        val intent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse(uriString)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun copyPlainText(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun copyRichHtmlToClipboard(context: Context, flattenedHtml: String) {
        val plain = TemplateEngine.htmlToPlainText(flattenedHtml)
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newHtmlText("Outreach Email", plain, flattenedHtml))
    }

    fun copyHtmlAndLaunchMailto(
        context: Context,
        to: String,
        subject: String,
        flattenedHtml: String,
        bcc: String = "",
        onMissingClient: () -> Unit = {}
    ) {
        copyRichHtmlToClipboard(context, flattenedHtml)
        Handler(Looper.getMainLooper()).postDelayed({
            val ok = launchMailto(context = context, to = to, subject = subject, body = "", bcc = bcc)
            if (!ok) onMissingClient()
        }, 300L)
    }

    fun openGoogleSearch(context: Context, query: String): Boolean {
        val encoded = Uri.encode(query.trim())
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
