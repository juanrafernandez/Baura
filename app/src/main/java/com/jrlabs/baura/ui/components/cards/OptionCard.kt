package com.jrlabs.baura.ui.components.cards

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import coil.request.ImageRequest
import com.jrlabs.baura.ui.components.feedback.ShimmerBox
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppCornerRadius

/**
 * OptionCard - Reusable card for selectable options
 * Equivalent to StandardOptionButton.swift in iOS
 *
 * Visual Design:
 * - Label: Georgia font (editorial style), 16pt
 * - Description: System font, light weight, 13pt
 * - Background: White 0.7 opacity (unselected) or brandAccent tint (selected)
 * - Padding: 20h × 16v
 * - Corner Radius: 16pt
 * - Shadow: Dynamic (stronger when selected)
 */
@Composable
fun OptionCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    isSelected: Boolean = false,
    showDescription: Boolean = true,
    showCheckmark: Boolean = true
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.7f),
        shadowElevation = if (isSelected) 4.dp else 2.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.5f) else AppColors.borderSecondary.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Text content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.Serif,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Normal,
                    color = if (isSelected) AppColors.brandAccent else AppColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (showDescription && description != null && description.isNotEmpty()) {
                    Text(
                        text = description,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Light,
                        color = AppColors.textSecondary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }
            }

            // Selection indicator
            if (showCheckmark) {
                Spacer(modifier = Modifier.width(12.dp))
                SelectionIndicator(isSelected = isSelected)
            }
        }
    }
}

/**
 * ImageOptionCard - Option card with image
 * For visual selection options (e.g., fragrance families, notes)
 */
@Composable
fun ImageOptionCard(
    label: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    isSelected: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.7f),
        shadowElevation = if (isSelected) 4.dp else 2.dp,
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 0.5.dp,
            color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.5f) else AppColors.borderSecondary.copy(alpha = 0.3f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Image
            Surface(
                modifier = Modifier.size(56.dp),
                shape = RoundedCornerShape(12.dp),
                color = AppColors.backgroundSecondary
            ) {
                if (imageUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = label,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        loading = {
                            ShimmerBox(modifier = Modifier.fillMaxSize())
                        },
                        error = {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label.take(1).uppercase(),
                                    fontSize = 20.sp,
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
                            text = label.take(1).uppercase(),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = AppColors.textTertiary
                        )
                    }
                }
            }

            // Text content
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = label,
                    fontFamily = FontFamily.Serif,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (isSelected) AppColors.brandAccent else AppColors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (description != null && description.isNotEmpty()) {
                    Text(
                        text = description,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Light,
                        color = AppColors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 16.sp
                    )
                }
            }

            // Selection indicator
            SelectionIndicator(isSelected = isSelected)
        }
    }
}

/**
 * GridOptionCard - Compact option for grid layouts
 */
@Composable
fun GridOptionCard(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    imageUrl: String? = null,
    isSelected: Boolean = false
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .aspectRatio(1f)
            .padding(4.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) AppColors.brandAccent.copy(alpha = 0.12f) else Color.White,
        shadowElevation = if (isSelected) 4.dp else 1.dp,
        border = BorderStroke(
            width = if (isSelected) 2.dp else 0.dp,
            color = if (isSelected) AppColors.brandAccent else Color.Transparent
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(8.dp)
            ) {
                if (imageUrl != null) {
                    SubcomposeAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imageUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = label,
                        modifier = Modifier
                            .size(48.dp),
                        contentScale = ContentScale.Fit,
                        loading = {
                            ShimmerBox(modifier = Modifier.fillMaxSize())
                        }
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) AppColors.brandAccent else AppColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Selection checkmark
            if (isSelected) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(20.dp),
                    shape = CircleShape,
                    color = AppColors.brandAccent
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .padding(4.dp)
                            .size(12.dp)
                    )
                }
            }
        }
    }
}

/**
 * SelectionIndicator - Reusable selection indicator
 */
@Composable
private fun SelectionIndicator(
    isSelected: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.size(24.dp),
        shape = CircleShape,
        color = if (isSelected) AppColors.brandAccent else Color.Transparent,
        border = BorderStroke(
            width = 2.dp,
            color = if (isSelected) AppColors.brandAccent else AppColors.borderPrimary
        )
    ) {
        if (isSelected) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .padding(4.dp)
                    .size(16.dp)
            )
        }
    }
}
