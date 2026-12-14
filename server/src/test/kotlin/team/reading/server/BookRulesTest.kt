package team.reading.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import team.reading.Book
import team.reading.BookPatch
import team.reading.CreateBook
import team.reading.PatchField.SetTo
import team.reading.ReadingStatus

class BookRulesTest {
    private val book = Book(1, "Moon Archive", "River Quill", 120, 60, 3, null, null, ReadingStatus.READING)

    @Test
    fun `new books trim text and require nonblank title author and positive pages`() {
        val valid = CreateBook("Moon Archive", "River Quill", 120)
        assertEquals(valid, validateCreate(CreateBook(" Moon Archive ", " River Quill ", 120)))
        for (invalid in listOf(valid.copy(title = " "), valid.copy(author = ""), valid.copy(pages = 0))) {
            assertThrows<InvalidInput> { validateCreate(invalid) }
        }
    }

    @Test
    fun `patch checks the merged record and derives status from the new totals`() {
        assertEquals(ReadingStatus.FINISHED, applyPatch(book, BookPatch(pages = SetTo(60))).status)
        assertEquals(ReadingStatus.UNREAD, applyPatch(book, BookPatch(read = SetTo(0))).status)
        assertEquals(ReadingStatus.READING, applyPatch(book, BookPatch(pages = SetTo(80), read = SetTo(65))).status)
        assertThrows<InvalidInput> { applyPatch(book, BookPatch(pages = SetTo(50))) }
    }

    @Test
    fun `patch rejects invalid fields and calendar dates`() {
        val invalid = listOf(
            BookPatch(title = SetTo("")), BookPatch(author = SetTo(" ")), BookPatch(pages = SetTo(0)),
            BookPatch(read = SetTo(-1)), BookPatch(read = SetTo(121)), BookPatch(priority = SetTo(0)),
            BookPatch(priority = SetTo(6)), BookPatch(rating = SetTo(0)), BookPatch(rating = SetTo(6)),
            BookPatch(planned = SetTo("2026-02-29")), BookPatch(planned = SetTo("2026-1-03")),
        )
        for (patch in invalid) assertThrows<InvalidInput> { applyPatch(book, patch) }
        assertEquals("2028-02-29", applyPatch(book, BookPatch(planned = SetTo("2028-02-29"))).planned)
    }
}
