package team.reading.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

internal const val SAMPLE_BOOK = """{"id":1,"title":"Paper Tides","author":"Mira Reed","pages":80,
    "read":0,"priority":3,"planned":null,"rating":null,"status":"unread"}"""

class ReadingClientTest {
    @Test
    fun `decodes full book and lists using shared DTOs`() = runBlocking {
        val one = response(listOf("show", "1"), 200, SAMPLE_BOOK)
        assertEquals(0, one.exitCode)
        assertTrue(one.output.contains("Paper Tides"))
        assertTrue(one.output.contains("\"planned\": null"))
        assertEquals(0, response(listOf("list"), 200, "[$SAMPLE_BOOK]").exitCode)
        assertEquals("[]", response(listOf("list"), 200, "[]").output)
        assertEquals(0, response(listOf("add", "--title", "T", "--author", "A", "--pages", "80"),
            201, SAMPLE_BOOK).exitCode)
    }

    @Test
    fun `delete accepts empty 204 without attempting JSON decoding`() = runBlocking {
        assertEquals(CliResult(0, "Book removed."), response(listOf("remove", "1"), 204, ""))
    }

    @Test
    fun `business errors and missing books exit two on stderr`() = runBlocking {
        for (status in listOf(400, 404, 409, 422)) {
            val result = response(listOf("show", "1"), status,
                """{"code":"VALIDATION_ERROR","message":"Invalid book."}""")
            assertEquals(2, result.exitCode)
            assertEquals("", result.output)
            assertTrue(result.error.contains("HTTP $status: VALIDATION_ERROR: Invalid book."))
        }
    }

    @Test
    fun `non JSON failures redirects and server errors remain readable`() = runBlocking {
        for ((status, expected) in listOf(404 to 2, 500 to 3, 502 to 3, 429 to 3, 302 to 3)) {
            val result = response(listOf("list"), status, "<html>proxy error</html>")
            assertEquals(expected, result.exitCode)
            assertTrue(result.error.startsWith("HTTP $status:"))
            assertEquals("", result.output)
        }
    }

    @Test
    fun `malformed successful responses and wrong success statuses fail`() = runBlocking {
        for (body in listOf("", "<html>oops</html>", "{}", SAMPLE_BOOK.replace("unread", "invalid"))) {
            assertEquals(3, response(listOf("show", "1"), 200, body).exitCode)
        }
        assertEquals(3, response(listOf("remove", "1"), 200, "{}").exitCode)
    }

    @Test
    fun `connection and timeout failures exit three without stack traces`() = runBlocking {
        val args = listOf("list")
        val broken = runCli(args) { HttpClient(MockEngine { throw IOException("connection reset") }) }
        assertEquals(3, broken.exitCode)
        assertTrue(broken.error.contains("Cannot reach server"))
        val timeout = runCli(args) { HttpClient(MockEngine { throw HttpRequestTimeoutException(it) }) }
        assertEquals(3, timeout.exitCode)
        assertTrue(timeout.error.contains("timed out"))
    }

    private suspend fun response(args: List<String>, status: Int, body: String): CliResult = runCli(args) {
        HttpClient(MockEngine {
            respond(body, HttpStatusCode.fromValue(status), headersOf("Content-Type", "application/json"))
        }) { expectSuccess = false; followRedirects = false }
    }
}
