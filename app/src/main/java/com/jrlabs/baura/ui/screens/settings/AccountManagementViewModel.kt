package com.jrlabs.baura.ui.screens.settings

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jrlabs.baura.data.remote.AccountDeletionPolicy
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.GoogleSignInCancelledException
import com.jrlabs.baura.data.remote.GoogleSignInHelper
import com.jrlabs.baura.data.remote.RequiresRecentLoginException
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/** Cómo debe confirmar su identidad el usuario antes de borrar la cuenta. */
enum class ReauthMethod { PASSWORD, GOOGLE }

data class AccountManagementUiState(
    val isExporting: Boolean = false,
    val isDeleting: Boolean = false,
    val exportError: String? = null,
    val deleteError: String? = null,
    val reauthMethod: ReauthMethod? = null,
    val reauthError: String? = null,
    val accountDeleted: Boolean = false
)

/** Exportar datos y borrar la cuenta. Equivale a AccountManagementView.swift. */
@HiltViewModel
class AccountManagementViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authService: AuthService,
    private val googleSignInHelper: GoogleSignInHelper
) : ViewModel() {

    private val _uiState = MutableStateFlow(AccountManagementUiState())
    val uiState: StateFlow<AccountManagementUiState> = _uiState.asStateFlow()

    fun exportUserData(onReady: (Uri) -> Unit) {
        if (_uiState.value.isExporting) return
        _uiState.update { it.copy(isExporting = true, exportError = null) }
        viewModelScope.launch {
            authService.exportUserData(appVersion())
                .mapCatching { json -> withContext(Dispatchers.IO) { writeExportFile(json) } }
                .onSuccess { uri ->
                    _uiState.update { it.copy(isExporting = false) }
                    onReady(uri)
                }
                .onFailure { e ->
                    AppLogger.error(TAG, "Export failed", e)
                    _uiState.update {
                        it.copy(isExporting = false, exportError = e.message ?: "No se pudieron exportar los datos.")
                    }
                }
        }
    }

    fun deleteAccount() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(isDeleting = true, deleteError = null) }
        viewModelScope.launch { runDeletion(afterReauth = false) }
    }

    fun reauthenticateWithPasswordAndDelete(password: String) {
        _uiState.update { it.copy(reauthMethod = null, isDeleting = true) }
        viewModelScope.launch {
            authService.reauthenticate(password)
                .onSuccess { runDeletion(afterReauth = true) }
                .onFailure { e ->
                    _uiState.update {
                        it.copy(isDeleting = false, reauthError = e.message ?: "La contraseña es incorrecta")
                    }
                }
        }
    }

    fun reauthenticateWithGoogleAndDelete(activityContext: Context) {
        _uiState.update { it.copy(reauthMethod = null, isDeleting = true) }
        viewModelScope.launch {
            googleSignInHelper.signIn(activityContext)
                .mapCatching { idToken -> authService.reauthenticateWithGoogle(idToken).getOrThrow() }
                .onSuccess { runDeletion(afterReauth = true) }
                .onFailure { e ->
                    // Si el usuario cancela el diálogo de Google no se muestra error, como en iOS
                    val message = if (e is GoogleSignInCancelledException) null else e.message
                    _uiState.update { it.copy(isDeleting = false, reauthError = message) }
                }
        }
    }

    fun dismissReauth() = _uiState.update { it.copy(reauthMethod = null) }
    fun clearExportError() = _uiState.update { it.copy(exportError = null) }
    fun clearDeleteError() = _uiState.update { it.copy(deleteError = null) }
    fun clearReauthError() = _uiState.update { it.copy(reauthError = null) }

    private suspend fun runDeletion(afterReauth: Boolean) {
        val result = authService.deleteAccount()
        val error = result.exceptionOrNull()
        _uiState.update { state ->
            when {
                error == null -> state.copy(isDeleting = false, accountDeleted = true)
                error is RequiresRecentLoginException && afterReauth -> state.copy(
                    isDeleting = false,
                    reauthError = "La sesión ha caducado. Inténtalo de nuevo."
                )
                error is RequiresRecentLoginException -> state.copy(
                    isDeleting = false,
                    reauthMethod = reauthMethodFor(authService.currentAuthProvider())
                )
                else -> state.copy(
                    isDeleting = false,
                    deleteError = error.message ?: "No se pudo eliminar la cuenta."
                )
            }
        }
    }

    private fun writeExportFile(json: String): Uri {
        val fileName = "baura_datos_${SimpleDateFormat("yyyy-MM-dd_HHmmss", Locale.US).format(Date())}.json"
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        // Solo se guarda la última exportación
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, fileName).apply { writeText(json) }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    private fun appVersion(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    companion object {
        private const val TAG = "AccountManagement"

        fun reauthMethodFor(provider: String?): ReauthMethod =
            if (provider == AccountDeletionPolicy.PROVIDER_GOOGLE) ReauthMethod.GOOGLE else ReauthMethod.PASSWORD
    }
}
