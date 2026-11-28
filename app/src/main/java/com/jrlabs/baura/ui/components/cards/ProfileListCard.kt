package com.jrlabs.baura.ui.components.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.ui.theme.AppColors

/**
 * ProfileListCard - Simple profile card for management lists
 * Equivalent to ProfileCardView.swift in iOS
 *
 * Shows: title, description, and 3 family color circles
 */
@Composable
fun ProfileListCard(
    title: String,
    description: String,
    familyColors: List<Color>,
    filterCount: Int = 0,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // Left side: Title and description
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Title with optional filter indicator
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        fontFamily = FontFamily.Serif,
                        fontSize = 16.sp,
                        color = AppColors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Filter count badge (if any)
                    if (filterCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AppColors.brandAccent.copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = "$filterCount",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Medium,
                                color = AppColors.brandAccent.copy(alpha = 0.7f),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                // Description
                Text(
                    text = description,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Light,
                    color = AppColors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Right side: Family color circles
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                familyColors.take(3).forEach { color ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .shadow(
                                elevation = 1.dp,
                                shape = CircleShape,
                                ambientColor = Color.Black.copy(alpha = 0.1f)
                            )
                            .background(color, CircleShape)
                    )
                }
            }
        }
    }
}

/**
 * Family color mapping
 * Returns the color for a given family key
 */
fun getFamilyColor(familyKey: String): Color {
    return when (familyKey.lowercase()) {
        "aquatic", "acuaticos" -> Color(0xFF4A90D9) // Blue
        "citrus", "citricos" -> Color(0xFFFFD54F) // Yellow
        "floral", "florales" -> Color(0xFFE91E63) // Pink
        "fruity", "frutales" -> Color(0xFFFF7043) // Orange
        "gourmand" -> Color(0xFF8D6E63) // Brown
        "green", "verdes" -> Color(0xFF66BB6A) // Green
        "oriental", "orientales" -> Color(0xFF7E57C2) // Purple
        "spicy", "especiados" -> Color(0xFFEF5350) // Red
        "woody", "amaderados" -> Color(0xFF795548) // Dark Brown
        else -> Color(0xFF9E9E9E) // Grey default
    }
}
