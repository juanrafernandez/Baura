package com.jrlabs.baura.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.jrlabs.baura.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

// DataStore extension
private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "baura_preferences")

/**
 * Onboarding Type - equivalent to OnboardingType.swift
 */
enum class OnboardingType {
    FIRST_TIME,  // Primera vez que abre la app
    WHATS_NEW    // Novedades de una nueva versión
}

/**
 * OnboardingManager - equivalent to OnboardingManager.swift
 * Gestiona el estado del onboarding y detecta cuándo debe mostrarse
 */
@Singleton
class OnboardingManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    companion object {
        private val LAST_ONBOARDING_VERSION_KEY = stringPreferencesKey("last_onboarding_version")

        // Versiones que tienen onboarding (primera vez o novedades)
        private val VERSIONS_WITH_ONBOARDING = listOf("1.0.0")
    }

    /**
     * Versión actual de la app
     */
    val currentAppVersion: String
        get() = BuildConfig.VERSION_NAME

    /**
     * Determina si debe mostrar el onboarding
     */
    suspend fun shouldShowOnboarding(): Boolean {
        val lastVersion = dataStore.data.map { preferences ->
            preferences[LAST_ONBOARDING_VERSION_KEY]
        }.first()

        // Primera vez - nunca vio onboarding
        if (lastVersion == null) {
            return true
        }

        // Nueva versión con novedades
        return VERSIONS_WITH_ONBOARDING.contains(currentAppVersion) &&
                lastVersion != currentAppVersion
    }

    /**
     * Obtiene el tipo de onboarding a mostrar
     */
    suspend fun getType(): OnboardingType {
        val lastVersion = dataStore.data.map { preferences ->
            preferences[LAST_ONBOARDING_VERSION_KEY]
        }.first()

        return if (lastVersion == null) OnboardingType.FIRST_TIME else OnboardingType.WHATS_NEW
    }

    /**
     * Marca el onboarding como completado para la versión actual
     */
    suspend fun markCompleted() {
        dataStore.edit { preferences ->
            preferences[LAST_ONBOARDING_VERSION_KEY] = currentAppVersion
        }
    }

    /**
     * Resetea el onboarding (útil para testing)
     */
    suspend fun reset() {
        dataStore.edit { preferences ->
            preferences.remove(LAST_ONBOARDING_VERSION_KEY)
        }
    }

    /**
     * Verifica si hay contenido de novedades disponible para la versión actual
     * Usado en Ajustes para mostrar/ocultar el botón "Ver Novedades"
     */
    fun hasWhatsNewContent(): Boolean {
        return VERSIONS_WITH_ONBOARDING.contains(currentAppVersion)
    }
}
