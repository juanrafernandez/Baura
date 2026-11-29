package com.jrlabs.baura.domain.search

import com.jrlabs.baura.data.model.PerfumeMetadata
import java.text.Normalizer
import kotlin.math.abs

/**
 * Búsqueda de perfumes por nombre y marca sobre el índice de metadata (sin red).
 * Por palabras, sin tildes ni mayúsculas: "chanel bleu" encuentra "Bleu de Chanel" de Chanel.
 * También empareja el texto leído por la cámara en un frasco o una caja.
 *
 * Port de PerfumeSearchMatcher.swift: mismas reglas y mismas listas de palabras.
 */
class PerfumeSearchMatcher(metadata: List<PerfumeMetadata>) {

    private class Entry(
        val metadata: PerfumeMetadata,
        val searchableText: String,
        val nameWords: Set<String>,
        val brandWords: Set<String>,
        /**
         * Palabras del nombre que lo distinguen aunque no se lea la marca (muchas cajas no la ponen junto al
         * nombre). No cuentan las de la propia marca: "Yves Saint Laurent Pour Homme" no se distingue de otro
         * YSL por leer "Yves Saint Laurent"
         */
        val distinctiveWords: Set<String>,
        /**
         * Palabras que distinguen este perfume de otros de la misma marca: todas menos la marca y el relleno
         * ("Legend Blue" → legend, blue; "Sauvage Eau de Parfum" → sauvage, parfum; "Eau Sauvage" → sauvage)
         */
        val variantWords: Set<String>,
        /** Nombre y marca sin espacios ni signos: la cámara a veces junta las palabras ("YVESSAINTLAURENT") */
        val compactName: String,
        val compactBrand: String
    )

    private val entries: List<Entry> = metadata.map { item ->
        val brandName = item.brandName.ifEmpty { item.brand.replace("_", " ") }
        val nameWords = words(item.name)
        val brandWords = words(brandName)
        Entry(
            metadata = item,
            searchableText = normalize("${item.name} $brandName"),
            nameWords = nameWords,
            brandWords = brandWords,
            distinctiveWords = distinctiveWords(nameWords) - brandWords,
            variantWords = nameWords - brandWords - FILLER_WORDS,
            compactName = compact(item.name),
            compactBrand = compact(brandName)
        )
    }

    /**
     * Índices de [entries] agrupados por las palabras de la marca: la cámara primero busca qué marcas se leen
     * (pocas) y solo compara los nombres de esas marcas
     */
    private val entriesByBrand: Map<Set<String>, List<Int>> = entries.indices.groupBy { entries[it].brandWords }

    /**
     * Perfumes con variantes más largas de la misma marca ("Legend" → "Legend Blue", "Legend Night"):
     * leído solo su nombre, la palabra que distingue la variante puede estar aún por leer
     */
    private val keysWithLongerVariants: Set<String> = keysWithLongerVariants(entries, entriesByBrand)
    private val keysWithBrandOnlyName: Set<String> =
        entries.filter { it.variantWords.isEmpty() }.map { it.metadata.key }.toSet()

    /** Perfumes cuyo nombre + marca contienen todas las palabras de la búsqueda, los mejor valorados primero */
    fun search(query: String, limit: Int = 30): List<PerfumeMetadata> {
        val terms = normalize(query).split(WHITESPACE).filter { it.isNotEmpty() }
        if (terms.isEmpty()) return emptyList()
        return entries
            .filter { entry -> terms.all { entry.searchableText.contains(it) } }
            .map { it.metadata }
            .sortedByDescending { it.currentRating ?: 0.0 }
            .take(limit)
    }

    /**
     * Perfumes cuyo nombre aparece en el texto leído por la cámara.
     * El texto de un frasco trae palabras de más ("eau de parfum", "100 ml"), así que se busca al revés:
     * las palabras del nombre deben estar en lo leído. En nombres de 4 palabras o más se admite que falte una,
     * porque el catálogo a veces es más largo que la caja. Además debe leerse la marca, salvo que se lean al
     * menos dos palabras que distingan el nombre. La palabra que falta no puede ser la concentración.
     * Orden: marca leída, nombre completo, más palabras de variante leídas, nombre leído seguido,
     * más palabras leídas y la nota.
     */
    fun match(recognizedText: String, limit: Int = 5): List<PerfumeMetadata> =
        scored(recognizedText).take(limit).map { it.metadata }

    /** Hay perfumes de la misma marca cuyo nombre es este más alguna palabra */
    fun hasLongerVariants(metadata: PerfumeMetadata): Boolean = metadata.key in keysWithLongerVariants

    /**
     * El nombre es solo la marca ("Prada" de Prada): basta con leer la marca para completarlo,
     * aunque lo que se esté leyendo sea "Prada L'Homme" y aún falte "L'Homme"
     */
    fun isBrandOnlyName(metadata: PerfumeMetadata): Boolean = metadata.key in keysWithBrandOnlyName

    /** El perfume leído, solo si no hay duda: encaja mejor que cualquier otro. Si dos encajan igual, null */
    fun confidentMatch(recognizedText: String): PerfumeMetadata? {
        val candidates = scored(recognizedText)
        val best = candidates.firstOrNull() ?: return null
        if (candidates.size > 1 && candidates[1].rank == best.rank) return null
        return best.metadata
    }

    private class Scored(
        val metadata: PerfumeMetadata,
        brandRead: Boolean,
        /** Palabras de variante leídas (sin la marca ni el relleno) */
        variantWordsRead: Int,
        isComplete: Boolean,
        /** El nombre aparece seguido en lo leído, en su orden */
        isReadAsPhrase: Boolean,
        wordsRead: Int
    ) {
        /** Lo que decide el orden (sin la nota): dos candidatos con el mismo rango son indistinguibles */
        val rank: List<Int> = listOf(
            if (brandRead) 1 else 0, if (isComplete) 1 else 0, variantWordsRead, if (isReadAsPhrase) 1 else 0, wordsRead
        )
    }

    private fun scored(recognizedText: String): List<Scored> {
        val readWords = readWords(recognizedText)
        if (readWords.isEmpty()) return emptyList()
        val compactText = compact(recognizedText)
        val isReadCompact = { compact: String -> compact.length >= MINIMUM_COMPACT_LENGTH && compactText.contains(compact) }

        // Con la marca leída: se compara el nombre de los perfumes de esa marca, tolerando una letra mal leída.
        // Las palabras de una o dos letras de la marca no hacen falta ("By Kilian" con el "by" borrado del frasco)
        val readBrandIndices = entriesByBrand.filter { (brandWords, indices) ->
            brandWords.isNotEmpty() && (significantWords(brandWords).all { isRead(it, readWords) } ||
                isReadCompact(entries[indices[0]].compactBrand))
        }.values.flatten()
        val withBrand = readBrandIndices.mapNotNull { index ->
            val entry = entries[index]
            val read = if (isReadCompact(entry.compactName)) entry.nameWords
            else entry.nameWords.filter { isRead(it, readWords) }.toSet()
            score(entry, read, brandRead = true, compactText = compactText)
        }

        // Sin la marca: palabras leídas exactas y al menos dos que distingan el nombre,
        // o el nombre entero si es largo y tiene alguna distintiva ("LANUIT DE L'HOMME")
        val found = withBrand.map { it.metadata.key }.toSet()
        val withoutBrand = entries.mapNotNull { entry ->
            if (entry.metadata.key in found || entry.distinctiveWords.isEmpty()) return@mapNotNull null
            if (entry.nameWords.size >= MINIMUM_WORDS_WITHOUT_BRAND &&
                entry.compactName.length >= MINIMUM_COMPACT_NAME_WITHOUT_BRAND && isReadCompact(entry.compactName)
            ) {
                return@mapNotNull score(entry, entry.nameWords, brandRead = false, compactText = compactText)
            }
            if (entry.distinctiveWords.size < 2 || (entry.distinctiveWords intersect readWords).size < 2) {
                return@mapNotNull null
            }
            score(entry, entry.nameWords intersect readWords, brandRead = false, compactText = compactText)
        }

        return (withBrand + withoutBrand).sortedWith { lhs, rhs ->
            val byRank = compareRanksDescending(lhs.rank, rhs.rank)
            if (byRank != 0) byRank else (rhs.metadata.currentRating ?: 0.0).compareTo(lhs.metadata.currentRating ?: 0.0)
        }
    }

    companion object {
        // Compiladas una vez: con 17.000 perfumes, crearlas en cada llamada costaba segundos al montar el buscador
        private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")
        private val COMBINING_MARKS = Regex("\\p{Mn}+")
        private val WHITESPACE = Regex("\\s+")

        /** Nombres o marcas más cortos se encontrarían por casualidad dentro de otras palabras */
        private const val MINIMUM_COMPACT_LENGTH = 6

        /**
         * Sin la marca, un nombre leído entero sin espacios basta si es así de largo, de 3 palabras o más y con
         * alguna distintiva ("La Nuit de L'Homme" sí; "Sauvage Elixir" no, sin "Dior" puede ser otra cosa)
         */
        private const val MINIMUM_COMPACT_NAME_WITHOUT_BRAND = 12
        private const val MINIMUM_WORDS_WITHOUT_BRAND = 3

        /** Palabras de nombre que aparecen en muchos perfumes: no sirven para reconocer uno sin la marca */
        private val GENERIC_NAME_WORDS = setOf(
            "eau", "parfum", "parfums", "perfume", "toilette", "cologne", "extrait", "elixir", "intense",
            "pour", "homme", "femme", "men", "women", "him", "her", "the", "edition", "limited", "collection",
            "edp", "edt", "spray", "natural", "vaporisateur", "absolu", "absolue", "original", "classic",
            "sport", "fresh", "paris", "london", "noir", "nuit", "black", "blue", "gold", "rose", "musk", "oud",
            "leau"
        )

        /**
         * Palabras de relleno: no distinguen un perfume de otro de la misma marca. La concentración no es
         * relleno ("Sauvage" y "Sauvage Eau de Parfum" son perfumes distintos), pero "eau" sí
         */
        private val FILLER_WORDS = setOf(
            "eau", "leau", "de", "du", "des", "la", "le", "les", "l", "d", "di", "del", "of", "the", "by", "and", "et",
            "a", "en", "el", "pour", "for", "homme", "femme", "men", "women", "him", "her", "perfume", "spray",
            "natural", "vaporisateur"
        )

        /**
         * Palabras que distinguen la concentración o la versión: si el nombre del catálogo lleva una y no se lee,
         * es otro perfume ("Pour Homme Eau de Parfum" no es la caja de "Pour Homme Eau de Toilette")
         */
        private val CONCENTRATION_WORDS = setOf(
            "parfum", "toilette", "cologne", "extrait", "elixir", "intense", "absolu", "absolue", "edp", "edt"
        )

        private fun compareRanksDescending(lhs: List<Int>, rhs: List<Int>): Int {
            for (i in lhs.indices) {
                if (lhs[i] != rhs[i]) return rhs[i].compareTo(lhs[i])
            }
            return 0
        }

        /** Completo, o en nombres de 4 palabras o más, con una sin leer que no sea la concentración */
        private fun score(entry: Entry, wordsRead: Set<String>, brandRead: Boolean, compactText: String): Scored? {
            if (entry.nameWords.isEmpty()) return null
            val missing = entry.nameWords - wordsRead
            val allowedMissing = missing.size == 1 && entry.nameWords.size >= 4 && missing.none { it in CONCENTRATION_WORDS }
            if (missing.isNotEmpty() && !allowedMissing) return null
            // Incompleto, solo si se lee algo que lo distinga: "Cinéma Eau de Toilette" no es cualquier caja
            val distinctiveWordsRead = (entry.distinctiveWords intersect wordsRead).size
            if (missing.isNotEmpty() && entry.distinctiveWords.isNotEmpty() && distinctiveWordsRead == 0) return null
            return Scored(
                metadata = entry.metadata,
                brandRead = brandRead,
                variantWordsRead = (entry.variantWords intersect wordsRead).size,
                isComplete = missing.isEmpty(),
                isReadAsPhrase = entry.compactName.isNotEmpty() && compactText.contains(entry.compactName),
                wordsRead = wordsRead.size
            )
        }

        /** Por marca, los perfumes cuyo nombre está contenido en el de otro */
        private fun keysWithLongerVariants(entries: List<Entry>, byBrand: Map<Set<String>, List<Int>>): Set<String> {
            val keys = mutableSetOf<String>()
            for (indices in byBrand.values) {
                if (indices.size <= 1) continue
                val indicesByWord = mutableMapOf<String, MutableList<Int>>()
                for (index in indices) {
                    for (word in entries[index].nameWords) indicesByWord.getOrPut(word) { mutableListOf() }.add(index)
                }
                for (index in indices) {
                    val nameWords = entries[index].nameWords
                    // Solo se miran los que comparten su palabra menos repetida en la marca
                    val rarest = nameWords.minByOrNull { indicesByWord.getValue(it).size } ?: continue
                    val hasLonger = indicesByWord.getValue(rarest).any { other ->
                        entries[other].nameWords.size > nameWords.size && entries[other].nameWords.containsAll(nameWords)
                    }
                    if (hasLonger) keys += entries[index].metadata.key
                }
            }
            return keys
        }

        /** Las palabras de 3 letras o más, salvo que no haya ninguna ("By Kilian" → kilian; "Y" → y) */
        private fun significantWords(words: Set<String>): Set<String> {
            val significant = words.filter { it.length >= 3 }.toSet()
            return significant.ifEmpty { words }
        }

        /** Palabras de 4 letras o más que no son genéricas de perfumería ("bois", "imperial") */
        private fun distinctiveWords(nameWords: Set<String>): Set<String> =
            nameWords.filter { it.length >= 4 && it !in GENERIC_NAME_WORDS && !it.all(Char::isDigit) }.toSet()

        /** Separa por cualquier carácter que no sea letra o número ("N°5" → ["n", "5"]) */
        private fun tokens(text: String): List<String> =
            normalize(text).split(NON_ALPHANUMERIC).filter { it.isNotEmpty() }

        /**
         * Palabras leídas por la cámara y, además, cada dos seguidas unidas: los diseños de caja
         * a veces parten una palabra ("ico|nic" → "iconic")
         */
        fun readWords(text: String): Set<String> {
            val tokens = tokens(text)
            return (tokens + tokens.zipWithNext { a, b -> a + b }).toSet()
        }

        /**
         * La cámara a veces confunde una letra ("SAUVACE"): en palabras de 5 o más letras
         * se admite una diferencia; las cortas deben leerse exactas
         */
        private fun isRead(word: String, readWords: Set<String>): Boolean {
            if (word in readWords) return true
            if (word.length < 5) return false
            return readWords.any { abs(it.length - word.length) <= 1 && editDistance(it, word) <= 1 }
        }

        private fun editDistance(lhs: String, rhs: String): Int {
            if (lhs.isEmpty() || rhs.isEmpty()) return maxOf(lhs.length, rhs.length)
            var previous = IntArray(rhs.length + 1) { it }
            for (i in 1..lhs.length) {
                val current = IntArray(rhs.length + 1)
                current[0] = i
                for (j in 1..rhs.length) {
                    val cost = if (lhs[i - 1] == rhs[j - 1]) 0 else 1
                    current[j] = minOf(previous[j] + 1, current[j - 1] + 1, previous[j - 1] + cost)
                }
                previous = current
            }
            return previous[rhs.length]
        }

        /** Palabras normalizadas de un texto, separando por cualquier signo ("N°5" → ["n", "5"]) */
        fun words(text: String): Set<String> = tokens(text).toSet()

        /** Solo letras y números, sin espacios ("La Nuit de L'Homme" → "lanuitdelhomme") */
        fun compact(text: String): String = normalize(text).filter { it.isLetterOrDigit() }

        /** Minúsculas, sin tildes y sin apóstrofes ("L'Homme" → "lhomme") */
        fun normalize(text: String): String =
            Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
                .replace(COMBINING_MARKS, "")
                .replace("'", "")
                .replace("’", "")
    }
}
