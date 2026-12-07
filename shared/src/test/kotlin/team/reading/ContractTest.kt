package team.reading

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import team.reading.PatchField.SetTo

private const val BOOK_JSON = """
    {"id":9,"title":"Moon Archive","author":"River Quill","pages":120,
     "read":0,"priority":3,"planned":null,"rating":null,"status":"unread"}
"""

class ContractTest {
    @Test
    fun `team contract stays on version one`() {
        assertEquals("1.0", CONTRACT_VERSION)
    }

    @Test
    fun `book response uses v1 fields includes nullable fields and round trips`() {
        val expected = Book(9, "Moon Archive", "River Quill", 120, 0, 3, null, null, ReadingStatus.UNREAD)
        assertEquals(expected, Json.decodeFromString<Book>(BOOK_JSON))
        val encoded = Json.parseToJsonElement(Json.encodeToString(expected)).jsonObject
        assertEquals(Json.parseToJsonElement(BOOK_JSON), encoded)
        assertEquals(JsonNull, encoded["planned"])
        assertEquals(JsonNull, encoded["rating"])
    }

    @Test
    fun `other response and create models use the documented names and types`() {
        assertJson(
            """{"title":"Moon Archive","author":"River Quill","pages":120}""",
            CreateBook("Moon Archive", "River Quill", 120),
        )
        assertJson("""{"books":1,"finished":0,"readPages":15,"totalPages":120}""", Statistics(1, 0, 15, 120))
        assertJson("""{"status":"ok"}""", Health("ok"))
        assertJson(
            """{"code":"VALIDATION_ERROR","message":"Invalid progress."}""",
            ApiError("VALIDATION_ERROR", "Invalid progress."),
        )
        assertEquals(ReadingStatus.READING, Json.decodeFromString<ReadingStatus>("\"reading\""))
        assertEquals(ReadingStatus.FINISHED, Json.decodeFromString<ReadingStatus>("\"finished\""))
    }

    @Test
    fun `patch distinguishes omitted fields from zero and explicit null`() {
        assertEquals(Json.parseToJsonElement("{}"), BookPatch().toJson())
        assertEquals(
            Json.parseToJsonElement("""{"read":0,"planned":null,"rating":null}"""),
            BookPatch(read = SetTo(0), planned = SetTo(null), rating = SetTo(null)).toJson(),
        )
        val edited = BookPatch(
            title = SetTo("Paper Tides"), author = SetTo("Mira Reed"), pages = SetTo(80),
            priority = SetTo(5), planned = SetTo("2028-02-29"), rating = SetTo(4),
        )
        assertEquals(
            Json.parseToJsonElement("""
                {"title":"Paper Tides","author":"Mira Reed","pages":80,
                 "priority":5,"planned":"2028-02-29","rating":4}
            """),
            edited.toJson(),
        )
    }

    private inline fun <reified T> assertJson(expected: String, actual: T) {
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(Json.encodeToString(actual)))
    }
}
