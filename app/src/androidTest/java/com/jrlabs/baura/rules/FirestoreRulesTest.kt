package com.jrlabs.baura.rules

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.jrlabs.baura.data.local.CacheManager
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.RecommendationUpdateService
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.UserService
import com.jrlabs.baura.data.remote.WishlistService
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Date
import java.util.UUID

/**
 * Cada escritura de la app contra las reglas de producción (MyFragance/firestore.rules), en el
 * emulador de Firestore + Auth. Proyecto demo-baura: nunca toca producción.
 *
 * Arrancar antes los emuladores (ver docs/IOS_PARITY.md, P0.4):
 *   cd ~/Documents/GitHub/MyFragance && firebase emulators:start --only firestore,auth --project demo-baura
 * y lanzar: ./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.jrlabs.baura.rules.FirestoreRulesTest
 */
@RunWith(AndroidJUnit4::class)
class FirestoreRulesTest {

    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private lateinit var context: Context

    @Before
    fun setUp() = runBlocking {
        context = ApplicationProvider.getApplicationContext()
        val app = FirebaseApp.getApps(context).firstOrNull { it.name == APP_NAME }
            ?: FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setProjectId(PROJECT_ID)
                    .setApplicationId("1:000000000000:android:0000000000000000")
                    .setApiKey("demo-api-key")
                    .build(),
                APP_NAME
            ).also {
                FirebaseFirestore.getInstance(it).useEmulator(HOST, 8080)
                FirebaseAuth.getInstance(it).useEmulator(HOST, 9099)
            }
        auth = FirebaseAuth.getInstance(app)
        firestore = FirebaseFirestore.getInstance(app)

        // Registro real: AuthService crea el documento users/{uid} (primera escritura a comprobar)
        val email = "rules-${UUID.randomUUID()}@example.com"
        val created = AuthService(auth, firestore).createUserWithEmail(email, "Test-password-123", "Rules Test")
        assertThat(created.exceptionOrNull()).isNull()
    }

    @After
    fun tearDown() {
        auth.signOut()
    }

    private val uid get() = auth.currentUser!!.uid

    private fun Result<*>.assertOk() = assertThat(exceptionOrNull()?.toString()).isNull()

    @Test
    fun userDocument_createAndUpdate() = runBlocking {
        val doc = firestore.collection("users").document(uid).get().await()
        assertThat(doc.exists()).isTrue()

        val users = UserService(auth, firestore)
        users.updateUser(displayName = "Nuevo nombre", photoUrl = "https://example.com/p.png").assertOk()
        users.updateUserDisplayName(uid, "Otro nombre").assertOk()
    }

    @Test
    fun triedPerfumes_addUpdateRemove() = runBlocking {
        val tried = TriedPerfumeService(auth, firestore)
        val item = TriedPerfume(
            perfumeId = "dior_sauvage",
            rating = 8.0,
            notes = "Me gusta",
            userPersonalities = listOf("confident"),
            userPrice = "€€€",
            userSeasons = listOf("summer"),
            userPresence = "notable",
            userDuration = "long",
            userOccasions = listOf("office"),
            userGender = "male",
            perceivedNotes = listOf("bergamota"),
            perfumeName = "Sauvage",
            perfumeBrand = "Dior"
        )
        tried.addTriedPerfume(item).assertOk()
        tried.updateTriedPerfume(item.copy(rating = 9.0, notes = "Más")).assertOk()
        tried.removeTriedPerfume("dior_sauvage").assertOk()
    }

    @Test
    fun wishlist_addUpdateRemove() = runBlocking {
        val wishlist = WishlistService(auth, firestore)
        wishlist.addToWishlist("chanel_bleu_de_chanel", notes = "Para el verano").assertOk()
        wishlist.updateNotes("chanel_bleu_de_chanel", "Cambiado").assertOk()
        wishlist.removeFromWishlist("chanel_bleu_de_chanel").assertOk()
    }

    @Test
    fun profiles_allWrites() = runBlocking {
        val profiles = ProfileService(auth, firestore, CacheManager(context))
        val profile = UnifiedProfile(
            name = "Mi perfil",
            profileType = "personal",
            primaryFamily = "woody",
            subfamilies = listOf("spicy"),
            familyScores = mapOf("woody" to 80.0, "spicy" to 40.0),
            genderPreference = "male"
        )
        val id = profiles.createProfile(profile).getOrThrow()
        profiles.updateProfile(profile.copy(id = id, name = "Renombrado")).assertOk()
        profiles.updateProfileOrder(id, 2).assertOk()
        profiles.updateDismissedPerfumes(id, listOf("dior_sauvage")).assertOk()
        profiles.updateViewFilters(id, null).assertOk()
        profiles.clearDismissedPerfumes(id).assertOk()
        profiles.clearViewFilters(id).assertOk()
        profiles.updateRecommendations(id, listOf(RecommendedPerfume(perfumeId = "dior_sauvage", matchPercentage = 90.0))).assertOk()
        profiles.markRecommendationsUpdated(id).assertOk()

        val recommendations = RecommendationUpdateService(auth, firestore, CacheManager(context))
        recommendations.saveUpdatedRecommendations(
            id,
            RecommendationUpdateService.UpdateResult(
                recommendations = listOf(RecommendedPerfume(perfumeId = "chanel_bleu_de_chanel", matchPercentage = 85.0)),
                updatedAt = Date(),
                perfumesEvaluated = 1,
                newPerfumesAdded = 1,
                perfumesUpdated = 0
            )
        ).assertOk()

        profiles.deleteProfile(id).assertOk()
    }

    @Test
    fun giftProfile_create() = runBlocking {
        val profiles = ProfileService(auth, firestore, CacheManager(context))
        profiles.createProfile(UnifiedProfile(name = "Regalo para Ana", profileType = "gift")).assertOk()
    }

    @Test
    fun similarityOpinions_createChangeRemove() = runBlocking {
        val similarity = SimilarityOpinionService(firestore, auth)
        val a = "a_${UUID.randomUUID().toString().take(8)}"
        val b = "b_${UUID.randomUUID().toString().take(8)}"

        similarity.saveSimilarityOpinion(a, b, 80).assertOk()
        similarity.saveSimilarityOpinion(a, b, 40).assertOk()
        similarity.removeSimilarityOpinion(a, b).assertOk()
    }

    @Test
    fun similarityOpinions_secondUserVotesOnExistingPair() = runBlocking {
        val a = "a_${UUID.randomUUID().toString().take(8)}"
        val b = "b_${UUID.randomUUID().toString().take(8)}"
        SimilarityOpinionService(firestore, auth).saveSimilarityOpinion(a, b, 80).assertOk()

        auth.signOut()
        AuthService(auth, firestore)
            .createUserWithEmail("rules-${UUID.randomUUID()}@example.com", "Test-password-123", "Second").assertOk()
        val second = SimilarityOpinionService(firestore, auth)
        second.saveSimilarityOpinion(b, a, 60).assertOk()
        second.removeSimilarityOpinion(b, a).assertOk()
    }

    @Test
    fun deleteAccount_removesDataAndAuthUser() = runBlocking {
        WishlistService(auth, firestore).addToWishlist("dior_sauvage").assertOk()
        TriedPerfumeService(auth, firestore).addTriedPerfume(TriedPerfume(perfumeId = "dior_sauvage")).assertOk()
        AuthService(auth, firestore).deleteAccount().assertOk()
        assertThat(auth.currentUser).isNull()
    }

    // Controles: si estas escrituras pasaran, el emulador no estaría aplicando las reglas
    @Test
    fun control_triedPerfumeWithRandomIdIsDenied() = runBlocking {
        val result = runCatching {
            firestore.collection("users").document(uid).collection("tried_perfumes")
                .add(mapOf("perfumeId" to "dior_sauvage", "triedAt" to com.google.firebase.Timestamp.now())).await()
        }
        assertThat(result.exceptionOrNull()?.message).contains("PERMISSION_DENIED")
    }

    @Test
    fun control_writingAnotherUserIsDenied() = runBlocking {
        val result = runCatching {
            firestore.collection("users").document("someone-else").collection("wishlist").document("x")
                .set(mapOf("perfumeId" to "x", "addedAt" to com.google.firebase.Timestamp.now())).await()
        }
        assertThat(result.exceptionOrNull()?.message).contains("PERMISSION_DENIED")
    }

    companion object {
        private const val APP_NAME = "rules-test"
        private const val PROJECT_ID = "demo-baura"
        private const val HOST = "10.0.2.2" // el host visto desde el emulador de Android
    }
}
