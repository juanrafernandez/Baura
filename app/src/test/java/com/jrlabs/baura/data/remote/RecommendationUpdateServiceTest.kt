package com.jrlabs.baura.data.remote

import com.google.common.truth.Truth.assertThat
import com.google.firebase.Timestamp
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.util.Date

/** Equivale a RecommendationUpdateTests en PerfBetaTests.swift */
class RecommendationUpdateServiceTest {

    private val metadataIndexManager = mockk<MetadataIndexManager>()
    private val service = RecommendationUpdateService(mockk(relaxed = true), mockk(relaxed = true), metadataIndexManager)

    private val lastChange = 1_790_000_000_000L

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    // MARK: - needsUpdate

    @Test
    fun `no catalog change since the recommendations means no update`() = runTest {
        // El sync de hoy no trae nada: la hora del sync avanza, el último cambio del catálogo no
        coEvery { metadataIndexManager.latestCatalogChange() } returns lastChange

        assertThat(service.needsUpdate(profile(recsAt = lastChange + 60_000))).isFalse()
        assertThat(service.needsUpdate(profile(recsAt = lastChange - 60_000))).isTrue()
        assertThat(service.needsUpdate(profile(recsAt = null))).isTrue()
    }

    @Test
    fun `without a synced catalog only never calculated profiles need an update`() {
        assertThat(RecommendationUpdateService.needsUpdate(lastChange, null)).isFalse()
        assertThat(RecommendationUpdateService.needsUpdate(null, null)).isTrue()
        assertThat(RecommendationUpdateService.needsUpdate(lastChange, lastChange)).isFalse()
    }

    // MARK: - checkedAt

    @Test
    fun `the checked date is the server time of the latest catalog change, whatever the phone clock says`() {
        val perfumes = listOf(perfume("a", updatedAt = lastChange), perfume("b", updatedAt = null))
        // Reloj atrasado o adelantado: la fecha es la del catálogo
        assertThat(RecommendationUpdateService.checkedAt(lastChange - 3_600_000, perfumes)).isEqualTo(lastChange)
        assertThat(RecommendationUpdateService.checkedAt(lastChange + 86_400_000, perfumes)).isEqualTo(lastChange)
        // El cursor del sync puede ir por delante del índice (un perfume que no se pudo leer)
        assertThat(RecommendationUpdateService.checkedAt(0L, perfumes, latestCatalogChangeMillis = lastChange + 5)).isEqualTo(lastChange + 5)
        // Sin ninguna fecha del catálogo, el reloj del móvil
        assertThat(RecommendationUpdateService.checkedAt(5L, emptyList())).isEqualTo(5L)
    }

    /** Reloj adelantado un día: los cambios del catálogo de hoy se ven en el siguiente arranque */
    @Test
    fun `with the phone clock ahead, later catalog changes are not hidden`() {
        service.now = { lastChange + 86_400_000 }
        val first = service.updateRecommendationsIncrementally(
            profile(recsAt = null), listOf(perfume("a", updatedAt = lastChange)), latestCatalogChangeMillis = lastChange
        )
        assertThat(first.updatedAt.time).isEqualTo(lastChange)
        // Una hora después (hora del servidor) cambia otro perfume: hay que recalcular
        assertThat(RecommendationUpdateService.needsUpdate(first.updatedAt.time, lastChange + 3_600_000)).isTrue()
    }

    // MARK: - updateRecommendationsIncrementally

    @Test
    fun `without changes the recommendations stay and the date covers the catalog`() {
        val recsAt = lastChange
        val p = profile(recsAt = recsAt).copy(
            recommendedPerfumes = listOf(RecommendedPerfume(perfumeId = "a", matchPercentage = 90.0))
        )
        // Reloj del móvil atrasado respecto al servidor
        service.now = { recsAt - 86_400_000 }

        val result = service.updateRecommendationsIncrementally(
            p, listOf(perfume("a", updatedAt = recsAt - 3_600_000)), latestCatalogChangeMillis = lastChange
        )

        assertThat(result.hasChanges).isFalse()
        assertThat(result.perfumesEvaluated).isEqualTo(0)
        assertThat(result.recommendations.map { it.perfumeId }).containsExactly("a")
        assertThat(result.updatedAt.time).isAtLeast(recsAt)
        // Con esa fecha, el siguiente arranque ya no recalcula
        assertThat(RecommendationUpdateService.needsUpdate(result.updatedAt.time, lastChange)).isFalse()
    }

    @Test
    fun `a changed perfume that no longer matches the gender filter is removed`() {
        val p = profile(recsAt = lastChange - 60_000).copy(
            genderFilter = listOf("female"),
            recommendedPerfumes = listOf(RecommendedPerfume(perfumeId = "a", matchPercentage = 90.0))
        )
        service.now = { lastChange }

        val result = service.updateRecommendationsIncrementally(
            p,
            listOf(perfume("a", updatedAt = lastChange, gender = "male"))
        )

        assertThat(result.recommendations).isEmpty()
        assertThat(result.perfumesEvaluated).isEqualTo(1)
        assertThat(result.perfumesRemoved).isEqualTo(1)
        // Se guarda: si no, la lista seguiría mostrando el perfume quitado
        assertThat(result.hasChanges).isTrue()
    }

    // MARK: - Helpers

    private fun profile(recsAt: Long?) = UnifiedProfile(
        id = "p1",
        name = "Test",
        recommendationsUpdatedAt = recsAt?.let { Timestamp(Date(it)) }
    )

    private fun perfume(key: String, updatedAt: Long?, gender: String = "unisex") = PerfumeMetadata(
        id = key,
        key = key,
        name = key,
        gender = gender,
        family = "woody",
        updatedAt = updatedAt?.let { Timestamp(Date(it)) }
    )
}
