package com.jrlabs.baura.data.local

import android.content.Context
import org.robolectric.RuntimeEnvironment
import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.local.catalog.SyncCursor
import com.jrlabs.baura.data.model.PerfumeMetadata
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CacheManagerTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val cacheManager = CacheManager(context)

    @Test
    fun `the catalog is stored in permanent storage, not in cacheDir`() = runTest {
        assertThat(cacheManager.saveIndex(listOf(PerfumeMetadata(id = "a")))).isTrue()

        assertThat(File(context.filesDir, "baura_cache/perfume_metadata_index.json").exists()).isTrue()
        assertThat(File(context.cacheDir, "baura_cache").exists()).isFalse()
        assertThat(cacheManager.loadIndex()!!.map { it.id }).containsExactly("a")
    }

    @Test
    fun `clearing user data keeps the catalog`() = runTest {
        cacheManager.saveIndex(listOf(PerfumeMetadata(id = "a")))
        cacheManager.save(listOf("q"), "questions_cache_profile")
        cacheManager.save(listOf("p"), "${CacheManager.KEY_USER_PROFILES}_uid1")
        cacheManager.save(listOf("p"), "${CacheManager.KEY_USER_PROFILES}_uid2")

        cacheManager.clearUserData()

        assertThat(cacheManager.exists(CacheManager.KEY_PERFUME_METADATA)).isTrue()
        assertThat(cacheManager.exists("questions_cache_profile")).isTrue()
        assertThat(cacheManager.exists("${CacheManager.KEY_USER_PROFILES}_uid1")).isFalse()
        assertThat(cacheManager.exists("${CacheManager.KEY_USER_PROFILES}_uid2")).isFalse()
    }

    @Test
    fun `cursors and index version round trip exactly`() = runTest {
        cacheManager.saveCursor("c", SyncCursor(1_700_000_000, 987_654_321))
        cacheManager.setIndexVersion(16)

        assertThat(cacheManager.loadCursor("c")).isEqualTo(SyncCursor(1_700_000_000, 987_654_321))
        assertThat(cacheManager.getIndexVersion()).isEqualTo(16)

        cacheManager.saveCursor("c", null)
        assertThat(cacheManager.loadCursor("c")).isNull()
    }
}
