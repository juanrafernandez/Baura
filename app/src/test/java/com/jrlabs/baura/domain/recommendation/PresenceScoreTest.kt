package com.jrlabs.baura.domain.recommendation

import com.google.common.truth.Truth.assertThat
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.jrlabs.baura.data.model.Perfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.UnifiedProfileMetadata
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.unmockkStatic
import org.junit.After
import org.junit.Before
import org.junit.Test

/** Perfume sin datos de estela: mitad de puntos, ni premia ni castiga lo que no sabemos (como iOS) */
class PresenceScoreTest {

    @Before
    fun stubCrashlytics() {
        mockkStatic(FirebaseCrashlytics::class)
        every { FirebaseCrashlytics.getInstance() } returns mockk(relaxed = true)
    }

    @After
    fun unstubCrashlytics() = unmockkStatic(FirebaseCrashlytics::class)

    private val profile = UnifiedProfile(
        name = "Test", primaryFamily = "woody", genderPreference = "unisex",
        metadata = UnifiedProfileMetadata(presencePreference = "moderate")
    )

    private fun score(presence: String?) = RecommendationScoring.calculatePerfumeMatch(
        Perfume(id = "p", key = "p", name = "P", family = "woody", gender = "unisex", presence = presence),
        profile
    ).totalScore

    @Test
    fun `a perfume without presence data gets half the presence points`() {
        val exact = score("moderate")
        val unknown = score(null)
        val far = score("powerful")
        assertThat(unknown).isLessThan(exact)
        assertThat(unknown).isGreaterThan(far)
        // Sin dato vale lo mismo que estar a un nivel (mitad de puntos)
        assertThat(unknown).isWithin(0.001).of(score("notable"))
        assertThat(score("")).isWithin(0.001).of(unknown)
    }
}
