package com.jrlabs.baura.domain.search

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.domain.search.PerfumeCameraReading.Outcome
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Port de PerfumeCameraReadingTests (PerfBetaTests/PerfumeQuickSearchTests.swift) */
class PerfumeCameraReadingTest {

    private fun perfume(key: String, name: String, brand: String, brandName: String, popularity: Double) =
        PerfumeMetadata(id = key, name = name, brand = brand, brandName = brandName, key = key,
            gender = "male", family = "woody", popularity = popularity)

    private val matcher = PerfumeSearchMatcher(listOf(
        perfume("dior_sauvage", "Sauvage", "dior", "Dior", 9.0),
        perfume("dior_sauvage_elixir", "Sauvage Elixir", "dior", "Dior", 8.0),
        perfume("chanel_bleu", "Bleu de Chanel", "chanel", "Chanel", 9.0),
        perfume("montblanc_legend", "Legend", "montblanc", "Montblanc", 8.4),
        perfume("montblanc_legend_blue", "Legend Blue", "montblanc", "Montblanc", 6.7)
    ))

    private fun at(seconds: Double) = (1_000_000 + seconds * 1000).toLong()

    private fun key(outcome: Outcome) = when (outcome) {
        Outcome.Reading -> "reading"
        is Outcome.Candidate -> "candidate:${outcome.metadata.key}"
        is Outcome.Options -> "options:" + outcome.matches.joinToString(",") { it.key }
        is Outcome.Confirmed -> "confirmed:${outcome.metadata.key}"
    }

    private fun PerfumeCameraReading.eval(seconds: Double, with: PerfumeSearchMatcher = matcher) =
        key(evaluate(with, at(seconds)))

    /** La marca se ve arriba y el nombre al bajar la cámara: se juntan aunque no se vean a la vez */
    @Test
    fun `composes text read while moving the camera`() {
        val reading = PerfumeCameraReading()
        reading.add(listOf("DIOR"), at(0.0))
        assertThat(reading.eval(0.0)).isEqualTo("reading")
        reading.add(listOf("SAUVAGE", "EAU DE PARFUM"), at(0.5))
        assertThat(reading.eval(0.5)).isEqualTo("candidate:dior_sauvage")
        assertThat(reading.text(at(0.5))).contains("DIOR")
    }

    /** Nada se decide antes del segundo de lectura, aunque lo primero ya encaje */
    @Test
    fun `waits at least one second before confirming`() {
        val reading = PerfumeCameraReading()
        reading.add(listOf("BLEU DE CHANEL"), at(0.0))
        assertThat(reading.eval(0.0)).isEqualTo("candidate:chanel_bleu")
        assertThat(reading.eval(0.8)).isEqualTo("candidate:chanel_bleu")
        assertThat(reading.eval(1.0)).isEqualTo("confirmed:chanel_bleu")
    }

    /** "Legend" tiene variantes ("Legend Blue"): se espera más por si se lee la palabra que falta */
    @Test
    fun `waits longer when longer variants exist`() {
        assertThat(matcher.hasLongerVariants(perfume("montblanc_legend", "Legend", "montblanc", "Montblanc", 8.4))).isTrue()
        val reading = PerfumeCameraReading()
        reading.add(listOf("MONTBLANC", "LEGEND"), at(0.0))
        assertThat(reading.eval(0.0)).isEqualTo("candidate:montblanc_legend")
        assertThat(reading.eval(1.0)).isEqualTo("candidate:montblanc_legend")
        // "BLUE" llega tarde (más pequeño, otro color): aún no se había decidido
        reading.add(listOf("BLUE"), at(1.8))
        assertThat(reading.eval(1.8)).isEqualTo("candidate:montblanc_legend_blue")
        assertThat(reading.eval(2.4)).isEqualTo("confirmed:montblanc_legend_blue")
        // Sin "BLUE", al final es Legend
        val plain = PerfumeCameraReading()
        plain.add(listOf("MONTBLANC", "LEGEND"), at(0.0))
        plain.eval(0.0)
        assertThat(plain.eval(1.9)).isEqualTo("candidate:montblanc_legend")
        assertThat(plain.eval(2.0)).isEqualTo("confirmed:montblanc_legend")
    }

    /** Lo leído después cambia el resultado: "Sauvage" pasa a "Sauvage Elixir" y vuelve a esperar */
    @Test
    fun `later text refines the match before confirming`() {
        val reading = PerfumeCameraReading()
        reading.add(listOf("DIOR", "SAUVAGE"), at(0.0))
        reading.eval(0.0)
        reading.add(listOf("ELIXIR"), at(0.9))
        assertThat(reading.eval(0.9)).isEqualTo("candidate:dior_sauvage_elixir")
        assertThat(reading.eval(1.2)).isEqualTo("candidate:dior_sauvage_elixir")
        assertThat(reading.eval(1.5)).isEqualTo("confirmed:dior_sauvage_elixir")
        // "Sauvage" a secas tiene variantes: no se habría confirmado antes de 2 s
        val plain = PerfumeCameraReading()
        plain.add(listOf("DIOR", "SAUVAGE"), at(0.0))
        plain.eval(0.0)
        assertThat(plain.eval(1.5)).isEqualTo("candidate:dior_sauvage")
        assertThat(plain.eval(2.0)).isEqualTo("confirmed:dior_sauvage")
    }

    /** Al apuntar a otro perfume, lo del anterior se olvida a los pocos segundos y la lectura empieza de nuevo */
    @Test
    fun `forgets text of a previous perfume`() {
        val reading = PerfumeCameraReading()
        reading.add(listOf("DIOR"), at(0.0))
        reading.eval(0.0)
        reading.add(listOf("BLEU DE CHANEL"), at(6.0))
        assertThat(reading.text(at(6.0))).doesNotContain("DIOR")
        assertThat(reading.eval(6.0)).isEqualTo("candidate:chanel_bleu")
        // Han pasado 6 s desde el primer texto, pero la lectura de este perfume acaba de empezar
        assertThat(reading.eval(6.7)).isEqualTo("candidate:chanel_bleu")
        assertThat(reading.eval(7.0)).isEqualTo("confirmed:chanel_bleu")
    }

    /** "Prada" (solo la marca) se completa al leer "PRADA": se espera 4 s por si llega "L'HOMME" */
    @Test
    fun `brand only name waits for the rest of the name`() {
        val prada = PerfumeSearchMatcher(listOf(
            perfume("prada_prada", "Prada", "prada", "Prada", 0.0),
            perfume("prada_prada_lhomme", "Prada L'Homme", "prada", "Prada", 8.0)
        ))
        val reading = PerfumeCameraReading()
        reading.add(listOf("PRADA"), at(0.0))
        assertThat(reading.eval(0.0, prada)).isEqualTo("candidate:prada_prada")
        assertThat(reading.eval(3.0, prada)).isEqualTo("candidate:prada_prada")
        // "PRADA" salió del encuadre hace 3,5 s, pero se recuerda
        reading.add(listOf("L'HOMME"), at(3.5))
        assertThat(reading.eval(3.5, prada)).isEqualTo("candidate:prada_prada_lhomme")
        assertThat(reading.eval(4.2, prada)).isEqualTo("confirmed:prada_prada_lhomme")
        // Sin nada más, al final es "Prada"
        val plain = PerfumeCameraReading()
        plain.add(listOf("PRADA"), at(0.0))
        plain.eval(0.0, prada)
        assertThat(plain.eval(3.9, prada)).isEqualTo("candidate:prada_prada")
        assertThat(plain.eval(4.0, prada)).isEqualTo("confirmed:prada_prada")
    }
}

/** Port de RecentPerfumesStoreTests */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RecentPerfumesStoreTest {

    private val store = RecentPerfumesStore(
        RuntimeEnvironment.getApplication().getSharedPreferences("RecentPerfumesStoreTest", 0).also { it.edit().clear().commit() }
    )

    @Test
    fun `most recent first and a repeated one moves to the top`() {
        store.add("a", "u1")
        store.add("b", "u1")
        store.add("a", "u1")
        assertThat(store.load("u1")).containsExactly("a", "b").inOrder()
    }

    @Test
    fun `keeps at most the limit`() {
        repeat(15) { store.add("p$it", "u1") }
        val recents = store.load("u1")
        assertThat(recents).hasSize(RecentPerfumesStore.LIMIT)
        assertThat(recents.first()).isEqualTo("p14")
    }

    @Test
    fun `separated by user and clear all`() {
        store.add("a", "u1")
        store.add("b", "u2")
        assertThat(store.load("u2")).containsExactly("b")
        store.clear("u1")
        assertThat(store.load("u1")).isEmpty()
        assertThat(store.load("u2")).containsExactly("b")
        store.clearAll()
        assertThat(store.load("u2")).isEmpty()
    }
}
