package com.jrlabs.baura.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.navigation.NavHostController
import com.jrlabs.baura.utils.AppLogger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DeepLinkHandler - Handles deep links and universal links
 * Equivalent to DeepLinkHandler in iOS
 *
 * Supported deep links:
 * - baura://perfume/{perfumeId} - Open perfume detail
 * - baura://profile - Open profile/test tab
 * - baura://explore - Open explore tab
 * - baura://library - Open library tab
 * - baura://settings - Open settings
 * - https://baura.app/perfume/{perfumeId} - Universal link for perfume
 */
@Singleton
class DeepLinkHandler @Inject constructor() {

    companion object {
        private const val TAG = "DeepLinkHandler"

        // Deep link schemes
        const val SCHEME_APP = "baura"
        const val SCHEME_HTTPS = "https"

        // Hosts
        const val HOST_APP = "baura.app"
        const val HOST_WWW = "www.baura.app"

        // Paths
        const val PATH_PERFUME = "perfume"
        const val PATH_PROFILE = "profile"
        const val PATH_EXPLORE = "explore"
        const val PATH_LIBRARY = "library"
        const val PATH_SETTINGS = "settings"
        const val PATH_TEST = "test"
        const val PATH_WISHLIST = "wishlist"
        const val PATH_TRIED = "tried"
    }

    /**
     * Deep link destination
     */
    sealed class DeepLinkDestination {
        data class PerfumeDetail(val perfumeId: String) : DeepLinkDestination()
        data object Profile : DeepLinkDestination()
        data object Explore : DeepLinkDestination()
        data object Library : DeepLinkDestination()
        data object Settings : DeepLinkDestination()
        data object Test : DeepLinkDestination()
        data object Wishlist : DeepLinkDestination()
        data object TriedPerfumes : DeepLinkDestination()
        data object Unknown : DeepLinkDestination()
    }

    /**
     * Parse intent to extract deep link destination
     */
    fun parseIntent(intent: Intent?): DeepLinkDestination? {
        if (intent == null) return null

        val uri = intent.data ?: return null
        return parseUri(uri)
    }

    /**
     * Parse URI to deep link destination
     */
    fun parseUri(uri: Uri): DeepLinkDestination {
        AppLogger.debug(TAG, "Parsing deep link: $uri")

        val pathSegments = uri.pathSegments
        val isAppScheme = uri.scheme == SCHEME_APP

        return when {
            // baura://perfume/{id} - app scheme: host is "perfume", path has ID
            isAppScheme && uri.host == PATH_PERFUME && pathSegments.isNotEmpty() -> {
                val perfumeId = pathSegments[0]
                AppLogger.debug(TAG, "Deep link to perfume: $perfumeId")
                DeepLinkDestination.PerfumeDetail(perfumeId)
            }

            // https://baura.app/perfume/{id} - http scheme: path has "perfume/{id}"
            !isAppScheme && pathSegments.firstOrNull() == PATH_PERFUME && pathSegments.size >= 2 -> {
                val perfumeId = pathSegments[1]
                AppLogger.debug(TAG, "Deep link to perfume: $perfumeId")
                DeepLinkDestination.PerfumeDetail(perfumeId)
            }

            // baura://profile or https://baura.app/profile
            pathSegments.firstOrNull() == PATH_PROFILE ||
            uri.host == PATH_PROFILE -> {
                AppLogger.debug(TAG, "Deep link to profile")
                DeepLinkDestination.Profile
            }

            // baura://explore
            pathSegments.firstOrNull() == PATH_EXPLORE ||
            uri.host == PATH_EXPLORE -> {
                AppLogger.debug(TAG, "Deep link to explore")
                DeepLinkDestination.Explore
            }

            // baura://library
            pathSegments.firstOrNull() == PATH_LIBRARY ||
            uri.host == PATH_LIBRARY -> {
                AppLogger.debug(TAG, "Deep link to library")
                DeepLinkDestination.Library
            }

            // baura://settings
            pathSegments.firstOrNull() == PATH_SETTINGS ||
            uri.host == PATH_SETTINGS -> {
                AppLogger.debug(TAG, "Deep link to settings")
                DeepLinkDestination.Settings
            }

            // baura://test
            pathSegments.firstOrNull() == PATH_TEST ||
            uri.host == PATH_TEST -> {
                AppLogger.debug(TAG, "Deep link to test")
                DeepLinkDestination.Test
            }

            // baura://wishlist
            pathSegments.firstOrNull() == PATH_WISHLIST ||
            uri.host == PATH_WISHLIST -> {
                AppLogger.debug(TAG, "Deep link to wishlist")
                DeepLinkDestination.Wishlist
            }

            // baura://tried
            pathSegments.firstOrNull() == PATH_TRIED ||
            uri.host == PATH_TRIED -> {
                AppLogger.debug(TAG, "Deep link to tried perfumes")
                DeepLinkDestination.TriedPerfumes
            }

            else -> {
                AppLogger.warning(TAG, "Unknown deep link: $uri")
                DeepLinkDestination.Unknown
            }
        }
    }

    /**
     * Navigate to deep link destination
     */
    fun navigateToDestination(
        navController: NavHostController,
        destination: DeepLinkDestination,
        onTabChange: ((Int) -> Unit)? = null
    ) {
        when (destination) {
            is DeepLinkDestination.PerfumeDetail -> {
                navController.navigate(Screen.PerfumeDetail.createRoute(destination.perfumeId))
            }

            is DeepLinkDestination.Profile -> {
                // Navigate to main and switch to profile/test tab (index 1)
                onTabChange?.invoke(1)
            }

            is DeepLinkDestination.Explore -> {
                // Navigate to main and switch to explore tab (index 2)
                onTabChange?.invoke(2)
            }

            is DeepLinkDestination.Library -> {
                // Navigate to main and switch to library tab (index 3)
                onTabChange?.invoke(3)
            }

            is DeepLinkDestination.Settings -> {
                // Navigate to main and switch to settings tab (index 4)
                onTabChange?.invoke(4)
            }

            is DeepLinkDestination.Test -> {
                // Same as profile for now
                onTabChange?.invoke(1)
            }

            is DeepLinkDestination.Wishlist -> {
                navController.navigate(Screen.AllWishlist.route)
            }

            is DeepLinkDestination.TriedPerfumes -> {
                navController.navigate(Screen.AllTriedPerfumes.route)
            }

            is DeepLinkDestination.Unknown -> {
                // Do nothing
            }
        }
    }

    /**
     * Create a shareable deep link for a perfume
     */
    fun createPerfumeDeepLink(perfumeId: String): Uri {
        return Uri.Builder()
            .scheme(SCHEME_HTTPS)
            .authority(HOST_APP)
            .appendPath(PATH_PERFUME)
            .appendPath(perfumeId)
            .build()
    }

    /**
     * Create an app-internal deep link
     */
    fun createAppDeepLink(path: String, id: String? = null): Uri {
        return Uri.Builder()
            .scheme(SCHEME_APP)
            .authority(path)
            .apply {
                if (id != null) appendPath(id)
            }
            .build()
    }
}

/**
 * Extension to check if intent has a deep link
 */
fun Intent.hasDeepLink(): Boolean {
    return data != null && (
        data?.scheme == DeepLinkHandler.SCHEME_APP ||
        (data?.scheme == DeepLinkHandler.SCHEME_HTTPS &&
            (data?.host == DeepLinkHandler.HOST_APP || data?.host == DeepLinkHandler.HOST_WWW))
    )
}
