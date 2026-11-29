package com.jrlabs.baura.data.model.serialization

import com.google.firebase.Timestamp
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * Guarda un Timestamp de Firebase en la caché local como {seconds, nanoseconds}, sin perder precisión.
 * Solo afecta a la caché en disco (kotlinx.serialization); Firestore usa sus propios mapeos.
 */
object TimestampSerializer : KSerializer<Timestamp> {
    @Serializable
    private data class Surrogate(val seconds: Long, val nanoseconds: Int)

    override val descriptor: SerialDescriptor = Surrogate.serializer().descriptor

    override fun serialize(encoder: Encoder, value: Timestamp) =
        encoder.encodeSerializableValue(Surrogate.serializer(), Surrogate(value.seconds, value.nanoseconds))

    override fun deserialize(decoder: Decoder): Timestamp =
        decoder.decodeSerializableValue(Surrogate.serializer()).let { Timestamp(it.seconds, it.nanoseconds) }
}
