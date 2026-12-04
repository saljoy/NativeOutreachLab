package com.midey.outreachlab.utils

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object VictoryCardRenderer {

    fun getCurrentWeekRangeLabel(): String {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        val start = cal.time
        cal.add(Calendar.DAY_OF_YEAR, 6)
        val end = cal.time
        val fmt = SimpleDateFormat("MMM d", Locale.US)
        val yr = SimpleDateFormat("yyyy", Locale.US).format(end)
        return "${fmt.format(start)} – ${fmt.format(end)}, $yr"
    }

    fun getWeeklySendCount(events: List<Long>): Int {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        cal.set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val weekStart = cal.timeInMillis
        return events.count { it >= weekStart }
    }

    fun getMonthlySendCount(events: List<Long>): Int {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis
        return events.count { it >= monthStart }
    }

    fun renderVictoryBitmap(
        userName: String,
        weeklyCount: Int,
        lifetimeTotal: Int,
        darkCard: Boolean,
        primaryHex: Int,
        actionHex: Int
    ): Bitmap {
        val width = 1200
        val height = 630
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)

        val bg = if (darkCard) Color.parseColor("#0B0F17") else Color.parseColor("#F4F6FA")
        val cardBg = if (darkCard) Color.parseColor("#121824") else Color.parseColor("#FFFFFF")
        val borderCol = if (darkCard) Color.parseColor("#283347") else Color.parseColor("#CBD5E1")
        val fg = if (darkCard) Color.parseColor("#F1F5F9") else Color.parseColor("#161E2E")
        val muted = if (darkCard) Color.parseColor("#94A3B8") else Color.parseColor("#5B667A")

        c.drawColor(bg)

        // Subtle radial glow orbs
        val pGlow1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(180f, 120f, 420f, (primaryHex and 0x00FFFFFF) or 0x44000000, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawCircle(180f, 120f, 420f, pGlow1)

        val pGlow2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(1040f, 520f, 420f, (actionHex and 0x00FFFFFF) or 0x44000000, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        }
        c.drawCircle(1040f, 520f, 420f, pGlow2)

        // Card container
        val cardRect = RectF(44f, 40f, width - 44f, height - 40f)
        val pCard = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg }
        c.drawRoundRect(cardRect, 28f, 28f, pCard)
        val pBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = borderCol
        }
        c.drawRoundRect(cardRect, 28f, 28f, pBorder)

        // "M" monogram badge
        val badgeRect = RectF(88f, 80f, 152f, 144f)
        val pBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = actionHex }
        c.drawRoundRect(badgeRect, 16f, 16f, pBadge)
        val pM = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        c.drawText("M", badgeRect.centerX(), badgeRect.centerY() + 13f, pM)

        // Header title
        val pBrand = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText("MIDEY OUTREACH LAB · WEEKLY VICTORY", 174f, 108f, pBrand)

        val pWeek = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryHex
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        c.drawText(getCurrentWeekRangeLabel(), 174f, 140f, pWeek)

        val displayName = userName.trim().ifEmpty { "Champion" }
        val pName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText("$displayName's Weekly Sprint", 88f, 224f, pName)

        // Leads Engaged Box
        val metricRect = RectF(88f, 260f, 540f, 420f)
        val pMetricBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (darkCard) Color.parseColor("#182030") else Color.parseColor("#EFF2F7")
        }
        c.drawRoundRect(metricRect, 20f, 20f, pMetricBg)
        val pMetricStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2f
            color = primaryHex
        }
        c.drawRoundRect(metricRect, 20f, 20f, pMetricStroke)

        val pBigNum = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryHex
            textSize = 72f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText(weeklyCount.toString(), 120f, 355f, pBigNum)

        val pMetricLbl = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 24f
        }
        c.drawText("LEADS ENGAGED THIS WEEK", 120f, 395f, pMetricLbl)

        // Rank & Progress Box
        val tier = LifetimeTier.calculateTier(lifetimeTotal)
        val rankRect = RectF(572f, 260f, width - 88f, 420f)
        c.drawRoundRect(rankRect, 20f, 20f, pMetricBg)

        val pRankTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = actionHex
            textSize = 24f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        c.drawText("RANK LVL ${tier.level}", 604f, 306f, pRankTitle)

        val pTierName = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fg
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        c.drawText(tier.title, 604f, 350f, pTierName)

        // Progress Bar
        val barTrack = RectF(604f, 376f, width - 120f, 394f)
        val pTrack = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderCol }
        c.drawRoundRect(barTrack, 9f, 9f, pTrack)
        val fillRight = 604f + (barTrack.width() * tier.progress.coerceIn(0.03f, 1f))
        val barFill = RectF(604f, 376f, fillRight, 394f)
        val pFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(604f, 0f, barTrack.right, 0f, primaryHex, actionHex, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(barFill, 9f, 9f, pFill)

        // Footer
        val pFoot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 22f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
        c.drawText("Lifetime Total: ${tier.currentSends} sends · Next: ${tier.nextTitle} (${tier.remaining} left)", 88f, 520f, pFoot)

        val pDate = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = muted
            textSize = 20f
            textAlign = Paint.Align.RIGHT
        }
        c.drawText(SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date()), width - 88f, 520f, pDate)

        return bmp
    }

    fun writePng(bitmap: Bitmap, out: OutputStream) {
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        out.flush()
    }

    fun shareVictoryCard(
        context: Context,
        bitmap: Bitmap,
        summaryText: String
    ) {
        val file = File(context.cacheDir, "victory_card_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { writePng(bitmap, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, summaryText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Victory Card"))
    }
}
