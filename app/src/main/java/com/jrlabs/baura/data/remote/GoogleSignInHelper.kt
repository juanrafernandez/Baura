package com.jrlabs.baura.data.remote

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.jrlabs.baura.R
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Helper class for Google Sign-In using Credential Manager API
 * Equivalent to Google Sign-In handling in iOS
 */
@Singleton
class GoogleSignInHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val credentialManager = CredentialManager.create(context)
    private val webClientId = context.getString(R.string.google_web_client_id)

    /**
     * Initiates Google Sign-In and returns the ID token
     */
    suspend fun signIn(activityContext: Context): Result<String> {
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                request = request,
                context = activityContext
            )

            handleSignInResult(result)
        } catch (e: GetCredentialCancellationException) {
            AppLogger.Auth.error("Google Sign-In cancelled by user", e)
            Result.failure(GoogleSignInCancelledException())
        } catch (e: NoCredentialException) {
            AppLogger.Auth.error("No Google accounts available", e)
            Result.failure(Exception("No hay cuentas de Google disponibles"))
        } catch (e: GetCredentialException) {
            AppLogger.Auth.error("Google Sign-In failed", e)
            Result.failure(Exception("Error al iniciar sesion con Google: ${e.message}"))
        }
    }

    private fun handleSignInResult(result: GetCredentialResponse): Result<String> {
        val credential = result.credential

        return when {
            credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL -> {
                try {
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    AppLogger.Auth.loginAttempt("google-credential-obtained")
                    Result.success(idToken)
                } catch (e: GoogleIdTokenParsingException) {
                    AppLogger.Auth.error("Failed to parse Google ID token", e)
                    Result.failure(Exception("Error al procesar las credenciales de Google"))
                }
            }
            else -> {
                AppLogger.Auth.error("Unexpected credential type: ${credential.type}", null)
                Result.failure(Exception("Tipo de credencial no soportado"))
            }
        }
    }
}

/** El usuario cerró el diálogo de Google: no es un error que haya que mostrar. */
class GoogleSignInCancelledException : Exception("Inicio de sesion cancelado")
