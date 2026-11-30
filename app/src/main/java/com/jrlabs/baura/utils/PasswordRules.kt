package com.jrlabs.baura.utils

/**
 * Requisitos de la contraseña al registrarse. Port de CredentialsValidator.passwordChecks (iOS): es la única
 * fuente de verdad, la usan la lista que se marca en vivo y la validación antes de crear la cuenta.
 */
object PasswordRules {

    /** Longitud mínima (8, más segura que los 6 de Firebase) y máxima */
    const val MIN_LENGTH = 8
    const val MAX_LENGTH = 128

    enum class Requirement { LENGTH, UPPERCASE, LOWERCASE, NUMBER }

    data class Check(val requirement: Requirement, val isMet: Boolean)

    /** Requisitos evaluados para [password] (mayúsculas/minúsculas Unicode: "Ñ" o "Á" cuentan como mayúscula) */
    fun checks(password: String): List<Check> = listOf(
        Check(Requirement.LENGTH, password.codePointCount(0, password.length) >= MIN_LENGTH),
        Check(Requirement.UPPERCASE, password.any { it.isUpperCase() }),
        Check(Requirement.LOWERCASE, password.any { it.isLowerCase() }),
        Check(Requirement.NUMBER, password.any { it.isDigit() })
    )

    /** El primer requisito que no se cumple, o null si la contraseña vale */
    fun firstUnmet(password: String): Requirement? = checks(password).firstOrNull { !it.isMet }?.requirement

    fun isValid(password: String): Boolean =
        password.isNotEmpty() && password.length <= MAX_LENGTH && firstUnmet(password) == null
}
