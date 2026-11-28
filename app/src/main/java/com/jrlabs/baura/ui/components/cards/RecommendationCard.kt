package com.jrlabs.baura.ui.components.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.jrlabs.baura.ui.components.feedback.ShimmerBox
import com.jrlabs.baura.ui.theme.*

/**
 * RecommendationCard - Displays a recommended perfume with match percentage
 * Equivalent to PerfumeRecommendationCard.swift in iOS
 *
 * Shows:
 * - Perfume image
 * - Match percentage badge
 * - Brand and name
 * - Family
 * - Optional match reasons
 */
@Composable
fun RecommendationCard(
    name: String,
    brand: String,
    imageUrl: String?,
    matchPercentage: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    family: String? = null,
    matchReasons: List<String>? = null
) {
    Card(
        modifier = modifier
            .width(180.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 4.dp
        )
    ) {
        Column {
            // Image with match badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            ) {
                // Gradient background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    AppColors.gradientBeigeWarm.copy(alpha = 0.3f),
                                    AppColors.backgroundSecondary
                                )
                            )
                        )
                )

                // Perfume image
                if (imageUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentScale = ContentScale.Fit,
                        loading = {
                            ShimmerBox(modifier = Modifier.fillMaxSize())
                        },
                        error = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = name.take(1).uppercase(),
                                    fontSize = 40.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColors.textTertiary.copy(alpha = 0.5f)
                                )
                            }
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name.take(1).uppercase(),
                            fontSize = 40.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.textTertiary.copy(alpha = 0.5f)
                        )
                    }
                }

                // Match percentage badge
                MatchBadge(
                    percentage = matchPercentage,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }

            // Info section
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
            ) {
                // Brand
                Text(
                    text = brand.replace("_", " "),
                    fontSize = 11.sp,
                    color = AppColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                // Name
                Text(
                    text = name,
                    fontFamily = FontFamily.Serif,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 18.sp
                )

                // Family
                if (family != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = AppColors.brandAccent.copy(alpha = 0.1f)
                    ) {
                        Text(
                            text = family,
                            fontSize = 10.sp,
                            color = AppColors.brandAccent,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Match reasons (if provided)
                if (!matchReasons.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    matchReasons.take(2).forEach { reason ->
                        Text(
                            text = "• $reason",
                            fontSize = 10.sp,
                            color = AppColors.textTertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * RecommendationRow - Horizontal row card for recommendations in lists
 */
@Composable
fun RecommendationRow(
    name: String,
    brand: String,
    imageUrl: String?,
    matchPercentage: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    family: String? = null,
    subtitle: String? = null
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Image
            Box(
                modifier = Modifier
                    .size(70.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppColors.backgroundSecondary)
            ) {
                if (imageUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = name,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        contentScale = ContentScale.Fit,
                        loading = {
                            ShimmerBox(modifier = Modifier.fillMaxSize())
                        },
                        error = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = name.take(1).uppercase(),
                                    fontSize = 24.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = AppColors.textTertiary
                                )
                            }
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = name.take(1).uppercase(),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.textTertiary
                        )
                    }
                }
            }

            // Info
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = brand.replace("_", " "),
                    fontSize = 11.sp,
                    color = AppColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = AppColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (family != null || subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle ?: family ?: "",
                        fontSize = 12.sp,
                        color = AppColors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Match percentage
            Column(
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "$matchPercentage%",
                    fontFamily = FontFamily.Serif,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = getMatchColor(matchPercentage)
                )
                Text(
                    text = "match",
                    fontSize = 10.sp,
                    color = AppColors.textTertiary
                )
            }
        }
    }
}

/**
 * MatchBadge - Circular badge showing match percentage
 */
@Composable
fun MatchBadge(
    percentage: Int,
    modifier: Modifier = Modifier,
    size: MatchBadgeSize = MatchBadgeSize.MEDIUM
) {
    val badgeSize = when (size) {
        MatchBadgeSize.SMALL -> 36.dp
        MatchBadgeSize.MEDIUM -> 44.dp
        MatchBadgeSize.LARGE -> 56.dp
    }

    val fontSize = when (size) {
        MatchBadgeSize.SMALL -> 12.sp
        MatchBadgeSize.MEDIUM -> 14.sp
        MatchBadgeSize.LARGE -> 18.sp
    }

    val color = getMatchColor(percentage)

    Surface(
        modifier = modifier.size(badgeSize),
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
        border = androidx.compose.foundation.BorderStroke(2.dp, color.copy(alpha = 0.5f))
    ) {
        Box(
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$percentage%",
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = color,
                textAlign = TextAlign.Center
            )
        }
    }
}

enum class MatchBadgeSize {
    SMALL, MEDIUM, LARGE
}

/**
 * Get color based on match percentage
 */
private fun getMatchColor(percentage: Int): Color {
    return when {
        percentage >= 85 -> Color(0xFF4CAF50) // Green - excellent match
        percentage >= 70 -> AppColors.brandAccent // Gold - good match
        percentage >= 50 -> Color(0xFFFF9800) // Orange - moderate match
        else -> AppColors.textTertiary // Gray - low match
    }
}
