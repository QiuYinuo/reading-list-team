# Development log

## 2026-12-07
Established separate CA2 repository, module boundaries and fixed build dependencies. Reused the verified Gradle8.14 wrapper from CA1. Business implementation remains assigned to the teammates; initial smoke testing only validates bootstrap wiring.

Member A accepted the collaboration invitation, claimed issue #1, and checked the published v1.0 baseline against the backend brief and B's CLI issue. A drafted shared JSON DTOs and examples. PATCH uses a typed field state to carry omission and an explicit null separately. B's review and the coordinator's confirmation are pending. Codex assisted with the DTO code, tests, and documentation.

Ran `gradlew.bat --no-daemon clean build` with JDK 17 and the team's Gradle 8.14 Wrapper from a clean Windows source copy. All three modules built, Detekt passed, and all four shared contract tests passed. This run verified the shared models and build wiring.

Member B (Gaoyuan109) reviewed PR #8's JSON fields, CLI command mapping and PATCH omission/null/zero semantics, then accepted the repository collaboration invitation. Started `feature/client-cli` from the reviewed DTO draft (`a077f95`); coordinator confirmation and merge of PR #8 remain pending. Implemented all eleven client commands, configurable HTTP(S) server URL, shared DTO serialization, bounded timeouts, exit codes, stderr errors and explicit PATCH clear flags. No backend or database implementation was changed. Codex assisted with code, tests and documentation.

Client validation on Windows with JDK 17.0.20.1 and the committed Gradle 8.14 Wrapper: `gradlew.bat --gradle-user-home ../gradle-cache --no-daemon clean build :client:distZip :client:installDist` passed, including Detekt, 12 client tests and 4 shared tests. Local JVM proxy properties were supplied only for dependency downloads; no machine-specific proxy configuration was committed. Parser tests cover all command mappings and invalid input. HTTP tests use MockEngine plus a real temporary loopback JDK HTTP server with the production CIO client; they are not integration evidence for A's backend.

Extracted the client ZIP into a separate directory and ran its Windows launcher without Gradle: `help` exited 0 with empty stderr; `show 0` exited 2 with empty stdout; `--server http://127.0.0.1:1 list` exited 3 with empty stdout; an isolated local server that delayed its response triggered exit 3 with a timeout message after 10.47 seconds. These checks prove launcher/error/timeout behaviour, not real backend functionality. Full backend integration, persistence and business acceptance remain pending A's implementation.
