package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.jrlabs.baura.data.local.catalog.CatalogRemoteSource
import com.jrlabs.baura.data.local.catalog.RemoteDeletion
import com.jrlabs.baura.data.local.catalog.RemotePerfume
import com.jrlabs.baura.data.local.catalog.SyncCursor
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.utils.AppLogger
import kotlinx.coroutines.tasks.await

/** Consultas del sync del catálogo (mismas que MetadataIndexManager.swift). */
class FirestoreCatalogRemoteSource(
    private val firestore: FirebaseFirestore
) : CatalogRemoteSource {

    // IMPORTANTE: sin orderBy, Firestore excluye los documentos que no tienen ese campo.
    // Source.SERVER: sin red, get() sin más devuelve lo que haya en la caché de Firestore (en una instalación
    // nueva, nada) como si fuera el catálogo; así falla y se puede reintentar
    override suspend fun fetchAllPerfumes(): List<RemotePerfume> =
        firestore.collection(COLLECTION_PERFUMES).get(Source.SERVER).await().documents.map(::toRemotePerfume)

    override suspend fun fetchPerfumesUpdatedAfter(cursor: SyncCursor): List<RemotePerfume> =
        firestore.collection(COLLECTION_PERFUMES)
            .whereGreaterThan(FIELD_UPDATED_AT, cursor.toTimestamp())
            .get().await().documents.map(::toRemotePerfume)

    override suspend fun fetchDeletionsAfter(cursor: SyncCursor): List<RemoteDeletion> =
        firestore.collection(COLLECTION_DELETED)
            .whereGreaterThan(FIELD_DELETED_AT, cursor.toTimestamp())
            .get().await().documents.map { doc ->
                RemoteDeletion(doc.id, (doc.get(FIELD_DELETED_AT) as? Timestamp)?.toCursor())
            }

    private fun toRemotePerfume(doc: DocumentSnapshot): RemotePerfume {
        val metadata = try {
            doc.toObject(PerfumeMetadata::class.java)?.copy(id = doc.id)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Error decoding metadata ${doc.id}", e)
            null
        }
        return RemotePerfume(doc.id, metadata, (doc.get(FIELD_UPDATED_AT) as? Timestamp)?.toCursor())
    }

    private fun SyncCursor.toTimestamp() = Timestamp(seconds, nanoseconds)
    private fun Timestamp.toCursor() = SyncCursor(seconds, nanoseconds)

    companion object {
        private const val TAG = "CatalogRemoteSource"
        private const val COLLECTION_PERFUMES = "perfumes"
        private const val COLLECTION_DELETED = "deleted_perfumes"
        private const val FIELD_UPDATED_AT = "updatedAt"
        private const val FIELD_DELETED_AT = "deletedAt"
    }
}
