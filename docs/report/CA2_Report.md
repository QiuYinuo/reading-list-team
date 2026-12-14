# Reading List Service: Team Toolchain and Delivery

Software Development Tools | CA2 | NUIST-SETU Joint Programme

Coordinator: QiuYinuo, Student ID 202583930015. Backend member: rukasa060417. Client member: Gaoyuan109. The latter two members' registered names and student IDs must be supplied before submission.

Report date: 14 December 2026. Review edition: software verification is complete for the integrated branch; final release publication and downloaded-release acceptance are pending. This edition is not a claim that a final release exists.

Repository: https://github.com/QiuYinuo/reading-list-team

Project board: https://github.com/users/QiuYinuo/projects/1

Intended final tag: v1.0.0. Planned release URL: https://github.com/QiuYinuo/reading-list-team/releases/tag/v1.0.0 (not yet published at the time of this edition).

## 1. Purpose and architecture

Our team developed a reading-list application as a Kotlin REST service and a separate HTTP command-line client. The assessment focuses on a shared engineering process: a reproducible build, reviewed changes, automated quality gates, persistent data, measurable performance and a versioned artifact. The small domain makes incorrect behavior observable without hiding tooling decisions behind a large user interface.

The Gradle project has three modules. Shared contains serialized domain objects and explicit PATCH field states. Server provides the Ktor/Netty HTTP application, validation and SQLite repository. Client parses commands and consumes the API using Ktor CIO. The client does not access SQLite directly. This boundary allows service restarts, network failures and invalid responses to be tested independently from command parsing.

A book has a server-assigned identifier, title, author, total and read pages, priority, optional planned date and optional rating. Reading status is derived from progress instead of stored redundantly. Recommendations exclude finished books and sort by descending priority, ascending planned date with undated entries last within a priority, and finally ascending identifier. Statistics aggregate counts and page totals as 64-bit values.

## 2. Design decisions and correctness

SQLite provides file-backed persistence without requiring another database service for a small laboratory deployment. AUTOINCREMENT prevents reuse of committed identifiers after deletion. SQL values are bound parameters. The schema checks valid page counts and score ranges, while application validation handles nonblank text, real dates, JSON types and allowed fields.

PATCH is deliberately different from replacing an entire record. An omitted field means unchanged, whereas an explicit null clears only planned or rating. Shared PatchField types preserve this distinction on the client. The server rejects updates to identifier or derived status. It loads the current row, constructs the candidate, validates the whole result and writes inside one immediate SQLite transaction. Reducing total pages below existing progress therefore fails without partially changing another field.

The documented API includes health, creation, list/search/filter, single-book retrieval, modification, deletion, recommendations and statistics. Errors use code and message fields. Invalid input returns 400, absent resources return 404 and unexpected failures return a generic 500 response without internal stack traces. DELETE returns an empty 204 response. The client reports errors on stderr and separates success, input/business failure and connection/server failure with exit codes 0, 2 and 3. Bounded timeouts prevent indefinite waits.

## 3. Toolchain and delivery decisions

The project uses JDK 17, Gradle Wrapper 8.14, Kotlin 2.2.21, Ktor 3.3.1, SQLite JDBC 3.50.3.0, JUnit 5.13.4 and Detekt 1.23.8. Committing the Wrapper and pinning dependency versions makes build instructions concrete. Three modules keep model sharing explicit while allowing separate server and client distributions.

GitHub Actions runs build, tests and static analysis on pushes and pull requests. The integration addition also runs the real backend/client suite and retains reports. Main requires the verify check, an approving review and resolved conversations; these settings include administrators. Synchronization commits may dismiss old approval, requiring review of the new head rather than relying on a stale decision.

The release workflow packages both applications as ZIP distributions containing executable JARs and their runtime dependencies, and generates SHA-256 checksums. Dependency JARs must remain beside the application JAR. A publish job runs only for tag push events after verification succeeds. Manual workflow_dispatch runs are packaging-only, including when invoked against a tag. Release notes are generated from change history. The workflow checks that a tagged commit belongs to main history. The final tag must be applied only after review of the version preparation change.

## 4. Verification and troubleshooting

Independent coordinator verification on macOS used JDK 17.0.17 and the committed Wrapper. The integrated branch completed clean build and client:backendIntegrationTest, including Detekt, 31 project tests and three real-process scenarios. The 31 tests comprise 14 server, 13 client and four shared tests. The three additional integration scenarios passed in 17.051 seconds. These are scenario counts, not a code-coverage percentage.

Server tests exercise validation, persistence after reopening, concurrent changes to separate fields, recommendation ties, empty aggregates, API error mapping and injected database failure. The shared tests check serialized names, status values and omitted/null semantics. Client tests include parsing, HTTP response handling and a real loopback regression for a title containing --help.

The integration runner starts the production Netty service with an isolated temporary SQLite file and invokes the installed client in separate JVM processes. It verifies all commands, special-character search, atomic rejection, clearing optional fields, restart persistence, deletion persistence and identifier non-reuse. It stops the actual service to test unavailable-server behavior. A separate HTML gateway fixture exercises non-JSON errors; it is explicitly not presented as the production backend. Health polling, deadlines and cleanup reduce flaky startup timing and leaked processes.

A review caught a real CLI defect: add --title "--help" previously printed help and returned success without sending POST. B changed help detection to use parsed options and added a request-level regression. Another review corrected the release publish guard so a manual run on a tag could not publish inadvertently.

B recorded an initial Windows sandbox cleanup failure affecting server tests rather than reporting a false pass. A subsequently verified the integrated suite from a fresh Windows checkout, and Linux CI passed. On the coordinator's Mac, the default python command was absent; selecting -PintegrationPython=python3 resolved interpreter discovery. These environment observations remain distinct from application assertion failures.

## 5. Performance experiment

A measured recommendation SQL with 1,000 and 50,000 synthetic books, 40 warm-up calls and 100 samples per variant. The same rows, connection, query and limit of three were used before and after adding a partial expression index over unfinished books in recommendation order. Ordered result identifiers were checked for equality.

For 50,000 rows, the initial Windows median fell from 7.37280 ms to 0.05685 ms and P95 from 7.64480 ms to 0.07450 ms. A confirmation run measured medians of 7.26210 ms and 0.06070 ms. The repository retains 800 samples across the two runs and dataset sizes. EXPLAIN QUERY PLAN changed from a table scan plus temporary sort to an ordered index scan.

The coordinator independently reproduced the direction of the improvement on macOS: the 50,000-row median changed from approximately 2.957 ms to 0.023 ms. Different machine timings are not interchangeable. The measurement includes statement preparation, SQL execution and row mapping, but excludes HTTP, connection creation, index creation and seeding. Fixed baseline-first order, one synthetic distribution and a warm single-client loop limit generalization. Index storage and write costs remain unmeasured. This is evidence for one query optimization, not a claim of equivalent end-to-end service speedup.

## 6. Team process and contributions

QiuYinuo coordinated repository setup, the task board, protected-main policy, pinned build configuration, CI and release preparation. Coordinator work also included independent reviews, local verification, conflict resolution retaining both contributors' records, and assembling this report. PR #7 contains delivery preparation; later finalization changes require another member's review.

rukasa060417 delivered the shared contract in PR #8 and backend, SQLite tests and performance evidence in PR #10. PR #12 adds operating instructions and backend report notes. A reviewed the client correction and B's real-process suite. Registered name and student ID are still required for the final contribution statement.

Gaoyuan109 delivered the client in PR #9, corrected the help/value defect, and provided real integration automation and evidence in PR #11. B reviewed the shared contract and coordinator release configuration. Registered name and student ID are still required for the final contribution statement.

The repository records real work on December 7 and December 14 rather than inventing earlier weekly meetings. The brief requests weekly project records; the available evidence should not be represented as a full semester of weekly activity. Codex assisted all three workstreams with implementation, tests, review, execution and documentation. Contributions above describe responsibility supported by PR records, not claims that all source was written without assistance. Each student must understand and explain the submitted work during the live assessment.

## 7. Release acceptance and demonstration

The final release remains gated on review of version 1.0.0 preparation. After merge, the coordinator must tag reviewed main, wait for the tag workflow, download both published distributions, verify SHA256SUMS.txt and run the real-system scenarios against the downloaded files. The final report must then record the actual release URL, commit and run. Local build success alone cannot replace that acceptance.

The demonstration should show a clean build, tests and Detekt; start the service; create and update a book through the client; restart the service and retrieve the record; then demonstrate a reviewed small change reaching green CI and a versioned artifact. This document is a rehearsal plan, not evidence that the assessed live demonstration or question session has already occurred.

## 8. Conclusion and references

The team moved from separate command and service components to a reproducible, reviewed delivery workflow. Shared models reduced protocol drift, transaction-level validation protected persistent state, real-process tests exposed environment and boundary issues, and targeted measurement justified a database index. The remaining release gate and student demonstration are explicit because reproducibility and traceable evidence matter more than merely labeling the application complete.

Project evidence: PRs #7 through #12, docs/development-log.md, docs/integration.md, docs/backend-report.md and docs/performance.md in the repository. Technical references used by the project: Kotlin serialization documentation (https://kotlinlang.org/docs/serialization.html); Ktor documentation (https://ktor.io/docs/); Gradle application plugin documentation (https://docs.gradle.org/8.14/userguide/application_plugin.html); GitHub Actions documentation (https://docs.github.com/en/actions); SQLite query planner and partial index documentation (https://sqlite.org/queryplanner.html and https://sqlite.org/partialindex.html). Gradle Wrapper reuse from reading-list-ca1 v1.0.0 is disclosed in the repository.
