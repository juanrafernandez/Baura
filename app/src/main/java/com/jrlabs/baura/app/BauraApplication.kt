package com.jrlabs.baura.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.PersistentCacheSettings
import com.jrlabs.baura.utils.AppLogger
import dagger.hilt.android.HiltAndroidApp

/**
 * Application class for Baura - equivalent to PerfBetaApp in iOS
 * Initializes Firebase and configures image caching (Coil).
 * Las imágenes se sirven desde el bucket público perfbeta-images: la app no lleva secretos de servidor
 */
@HiltAndroidApp
class BauraApplication : Application(), ImageLoaderFactory {

    override fun onCreate() {
        super.onCreate()

        // Initialize Firebase
        FirebaseApp.initializeApp(this)

        // App Check antes de usar Firestore o Auth, para que todas las peticiones lleven token.
        // Si Firebase activa la obligación de App Check, sin esto Android deja de poder leer.
        FirebaseAppCheck.getInstance().installAppCheckProviderFactory(AppCheckProvider.factory())
        AppLogger.info("BauraApplication", "App Check provider installed: ${AppCheckProvider.NAME}")

        // Configure Firestore with limited cache size to prevent OOM
        val cacheSettings = PersistentCacheSettings.newBuilder()
            .setSizeBytes(100 * 1024 * 1024) // 100 MB limit (default is unlimited)
            .build()
        val firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(cacheSettings)
            .build()
        FirebaseFirestore.getInstance().firestoreSettings = firestoreSettings

        // Configure Crashlytics
        FirebaseCrashlytics.getInstance().apply {
            setCrashlyticsCollectionEnabled(true)
        }
    }

    /**
     * Configure Coil image loader with caching
     * Equivalent to Kingfisher configuration in iOS
     * - Memory cache: 50MB
     * - Disk cache: 200MB (permanent, no expiration)
     */
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizeBytes(50 * 1024 * 1024) // 50 MB
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("image_cache"))
                    .maxSizeBytes(200 * 1024 * 1024) // 200 MB
                    .build()
            }
            .crossfade(true)
            .respectCacheHeaders(false) // Ignore cache headers for permanent caching
            .build()
    }
}
