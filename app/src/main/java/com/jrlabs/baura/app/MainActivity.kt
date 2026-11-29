package com.jrlabs.baura.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.remote.AppStartupService
import com.jrlabs.baura.ui.navigation.BauraNavHost
import com.jrlabs.baura.ui.navigation.DeepLinkHandler
import com.jrlabs.baura.ui.navigation.hasDeepLink
import com.jrlabs.baura.ui.theme.BauraTheme
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Main Activity - Entry point for the app
 * Equivalent to ContentView in SwiftUI
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "MainActivity"
    }

    @Inject
    lateinit var launchCoordinator: AppLaunchCoordinator

    @Inject
    lateinit var metadataIndexManager: MetadataIndexManager

    @Inject
    lateinit var appStartupService: AppStartupService

    @Inject
    lateinit var deepLinkHandler: DeepLinkHandler

    @Inject
    lateinit var emailVerificationMonitor: com.jrlabs.baura.data.remote.EmailVerificationMonitor

    // Track pending deep link to process after app is ready
    private var pendingDeepLink by mutableStateOf<DeepLinkHandler.DeepLinkDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Install splash screen before super.onCreate()
        val splashScreen = installSplashScreen()

        // Keep splash screen visible until we're ready
        splashScreen.setKeepOnScreenCondition {
            false // We handle our own animated splash
        }

        // Remove exit animation for seamless transition to AnimatedSplashScreen
        splashScreen.setOnExitAnimationListener { splashScreenView ->
            splashScreenView.remove()
        }

        super.onCreate(savedInstanceState)

        // Handle deep link from launch intent
        handleDeepLink(intent)

        // Enable edge-to-edge display
        enableEdgeToEdge()

        setContent {
            BauraTheme {
                Surface(
                    modifier = Modifier.fillMaxSize()
                ) {
                    BauraNavHost(
                        launchCoordinator = launchCoordinator,
                        metadataIndexManager = metadataIndexManager,
                        appStartupService = appStartupService,
                        emailVerificationMonitor = emailVerificationMonitor,
                        pendingDeepLink = pendingDeepLink,
                        onDeepLinkHandled = { pendingDeepLink = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Handle deep link when app is already running
        handleDeepLink(intent)
    }

    private fun handleDeepLink(intent: Intent?) {
        if (intent?.hasDeepLink() == true) {
            AppLogger.debug(TAG, "Received deep link: ${intent.data}")
            pendingDeepLink = deepLinkHandler.parseIntent(intent)
        }
    }
}
