package team.reading.server

import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import org.sqlite.SQLiteConfig

private const val BUSY_TIMEOUT_MS = 5_000

internal class Database(path: Path) {
    private val file = path.toAbsolutePath().normalize()
    private val configuration = SQLiteConfig().apply {
        setBusyTimeout(BUSY_TIMEOUT_MS)
        setTransactionMode(SQLiteConfig.TransactionMode.IMMEDIATE)
    }.toProperties()

    init {
        Files.createDirectories(file.parent)
        connect().use { connection ->
            connection.createStatement().use { statement ->
                statement.executeUpdate(CREATE_BOOKS)
                statement.executeUpdate(CREATE_RECOMMENDATION_INDEX)
            }
        }
    }

    fun connect(): Connection = DriverManager.getConnection("jdbc:sqlite:$file", configuration)

    fun <T> read(query: (Connection) -> T): T = connect().use(query)

    fun <T> write(change: (Connection) -> T): T = connect().use { connection ->
        connection.autoCommit = false
        runCatching {
            change(connection).also { connection.autoCommit = true }
        }.getOrElse { failure -> rollback(connection, failure) }
    }
}

private fun rollback(connection: Connection, failure: Throwable): Nothing {
    runCatching { connection.createStatement().use { it.execute("ROLLBACK") } }
        .exceptionOrNull()?.let(failure::addSuppressed)
    throw failure
}

private val CREATE_BOOKS = """
    CREATE TABLE IF NOT EXISTS books (
        id INTEGER PRIMARY KEY AUTOINCREMENT,
        title TEXT NOT NULL,
        author TEXT NOT NULL,
        title_key TEXT NOT NULL,
        author_key TEXT NOT NULL,
        pages INTEGER NOT NULL CHECK (pages > 0),
        read INTEGER NOT NULL DEFAULT 0 CHECK (read BETWEEN 0 AND pages),
        priority INTEGER NOT NULL DEFAULT $DEFAULT_PRIORITY CHECK (priority BETWEEN 1 AND 5),
        planned TEXT,
        rating INTEGER CHECK (rating BETWEEN 1 AND 5)
    )
""".trimIndent()

internal const val RECOMMENDATION_INDEX = "books_recommendation_order"
internal const val CREATE_RECOMMENDATION_INDEX =
    "CREATE INDEX IF NOT EXISTS $RECOMMENDATION_INDEX ON books " +
        "(priority DESC, (planned IS NULL), planned, id) WHERE read < pages"
