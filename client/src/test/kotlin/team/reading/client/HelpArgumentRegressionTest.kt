package team.reading.client

import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import team.reading.CreateBook
import java.net.InetSocketAddress
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

class HelpArgumentRegressionTest {
    @Test
    fun `help token used as title sends a real POST with the literal title`() = runBlocking {
        val requests = LinkedBlockingQueue<Pair<String, String>>()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/books") { exchange ->
            requests.put(exchange.requestMethod to exchange.requestBody.readAllBytes().toString(Charsets.UTF_8))
            val response = SAMPLE_BOOK.replace("Paper Tides", "--help")
                .replace("\"pages\":80", "\"pages\":120").toByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(201, response.size.toLong())
            exchange.responseBody.use { it.write(response) }
            exchange.close()
        }
        server.start()
        try {
            val result = runCli(listOf("--server", "http://127.0.0.1:${server.address.port}",
                "add", "--title", "--help", "--author", "Mira Reed", "--pages", "120"))
            val request = requests.poll(1, TimeUnit.SECONDS)
            assertNotNull(request, "A title value of --help must send a request, not print help")
            assertEquals("POST", request.first)
            assertEquals(CreateBook("--help", "Mira Reed", 120), Json.decodeFromString<CreateBook>(request.second))
            assertEquals(0, result.exitCode)
            assertEquals("", result.error)
            assertTrue(result.output.contains("\"title\": \"--help\""))
            assertTrue(requests.isEmpty(), "Exactly one HTTP request is expected")
        } finally {
            server.stop(0)
        }
    }
}
