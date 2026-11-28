package com.jrlabs.baura.utils

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rate limiter para intentos de login fallidos.
 * Implementa un delay progresivo para proteger contra ataques de fuerza bruta
 * mientras minimiza el impacto en usuarios legítimos.
 *
 * ## Diseño defensivo
 * - Solo cuenta intentos FALLIDOS (los exitosos resetean el contador)
 * - El delay es por email, no global (un atacante no bloquea a otros usuarios)
 * - Los delays se resetean después de un período de inactividad
 * - Límites razonables que no frustran a usuarios legítimos
 *
 * ## Comportamiento
 * - Intentos 1-2: Sin delay (errores de tipeo comunes)
 * - Intento 3: 5 segundos de delay
 * - Intento 4: 15 segundos de delay
 * - Intento 5: 30 segundos de delay
 * - Intento 6+: 60 segundos de delay (máximo)
 * - Después de 15 minutos sin intentos: Se resetea el contador
 */
@Singleton
class LoginRateLimiter @Inject constructor() {

    // MARK: - Configuration

    /** Número de intentos permitidos antes de aplicar delay */
    private val freeAttempts = 2

    /** Delays progresivos en segundos para cada intento después de los gratuitos
     * Index 0 = intento 3, Index 1 = intento 4, etc. */
    private val delaySchedule = listOf(5L, 15L, 30L, 60L)

    /** Tiempo en segundos después del cual se resetea el contador de intentos */
    private val resetIntervalMs = 15 * 60 * 1000L // 15 minutos

    // MARK: - State

    /** Almacena intentos fallidos por email (normalizado a lowercase) */
    private val failedAttempts = ConcurrentHashMap<String, AttemptInfo>()

    /** Estado publicado para la UI */
    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _remainingLockTime = MutableStateFlow(0L)
    val remainingLockTime: StateFlow<Long> = _remainingLockTime.asStateFlow()

    private val _currentAttempts = MutableStateFlow(0)
    val currentAttempts: StateFlow<Int> = _currentAttempts.asStateFlow()

    /** Job para el countdown timer */
    private var countdownJob: Job? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    // MARK: - Types

    private data class AttemptInfo(
        var count: Int,
        var lastAttemptTime: Long,
        var lockUntil: Long? = null
    )

    // MARK: - Public API

    /**
     * Verifica si se puede intentar login para un email dado
     * @param email Email del usuario (se normaliza internamente)
     * @return Pair con (puede intentar, segundos restantes de bloqueo)
     */
    fun canAttemptLogin(email: String): Pair<Boolean, Long> {
        val normalizedEmail = normalizeEmail(email)
        cleanupOldAttempts()

        val info = failedAttempts[normalizedEmail] ?: return Pair(true, 0)

        // Verificar si hay bloqueo activo
        val lockUntil = info.lockUntil
        if (lockUntil != null && System.currentTimeMillis() < lockUntil) {
            val remaining = (lockUntil - System.currentTimeMillis()) / 1000
            return Pair(false, remaining)
        }

        return Pair(true, 0)
    }

    /**
     * Registra un intento de login fallido
     * @param email Email del intento fallido
     * @return Segundos de delay antes del próximo intento permitido (0 si no hay delay)
     */
    fun recordFailedAttempt(email: String): Long {
        val normalizedEmail = normalizeEmail(email)
        cleanupOldAttempts()

        val now = System.currentTimeMillis()
        val info = failedAttempts.getOrPut(normalizedEmail) {
            AttemptInfo(count = 0, lastAttemptTime = now)
        }

        info.count += 1
        info.lastAttemptTime = now

        // Calcular delay para el próximo intento
        val delaySeconds = calculateDelay(info.count)

        if (delaySeconds > 0) {
            info.lockUntil = now + (delaySeconds * 1000)
            startCountdown(delaySeconds)
        }

        failedAttempts[normalizedEmail] = info
        _currentAttempts.value = info.count

        AppLogger.debug(
            "LoginRateLimiter",
            "Failed attempt #${info.count} for $normalizedEmail. Next delay: ${delaySeconds}s"
        )

        return delaySeconds
    }

    /**
     * Registra un login exitoso (resetea el contador)
     * @param email Email del login exitoso
     */
    fun recordSuccessfulLogin(email: String) {
        val normalizedEmail = normalizeEmail(email)
        failedAttempts.remove(normalizedEmail)
        stopCountdown()
        _currentAttempts.value = 0
        _isLocked.value = false
        _remainingLockTime.value = 0

        AppLogger.debug(
            "LoginRateLimiter",
            "Successful login for $normalizedEmail. Counter reset."
        )
    }

    /**
     * Obtiene el número de intentos fallidos para un email
     * @param email Email a consultar
     * @return Número de intentos fallidos
     */
    fun getFailedAttempts(email: String): Int {
        val normalizedEmail = normalizeEmail(email)
        return failedAttempts[normalizedEmail]?.count ?: 0
    }

    /**
     * Resetea manualmente el rate limiter para un email (útil para testing)
     */
    fun reset(email: String) {
        val normalizedEmail = normalizeEmail(email)
        failedAttempts.remove(normalizedEmail)
        stopCountdown()
        _currentAttempts.value = 0
        _isLocked.value = false
        _remainingLockTime.value = 0
    }

    /**
     * Resetea todo el rate limiter (útil para testing)
     */
    fun resetAll() {
        failedAttempts.clear()
        stopCountdown()
        _currentAttempts.value = 0
        _isLocked.value = false
        _remainingLockTime.value = 0
    }

    // MARK: - Formatting

    /**
     * Formatea el tiempo restante para mostrar en UI
     */
    fun formatRemainingTime(seconds: Long): String {
        return if (seconds >= 60) {
            val minutes = seconds / 60
            val secs = seconds % 60
            String.format("%d:%02d", minutes, secs)
        } else {
            "${seconds}s"
        }
    }

    /**
     * Mensaje descriptivo del estado actual
     */
    fun getStatusMessage(): String {
        if (!_isLocked.value) return ""
        return "Demasiados intentos. Espera ${formatRemainingTime(_remainingLockTime.value)} antes de volver a intentar."
    }

    // MARK: - Private Helpers

    private fun normalizeEmail(email: String): String {
        return email.lowercase().trim()
    }

    private fun calculateDelay(attemptCount: Int): Long {
        // Los primeros intentos son gratuitos
        if (attemptCount <= freeAttempts) {
            return 0
        }

        // Índice en el schedule de delays
        val delayIndex = attemptCount - freeAttempts - 1

        // Si excedemos el schedule, usar el último valor (máximo)
        return if (delayIndex >= delaySchedule.size) {
            delaySchedule.last()
        } else {
            delaySchedule[delayIndex]
        }
    }

    private fun cleanupOldAttempts() {
        val now = System.currentTimeMillis()

        // Eliminar intentos que han expirado (sin actividad por más de resetInterval)
        val keysToRemove = failedAttempts.filter { (_, info) ->
            now - info.lastAttemptTime >= resetIntervalMs
        }.keys

        keysToRemove.forEach { failedAttempts.remove(it) }
    }

    // MARK: - Countdown Timer

    private fun startCountdown(seconds: Long) {
        stopCountdown()

        _isLocked.value = true
        _remainingLockTime.value = seconds

        countdownJob = scope.launch {
            while (_remainingLockTime.value > 0) {
                delay(1000)
                _remainingLockTime.value -= 1
            }
            stopCountdown()
        }
    }

    private fun stopCountdown() {
        countdownJob?.cancel()
        countdownJob = null
        _isLocked.value = false
        _remainingLockTime.value = 0
    }

    companion object {
        @Volatile
        private var instance: LoginRateLimiter? = null

        /**
         * Singleton instance for non-DI usage
         */
        fun getInstance(): LoginRateLimiter {
            return instance ?: synchronized(this) {
                instance ?: LoginRateLimiter().also { instance = it }
            }
        }
    }
}
