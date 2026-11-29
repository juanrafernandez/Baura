package com.jrlabs.baura.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.EmailVerificationMonitor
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
    private val profileService: ProfileService,
    private val emailVerificationMonitor: EmailVerificationMonitor
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        loadData()
        // El aviso sigue al monitor, que también se actualiza al arrancar, al entrar y al volver a la app
        viewModelScope.launch {
            emailVerificationMonitor.pending.collect { pending ->
                _uiState.update { it.copy(isEmailVerificationPending = pending) }
            }
        }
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

    /** Comprueba si falta confirmar el email al abrir Ajustes (al volver a la app lo hace BauraNavHost). */
    fun refreshEmailVerification() {
        emailVerificationMonitor.requestRefresh()
    }

    fun resendVerificationEmail() {
        viewModelScope.launch {
            val message = if (authService.sendEmailVerification().isSuccess) {
                "Te hemos enviado un enlace nuevo. Revisa también la carpeta de spam."
            } else {
                "No se pudo enviar el correo. Inténtalo de nuevo en unos minutos."
            }
            _uiState.update { it.copy(verificationEmailMessage = message) }
        }
    }

    fun clearVerificationEmailMessage() {
        _uiState.update { it.copy(verificationEmailMessage = null) }
    }

    fun signOut() {
        authService.signOut()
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
}

data class SettingsUiState(
    val userName: String? = null,
    val userEmail: String? = null,
    val photoUrl: String? = null,
    val cacheSize: String = "0 KB",
    val appVersion: String = "1.0.0",
    // Stats counters
    val triedCount: Int = 0,
    val wishlistCount: Int = 0,
    val profilesCount: Int = 0,
    // Cache state
    val lastSyncTime: String = "No sincronizado",
    val isClearingCache: Boolean = false,
    // Cuenta de email sin confirmar
    val isEmailVerificationPending: Boolean = false,
    val verificationEmailMessage: String? = null
)
