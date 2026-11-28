package com.jrlabs.baura.app

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

/**
 * Debug: proveedor de depuración (como iOS en DEBUG). Al arrancar, el SDK escribe en el logcat
 * "Enter this debug secret into the allow list in the Firebase Console"; ese token hay que
 * registrarlo en Firebase Console → App Check → app Android → Manage debug tokens.
 */
internal object AppCheckProvider {
    const val NAME = "debug"
    fun factory(): AppCheckProviderFactory = DebugAppCheckProviderFactory.getInstance()
}
