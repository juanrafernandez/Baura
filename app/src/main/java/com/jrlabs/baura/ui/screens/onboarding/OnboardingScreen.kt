package com.jrlabs.baura.ui.screens.onboarding

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.*
import kotlinx.coroutines.launch

/**
 * OnboardingScreen - Equivalent to OnboardingView.swift
 * Three-page onboarding experience for first-time users
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(
    onComplete: () -> Unit
) {
    val pageCount = 3
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val coroutineScope = rememberCoroutineScope()
    var showContent by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        showContent = true
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.backgroundPrimary)
    ) {
        // Header - reduced top padding
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn() + slideInVertically(initialOffsetY = { -20 })
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(top = 8.dp, bottom = 8.dp)
                    .height(48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Logo
                Image(
                    painter = painterResource(id = R.drawable.logo),
                    contentDescription = "Baura",
                    modifier = Modifier.size(36.dp)
                )

                // Skip button
                if (pagerState.currentPage < pageCount - 1) {
                    TextButton(onClick = onComplete) {
                        Text(
                            text = stringResource(R.string.skip),
                            style = AppTypography.labelLarge,
                            color = AppColors.textSecondary
                        )
                    }
                }
            }
        }

        // Pages
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.weight(1f)
        ) { page ->
            when (page) {
                0 -> BrandStoryPage(isActive = pagerState.currentPage == 0)
                1 -> PyramidEducationPage(isActive = pagerState.currentPage == 1)
                2 -> FamiliesPage(isActive = pagerState.currentPage == 2)
            }
        }

        // Page indicator
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp),
                horizontalArrangement = Arrangement.Center
            ) {
                repeat(pageCount) { index ->
                    val isSelected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (isSelected) 24.dp else 8.dp,
                        animationSpec = spring(dampingRatio = 0.7f),
                        label = "indicatorWidth"
                    )

                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(width)
                            .clip(RoundedCornerShape(4.dp))
                            .background(
                                if (isSelected) AppColors.brandAccent
                                else AppColors.brandAccent.copy(alpha = 0.3f)
                            )
                    )
                }
            }
        }

        // Bottom button
        AnimatedVisibility(
            visible = showContent,
            enter = fadeIn() + slideInVertically(initialOffsetY = { 30 })
        ) {
            Button(
                onClick = {
                    if (pagerState.currentPage < pageCount - 1) {
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                        }
                    } else {
                        onComplete()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.screenHorizontal)
                    .padding(bottom = 24.dp)
                    .height(56.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppColors.brandAccent
                ),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (pagerState.currentPage < pageCount - 1)
                            stringResource(R.string.next)
                        else
                            stringResource(R.string.create_my_profile),
                        style = AppTypography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )

                    Spacer(modifier = Modifier.width(8.dp))

                    Icon(
                        imageVector = if (pagerState.currentPage < pageCount - 1)
                            Icons.Default.ArrowForward
                        else
                            Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * Page 1: Brand Story (Ba + Aura)
 */
@Composable
private fun BrandStoryPage(isActive: Boolean) {
    var animateContent by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (isActive) {
            animateContent = false
            kotlinx.coroutines.delay(100)
            animateContent = true
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (animateContent) 1f else 0.8f,
        animationSpec = spring(dampingRatio = 0.8f),
        label = "scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (animateContent) 1f else 0f,
        animationSpec = tween(500),
        label = "alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Logo with glow
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .scale(scale)
                .alpha(alpha)
        ) {
            // Glow effect
            Box(
                modifier = Modifier
                    .size(240.dp)
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AppColors.brandAccent.copy(alpha = 0.3f),
                                AppColors.brandAccent.copy(alpha = 0.1f),
                                Color.Transparent
                            )
                        ),
                        shape = CircleShape
                    )
            )

            Image(
                painter = painterResource(id = R.drawable.logo),
                contentDescription = "Baura",
                modifier = Modifier.size(100.dp)
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        // Ba + Aura text
        Row(
            modifier = Modifier.alpha(alpha),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Ba",
                style = AppTypography.titleMedium,
                color = AppColors.brandAccent
            )
            Text(
                text = " + ",
                style = AppTypography.titleMedium,
                color = AppColors.textTertiary
            )
            Text(
                text = "Aura",
                style = AppTypography.titleMedium,
                color = AppColors.brandAccent
            )
        }

        Text(
            text = "Baura",
            style = AppTypography.displayLarge,
            color = AppColors.textPrimary,
            modifier = Modifier.alpha(alpha)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.onboarding_essence_title),
            style = AppTypography.titleMedium,
            color = AppColors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha(alpha)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.onboarding_essence_description),
            style = AppTypography.bodyMedium,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.alpha(alpha)
        )
    }
}

/**
 * Page 2: Pyramid Education
 */
@Composable
private fun PyramidEducationPage(isActive: Boolean) {
    var animateContent by remember { mutableStateOf(false) }
    var showLayers by remember { mutableStateOf(listOf(false, false, false)) }

    LaunchedEffect(isActive) {
        if (isActive) {
            animateContent = false
            showLayers = listOf(false, false, false)
            kotlinx.coroutines.delay(100)
            animateContent = true
            kotlinx.coroutines.delay(200)
            showLayers = listOf(true, false, false)
            kotlinx.coroutines.delay(150)
            showLayers = listOf(true, true, false)
            kotlinx.coroutines.delay(150)
            showLayers = listOf(true, true, true)
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (animateContent) 1f else 0f,
        animationSpec = tween(500),
        label = "alpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Pyramid layers
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PyramidLayer(
                title = stringResource(R.string.top_notes),
                subtitle = stringResource(R.string.top_notes_duration),
                icon = Icons.Default.Air,
                minWidth = 140.dp,
                alpha = 0.4f,
                visible = showLayers[0]
            )
            PyramidLayer(
                title = stringResource(R.string.heart_notes),
                subtitle = stringResource(R.string.heart_notes_duration),
                icon = Icons.Default.Favorite,
                minWidth = 200.dp,
                alpha = 0.6f,
                visible = showLayers[1]
            )
            PyramidLayer(
                title = stringResource(R.string.base_notes),
                subtitle = stringResource(R.string.base_notes_duration),
                icon = Icons.Default.Landscape,
                minWidth = 260.dp,
                alpha = 0.8f,
                visible = showLayers[2]
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = stringResource(R.string.onboarding_pyramid_title),
            style = AppTypography.displaySmall,
            color = AppColors.textPrimary,
            modifier = Modifier.alpha(alpha)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.onboarding_pyramid_description),
            style = AppTypography.bodyMedium,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            lineHeight = 22.sp,
            modifier = Modifier.alpha(alpha)
        )
    }
}

@Composable
private fun PyramidLayer(
    title: String,
    subtitle: String,
    icon: ImageVector,
    minWidth: androidx.compose.ui.unit.Dp,
    alpha: Float,
    visible: Boolean
) {
    val layerAlpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f),
        label = "layerAlpha"
    )
    val offset by animateFloatAsState(
        targetValue = if (visible) 0f else -10f,
        animationSpec = spring(dampingRatio = 0.8f),
        label = "offset"
    )

    Column(
        modifier = Modifier
            .widthIn(min = minWidth)
            .alpha(layerAlpha)
            .offset(y = offset.dp)
            .background(
                AppColors.brandAccent.copy(alpha = alpha),
                RoundedCornerShape(10.dp)
            )
            .padding(vertical = 12.dp, horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
                tint = AppColors.textPrimary
            )
            Text(
                text = title,
                style = AppTypography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = AppColors.textPrimary
            )
        }
        Text(
            text = subtitle,
            style = AppTypography.bodySmall,
            color = AppColors.textSecondary
        )
    }
}

/**
 * Page 3: Families
 */
@Composable
private fun FamiliesPage(isActive: Boolean) {
    var animateContent by remember { mutableStateOf(false) }
    var showFamilies by remember { mutableStateOf(false) }

    LaunchedEffect(isActive) {
        if (isActive) {
            animateContent = false
            showFamilies = false
            kotlinx.coroutines.delay(100)
            animateContent = true
            kotlinx.coroutines.delay(200)
            showFamilies = true
        }
    }

    val alpha by animateFloatAsState(
        targetValue = if (animateContent) 1f else 0f,
        animationSpec = tween(500),
        label = "alpha"
    )

    val families = listOf(
        Triple(stringResource(R.string.family_citrus), Icons.Default.WbSunny, Color(0xFFF4A836)),
        Triple(stringResource(R.string.family_floral), Icons.Default.LocalFlorist, Color(0xFFE8B4B8)),
        Triple(stringResource(R.string.family_fruity), Icons.Default.Spa, Color(0xFFE07B54)),
        Triple(stringResource(R.string.family_woody), Icons.Default.Park, Color(0xFF8B7355)),
        Triple(stringResource(R.string.family_oriental), Icons.Default.AutoAwesome, Color(0xFFC4A962)),
        Triple(stringResource(R.string.family_spicy), Icons.Default.LocalFireDepartment, Color(0xFFC45C3E)),
        Triple(stringResource(R.string.family_aquatic), Icons.Default.Water, Color(0xFF5BA4C9)),
        Triple(stringResource(R.string.family_green), Icons.Default.Grass, Color(0xFF6B8E4E)),
        Triple(stringResource(R.string.family_gourmand), Icons.Default.Cake, Color(0xFFA67B5B))
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = stringResource(R.string.onboarding_families_title),
            style = AppTypography.displaySmall,
            color = AppColors.textPrimary,
            modifier = Modifier.alpha(alpha)
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Family grid (3x3)
        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            families.chunked(3).forEachIndexed { rowIndex, row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    row.forEachIndexed { colIndex, (name, icon, color) ->
                        val index = rowIndex * 3 + colIndex
                        val familyAlpha by animateFloatAsState(
                            targetValue = if (showFamilies) 1f else 0f,
                            animationSpec = tween(
                                durationMillis = 300,
                                delayMillis = index * 60
                            ),
                            label = "family$index"
                        )
                        val familyScale by animateFloatAsState(
                            targetValue = if (showFamilies) 1f else 0.8f,
                            animationSpec = spring(dampingRatio = 0.7f),
                            label = "familyScale$index"
                        )

                        FamilyBubble(
                            name = name,
                            icon = icon,
                            color = color,
                            modifier = Modifier
                                .weight(1f)
                                .alpha(familyAlpha)
                                .scale(familyScale)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(R.string.onboarding_families_description),
            style = AppTypography.bodyMedium,
            color = AppColors.textSecondary,
            textAlign = TextAlign.Center,
            modifier = Modifier.alpha(alpha)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.onboarding_discover_yours),
            style = AppTypography.labelLarge,
            color = AppColors.textPrimary,
            modifier = Modifier.alpha(alpha)
        )
    }
}

@Composable
private fun FamilyBubble(
    name: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .background(color.copy(alpha = 0.2f), CircleShape)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                tint = color,
                modifier = Modifier.size(24.dp)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = name,
            style = AppTypography.labelSmall,
            color = AppColors.textPrimary,
            textAlign = TextAlign.Center
        )
    }
}
