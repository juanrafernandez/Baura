package com.jrlabs.baura.data.remote

import com.google.firebase.Timestamp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.time.Instant
import java.time.format.DateTimeFormatter
import java.util.Date

/**
 * Exportación de los datos del usuario (RGPD art. 20). Mismo formato que AuthService.exportUserData en iOS:
 * exportInfo, profile, triedPerfumes, wishlist, olfactiveProfiles y similarityOpinions.
 */
object UserDataExport {

    data class Document(val id: String, val data: Map<String, Any?>)

    data class Input(
        val userId: String,
        val email: String?,
        val appVersion: String,
        val exportDate: Instant,
        val user: Map<String, Any?>?,
        val triedPerfumes: List<Document>,
        val wishlist: List<Document>,
        val profiles: List<Document>,
        val similarityOpinions: List<Document>
    )

    private val prettyJson = Json { prettyPrint = true }

    fun toJson(input: Input): String = prettyJson.encodeToString(JsonElement.serializer(), build(input))

    fun build(input: Input): JsonObject {
        val root = sortedMapOf<String, JsonElement>()
        root["exportInfo"] = JsonObject(
            sortedMapOf(
                "exportDate" to JsonPrimitive(DateTimeFormatter.ISO_INSTANT.format(input.exportDate)),
                "userId" to JsonPrimitive(input.userId),
                "email" to JsonPrimitive(input.email ?: ""),
                "appVersion" to JsonPrimitive(input.appVersion)
            )
        )
        // "uid" ya va en exportInfo, como en iOS
        input.user?.let { root["profile"] = toJsonElement(it - "uid") }
        root["triedPerfumes"] = documents(input.triedPerfumes)
        root["wishlist"] = documents(input.wishlist)
        root["olfactiveProfiles"] = documents(input.profiles)
        root["similarityOpinions"] = documents(input.similarityOpinions)
        return JsonObject(root)
    }

    private fun documents(docs: List<Document>) =
        JsonArray(docs.map { toJsonElement(it.data + ("id" to it.id)) })

    /** Convierte los valores de Firestore a JSON. Las fechas van en ISO 8601 con milisegundos. */
    fun toJsonElement(value: Any?): JsonElement = when (value) {
        null -> JsonNull
        is JsonElement -> value
        is String -> JsonPrimitive(value)
        is Boolean -> JsonPrimitive(value)
        is Number -> JsonPrimitive(value)
        is Timestamp -> JsonPrimitive(isoMillis(value.toDate()))
        is Date -> JsonPrimitive(isoMillis(value))
        is Map<*, *> -> JsonObject(
            value.entries.associateTo(sortedMapOf()) { (k, v) -> k.toString() to toJsonElement(v) }
        )
        is Iterable<*> -> JsonArray(value.map(::toJsonElement))
        is Array<*> -> JsonArray(value.map(::toJsonElement))
        else -> JsonPrimitive(value.toString())
    }

    private val isoMillisFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSSX")
        .withZone(java.time.ZoneOffset.UTC)

    private fun isoMillis(date: Date): String = isoMillisFormatter.format(date.toInstant())
}
