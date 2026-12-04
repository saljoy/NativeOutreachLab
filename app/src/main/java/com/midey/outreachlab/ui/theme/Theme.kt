package com.midey.outreachlab.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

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

@Composable
fun OutreachLabTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    presetIndex: Int = 0,
    customPrimaryHex: String = "",
    customActionHex: String = "",
    content: @Composable () -> Unit
) {
    val preset = ACCENT_PRESETS.getOrElse(presetIndex) { ACCENT_PRESETS[0] }
    val sky = parseHexColorOrNull(customPrimaryHex)
        ?: if (darkTheme) preset.primaryDark else preset.primaryLight
    val amber = parseHexColorOrNull(customActionHex)
        ?: if (darkTheme) preset.actionDark else preset.actionLight

    val palette = if (darkTheme) {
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

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = sky,
            onPrimary = sky.contrastTextColor(),
            secondary = amber,
            onSecondary = amber.contrastTextColor(),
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
            content = content
        )
    }
}
