package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.local.EmailVerifiedMarks
import com.jrlabs.baura.data.model.User
import com.google.firebase.firestore.SetOptions
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AuthService - Handles authentication operations
 * Equivalent to AuthService.swift
 */
@Singleton
class AuthService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val similarityOpinionService: SimilarityOpinionService,
    private val emailVerifiedMarks: EmailVerifiedMarks
) {
    /** Reloj inyectable para los tests. */
    internal var now: () -> Long = System::currentTimeMillis

    /**
     * Current Firebase user
     */
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Check if user is authenticated
     */
    val isAuthenticated: Boolean
        get() = currentUser != null

    /**
     * Current user ID
     */
    val currentUserId: String?
        get() = currentUser?.uid

    /**
     * Auth state changes as Flow
     */
    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    // MARK: - Email/Password Authentication

    /**
     * Sign in with email and password
     */
    suspend fun signInWithEmail(email: String, password: String): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("email")
            val result = auth.signInWithEmailAndPassword(email, password).await()
            result.user?.let {
                AppLogger.Auth.loginSuccess(it.uid)
                Result.success(it)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    /**
     * Create new user with email and password
     */
    suspend fun createUserWithEmail(
        email: String,
        password: String,
        displayName: String
    ): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("email-register")
            val result = auth.createUserWithEmailAndPassword(email, password).await()
            result.user?.let { firebaseUser ->
                // Create user document in Firestore
                createUserDocument(firebaseUser.uid, email, displayName)
                // Confirmación del email: no bloquea el alta, pero hasta confirmarlo sus votos no cuentan
                // en la ficha pública (functions/verified.js). Si falla, se puede reenviar desde Ajustes
                sendEmailVerification().onFailure {
                    AppLogger.Auth.error("Could not send verification email", it)
                }
                AppLogger.Auth.loginSuccess(firebaseUser.uid)
                Result.success(firebaseUser)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    /**
     * Send password reset email
     */
    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // MARK: - Email Verification

    /** Envía (o reenvía) el correo de confirmación, en el idioma de la app. */
    suspend fun sendEmailVerification(): Result<Unit> {
        val user = currentUser ?: return Result.failure(Exception("No hay usuario autenticado"))
        return try {
            auth.useAppLanguage()
            user.sendEmailVerification().await()
            AppLogger.Auth.info("Verification email sent")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Auth.error("Error sending verification email", e)
            Result.failure(e)
        }
    }

    /**
     * true si es una cuenta de email sin confirmar (Ajustes lo avisa). Google ya confirma el email.
     * Al ver la cuenta confirmada escribe `emailVerified: true` en users/{uid} una vez por instalación,
     * para que el servidor empiece a contar sus votos (como refreshEmailVerificationPending en iOS).
     */
    suspend fun refreshEmailVerificationPending(): Boolean {
        val user = currentUser ?: return false
        if (user.providerData.none { it.providerId == AccountDeletionPolicy.PROVIDER_PASSWORD }) return false
        try {
            user.reload().await()
        } catch (e: Exception) {
            AppLogger.Auth.error("Could not reload user to check email verification", e)
        }
        val current = currentUser ?: return false
        if (!current.isEmailVerified) return true

        if (!emailVerifiedMarks.isMarked(current.uid)) {
            try {
                firestore.collection(COLLECTION_USERS).document(current.uid)
                    .set(mapOf("emailVerified" to true), SetOptions.merge()).await()
                emailVerifiedMarks.mark(current.uid)
                AppLogger.Auth.info("Marked email as verified for: ${current.uid}")
            } catch (e: Exception) {
                AppLogger.Auth.error("Could not mark email as verified", e)
            }
        }
        return false
    }

    // MARK: - Google Sign-In

    /**
     * Sign in with Google credential
     */
    suspend fun signInWithGoogle(idToken: String): Result<FirebaseUser> {
        return try {
            AppLogger.Auth.loginAttempt("google")
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            result.user?.let { firebaseUser ->
                // Create user document if new user
                if (result.additionalUserInfo?.isNewUser == true) {
                    createUserDocument(
                        firebaseUser.uid,
                        firebaseUser.email ?: "",
                        firebaseUser.displayName ?: "",
                        firebaseUser.photoUrl?.toString()
                    )
                }
                AppLogger.Auth.loginSuccess(firebaseUser.uid)
                Result.success(firebaseUser)
            } ?: Result.failure(Exception("No user returned"))
        } catch (e: Exception) {
            AppLogger.Auth.loginFailed(e.message ?: "Unknown error")
            Result.failure(e)
        }
    }

    // MARK: - Sign Out

    /**
     * Sign out current user
     */
    fun signOut() {
        AppLogger.Auth.logout()
        auth.signOut()
    }

    // MARK: - Account Management

    /**
     * Borra la cuenta, como AuthService.deleteAccount en iOS: primero los datos de Firestore y
     * después la cuenta de Auth. Falla con [RequiresRecentLoginException] si el login no es reciente;
     * hay que llamar a [reauthenticate] o [reauthenticateWithGoogle] y reintentar.
     */
    suspend fun deleteAccount(): Result<Unit> {
        val user = currentUser ?: return Result.failure(Exception("No hay usuario autenticado"))
        val userId = user.uid
        AppLogger.Auth.info("Starting account deletion for user: $userId")

        // Antes de borrar nada: sin login reciente, Auth rechazaría el borrado y la cuenta quedaría vacía
        val authTimeMillis = try {
            user.getIdToken(false).await().authTimestamp * 1000
        } catch (e: Exception) {
            AppLogger.Auth.error("Error reading ID token before account deletion", e)
            return Result.failure(e)
        }
        if (!AccountDeletionPolicy.isRecentLogin(authTimeMillis, now())) {
            AppLogger.Auth.info("Account deletion requires recent login")
            return Result.failure(RequiresRecentLoginException())
        }

        try {
            deleteUserData(userId)
        } catch (e: Exception) {
            // Sin borrar los datos no se borra la cuenta: el usuario puede reintentar
            AppLogger.Auth.error("Error deleting Firestore data, account kept", e)
            return Result.failure(e)
        }

        return try {
            user.delete().await()
            AppLogger.Auth.info("Deleted account and all data for user: $userId")
            Result.success(Unit)
        } catch (e: FirebaseAuthRecentLoginRequiredException) {
            AppLogger.Auth.error("Auth asked for recent login after deleting data", e)
            Result.failure(RequiresRecentLoginException())
        } catch (e: Exception) {
            AppLogger.Auth.error("Error deleting Firebase Auth after deleting data", e)
            Result.failure(e)
        }
    }

    /** Proveedor con el que entró el usuario: "password", "google.com" o null. */
    fun currentAuthProvider(): String? =
        AccountDeletionPolicy.primaryProvider(currentUser?.providerData?.map { it.providerId }.orEmpty())

    /** Vuelve a autenticar con la contraseña (necesario antes de borrar la cuenta). */
    suspend fun reauthenticate(password: String): Result<Unit> {
        val user = currentUser
        val email = user?.email ?: return Result.failure(Exception("No hay usuario autenticado"))
        return try {
            user.reauthenticate(EmailAuthProvider.getCredential(email, password)).await()
            AppLogger.Auth.info("Re-authentication successful for: ${user.uid}")
            Result.success(Unit)
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            AppLogger.Auth.error("Re-authentication failed: wrong password", e)
            Result.failure(Exception("La contraseña es incorrecta"))
        } catch (e: Exception) {
            AppLogger.Auth.error("Re-authentication failed", e)
            Result.failure(e)
        }
    }

    /** Vuelve a autenticar con un idToken de Google obtenido con [GoogleSignInHelper]. */
    suspend fun reauthenticateWithGoogle(idToken: String): Result<Unit> {
        val user = currentUser ?: return Result.failure(Exception("No hay usuario autenticado"))
        return try {
            user.reauthenticate(GoogleAuthProvider.getCredential(idToken, null)).await()
            AppLogger.Auth.info("Re-authentication with Google successful for: ${user.uid}")
            Result.success(Unit)
        } catch (e: Exception) {
            AppLogger.Auth.error("Re-authentication with Google failed", e)
            Result.failure(e)
        }
    }

    /** Exporta los datos del usuario en JSON (RGPD art. 20), con el formato de iOS. */
    suspend fun exportUserData(appVersion: String): Result<String> {
        val user = currentUser ?: return Result.failure(Exception("No hay usuario autenticado"))
        val userRef = firestore.collection(COLLECTION_USERS).document(user.uid)
        return try {
            suspend fun docs(name: String) = userRef.collection(name).get().await().documents
                .map { UserDataExport.Document(it.id, it.data.orEmpty()) }

            val json = UserDataExport.toJson(
                UserDataExport.Input(
                    userId = user.uid,
                    email = user.email,
                    appVersion = appVersion,
                    exportDate = Instant.ofEpochMilli(now()),
                    user = userRef.get().await().data,
                    triedPerfumes = docs("tried_perfumes"),
                    wishlist = docs("wishlist"),
                    profiles = docs("profiles"),
                    similarityOpinions = docs(SUBCOLLECTION_OPINIONS)
                )
            )
            AppLogger.Auth.info("Exported data for user: ${user.uid} (${json.length} chars)")
            Result.success(json)
        } catch (e: Exception) {
            AppLogger.Auth.error("Error exporting user data", e)
            Result.failure(e)
        }
    }

    // MARK: - Private Methods

    private suspend fun createUserDocument(
        userId: String,
        email: String,
        displayName: String,
        photoUrl: String? = null
    ) {
        val user = User(
            id = userId,
            email = email,
            displayName = displayName,
            photoURL = photoUrl,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )

        firestore.collection(COLLECTION_USERS)
            .document(userId)
            .set(user)
            .await()
    }

    private suspend fun deleteUserData(userId: String) {
        val userRef = firestore.collection(COLLECTION_USERS).document(userId)

        // 1. Retirar los votos de similitud (actualiza los agregados de la comunidad)
        val opinions = userRef.collection(SUBCOLLECTION_OPINIONS).get().await().documents
        opinions.forEach { opinion ->
            similarityOpinionService.removeSimilarityOpinionById(opinion.id).getOrThrow()
        }
        AppLogger.Auth.info("Removed ${opinions.size} similarity opinions for user: $userId")

        // 2. Subcolecciones del usuario
        AccountDeletionPolicy.USER_SUBCOLLECTIONS.forEach { name ->
            deleteCollection(userRef.collection(name))
        }

        // 3. Documento principal del usuario
        userRef.delete().await()
    }

    private suspend fun deleteCollection(collection: CollectionReference) {
        val documents = collection.get().await().documents
        AccountDeletionPolicy.batches(documents).forEach { chunk ->
            val batch = firestore.batch()
            chunk.forEach { batch.delete(it.reference) }
            batch.commit().await()
        }
    }

    companion object {
        private const val COLLECTION_USERS = "users"
        private const val SUBCOLLECTION_OPINIONS = "similarity_opinions"
    }
}
