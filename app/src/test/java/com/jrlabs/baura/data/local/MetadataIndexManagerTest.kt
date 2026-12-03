package com.jrlabs.baura.data.local

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.local.MetadataIndexManager.Companion.CURRENT_INDEX_VERSION
import com.jrlabs.baura.data.local.MetadataIndexManager.Companion.DELETIONS_CURSOR_KEY
import com.jrlabs.baura.data.local.MetadataIndexManager.Companion.UPDATES_CURSOR_KEY
import com.jrlabs.baura.data.local.catalog.CatalogLocalStore
import com.jrlabs.baura.data.local.catalog.CatalogRemoteSource
import com.jrlabs.baura.data.local.catalog.RemoteDeletion
import com.jrlabs.baura.data.local.catalog.RemotePerfume
import com.jrlabs.baura.data.local.catalog.SyncCursor
import com.jrlabs.baura.data.model.PerfumeMetadata
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import com.google.firebase.crashlytics.FirebaseCrashlytics
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

class MetadataIndexManagerTest {

    private val dispatcher = StandardTestDispatcher()
    private val store = FakeStore()
    private val remote = FakeRemote()
    private var clock = 1_700_000_000_000L
    private val manager = MetadataIndexManager(store, remote, dispatcher) { clock }

    // AppLogger envía info/warning/error a Crashlytics, que no está inicializado en los tests de JVM
    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    private fun test(block: suspend TestScope.() -> Unit) = runTest(dispatcher) { block() }

    // MARK: - Full download

    @Test
    fun `first launch downloads the whole index and saves cursors from server times`() = test {
        remote.all = listOf(perfume("a", 100), perfume("b", 300), perfume("c", 200))

        val index = manager.getMetadataIndex()

        assertThat(index.map { it.id }).containsExactly("a", "b", "c")
        assertThat(store.index!!.map { it.id }).containsExactly("a", "b", "c")
        assertThat(store.version).isEqualTo(CURRENT_INDEX_VERSION)
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(300, 0))
        assertThat(store.cursors[DELETIONS_CURSOR_KEY]).isNull()
        assertThat(store.lastSync).isEqualTo(clock)
    }

    @Test
    fun `an index saved by an older version is downloaded again`() = test {
        store.index = listOf(meta("old"))
        store.version = 12
        remote.all = listOf(perfume("new", 10))

        assertThat(manager.getMetadataIndex().map { it.id }).containsExactly("new")
        assertThat(remote.fullDownloads).isEqualTo(1)
    }

    @Test
    fun `a current index on disk is loaded without touching Firestore`() = test {
        store.index = listOf(meta("a"))
        store.version = CURRENT_INDEX_VERSION

        assertThat(manager.getMetadataIndex().map { it.id }).containsExactly("a")
        assertThat(remote.calls).isEmpty()
    }

    @Test
    fun `a failed download is not cached and the next call retries`() = test {
        remote.failFullDownload = true
        assertThat(manager.getAllMetadata()).isEmpty()
        assertThat(store.version).isEqualTo(0)

        remote.failFullDownload = false
        remote.all = listOf(perfume("a", 1))
        assertThat(manager.getAllMetadata().map { it.id }).containsExactly("a")
    }

    @Test
    fun `an empty catalogue is a failure, is not cached and the next call retries`() = test {
        remote.all = emptyList()
        assertThat(manager.getAllMetadata()).isEmpty()
        assertThat(store.index).isNull()
        assertThat(store.version).isEqualTo(0)

        remote.all = listOf(perfume("a", 1))
        assertThat(manager.getAllMetadata().map { it.id }).containsExactly("a")
        assertThat(remote.fullDownloads).isEqualTo(2)
    }

    @Test
    fun `undecodable documents are skipped but still move the cursor`() = test {
        remote.all = listOf(perfume("a", 1), RemotePerfume("broken", null, SyncCursor(9, 0)))

        assertThat(manager.getMetadataIndex().map { it.id }).containsExactly("a")
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(9, 0))
    }

    // MARK: - Incremental sync

    @Test
    fun `incremental sync asks for changes after the server cursor, not the device clock`() = test {
        givenSyncedIndex(updatesCursor = SyncCursor(500, 7))
        clock += 365L * 24 * 3600 * 1000 // reloj del móvil muy adelantado

        manager.syncIncrementalChanges()

        assertThat(remote.updatedAfter).containsExactly(SyncCursor(500, 7))
    }

    @Test
    fun `updated and new perfumes are merged and the cursor moves to the newest updatedAt`() = test {
        givenSyncedIndex(meta("a", name = "Old"), meta("b"))
        remote.updates = listOf(perfume("a", 900, name = "New"), perfume("z", 800))

        val changed = manager.syncIncrementalChanges()

        assertThat(manager.getMetadataIndex().map { it.id to it.name })
            .containsExactly("a" to "New", "b" to "b", "z" to "z").inOrder()
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(900, 0))
        assertThat(changed).containsExactly("a", "key_a", "z", "key_z")
    }

    @Test
    fun `deleted perfumes are removed and the deletions cursor moves to the newest deletedAt`() = test {
        givenSyncedIndex(meta("a"), meta("b"), meta("c"), updatesCursor = SyncCursor(100, 0))
        remote.deletions = listOf(RemoteDeletion("b", SyncCursor(150, 0)), RemoteDeletion("c", SyncCursor(170, 0)))

        val changed = manager.syncIncrementalChanges()

        assertThat(store.index!!.map { it.id }).containsExactly("a")
        // Sin cursor de borrados, se parte del de cambios
        assertThat(remote.deletedAfter).containsExactly(SyncCursor(100, 0))
        assertThat(store.cursors[DELETIONS_CURSOR_KEY]).isEqualTo(SyncCursor(170, 0))
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(100, 0))
        assertThat(changed).containsExactly("b", "c")
    }

    @Test
    fun `each query uses its own cursor`() = test {
        givenSyncedIndex(updatesCursor = SyncCursor(100, 0), deletionsCursor = SyncCursor(40, 0))

        manager.syncIncrementalChanges()

        assertThat(remote.updatedAfter).containsExactly(SyncCursor(100, 0))
        assertThat(remote.deletedAfter).containsExactly(SyncCursor(40, 0))
    }

    @Test
    fun `cursors do not move if the cache cannot be saved`() = test {
        givenSyncedIndex(meta("a"), updatesCursor = SyncCursor(100, 0))
        remote.updates = listOf(perfume("a", 900))
        remote.deletions = listOf(RemoteDeletion("x", SyncCursor(950, 0)))
        store.failSaves = true

        val failure = runCatching { manager.syncIncrementalChanges() }.exceptionOrNull()

        assertThat(failure).isNotNull()
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(100, 0))
        assertThat(store.cursors[DELETIONS_CURSOR_KEY]).isNull()
    }

    @Test
    fun `if deleted_perfumes fails, changes are applied but the deletions cursor stays`() = test {
        givenSyncedIndex(meta("a"), updatesCursor = SyncCursor(100, 0), deletionsCursor = SyncCursor(90, 0))
        val lastSyncBefore = store.lastSync
        remote.updates = listOf(perfume("n", 200))
        remote.failDeletions = true
        clock += 1000

        manager.syncIncrementalChanges()

        assertThat(store.index!!.map { it.id }).containsExactly("a", "n")
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(200, 0))
        assertThat(store.cursors[DELETIONS_CURSOR_KEY]).isEqualTo(SyncCursor(90, 0))
        assertThat(store.lastSync).isEqualTo(lastSyncBefore)
    }

    @Test
    fun `no changes keeps the index and the cursors`() = test {
        givenSyncedIndex(meta("a"), updatesCursor = SyncCursor(100, 0), deletionsCursor = SyncCursor(80, 0))
        val savesBefore = store.saves

        assertThat(manager.syncIncrementalChanges()).isEmpty()
        assertThat(store.saves).isEqualTo(savesBefore)
        assertThat(store.cursors[UPDATES_CURSOR_KEY]).isEqualTo(SyncCursor(100, 0))
        assertThat(store.cursors[DELETIONS_CURSOR_KEY]).isEqualTo(SyncCursor(80, 0))
    }

    @Test
    fun `without a previous sync there is nothing to sync`() = test {
        assertThat(manager.syncIncrementalChanges()).isEmpty()
        assertThat(remote.calls).isEmpty()
    }

    @Test
    fun `simultaneous syncs share a single Firestore query`() = test {
        givenSyncedIndex(meta("a"))
        remote.updates = listOf(perfume("a", 900))
        remote.gate = CompletableDeferred()

        val first = async { manager.syncIncrementalChanges() }
        val second = async { manager.syncIncrementalChanges() }
        advanceUntilIdle()
        remote.gate!!.complete(Unit)

        assertThat(first.await()).isEqualTo(second.await())
        assertThat(remote.updatedAfter).hasSize(1)
    }

    @Test
    fun `latest catalog change comes from the server cursor`() = test {
        givenSyncedIndex(updatesCursor = SyncCursor(1_000, 500_000_000))
        assertThat(manager.latestCatalogChange()).isEqualTo(1_000_500L)
    }

    @Test
    fun `a sync without news moves the sync time but not the latest catalog change`() = test {
        givenSyncedIndex(meta("a"), updatesCursor = SyncCursor(1_000, 0))
        val lastSyncBefore = store.lastSync

        clock += 86_400_000
        assertThat(manager.syncIncrementalChanges()).isEmpty()

        assertThat(manager.latestCatalogChange()).isEqualTo(1_000_000L)
        assertThat(store.lastSync).isAtLeast(lastSyncBefore)
    }

    @Test
    fun `without a cursor the latest catalog change is the newest updatedAt in memory`() = test {
        store.index = listOf(
            meta("a").copy(updatedAt = com.google.firebase.Timestamp(2_000, 0)),
            meta("b").copy(updatedAt = com.google.firebase.Timestamp(3_000, 0)),
            meta("c")
        )
        store.version = CURRENT_INDEX_VERSION
        manager.getMetadataIndex()

        assertThat(manager.latestCatalogChange()).isEqualTo(3_000_000L)
    }

    @Test
    fun `knowing there is a cached index does not load it`() = test {
        assertThat(manager.hasCachedIndex()).isFalse()
        givenSyncedIndex(meta("a"))
        assertThat(manager.hasCachedIndex()).isTrue()
        assertThat(store.loads).isEqualTo(0)
    }

    // MARK: - SyncCursor

    @Test
    fun `sync cursor keeps nanoseconds and orders by seconds then nanoseconds`() {
        val cursor = SyncCursor(1_700_000_000, 123_456_789)
        assertThat(SyncCursor.decode(cursor.encode())).isEqualTo(cursor)
        assertThat(SyncCursor.decode("garbage")).isNull()
        assertThat(SyncCursor(5, 2)).isGreaterThan(SyncCursor(5, 1))
        assertThat(SyncCursor(6, 0)).isGreaterThan(SyncCursor(5, 999_999_999))
        assertThat(SyncCursor.fromMillis(1_500)).isEqualTo(SyncCursor(1, 500_000_000))
    }

    // MARK: - Helpers

    private fun givenSyncedIndex(
        vararg items: PerfumeMetadata,
        updatesCursor: SyncCursor = SyncCursor(100, 0),
        deletionsCursor: SyncCursor? = null
    ) {
        store.index = items.toList()
        store.version = CURRENT_INDEX_VERSION
        store.lastSync = clock - 3_600_000
        store.cursors[UPDATES_CURSOR_KEY] = updatesCursor
        deletionsCursor?.let { store.cursors[DELETIONS_CURSOR_KEY] = it }
    }

    private fun meta(id: String, name: String = id) = PerfumeMetadata(id = id, key = "key_$id", name = name)

    private fun perfume(id: String, updatedAtSeconds: Long, name: String = id) =
        RemotePerfume(id, meta(id, name), SyncCursor(updatedAtSeconds, 0))

    private class FakeStore : CatalogLocalStore {
        var index: List<PerfumeMetadata>? = null
        var version = 0
        var lastSync: Long? = null
        val cursors = mutableMapOf<String, SyncCursor>()
        var failSaves = false
        var saves = 0

        var loads = 0
        override suspend fun loadIndex(): List<PerfumeMetadata>? { loads++; return index }
        override suspend fun hasIndex() = !index.isNullOrEmpty()
        override suspend fun saveIndex(index: List<PerfumeMetadata>): Boolean {
            if (failSaves) return false
            saves++
            this.index = index
            return true
        }
        override suspend fun clearIndex() { index = null }
        override suspend fun getIndexVersion() = version
        override suspend fun setIndexVersion(version: Int) { this.version = version }
        override suspend fun getLastSyncTimestamp() = lastSync
        override suspend fun saveLastSyncTimestamp(timestamp: Long) { lastSync = timestamp }
        override suspend fun loadCursor(key: String) = cursors[key]
        override suspend fun saveCursor(key: String, cursor: SyncCursor?) {
            if (cursor == null) cursors.remove(key) else cursors[key] = cursor
        }
    }

    private class FakeRemote : CatalogRemoteSource {
        var all = emptyList<RemotePerfume>()
        var updates = emptyList<RemotePerfume>()
        var deletions = emptyList<RemoteDeletion>()
        var failFullDownload = false
        var failDeletions = false
        var gate: CompletableDeferred<Unit>? = null
        var fullDownloads = 0
        val updatedAfter = mutableListOf<SyncCursor>()
        val deletedAfter = mutableListOf<SyncCursor>()
        val calls get() = List(fullDownloads) { "all" } + updatedAfter.map { "updates" } + deletedAfter.map { "deletions" }

        override suspend fun fetchAllPerfumes(): List<RemotePerfume> {
            if (failFullDownload) error("PERMISSION_DENIED")
            fullDownloads++
            return all
        }

        override suspend fun fetchPerfumesUpdatedAfter(cursor: SyncCursor): List<RemotePerfume> {
            updatedAfter += cursor
            gate?.await()
            return updates
        }

        override suspend fun fetchDeletionsAfter(cursor: SyncCursor): List<RemoteDeletion> {
            deletedAfter += cursor
            if (failDeletions) error("PERMISSION_DENIED")
            return deletions
        }
    }
}
