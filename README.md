# Reading List Service

The project provides a Kotlin REST service backed by SQLite and an HTTP command-line client. See the [backend runbook](docs/backend-runbook.md) for setup and integration, the [v1.0 contract](docs/api.md) for HTTP behavior, and the [CLI guide](docs/client.md) for client commands.

The [backend design and verification notes](docs/backend-report.md) summarize Member A's work. The [performance report](docs/performance.md) records the SQLite recommendation benchmark and links to its raw measurements.

## Team
- QiuYinuo: repository, build, CI/CD, integration and report coordination.
- rukasa060417 (A): server, SQLite, shared DTO draft, API and performance documentation.
- Gaoyuan109 (B): CLI, HTTP integration and error handling, client and integration tests.

## Fixed toolchain
JDK 17, Gradle 8.14 (committed checksum-pinned Wrapper), Kotlin 2.2.21, Ktor 3.3.1, SQLite JDBC 3.50.3.0, JUnit 5.13.4, detekt 1.23.8. Ktor 3.3.1 uses Kotlin 2.2.20 upstream; the team uses its 2.2.21 patch release. References: https://ktor.io/docs/releases.html and https://kotlinlang.org/docs/gradle-configure-project.html

Set `JAVA_HOME` to JDK 17 and run `./gradlew clean build`. Windows uses `gradlew.bat`. Module commands include `./gradlew :server:test`, `./gradlew :client:test`, `./gradlew :shared:test`, `./gradlew :server:run` and `./gradlew :client:run --args='help'`. The build runs Detekt, shared DTO tests, client HTTP tests, and server tests for the API and SQLite persistence.

## Working agreement
Read docs/api.md first. A drafts DTOs; B reviews before parallel implementation. Work on feature branches and open PRs, never push directly to main. A reviews B, B reviews QiuYinuo, QiuYinuo reviews A. Required CI must pass. Keep actual dated decisions and contributions in docs/development-log.md. No generated binaries, credentials or real databases in Git.

The final assessment release includes a tagged executable distribution, integration and performance evidence, and an English report in Markdown and PDF.

AI tools assisted with bootstrap configuration and documentation. Reused Gradle Wrapper originates from QiuYinuo/reading-list-ca1 v1.0.0.

## Team delivery links
- [Project board](https://github.com/users/QiuYinuo/projects/1)
- [Assigned work and acceptance criteria](https://github.com/QiuYinuo/reading-list-team/issues)
- [Coordinator checklist](docs/coordinator-checklist.md)

The board records planned owners while invitations are pending. Todo means work is not verified; In Progress does not mean completed.
