package team.reading

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

sealed interface PatchField<out T> {
    data object Unchanged : PatchField<Nothing>
    data class SetTo<T>(val value: T) : PatchField<T>
}

data class BookPatch(
    val title: PatchField<String> = PatchField.Unchanged,
    val author: PatchField<String> = PatchField.Unchanged,
    val pages: PatchField<Int> = PatchField.Unchanged,
    val read: PatchField<Int> = PatchField.Unchanged,
    val priority: PatchField<Int> = PatchField.Unchanged,
    val planned: PatchField<String?> = PatchField.Unchanged,
    val rating: PatchField<Int?> = PatchField.Unchanged,
) {
    /** Omit unchanged fields. A nullable field set to null is included as JSON null. */
    fun toJson(): JsonObject = buildJsonObject {
        putField("title", title) { JsonPrimitive(it) }
        putField("author", author) { JsonPrimitive(it) }
        putField("pages", pages) { JsonPrimitive(it) }
        putField("read", read) { JsonPrimitive(it) }
        putField("priority", priority) { JsonPrimitive(it) }
        putField("planned", planned) { JsonPrimitive(it) }
        putField("rating", rating) { JsonPrimitive(it) }
    }
}

private fun <T> JsonObjectBuilder.putField(name: String, field: PatchField<T>, encode: (T) -> JsonElement) {
    if (field is PatchField.SetTo) put(name, encode(field.value))
}
