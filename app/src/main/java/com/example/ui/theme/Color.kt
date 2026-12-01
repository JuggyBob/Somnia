package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

fun buildLightColorScheme(accent: Color): ColorScheme {
    val primary = darkenForLightPrimary(accent)
    val onPrimary = if (primary.luminance() > 0.42f) Color(0xFF10131C) else Color(0xFFFFFFFF)
    val primaryContainer = lerp(accent, Color(0xFFFFFFFF), 0.78f)
    val onPrimaryContainer = lerp(accent, Color(0xFF0A0D18), 0.65f)
    val secondary = lerp(primary, Color(0xFF5D667B), 0.45f)
    val secondaryContainer = lerp(accent, Color(0xFFF2F4FA), 0.82f)

    return lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = Color(0xFF1A1E2B),
        tertiary = lerp(accent, Color(0xFF7B9EB8), 0.45f),
        background = Color(0xFFF6F7FB),
        onBackground = Color(0xFF141824),
        surface = Color(0xFFF6F7FB),
        onSurface = Color(0xFF141824),
        surfaceVariant = Color(0xFFE9ECF5),
        onSurfaceVariant = Color(0xFF474E63),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFF0F2F9),
        surfaceContainer = Color(0xFFEAEDF6),
        surfaceContainerHigh = Color(0xFFE2E6F2),
        surfaceContainerHighest = Color(0xFFDADFEB),
        outline = Color(0xFF757C92),
        outlineVariant = Color(0xFFCFD4E3),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002)
    )
}

fun buildDarkColorScheme(accent: Color, amoled: Boolean): ColorScheme {
    val primary = lightenForDarkPrimary(accent)
    val onPrimary = if (primary.luminance() > 0.36f) Color(0xFF0C101D) else Color(0xFFF5F7FF)
    val primaryContainer = lerp(accent, Color(0xFF141928), 0.62f)
    val onPrimaryContainer = lerp(accent, Color(0xFFFFFFFF), 0.78f)
    val secondary = lerp(primary, Color(0xFF9EA8C4), 0.40f)
    val secondaryContainer = lerp(accent, Color(0xFF181D2C), 0.72f)

    val bg = if (amoled) Color(0xFF000000) else Color(0xFF0E121D)
    val surfaceLowest = if (amoled) Color(0xFF000000) else Color(0xFF090C14)
    val surfaceLow = if (amoled) Color(0xFF0A0C12) else Color(0xFF141927)
    val surfaceMed = if (amoled) Color(0xFF10131C) else Color(0xFF1A2031)
    val surfaceHigh = if (amoled) Color(0xFF161A25) else Color(0xFF21283C)
    val surfaceHighest = if (amoled) Color(0xFF1D2230) else Color(0xFF293148)

    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color(0xFF111522),
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = Color(0xFFE4E8F5),
        tertiary = lerp(primary, Color(0xFF88C9C3), 0.4f),
        background = bg,
        onBackground = Color(0xFFECEFF8),
        surface = bg,
        onSurface = Color(0xFFECEFF8),
        surfaceVariant = surfaceMed,
        onSurfaceVariant = Color(0xFFAEB6CD),
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceMed,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = Color(0xFF6B7490),
        outlineVariant = if (amoled) Color(0xFF262B3A) else Color(0xFF30384E),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6)
    )
}

private fun darkenForLightPrimary(color: Color): Color {
    var c = color
    while (c.luminance() > 0.24f) {
        c = lerp(c, Color(0xFF0D111C), 0.14f)
        if (c == Color(0xFF0D111C)) break
    }
    return c
}

private fun lightenForDarkPrimary(color: Color): Color {
    var c = color
    while (c.luminance() < 0.38f) {
        c = lerp(c, Color(0xFFFFFFFF), 0.14f)
        if (c == Color.White) break
    }
    return c
}
