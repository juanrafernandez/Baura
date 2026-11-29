package com.jrlabs.baura.data.model

import com.google.common.truth.Truth.assertThat
import com.google.firebase.Timestamp
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Test

/** Las fechas que usa el recálculo de recomendaciones (P0.7) tienen que sobrevivir a la caché local */
class TimestampCacheTest {

    // Misma configuración que CacheManager
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }

    @Test
    fun `perfume updatedAt survives the disk cache`() {
        val original = listOf(PerfumeMetadata(id = "a", key = "a", updatedAt = Timestamp(1_790_000_000, 123_456_789)))
        val serializer = ListSerializer(PerfumeMetadata.serializer())

        val restored = json.decodeFromString(serializer, json.encodeToString(serializer, original))

        assertThat(restored.single().updatedAt).isEqualTo(Timestamp(1_790_000_000, 123_456_789))
    }

    @Test
    fun `profile recommendationsUpdatedAt survives the disk cache`() {
        val original = UnifiedProfile(id = "p", name = "Test", recommendationsUpdatedAt = Timestamp(1_790_000_000, 5))

        val restored = json.decodeFromString(UnifiedProfile.serializer(), json.encodeToString(UnifiedProfile.serializer(), original))

        assertThat(restored.recommendationsUpdatedAt).isEqualTo(Timestamp(1_790_000_000, 5))
    }

    @Test
    fun `caches written before the change still load, without the date`() {
        val old = """[{"id":"a","key":"a","name":"A"}]"""
        val restored = json.decodeFromString(ListSerializer(PerfumeMetadata.serializer()), old)
        assertThat(restored.single().updatedAt).isNull()
    }
}
