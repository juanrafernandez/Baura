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
import androidx.compose.ui.unit.dp
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.ui.theme.*

/**
 * ProfileCard - Displays user's olfactory profile
 * Equivalent to ProfileCard.swift
 */
@Composable
fun ProfileCard(
    profile: UnifiedProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(AppCornerRadius.medium),
        colors = CardDefaults.cardColors(
            containerColor = AppColors.surfaceCard
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = AppElevation.small
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            AppColors.gradientChampagneDark.copy(alpha = 0.1f),
                            AppColors.gradientChampagne.copy(alpha = 0.1f),
                            AppColors.gradientBeigeWarm.copy(alpha = 0.1f)
                        )
                    )
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(AppSpacing.cardPadding)
            ) {
                // Profile Name
                Text(
                    text = profile.name.ifBlank { "Mi Perfil" },
                    style = AppTypography.titleMedium,
                    color = AppColors.textPrimary
                )

                Spacer(modifier = Modifier.height(AppSpacing.spacing8))

                // Primary Family
                Text(
                    text = profile.primaryFamily.ifBlank { "Sin determinar" },
                    style = AppTypography.headlineSmall,
                    color = AppColors.brandAccent
                )

                Spacer(modifier = Modifier.height(AppSpacing.spacing12))

                // Subfamilies
                if (profile.subfamilies.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AppSpacing.spacing8)
                    ) {
                        profile.subfamilies.take(3).forEach { subfamily ->
                            FamilyChip(text = subfamily)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing12))

                // Top families with scores
                val topFamilies = profile.getTopFamilies(3)
                if (topFamilies.isNotEmpty()) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(AppSpacing.spacing4)
                    ) {
                        topFamilies.forEach { (family, score) ->
                            FamilyScoreBar(
                                family = family,
                                score = score
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(AppSpacing.spacing8))

                // Confidence indicator
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Confianza: ${(profile.confidenceScore * 100).toInt()}%",
                        style = AppTypography.caption,
                        color = AppColors.textTertiary
                    )
                    Text(
                        text = profile.getExperienceLevelEnum().displayName(),
                        style = AppTypography.caption,
                        color = AppColors.textTertiary
                    )
                }
            }
        }
    }
}

@Composable
private fun FamilyChip(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(AppCornerRadius.full),
        color = AppColors.brandAccent.copy(alpha = 0.15f)
    ) {
        Text(
            text = text,
            style = AppTypography.labelSmall,
            color = AppColors.brandAccent,
            modifier = Modifier.padding(
                horizontal = AppSpacing.chipPadding,
                vertical = AppSpacing.spacing4
            )
        )
    }
}

@Composable
private fun FamilyScoreBar(
    family: String,
    score: Double,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = family,
            style = AppTypography.bodySmall,
            color = AppColors.textSecondary,
            modifier = Modifier.width(80.dp)
        )

        Spacer(modifier = Modifier.width(AppSpacing.spacing8))

        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(AppColors.borderSecondary)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = (score / 100f).toFloat())
                    .background(AppColors.brandAccent)
            )
        }

        Spacer(modifier = Modifier.width(AppSpacing.spacing8))

        Text(
            text = "${score.toInt()}%",
            style = AppTypography.labelSmall,
            color = AppColors.textTertiary,
            modifier = Modifier.width(36.dp)
        )
    }
}
