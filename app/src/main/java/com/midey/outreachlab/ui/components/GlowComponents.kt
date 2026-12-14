package com.midey.outreachlab.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.midey.outreachlab.data.AppToast
import com.midey.outreachlab.ui.theme.LocalGlowPalette
import com.midey.outreachlab.ui.theme.contrastTextColor
import kotlin.random.Random

@Composable
fun GlowProgressBar(
    progress: Float? = null,
    modifier: Modifier = Modifier,
    height: Dp = 4.dp,
    color: Color? = null,
    trackColor: Color? = null
) {
    val p = LocalGlowPalette.current
    val barColor = color ?: p.sky
    val bgColor = trackColor ?: p.surface2
    val shape = RoundedCornerShape(4.dp)

    if (progress != null) {
        val clamped = progress.coerceIn(0f, 1f)
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(bgColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(clamped)
                    .background(barColor)
            )
        }
    } else {
        val transition = rememberInfiniteTransition(label = "glow_progress")
        val shift by transition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "glow_progress_shift"
        )
        Canvas(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(shape)
                .background(bgColor)
        ) {
            val segW = size.width * 0.35f
            val startX = shift * size.width
            drawRect(
                color = barColor,
                topLeft = Offset(startX, 0f),
                size = Size(segW, size.height)
            )
        }
    }
}

@Composable
fun GlowSkeletonBox(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val p = LocalGlowPalette.current
    val transition = rememberInfiniteTransition(label = "glow_skeleton")
    val shift by transition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "glow_skeleton_shift"
    )
    val base = p.surface2
    val highlight = p.sky.copy(alpha = if (p.isDark) 0.16f else 0.10f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(shift * 420f - 180f, 0f),
                    end = Offset(shift * 420f + 180f, 120f)
                )
            )
    )
}

@Composable
fun GlowCard(
    modifier: Modifier = Modifier,
    glowColor: Color? = null,
    cornerRadius: Dp = 16.dp,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlowPalette.current
    val borderCol = glowColor?.copy(alpha = 0.20f) ?: p.borderSubtle
    val shadowModifier = if (glowColor != null) {
        Modifier.shadow(
            elevation = 4.dp,
            shape = RoundedCornerShape(cornerRadius),
            ambientColor = glowColor.copy(alpha = 0.22f),
            spotColor = glowColor.copy(alpha = 0.22f)
        )
    } else Modifier

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(shadowModifier)
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow)),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor ?: p.surface1,
        border = if (borderCol == Color.Transparent) null else BorderStroke(1.dp, borderCol)
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun MonoBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
    filled: Boolean = false
) {
    val bg = if (filled) color else color.copy(alpha = 0.13f)
    val fg = if (filled) color.contrastTextColor() else color
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .border(1.dp, color.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 3.dp)
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 10.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
fun FilterPillButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Color? = null
) {
    val p = LocalGlowPalette.current
    val activeCol = accent ?: p.sky
    val bg = if (selected) activeCol.copy(alpha = 0.16f) else p.surface2
    val border = if (selected) activeCol.copy(alpha = 0.45f) else Color.Transparent
    val fg = if (selected) activeCol else p.textMuted
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(bg)
            .then(if (border == Color.Transparent) Modifier else Modifier.border(1.dp, border, RoundedCornerShape(50)))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = fg,
            fontSize = 11.sp,
            fontFamily = FontFamily.SansSerif,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CollapsibleSubSection(
    title: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    badge: String? = null,
    accent: Color? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalGlowPalette.current
    val highlight = accent ?: p.sky
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = p.surface2,
        border = null,
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring(stiffness = Spring.StiffnessMediumLow))
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f).padding(end = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        color = p.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (!badge.isNullOrBlank()) {
                        MonoBadge(text = badge, color = highlight)
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = p.textMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                    content = content
                )
            }
        }
    }
}

@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color? = null,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    val p = LocalGlowPalette.current
    val haptic = LocalHapticFeedback.current
    val bg = color ?: p.amber
    Button(
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        enabled = enabled,
        modifier = modifier.defaultMinSize(minWidth = 1.dp, minHeight = 40.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = bg.contrastTextColor(),
            disabledContainerColor = p.surface2,
            disabledContentColor = p.textMuted
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 9.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun CompactButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color? = null
) {
    val p = LocalGlowPalette.current
    val bg = containerColor ?: p.sky
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
        shape = RoundedCornerShape(50),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = bg.contrastTextColor()
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
fun CompactOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    textColor: Color? = null,
    borderColor: Color? = null
) {
    val p = LocalGlowPalette.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.defaultMinSize(minWidth = 1.dp, minHeight = 36.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = p.surface2,
            contentColor = textColor ?: p.textPrimary
        ),
        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            fontSize = 11.sp,
            color = textColor ?: p.textPrimary,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun ConfettiOverlay(
    triggerKey: Int,
    onFinished: () -> Unit
) {
    if (triggerKey <= 0) return
    val particles = remember(triggerKey) {
        val colors = listOf(
            Color(0xFFF59E0B), Color(0xFF38BDF8), Color(0xFF10B981),
            Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFFF43F5E), Color(0xFFFBBF24)
        )
        List(90) {
            ConfettiParticle(
                xFrac = 0.5f + (Random.nextFloat() - 0.5f) * 0.45f,
                yFrac = 0.35f + (Random.nextFloat() - 0.5f) * 0.15f,
                vx = (Random.nextFloat() - 0.5f) * 750f,
                vy = -Random.nextFloat() * 900f - 250f,
                size = Random.nextFloat() * 14f + 10f,
                color = colors[Random.nextInt(colors.size)],
                rot = Random.nextFloat() * 360f,
                vRot = (Random.nextFloat() - 0.5f) * 380f
            )
        }
    }

    var startNs by remember(triggerKey) { mutableLongStateOf(0L) }
    var progressSec = 0f

    var frameTime by remember(triggerKey) { mutableLongStateOf(0L) }
    LaunchedEffect(triggerKey) {
        val start = withFrameNanos { it }
        startNs = start
        while (true) {
            val now = withFrameNanos { it }
            frameTime = now
            if ((now - start) > 2_800_000_000L) {
                onFinished()
                break
            }
        }
    }
    if (startNs > 0L && frameTime >= startNs) {
        progressSec = (frameTime - startNs) / 1_000_000_000f
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val t = progressSec
        val alpha = if (t > 1.8f) (1f - (t - 1.8f)).coerceIn(0f, 1f) else 1f
        val g = 1450f
        for (pt in particles) {
            val x = size.width * pt.xFrac + pt.vx * t * 0.9f
            val y = size.height * pt.yFrac + pt.vy * t + 0.5f * g * t * t
            val rot = pt.rot + pt.vRot * t
            rotate(rot, pivot = Offset(x, y)) {
                drawRect(
                    color = pt.color.copy(alpha = alpha),
                    topLeft = Offset(x - pt.size / 2f, y - pt.size * 0.3f),
                    size = Size(pt.size, pt.size * 0.6f)
                )
            }
        }
    }
}

private data class ConfettiParticle(
    val xFrac: Float,
    val yFrac: Float,
    val vx: Float,
    val vy: Float,
    val size: Float,
    val color: Color,
    val rot: Float,
    val vRot: Float
)

@Composable
fun ToastHostBanner(
    toast: AppToast?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val p = LocalGlowPalette.current
    AnimatedVisibility(
        visible = toast != null,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        toast?.let { t ->
            val accent = if (t.isError) p.error else p.sky
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = p.surface1,
                border = BorderStroke(1.dp, accent),
                shadowElevation = 10.dp,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clickable(onClick = onDismiss)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = t.message,
                        color = p.textPrimary,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
            }
        }
    }
}
