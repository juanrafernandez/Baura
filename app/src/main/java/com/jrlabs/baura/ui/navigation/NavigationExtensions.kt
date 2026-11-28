package com.jrlabs.baura.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Navigation Extensions and Helpers
 * Provides type-safe navigation utilities
 */

/**
 * Navigate to a route with standard options
 */
fun NavController.navigateTo(
    route: String,
    popUpToStart: Boolean = false,
    singleTop: Boolean = true
) {
    navigate(route) {
        if (popUpToStart) {
            popUpTo(graph.findStartDestination().id) {
                saveState = true
            }
        }
        launchSingleTop = singleTop
        restoreState = true
    }
}

/**
 * Navigate to a Screen with standard options
 */
fun NavController.navigateTo(
    screen: Screen,
    popUpToStart: Boolean = false,
    singleTop: Boolean = true
) {
    navigateTo(screen.route, popUpToStart, singleTop)
}

/**
 * Navigate and clear the back stack up to a specific route
 */
fun NavController.navigateAndClear(route: String, inclusive: Boolean = true) {
    navigate(route) {
        popUpTo(0) { this.inclusive = inclusive }
        launchSingleTop = true
    }
}

/**
 * Navigate back with result
 */
fun <T> NavController.navigateBackWithResult(key: String, result: T) {
    previousBackStackEntry?.savedStateHandle?.set(key, result)
    popBackStack()
}

/**
 * Get result from navigation
 */
@Composable
fun <T> NavController.getResultOnce(key: String, onResult: (T) -> Unit) {
    val result by currentBackStackEntry
        ?.savedStateHandle
        ?.getStateFlow<T?>(key, null)
        ?.collectAsStateWithLifecycle() ?: return

    LaunchedEffect(result) {
        result?.let {
            onResult(it)
            currentBackStackEntry?.savedStateHandle?.remove<T>(key)
        }
    }
}

/**
 * Check if can navigate back
 */
fun NavController.canGoBack(): Boolean {
    return previousBackStackEntry != null
}

/**
 * Get current route
 */
fun NavController.getCurrentRoute(): String? {
    return currentBackStackEntry?.destination?.route
}

/**
 * Check if current route matches
 */
fun NavController.isCurrentRoute(route: String): Boolean {
    return getCurrentRoute()?.startsWith(route.substringBefore("/")) == true
}

/**
 * Navigate to perfume detail
 */
fun NavController.navigateToPerfumeDetail(perfumeId: String) {
    navigate(Screen.PerfumeDetail.createRoute(perfumeId))
}

/**
 * Navigate to evaluation
 */
fun NavController.navigateToEvaluation(perfumeId: String, isEditing: Boolean = false) {
    navigate(Screen.PerfumeEvaluation.createRoute(perfumeId, isEditing))
}

/**
 * Navigate to tab with bottom navigation behavior
 */
fun NavController.navigateToTab(route: String) {
    navigate(route) {
        // Pop up to the start destination of the graph to avoid building up a large stack
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        // Avoid multiple copies of the same destination when reselecting the same item
        launchSingleTop = true
        // Restore state when reselecting a previously selected item
        restoreState = true
    }
}

/**
 * Safe back navigation that handles edge cases
 */
fun NavController.safePopBackStack(): Boolean {
    return if (canGoBack()) {
        popBackStack()
    } else {
        false
    }
}

/**
 * Navigation Result Keys
 */
object NavResultKeys {
    const val PERFUME_UPDATED = "perfume_updated"
    const val PROFILE_CREATED = "profile_created"
    const val EVALUATION_COMPLETED = "evaluation_completed"
    const val FILTER_APPLIED = "filter_applied"
}

/**
 * One-time navigation event handler
 * Use this to handle navigation events from ViewModels
 */
class NavigationEventHandler {
    private val _navigationEvent = MutableSharedFlow<NavigationEvent>()
    val navigationEvent: SharedFlow<NavigationEvent> = _navigationEvent.asSharedFlow()

    suspend fun emit(event: NavigationEvent) {
        _navigationEvent.emit(event)
    }
}

/**
 * Navigation events that can be triggered from ViewModels
 */
sealed class NavigationEvent {
    data class NavigateTo(val route: String) : NavigationEvent()
    data class NavigateToScreen(val screen: Screen) : NavigationEvent()
    data object NavigateBack : NavigationEvent()
    data class NavigateBackWithResult<T>(val key: String, val result: T) : NavigationEvent()
    data class NavigateAndClear(val route: String) : NavigationEvent()
}

/**
 * Composable to observe navigation events
 */
@Composable
fun ObserveNavigationEvents(
    navController: NavHostController,
    handler: NavigationEventHandler
) {
    val event by handler.navigationEvent.collectAsStateWithLifecycle(initialValue = null)

    LaunchedEffect(event) {
        when (val navEvent = event) {
            is NavigationEvent.NavigateTo -> {
                navController.navigate(navEvent.route)
            }
            is NavigationEvent.NavigateToScreen -> {
                navController.navigate(navEvent.screen.route)
            }
            is NavigationEvent.NavigateBack -> {
                navController.popBackStack()
            }
            is NavigationEvent.NavigateBackWithResult<*> -> {
                navController.navigateBackWithResult(navEvent.key, navEvent.result)
            }
            is NavigationEvent.NavigateAndClear -> {
                navController.navigateAndClear(navEvent.route)
            }
            null -> { /* Initial state, do nothing */ }
        }
    }
}

/**
 * Builder for navigation options
 */
fun navOptions(builder: NavOptionsBuilder.() -> Unit): NavOptionsBuilder.() -> Unit = builder

/**
 * Common navigation option presets
 */
object NavOptions {
    val singleTop: NavOptionsBuilder.() -> Unit = {
        launchSingleTop = true
    }

    val clearStack: NavOptionsBuilder.() -> Unit = {
        popUpTo(0) { inclusive = true }
        launchSingleTop = true
    }

    fun popUpTo(route: String, inclusive: Boolean = false): NavOptionsBuilder.() -> Unit = {
        popUpTo(route) { this.inclusive = inclusive }
        launchSingleTop = true
    }
}
