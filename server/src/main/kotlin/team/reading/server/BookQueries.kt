package team.reading.server

import java.sql.Connection
import java.sql.PreparedStatement
import java.sql.ResultSet
import team.reading.Book
import team.reading.ReadingStatus

internal const val RECOMMENDATIONS_SQL =
    "SELECT * FROM books WHERE read < pages ORDER BY priority DESC, (planned IS NULL), planned, id LIMIT ?"

internal fun Connection.selectBooks(query: String?, status: ReadingStatus?): List<Book> {
    val clauses = buildList {
        if (query != null) add("(instr(title_key, ?) > 0 OR instr(author_key, ?) > 0)")
        when (status) {
            ReadingStatus.UNREAD -> add("read = 0")
            ReadingStatus.READING -> add("read > 0 AND read < pages")
            ReadingStatus.FINISHED -> add("read = pages")
            null -> Unit
        }
    }
    val where = if (clauses.isEmpty()) "" else clauses.joinToString(" AND ", prefix = " WHERE ")
    return prepareStatement("SELECT * FROM books$where ORDER BY id").use { statement ->
        query?.lowercase()?.let { statement.bind(it, it) }
        statement.executeQuery().use { it.books() }
    }
}

internal fun Connection.findBook(id: Long): Book? =
    prepareStatement("SELECT * FROM books WHERE id = ?").use { statement ->
        statement.setLong(1, id)
        statement.executeQuery().use { result -> if (result.next()) result.book() else null }
    }

internal fun Connection.recommend(limit: Int): List<Book> = prepareStatement(RECOMMENDATIONS_SQL).use { statement ->
    statement.setInt(1, limit)
    statement.executeQuery().use { it.books() }
}

internal fun ResultSet.books(): List<Book> = buildList {
    while (next()) add(book())
}

internal fun ResultSet.book(): Book {
    val pages = getInt("pages")
    val read = getInt("read")
    val rating = getInt("rating").takeUnless { wasNull() }
    return Book(
        id = getLong("id"),
        title = getString("title"),
        author = getString("author"),
        pages = pages,
        read = read,
        priority = getInt("priority"),
        planned = getString("planned"),
        rating = rating,
        status = readingStatus(read, pages),
    )
}

internal fun PreparedStatement.bind(vararg values: Any?) {
    values.forEachIndexed { index, value -> setObject(index + 1, value) }
}
