package team.reading.client

import kotlinx.serialization.json.Json
import io.ktor.http.HttpStatusCode
import team.reading.BookPatch
import team.reading.CreateBook

enum class ResponseKind { BOOK, BOOKS, STATISTICS, EMPTY }

data class ApiCall(
    val server: String,
    val method: String,
    val path: String,
    val query: Map<String, String> = emptyMap(),
    val body: String? = null,
    val response: ResponseKind,
) {
    val expectedStatus: Int get() = when (method) {
        "POST" -> HttpStatusCode.Created.value
        "DELETE" -> HttpStatusCode.NoContent.value
        else -> HttpStatusCode.OK.value
    }
}

fun parseCommand(args: List<String>): ApiCall {
    val options = readOptions(args)
    val server = serverUrl(options.values["server"] ?: DEFAULT_SERVER)
    val command = options.positional.firstOrNull() ?: throw IllegalArgumentException("Missing command. Use help.")
    return when (command) {
        "add" -> createCall(server, options)
        "list", "search" -> listCall(server, options, command == "search")
        "show", "remove" -> singleCall(server, options, command == "remove")
        "edit", "progress", "rate" -> patchCall(server, options, command)
        "next" -> nextCall(server, options)
        "stats" -> {
            options.allow()
            ApiCall(server, "GET", "/statistics", response = ResponseKind.STATISTICS)
        }
        else -> throw IllegalArgumentException("Unknown command '$command'. Use help.")
    }
}

private fun createCall(server: String, options: CliOptions): ApiCall {
    options.allow(setOf("title", "author", "pages"))
    val book = CreateBook(options.text("title"), options.text("author"), options.number("pages", 1..Int.MAX_VALUE))
    return ApiCall(server, "POST", "/books", body = Json.encodeToString(book),
        response = ResponseKind.BOOK)
}

private fun singleCall(server: String, options: CliOptions, remove: Boolean): ApiCall {
    options.allow(hasId = true)
    return ApiCall(server, if (remove) "DELETE" else "GET", "/books/${options.id()}",
        response = if (remove) ResponseKind.EMPTY else ResponseKind.BOOK)
}

private fun listCall(server: String, options: CliOptions, search: Boolean): ApiCall {
    options.allow(if (search) setOf("query", "status") else setOf("status"))
    val query = mutableMapOf<String, String>()
    if (search) query["q"] = options.text("query")
    options.values["status"]?.let {
        require(it in setOf("unread", "reading", "finished")) { "Invalid --status: use unread, reading or finished." }
        query["status"] = it
    }
    return ApiCall(server, "GET", "/books", query, response = ResponseKind.BOOKS)
}

private fun nextCall(server: String, options: CliOptions): ApiCall {
    options.allow(setOf("limit"))
    val query = options.values["limit"]?.let { mapOf("limit" to options.number("limit", 1..Int.MAX_VALUE).toString()) }
        ?: emptyMap()
    return ApiCall(server, "GET", "/recommendations", query, response = ResponseKind.BOOKS)
}

private fun patchCall(server: String, options: CliOptions, command: String): ApiCall {
    val keys = when (command) {
        "progress" -> setOf("read")
        "rate" -> setOf("rating", "clear-rating")
        else -> setOf("title", "author", "pages", "read", "priority", "planned", "rating",
            "clear-planned", "clear-rating")
    }
    options.allow(keys, hasId = true)
    if (command == "progress") options.required("read")
    val patch = bookPatch(options)
    require(patch.toJson().isNotEmpty()) { "Supply at least one field to change." }
    return ApiCall(server, "PATCH", "/books/${options.id()}",
        body = patch.toJson().toString(), response = ResponseKind.BOOK)
}

private fun bookPatch(options: CliOptions): BookPatch = BookPatch(
    title = options.field("title") { options.text("title") },
    author = options.field("author") { options.text("author") },
    pages = options.field("pages") { options.number("pages", 1..Int.MAX_VALUE) },
    read = options.field("read") { options.number("read", 0..Int.MAX_VALUE) },
    priority = options.field("priority") { options.number("priority", 1..MAX_RANK) },
    planned = options.clearable("planned", ::plannedDate),
    rating = options.clearable("rating") { options.number("rating", 1..MAX_RANK) },
)
