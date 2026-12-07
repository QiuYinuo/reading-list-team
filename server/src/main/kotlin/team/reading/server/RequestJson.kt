package team.reading.server

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import team.reading.BookPatch
import team.reading.CreateBook
import team.reading.PatchField

internal val apiJson = Json { encodeDefaults = true }

private val createFields = setOf("title", "author", "pages")
private val patchFields = createFields + setOf("read", "priority", "planned", "rating")
private val jsonInteger = Regex("-?(0|[1-9][0-9]*)")

internal fun decodeCreate(body: String): CreateBook {
    val json = bodyObject(body, createFields)
    return CreateBook(
        title = json.required("title").asText("title"),
        author = json.required("author").asText("author"),
        pages = json.required("pages").asInt("pages"),
    )
}

internal fun decodePatch(body: String): BookPatch {
    val json = bodyObject(body, patchFields)
    return BookPatch(
        title = json.patch("title") { asText("title") },
        author = json.patch("author") { asText("author") },
        pages = json.patch("pages") { asInt("pages") },
        read = json.patch("read") { asInt("read") },
        priority = json.patch("priority") { asInt("priority") },
        planned = json.patch("planned") { if (this == JsonNull) null else asText("planned") },
        rating = json.patch("rating") { if (this == JsonNull) null else asInt("rating") },
    )
}

private fun bodyObject(body: String, allowedFields: Set<String>): JsonObject {
    val json = try {
        apiJson.parseToJsonElement(body) as? JsonObject
    } catch (error: SerializationException) {
        throw InvalidInput("Request body must be a valid JSON object.", error)
    } ?: throw InvalidInput("Request body must be a valid JSON object.")

    val unknown = json.keys.firstOrNull { it !in allowedFields }
    validate(unknown == null, "Field '$unknown' is not allowed.")
    return json
}

private fun JsonObject.required(name: String): JsonElement =
    get(name) ?: throw InvalidInput("Field '$name' is required.")

private fun <T> JsonObject.patch(name: String, decode: JsonElement.() -> T): PatchField<T> =
    get(name)?.let { PatchField.SetTo(it.decode()) } ?: PatchField.Unchanged

private fun JsonElement.asText(name: String): String {
    val value = this as? JsonPrimitive
    if (value == null || !value.isString) throw InvalidInput("Field '$name' must be a string.")
    return value.content
}

private fun JsonElement.asInt(name: String): Int {
    val value = this as? JsonPrimitive
    if (value == null || value.isString || !jsonInteger.matches(value.content)) {
        throw InvalidInput("Field '$name' must be an integer.")
    }
    return value.content.toIntOrNull() ?: throw InvalidInput("Field '$name' is outside the integer range.")
}
