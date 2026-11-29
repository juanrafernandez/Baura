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
import com.jrlabs.baura.data.local.EmailVerifiedMarks
import com.jrlabs.baura.data.local.MetadataIndexManager
import com.jrlabs.baura.data.model.CommunitySimilarity
import com.jrlabs.baura.data.model.RecommendedPerfume
import com.jrlabs.baura.data.model.TriedPerfume
import com.jrlabs.baura.data.model.UnifiedProfile
import com.jrlabs.baura.data.remote.AuthService
import com.jrlabs.baura.data.remote.FirestoreCatalogRemoteSource
import com.jrlabs.baura.data.remote.ProfileService
import com.jrlabs.baura.data.remote.RecommendationUpdateService
import com.jrlabs.baura.data.remote.RequiresRecentLoginException
import com.jrlabs.baura.data.remote.SimilarityOpinionService
import com.jrlabs.baura.data.remote.TriedPerfumeService
import com.jrlabs.baura.data.remote.UserService
import com.jrlabs.baura.data.remote.WishlistService
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL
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
    private lateinit var email: String

    private val marks = object : EmailVerifiedMarks {
        val marked = mutableSetOf<String>()
        override fun isMarked(userId: String) = userId in marked
        override fun mark(userId: String) { marked += userId }
    }

    private fun authService() = AuthService(auth, firestore, SimilarityOpinionService(firestore, auth), marks)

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
        email = "rules-${UUID.randomUUID()}@example.com"
        val created = authService().createUserWithEmail(email, PASSWORD, "Rules Test")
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

        val recommendations = recommendationUpdateService()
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

    /** Sin cambios en el catálogo solo se guarda la fecha: las recomendaciones no se reescriben (P0.7) */
    @Test
    fun recommendations_checkedWritesOnlyTheDate() = runBlocking {
        val profiles = ProfileService(auth, firestore, CacheManager(context))
        val id = profiles.createProfile(
            UnifiedProfile(name = "Mi perfil", profileType = "personal", primaryFamily = "woody")
        ).getOrThrow()
        val recommendations = recommendationUpdateService()
        val saved = listOf(RecommendedPerfume(perfumeId = "dior_sauvage", matchPercentage = 90.0))
        recommendations.saveUpdatedRecommendations(
            id,
            RecommendationUpdateService.UpdateResult(saved, Date(1_790_000_000_000L), 1, 1, 0)
        ).assertOk()
        val doc = firestore.collection("users").document(uid).collection("profiles").document(id)
        val before = doc.get().await()

        val checkedAt = Date(1_790_000_600_000L)
        recommendations.markRecommendationsChecked(id, checkedAt).assertOk()

        val after = doc.get().await()
        assertThat(after.getTimestamp("recommendationsUpdatedAt")!!.toDate()).isEqualTo(checkedAt)
        assertThat(after.get("recommendedPerfumes")).isEqualTo(before.get("recommendedPerfumes"))
        assertThat(after.getTimestamp("updatedDate")).isEqualTo(before.getTimestamp("updatedDate"))
    }

    private fun recommendationUpdateService() = RecommendationUpdateService(
        auth,
        firestore,
        MetadataIndexManager(CacheManager(context), FirestoreCatalogRemoteSource(firestore))
    )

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
        authService()
            .createUserWithEmail("rules-${UUID.randomUUID()}@example.com", PASSWORD, "Second").assertOk()
        val second = SimilarityOpinionService(firestore, auth)
        second.saveSimilarityOpinion(b, a, 60).assertOk()
        second.removeSimilarityOpinion(b, a).assertOk()
    }

    @Test
    fun deleteAccount_removesDataAndAuthUser() = runBlocking {
        WishlistService(auth, firestore).addToWishlist("dior_sauvage").assertOk()
        TriedPerfumeService(auth, firestore).addTriedPerfume(TriedPerfume(perfumeId = "dior_sauvage")).assertOk()
        authService().deleteAccount().assertOk()
        assertThat(auth.currentUser).isNull()
    }

    @Test
    fun deleteAccount_retractsCommunityVotes() = runBlocking {
        val a = "a_${UUID.randomUUID().toString().take(8)}"
        val b = "b_${UUID.randomUUID().toString().take(8)}"
        val c = "c_${UUID.randomUUID().toString().take(8)}"
        val firstEmail = email
        SimilarityOpinionService(firestore, auth).saveSimilarityOpinion(a, b, 80).assertOk()

        // El segundo usuario vota el mismo par y otro par que solo vota él, y borra su cuenta
        auth.signOut()
        authService().createUserWithEmail("rules-${UUID.randomUUID()}@example.com", PASSWORD, "Second").assertOk()
        val second = SimilarityOpinionService(firestore, auth)
        second.saveSimilarityOpinion(b, a, 40).assertOk()
        second.saveSimilarityOpinion(a, c, 70).assertOk()
        authService().deleteAccount().assertOk()
        assertThat(auth.currentUser).isNull()

        // Queda solo el voto del primer usuario y el par que votó solo el segundo desaparece
        authService().signInWithEmail(firstEmail, PASSWORD).assertOk()
        val pair = firestore.collection("community_similarities")
            .document(CommunitySimilarity.generateCommunityId(a, b)).get().await()
        assertThat(pair.getLong("totalVotes")).isEqualTo(1)
        assertThat(pair.getDouble("avgSimilarity")).isEqualTo(80.0)
        val onlySecond = firestore.collection("community_similarities")
            .document(CommunitySimilarity.generateCommunityId(a, c)).get().await()
        assertThat(onlySecond.exists()).isFalse()
    }

    @Test
    fun deleteAccount_withoutRecentLogin_keepsAccountAndData() = runBlocking {
        WishlistService(auth, firestore).addToWishlist("dior_sauvage").assertOk()
        val service = authService().apply { now = { System.currentTimeMillis() + 10 * 60_000 } }

        val result = service.deleteAccount()

        assertThat(result.exceptionOrNull()).isInstanceOf(RequiresRecentLoginException::class.java)
        assertThat(auth.currentUser).isNotNull()
        assertThat(WishlistService(auth, firestore).isInWishlist("dior_sauvage")).isTrue()
    }

    @Test
    fun reauthenticate_thenDelete() = runBlocking {
        val service = authService()
        assertThat(service.currentAuthProvider()).isEqualTo("password")
        assertThat(service.reauthenticate("wrong-password").exceptionOrNull()?.message)
            .isEqualTo("La contraseña es incorrecta")
        service.reauthenticate(PASSWORD).assertOk()
        service.deleteAccount().assertOk()
        assertThat(auth.currentUser).isNull()
    }

    @Test
    fun exportUserData_includesEveryCollection() = runBlocking {
        WishlistService(auth, firestore).addToWishlist("dior_sauvage").assertOk()
        TriedPerfumeService(auth, firestore).addTriedPerfume(TriedPerfume(perfumeId = "chanel_bleu")).assertOk()
        SimilarityOpinionService(firestore, auth).saveSimilarityOpinion("dior_sauvage", "chanel_bleu", 70).assertOk()

        val json = Json.parseToJsonElement(authService().exportUserData("1.0.0").getOrThrow()).jsonObject

        assertThat(json["exportInfo"]!!.jsonObject["userId"]!!.jsonPrimitive.content).isEqualTo(uid)
        assertThat(json["profile"]!!.jsonObject["displayName"]!!.jsonPrimitive.content).isEqualTo("Rules Test")
        assertThat(json["wishlist"]!!.jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content })
            .containsExactly("dior_sauvage")
        assertThat(json["triedPerfumes"]!!.jsonArray).hasSize(1)
        assertThat(json["similarityOpinions"]!!.jsonArray).hasSize(1)
        assertThat(json["olfactiveProfiles"]!!.jsonArray).isEmpty()
    }

    @Test
    fun emailVerification_sentAtSignUp_thenMarkedOnceConfirmed() = runBlocking {
        val service = authService()
        // El alta ya envió el correo: el emulador de Auth guarda el enlace
        val link = verificationLinkFor(email)
        assertThat(link).isNotNull()
        assertThat(service.refreshEmailVerificationPending()).isTrue()

        // Abrir el enlace confirma el email, como al pulsarlo en el correo
        URL(link).openStream().use { it.readBytes() }

        assertThat(service.refreshEmailVerificationPending()).isFalse()
        val doc = firestore.collection("users").document(uid).get().await()
        assertThat(doc.getBoolean("emailVerified")).isTrue()
        assertThat(marks.isMarked(uid)).isTrue()
    }

    @Test
    fun emailVerification_canBeResent() = runBlocking {
        authService().sendEmailVerification().assertOk()
        assertThat(verificationLinks(email)).hasSize(2)
    }

    /** Enlaces de confirmación que el emulador de Auth ha "enviado" a ese email. */
    private fun verificationLinks(email: String): List<String> {
        val body = URL("http://$HOST:9099/emulator/v1/projects/$PROJECT_ID/oobCodes").readText()
        val codes = Json.parseToJsonElement(body).jsonObject["oobCodes"]!!.jsonArray.map { it.jsonObject }
        return codes.filter {
            it["email"]!!.jsonPrimitive.content == email && it["requestType"]!!.jsonPrimitive.content == "VERIFY_EMAIL"
        }.map {
            // El emulador genera el enlace con 127.0.0.1, que desde Android es el host 10.0.2.2
            it["oobLink"]!!.jsonPrimitive.content.replace("127.0.0.1", HOST).replace("localhost", HOST)
        }
    }

    private fun verificationLinkFor(email: String) = verificationLinks(email).lastOrNull()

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
        private const val PASSWORD = "Test-password-123"
        private const val PROJECT_ID = "demo-baura"
        private const val HOST = "10.0.2.2" // el host visto desde el emulador de Android
    }
}
