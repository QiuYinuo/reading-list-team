package team.reading.client

import java.net.URI
import java.time.LocalDate
import java.time.format.DateTimeParseException
import team.reading.PatchField

const val DEFAULT_SERVER = "http://localhost:8000"
internal const val MAX_RANK = 5
private const val MAX_PORT = 65535

internal data class CliOptions(val positional: List<String>, val values: Map<String, String>) {
    fun required(key: String): String = requireNotNull(values[key]) { "Missing --$key." }

    fun text(key: String): String = required(key).also { require(it.isNotBlank()) { "--$key must not be blank." } }

    fun number(key: String, range: IntRange): Int = required(key).let { value ->
        requireNotNull(value.toIntOrNull()?.takeIf { it in range }) {
            "Invalid --$key: expected ${range.first}..${range.last}."
        }
    }

    fun id(): Long {
        require(positional.size == 2) { "Expected one positive book ID." }
        return requireNotNull(positional[1].toLongOrNull()?.takeIf { it > 0 }) { "Invalid book ID." }
    }

    fun allow(keys: Set<String> = emptySet(), hasId: Boolean = false) {
        val unknown = values.keys - keys - "server"
        require(unknown.isEmpty()) { "Unknown option: --${unknown.first()}." }
        require(positional.size == if (hasId) 2 else 1) { "Unexpected or missing command arguments." }
    }

    fun <T> field(key: String, encode: (String) -> T): PatchField<T> =
        values[key]?.let { PatchField.SetTo(encode(it)) } ?: PatchField.Unchanged

    fun <T> clearable(key: String, encode: (String) -> T): PatchField<T?> {
        require(!(key in values && "clear-$key" in values)) { "Use --$key or --clear-$key, not both." }
        return if ("clear-$key" in values) PatchField.SetTo(null) else field(key, encode)
    }
}

private val flagOptions = setOf("clear-planned", "clear-rating")

internal fun readOptions(args: List<String>): CliOptions {
    val positional = mutableListOf<String>()
    val values = mutableMapOf<String, String>()
    var index = 0
    while (index < args.size) {
        val token = args[index++]
        if (!token.startsWith("--")) {
            positional.add(token)
        } else {
            val key = token.removePrefix("--")
            require(key.isNotEmpty() && key !in values) { "Invalid or duplicate option: $token." }
            values[key] = if (key in flagOptions) "true" else {
                require(index < args.size && !args[index].startsWith("--")) { "Missing value for $token." }
                args[index++]
            }
        }
    }
    return CliOptions(positional, values)
}

internal fun serverUrl(value: String): String {
    val uri = try {
        URI(value)
    } catch (error: java.net.URISyntaxException) {
        throw IllegalArgumentException("Invalid --server URL.", error)
    }
    require(uri.scheme in setOf("http", "https") && uri.host != null && uri.rawUserInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null && uri.port in -1..MAX_PORT && uri.port != 0
    ) { "--server must be an HTTP(S) URL without credentials, query or fragment." }
    return value.trimEnd('/')
}

internal fun plannedDate(value: String): String {
    require(Regex("\\d{4}-\\d{2}-\\d{2}").matches(value)) { "--planned must use YYYY-MM-DD." }
    try {
        LocalDate.parse(value)
    } catch (error: DateTimeParseException) {
        throw IllegalArgumentException("Invalid --planned calendar date.", error)
    }
    return value
}
