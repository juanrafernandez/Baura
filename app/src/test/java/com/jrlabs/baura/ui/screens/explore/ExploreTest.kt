package com.jrlabs.baura.ui.screens.explore

import com.google.common.truth.Truth.assertThat
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jrlabs.baura.MainDispatcherRule
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class ExploreFilterRulesTest {

    @Test
    fun `only the four seasons and the catalog presences are offered`() {
        assertThat(ExploreFilterRules.SEASON_OPTIONS).containsExactly("spring", "summer", "autumn", "winter").inOrder()
        assertThat(ExploreFilterRules.PRESENCE_OPTIONS).containsExactly("intimate", "moderate", "notable", "powerful").inOrder()
    }

    @Test
    fun `year-round perfumes match any season`() {
        assertThat(ExploreFilterRules.matchesSeason(listOf("all"), listOf("winter"))).isTrue()
        assertThat(ExploreFilterRules.matchesSeason(listOf("summer", "spring"), listOf("winter", "spring"))).isTrue()
        assertThat(ExploreFilterRules.matchesSeason(listOf("summer"), listOf("winter"))).isFalse()
        assertThat(ExploreFilterRules.matchesSeason(null, listOf("winter"))).isFalse()
        assertThat(ExploreFilterRules.matchesSeason(null, emptyList())).isTrue()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val manager = mockk<MetadataIndexManager>()

    private fun perfume(key: String, name: String, presence: String? = null, seasons: List<String>? = null) =
        PerfumeMetadata(id = key, key = key, name = name, brand = "dior", presence = presence, recommendedSeason = seasons)

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    @Test
    fun `search waits until the user stops typing`() = runTest {
        coEvery { manager.getAllMetadata() } returns listOf(perfume("dior_sauvage", "Sauvage"), perfume("dior_homme", "Homme"))
        val viewModel = ExploreViewModel(manager)
        advanceUntilIdle()

        viewModel.updateSearchQuery("s")
        viewModel.updateSearchQuery("sa")
        viewModel.updateSearchQuery("sauvage")
        advanceTimeBy(ExploreFilterRules.SEARCH_DEBOUNCE_MS - 50)
        assertThat(viewModel.uiState.value.perfumes).isEmpty()

        advanceUntilIdle()
        assertThat(viewModel.uiState.value.perfumes.map { it.key }).containsExactly("dior_sauvage")
    }

    @Test
    fun `pull to refresh syncs the catalog and filters the new index`() = runTest {
        coEvery { manager.getAllMetadata() } returns listOf(perfume("a", "Alpha", presence = "notable"))
        coEvery { manager.syncIncrementalChanges() } returns setOf("b")
        val viewModel = ExploreViewModel(manager)
        advanceUntilIdle()
        viewModel.toggleFilter("Presencia", "notable")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.perfumes.map { it.key }).containsExactly("a")

        // Tras el sync llega un perfume nuevo con esa estela
        coEvery { manager.getAllMetadata() } returns listOf(perfume("a", "Alpha", presence = "notable"), perfume("b", "Beta", presence = "notable"))
        viewModel.refresh()
        advanceUntilIdle()

        coVerify(exactly = 1) { manager.syncIncrementalChanges() }
        assertThat(viewModel.uiState.value.isRefreshing).isFalse()
        assertThat(viewModel.uiState.value.perfumes.map { it.key }).containsExactly("a", "b")
    }

    @Test
    fun `every match is returned, not only the first 100`() = runTest {
        coEvery { manager.getAllMetadata() } returns (1..250).map { perfume("p$it", "P $it", presence = "powerful") }
        val viewModel = ExploreViewModel(manager)
        advanceUntilIdle()
        viewModel.toggleFilter("Presencia", "powerful")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.perfumes).hasSize(250)
    }

    @Test
    fun `the presence filter matches the catalog values`() = runTest {
        coEvery { manager.getAllMetadata() } returns listOf(
            perfume("a", "Alpha", presence = "intimate"),
            perfume("b", "Beta", presence = "powerful"),
            perfume("c", "Gamma", presence = null)
        )
        val viewModel = ExploreViewModel(manager)
        advanceUntilIdle()
        viewModel.toggleFilter("Presencia", "powerful")
        advanceUntilIdle()
        assertThat(viewModel.uiState.value.perfumes.map { it.key }).containsExactly("b")
    }
}
