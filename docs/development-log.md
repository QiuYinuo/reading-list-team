# Development log

## 2026-12-14

Member A fetched `origin/main` at `1a54a35`, the merge of PR #10, and prepared the backend handoff on `docs/backend-handoff`. A full Temurin `17.0.21.1+2` JDK and the Gradle 8.14 Wrapper completed `gradlew.bat --no-daemon --offline clean build :server:installDist :client:installDist --console=plain` in 37 seconds. Detekt and all 31 tests passed, and both distributions were installed. Verified both Windows launchers and reran the three integration scenarios authored by B in PR #11 against the packaged client and server. Recomputed the tables from the existing 800 benchmark samples. Codex assisted with verification and documentation. See the [backend runbook](backend-runbook.md) and [English report notes](backend-report.md).

## 2026-12-07
Established separate CA2 repository, module boundaries and fixed build dependencies. Reused the verified Gradle8.14 wrapper from CA1. Business implementation remains assigned to the teammates; initial smoke testing only validates bootstrap wiring.

Created the linked Projects board and six delivery issues; recorded planned owners and pending invitations. Enabled main protection with verify and one approving review. Added a coordinator acceptance checklist and PR template. Final integration, publication and assessed results remain pending team implementation. AI assisted this setup and documentation.

Prepared a tag-triggered release workflow with a manual packaging-only mode, executable JAR manifests, distribution ZIPs and checksums. Local clean build and extracted-distribution java -jar startup succeeded for both scaffold modules. Publication is not yet exercised: no final tag was pushed. This work requires teammate review in PR #7.

Member B (Gaoyuan109) corrected PR #7's publish condition after review: publication now requires both a push event and a tag reference. Manual workflow_dispatch runs, including runs against an existing tag, remain packaging-only. Checked the event/ref cases and git diff --check; no tag or Release was created to test publication. Codex assisted with this fix.
Member A accepted the collaboration invitation, claimed issue #1, and checked the published v1.0 baseline against the backend brief and B's CLI issue. A drafted shared JSON DTOs and examples. PATCH uses a typed field state to carry omission and an explicit null separately. B's review and the coordinator's confirmation are pending. Codex assisted with the DTO code, tests, and documentation.

Ran `gradlew.bat --no-daemon clean build` with JDK 17 and the team's Gradle 8.14 Wrapper from a clean Windows source copy. All three modules built, Detekt passed, and all four shared contract tests passed. This run verified the shared models and build wiring.

Synced PR #7 with main after PR #8 merged (`30c9a23`). Resolved the development-log conflict by retaining both the coordinator's release records and A's shared-contract records; the tag-push-only publish condition remains in place. Codex assisted with this merge resolution.

Member B (Gaoyuan109) reviewed PR #8's JSON fields, CLI command mapping and PATCH omission/null/zero semantics, then accepted the repository collaboration invitation. Started `feature/client-cli` from the reviewed DTO draft (`a077f95`); coordinator confirmation and merge of PR #8 remain pending. Implemented all eleven client commands, configurable HTTP(S) server URL, shared DTO serialization, bounded timeouts, exit codes, stderr errors and explicit PATCH clear flags. No backend or database implementation was changed. Codex assisted with code, tests and documentation.

Client validation on Windows with JDK 17.0.20.1 and the committed Gradle 8.14 Wrapper: `gradlew.bat --gradle-user-home ../gradle-cache --no-daemon clean build :client:distZip :client:installDist` passed, including Detekt, 12 client tests and 4 shared tests. Local JVM proxy properties were supplied only for dependency downloads; no machine-specific proxy configuration was committed. Parser tests cover all command mappings and invalid input. HTTP tests use MockEngine plus a real temporary loopback JDK HTTP server with the production CIO client; they are not integration evidence for A's backend.

Extracted the client ZIP into a separate directory and ran its Windows launcher without Gradle: `help` exited 0 with empty stderr; `show 0` exited 2 with empty stdout; `--server http://127.0.0.1:1 list` exited 3 with empty stdout; an isolated local server that delayed its response triggered exit 3 with a timeout message after 10.47 seconds. These checks prove launcher/error/timeout behaviour, not real backend functionality. Full backend integration, persistence and business acceptance remain pending A's implementation.

PR #9 follow-up: synced latest main (`30c9a23`, which merges PR #8) into the client branch. Reproduced the help/value bug with failing regression checks, then changed help detection to inspect parsed options and made value options consume their next argument even when it starts with `--`. A real loopback HTTP test verifies that `add --title "--help" --author "Mira Reed" --pages 120` sends exactly one POST with those fields; standalone help stays offline, while `--help` in a numeric field produces invalid-input exit 2. Updated docs/client.md to record PR #8's merge and the argument semantics. Codex assisted with this correction and regression test.

After the fix, `gradlew.bat --gradle-user-home ../gradle-cache --offline --no-daemon clean build :client:distZip :client:installDist` passed with JDK 17: Detekt, 13 client tests and 4 shared tests passed. Re-extracted the ZIP and verified its Windows launcher also sends the literal `--help` title in POST, exits 0 for normal help, 2 for invalid input and 3 for network failure; the delayed local-server check timed out after 10.45 seconds. git diff --check passed. Backend integration remains pending.

### Member A backend

Started `feature/server-api` from main at `8c47a50` after the shared contract and CLI were merged. Adapted the local CA2 prototype to the team's Kotlin 2.2.21, Ktor 3.3.1 and SQLite JDBC 3.50.3.0. The service uses the agreed shared DTOs. SQLite transactions acquire the write lock before reading the current book during PATCH, so validation and the update use the same snapshot. The database assigns durable, non-reusable IDs. Codex assisted with the server code, tests, benchmark, and documentation.

Ran `gradlew.bat --offline --no-daemon clean build :server:benchmarkRecommendations :server:installDist :client:installDist` with JDK 17.0.21.1 and the team Wrapper. Detekt and 31 tests passed across server, client, and shared. Then started the installed server JAR with a temporary database and used the installed Windows CLI to add a book, update progress, restart the server, read the same book, search, get recommendations and statistics, delete the book, and add another book. The new ID was 2 after deleting ID 1.

The recommendation query used a table scan and a temporary sort before indexing. At 50,000 rows its median fell from 7.37280 ms to 0.05685 ms in the initial measurement and from 7.26210 ms to 0.06070 ms in the confirmation run. Both runs returned the same ordered IDs before and after indexing. Both raw datasets and the limits of the measurement are attached to the [performance report](performance.md).

## 2026-12-14

B implemented Issue #4 automation on A's real server baseline 8631b54 (PR #10). Separate server/client JVM processes use real HTTP and isolated SQLite. All eleven commands, full-record restart persistence, persisted deletion/non-reused IDs, atomic validation failures, omitted/null PATCH, invalid input, 404, empty 204 and unavailable service are asserted. A separate HTML gateway fixture covers non-JSON failures. Added :client:backendIntegrationTest, CI execution, report upload and docs/integration.md cleanup/operation instructions. Codex assisted.

Actual results: direct integration runner passed 3 scenarios in 25.910s; Gradle task passed in 29.252s and 27.107s on JDK 17.0.20.1 with Gradle 8.14. Compilation, Detekt and client/shared tests passed. Full clean build did not pass locally: 11 server tests reported AccessDeniedException during JUnit temporary-directory cleanup in the Windows sandbox; a local temp-path override did not resolve it. No assertions were skipped or backend source modified. Linux CI and teammate review remain required. No real database or generated binary is committed.

Synced main 1a54a35 after PR #10 merged. Added integration execution to release packaging as well as CI, with always-uploaded reports. Added per-scenario backend logs and exact CLI JSONL transcripts; the final real integration task passed in 26.732s. Saved the actual report output and an explicitly captioned browser screenshot under docs/evidence/integration-2026-12-14. GitHub authentication has expired, so remote submission/CI remain pending login.

## Coordinator finalization, 2026-12-14

Reviewed and merged backend handoff #12 and real integration #11 after independent macOS validation. The clean build, 31 project tests, Detekt and three integration scenarios passed with explicit python3 selection. Prepared project version 1.0.0 and an English Markdown/PDF review report. Final release publication is pending independent review of this preparation; downloaded-release acceptance is not yet claimed. Member identities confirmed by the coordinator: XiaMingke / 202583930024 and Gaoyuan / 202583930003. Codex assisted with review, execution and report preparation.
