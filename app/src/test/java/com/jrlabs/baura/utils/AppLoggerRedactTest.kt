package com.jrlabs.baura.utils

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Los informes de fallos no llevan emails ni ids de usuario (política de privacidad, apartado 2) */
class AppLoggerRedactTest {

    @Test
    fun `emails and Firebase user ids are hidden`() {
        assertThat(AppLogger.redact("Login success: T9NySIdBwgg5mAGa20xk5igfop43"))
            .isEqualTo("Login success: <uid>")
        assertThat(AppLogger.redact("Successful login for baura.uitest2@example.com. Counter reset."))
            .isEqualTo("Successful login for <email>. Counter reset.")
        assertThat(AppLogger.redact("Deleted account and all data for user: p6HVQajOAUX22Nevokz6F5YuwQj2"))
            .isEqualTo("Deleted account and all data for user: <uid>")
    }

    @Test
    fun `perfume keys, counts and normal text are kept`() {
        val message = "Daily perfume: known 'avon_aguas_e_brisas_pimentinha_faceira' (17130 perfumes, 230 ms)"
        assertThat(AppLogger.redact(message)).isEqualTo(message)
        assertThat(AppLogger.redact("Profile created: hSkfDoZBRAQY7huK2tQ1")).isEqualTo("Profile created: hSkfDoZBRAQY7huK2tQ1")
    }
}
