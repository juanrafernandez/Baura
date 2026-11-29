package com.jrlabs.baura.domain.search

import com.google.common.truth.Truth.assertThat
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.PerfumeMetadata
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test

class PerfumeSearchIndexTest {

    private val manager = mockk<MetadataIndexManager>()
    private val index = PerfumeSearchIndex(manager)

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    @Test
    fun `the matcher is built once and rebuilt only when the index changes`() = runTest {
        val first = listOf(PerfumeMetadata(id = "a", key = "a", name = "Aventus", brand = "creed"))
        coEvery { manager.getAllMetadata() } returns first
        val matcher = index.matcher()
        assertThat(index.matcher()).isSameInstanceAs(matcher)

        // Tras un sync, el índice en memoria es otra lista: se rehace con los perfumes nuevos
        val synced = first + PerfumeMetadata(id = "b", key = "b", name = "Bleu", brand = "chanel")
        coEvery { manager.getAllMetadata() } returns synced
        val rebuilt = index.matcher()
        assertThat(rebuilt).isNotSameInstanceAs(matcher)
        assertThat(rebuilt.search("bleu").map { it.key }).containsExactly("b")
    }
}
