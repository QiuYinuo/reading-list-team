package team.reading.server

import java.io.BufferedWriter
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import kotlin.math.ceil

private const val LIMIT = 3
private const val WARMUP = 40
private const val REPETITIONS = 100
private const val SMALL_DATASET = 1_000
private const val LARGE_DATASET = 50_000
private const val P95 = 0.95
private const val PLAN_DETAIL_COLUMN = 4

fun main(args: Array<String>) {
    val output = Path.of(args.single())
    Files.createDirectories(output.parent)
    val directory = Files.createTempDirectory("reading-list-benchmark-")
    try {
        Files.newBufferedWriter(output).use { benchmarkDatasets(directory, it) }
    } finally {
        directory.toFile().deleteRecursively()
    }
    println("Raw samples: $output")
}

private fun benchmarkDatasets(directory: Path, raw: BufferedWriter) {
    raw.write("rows,variant,iteration,elapsed_ns\n")
    val os = listOf("os.name", "os.version", "os.arch").joinToString(" ") { System.getProperty(it) }
    println("OS=$os")
    println("JDK=${System.getProperty("java.runtime.version")}, SQLite JDBC 3.50.3.0")
    println("warmup=$WARMUP, repetitions=$REPETITIONS, limit=$LIMIT")
    for (size in listOf(SMALL_DATASET, LARGE_DATASET)) {
        val file = directory.resolve("books-$size.db")
        Database(file).connect().use { connection -> benchmark(connection, size, raw) }
        Files.delete(file)
    }
}

private fun benchmark(connection: Connection, rows: Int, raw: BufferedWriter) {
    connection.prepareStatement(SEED).use { statement ->
        statement.setInt(1, rows)
        check(statement.executeUpdate() == rows)
    }
    connection.createStatement().use { it.executeUpdate("DROP INDEX IF EXISTS $RECOMMENDATION_INDEX") }
    val baseline = measure(connection, rows, "baseline", raw)
    connection.createStatement().use { it.executeUpdate(CREATE_RECOMMENDATION_INDEX) }
    val indexed = measure(connection, rows, "indexed", raw)
    check(baseline == indexed) { "The index changed the recommended book IDs." }
}

private fun measure(connection: Connection, rows: Int, variant: String, raw: BufferedWriter): List<Long> {
    val expected = connection.recommend(LIMIT).map { it.id }
    check(expected.size == LIMIT)
    repeat(WARMUP) { connection.recommend(LIMIT) }
    val timings = List(REPETITIONS) { index ->
        val start = System.nanoTime()
        val result = connection.recommend(LIMIT)
        val elapsed = System.nanoTime() - start
        check(result.map { it.id } == expected)
        raw.write("$rows,$variant,${index + 1},$elapsed\n")
        elapsed
    }.sorted()
    val median = (timings[REPETITIONS / 2 - 1] + timings[REPETITIONS / 2]) / 2
    val p95 = timings[ceil(REPETITIONS * P95).toInt() - 1]
    println("rows=$rows variant=$variant median_ns=$median p95_ns=$p95 plan=${queryPlan(connection)}")
    return expected
}

private fun queryPlan(connection: Connection): String =
    connection.prepareStatement("EXPLAIN QUERY PLAN $RECOMMENDATIONS_SQL").use { statement ->
        statement.setInt(1, LIMIT)
        statement.executeQuery().use { result ->
            buildList { while (result.next()) add(result.getString(PLAN_DETAIL_COLUMN)) }.joinToString(" | ")
        }
    }

private val SEED = """
    WITH RECURSIVE sequence(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM sequence WHERE n < ?)
    INSERT INTO books (title, author, title_key, author_key, pages, read, priority, planned)
    SELECT 'Fictional book ' || n, 'Fictional author ' || (n % 100),
           'fictional book ' || n, 'fictional author ' || (n % 100),
           200, CASE WHEN n % 4 = 0 THEN 200 ELSE n % 100 END, 1 + n % 5,
           CASE WHEN n % 10 = 0 THEN NULL ELSE date('2026-12-01', '+' || (n % 180) || ' days') END
    FROM sequence
""".trimIndent()
