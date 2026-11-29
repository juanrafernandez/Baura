package com.jrlabs.baura.domain.search

import com.google.common.truth.Truth.assertWithMessage
import com.jrlabs.baura.data.model.PerfumeMetadata
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Cajas reales contra el catálogo completo. Port de CatalogCameraProbeTests.swift.
 *
 * Opcional: se salta si no hay catálogo. El catálogo es la caché del índice de la app en el emulador:
 *   mkdir -p app/build/catalog-probe
 *   adb exec-out run-as com.jrlabs.baura cat files/baura_cache/perfume_metadata_index.json \
 *     > app/build/catalog-probe/perfume_metadata_index.json
 * (en `build/`, que no se sube al repositorio). Para un caso nuevo, añadir lo que leyó la cámara y el perfume.
 */
class CatalogCameraProbeTest {

    /** Texto leído → key del perfume (null: varios encajan igual y la app pregunta cuál es) */
    private val boxes: List<Pair<String, String?>> = listOf(
        "LA NUIT DE L'HOMME\nYVES SAINT LAURENT\nEAU DE TOILETTE\nVAPORISATEUR - SPRAY\n2.0 fl.oz.\ne60 ml" to "yves_saint_laurent_la_nuit_de_lhomme",
        "LANUIT DE L'HOMME\nYVESSAINTLAURENT\nEAU DE TOILETTE\nVAPORISATEUR - SPRAY" to "yves_saint_laurent_la_nuit_de_lhomme",
        "LANUIT DE L'HOMME\nEAU DE TOILETTE\nVAPORISATEUR - SPRAY" to "yves_saint_laurent_la_nuit_de_lhomme",
        "ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE TOILETTE\n125 ml" to "issey_miyake_leau_dissey_pour_homme",
        "ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE" to "issey_miyake_leau_dissey_pour_homme",
        "ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE PARFUM" to "issey_miyake_leau_dissey_pour_homme_eau_de_parfum",
        "DIOR\nSAUVAGE\nEAU DE TOILETTE\n100 ml" to "dior_sauvage",
        "DIOR\nSAUVAGE\nEAU DE PARFUM\n100 ml" to "dior_sauvage_eau_de_parfum",
        "DIOR\nSAUVAGE\nELIXIR" to "dior_sauvage_elixir",
        "BLEU\nDE\nCHANEL\nPARIS\nEAU DE PARFUM" to "chanel_bleu_de_chanel_eau_de_parfum",
        "JEAN PAUL GAULTIER\nLE MALE\nEAU DE TOILETTE" to "jean_paul_gaultier_le_male",
        "ARMAF\nclub de nuit\nintense man\nEAU DE TOILETTE" to "armaf_club_de_nuit_intense_man",
        "CREED\nAVENTUS\nMILLESIME" to "creed_aventus",
        "VERSACE\nEROS\nEAU DE TOILETTE" to "versace_eros",
        "CAROLINA HERRERA\nGOOD GIRL\nEAU DE PARFUM" to "carolina_herrera_good_girl",
        "LANCOME\nLA VIE EST BELLE\nL'EAU DE PARFUM" to "lancome_la_vie_est_belle",
        "MONTBLANC\nLEGEND\nEAU DE TOILETTE" to "montblanc_legend",
        "MONTBLANC\nLEGEND\nBLUE\nEAU DE PARFUM" to "montblanc_legend_blue",
        "MONTBLANC\nLEGEND\n5 ml\nBLUE" to "montblanc_legend_blue",
        "DIOR\nSAUVAGE\n100 ml\nEAU DE PARFUM" to "dior_sauvage_eau_de_parfum",
        "ANGELS' SHA E\nKILIAN\nPARIS" to "by_kilian_angels_share",
        "ANGELS' SHAE\nKILIAN\nPARIS\n5 ml" to "by_kilian_angels_share",
        "ANGELS' SHARE\nKILIAN\nPARIS" to "by_kilian_angels_share",
        "PRADA\nL'HOMME\nEAU DE TOILETTE" to "prada_prada_lhomme",
        "PRADA\nMILANO\nEAU DE TOILETTE\nL'HOMME" to "prada_prada_lhomme"
    )

    @Test
    fun `real boxes against the catalog`() {
        val file = File("build/catalog-probe/perfume_metadata_index.json")
        assumeTrue("Sin catálogo en ${file.absolutePath}", file.exists())
        val json = Json { ignoreUnknownKeys = true; isLenient = true }
        val catalog = json.decodeFromString(ListSerializer(PerfumeMetadata.serializer()), file.readText())
        val matcher = PerfumeSearchMatcher(catalog)

        for ((read, expected) in boxes) {
            val found = matcher.confidentMatch(read)?.key
            val candidates = matcher.match(read, limit = 4).map { it.key }
            assertWithMessage("${read.replace("\n", " / ")} → $candidates").that(found).isEqualTo(expected)
        }
    }
}
