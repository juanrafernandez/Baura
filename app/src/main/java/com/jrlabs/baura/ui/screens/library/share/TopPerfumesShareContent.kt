package com.jrlabs.baura.ui.screens.library.share

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.AppColors

/**
 * TopPerfumesShareContent - Content for sharing Top 5 perfumes in Story format
 * Equivalent to TopPerfumesShareView.swift
 *
 * Dimensions: 390x693 (9:16 ratio for Instagram Stories / WhatsApp Status)
 */
@Composable
fun TopPerfumesShareContent(
    listType: ShareListType,
    items: List<ShareablePerfumeItem>,
    filterDescription: String? = null,
    getBrandName: (String) -> String,
    getFamilyName: (String) -> String
) {
    val accentColor = when (listType) {
        ShareListType.WISHLIST -> Color(0xFFFF9500) // Orange
        ShareListType.TRIED_PERFUMES -> Color(0xFFFF3B30) // Red
    }

    Column(
        modifier = Modifier
            .width(390.dp)
            .height(693.dp)
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFAF5EE), // Beige warm
                        Color(0xFFF2EDE4), // Champagne
                        Color(0xFFEBE5DB)  // Cream
                    )
                )
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Header with branding
        HeaderSection(
            listType = listType,
            modifier = Modifier.padding(top = 24.dp, bottom = 16.dp)
        )

        // Filter badge (if applicable)
        filterDescription?.takeIf { it.isNotEmpty() }?.let { desc ->
            FilterBadge(
                text = desc,
                accentColor = accentColor,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }

        // Perfumes list
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items.take(5).forEachIndexed { index, item ->
                PerfumeRow(
                    item = item,
                    rank = index + 1,
                    accentColor = accentColor,
                    getBrandName = getBrandName,
                    getFamilyName = getFamilyName
                )
            }
        }

        Spacer(modifier = Modifier.weight(0.1f))

        // Footer with branding
        FooterSection(
            modifier = Modifier.padding(bottom = 20.dp)
        )
    }
}

@Composable
private fun HeaderSection(
    listType: ShareListType,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // App logo
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Baura",
            modifier = Modifier
                .size(50.dp)
                .clip(RoundedCornerShape(12.dp))
                .shadow(4.dp, RoundedCornerShape(12.dp))
        )

        // Title
        Text(
            text = listType.title,
            fontFamily = FontFamily.Serif,
            fontSize = 28.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textPrimary
        )

        // Subtitle
        Text(
            text = listType.subtitle,
            fontSize = 14.sp,
            color = AppColors.textSecondary
        )
    }
}

@Composable
private fun FilterBadge(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = accentColor.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = accentColor,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun PerfumeRow(
    item: ShareablePerfumeItem,
    rank: Int,
    accentColor: Color,
    getBrandName: (String) -> String,
    getFamilyName: (String) -> String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                color = Color.White.copy(alpha = 0.7f),
                shape = RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Ranking number
        Text(
            text = "$rank",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = accentColor,
            modifier = Modifier.width(24.dp)
        )

        // Perfume image
        Box(
            modifier = Modifier
                .size(70.dp)
                .shadow(4.dp, RoundedCornerShape(12.dp))
                .background(Color.White, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (item.preloadedImage != null) {
                Image(
                    bitmap = item.preloadedImage.asImageBitmap(),
                    contentDescription = item.perfume.name,
                    modifier = Modifier.size(55.dp),
                    contentScale = ContentScale.Fit
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.WaterDrop,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = accentColor.copy(alpha = 0.3f)
                )
            }
        }

        // Perfume info
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Name
            Text(
                text = item.perfume.name,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = AppColors.textPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Brand
            Text(
                text = getBrandName(item.perfume.brand),
                fontSize = 13.sp,
                color = AppColors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            // Family
            Text(
                text = getFamilyName(item.perfume.family),
                fontSize = 11.sp,
                color = AppColors.textSecondary.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun FooterSection(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Decorative line
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(1.dp)
                .background(AppColors.textSecondary.copy(alpha = 0.2f))
        )

        // Call to action
        Text(
            text = "Descubre m\u00e1s en Baura",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = AppColors.textSecondary
        )
    }
}
