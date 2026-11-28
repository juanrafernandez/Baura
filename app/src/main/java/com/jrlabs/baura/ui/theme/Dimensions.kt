package com.jrlabs.baura.ui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Baura Spacing System - equivalent to AppSpacing in iOS DesignTokens
 * Based on 8pt grid system
 */
object AppSpacing {
    val spacing0: Dp = 0.dp
    val spacing2: Dp = 2.dp
    val spacing4: Dp = 4.dp
    val spacing6: Dp = 6.dp
    val spacing8: Dp = 8.dp
    val spacing10: Dp = 10.dp
    val spacing12: Dp = 12.dp
    val spacing14: Dp = 14.dp
    val spacing16: Dp = 16.dp
    val spacing18: Dp = 18.dp
    val spacing20: Dp = 20.dp
    val spacing24: Dp = 24.dp
    val spacing28: Dp = 28.dp
    val spacing32: Dp = 32.dp
    val spacing36: Dp = 36.dp
    val spacing40: Dp = 40.dp
    val spacing48: Dp = 48.dp
    val spacing56: Dp = 56.dp
    val spacing64: Dp = 64.dp

    // Semantic spacing
    val screenHorizontal: Dp = 24.dp
    val screenVertical: Dp = 20.dp
    val sectionSpacing: Dp = 32.dp
    val cardPadding: Dp = 16.dp
    val listItemSpacing: Dp = 12.dp
    val inlineSpacing: Dp = 8.dp
    val iconTextSpacing: Dp = 8.dp
    val buttonPadding: Dp = 16.dp
    val inputPadding: Dp = 12.dp
    val chipPadding: Dp = 8.dp
}

/**
 * Baura Corner Radius System - equivalent to AppCornerRadius in iOS DesignTokens
 */
object AppCornerRadius {
    val none: Dp = 0.dp
    val small: Dp = 8.dp       // Buttons, badges, small elements
    val medium: Dp = 12.dp     // Cards, inputs, medium containers
    val large: Dp = 16.dp      // Modals, bottom sheets
    val extraLarge: Dp = 24.dp // Full-screen modals, large containers
    val full: Dp = 9999.dp     // Circles, pills
}

/**
 * Baura Shadow Elevations - equivalent to AppShadow in iOS DesignTokens
 */
object AppElevation {
    val none: Dp = 0.dp
    val small: Dp = 2.dp       // Subtle shadow (4pt blur, 2pt Y in iOS)
    val medium: Dp = 4.dp      // Medium shadow (8pt blur, 4pt Y in iOS)
    val large: Dp = 8.dp       // Large shadow (16pt blur, 8pt Y in iOS)
    val elevated: Dp = 12.dp   // Elevated shadow (24pt blur, 12pt Y in iOS)
}

/**
 * Baura Icon Sizes - equivalent to AppIconSize in iOS DesignTokens
 */
object AppIconSize {
    val xs: Dp = 10.dp
    val small: Dp = 14.dp
    val medium: Dp = 18.dp
    val large: Dp = 24.dp
    val xl: Dp = 32.dp
    val display: Dp = 48.dp
}

/**
 * Baura Opacity Values - equivalent to AppOpacity in iOS DesignTokens
 */
object AppOpacity {
    const val subtle: Float = 0.04f
    const val light: Float = 0.08f
    const val medium: Float = 0.12f
    const val strong: Float = 0.16f
    const val overlay: Float = 0.40f
    const val semiTransparent: Float = 0.60f
    const val almostOpaque: Float = 0.92f
}

/**
 * Animation Durations - equivalent to AppTransition in iOS DesignTokens
 */
object AppAnimation {
    const val fast: Int = 200       // 0.2s
    const val standard: Int = 300   // 0.3s
    const val slow: Int = 500       // 0.5s
}
