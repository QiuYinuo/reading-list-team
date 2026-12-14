# Actual backend integration — Issue #4

The suite starts A's actual Netty server as a separate JVM with an isolated SQLite file and invokes the installed client JAR in a new process for each command. The branch was synchronized with main `1a54a35`, which merges PR #10 (A's service at `8631b54`); PR #9 is also merged. The integration PR targets main.

## Reproduce

Requirements: JDK 17, Python 3.10+ (standard library only), committed Gradle 8.14 Wrapper. Kotlin 2.2.21 and Ktor 3.3.1 remain unchanged.

```sh
./gradlew clean build :client:backendIntegrationTest -PintegrationPython=python3
```

Windows uses `gradlew.bat`. To select Python explicitly:

```powershell
.\gradlew.bat clean build :client:backendIntegrationTest '-PintegrationPython=C:/path/to/python.exe'
```

The task depends on both installDist tasks and runs `scripts/integration_test.py`. Report: `client/build/reports/backend-integration/results.txt`. Each scenario also saves server.log and commands.jsonl with exact CLI arguments, output and exit status. CI and release packaging install Python 3.12, execute this task after the normal build, and upload reports even on failure. A failing integration task blocks release publication. Outside CI, explicitly request this separate task. No tag or final Release was created.

## Automated operations

Each scenario creates a fresh temporary directory and ephemeral loopback port. READING_LIST_HOST is 127.0.0.1; READING_LIST_PORT and READING_LIST_DB identify the test port/database. Readiness requires a real successful /health response. Startup, requests, CLI process execution and shutdown have finite deadlines. Both JVMs use explicit UTF-8; subprocesses omit machine-specific JVM option environment variables.

| Scenario | Assertions |
|---|---|
| All commands | help/add --help stay local; add creates literal --help and Unicode titles; list/show return exact DTOs; edit updates fields; progress checks unread/reading/finished; rate sets/clears; search checks special characters and author/status; next checks priority, limit and finished exclusion; stats checks exact totals; remove succeeds |
| Restart | Stop original server and launch a new JVM against the same SQLite path; compare full records including progress/planned/rating. After deletion, restart again and verify empty list and non-reused IDs |
| Atomic validation | A CLI PATCH changing title and invalid pages returns 400/exit 2 without partial changes; omitted fields stay unchanged and explicit null clears optional values |
| Invalid requests | Real backend rejects malformed JSON, unknown/id/status updates, forbidden null, invalid date/rating/read; record remains unchanged; empty PATCH is a no-op |
| 404/input/204 | Missing show and repeated removal exit 2; bad CLI arguments exit 2; raw DELETE verifies empty 204 and client deletion proves safe handling |
| Unavailable | Stop actual backend; list exits 3 with readable stderr, empty stdout and no stack trace; help still works |
| Non-JSON | A separate HTML 502 gateway fixture verifies safe generic error/exit 3. This is explicitly a gateway fixture because the actual backend produces JSON errors |

Cleanup stops and waits for the server (kills only after its shutdown deadline), closes its log, then deletes the temporary directory and SQLite files. The gateway server shuts down and joins its thread. Early backend termination includes its log in the failure. No real database, token or generated binary is committed. Tests communicate with the database exclusively through the real backend HTTP API.

## Actual local results (2026-12-14)

Direct runner: 3 scenarios passed in 25.910s. Gradle task: 3 scenarios passed in 29.252s and final rerun 27.107s. This proves actual client/backend HTTP and SQLite restart behaviour, unlike MockEngine or the earlier loopback route fixture.

An initial Unicode check exposed Windows output encoding mismatch; explicit JVM UTF-8 corrected the runner. Full-build attempts failed during JUnit temporary-directory cleanup in the local sandbox (AccessDeniedException, 11 of A's 14 server tests reported failures). A local, uncommitted Gradle init script redirecting java.io.tmpdir did not resolve that cleanup restriction. The full build is therefore NOT recorded as passing. Client/shared tests, compilation and Detekt passed, and the real-process integration task passed. Backend source and assertions were not altered or skipped; ordinary Linux CI still needs to verify the full build.

This is functional evidence, not a load or arbitrary-concurrency claim. A's performance measurements remain separate. Codex assisted with automation and this operation record.

## Report evidence

![Actual local integration run](evidence/integration-2026-12-14/run.png)

Figure 1. Browser capture of the actual saved runner output on 2026-12-14: all three real-process integration scenarios passed in 26.732 seconds against main baseline 1a54a35. The page reproduces results.txt verbatim; it is not a terminal screenshot. Full-build limitations are shown separately. Adjacent commands.jsonl files retain each real CLI invocation, exit code, stdout and stderr; server.log files retain the corresponding real backend output. Temporary databases were cleaned up.

## Coordinator verification on macOS, 2026-12-14

After synchronization with the backend handoff, JDK 17.0.17 and Gradle 8.14 completed clean build and backendIntegrationTest with -PintegrationPython=python3. All 31 project tests and Detekt passed; three real-process scenarios passed in 17.051 seconds. The first attempt could not find the command python; selecting python3 resolved interpreter discovery. The earlier Windows sandbox failure remains an actual historical result. Linux CI passed for the original PR head; current merge checks are verified separately.
