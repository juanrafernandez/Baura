package com.jrlabs.baura.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.auth.FirebaseAuth
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.UserService
import com.jrlabs.baura.data.remote.WishlistService
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * SettingsViewModel - Manages settings screen state
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authService: AuthService,
    private val userService: UserService,
    private val cacheManager: CacheManager,
    private val metadataIndexManager: MetadataIndexManager,
    private val triedPerfumeService: TriedPerfumeService,
    private val wishlistService: WishlistService,
    private val profileService: ProfileService
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val json = Json { prettyPrint = true }

    init {
        loadData()
    }

    private fun loadData() {
        viewModelScope.launch {
            // Load user info
            userService.getCurrentUserFlow().collect { user ->
                _uiState.update {
                    it.copy(
                        userName = user?.displayName,
                        userEmail = user?.email,
                        photoUrl = user?.photoURL
                    )
                }
            }
        }

        viewModelScope.launch {
            // Load cache size
            val size = cacheManager.getFormattedCacheSize()
            _uiState.update { it.copy(cacheSize = size) }
        }

        // Load stats counts
        loadStatsCounts()

        // Get last sync time
        loadLastSyncTime()

        // Get app version
        try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            @Suppress("DEPRECATION")
            val versionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                packageInfo.versionCode.toLong()
            }
            val version = "${packageInfo.versionName} ($versionCode)"
            _uiState.update { it.copy(appVersion = version) }
        } catch (e: PackageManager.NameNotFoundException) {
            _uiState.update { it.copy(appVersion = "1.0.0") }
        }
    }

    private fun loadStatsCounts() {
        viewModelScope.launch {
            try {
                val triedPerfumes = triedPerfumeService.getTriedPerfumes()
                _uiState.update { it.copy(triedCount = triedPerfumes.size) }
            } catch (e: Exception) {
                AppLogger.error("SettingsViewModel", "Failed to load tried count", e)
            }
        }

        viewModelScope.launch {
            try {
                val wishlist = wishlistService.getWishlist()
                _uiState.update { it.copy(wishlistCount = wishlist.size) }
            } catch (e: Exception) {
                AppLogger.error("SettingsViewModel", "Failed to load wishlist count", e)
            }
        }

        viewModelScope.launch {
            try {
                val profiles = profileService.getProfiles()
                _uiState.update { it.copy(profilesCount = profiles.size) }
            } catch (e: Exception) {
                AppLogger.error("SettingsViewModel", "Failed to load profiles count", e)
            }
        }
    }

    private fun loadLastSyncTime() {
        viewModelScope.launch {
            try {
                val lastSync = cacheManager.getLastSyncTimestamp()
                val syncText = if (lastSync != null && lastSync > 0) {
                    val dateFormat = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault())
                    dateFormat.format(Date(lastSync))
                } else {
                    "No sincronizado"
                }
                _uiState.update { it.copy(lastSyncTime = syncText) }
            } catch (e: Exception) {
                AppLogger.error("SettingsViewModel", "Failed to load last sync time", e)
            }
        }
    }

    fun signOut() {
        authService.signOut()
    }

    fun deleteAccount() {
        viewModelScope.launch {
            authService.deleteAccount()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true) }
            try {
                cacheManager.clearCache()
                metadataIndexManager.clearMemory()
                val size = cacheManager.getFormattedCacheSize()
                _uiState.update { it.copy(cacheSize = size, isClearingCache = false) }
            } catch (e: Exception) {
                AppLogger.error("SettingsViewModel", "Failed to clear cache", e)
                _uiState.update { it.copy(isClearingCache = false) }
            }
        }
    }

    /**
     * Export user data to JSON file and share it
     */
    fun exportUserData(onResult: (Uri?) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true, exportError = null) }

            try {
                val exportData = buildExportData()

                // Save to file
                val dateFormat = SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.getDefault())
                val fileName = "baura_datos_${dateFormat.format(Date())}.json"

                val exportDir = File(context.cacheDir, "exports")
                exportDir.mkdirs()

                val file = File(exportDir, fileName)
                file.writeText(json.encodeToString(exportData))

                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )

                _uiState.update { it.copy(isExporting = false) }
                onResult(uri)

                AppLogger.info("Settings", "Data exported successfully: $fileName")

            } catch (e: Exception) {
                AppLogger.error("Settings", "Error exporting data", e)
                _uiState.update {
                    it.copy(
                        isExporting = false,
                        exportError = e.message ?: "Error al exportar datos"
                    )
                }
                onResult(null)
            }
        }
    }

    private suspend fun buildExportData(): Map<String, Any?> {
        val user = FirebaseAuth.getInstance().currentUser

        // Collect tried perfumes
        val triedPerfumes = try {
            triedPerfumeService.getTriedPerfumes()
        } catch (e: Exception) {
            emptyList()
        }

        // Collect wishlist
        val wishlist = try {
            wishlistService.getWishlist()
        } catch (e: Exception) {
            emptyList()
        }

        // Collect profiles
        val profiles = try {
            profileService.getProfiles()
        } catch (e: Exception) {
            emptyList()
        }

        return mapOf(
            "exportDate" to SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.getDefault()).format(Date()),
            "user" to mapOf(
                "email" to user?.email,
                "displayName" to user?.displayName,
                "uid" to user?.uid
            ),
            "triedPerfumes" to triedPerfumes.map { perfume ->
                mapOf(
                    "perfumeId" to perfume.perfumeId,
                    "rating" to perfume.rating,
                    "notes" to perfume.notes,
                    "triedAt" to perfume.triedAt?.toDate()?.toString(),
                    "userPresence" to perfume.userPresence,
                    "userDuration" to perfume.userDuration,
                    "userOccasions" to perfume.userOccasions,
                    "userSeasons" to perfume.userSeasons,
                    "userGender" to perfume.userGender,
                    "perceivedNotes" to perfume.perceivedNotes
                )
            },
            "wishlist" to wishlist.map { item ->
                mapOf(
                    "perfumeId" to item.perfumeId,
                    "addedAt" to item.addedAt?.toDate()?.toString(),
                    "notes" to item.notes,
                    "priority" to item.priority
                )
            },
            "profiles" to profiles.map { profile ->
                mapOf(
                    "id" to profile.id,
                    "name" to profile.name,
                    "profileType" to profile.profileType,
                    "primaryFamily" to profile.primaryFamily,
                    "genderPreference" to profile.genderPreference,
                    "experienceLevel" to profile.experienceLevel,
                    "createdDate" to profile.createdDate?.toDate()?.toString()
                )
            }
        )
    }

    /**
     * Open Play Store for app rating
     */
    fun rateApp(): Intent {
        val appPackage = context.packageName
        return try {
            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$appPackage")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        } catch (e: Exception) {
            Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$appPackage")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    fun clearExportError() {
        _uiState.update { it.copy(exportError = null) }
    }
}

data class SettingsUiState(
    val userName: String? = null,
    val userEmail: String? = null,
    val photoUrl: String? = null,
    val cacheSize: String = "0 KB",
    val appVersion: String = "1.0.0",
    val isExporting: Boolean = false,
    val exportError: String? = null,
    // Stats counters
    val triedCount: Int = 0,
    val wishlistCount: Int = 0,
    val profilesCount: Int = 0,
    // Cache state
    val lastSyncTime: String = "No sincronizado",
    val isClearingCache: Boolean = false
)
