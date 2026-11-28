package com.jrlabs.baura.ui.components.feedback

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppCornerRadius

/**
 * LoadingStyle - Different styles for loading indicators
 * Equivalent to LoadingStyle in iOS LoadingView
 */
enum class LoadingStyle {
    INLINE,      // For use within a section (small)
    OVERLAY,     // Semi-transparent overlay over content
    FULL_SCREEN, // Covers the entire screen
    SKELETON     // Animated placeholder (for lists)
}

/**
 * LoadingView - Unified component for loading states throughout the app
 * Equivalent to LoadingView.swift in iOS
 */
@Composable
fun LoadingView(
    modifier: Modifier = Modifier,
    message: String? = null,
    style: LoadingStyle = LoadingStyle.INLINE
) {
    when (style) {
        LoadingStyle.INLINE -> InlineLoadingView(message, modifier)
        LoadingStyle.OVERLAY -> OverlayLoadingView(message, modifier)
        LoadingStyle.FULL_SCREEN -> FullScreenLoadingView(message, modifier)
        LoadingStyle.SKELETON -> SkeletonLoadingView(modifier)
    }
}

/**
 * Inline loading - for use within existing content (Editorial Style)
 */
@Composable
private fun InlineLoadingView(
    message: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        CircularProgressIndicator(
            color = AppColors.brandAccent,
            strokeWidth = 2.dp,
            modifier = Modifier.size(24.dp)
        )

        message?.let {
            Text(
                text = it,
                fontSize = 14.sp,
                fontWeight = FontWeight.Light,
                color = AppColors.textSecondary,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}

/**
 * Overlay loading - over content with semi-transparent background (Editorial Style)
 */
@Composable
private fun OverlayLoadingView(
    message: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.3f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.95f),
            shadowElevation = 20.dp
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(
                    color = AppColors.brandAccent,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(32.dp)
                )

                message?.let {
                    Text(
                        text = it,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Light,
                        color = AppColors.textPrimary,
                        textAlign = TextAlign.Center,
                        maxLines = 2
                    )
                }
            }
        }
    }
}

/**
 * Full screen loading - covers entire screen (Editorial Style)
 */
@Composable
private fun FullScreenLoadingView(
    message: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(
            color = AppColors.brandAccent,
            strokeWidth = 3.dp,
            modifier = Modifier.size(40.dp)
        )

        message?.let {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = it,
                fontFamily = FontFamily.Serif,
                fontSize = 16.sp,
                color = AppColors.textSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 40.dp)
            )
        }
    }
}

/**
 * Skeleton loading - animated placeholder
 */
@Composable
private fun SkeletonLoadingView(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Image placeholder
                ShimmerBox(
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(8.dp)
                )

                // Text placeholder
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(16.dp),
                        shape = RoundedCornerShape(4.dp)
                    )
                    ShimmerBox(
                        modifier = Modifier
                            .width(120.dp)
                            .height(12.dp),
                        shape = RoundedCornerShape(4.dp)
                    )
                }
            }
        }
    }
}

/**
 * ShimmerBox - Box with shimmer effect for skeleton loading
 */
@Composable
private fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(4.dp)
) {
    Surface(
        modifier = modifier,
        shape = shape,
        color = AppColors.backgroundSecondary
    ) {
        // The shimmer animation is handled by ShimmerEffect.kt
        Box(modifier = Modifier.fillMaxSize())
    }
}

// Convenience composables
object LoadingViews {
    @Composable
    fun Inline(message: String? = null) = LoadingView(message = message, style = LoadingStyle.INLINE)

    @Composable
    fun Overlay(message: String? = null) = LoadingView(message = message, style = LoadingStyle.OVERLAY)

    @Composable
    fun FullScreen(message: String? = null) = LoadingView(message = message, style = LoadingStyle.FULL_SCREEN)

    @Composable
    fun Skeleton() = LoadingView(style = LoadingStyle.SKELETON)
}
