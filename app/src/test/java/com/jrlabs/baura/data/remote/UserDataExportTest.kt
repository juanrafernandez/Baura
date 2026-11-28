package com.jrlabs.baura.data.remote

import com.google.common.truth.Truth.assertThat
import com.google.firebase.Timestamp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import java.time.Instant

/** El JSON exportado tiene el mismo formato que AuthService.exportUserData en iOS. */
class UserDataExportTest {

    private val date = Timestamp(1_700_000_000, 123_000_000)

    private fun input(user: Map<String, Any?>? = mapOf("uid" to "u1", "displayName" to "Ana")) =
        UserDataExport.Input(
            userId = "u1",
            email = "ana@example.com",
            appVersion = "1.0.0",
            exportDate = Instant.parse("2026-11-29T10:00:00Z"),
            user = user,
            triedPerfumes = listOf(
                UserDataExport.Document("p1", mapOf("rating" to 4.5, "triedAt" to date, "userSeasons" to listOf("verano")))
            ),
            wishlist = listOf(UserDataExport.Document("p2", mapOf("priority" to 1L))),
            profiles = listOf(UserDataExport.Document("prof", mapOf("metadata" to mapOf("createdAt" to date)))),
            similarityOpinions = listOf(UserDataExport.Document("a_b", mapOf("similarityPercent" to 80L)))
        )

    private fun parse(input: UserDataExport.Input): JsonObject =
        Json.parseToJsonElement(UserDataExport.toJson(input)).jsonObject

    @Test
    fun `top level keys match iOS`() {
        assertThat(parse(input()).keys).containsExactly(
            "exportInfo", "profile", "triedPerfumes", "wishlist", "olfactiveProfiles", "similarityOpinions"
        )
    }

    @Test
    fun `exportInfo carries user id, email, version and date`() {
        val info = parse(input())["exportInfo"]!!.jsonObject
        assertThat(info["userId"]!!.jsonPrimitive.content).isEqualTo("u1")
        assertThat(info["email"]!!.jsonPrimitive.content).isEqualTo("ana@example.com")
        assertThat(info["appVersion"]!!.jsonPrimitive.content).isEqualTo("1.0.0")
        assertThat(info["exportDate"]!!.jsonPrimitive.content).isEqualTo("2026-11-29T10:00:00Z")
    }

    @Test
    fun `profile drops uid because it is already in exportInfo`() {
        val profile = parse(input())["profile"]!!.jsonObject
        assertThat(profile.keys).containsExactly("displayName")
    }

    @Test
    fun `profile is omitted when the user document does not exist`() {
        assertThat(parse(input(user = null)).keys).doesNotContain("profile")
    }

    @Test
    fun `documents include their id and timestamps become ISO 8601`() {
        val tried = parse(input())["triedPerfumes"]!!.jsonArray.single().jsonObject
        assertThat(tried["id"]!!.jsonPrimitive.content).isEqualTo("p1")
        assertThat(tried["triedAt"]!!.jsonPrimitive.content).isEqualTo("2023-11-14T22:13:20.123Z")
        assertThat(tried["rating"]!!.jsonPrimitive.content).isEqualTo("4.5")
        assertThat(tried["userSeasons"]!!.jsonArray.single().jsonPrimitive.content).isEqualTo("verano")
    }

    @Test
    fun `nested timestamps are converted too`() {
        val profile = parse(input())["olfactiveProfiles"]!!.jsonArray.single().jsonObject
        val createdAt = profile["metadata"]!!.jsonObject["createdAt"]!!.jsonPrimitive.content
        assertThat(createdAt).isEqualTo("2023-11-14T22:13:20.123Z")
    }

    @Test
    fun `similarity opinions are exported`() {
        val opinion = parse(input())["similarityOpinions"]!!.jsonArray.single().jsonObject
        assertThat(opinion["id"]!!.jsonPrimitive.content).isEqualTo("a_b")
        assertThat(opinion["similarityPercent"]!!.jsonPrimitive.content).isEqualTo("80")
    }

    @Test
    fun `null values stay null instead of being invented`() {
        val json = UserDataExport.toJsonElement(mapOf("notes" to null))
        assertThat(json.jsonObject["notes"].toString()).isEqualTo("null")
    }
}
