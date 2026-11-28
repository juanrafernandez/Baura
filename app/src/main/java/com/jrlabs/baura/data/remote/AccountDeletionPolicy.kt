package com.jrlabs.baura.data.remote

/**
 * Reglas del borrado de cuenta, iguales que en AuthService.swift.
 *
 * Los datos de Firestore se borran antes que la cuenta de Auth, porque las reglas (isOwner) exigen
 * un usuario autenticado. Para no dejar una cuenta vacía si después Auth pidiera volver a
 * autenticarse, antes de borrar nada se comprueba que el login es reciente.
 */
object AccountDeletionPolicy {
    /** Ventana de login reciente: 5 minutos, como `recentLoginWindow` en iOS. */
    const val RECENT_LOGIN_WINDOW_MS = 5 * 60 * 1000L

    /** Subcolecciones que se borran después de retirar los votos de similitud. */
    val USER_SUBCOLLECTIONS = listOf("tried_perfumes", "wishlist", "profiles")

    /** Un batch admite 500 operaciones; iOS usa 400. */
    const val BATCH_SIZE = 400

    fun isRecentLogin(authTimeMillis: Long, nowMillis: Long): Boolean =
        nowMillis - authTimeMillis < RECENT_LOGIN_WINDOW_MS

    /** Proveedor principal del usuario. En Android, providerData incluye "firebase", que se ignora. */
    fun primaryProvider(providerIds: List<String>): String? =
        providerIds.firstOrNull { it != FIREBASE_PROVIDER }

    fun <T> batches(items: List<T>): List<List<T>> = items.chunked(BATCH_SIZE)

    const val PROVIDER_PASSWORD = "password"
    const val PROVIDER_GOOGLE = "google.com"
    private const val FIREBASE_PROVIDER = "firebase"
}

/** Hay que volver a autenticarse antes de borrar la cuenta. */
class RequiresRecentLoginException :
    Exception("Por seguridad, debes iniciar sesión de nuevo antes de eliminar tu cuenta.")
