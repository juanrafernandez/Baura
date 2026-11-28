package com.jrlabs.baura.ui.navigation

import androidx.compose.animation.*
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.navigation.NavBackStackEntry

/**
 * NavigationTransitions - Defines animation transitions for navigation
 * Equivalent to iOS navigation transitions
 */
object NavigationTransitions {

    // Animation durations
    private const val DURATION_STANDARD = 300
    private const val DURATION_FAST = 200
    private const val DURATION_SLOW = 400

    /**
     * Slide from right (iOS push style)
     */
    val slideFromRight: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Left,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(DURATION_STANDARD))
    }

    val slideToRight: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Right,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(DURATION_STANDARD))
    }

    /**
     * Slide from left (iOS pop style)
     */
    val slideFromLeft: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Right,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(DURATION_STANDARD))
    }

    val slideToLeft: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Left,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(DURATION_STANDARD))
    }

    /**
     * Slide from bottom (modal style)
     */
    val slideFromBottom: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        slideIntoContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Up,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(DURATION_FAST))
    }

    val slideToBottom: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        slideOutOfContainer(
            towards = AnimatedContentTransitionScope.SlideDirection.Down,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(DURATION_FAST))
    }

    /**
     * Fade transition
     */
    val fadeIn: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        androidx.compose.animation.fadeIn(
            animationSpec = tween(DURATION_STANDARD)
        )
    }

    val fadeOut: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        androidx.compose.animation.fadeOut(
            animationSpec = tween(DURATION_STANDARD)
        )
    }

    /**
     * Scale + Fade (detail screen style)
     */
    val scaleIn: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        scaleIn(
            initialScale = 0.92f,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + androidx.compose.animation.fadeIn(
            animationSpec = tween(DURATION_FAST)
        )
    }

    val scaleOut: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        scaleOut(
            targetScale = 0.92f,
            animationSpec = tween(DURATION_STANDARD, easing = FastOutSlowInEasing)
        ) + androidx.compose.animation.fadeOut(
            animationSpec = tween(DURATION_FAST)
        )
    }

    /**
     * Hold (keep current screen visible during transition)
     */
    val hold: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        androidx.compose.animation.fadeOut(
            animationSpec = tween(1)
        )
    }

    /**
     * No animation
     */
    val none: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        EnterTransition.None
    }

    val noneExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        ExitTransition.None
    }
}

/**
 * Predefined transition configurations for different navigation scenarios
 */
object NavTransitionConfig {

    /**
     * Standard push/pop (like iOS navigation controller)
     */
    data object Push {
        val enter = NavigationTransitions.slideFromRight
        val exit = NavigationTransitions.hold
        val popEnter = NavigationTransitions.slideFromLeft
        val popExit = NavigationTransitions.slideToRight
    }

    /**
     * Modal presentation (slide from bottom)
     */
    data object Modal {
        val enter = NavigationTransitions.slideFromBottom
        val exit = NavigationTransitions.fadeOut
        val popEnter = NavigationTransitions.fadeIn
        val popExit = NavigationTransitions.slideToBottom
    }

    /**
     * Detail screen (scale + fade)
     */
    data object Detail {
        val enter = NavigationTransitions.scaleIn
        val exit = NavigationTransitions.hold
        val popEnter = NavigationTransitions.fadeIn
        val popExit = NavigationTransitions.scaleOut
    }

    /**
     * Tab switch (fade only)
     */
    data object Tab {
        val enter = NavigationTransitions.fadeIn
        val exit = NavigationTransitions.fadeOut
        val popEnter = NavigationTransitions.fadeIn
        val popExit = NavigationTransitions.fadeOut
    }

    /**
     * Instant (no animation)
     */
    data object Instant {
        val enter = NavigationTransitions.none
        val exit = NavigationTransitions.noneExit
        val popEnter = NavigationTransitions.none
        val popExit = NavigationTransitions.noneExit
    }
}
