# Backend design and verification notes

## Module responsibilities

`shared` defines the v1.0 Kotlin DTOs, JSON wire values, and typed PATCH field states. `server` hosts the Ktor/Netty API and owns validation, transaction boundaries, and database access. `client` sends HTTP requests using the shared models. The API covers health, book CRUD, literal title/author search with a status filter, recommendations, and statistics. [API contract](api.md) · [Backend implementation PR #10](https://github.com/QiuYinuo/reading-list-team/pull/10)

## SQLite and queries

The server opens a file-backed SQLite database through JDBC and creates the table and recommendation index on startup if they are missing. Each operation opens and closes a connection. The database configures a five-second busy timeout and uses `IMMEDIATE` transactions for writes. SQL parameters carry user-provided values.

| Columns | Role |
| --- | --- |
| `id` | `INTEGER PRIMARY KEY AUTOINCREMENT`. SQLite retains the sequence in the database file so committed IDs stay unique across deletion and restart. The API represents the ID as a positive Kotlin `Long`. |
| `title`, `author`, `title_key`, `author_key` | Original title and author text plus lowercase keys for literal substring matching. |
| `pages`, `read`, `priority` | Integers with database checks for positive pages, `0 <= read <= pages`, and priority from 1 through 5. New books start at `read = 0` and `priority = 3`. |
| `planned`, `rating` | Nullable ISO calendar date text and nullable integer rating from 1 through 5. |

The server derives `unread`, `reading`, or `finished` from `read` and `pages`. It computes statistics with SQL aggregates returned as 64-bit counts. Recommendations select rows with `read < pages`, sort by descending priority, ascending planned date with missing dates last within each priority, then ascending ID, and apply the requested limit. The partial expression index stores unfinished rows in that order. [Schema](../server/src/main/kotlin/team/reading/server/Database.kt) · [Queries](../server/src/main/kotlin/team/reading/server/BookQueries.kt)

## Validation and error handling

The route and JSON parsers enforce allowed query parameters, positive integer identifiers and limits, recognized field names, JSON value types, and creation fields. Book rules trim title and author, reject blank values, enforce page counts and scores, and parse planned dates as real `YYYY-MM-DD` calendar dates.

PATCH distinguishes omitted fields from explicit values, including numeric zero and the `null` allowed for `planned` and `rating`. The repository acquires the SQLite write lock before loading the current row, applies the patch in memory, validates the complete candidate, and updates the row within that transaction. On failure it rolls back. For example, reducing `pages` below the current `read` rejects the request and preserves the title and all other fields in the row. [Validation rules](../server/src/main/kotlin/team/reading/server/BookRules.kt) · [Repository](../server/src/main/kotlin/team/reading/server/SqliteBooks.kt)

Ktor StatusPages returns JSON with `code` and `message`. Validation failures return `400 VALIDATION_ERROR`, missing books or routes return `404 NOT_FOUND`, and unexpected request or storage failures return `500 INTERNAL_ERROR` with a generic client message. The server logs internal exception details. Successful DELETE returns `204` with an empty body. [Error mapping](../server/src/main/kotlin/team/reading/server/Main.kt)

## Test coverage

| Scope | Automated evidence |
| --- | --- |
| Server validation | `BookRulesTest` covers creation, whole-record PATCH validation, and invalid values and dates. |
| SQLite repository | `SqliteBooksTest` covers reopening, persistence, ID non-reuse, atomic rejection, concurrent patches to separate fields, literal search and filtering, recommendation ties, and empty aggregates. |
| Live server HTTP | `ApiContractTest` starts Ktor on an ephemeral loopback port with a temporary SQLite file and covers the book lifecycle across restart, PATCH omission/clearing, malformed requests, `400` and `404`, and a generic `500` after an injected database failure. |
| Shared and client | Shared tests check wire serialization and PATCH representations. Client tests cover command mapping, error and timeout handling, and real loopback requests to a test HTTP server. Member B owns the production CLI-to-production server automation in [PR #11](https://github.com/QiuYinuo/reading-list-team/pull/11). |

### December 14 handoff verification

The fetched `origin/main` was `1a54a353a5e0ebea6aff0eaaf479b6e38ae8808f`, the merge of PR #10. Its [Team CI run](https://github.com/QiuYinuo/reading-list-team/actions/runs/49227832630) passed on Linux. The local Windows 11 x64 run used Temurin `17.0.21.1+2` and the Gradle 8.14 Wrapper with cached dependencies.

```powershell
.\gradlew.bat --no-daemon --offline clean build :server:installDist :client:installDist --console=plain
```

The command exited `0` with `BUILD SUCCESSFUL in 37s`. Detekt passed for all three modules. The JUnit reports record 14 server, 13 client, and 4 shared tests, with zero failures, errors, or skipped tests. Both installation tasks succeeded. The first local attempt failed toolchain discovery because the cached Java 17 installation lacked `javac`. The successful run used the full JDK and an unsandboxed shell.

The installed Windows launchers returned `200` from `/health` and zero counters from `stats` against a fresh SQLite file at a configured absolute path. Member A also ran B's unmodified test cases from PR #11 at `32d711f` against the two distributions built from `1a54a35`, setting the runner's artifact root to the local checkout. All three scenarios passed in `36.901s`. They cover all CLI commands, merged-state PATCH rejection, omitted and cleared fields, restart and deletion persistence, increasing IDs, malformed requests, and unavailable service. The non-JSON error scenario uses a separate gateway fixture. The server suite covered recommendation tie breakers and an injected `500`. Team acceptance of B's automation is tracked in [issue #4](https://github.com/QiuYinuo/reading-list-team/issues/4).

### Contributions and AI assistance

Member A (`rukasa060417`) delivered the server, SQLite storage, backend tests and benchmark evidence in PR #10. This handoff adds operating instructions, checks the merged backend against the installed client, and recomputes the archived benchmark summaries. Member B (`Gaoyuan109`) authored the cross-process integration automation. Codex assisted with source review, command execution, benchmark data checks, and drafting and editing the handoff. The original implementation's AI assistance is recorded in the development log and PR #10.

## Recommendation query experiment

The December 7 experiment used Windows 11 x64, Microsoft OpenJDK 17.0.21.1, Gradle 8.14 and SQLite JDBC 3.50.3.0. It seeded fresh file-backed databases with 1,000 and 50,000 fictionally generated books. Every fourth book was finished, priorities cycled from 1 to 5, and every tenth book lacked a planned date. The other planned dates cycled across 180 days. The harness used the same connection, rows, SQL and `limit=3` in each comparison. It ran the baseline first, created the same partial index used in production, and confirmed that both plans returned the same ordered IDs. Each dataset and variant had 40 warm-up calls and 100 timed calls.

| Run | Books | Baseline median / P95 (ms) | Indexed median / P95 (ms) |
| --- | ---: | ---: | ---: |
| Initial | 1,000 | 0.16190 / 0.25390 | 0.07965 / 0.12320 |
| Initial | 50,000 | 7.37280 / 7.64480 | 0.05685 / 0.07450 |
| Confirmation | 1,000 | 0.21055 / 0.28930 | 0.07820 / 0.15490 |
| Confirmation | 50,000 | 7.26210 / 7.55550 | 0.06070 / 0.07140 |

Both `EXPLAIN QUERY PLAN` comparisons replaced the table scan and temporary sort with a scan of the partial index. SQLite can read the first three matching entries in order. The timings cover statement preparation, query execution and mapping rows to `Book`. HTTP handling, JSON serialization, connection setup, database seeding and index creation are outside that measurement. The experiment used one machine, a warm single-client loop, one synthetic data distribution and one limit. Fixed baseline-first ordering leaves a potential cache or JVM warm-up effect. Index storage, write overhead, and concurrent service latency are unmeasured. The December 14 handoff recomputed the median and nearest-rank P95 from all 800 archived samples. [Experiment and reproducible task](performance.md) · [Initial CSV](evidence/recommendations-2026-12-07.csv) · [Confirmation CSV](evidence/recommendations-2026-12-07-confirmation.csv)
