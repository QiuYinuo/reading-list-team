# Contract v1.0 — team baseline
The shared DTOs and examples were reviewed in [PR #8](https://github.com/QiuYinuo/reading-list-team/pull/8). Preserve this baseline unless a reviewed PR updates both the documentation and tests.

Default server port 8000. CLI configurable --server URL default http://localhost:8000. DTO module shared must not depend on server or database.

| Method/path | Success |
|---|---|
| GET /health | 200 {"status":"ok"} |
| POST /books | title,author,pages;201 full Book, defaults below |
| GET /books | optional q(title/author),status;200 Book array, empty [] |
| GET /books/{id} | 200 Book;404 absent |
| PATCH /books/{id} | 200 updated Book;404 absent |
| DELETE /books/{id} | 204 no body;404 absent |
| GET /recommendations?limit=3 | 200 unfinished Book array;default limit 1, positive integer |
| GET /statistics | 200 integers books,finished,readPages,totalPages |

Book: positive server-assigned id (never reused), nonblank title/author, positive pages, read default 0 in 0..pages, priority default 3 in 1..5, planned valid YYYY-MM-DD or null, rating 1..5 or null, derived status unread/reading/finished. read = 0 is unread, read=pages finished, otherwise reading.

PATCH accepts title,author,pages,read,priority,planned,rating. Omitted means unchanged; explicit null only clears planned/rating. Unknown fields, null for other fields or id/status updates return 400. Validate before atomic update. Recommendation: priority descending, planned date ascending, undated last, ID ascending; exclude finished.

Error JSON {"code":"VALIDATION_ERROR","message":"Read pages must not exceed total pages."}; malformed input 400, missing 404, internal 500 without stack traces. Client handles non-JSON errors and 204 safely. CLI exits 0 success, 2 invalid input/business error, 3 network/timeout/server failure; errors stderr,results stdout; help independent of server.

## Run the backend

Set `JAVA_HOME` to JDK 17 and run `./gradlew :server:run` from the repository root. On Windows PowerShell use `.\gradlew.bat :server:run`.

| Environment variable | Default | Purpose |
|---|---|---|
| `READING_LIST_PORT` | `8000` | HTTP port, from 1 through 65535 |
| `READING_LIST_HOST` | `0.0.0.0` | HTTP bind address. Use `127.0.0.1` for loopback only. |
| `READING_LIST_DB` | `data/reading-list.db` | SQLite file, relative to the working directory or an absolute path |

The server creates the database directory and initializes its schema on startup. Keep the same database path across restarts to retain books. Deleting a book does not make its ID available again.

```sh
curl -fsS http://127.0.0.1:8000/health
curl -fsS -H 'Content-Type: application/json' -d '{"title":"Moon Archive","author":"River Quill","pages":120}' http://127.0.0.1:8000/books
curl -fsS 'http://127.0.0.1:8000/books?q=archive&status=unread'
```

For `GET /books`, `q` is a literal, case-insensitive substring and `status` can be `unread`, `reading` or `finished`. Both predicates apply when supplied together. The list is ordered by ID. Omit `q` to list without a keyword. Blank `q`, duplicate query parameters, unknown query parameters and invalid status values return `400`.

| HTTP status | JSON `code` | Examples |
|---|---|---|
| `400` | `VALIDATION_ERROR` | Invalid ID or limit, invalid JSON, unsupported field, invalid calendar date, or progress outside the merged book's total pages |
| `404` | `NOT_FOUND` | Unknown book ID or route |
| `500` | `INTERNAL_ERROR` | Unexpected server or storage failure. Details go to the server log. |

An ID must be positive and fit a signed 64-bit integer. Page counts and the recommendation limit must fit a signed 32-bit integer. JSON integer fields use number tokens, and `planned` uses a calendar date in `YYYY-MM-DD` form. PATCH reads the current book within a SQLite write transaction, validates the fully merged fields, and writes the result atomically.

Run `./gradlew :server:test` for server tests, or `./gradlew :server:test --tests '*ApiContractTest'` for the live HTTP contract tests. They bind an ephemeral loopback port and use temporary SQLite databases.

Ktor StatusPages formats validation, missing-record and unexpected errors. SQLite uses parameterized queries and `INTEGER PRIMARY KEY AUTOINCREMENT` to preserve server-assigned IDs. The service stores original book text alongside lowercase search keys and derives reading status from progress. [Ktor StatusPages reference](https://ktor.io/docs/server-status-pages.html) · [SQLite AUTOINCREMENT reference](https://www.sqlite.org/autoinc.html)

## Shared DTO usage

The `team.reading` package in `shared/` defines the v1.0 request and response models. `Book.id` and the statistics counters use Kotlin `Long` and are encoded as JSON integers. Page counts, priority, and rating use `Int`. `Book.planned` and `Book.rating` are present with JSON `null` when they have no value.

The module pins `kotlinx-serialization-json` to 1.9.0 and uses the serialization plugin matching Kotlin 2.2.21. [Kotlin serialization documentation](https://kotlinlang.org/docs/serialization.html)

Send POST and PATCH bodies as `application/json`. The examples use fictional book records.

`POST /books` request:

```json
{"title":"Moon Archive","author":"River Quill","pages":120}
```

`201 Created` response:

```json
{"id":1,"title":"Moon Archive","author":"River Quill","pages":120,"read":0,"priority":3,"planned":null,"rating":null,"status":"unread"}
```

`PATCH /books/1` request to set progress and clear the planned date. The omitted rating keeps its current value.

```json
{"read":30,"planned":null}
```

Build that body with `BookPatch(read = PatchField.SetTo(30), planned = PatchField.SetTo(null)).toJson()`. A default `BookPatch()` serializes to `{}`. An empty PATCH keeps every field unchanged. The response still includes the full updated `Book`.

`GET /statistics` returns four integer counters, including zero counters for an empty list.

```json
{"books":1,"finished":0,"readPages":30,"totalPages":120}
```

## Client command mapping for review

| CLI command | HTTP call |
|---|---|
| `add` | `POST /books` |
| `list` | `GET /books`, with optional `status` |
| `show` | `GET /books/{id}` |
| `edit` | `PATCH /books/{id}`, sending the fields supplied by the caller |
| `progress` | `PATCH /books/{id}`, setting `read` |
| `rate` | `PATCH /books/{id}`, setting or clearing `rating` |
| `remove` | `DELETE /books/{id}`, expecting `204` |
| `search` | `GET /books`, sending `q` and optional `status` |
| `next` | `GET /recommendations`, with optional `limit` |
| `stats` | `GET /statistics` |
| `help` | Displays local help |
