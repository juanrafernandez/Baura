package com.jrlabs.baura.navigation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.jrlabs.baura.ui.navigation.Screen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented tests for navigation
 */
@RunWith(AndroidJUnit4::class)
class NavigationTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun screen_routes_are_valid() {
        // Verify all screen routes are properly formatted
        val routes = listOf(
            Screen.Splash.route,
            Screen.Onboarding.route,
            Screen.Login.route,
            Screen.Register.route,
            Screen.Main.route,
            Screen.AllTriedPerfumes.route,
            Screen.AllWishlist.route
        )

        routes.forEach { route ->
            assert(route.isNotEmpty()) { "Route should not be empty" }
            assert(!route.contains(" ")) { "Route should not contain spaces: $route" }
        }
    }

    @Test
    fun perfumeDetail_route_creation_is_valid() {
        val perfumeId = "test-perfume-123"
        val route = Screen.PerfumeDetail.createRoute(perfumeId)

        assert(route.contains(perfumeId)) { "Route should contain perfume ID" }
        assert(route.startsWith("perfume_detail/")) { "Route should start with perfume_detail/" }
    }

    @Test
    fun perfumeEvaluation_route_with_editing_flag_is_valid() {
        val perfumeId = "test-perfume-456"

        val routeNotEditing = Screen.PerfumeEvaluation.createRoute(perfumeId, isEditing = false)
        val routeEditing = Screen.PerfumeEvaluation.createRoute(perfumeId, isEditing = true)

        assert(routeNotEditing.contains("isEditing=false")) { "Route should contain isEditing=false" }
        assert(routeEditing.contains("isEditing=true")) { "Route should contain isEditing=true" }
    }
}
