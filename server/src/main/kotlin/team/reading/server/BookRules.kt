package team.reading.server

import java.time.LocalDate
import java.time.format.DateTimeParseException
import team.reading.Book
import team.reading.BookPatch
import team.reading.CreateBook
import team.reading.PatchField
import team.reading.ReadingStatus

internal const val DEFAULT_PRIORITY = 3
private const val MAX_SCORE = 5
private val scoreRange = 1..MAX_SCORE
private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")

internal class InvalidInput(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
internal class BookNotFound(id: Long) : RuntimeException("No book has ID $id.")

internal fun validateCreate(book: CreateBook): CreateBook {
    validate(book.pages > 0, "Total pages must be positive.")
    return book.copy(title = requiredText(book.title, "Title"), author = requiredText(book.author, "Author"))
}

internal fun applyPatch(current: Book, patch: BookPatch): Book {
    val pages = patch.pages.or(current.pages)
    val read = patch.read.or(current.read)
    val priority = patch.priority.or(current.priority)
    val planned = patch.planned.or(current.planned)
    val rating = patch.rating.or(current.rating)

    validate(pages > 0, "Total pages must be positive.")
    validate(read >= 0, "Read pages must be non-negative.")
    validate(read <= pages, "Read pages must not exceed total pages.")
    validate(priority in scoreRange, "Priority must be between 1 and 5.")
    validate(rating == null || rating in scoreRange, "Rating must be between 1 and 5.")
    planned?.let(::validateDate)

    return current.copy(
        title = requiredText(patch.title.or(current.title), "Title"),
        author = requiredText(patch.author.or(current.author), "Author"),
        pages = pages,
        read = read,
        priority = priority,
        planned = planned,
        rating = rating,
        status = readingStatus(read, pages),
    )
}

internal fun readingStatus(read: Int, pages: Int): ReadingStatus = when (read) {
    0 -> ReadingStatus.UNREAD
    pages -> ReadingStatus.FINISHED
    else -> ReadingStatus.READING
}

private fun validateDate(value: String) {
    val message = "Planned date must be a valid YYYY-MM-DD date."
    validate(datePattern.matches(value), message)
    try {
        LocalDate.parse(value)
    } catch (error: DateTimeParseException) {
        throw InvalidInput(message, error)
    }
}

internal fun validate(condition: Boolean, message: String) {
    if (!condition) throw InvalidInput(message)
}

private fun requiredText(value: String, label: String): String {
    validate(value.isNotBlank(), "$label must not be blank.")
    return value.trim()
}

private fun <T> PatchField<T>.or(previous: T): T = when (this) {
    PatchField.Unchanged -> previous
    is PatchField.SetTo -> value
}
