package com.jrlabs.baura.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
/**
 * Baura Typography System - equivalent to AppTypography in iOS DesignTokens
 *
 * Font System:
 * - Serif (Georgia equivalent): For Display, Headlines, and Titles (serif, elegant)
 * - System Default (Sans Serif): For Body and Labels
 *
 * Note: To use custom Georgia fonts, add the font files to res/font/:
 * - georgia_regular.ttf
 * - georgia_bold.ttf
 * - georgia_italic.ttf
 * Then uncomment the custom FontFamily below and update references.
 */

// Serif font family for titles (equivalent to iOS Georgia)
// Uses system Serif as default, can be replaced with custom Georgia fonts
val GeorgiaFamily = FontFamily.Serif

// To use custom Georgia fonts, uncomment below and add font files:
// val GeorgiaFamily = FontFamily(
//     Font(R.font.georgia_regular, FontWeight.Normal),
//     Font(R.font.georgia_bold, FontWeight.Bold),
//     Font(R.font.georgia_italic, FontWeight.Normal),
// )

// System default for body text
val SystemFamily = FontFamily.Default

/**
 * App Typography object with all text styles
 * Matching iOS DesignTokens exactly
 */
object AppTypography {

    // MARK: - Display Styles (Georgia)
    val displayLarge = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 57.sp,
        lineHeight = 64.sp,
        letterSpacing = (-0.25).sp
    )

    val displayMedium = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 45.sp,
        lineHeight = 52.sp,
        letterSpacing = 0.sp
    )

    val displaySmall = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 36.sp,
        lineHeight = 44.sp,
        letterSpacing = 0.sp
    )

    // MARK: - Headline Styles (Georgia)
    val headlineLarge = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 32.sp,
        lineHeight = 40.sp,
        letterSpacing = 0.sp
    )

    val headlineMedium = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = 0.sp
    )

    val headlineSmall = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 32.sp,
        letterSpacing = 0.sp
    )

    // MARK: - Title Styles (Georgia)
    val titleLarge = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    )

    val titleMedium = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.15.sp
    )

    val titleSmall = TextStyle(
        fontFamily = GeorgiaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.1.sp
    )

    // MARK: - Body Styles (System/SF Pro equivalent)
    val bodyLarge = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )

    val bodyMedium = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.25.sp
    )

    val bodySmall = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )

    // MARK: - Label Styles (System/SF Pro equivalent)
    val labelLarge = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.1.sp
    )

    val labelMedium = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.5.sp
    )

    val labelSmall = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )

    // MARK: - Caption Styles
    val caption = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )

    val captionMedium = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.4.sp
    )

    // MARK: - Overline Style
    val overline = TextStyle(
        fontFamily = SystemFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 1.5.sp
    )
}

/**
 * Material3 Typography configuration
 */
val BauraTypography = Typography(
    displayLarge = AppTypography.displayLarge,
    displayMedium = AppTypography.displayMedium,
    displaySmall = AppTypography.displaySmall,
    headlineLarge = AppTypography.headlineLarge,
    headlineMedium = AppTypography.headlineMedium,
    headlineSmall = AppTypography.headlineSmall,
    titleLarge = AppTypography.titleLarge,
    titleMedium = AppTypography.titleMedium,
    titleSmall = AppTypography.titleSmall,
    bodyLarge = AppTypography.bodyLarge,
    bodyMedium = AppTypography.bodyMedium,
    bodySmall = AppTypography.bodySmall,
    labelLarge = AppTypography.labelLarge,
    labelMedium = AppTypography.labelMedium,
    labelSmall = AppTypography.labelSmall
)
