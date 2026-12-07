package team.reading.client

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.accept
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import team.reading.ApiError
import team.reading.Book
import team.reading.Statistics
import java.io.IOException
import java.nio.channels.UnresolvedAddressException

private const val REQUEST_TIMEOUT_MS = 10_000L
private const val CONNECT_TIMEOUT_MS = 3_000L
private const val MAX_ERROR_LENGTH = 300
private const val SERVER_FAILURE = 3
private val displayJson = Json { prettyPrint = true }

data class CliResult(val exitCode: Int, val output: String = "", val error: String = "")

fun createHttpClient(): HttpClient = HttpClient(CIO) {
    expectSuccess = false
    followRedirects = false
    install(HttpTimeout) {
        requestTimeoutMillis = REQUEST_TIMEOUT_MS
        connectTimeoutMillis = CONNECT_TIMEOUT_MS
        socketTimeoutMillis = REQUEST_TIMEOUT_MS
    }
}

suspend fun runCli(args: List<String>, clientFactory: () -> HttpClient = ::createHttpClient): CliResult = try {
    if (isHelp(args)) {
        CliResult(0, HELP)
    } else {
        val call = parseCommand(args)
        clientFactory().use { client -> executeCall(client, call) }
    }
} catch (error: IllegalArgumentException) {
    CliResult(2, error = error.message ?: "Invalid arguments. Use help.")
}

private fun isHelp(args: List<String>): Boolean {
    val options = readOptions(args)
    val helpOption = "help" in options.values
    val helpCommand = options.positional == listOf("help")
    if (helpCommand && !helpOption) options.allow()
    return args.isEmpty() || helpOption || helpCommand
}

suspend fun executeCall(client: HttpClient, call: ApiCall): CliResult = try {
    val response = client.request(call.server + call.path) {
        method = HttpMethod.parse(call.method)
        accept(ContentType.Application.Json)
        url { call.query.forEach { (key, value) -> parameters.append(key, value) } }
        call.body?.let {
            contentType(ContentType.Application.Json)
            setBody(it)
        }
    }
    when {
        response.status.value != call.expectedStatus -> httpFailure(response.status.value, response.bodyAsText())
        call.response == ResponseKind.EMPTY -> CliResult(0, "Book removed.")
        else -> CliResult(0, formatResponse(call.response, response.bodyAsText()))
    }
} catch (error: HttpRequestTimeoutException) {
    CliResult(SERVER_FAILURE, error = "Request timed out. Check --server and retry.")
} catch (error: IOException) {
    CliResult(SERVER_FAILURE, error = "Cannot reach server. Check --server and your network.")
} catch (error: UnresolvedAddressException) {
    CliResult(SERVER_FAILURE, error = "Cannot resolve server address. Check --server.")
} catch (error: SerializationException) {
    CliResult(SERVER_FAILURE, error = "Server returned an invalid response for this command.")
}

private fun formatResponse(kind: ResponseKind, body: String): String = when (kind) {
    ResponseKind.BOOK -> displayJson.encodeToString(Json.decodeFromString<Book>(body))
    ResponseKind.BOOKS -> displayJson.encodeToString(Json.decodeFromString<List<Book>>(body))
    ResponseKind.STATISTICS -> displayJson.encodeToString(Json.decodeFromString<Statistics>(body))
    ResponseKind.EMPTY -> ""
}

private fun httpFailure(status: Int, body: String): CliResult {
    val detail = try {
        Json.decodeFromString<ApiError>(body).let { "${it.code}: ${it.message}" }
    } catch (ignored: SerializationException) {
        "Unexpected server response."
    }
    val safeDetail = detail.replace(Regex("[\\p{Cntrl}]"), " ").take(MAX_ERROR_LENGTH)
    val businessError = status in HttpStatusCode.BadRequest.value until HttpStatusCode.InternalServerError.value &&
        status != HttpStatusCode.TooManyRequests.value
    return CliResult(if (businessError) 2 else SERVER_FAILURE, error = "HTTP $status: $safeDetail")
}
