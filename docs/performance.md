# Recommendation Query Performance

The service returns the first three unfinished books in contract order. The original SQLite plan scanned the table and built a temporary B-tree to satisfy the sort. The measured change adds a partial expression index on `(priority DESC, (planned IS NULL), planned, id)` for rows with `read < pages`. The server now creates this index at startup, including for existing database files.

## Data and method

- Measured on 2026-12-07 with Windows 11 x64, Microsoft OpenJDK `17.0.21.1+2-LTS`, Gradle Wrapper 8.14 and SQLite JDBC `3.50.3.0`.
- The benchmark seeds fresh file-backed databases containing 1,000 and 50,000 fictional books using the SQL in `RecommendationsBenchmark.kt`. Every record has 200 pages. Every fourth record is finished, priorities cycle from 1 to 5, and every tenth record has no planned date. The remaining planned dates cycle over 180 days starting 2026-12-01.
- The baseline and indexed runs use the same rows, connection, recommendation SQL and `limit=3`. The baseline runs without the index. The harness then creates the proposed production index and repeats the query. It verifies that both variants return identical book IDs in the same order.
- Each variant uses 40 warm-up calls and 100 timed calls. The measurement includes JDBC statement preparation, SQL execution, and mapping rows to shared `Book` objects. It excludes database creation, seed insertion, index creation, connection establishment and HTTP. The table reports the median and the nearest-rank 95th percentile.

Re-run from the repository root with JDK 17.

```sh
./gradlew :server:benchmarkRecommendations
```

Use `.\gradlew.bat :server:benchmarkRecommendations` in Windows PowerShell. The task writes nanosecond samples to `server/build/reports/performance/recommendations.csv`. The [captured report data](evidence/recommendations-2026-12-07.csv) contains all 400 samples used below.

## Results

| Books | Baseline median (ms) | Indexed median (ms) | Baseline P95 (ms) | Indexed P95 (ms) |
|---:|---:|---:|---:|---:|
| 1,000 | 0.16190 | 0.07965 | 0.25390 | 0.12320 |
| 50,000 | 7.37280 | 0.05685 | 7.64480 | 0.07450 |

At both sizes `EXPLAIN QUERY PLAN` changed from `SCAN books` plus `USE TEMP B-TREE FOR ORDER BY` to `SCAN books USING INDEX books_recommendation_order`. The index contains only unfinished rows in recommendation order, so SQLite can stop after finding the three requested rows. The reduction was larger at 50,000 rows because the baseline needed to evaluate far more rows for the same small limit.

After enabling the index in the server, a [second run](evidence/recommendations-2026-12-07-confirmation.csv) reproduced the plan change. The 1,000-row median went from 0.21055 ms to 0.07820 ms and P95 from 0.28930 ms to 0.15490 ms. The 50,000-row median went from 7.26210 ms to 0.06070 ms and P95 from 7.55550 ms to 0.07140 ms.

These results represent a warmed loop on one Windows machine. The baseline ran first for each size, so cache state and JVM warm-up can affect the comparison. The benchmark covers one synthetic distribution and one limit. It does not measure HTTP latency, concurrent requests, disk growth, or index maintenance on writes. The index adds storage and write work when recommendation fields or completion status change. The test kept the result IDs and ordering identical for both plans.

See the [SQLite query planner guide](https://sqlite.org/queryplanner.html) and [SQLite partial index documentation](https://www.sqlite.org/partialindex.html) for the query-plan and index semantics.
