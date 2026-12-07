package team.reading.client

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CliParserTest {
    @Test
    fun `commands map to v1 endpoints and expected statuses`() {
        val examples = listOf(
            Triple(listOf("add", "--title", "Paper Tides", "--author", "Mira Reed", "--pages", "80"), "POST", "/books"),
            Triple(listOf("list"), "GET", "/books"),
            Triple(listOf("show", "9223372036854775807"), "GET", "/books/9223372036854775807"),
            Triple(listOf("edit", "1", "--title", "New title"), "PATCH", "/books/1"),
            Triple(listOf("progress", "1", "--read", "0"), "PATCH", "/books/1"),
            Triple(listOf("rate", "1", "--rating", "5"), "PATCH", "/books/1"),
            Triple(listOf("remove", "1"), "DELETE", "/books/1"),
            Triple(listOf("search", "--query", "Mira & Sea"), "GET", "/books"),
            Triple(listOf("next", "--limit", "3"), "GET", "/recommendations"),
            Triple(listOf("stats"), "GET", "/statistics"),
        )
        for ((args, method, path) in examples) {
            val call = parseCommand(args)
            assertEquals(method, call.method, args.toString())
            assertEquals(path, call.path, args.toString())
            assertEquals(DEFAULT_SERVER, call.server)
            assertEquals(when (method) { "POST" -> 201; "DELETE" -> 204; else -> 200 }, call.expectedStatus)
        }
    }

    @Test
    fun `patch sends only supplied fields and preserves clear flags and zero`() {
        val args = listOf("edit", "7", "--read", "0", "--clear-rating", "--clear-planned")
        assertJson("""{"read":0,"rating":null,"planned":null}""", parseCommand(args).body!!)
        assertJson("""{"read":0}""", parseCommand(listOf("progress", "7", "--read", "0")).body!!)
        assertJson("""{"rating":null}""", parseCommand(listOf("rate", "7", "--clear-rating")).body!!)
        assertJson("""{"planned":"2028-02-29"}""",
            parseCommand(listOf("edit", "7", "--planned", "2028-02-29")).body!!)
    }

    @Test
    fun `server option works before and after command and query remains literal`() {
        val prefix = listOf("--server", "https://example.test/api/", "list", "--status", "reading")
        assertEquals("https://example.test/api", parseCommand(prefix).server)
        val query = "海 & sky+moon/星?"
        val call = parseCommand(listOf("search", "--query", query, "--server", "http://localhost:8001"))
        assertEquals(mapOf("q" to query), call.query)
    }

    @Test
    fun `invalid arguments fail before creating a network client`() = runBlocking {
        val invalid = listOf(
            listOf("wat"), listOf("show", "0"), listOf("remove", "-1"), listOf("show", "1", "2"),
            listOf("add", "--title", " ", "--author", "Mira", "--pages", "1"),
            listOf("add", "--title", "T", "--author", "Mira", "--pages", "2147483648"),
            listOf("add", "--title", "T"), listOf("list", "--status", "done"),
            listOf("list", "--status", "reading", "--status", "unread"), listOf("list", "--unknown", "x"),
            listOf("edit", "1"), listOf("progress", "1", "--read", "-1"), listOf("progress", "1"),
            listOf("rate", "1", "--rating", "0"), listOf("rate", "1"),
            listOf("rate", "1", "--rating", "4", "--clear-rating"),
            listOf("edit", "1", "--planned", "2027-02-29"),
            listOf("edit", "1", "--planned", "2028-02-29", "--clear-planned"),
            listOf("edit", "1", "--title"), listOf("next", "--limit", "0"), listOf("search"),
            listOf("stats", "--server", "ftp://example.test"),
            listOf("stats", "--server", "http://example.test?token=x"),
            listOf("stats", "--server", "http://user:pass@example.test"),
            listOf("stats", "--server", "http://example.test:99999"),
            listOf("progress", "1", "--read", "--help"),
        )
        for (args in invalid) {
            val result = runCli(args) { error("Invalid input must not contact the server") }
            assertEquals(2, result.exitCode, args.toString())
            assertTrue(result.error.isNotBlank(), args.toString())
            assertEquals("", result.output)
        }
    }

    @Test
    fun `help needs no client even with an unavailable server`() = runBlocking {
        val examples = listOf(emptyList(), listOf("help"), listOf("--help"),
            listOf("add", "--help"), listOf("list", "--help"),
            listOf("--server", "http://localhost:1", "--help"),
            listOf("--server", "http://localhost:1", "help"))
        for (args in examples) {
            val result = runCli(args) { error("Help must stay offline") }
            assertEquals(0, result.exitCode)
            assertTrue(result.output.contains("progress"))
        }
    }

    private fun assertJson(expected: String, actual: String) {
        assertEquals(Json.parseToJsonElement(expected), Json.parseToJsonElement(actual))
    }
}
