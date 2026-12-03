package com.jrlabs.baura.domain.library

/**
 * Un perfume está en probados o en la lista de deseos, nunca en las dos (como markAsTried en iOS).
 * La lista de deseos guarda por id del documento y probados por key: al guardar un probado hay que quitar
 * de la lista de deseos cualquier entrada con uno u otro.
 */
object LibraryExclusivity {
    fun wishlistEntriesToRemove(perfumeId: String, perfumeKey: String): Set<String> =
        setOf(perfumeId, perfumeKey).filter { it.isNotBlank() }.toSet()
}
