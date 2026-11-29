package com.jrlabs.baura.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Baura Color System - equivalent to AppColor in iOS DesignTokens
 * All colors matching the iOS implementation
 */
object AppColors {

    // MARK: - Brand Colors
    val brandPrimary = Color(0xFF000000)
    val brandAccent = Color(0xFFC4A77D)       // Champagne/Gold
    val brandAccentLight = Color(0xFFD4B78D)

    // MARK: - Background Colors
    val backgroundPrimary = Color(0xFFFFFFFF)
    val backgroundSecondary = Color(0xFFF8F8F8)
    val backgroundTertiary = Color(0xFFF0F0F0)
    val backgroundElevated = Color(0xFFFFFFFF)

    // MARK: - Surface Colors
    val surfaceCard = Color(0xFFFFFFFF)
    val surfaceModal = Color(0xFFFFFFFF)
    val surfaceOverlay = Color(0x1A000000)    // 10% black
    val surfaceIvory = Color(0xFFFAF7F1)      // Tarjetas de Inicio (surfaceIvory en iOS)
    val accentGoldDark = Color(0xFFA68B4E)    // Etiquetas y afinidad (accentGoldDark en iOS)

    // MARK: - Text Colors
    val textPrimary = Color(0xFF000000)
    val textSecondary = Color(0xFF666666)
    val textTertiary = Color(0xFF999999)
    val textDisabled = Color(0xFF999999)
    val textInverse = Color(0xFFFFFFFF)
    val textOnAccent = Color(0xFFFFFFFF)

    // MARK: - Interactive Colors
    val interactivePrimary = Color(0xFF000000)
    val interactiveSecondary = Color(0xFF666666)
    val interactiveTertiary = Color(0xFF999999)
    val interactiveHover = Color(0xFF333333)
    val interactiveFocus = Color(0xFFC4A77D)
    val interactivePressed = Color(0xFF1A1A1A)
    val interactiveDisabled = Color(0xFFCCCCCC)

    // MARK: - Feedback Colors
    val feedbackSuccess = Color(0xFF34C759)
    val feedbackSuccessBackground = Color(0x1A34C759)
    val feedbackError = Color(0xFFFF3B30)
    val feedbackErrorBackground = Color(0x1AFF3B30)
    val feedbackWarning = Color(0xFFFF9500)
    val feedbackWarningBackground = Color(0x1AFF9500)
    val feedbackInfo = Color(0xFF007AFF)
    val feedbackInfoBackground = Color(0x1A007AFF)

    // MARK: - Border & Divider Colors
    val borderPrimary = Color(0xFFE5E5E5)
    val borderSecondary = Color(0xFFF0F0F0)
    val borderFocus = Color(0xFFC4A77D)

    val dividerPrimary = Color(0xFFE5E5E5)
    val dividerSecondary = Color(0xFFF0F0F0)

    // MARK: - Icon Colors
    val iconPrimary = Color(0xFF000000)
    val iconSecondary = Color(0xFF666666)
    val iconTertiary = Color(0xFF999999)
    val iconDisabled = Color(0xFFCCCCCC)
    val iconInverse = Color(0xFFFFFFFF)
    val iconAccent = Color(0xFFC4A77D)

    // MARK: - Rating Colors
    val ratingFilled = Color(0xFFC4A77D)
    val ratingEmpty = Color(0xFFE5E5E5)

    // MARK: - Gradient Colors (Champagne gradient)
    val gradientChampagneDark = Color(0xFF8B7355)
    val gradientChampagne = Color(0xFFC4A77D)
    val gradientBeigeWarm = Color(0xFFE8DCC8)
    val gradientWhite = Color(0xFFFFFFFF)

    // MARK: - Launch Screen
    // iOS: RGB(0.949, 0.933, 0.878) = #F2EEE0
    val launchScreenBackground = Color(0xFFF2EEE0)
}

/**
 * Dark theme colors - for future implementation
 */
object AppColorsDark {
    val backgroundPrimary = Color(0xFF1C1C1E)
    val backgroundSecondary = Color(0xFF2C2C2E)
    val backgroundTertiary = Color(0xFF3A3A3C)
    val backgroundElevated = Color(0xFF2C2C2E)

    val textPrimary = Color(0xFFFFFFFF)
    val textSecondary = Color(0xFFAAAAAA)
    val textTertiary = Color(0xFF8E8E93)

    val surfaceCard = Color(0xFF2C2C2E)
    val surfaceModal = Color(0xFF2C2C2E)

    val borderPrimary = Color(0xFF48484A)
    val borderSecondary = Color(0xFF3A3A3C)

    val brandAccent = Color(0xFFD4B78D)
}
