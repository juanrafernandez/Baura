package com.jrlabs.baura.utils

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.utils.PasswordRules.Requirement
import org.junit.Test

/** Requisitos de la contraseña, como CredentialsValidator.passwordChecks en iOS */
class PasswordRulesTest {

    private fun met(password: String) = PasswordRules.checks(password).filter { it.isMet }.map { it.requirement }

    @Test
    fun `each requirement is marked on its own as the user types`() {
        assertThat(met("")).isEmpty()
        assertThat(met("a")).containsExactly(Requirement.LOWERCASE)
        assertThat(met("aB")).containsExactly(Requirement.UPPERCASE, Requirement.LOWERCASE)
        assertThat(met("aB3")).containsExactly(Requirement.UPPERCASE, Requirement.LOWERCASE, Requirement.NUMBER)
        assertThat(met("aB3aaaaa")).containsExactly(Requirement.LENGTH, Requirement.UPPERCASE, Requirement.LOWERCASE, Requirement.NUMBER)
    }

    @Test
    fun `accented letters count as upper and lower case`() {
        assertThat(met("ÑANDÚ")).contains(Requirement.UPPERCASE)
        assertThat(met("ñandú")).contains(Requirement.LOWERCASE)
        assertThat(PasswordRules.isValid("Ñandúes12")).isTrue()
    }

    @Test
    fun `the first unmet requirement follows the list order`() {
        assertThat(PasswordRules.firstUnmet("abc")).isEqualTo(Requirement.LENGTH)
        assertThat(PasswordRules.firstUnmet("abcdefgh")).isEqualTo(Requirement.UPPERCASE)
        assertThat(PasswordRules.firstUnmet("ABCDEFGH")).isEqualTo(Requirement.LOWERCASE)
        assertThat(PasswordRules.firstUnmet("Abcdefgh")).isEqualTo(Requirement.NUMBER)
        assertThat(PasswordRules.firstUnmet("Abcdefg1")).isNull()
    }

    @Test
    fun `valid only with every requirement and at most 128 characters`() {
        assertThat(PasswordRules.isValid("Abcdefg1")).isTrue()
        // Lo que antes bastaba (6 caracteres) ya no
        assertThat(PasswordRules.isValid("abc123")).isFalse()
        assertThat(PasswordRules.isValid("")).isFalse()
        assertThat(PasswordRules.isValid("Ab1" + "x".repeat(126))).isFalse()
    }
}
