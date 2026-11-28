package com.jrlabs.baura.app

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

/** Release: Play Integrity (el equivalente Android de App Attest, que usa iOS) */
internal object AppCheckProvider {
    const val NAME = "play_integrity"
    fun factory(): AppCheckProviderFactory = PlayIntegrityAppCheckProviderFactory.getInstance()
}
