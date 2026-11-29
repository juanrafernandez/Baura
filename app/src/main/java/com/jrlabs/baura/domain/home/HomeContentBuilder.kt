package com.jrlabs.baura.domain.home

import com.jrlabs.baura.data.model.PerfumeMetadata
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.model.WishlistItem
import java.time.LocalDate

/** Lo que muestra Inicio: el perfume del día y la segunda fila (lista de deseos y novedad) */
data class HomeContent(
    val dailyPick: DailyPerfumePick? = null,
    val dailyPerfume: PerfumeMetadata? = null,
    val isDailyInWishlist: Boolean = false,
    val wishlistHighlight: PerfumeMetadata? = null,
    val wishlistMatch: HomeHighlights.KnownMatch? = null,
    val noveltyHighlight: PerfumeMetadata? = null,
    val noveltyMatch: HomeHighlights.KnownMatch? = null
)

/**
 * Decide el contenido de Inicio con las mismas reglas que HomeTabView.swift:
 * - el perfume del día, sin los ya probados; el fijado hoy se mantiene mientras siga siendo válido
 *   (sin probar y aún recomendado en su perfil);
 * - de la lista de deseos, sin repetir el del día;
 * - la novedad, sin repetir el del día ni lo que ya ha probado o tiene en la lista.
 */
object HomeContentBuilder {

    fun build(
        personalProfiles: List<UnifiedProfile>,
        tried: List<TriedPerfume>,
        wishlist: List<WishlistItem>,
        catalog: List<PerfumeMetadata>,
        lookup: (String) -> PerfumeMetadata?,
        pinned: DailyPerfumeStore.PinnedPick?,
        today: LocalDate = LocalDate.now()
    ): HomeContent {
        val triedIds = tried.map { it.perfumeId }.toSet()
        val isAvailable = { perfumeId: String ->
            val metadata = lookup(perfumeId)
            metadata != null && metadata.key !in triedIds && metadata.id !in triedIds
        }

        val pick = pinnedPick(personalProfiles, pinned, isAvailable)
            ?: DailyPerfumePicker.pick(personalProfiles, today) { isAvailable(it.perfumeId) }
        val dailyPerfume = pick?.let { lookup(it.recommendation.perfumeId) }
        val validPick = pick.takeIf { dailyPerfume != null }
        val dailyIds = dailyPerfume?.let { setOf(it.id, it.key) }.orEmpty()

        val wishlistHighlight = HomeHighlights.wishlistPick(wishlist, dailyIds, today)
            ?.let { lookup(it.perfumeId) }

        val excluded = triedIds + wishlist.map { it.perfumeId } + dailyIds
        val novelty = HomeHighlights.novelty(catalog, HomeHighlights.genders(personalProfiles), excluded, today)

        return HomeContent(
            dailyPick = validPick,
            dailyPerfume = dailyPerfume,
            isDailyInWishlist = dailyPerfume != null && wishlist.any { it.perfumeId == dailyPerfume.id || it.perfumeId == dailyPerfume.key },
            wishlistHighlight = wishlistHighlight,
            wishlistMatch = wishlistHighlight?.let { HomeHighlights.knownMatch(it.id, it.key, personalProfiles) },
            noveltyHighlight = novelty,
            noveltyMatch = novelty?.let { HomeHighlights.knownMatch(it.id, it.key, personalProfiles) }
        )
    }

    private fun pinnedPick(
        profiles: List<UnifiedProfile>,
        pinned: DailyPerfumeStore.PinnedPick?,
        isAvailable: (String) -> Boolean
    ): DailyPerfumePick? {
        pinned ?: return null
        val profile = profiles.firstOrNull { it.id == pinned.profileId } ?: return null
        val recommendation = DailyPerfumePicker.activeRecommendations(profile)
            .firstOrNull { it.perfumeId == pinned.perfumeId } ?: return null
        if (!isAvailable(recommendation.perfumeId)) return null
        return DailyPerfumePick(profile, recommendation)
    }
}
