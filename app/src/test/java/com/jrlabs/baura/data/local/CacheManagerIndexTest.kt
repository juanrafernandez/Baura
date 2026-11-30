package com.jrlabs.baura.data.local

import com.google.common.truth.Truth.assertThat
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jrlabs.baura.data.model.PerfumeMetadata
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CacheManagerIndexTest {

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    @Test
    fun `has index only with a saved index that has perfumes`() = runTest {
        val cache = CacheManager(RuntimeEnvironment.getApplication())
        cache.clearIndex()
        assertThat(cache.hasIndex()).isFalse()

        cache.saveIndex(emptyList())
        assertThat(cache.hasIndex()).isFalse()

        cache.saveIndex(listOf(PerfumeMetadata(id = "a", key = "a", name = "A")))
        assertThat(cache.hasIndex()).isTrue()

        cache.clearIndex()
        assertThat(cache.hasIndex()).isFalse()
    }
}
