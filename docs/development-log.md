# Development log

## 2026-12-07
Established separate CA2 repository, module boundaries and fixed build dependencies. Reused the verified Gradle8.14 wrapper from CA1. Business implementation remains assigned to the teammates; initial smoke testing only validates bootstrap wiring.

Created the linked Projects board and six delivery issues; recorded planned owners and pending invitations. Enabled main protection with verify and one approving review. Added a coordinator acceptance checklist and PR template. Final integration, publication and assessed results remain pending team implementation. AI assisted this setup and documentation.

Prepared a tag-triggered release workflow with a manual packaging-only mode, executable JAR manifests, distribution ZIPs and checksums. Local clean build and extracted-distribution java -jar startup succeeded for both scaffold modules. Publication is not yet exercised: no final tag was pushed. This work requires teammate review in PR #7.

Member B (Gaoyuan109) corrected PR #7's publish condition after review: publication now requires both a push event and a tag reference. Manual workflow_dispatch runs, including runs against an existing tag, remain packaging-only. Checked the event/ref cases and git diff --check; no tag or Release was created to test publication. Codex assisted with this fix.
Member A accepted the collaboration invitation, claimed issue #1, and checked the published v1.0 baseline against the backend brief and B's CLI issue. A drafted shared JSON DTOs and examples. PATCH uses a typed field state to carry omission and an explicit null separately. B's review and the coordinator's confirmation are pending. Codex assisted with the DTO code, tests, and documentation.

Ran `gradlew.bat --no-daemon clean build` with JDK 17 and the team's Gradle 8.14 Wrapper from a clean Windows source copy. All three modules built, Detekt passed, and all four shared contract tests passed. This run verified the shared models and build wiring.

Synced PR #7 with main after PR #8 merged (`30c9a23`). Resolved the development-log conflict by retaining both the coordinator's release records and A's shared-contract records; the tag-push-only publish condition remains in place. Codex assisted with this merge resolution.
