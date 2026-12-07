package team.reading.server

import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import team.reading.BookPatch
import team.reading.CreateBook
import team.reading.PatchField.SetTo
import team.reading.ReadingStatus
import team.reading.Statistics

class SqliteBooksTest(@param:TempDir private val directory: Path) {
    private val path = directory.resolve("books.db")
    private val books = SqliteBooks(path)

    @Test
    fun `reopening preserves changes and deleting never reuses an ID`() {
        val first = books.create(CreateBook("Moon Archive", "River Quill", 120))
        val updated = books.update(first.id, BookPatch(read = SetTo(30), rating = SetTo(4)))
        val reopened = SqliteBooks(path)

        assertEquals(updated, reopened.get(first.id))
        reopened.delete(first.id)
        assertThrows<BookNotFound> { books.get(first.id) }
        assertTrue(books.create(CreateBook("Paper Tides", "Mira Reed", 80)).id > first.id)
    }

    @Test
    fun `failed updates leave all fields untouched`() {
        val before = books.create(CreateBook("Paper Tides", "Mira Reed", 80))

        assertThrows<InvalidInput> {
            books.update(before.id, BookPatch(title = SetTo("Changed title"), read = SetTo(81)))
        }

        assertEquals(before, SqliteBooks(path).get(before.id))
    }

    @Test
    fun `simultaneous updates to different fields both survive`() {
        val book = books.create(CreateBook("Paper Tides", "Mira Reed", 80))
        val secondConnection = SqliteBooks(path)
        val executor = Executors.newFixedThreadPool(2)
        val start = CountDownLatch(1)
        try {
            val progress = executor.submit {
                start.await()
                books.update(book.id, BookPatch(read = SetTo(20)))
            }
            val rating = executor.submit {
                start.await()
                secondConnection.update(book.id, BookPatch(rating = SetTo(4)))
            }
            start.countDown()
            progress.get(10, TimeUnit.SECONDS)
            rating.get(10, TimeUnit.SECONDS)
        } finally {
            executor.shutdownNow()
        }
        val updated = books.get(book.id)
        assertEquals(20, updated.read)
        assertEquals(4, updated.rating)
    }

    @Test
    fun `search is literal case-insensitive and respects progress status`() {
        val one = books.create(CreateBook("Éclat 100%", "Mira Reed", 80))
        val two = books.create(CreateBook("Moon Archive", "MIRA REED", 120))
        books.update(two.id, BookPatch(read = SetTo(10)))

        assertEquals(listOf(one.id), books.list("éCLAT").map { it.id })
        assertEquals(listOf(one.id), books.list("%").map { it.id })
        assertEquals(listOf(two.id), books.list("mira", ReadingStatus.READING).map { it.id })
        assertTrue(books.list("' OR 1=1 --").isEmpty())
    }

    @Test
    fun `recommendations order by priority then date then ID and exclude finished books`() {
        val undated = ranked(priority = 5)
        val later = ranked(priority = 5, planned = "2026-12-12")
        val first = ranked(priority = 5, planned = "2026-12-09")
        val tied = ranked(priority = 5, planned = "2026-12-09")
        val lower = ranked(priority = 4, planned = "2026-12-01")
        val finished = ranked(priority = 5, planned = "2026-12-01")
        books.update(finished, BookPatch(read = SetTo(50)))

        assertEquals(listOf(first, tied, later), books.recommendations(3).map { it.id })
        assertEquals(listOf(first, tied, later, undated, lower), books.recommendations(20).map { it.id })
        assertEquals(Statistics(6, 1, 50, 300), books.statistics())
    }

    @Test
    fun `empty database returns empty recommendations and zero aggregates`() {
        assertTrue(books.recommendations(1).isEmpty())
        assertEquals(Statistics(0, 0, 0, 0), books.statistics())
    }

    private fun ranked(priority: Int, planned: String? = null): Long {
        val book = books.create(CreateBook("Moon Archive", "River Quill", 50))
        books.update(book.id, BookPatch(priority = SetTo(priority), planned = SetTo(planned)))
        return book.id
    }
}
