package team.reading.server

import java.net.http.HttpResponse
import java.nio.file.Path
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import team.reading.ApiError
import team.reading.Book
import team.reading.BookPatch
import team.reading.PatchField.SetTo
import team.reading.ReadingStatus
import team.reading.Statistics

class ApiContractTest(@param:TempDir private val directory: Path) {
    private val path = directory.resolve("api.db")

    @Test
    fun `HTTP lifecycle creates fetches updates and deletes after a real server restart`() {
        val book = HttpTestServer(path).use { api ->
            assertEquals("""{"status":"ok"}""", api.request("/health").checked(200))
            assertEquals("[]", api.request("/books").checked(200))
            api.createBook().also { created ->
                assertTrue(created.id > 0)
                assertEquals(
                    Book(created.id, "Moon Archive", "River Quill", 120, 0, 3, null, null, ReadingStatus.UNREAD),
                    created,
                )
                assertEquals(created, api.request("/books/${created.id}").decode<Book>(200))
            }
        }

        HttpTestServer(path).use { api ->
            assertEquals(book, api.request("/books/${book.id}").decode<Book>(200))
            val updated = api.patch(book.id, BookPatch(read = SetTo(120)))
            assertEquals(ReadingStatus.FINISHED, updated.status)
            assertEquals(listOf(updated), api.request("/books?q=archive&status=finished").decode<List<Book>>(200))
            assertEquals(Statistics(1, 1, 120, 120), api.request("/statistics").decode<Statistics>(200))
            assertEquals("[]", api.request("/recommendations").checked(200))
            assertEquals("", api.request("/books/${book.id}", "DELETE").checked(204))
            assertEquals("NOT_FOUND", api.request("/books/${book.id}").decode<ApiError>(404).code)
            assertTrue(api.createBook().id > book.id)
        }
    }

    @Test
    fun `PATCH preserves omitted fields and emits explicit null when optional fields are cleared`() {
        HttpTestServer(path).use { api ->
            val id = api.createBook().id
            val filled = api.patch(id, BookPatch(planned = SetTo("2028-02-29"), rating = SetTo(4)))
            val changed = api.patch(id, BookPatch(title = SetTo("Paper Tides")))
            assertEquals(filled.copy(title = "Paper Tides"), changed)
            assertEquals(changed, api.request("/books/$id", "PATCH", "{}").decode<Book>(200))

            val clear = BookPatch(planned = SetTo(null), rating = SetTo(null))
            val cleared = api.request("/books/$id", "PATCH", clear.toJson().toString()).checked(200)
            val result = apiJson.parseToJsonElement(cleared)
            assertEquals(JsonNull, result.jsonObject["planned"])
            assertEquals(JsonNull, result.jsonObject["rating"])
            assertEquals(changed.copy(planned = null, rating = null), api.request("/books/$id").decode<Book>(200))
        }
    }

    @Test
    fun `bad JSON fields invalid queries and invalid IDs produce consistent validation errors`() {
        HttpTestServer(path).use { api ->
            val book = api.createBook()
            val invalid = listOf(
                "{", "[]", """{"title":null}""", """{"pages":"120"}""",
                """{"priority":1.5}""", """{"status":"finished"}""", """{"id":2}""", """{"other":1}""",
                """{"title":"Changed","read":121}""", """{"planned":"2026-02-29"}""",
            )
            for (body in invalid) {
                val error = api.request("/books/${book.id}", "PATCH", body).decode<ApiError>(400)
                assertEquals("VALIDATION_ERROR", error.code)
            }
            val invalidUrls = listOf(
                "/books/0", "/books/nope", "/books?status=finished&status=reading", "/books?status=bad",
                "/books?q=%20", "/books?bogus=1", "/recommendations?limit=-1", "/recommendations?limit=2147483648",
            )
            for (url in invalidUrls) {
                assertEquals("VALIDATION_ERROR", api.request(url).decode<ApiError>(400).code)
            }
            assertEquals("VALIDATION_ERROR", api.request("/books", "POST", "{}").decode<ApiError>(400).code)
            assertEquals(book, api.request("/books/${book.id}").decode<Book>(200))
        }
    }

    @Test
    fun `recommendation parameters and missing record operations follow the contract`() {
        HttpTestServer(path).use { api ->
            val first = api.createBook()
            val second = api.createBook()
            assertEquals(listOf(first), api.request("/recommendations").decode<List<Book>>(200))
            assertEquals(listOf(first, second), api.request("/recommendations?limit=3").decode<List<Book>>(200))
            assertEquals("NOT_FOUND", api.request("/books/999", "PATCH", "{}").decode<ApiError>(404).code)
            assertEquals("NOT_FOUND", api.request("/books/999", "DELETE").decode<ApiError>(404).code)
        }
    }

    @Test
    fun `database failures return a generic error without leaking SQL or stack traces`() {
        HttpTestServer(path).use { api ->
            Database(path).read { connection ->
                connection.createStatement().use { it.executeUpdate("DROP TABLE books") }
            }

            assertEquals(
                ApiError("INTERNAL_ERROR", "An internal error occurred."),
                api.request("/books").decode<ApiError>(500),
            )
            assertEquals("NOT_FOUND", api.request("/missing-route").decode<ApiError>(404).code)
        }
    }

    private fun HttpTestServer.createBook(): Book =
        request("/books", "POST", """{"title":"Moon Archive","author":"River Quill","pages":120}""").decode(201)

    private fun HttpTestServer.patch(id: Long, patch: BookPatch): Book =
        request("/books/$id", "PATCH", patch.toJson().toString()).decode(200)

    private inline fun <reified T> HttpResponse<String>.decode(status: Int): T =
        apiJson.decodeFromString(checked(status))

    private fun HttpResponse<String>.checked(status: Int): String {
        assertEquals(status, statusCode(), body())
        if (status != 204) {
            assertTrue(headers().firstValue("Content-Type").orElse("").startsWith("application/json"))
        }
        return body()
    }
}
