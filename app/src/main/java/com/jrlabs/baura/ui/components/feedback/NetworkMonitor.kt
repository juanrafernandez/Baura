package com.jrlabs.baura.ui.components.feedback

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * NetworkState - Represents the current network connectivity state
 */
data class NetworkState(
    val isConnected: Boolean = true,
    val isWifi: Boolean = false,
    val isCellular: Boolean = false,
    val isMetered: Boolean = false
) {
    val connectionDescription: String
        get() = when {
            !isConnected -> "Sin conexión"
            isWifi -> "WiFi"
            isCellular -> "Datos móviles"
            else -> "Conectado"
        }

    val isGoodForHeavyOperations: Boolean
        get() = isConnected && !isMetered
}

/**
 * NetworkMonitor - Monitor network connectivity using ConnectivityManager
 * Equivalent to NetworkMonitor.swift in iOS
 */
class NetworkMonitor(private val context: Context) {

    companion object {
        private const val TAG = "NetworkMonitor"
    }

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /**
     * Get current network state
     */
    fun getCurrentState(): NetworkState {
        val network = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(network)

        return if (capabilities != null) {
            NetworkState(
                isConnected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                isWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                isCellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            )
        } else {
            NetworkState(isConnected = false)
        }
    }

    /**
     * Observe network state changes as a Flow
     */
    fun observeNetworkState(): Flow<NetworkState> = callbackFlow {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val capabilities = connectivityManager.getNetworkCapabilities(network)
                val state = if (capabilities != null) {
                    NetworkState(
                        isConnected = true,
                        isWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                        isCellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                        isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                    )
                } else {
                    NetworkState(isConnected = true)
                }
                trySend(state)
                AppLogger.debug(TAG, "Network available: ${state.connectionDescription}")
            }

            override fun onLost(network: Network) {
                trySend(NetworkState(isConnected = false))
                AppLogger.debug(TAG, "Network lost")
            }

            override fun onCapabilitiesChanged(
                network: Network,
                capabilities: NetworkCapabilities
            ) {
                val state = NetworkState(
                    isConnected = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                    isWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
                    isCellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
                    isMetered = !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
                )
                trySend(state)
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        connectivityManager.registerNetworkCallback(request, callback)

        // Send initial state
        trySend(getCurrentState())

        awaitClose {
            connectivityManager.unregisterNetworkCallback(callback)
        }
    }.distinctUntilChanged()
}

/**
 * rememberNetworkState - Remember network state as Compose state
 */
@Composable
fun rememberNetworkState(): NetworkState {
    val context = LocalContext.current
    val networkMonitor = remember { NetworkMonitor(context) }

    var networkState by remember { mutableStateOf(networkMonitor.getCurrentState()) }

    LaunchedEffect(Unit) {
        networkMonitor.observeNetworkState().collect { state ->
            networkState = state
        }
    }

    return networkState
}

/**
 * NetworkStatusBanner - Banner shown automatically when there's no connection
 * Equivalent to NetworkStatusBanner in iOS
 */
@Composable
fun NetworkStatusBanner(
    networkState: NetworkState,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !networkState.isConnected,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFF9800)) // Orange
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📶",
                fontSize = 18.sp
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Sin Conexión",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Usando datos guardados",
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
            }
        }
    }
}

/**
 * NetworkStatusBannerEnhanced - Enhanced banner with refresh option
 */
@Composable
fun NetworkStatusBannerEnhanced(
    networkState: NetworkState,
    modifier: Modifier = Modifier,
    onRefresh: (() -> Unit)? = null
) {
    var isRefreshing by remember { mutableStateOf(false) }

    AnimatedVisibility(
        visible = !networkState.isConnected,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFFF9800))
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "📶",
                fontSize = 18.sp
            )

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = "Sin Conexión",
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Text(
                    text = networkState.connectionDescription,
                    color = Color.White.copy(alpha = 0.9f),
                    fontSize = 12.sp
                )
            }

            // Refresh button
            onRefresh?.let { refresh ->
                if (isRefreshing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    IconButton(
                        onClick = {
                            isRefreshing = true
                            refresh()
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text(
                            text = "🔄",
                            fontSize = 18.sp
                        )
                    }
                }
            }
        }
    }

    // Reset refreshing state after delay
    LaunchedEffect(isRefreshing) {
        if (isRefreshing) {
            delay(1500)
            isRefreshing = false
        }
    }
}

/**
 * Modifier extension to add network status banner to any composable
 */
@Composable
fun Modifier.withNetworkBanner(networkState: NetworkState): Modifier {
    return this.then(Modifier)
}
