package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AppSettings
import com.example.model.ThemeMode

val LocalExpressiveAnimations = compositionLocalOf { true }

private val SomniaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

private fun isSystemMotionReduced(context: Context): Boolean {
    return runCatching {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f
        )
        scale <= 0f
    }.getOrDefault(false)
}

@Composable
fun SomniaTheme(
    settings: AppSettings = AppSettings(),
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val currentLanguage = LocalConfiguration.current.locales[0]?.language ?: "en"
    val systemDark = isSystemInDarkTheme()
    val useDark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    val isAmoled = settings.themeMode == ThemeMode.AMOLED
    val accentColor = Color(settings.effectiveAccentArgb.toInt())
    val typography = remember(settings.appFont, currentLanguage) {
        buildSomniaTypography(settings.appFont, currentLanguage)
    }
    val reduceSystemMotion = remember(context) { isSystemMotionReduced(context) }
    val motionEnabled = settings.expressiveAnimations && !reduceSystemMotion

    val colorScheme = if (useDark) {
        buildDarkColorScheme(accent = accentColor, amoled = isAmoled)
    } else {
        buildLightColorScheme(accent = accentColor)
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !useDark
                    isAppearanceLightNavigationBars = !useDark
                }
            }
        }
    }

    CompositionLocalProvider(LocalExpressiveAnimations provides motionEnabled) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = SomniaShapes,
            content = content
        )
    }
}
