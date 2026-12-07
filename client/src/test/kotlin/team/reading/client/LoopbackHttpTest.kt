package team.reading.client

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class LoopbackHttpTest {
    @Test
    fun `CIO sends encoded queries JSON bodies and handles real empty HTTP response`() = runBlocking {
        val received = LinkedBlockingQueue<List<String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/api/") { exchange ->
            received.put(listOf(exchange.requestMethod, exchange.requestURI.toString(),
                exchange.requestHeaders.getFirst("Content-Type") ?: "",
                exchange.requestBody.readAllBytes().toString(Charsets.UTF_8)))
            val (status, body) = when {
                exchange.requestMethod == "DELETE" -> 204 to ""
                exchange.requestMethod == "POST" -> 201 to SAMPLE_BOOK
                exchange.requestURI.path == "/api/statistics" -> 200 to
                    """{"books":0,"finished":0,"readPages":0,"totalPages":0}"""
                exchange.requestURI.path == "/api/books/1" -> 200 to SAMPLE_BOOK
                else -> 200 to "[]"
            }
            exchange.responseHeaders.set("Content-Type", "application/json")
            val bytes = body.toByteArray()
            exchange.sendResponseHeaders(status, if (status == 204) -1 else bytes.size.toLong())
            exchange.responseBody.use { if (bytes.isNotEmpty()) it.write(bytes) }
            exchange.close()
        }
        server.start()
        try {
            val target = listOf("--server", "http://127.0.0.1:${server.address.port}/api/")
            val query = "海 & sky+moon/星?"
            assertEquals(0, runCli(target + listOf("search", "--query", query, "--status", "reading")).exitCode)
            val search = received.poll(2, TimeUnit.SECONDS)
            assertEquals("GET", search[0])
            assertTrue(URLDecoder.decode(search[1], StandardCharsets.UTF_8).contains("q=$query"))
            assertTrue(search[1].contains("status=reading"))
            assertEquals(0, runCli(target + listOf("edit", "1", "--read", "0", "--clear-rating")).exitCode)
            val patch = received.poll(2, TimeUnit.SECONDS)
            assertEquals("PATCH", patch[0])
            assertTrue(patch[2].startsWith("application/json"))
            assertEquals(Json.parseToJsonElement("""{"read":0,"rating":null}"""), Json.parseToJsonElement(patch[3]))
            assertEquals(0, runCli(target +
                listOf("add", "--title", "A B", "--author", "Mira", "--pages", "80")).exitCode)
            assertEquals("POST", received.poll(2, TimeUnit.SECONDS)[0])
            assertEquals(0, runCli(target + listOf("stats")).exitCode)
            received.poll(2, TimeUnit.SECONDS)
            assertEquals(CliResult(0, "Book removed."), runCli(target + listOf("remove", "1")))
            assertEquals("DELETE", received.poll(2, TimeUnit.SECONDS)[0])
        } finally {
            server.stop(0)
        }
    }
}
