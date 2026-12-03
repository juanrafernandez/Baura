package com.jrlabs.baura.ui.screens.splash

import androidx.compose.animation.core.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.R
import com.jrlabs.baura.ui.theme.AppColors
import com.jrlabs.baura.ui.theme.AppTypography
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.delay

/**
 * AnimatedSplashScreen - Equivalent to AnimatedSplashView.swift
 * Pantalla de splash animada con logo y letras que aparecen secuencialmente
 */
@Composable
fun AnimatedSplashScreen(
    isDataLoaded: Boolean = false,
    onAnimationComplete: () -> Unit
) {
    // Configuration - matching iOS AnimatedSplashView.swift
    val appName = "Baura"
    val letterStartDelayMs = 300L      // iOS: startDelay = 0.3
    val letterDelayMs = 120L           // iOS: letterDelay = 0.12
    val minimumDisplayTimeMs = 2000L   // iOS: minimumDisplayTime = 2.0
    val logoSize = 214.dp              // Adjusted for system splash scaling

    // State
    var letterVisibilities by remember { mutableStateOf(List(appName.length) { false }) }
    var animationFinished by remember { mutableStateOf(false) }
    var showLoadingDots by remember { mutableStateOf(false) }

    // Heartbeat animation for logo
    val infiniteTransition = rememberInfiniteTransition(label = "heartbeat")
    val heartbeatScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = EaseInOut),
            repeatMode = RepeatMode.Reverse
        ),
        label = "heartbeatScale"
    )

    // Letter animations
    val letterAnimations = appName.indices.map { index ->
        val visible = letterVisibilities.getOrElse(index) { false }
        animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "letter$index"
        )
    }

    // Letter offset animations
    val letterOffsets = appName.indices.map { index ->
        val visible = letterVisibilities.getOrElse(index) { false }
        animateFloatAsState(
            targetValue = if (visible) 0f else 12f,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow
            ),
            label = "letterOffset$index"
        )
    }

    // Main animation sequence
    LaunchedEffect(Unit) {
        // Animate letters sequentially
        delay(letterStartDelayMs)
        for (index in appName.indices) {
            delay(letterDelayMs)
            letterVisibilities = letterVisibilities.toMutableList().apply {
                this[index] = true
            }
        }

        // Wait for minimum display time
        delay(minimumDisplayTimeMs - letterStartDelayMs - (letterDelayMs * appName.length))

        animationFinished = true
    }

    // Show loading dots if data isn't ready after animation
    LaunchedEffect(animationFinished, isDataLoaded) {
        if (animationFinished && !isDataLoaded) {
            delay(500)
            showLoadingDots = true
        }
    }

    // Complete when both animation finished AND data loaded
    LaunchedEffect(animationFinished, isDataLoaded) {
        if (animationFinished && isDataLoaded) {
            AppLogger.debug("Splash", ">>> Animation COMPLETE at ${System.currentTimeMillis()}")
            delay(300) // Brief pause before transition
            onAnimationComplete()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.launchScreenBackground)
    ) {
        // Logo centered exactly like system splash (stays in same position during transition)
        Image(
            painter = painterResource(id = R.drawable.logo),
            contentDescription = "Baura Logo",
            modifier = Modifier
                .size(logoSize)
                .scale(if (showLoadingDots) heartbeatScale else 1f)
                .align(Alignment.Center)
        )

        // App name positioned below logo center
        Row(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (logoSize / 2) + 16.dp),  // Below logo with spacing
            horizontalArrangement = Arrangement.Center
        ) {
            appName.forEachIndexed { index, letter ->
                Text(
                    text = letter.toString(),
                    style = AppTypography.displayMedium.copy(
                        fontSize = 38.sp,
                        fontWeight = FontWeight.Light
                    ),
                    color = AppColors.brandAccent,
                    modifier = Modifier
                        .alpha(letterAnimations[index].value)
                        .offset(y = letterOffsets[index].value.dp)
                )
            }
        }

        // Loading indicator (shown only when waiting for data)
        if (showLoadingDots) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = 80.dp),
                contentAlignment = Alignment.BottomCenter
            ) {
                LoadingDotsView()
            }
        }
    }
}

/**
 * Loading dots animation
 */
@Composable
internal fun LoadingDotsView() {
    val dotCount = 3
    val infiniteTransition = rememberInfiniteTransition(label = "dots")

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(dotCount) { index ->
            val scale by infiniteTransition.animateFloat(
                initialValue = 0.5f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(500, easing = EaseInOut, delayMillis = index * 150),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot$index"
            )

            Box(
                modifier = Modifier
                    .size(8.dp)
                    .scale(scale)
                    .background(AppColors.brandAccent, shape = CircleShape)
            )
        }
    }
}
