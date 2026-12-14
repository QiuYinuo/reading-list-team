package team.reading.server

import java.nio.file.Path
import team.reading.Book
import team.reading.BookPatch
import team.reading.CreateBook
import team.reading.ReadingStatus
import team.reading.Statistics

internal class SqliteBooks(path: Path) {
    private val database = Database(path)

    fun create(request: CreateBook): Book {
        val book = validateCreate(request)
        return database.write { connection ->
            connection.prepareStatement(INSERT_BOOK).use { statement ->
                statement.bind(book.title, book.author, book.title.lowercase(), book.author.lowercase(), book.pages)
                statement.executeQuery().use { result ->
                    check(result.next())
                    result.book()
                }
            }
        }
    }

    fun get(id: Long): Book = database.read { it.findBook(id) } ?: throw BookNotFound(id)

    fun list(query: String? = null, status: ReadingStatus? = null): List<Book> =
        database.read { it.selectBooks(query, status) }

    fun update(id: Long, patch: BookPatch): Book = database.write { connection ->
        val current = connection.findBook(id) ?: throw BookNotFound(id)
        val book = applyPatch(current, patch)
        if (current != book) {
            connection.prepareStatement(UPDATE_BOOK).use { statement ->
                statement.bind(
                    book.title, book.author, book.title.lowercase(), book.author.lowercase(), book.pages,
                    book.read, book.priority, book.planned, book.rating, id,
                )
                check(statement.executeUpdate() == 1)
            }
        }
        book
    }

    fun delete(id: Long) = database.write { connection ->
        connection.prepareStatement("DELETE FROM books WHERE id = ?").use { statement ->
            statement.setLong(1, id)
            if (statement.executeUpdate() == 0) throw BookNotFound(id)
        }
    }

    fun recommendations(limit: Int): List<Book> = database.read { it.recommend(limit) }

    fun statistics(): Statistics = database.read { connection ->
        connection.createStatement().use { statement ->
            statement.executeQuery(STATISTICS_SQL).use { result ->
                check(result.next())
                Statistics(
                    result.getLong("books"), result.getLong("finished"), result.getLong("readPages"),
                    result.getLong("totalPages"),
                )
            }
        }
    }
}

private const val INSERT_BOOK = "INSERT INTO books (title, author, title_key, author_key, pages) " +
    "VALUES (?, ?, ?, ?, ?) RETURNING *"
private const val UPDATE_BOOK = "UPDATE books SET title = ?, author = ?, title_key = ?, author_key = ?, " +
    "pages = ?, read = ?, priority = ?, planned = ?, rating = ? WHERE id = ?"
private val STATISTICS_SQL = """
    SELECT COUNT(*) AS books, COUNT(CASE WHEN read = pages THEN 1 END) AS finished,
           COALESCE(SUM(read), 0) AS readPages, COALESCE(SUM(pages), 0) AS totalPages
    FROM books
""".trimIndent()
