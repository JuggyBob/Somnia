package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppFont

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

private val fontFamilyCache = mutableMapOf<AppFont, FontFamily>()

fun fontFamilyFor(appFont: AppFont): FontFamily =
    fontFamilyCache.getOrPut(appFont) {
        FontFamily(
            Font(appFont.fontResId, FontWeight.Normal),
            Font(appFont.fontResId, FontWeight.Medium),
            Font(appFont.fontResId, FontWeight.SemiBold),
            Font(appFont.fontResId, FontWeight.Bold)
        )
    }

fun buildSomniaTypography(appFont: AppFont, languageTag: String = "en"): Typography {
    val family = fontFamilyFor(appFont)
    val scale = if (appFont.isMonospace) 0.92f else 1f
    val isComplexScript = languageTag.lowercase() in setOf("hi", "zh", "ja")
    val bodyLetterSpacing = when {
        isComplexScript -> 0.sp
        appFont.isMonospace -> (-0.05f).sp
        else -> 0.15f.sp
    }
    val lineHeightBoost = if (isComplexScript) 3f else 0f

    return Typography(
        displayLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (44f * scale).sp,
            lineHeight = (50f * scale + lineHeightBoost).sp
        ),
        displayMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (36f * scale).sp,
            lineHeight = (42f * scale + lineHeightBoost).sp
        ),
        displaySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (30f * scale).sp,
            lineHeight = (38f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript) 0.sp else (-0.3).sp
        ),
        headlineLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (28f * scale).sp,
            lineHeight = (34f * scale + lineHeightBoost).sp
        ),
        headlineMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (25f * scale).sp,
            lineHeight = (32f * scale + lineHeightBoost).sp
        ),
        headlineSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (23f * scale).sp,
            lineHeight = (29f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript) 0.sp else (-0.2).sp
        ),
        titleLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (20f * scale).sp,
            lineHeight = (26f * scale + lineHeightBoost).sp
        ),
        titleMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (16f * scale).sp,
            lineHeight = (22f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript || appFont.isMonospace) 0.sp else 0.1.sp
        ),
        titleSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * scale).sp,
            lineHeight = (20f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript || appFont.isMonospace) 0.sp else 0.1.sp
        ),
        bodyLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (15f * scale).sp,
            lineHeight = (22f * scale + lineHeightBoost).sp,
            letterSpacing = bodyLetterSpacing
        ),
        bodyMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (14f * scale).sp,
            lineHeight = (20f * scale + lineHeightBoost).sp,
            letterSpacing = bodyLetterSpacing
        ),
        bodySmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Normal,
            fontSize = (12.5f * scale).sp,
            lineHeight = (17f * scale + lineHeightBoost).sp,
            letterSpacing = bodyLetterSpacing
        ),
        labelLarge = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = (14f * scale).sp,
            lineHeight = (20f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript || appFont.isMonospace) 0.sp else 0.1.sp
        ),
        labelMedium = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (12f * scale).sp,
            lineHeight = (16f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript || appFont.isMonospace) 0.sp else 0.25.sp
        ),
        labelSmall = TextStyle(
            fontFamily = family,
            fontWeight = FontWeight.Medium,
            fontSize = (11f * scale).sp,
            lineHeight = (14f * scale + lineHeightBoost).sp,
            letterSpacing = if (isComplexScript || appFont.isMonospace) 0.sp else 0.35.sp
        )
    )
}
