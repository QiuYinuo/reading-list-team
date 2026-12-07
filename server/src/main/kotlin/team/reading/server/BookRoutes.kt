package team.reading.server

import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.delete
import io.ktor.server.routing.get
import io.ktor.server.routing.patch
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import team.reading.Health
import team.reading.ReadingStatus

private val positiveDigits = Regex("[0-9]+")

internal fun Route.readingListRoutes(books: SqliteBooks) {
    get("/health") {
        call.allowQuery()
        call.sendJson(Health("ok"))
    }
    route("/books") {
        post {
            call.allowQuery()
            val request = decodeCreate(call.receiveText())
            call.sendJson(withContext(Dispatchers.IO) { books.create(request) }, HttpStatusCode.Created)
        }
        get {
            call.allowQuery("q", "status")
            val query = call.query("q")?.trim()
            validate(query == null || query.isNotEmpty(), "Search query must not be blank.")
            val status = call.query("status")?.let(::statusParameter)
            call.sendJson(withContext(Dispatchers.IO) { books.list(query, status) })
        }
        bookByIdRoutes(books)
    }
    get("/recommendations") {
        call.allowQuery("limit")
        val limit = call.query("limit")?.let(::limitParameter) ?: 1
        call.sendJson(withContext(Dispatchers.IO) { books.recommendations(limit) })
    }
    get("/statistics") {
        call.allowQuery()
        call.sendJson(withContext(Dispatchers.IO) { books.statistics() })
    }
}

private fun Route.bookByIdRoutes(books: SqliteBooks) = route("/{id}") {
    get {
        call.allowQuery()
        val id = call.bookId()
        call.sendJson(withContext(Dispatchers.IO) { books.get(id) })
    }
    patch {
        call.allowQuery()
        val id = call.bookId()
        val request = decodePatch(call.receiveText())
        call.sendJson(withContext(Dispatchers.IO) { books.update(id, request) })
    }
    delete {
        call.allowQuery()
        val id = call.bookId()
        withContext(Dispatchers.IO) { books.delete(id) }
        call.respond(HttpStatusCode.NoContent)
    }
}

private fun ApplicationCall.bookId(): Long {
    val value = parameters["id"].orEmpty()
    return value.takeIf(positiveDigits::matches)?.toLongOrNull()?.takeIf { it > 0 }
        ?: throw InvalidInput("Book ID must be a positive integer.")
}

private fun limitParameter(value: String): Int =
    value.takeIf(positiveDigits::matches)?.toIntOrNull()?.takeIf { it > 0 }
        ?: throw InvalidInput("Limit must be a positive integer.")

private fun statusParameter(value: String): ReadingStatus =
    ReadingStatus.entries.firstOrNull { it.wireValue == value }
        ?: throw InvalidInput("Status must be unread, reading or finished.")

private fun ApplicationCall.allowQuery(vararg allowed: String) {
    val unknown = request.queryParameters.names().firstOrNull { it !in allowed }
    validate(unknown == null, "Query parameter '$unknown' is not allowed.")
}

private fun ApplicationCall.query(name: String): String? {
    val values = request.queryParameters.getAll(name) ?: return null
    validate(values.size == 1, "Query parameter '$name' must occur once.")
    return values.single()
}
