package team.reading.server

import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.BadRequestException
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.plugins.statuspages.exception
import io.ktor.server.response.respondText
import io.ktor.server.routing.routing
import java.nio.file.Path
import java.util.concurrent.CancellationException
import org.slf4j.LoggerFactory
import team.reading.ApiError

private const val DEFAULT_PORT = 8000
private const val MAX_PORT = 65_535
private val logger = LoggerFactory.getLogger("team.reading.server")

fun main() {
    val port = System.getenv("READING_LIST_PORT")?.let { value ->
        requireNotNull(value.toIntOrNull()?.takeIf { it in 1..MAX_PORT }) {
            "READING_LIST_PORT must be an integer from 1 to 65535."
        }
    } ?: DEFAULT_PORT
    val host = System.getenv("READING_LIST_HOST") ?: "0.0.0.0"
    val database = Path.of(System.getenv("READING_LIST_DB") ?: "data/reading-list.db")
    embeddedServer(Netty, port = port, host = host) { readingListApi(database) }.start(wait = true)
}

internal fun Application.readingListApi(database: Path) {
    val books = SqliteBooks(database)
    install(StatusPages) {
        status(HttpStatusCode.NotFound) { call, status ->
            call.sendJson(ApiError("NOT_FOUND", "Resource not found."), status)
        }
        exception<InvalidInput> { call, error ->
            call.sendJson(ApiError("VALIDATION_ERROR", error.message.orEmpty()), HttpStatusCode.BadRequest)
        }
        exception<BadRequestException> { call, _ ->
            call.sendJson(ApiError("VALIDATION_ERROR", "Request could not be read."), HttpStatusCode.BadRequest)
        }
        exception<BookNotFound> { call, error ->
            call.sendJson(ApiError("NOT_FOUND", error.message.orEmpty()), HttpStatusCode.NotFound)
        }
        exception<Exception> { call, error ->
            if (error is CancellationException) throw error
            logger.error("Request failed", error)
            call.sendJson(ApiError("INTERNAL_ERROR", "An internal error occurred."), HttpStatusCode.InternalServerError)
        }
    }
    routing { readingListRoutes(books) }
}

internal suspend inline fun <reified T> ApplicationCall.sendJson(value: T, status: HttpStatusCode = HttpStatusCode.OK) {
    respondText(apiJson.encodeToString(value), ContentType.Application.Json, status)
}
