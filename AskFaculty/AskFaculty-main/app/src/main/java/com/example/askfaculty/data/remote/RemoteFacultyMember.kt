package com.example.askfaculty.data.remote

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

object FacultySubjectsParser {
    private val delimiters = Regex("[,;\\n\\r|•]+")

    fun parse(raw: String?): List<String> {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            val decoded = runCatching {
                Json.decodeFromString(ListSerializer(String.serializer()), trimmed)
            }.getOrNull()
            if (decoded != null) {
                return parseList(decoded)
            }
        }
        return trimmed
            .split(delimiters)
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
    }

    fun parseList(items: List<String>): List<String> =
        items
            .flatMap { parse(it) }
            .map(String::trim)
            .filter(String::isNotEmpty)
            .distinct()
}

object FlexibleSubjectListSerializer : KSerializer<List<String>?> {
    private val delegate = ListSerializer(String.serializer()).nullable
    override val descriptor: SerialDescriptor = delegate.descriptor

    override fun serialize(encoder: Encoder, value: List<String>?) {
        delegate.serialize(encoder, value)
    }

    override fun deserialize(decoder: Decoder): List<String>? {
        val jsonDecoder = decoder as? JsonDecoder ?: return delegate.deserialize(decoder)
        val element = jsonDecoder.decodeJsonElement()
        return when (element) {
            is JsonNull -> null
            is JsonArray -> {
                val items = element.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                FacultySubjectsParser.parseList(items)
            }
            is JsonPrimitive -> FacultySubjectsParser.parse(element.contentOrNull)
            else -> null
        }
    }
}

@Serializable
data class RemoteFacultyMember(
    @SerialName("user_id")
    val userId: String? = null,
    val id: String? = null,
    @SerialName("full_name")
    val fullName: String = "",
    val department: String? = null,
    @Serializable(with = FlexibleSubjectListSerializer::class)
    val subjects: List<String>? = null,
    val email: String? = null
) {
    val effectiveUserId: String
        get() = userId?.ifBlank { null } ?: id.orEmpty()
}
