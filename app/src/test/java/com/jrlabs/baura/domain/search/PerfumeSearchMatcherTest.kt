package com.jrlabs.baura.domain.search

import com.google.common.truth.Truth.assertThat
import com.jrlabs.baura.data.model.PerfumeMetadata
import org.junit.Test

/** Port de PerfBetaTests/PerfumeQuickSearchTests.swift (PerfumeSearchMatcherTests) */
class PerfumeSearchMatcherTest {

    private fun metadata(key: String, name: String, brand: String, brandName: String?, popularity: Double) =
        PerfumeMetadata(id = key, name = name, brand = brand, brandName = brandName.orEmpty(), key = key,
            gender = "unisex", family = "woody", popularity = popularity)

    private val matcher = PerfumeSearchMatcher(listOf(
        metadata("chanel_bleu_de_chanel", "Bleu de Chanel", "chanel", "Chanel", 9.0),
        metadata("chanel_allure_homme", "Allure Homme", "chanel", "Chanel", 7.0),
        metadata("chloe_chloe", "Chloé", "chloe", "Chloé", 6.0),
        metadata("ysl_la_nuit_de_lhomme", "La Nuit de L'Homme", "yves_saint_laurent", null, 8.0)
    ))

    private fun PerfumeSearchMatcher.keys(read: String, limit: Int = 5) = match(read, limit).map { it.key }
    private fun PerfumeSearchMatcher.confident(read: String) = confidentMatch(read)?.key

    @Test
    fun `words in any order across name and brand`() {
        assertThat(matcher.search("chanel bleu").map { it.key }).containsExactly("chanel_bleu_de_chanel")
    }

    @Test
    fun `ignores case, accents and apostrophes`() {
        assertThat(matcher.search("CHLOE").map { it.key }).containsExactly("chloe_chloe")
        assertThat(matcher.search("lhomme").map { it.key }).containsExactly("ysl_la_nuit_de_lhomme")
    }

    @Test
    fun `falls back to the brand key when the brand name is missing`() {
        assertThat(matcher.search("saint laurent nuit").map { it.key }).containsExactly("ysl_la_nuit_de_lhomme")
    }

    @Test
    fun `results ordered by rating and limited`() {
        assertThat(matcher.search("chanel").map { it.key }).containsExactly("chanel_bleu_de_chanel", "chanel_allure_homme").inOrder()
        assertThat(matcher.search("chanel", limit = 1)).hasSize(1)
    }

    @Test
    fun `the live rating orders before popularity`() {
        val rated = PerfumeSearchMatcher(listOf(
            metadata("a", "Alpha", "x", "X", 9.0),
            metadata("b", "Beta", "x", "X", 5.0).copy(ratingAverage = 9.5)
        ))
        assertThat(rated.search("x").map { it.key }).containsExactly("b", "a").inOrder()
    }

    @Test
    fun `blank query returns nothing`() {
        assertThat(matcher.search("   ")).isEmpty()
    }

    // MARK: - Texto leído por la cámara

    private val bottleMatcher = PerfumeSearchMatcher(listOf(
        metadata("dior_sauvage", "Sauvage", "dior", "Dior", 9.0),
        metadata("dior_sauvage_edp", "Sauvage Eau de Parfum", "dior", "Dior", 8.0),
        metadata("dior_sauvage_elixir", "Sauvage Elixir", "dior", "Dior", 8.0),
        metadata("chanel_bleu_de_chanel", "Bleu de Chanel", "chanel", "Chanel", 9.0),
        metadata("chanel_no5", "N°5", "chanel", "Chanel", 9.0),
        metadata("other_homme", "Homme", "other", "Other", 5.0)
    ))

    @Test
    fun `bottle text with extra words finds the most specific name`() {
        val read = "DIOR\nSAUVAGE\nEAU DE PARFUM\n100 ml e 3.4 FL.OZ."
        assertThat(bottleMatcher.keys(read)).containsExactly("dior_sauvage_edp", "dior_sauvage").inOrder()
    }

    @Test
    fun `brand required for non distinctive names`() {
        assertThat(bottleMatcher.keys("BLEU DE CHANEL paris").first()).isEqualTo("chanel_bleu_de_chanel")
        // "elixir" es genérica: "sauvage elixir" sin Dior no basta
        assertThat(bottleMatcher.keys("sauvage elixir")).isEmpty()
        assertThat(bottleMatcher.keys("DIOR sauvage elixir").first()).isEqualTo("dior_sauvage_elixir")
        assertThat(bottleMatcher.keys("SAUVAGE 100 ml")).isEmpty()
        assertThat(bottleMatcher.keys("pour HOMME eau de toilette")).isEmpty()
        assertThat(bottleMatcher.keys("CHANEL N°5 PARIS")).containsExactly("chanel_no5")
    }

    @Test
    fun `short name without brand is not matched`() {
        val matcher = PerfumeSearchMatcher(listOf(metadata("clive_christian_no_1", "No. 1", "clive_christian", "Clive Christian", 7.0)))
        assertThat(matcher.keys("No 1 en ventas\nDIOR SAUVAGE")).isEmpty()
        assertThat(matcher.keys("CLIVE CHRISTIAN No. 1")).containsExactly("clive_christian_no_1")
    }

    @Test
    fun `confident match only when one is more specific`() {
        assertThat(bottleMatcher.confident("DIOR\nSAUVAGE\nEAU DE PARFUM")).isEqualTo("dior_sauvage_edp")
        assertThat(bottleMatcher.confident("DIOR SAUVAGE")).isEqualTo("dior_sauvage")
        val tied = PerfumeSearchMatcher(listOf(
            metadata("a_rose_noir", "Rose Noir", "a", "Maison", 5.0),
            metadata("a_noir_rose", "Noir Rose", "a", "Maison", 6.0)
        ))
        // Leído seguido, el orden decide
        assertThat(tied.confident("MAISON ROSE NOIR")).isEqualTo("a_rose_noir")
        assertThat(tied.confident("MAISON NOIR ROSE")).isEqualTo("a_noir_rose")
        // Sueltas, no hay forma de saberlo
        assertThat(tied.confident("ROSE\nMAISON\nNOIR")).isNull()
        assertThat(tied.keys("ROSE\nMAISON\nNOIR")).hasSize(2)
    }

    @Test
    fun `tolerates one misread letter in long words`() {
        assertThat(bottleMatcher.keys("DIOR SAUVACE ELIXlR").first()).isEqualTo("dior_sauvage_elixir")
        // En palabras cortas no: "DIOX" no es Dior
        assertThat(bottleMatcher.keys("DIOX SAUVAGE ELIXIR")).isEmpty()
    }

    @Test
    fun `distinctive name without brand on the box`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("essential_parfums_bois_imperial", "Bois Impérial", "essential_parfums", "Essential Parfums", 8.0),
            metadata("essential_parfums_bois_imperial_extrait", "Bois Impérial Extrait", "essential_parfums", "Essential Parfums", 7.0),
            metadata("other_pour_homme", "Pour Homme", "other", "Other", 9.0)
        ))
        assertThat(matcher.confident("BOIS IMPERIAL\nby Quentin Bisch\nEAU DE PARFUM 100 ml")).isEqualTo("essential_parfums_bois_imperial")
        assertThat(matcher.confident("BOIS IMPERIAL EXTRAIT")).isEqualTo("essential_parfums_bois_imperial_extrait")
        assertThat(matcher.keys("POUR HOMME eau de toilette")).isEmpty()
    }

    @Test
    fun `split word and longer catalog name`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("armaf_club_de_nuit_blue_iconic", "Club de Nuit Blue Iconic", "armaf", "Armaf", 8.0),
            metadata("armaf_club_de_nuit_man", "Club de Nuit Man", "armaf", "Armaf", 7.0),
            metadata("armaf_club_de_nuit_woman", "Club de Nuit Woman", "armaf", "Armaf", 7.5),
            metadata("armaf_club_de_nuit_intense_man", "Club de Nuit Intense Man", "armaf", "Armaf", 9.5),
            metadata("armaf_club_de_nuit_intense_man_extrait", "Club De Nuit Intense Man Extrait", "armaf", "Armaf", 8.5)
        ))
        // La caja: "club de nuit" e "ico|nic", con la marca solo en el colgante metálico (puede no leerse)
        val box = "club de nuit\nico\nnic\nEAU DE PARFUM | VAPORISATEUR SPRAY | e105ML 3.6FL.OZ"
        assertThat(matcher.confident(box)).isEqualTo("armaf_club_de_nuit_blue_iconic")
        assertThat(matcher.confident("ARMAF\n$box")).isEqualTo("armaf_club_de_nuit_blue_iconic")
        // El nombre completo gana al que tiene una palabra más sin leer
        assertThat(matcher.confident("ARMAF club de nuit intense man")).isEqualTo("armaf_club_de_nuit_intense_man")
        assertThat(matcher.confident("ARMAF club de nuit intense man extrait")).isEqualTo("armaf_club_de_nuit_intense_man_extrait")
        // Solo "club de nuit": varios encajan igual, no se abre ninguno
        assertThat(matcher.confident("ARMAF club de nuit")).isNull()
    }

    /** Caja de L'Eau d'Issey Pour Homme (eau de toilette): no debe abrir la Eau de Parfum ni las de verano */
    @Test
    fun `generic words do not make a longer name win`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("im_pour_homme", "L'Eau d'Issey Pour Homme", "issey_miyake", "Issey Miyake", 9.2),
            metadata("im_pour_homme_edp", "L'Eau d'Issey Pour Homme Eau de Parfum", "issey_miyake", "Issey Miyake", 6.0),
            metadata("im_pour_homme_edt_lete", "L'Eau d'Issey Pour Homme Eau de Toilette L'Ete", "issey_miyake", "Issey Miyake", 4.8),
            metadata("im_pour_homme_summer_edt", "L'Eau d'Issey Pour Homme Summer Eau de Toilette", "issey_miyake", "Issey Miyake", 4.4),
            metadata("im_leau_dissey", "L'eau d'Issey", "issey_miyake", "Issey Miyake", 8.7)
        ))
        assertThat(matcher.confident("ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE TOILETTE\n125 ml")).isEqualTo("im_pour_homme")
        // Sin leer "toilette" (letra pequeña o en otra cara de la caja)
        assertThat(matcher.confident("ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE")).isEqualTo("im_pour_homme")
        // La caja de la Eau de Parfum sí abre la Eau de Parfum
        assertThat(matcher.confident("ISSEY MIYAKE\nL'EAU D'ISSEY\nPOUR HOMME\nEAU DE PARFUM")).isEqualTo("im_pour_homme_edp")
    }

    /** La marca dentro del nombre no hace ganar a ese perfume, y la tipografía estrecha junta palabras */
    @Test
    fun `brand in name and merged words`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("ysl_la_nuit", "La Nuit de l'Homme", "yves_saint_laurent", "Yves Saint Laurent", 9.4),
            metadata("ysl_pour_homme", "Yves Saint Laurent Pour Homme", "yves_saint_laurent", "Yves Saint Laurent", 7.0),
            metadata("ysl_lhomme", "L'Homme", "yves_saint_laurent", "Yves Saint Laurent", 9.0),
            metadata("ysl_la_nuit_electrique", "La Nuit de L'Homme Eau Électrique", "yves_saint_laurent", "Yves Saint Laurent", 6.4),
            metadata("ysl_cinema_edt", "Cinéma Eau de Toilette", "yves_saint_laurent", "Yves Saint Laurent", 5.0)
        ))
        val reads = listOf(
            "LA NUIT DE L'HOMME\nYVES SAINT LAURENT\nEAU DE TOILETTE\nVAPORISATEUR - SPRAY\n2.0 fl.oz.\ne60 ml",
            "LANUIT DE L'HOMME\nYVESSAINTLAURENT\nEAU DE TOILETTE",
            "LANUIT DE L'HOMME\nEAU DE TOILETTE\nVAPORISATEUR - SPRAY"
        )
        for (read in reads) assertThat(matcher.confident(read)).isEqualTo("ysl_la_nuit")
        // Un nombre incompleto necesita alguna palabra que lo distinga: no basta "eau de toilette"
        assertThat(matcher.keys(reads[0], limit = 10)).doesNotContain("ysl_cinema_edt")
    }

    /** "Eau Sauvage" es otro perfume: el "eau" de "eau de toilette" no lo completa por delante de "Sauvage" */
    @Test
    fun `name read as a phrase wins over scattered words`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("dior_sauvage", "Sauvage", "dior", "Dior", 9.7),
            metadata("dior_eau_sauvage", "Eau Sauvage", "dior", "Dior", 8.1)
        ))
        assertThat(matcher.confident("DIOR\nSAUVAGE\nEAU DE TOILETTE\n100 ml")).isEqualTo("dior_sauvage")
        assertThat(matcher.confident("DIOR\nEAU SAUVAGE\nEAU DE TOILETTE")).isEqualTo("dior_eau_sauvage")
    }

    /** Un frasco pequeño se gira para leerlo: el nombre llega por partes y nunca seguido */
    @Test
    fun `rotated bottle reads variant words apart`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("montblanc_legend", "Legend", "montblanc", "Montblanc", 8.4),
            metadata("montblanc_legend_blue", "Legend Blue", "montblanc", "Montblanc", 6.7),
            metadata("montblanc_legend_red", "Legend Red", "montblanc", "Montblanc", 6.8),
            metadata("dior_sauvage", "Sauvage", "dior", "Dior", 9.7),
            metadata("dior_sauvage_edp", "Sauvage Eau de Parfum", "dior", "Dior", 8.9),
            metadata("dior_eau_sauvage", "Eau Sauvage", "dior", "Dior", 8.1)
        ))
        assertThat(matcher.confident("MONTBLANC\nLEGEND\n5 ml\nBLUE")).isEqualTo("montblanc_legend_blue")
        assertThat(matcher.confident("BLUE\nMONTBLANC\nLEGEND")).isEqualTo("montblanc_legend_blue")
        assertThat(matcher.confident("MONTBLANC\nLEGEND\nEAU DE TOILETTE")).isEqualTo("montblanc_legend")
        assertThat(matcher.confident("DIOR\nSAUVAGE\n100 ml\nEAU DE PARFUM")).isEqualTo("dior_sauvage_edp")
        assertThat(matcher.confident("DIOR\nSAUVAGE\n100 ml\nEAU DE TOILETTE")).isEqualTo("dior_sauvage")
    }

    /** Frasco gastado de Angels' Share: sin el "by" de "By Kilian" y con la "r" de "Share" borrada */
    @Test
    fun `worn bottle without short brand word`() {
        val matcher = PerfumeSearchMatcher(listOf(
            metadata("by_kilian_angels_share", "Angels' Share", "by_kilian", "By Kilian", 9.3),
            metadata("by_kilian_angels_share_paradis", "Angels' Share Paradis", "by_kilian", "By Kilian", 7.3)
        ))
        assertThat(matcher.confident("ANGELS' SHA E\nKILIAN\nPARIS")).isEqualTo("by_kilian_angels_share")
        assertThat(matcher.confident("ANGELS' SHAE\nKILIAN")).isEqualTo("by_kilian_angels_share")
        // Sin la marca, una palabra mal leída no basta
        assertThat(matcher.keys("ANGELS' SHAE")).isEmpty()
    }

    @Test
    fun `unrelated text finds nothing`() {
        assertThat(bottleMatcher.keys("vaporisateur natural spray")).isEmpty()
        assertThat(bottleMatcher.keys("")).isEmpty()
    }
}
