# Client CLI (API v1.0)

The client uses the shared DTOs and talks to the server over HTTP only. It does not open a database. It requires JDK 17 and the repository's Gradle 8.14 Wrapper; Kotlin 2.2.21 and Ktor 3.3.1 remain pinned by the build.

## Build and run

From the repository root:

```sh
./gradlew clean build
./gradlew :client:run --args='help'
./gradlew :client:installDist
client/build/install/client/bin/client --server http://localhost:8000 list
```

On Windows use `gradlew.bat` and `client\build\install\client\bin\client.bat`. For example:

```powershell
.\gradlew.bat :client:installDist
& .\client\build\install\client\bin\client.bat add --title "Paper Tides" --author "Mira Reed" --pages 80
```

Use the installed launcher when checking the program's exit code; Gradle reports its own nonzero build exit code when a child application fails. Keep the generated distribution together, including all dependency JARs. `:client:distZip` produces the corresponding distribution ZIP.

## Commands

`--server URL` can appear before or after the command. It defaults to `http://localhost:8000`, accepts HTTP(S), and may include an API path prefix. Credentials, query strings and fragments are rejected. Option values are separate arguments (`--pages 80`, not `--pages=80`); quote text containing spaces. Duplicate/unknown options and extra positional arguments are rejected. Book IDs are positive 64-bit integers.

An option that takes a value consumes the next argument even when that value starts with `--`. For example, `add --title "--help" --author "Mira Reed" --pages 120` sends POST /books with the literal title `--help`. Only a `--help` argument parsed as an option (such as `add --help`) displays local help; a field value does not trigger it. The `help` command also remains offline.

| Command | Example | HTTP operation |
|---|---|---|
| add | `add --title "Paper Tides" --author "Mira Reed" --pages 80` | POST /books; 201 Book |
| list | `list --status reading` | GET /books; 200 Book array |
| show | `show 1` | GET /books/1; 200 Book |
| edit | `edit 1 --priority 5 --planned 2028-02-29` | PATCH /books/1; 200 Book |
| remove | `remove 1` | DELETE /books/1; 204 without a body |
| progress | `progress 1 --read 30` | PATCH /books/1; absolute read count |
| rate | `rate 1 --rating 4` | PATCH /books/1; rating 1..5 |
| search | `search --query "Mira & Sea" --status unread` | GET /books with encoded q/status |
| next | `next --limit 3` | GET /recommendations; positive limit, server default 1 |
| stats | `stats` | GET /statistics; four Long counters |
| help | `help` or `--help` | Local help; no client or connection created |

`list` and `search` optionally filter by `unread`, `reading` or `finished`. Search requires nonblank `--query`. Responses are readable JSON using shared DTO field names; empty lists print `[]`. Deletion prints `Book removed.`. Results go to stdout and errors to stderr.

## PATCH semantics and validation

`edit ID` accepts `--title`, `--author`, `--pages`, `--read`, `--priority`, `--planned`, `--rating`, `--clear-planned` and `--clear-rating`. At least one change is required. The client constructs `BookPatch` and calls `toJson()`:

- Unspecified fields are omitted, so existing values stay unchanged.
- `--read 0` sends a numeric zero, not omission. Progress is an absolute count, not an increment.
- `--clear-planned` and `--clear-rating` send explicit JSON null. `rate ID --clear-rating` also clears a rating.
- A field's set and clear options cannot be used together. Literal `null` is not a replacement for a clear flag.
- IDs and derived status cannot be edited.

The CLI validates positive pages, nonnegative read, priority/rating 1..5, nonblank title/author, and real calendar dates in YYYY-MM-DD. The server remains authoritative for merged-state validation (for example, read must not exceed the existing total pages) and must reject an invalid PATCH atomically. The client does not perform a read-before-write that could overwrite a concurrent update.

## Failure handling

| Exit | Meaning |
|---|---|
| 0 | Success, including offline help and empty lists |
| 2 | Invalid CLI input or HTTP 4xx business/input failure (except 429) |
| 3 | Connection/DNS failure, timeout, HTTP 429/5xx/redirect, unexpected success status, or invalid success payload |

The CIO client has a 3-second connection timeout and 10-second request/socket timeouts. Redirects are not followed and mutations are not automatically retried. JSON errors show HTTP status, code and message; non-JSON errors show a generic status-based message without parsing them as successful DTOs. Error text is bounded and control characters are removed. DELETE 204 is handled before any JSON decoding.

## Verification and integration boundary

```sh
./gradlew :client:test
./gradlew clean build :client:distZip
```

`CliParserTest` checks command mapping, PATCH omission/null/zero, IDs, dates, flags, server options and invalid input without networking. `ReadingClientTest` uses Ktor MockEngine to check shared DTO decoding, statuses, empty/non-JSON responses and injected connection/timeout failures. `LoopbackHttpTest` uses the production CIO client against a temporary local JDK HTTP server to verify encoded Unicode/special-character queries, HTTP methods, JSON content types/bodies and a real bodyless 204.

`HelpArgumentRegressionTest` verifies with a real loopback HTTP server that a title of `--help` sends exactly one POST containing that title, author and pages. Offline help variants and a numeric field containing `--help` are also covered, so field values cannot silently select help.

The shared DTO contract in [PR #8](https://github.com/QiuYinuo/reading-list-team/pull/8) was merged at `30c9a23`. A separate packaged smoke test used this CLI against the actual Ktor server and a temporary SQLite database. It checked `add`, `progress`, `show` after a server restart, `search`, `next`, `stats`, `remove`, and ID non-reuse. The [development log](development-log.md) records the run. Server business and error scenarios are covered by the tests described in [the API documentation](api.md).

Codex assisted with the implementation, tests and documentation. Actual validation results are recorded in the development log and PR.

Issue #4 adds repeatable real backend integration for all commands, SQLite restart persistence and error scenarios through `:client:backendIntegrationTest`. See [operations, cleanup and actual evidence](integration.md). This runs A's PR #10 service, not MockEngine.
