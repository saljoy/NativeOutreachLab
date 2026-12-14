package com.midey.outreachlab.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.midey.outreachlab.data.ThemeMode

@Immutable
data class GlowPalette(
    val isDark: Boolean,
    val bgApp: Color,
    val surface1: Color,
    val surface2: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val borderStrong: Color,
    val sky: Color,
    val amber: Color,
    val success: Color,
    val error: Color
)

val LocalGlowPalette = staticCompositionLocalOf {
    GlowPalette(
        isDark = false,
        bgApp = LightBgApp,
        surface1 = LightSurface1,
        surface2 = LightSurface2,
        textPrimary = LightTextPrimary,
        textMuted = LightTextMuted,
        borderSubtle = LightBorderSubtle,
        borderStrong = LightBorderStrong,
        sky = ACCENT_PRESETS[0].primaryLight,
        amber = ACCENT_PRESETS[0].actionLight,
        success = EmeraldSuccess,
        error = RoseError
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val OutreachTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.15).sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
)

private val OutreachShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

fun resolveDarkTheme(themeMode: ThemeMode, systemInDarkTheme: Boolean): Boolean = when (themeMode) {
    ThemeMode.SYSTEM -> systemInDarkTheme
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun OutreachLabTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    materialYouEnabled: Boolean = false,
    presetIndex: Int = 0,
    customPrimaryHex: String = "",
    customActionHex: String = "",
    content: @Composable () -> Unit
) {
    val darkTheme = resolveDarkTheme(themeMode, isSystemInDarkTheme())
    val useDynamic = materialYouEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val context = LocalContext.current

    val dynamicScheme = if (useDynamic) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else null

    val preset = ACCENT_PRESETS.getOrElse(presetIndex) { ACCENT_PRESETS[0] }
    val sky = parseHexColorOrNull(customPrimaryHex)
        ?: dynamicScheme?.primary
        ?: if (darkTheme) preset.primaryDark else preset.primaryLight
    val amber = parseHexColorOrNull(customActionHex)
        ?: dynamicScheme?.tertiary
        ?: if (darkTheme) preset.actionDark else preset.actionLight

    val palette = if (dynamicScheme != null) {
        GlowPalette(
            isDark = darkTheme,
            bgApp = dynamicScheme.background,
            surface1 = lerp(dynamicScheme.surface, dynamicScheme.surfaceVariant, 0.28f),
            surface2 = lerp(dynamicScheme.surfaceVariant, dynamicScheme.surface, 0.25f),
            textPrimary = dynamicScheme.onSurface,
            textMuted = dynamicScheme.onSurfaceVariant,
            borderSubtle = dynamicScheme.outlineVariant,
            borderStrong = dynamicScheme.outline,
            sky = sky,
            amber = amber,
            success = if (darkTheme) EmeraldSuccessDark else EmeraldSuccess,
            error = dynamicScheme.error
        )
    } else if (darkTheme) {
        GlowPalette(
            isDark = true,
            bgApp = DarkBgApp,
            surface1 = DarkSurface1,
            surface2 = DarkSurface2,
            textPrimary = DarkTextPrimary,
            textMuted = DarkTextMuted,
            borderSubtle = DarkBorderSubtle,
            borderStrong = DarkBorderStrong,
            sky = sky,
            amber = amber,
            success = EmeraldSuccessDark,
            error = RoseErrorDark
        )
    } else {
        GlowPalette(
            isDark = false,
            bgApp = LightBgApp,
            surface1 = LightSurface1,
            surface2 = LightSurface2,
            textPrimary = LightTextPrimary,
            textMuted = LightTextMuted,
            borderSubtle = LightBorderSubtle,
            borderStrong = LightBorderStrong,
            sky = sky,
            amber = amber,
            success = EmeraldSuccess,
            error = RoseError
        )
    }

    val colorScheme = if (dynamicScheme != null) {
        dynamicScheme.copy(
            primary = sky,
            onPrimary = sky.contrastTextColor(),
            secondary = amber,
            onSecondary = amber.contrastTextColor()
        )
    } else if (darkTheme) {
        darkColorScheme(
            primary = sky,
            onPrimary = sky.contrastTextColor(),
            secondary = amber,
            onSecondary = amber.contrastTextColor(),
            secondaryContainer = sky.copy(alpha = 0.22f),
            onSecondaryContainer = sky,
            background = DarkBgApp,
            onBackground = DarkTextPrimary,
            surface = DarkSurface1,
            onSurface = DarkTextPrimary,
            surfaceVariant = DarkSurface2,
            onSurfaceVariant = DarkTextMuted,
            outline = DarkBorderStrong,
            error = RoseErrorDark
        )
    } else {
        lightColorScheme(
            primary = sky,
            onPrimary = sky.contrastTextColor(),
            secondary = amber,
            onSecondary = amber.contrastTextColor(),
            secondaryContainer = sky.copy(alpha = 0.16f),
            onSecondaryContainer = sky,
            background = LightBgApp,
            onBackground = LightTextPrimary,
            surface = LightSurface1,
            onSurface = LightTextPrimary,
            surfaceVariant = LightSurface2,
            onSurfaceVariant = LightTextMuted,
            outline = LightBorderStrong,
            error = RoseError
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            runCatching {
                view.context.findActivity()?.window?.let { window ->
                    window.statusBarColor = palette.bgApp.toArgb()
                    window.navigationBarColor = palette.bgApp.toArgb()
                    val controller = WindowCompat.getInsetsController(window, view)
                    controller.isAppearanceLightStatusBars = !darkTheme
                    controller.isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    CompositionLocalProvider(LocalGlowPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OutreachTypography,
            shapes = OutreachShapes,
            content = content
        )
    }
}
