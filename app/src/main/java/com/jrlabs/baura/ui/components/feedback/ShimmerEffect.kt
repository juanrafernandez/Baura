package com.jrlabs.baura.ui.components.feedback

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jrlabs.baura.ui.theme.AppCornerRadius

/**
 * ShimmerEffect - Animated loading placeholder
 * Equivalent to iOS shimmer/skeleton loading effect
 */

// Shimmer colors matching the app's design system
private val ShimmerColorLight = Color.Gray.copy(alpha = 0.15f)
private val ShimmerColorMedium = Color.Gray.copy(alpha = 0.25f)

/**
 * Creates an infinite shimmer animation brush
 */
@Composable
fun shimmerBrush(
    targetValue: Float = 1000f,
    durationMillis: Int = 1000
): Brush {
    val shimmerColors = listOf(
        ShimmerColorLight,
        ShimmerColorMedium,
        ShimmerColorLight
    )

    val transition = rememberInfiniteTransition(label = "shimmer")
    val translateAnimation by transition.animateFloat(
        initialValue = 0f,
        targetValue = targetValue,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = durationMillis,
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_translate"
    )

    return Brush.linearGradient(
        colors = shimmerColors,
        start = Offset(translateAnimation - targetValue, translateAnimation - targetValue),
        end = Offset(translateAnimation, translateAnimation)
    )
}

/**
 * Basic shimmer box - a rectangular placeholder with shimmer animation
 */
@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(AppCornerRadius.small)
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(shimmerBrush())
    )
}

/**
 * Shimmer text line - simulates a line of text loading
 */
@Composable
fun ShimmerTextLine(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp
) {
    ShimmerBox(
        modifier = modifier.height(height),
        shape = RoundedCornerShape(4.dp)
    )
}

/**
 * Shimmer circle - for avatars and circular placeholders
 */
@Composable
fun ShimmerCircle(
    size: Dp,
    modifier: Modifier = Modifier
) {
    ShimmerBox(
        modifier = modifier.size(size),
        shape = RoundedCornerShape(percent = 50)
    )
}

/**
 * Shimmer card - simulates a card loading
 */
@Composable
fun ShimmerCard(
    modifier: Modifier = Modifier,
    imageHeight: Dp = 140.dp
) {
    Column(
        modifier = modifier
            .width(140.dp)
            .clip(RoundedCornerShape(AppCornerRadius.medium))
            .background(Color.White)
    ) {
        // Image placeholder
        ShimmerBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(imageHeight),
            shape = RoundedCornerShape(
                topStart = AppCornerRadius.medium,
                topEnd = AppCornerRadius.medium,
                bottomStart = 0.dp,
                bottomEnd = 0.dp
            )
        )

        // Content placeholder
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShimmerTextLine(
                modifier = Modifier.fillMaxWidth(0.5f),
                height = 10.dp
            )
            ShimmerTextLine(
                modifier = Modifier.fillMaxWidth(0.8f),
                height = 14.dp
            )
        }
    }
}

/**
 * Shimmer row item - for list items
 */
@Composable
fun ShimmerRowItem(
    modifier: Modifier = Modifier,
    imageSize: Dp = 60.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Image placeholder
        ShimmerBox(
            modifier = Modifier.size(imageSize),
            shape = RoundedCornerShape(8.dp)
        )

        // Text placeholders
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ShimmerTextLine(
                modifier = Modifier.fillMaxWidth(0.7f),
                height = 16.dp
            )
            ShimmerTextLine(
                modifier = Modifier.fillMaxWidth(0.5f),
                height = 12.dp
            )
        }

        // Match percentage placeholder
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ShimmerTextLine(
                modifier = Modifier.width(40.dp),
                height = 18.dp
            )
            ShimmerTextLine(
                modifier = Modifier.width(30.dp),
                height = 10.dp
            )
        }
    }
}

/**
 * Shimmer grid - for explore screen results
 */
@Composable
fun ShimmerGrid(
    columns: Int = 2,
    rows: Int = 3,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                repeat(columns) {
                    ShimmerCard(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Shimmer profile card - for home screen profile loading
 */
@Composable
fun ShimmerProfileCard(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(AppCornerRadius.large))
            .background(Color.White)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        ShimmerTextLine(
            modifier = Modifier.fillMaxWidth(0.4f),
            height = 32.dp
        )

        ShimmerTextLine(
            modifier = Modifier.fillMaxWidth(0.6f),
            height = 14.dp
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Section title
        ShimmerTextLine(
            modifier = Modifier.fillMaxWidth(0.3f),
            height = 12.dp
        )

        Spacer(modifier = Modifier.height(4.dp))

        // List items
        repeat(4) {
            ShimmerRowItem()
            if (it < 3) {
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
