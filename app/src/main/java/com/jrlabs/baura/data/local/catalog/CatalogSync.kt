package com.jrlabs.baura.data.local.catalog

import com.jrlabs.baura.data.model.PerfumeMetadata

/**
 * Hora del servidor (segundos + nanosegundos), exacta, como `Timestamp` de Firestore.
 * Es el cursor del sync incremental: se guarda el `updatedAt` / `deletedAt` más reciente recibido,
 * nunca la hora del móvil (con el reloj adelantado se perdían cambios para siempre).
 */
data class SyncCursor(val seconds: Long, val nanoseconds: Int) : Comparable<SyncCursor> {

    override fun compareTo(other: SyncCursor): Int =
        compareValuesBy(this, other, { it.seconds }, { it.nanoseconds })

    fun encode(): String = "$seconds:$nanoseconds"

    companion object {
        fun fromMillis(millis: Long): SyncCursor =
            SyncCursor(Math.floorDiv(millis, 1000L), (Math.floorMod(millis, 1000L) * 1_000_000L).toInt())

        fun decode(value: String?): SyncCursor? {
            val parts = value?.split(":") ?: return null
            if (parts.size != 2) return null
            val seconds = parts[0].toLongOrNull() ?: return null
            val nanos = parts[1].toIntOrNull() ?: return null
            return SyncCursor(seconds, nanos)
        }
    }
}

/** Un documento de `perfumes`. `metadata` es null si no se pudo decodificar. */
data class RemotePerfume(
    val id: String,
    val metadata: PerfumeMetadata?,
    val updatedAt: SyncCursor?
)

/** Un documento de `deleted_perfumes` (lo escribe el harness al borrar un perfume). */
data class RemoteDeletion(
    val id: String,
    val deletedAt: SyncCursor?
)

/** Lecturas del catálogo en Firestore que necesita el sync (interfaz para poder probarlo sin Firebase). */
interface CatalogRemoteSource {
    suspend fun fetchAllPerfumes(): List<RemotePerfume>
    suspend fun fetchPerfumesUpdatedAfter(cursor: SyncCursor): List<RemotePerfume>
    suspend fun fetchDeletionsAfter(cursor: SyncCursor): List<RemoteDeletion>
}

/** Almacenamiento permanente del índice y de su estado de sincronización. */
interface CatalogLocalStore {
    suspend fun loadIndex(): List<PerfumeMetadata>?

    /** Hay un índice guardado con algún perfume, sin leerlo ni interpretarlo entero */
    suspend fun hasIndex(): Boolean

    /** false si no se pudo escribir en disco (en ese caso los cursores no deben avanzar). */
    suspend fun saveIndex(index: List<PerfumeMetadata>): Boolean
    suspend fun clearIndex()

    suspend fun getIndexVersion(): Int
    suspend fun setIndexVersion(version: Int)

    suspend fun getLastSyncTimestamp(): Long?
    suspend fun saveLastSyncTimestamp(timestamp: Long = System.currentTimeMillis())

    suspend fun loadCursor(key: String): SyncCursor?
    suspend fun saveCursor(key: String, cursor: SyncCursor?)
}
