package com.jrlabs.baura.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * CacheStatsViewModel - ViewModel for cache statistics screen
 * Equivalent to CacheStatsView state management in iOS
 */
data class CacheStatsUiState(
    val isLoading: Boolean = true,
    val cacheSize: Long = 0,
    val formattedCacheSize: String = "0 KB",
    val perfumeCount: Int = 0,
    val lastSyncDate: Long? = null,
    val formattedLastSync: String = "Nunca"
)

@HiltViewModel
class CacheStatsViewModel @Inject constructor(
    private val cacheManager: CacheManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(CacheStatsUiState())
    val uiState: StateFlow<CacheStatsUiState> = _uiState.asStateFlow()

    init {
        loadStats()
    }

    fun loadStats() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }

            try {
                // Get cache size
                val cacheSize = cacheManager.getCacheSize()
                val formattedSize = formatBytes(cacheSize)

                // Get last sync timestamp
                val lastSync = cacheManager.getLastSyncTimestamp()
                val formattedLastSync = formatDate(lastSync)

                // Get perfume count from metadata
                val metadata = cacheManager.load<List<PerfumeMetadata>>(
                    CacheManager.KEY_PERFUME_METADATA
                )
                val perfumeCount = metadata?.size ?: 0

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        cacheSize = cacheSize,
                        formattedCacheSize = formattedSize,
                        perfumeCount = perfumeCount,
                        lastSyncDate = lastSync,
                        formattedLastSync = formattedLastSync
                    )
                }

                AppLogger.Cache.info("Cache stats loaded - Size: $formattedSize, Perfumes: $perfumeCount, Last Sync: $formattedLastSync")
            } catch (e: Exception) {
                AppLogger.Cache.error("Failed to load cache stats", e)
                _uiState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun formatBytes(bytes: Long): String {
        return when {
            bytes == 0L -> "0 KB"
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> "${bytes / 1024} KB"
            bytes < 1024 * 1024 * 1024 -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    private fun formatDate(timestamp: Long?): String {
        if (timestamp == null) return "Nunca"

        val now = System.currentTimeMillis()
        val interval = (now - timestamp) / 1000 // seconds

        return when {
            // Less than 1 minute
            interval < 60 -> "Hace unos segundos"
            // Less than 1 hour
            interval < 3600 -> {
                val minutes = (interval / 60).toInt()
                "Hace $minutes min"
            }
            // Less than 24 hours
            interval < 86400 -> {
                val hours = (interval / 3600).toInt()
                "Hace ${hours}h"
            }
            // Less than 7 days
            interval < 604800 -> {
                val days = (interval / 86400).toInt()
                "Hace $days día${if (days == 1) "" else "s"}"
            }
            // More than 7 days - show date
            else -> {
                val formatter = SimpleDateFormat("dd/MM/yy", Locale("es", "ES"))
                formatter.format(Date(timestamp))
            }
        }
    }
}
