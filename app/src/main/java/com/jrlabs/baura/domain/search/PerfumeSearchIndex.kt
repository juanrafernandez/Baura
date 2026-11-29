package com.jrlabs.baura.domain.search

import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Buscador compartido por la búsqueda rápida y la cámara. Montarlo sobre todo el catálogo lleva más de un
 * segundo en un móvil, así que se monta una vez (Inicio lo prepara en segundo plano) y solo se rehace si
 * el índice cambia tras un sync.
 */
@Singleton
class PerfumeSearchIndex @Inject constructor(
    private val metadataIndexManager: MetadataIndexManager
) {
    private val mutex = Mutex()
    private var source: List<Any>? = null
    private var cached: PerfumeSearchMatcher? = null

    suspend fun matcher(): PerfumeSearchMatcher = withContext(Dispatchers.Default) {
        val metadata = metadataIndexManager.getAllMetadata()
        mutex.withLock {
            cached?.takeIf { source === metadata } ?: run {
                val start = System.currentTimeMillis()
                PerfumeSearchMatcher(metadata).also {
                    cached = it
                    source = metadata
                    AppLogger.debug(TAG, "Matcher ready: ${metadata.size} perfumes in ${System.currentTimeMillis() - start} ms")
                }
            }
        }
    }

    private companion object {
        const val TAG = "PerfumeSearchIndex"
    }
}
