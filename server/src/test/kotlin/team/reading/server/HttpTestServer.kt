package team.reading.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Path
import java.time.Duration
import kotlinx.coroutines.runBlocking

internal class HttpTestServer(path: Path) : AutoCloseable {
    private val server = embeddedServer(Netty, port = 0, host = "127.0.0.1") { readingListApi(path) }.start()
    private val port = runBlocking { server.engine.resolvedConnectors().single().port }
    private val client = HttpClient.newHttpClient()

    fun request(path: String, method: String = "GET", body: String? = null): HttpResponse<String> {
        val request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:$port$path"))
            .timeout(Duration.ofSeconds(10))
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody())
        } else {
            request.header("Content-Type", "application/json").method(method, HttpRequest.BodyPublishers.ofString(body))
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString())
    }

    override fun close() = server.stop(0, 1_000)
}
