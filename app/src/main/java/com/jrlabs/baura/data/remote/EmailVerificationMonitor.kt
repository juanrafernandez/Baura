package com.jrlabs.baura.data.remote

import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Comprueba si el email está confirmado y, cuando lo está, deja anotado `emailVerified` en `users/{uid}`
 * (AuthService.refreshEmailVerificationPending) para que los votos del usuario cuenten en la ficha pública.
 *
 * Como en iOS (PR #22), no depende de abrir Ajustes: se comprueba al arrancar con sesión, tras cada login
 * y al volver a la app (BauraNavHost). Ajustes lee [pending] para mostrar el aviso "Confirma tu email".
 */
@Singleton
class EmailVerificationMonitor internal constructor(
    private val check: suspend () -> Boolean,
    dispatcher: CoroutineDispatcher
) {
    @Inject
    constructor(authService: AuthService) : this(authService::refreshEmailVerificationPending, Dispatchers.IO)

    private val scope = CoroutineScope(SupervisorJob() + dispatcher)
    private val running = Mutex()

    private val _pending = MutableStateFlow(false)

    /** true si el usuario entró con email y contraseña y aún no ha confirmado el email */
    val pending: StateFlow<Boolean> = _pending.asStateFlow()

    /** Lanza la comprobación sin esperar; la usan el arranque, el login y la vuelta a primer plano */
    fun requestRefresh() {
        scope.launch { refresh() }
    }

    /**
     * Hace la comprobación. Si ya hay una en curso (arranque y primer plano llegan casi a la vez),
     * no lanza otra: el resultado de la que corre actualiza [pending] igual.
     */
    suspend fun refresh() {
        if (!running.tryLock()) return
        try {
            _pending.value = check()
            AppLogger.debug(TAG, "Email verification checked: pending=${_pending.value}")
        } catch (e: Exception) {
            AppLogger.Auth.error("Email verification check failed", e)
        } finally {
            running.unlock()
        }
    }

    /** Al cerrar sesión o cambiar de usuario, el aviso del anterior no debe quedarse */
    fun reset() {
        _pending.value = false
    }

    private companion object {
        const val TAG = "EmailVerification"
    }
}
