package team.reading

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class ReadingStatus(val wireValue: String) {
    @SerialName("unread") UNREAD("unread"),
    @SerialName("reading") READING("reading"),
    @SerialName("finished") FINISHED("finished"),
}

@Serializable
data class CreateBook(val title: String, val author: String, val pages: Int)

@Serializable
data class Book(
    val id: Long,
    val title: String,
    val author: String,
    val pages: Int,
    val read: Int,
    val priority: Int,
    val planned: String?,
    val rating: Int?,
    val status: ReadingStatus,
)

@Serializable
data class Statistics(val books: Long, val finished: Long, val readPages: Long, val totalPages: Long)

@Serializable
data class Health(val status: String)

@Serializable
data class ApiError(val code: String, val message: String)
