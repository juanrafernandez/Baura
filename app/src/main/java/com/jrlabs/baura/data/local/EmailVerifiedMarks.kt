package com.jrlabs.baura.data.local

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Recuerda, por instalación, a qué usuarios ya se les escribió `emailVerified: true` en Firestore
 * (`email_verified_marked_{uid}` en iOS). La función del servidor que reactiva sus votos solo actúa
 * cuando el campo pasa a true, así que basta con escribirlo una vez.
 */
interface EmailVerifiedMarks {
    fun isMarked(userId: String): Boolean
    fun mark(userId: String)
}

@Singleton
class SharedPrefsEmailVerifiedMarks @Inject constructor(
    @ApplicationContext context: Context
) : EmailVerifiedMarks {
    private val prefs = context.getSharedPreferences("email_verification", Context.MODE_PRIVATE)

    override fun isMarked(userId: String) = prefs.getBoolean(key(userId), false)
    override fun mark(userId: String) = prefs.edit().putBoolean(key(userId), true).apply()

    private fun key(userId: String) = "email_verified_marked_$userId"
}
