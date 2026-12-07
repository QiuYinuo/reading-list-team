# Coordinator delivery checklist

Owner: QiuYinuo. Date: 2026-12-07.

## Current evidence
- Repository: https://github.com/QiuYinuo/reading-list-team
- Project: https://github.com/users/QiuYinuo/projects/1
- Bootstrap CI: https://github.com/QiuYinuo/reading-list-team/actions/runs/47723633879
- Main requires the verify check, one approving review, and resolved conversations; administrators are included.
- Buildable scaffold only. The initial test checks contract-version wiring, not business behaviour.
- Invitations to rukasa060417 and Gaoyuan109 are pending acceptance. Planned owner is recorded separately from actual assignment.

## 1. Start collaboration
- [ ] Both members accept the repository invitation.
- [ ] Assign issues 1/2 to rukasa060417 and 3/4 to Gaoyuan109 after acceptance.
- [ ] A drafts shared DTOs; B confirms API v1.0 compatibility in a reviewed PR (issue 5).
- [ ] Record actual dated decisions, contributions and review links. Never reconstruct fictional weekly activity.

## 2. Review and integrate
- [ ] Review A's server PR; require validation, SQLite persistence, errors and tests for the documented API.
- [ ] B reviews coordinator PRs; A reviews B's client PRs. Authors cannot approve their own PR.
- [ ] Check every PR's verify job before merging. Keep main protection enabled.
- [ ] On a clean clone using JDK 17 run ./gradlew clean build.
- [ ] Run B's real HTTP integration suite with an isolated temporary database; record exact command and output.
- [ ] Verify create/list/show/edit/progress/rate/search/recommendation/statistics/delete through the CLI.
- [ ] Restart the backend and confirm persistence; verify invalid input, unavailable server, 404 and empty 204 handling.
- [ ] Review A's performance dataset, repeated measurements, change and limitations.

## 3. Release gate
- [ ] Add and review a tag-triggered workflow that reruns build/tests/static analysis, packages executable artifacts and publishes generated release notes.
- [ ] Document exact artifact startup commands and supported configuration after A/B implementation is available.
- [ ] Test the downloaded artifact on a clean directory without Gradle source checkout.
- [ ] Confirm all business acceptance issues are complete before selecting a final version tag.
- [ ] Tag the reviewed main commit, inspect the release workflow, download the published artifact and rerun a smoke test.
- [ ] Record the exact tag, commit, artifact name, checksum and Release URL. Do not call a scaffold release final.

## 4. Report and demonstration
- [ ] Write the final English Markdown report using measured results; export and visually inspect the PDF.
- [ ] Include architecture, tool decisions, testing, performance, team workflow, actual contributions and accurate AI assistance disclosure.
- [ ] Caption every screenshot and reference its run/commit where applicable.
- [ ] Include repository and final Tag/Release links inside the PDF.
- [ ] Demonstrate a real small change, reviewed PR, green pipeline and published artifact; retain real evidence.
- [ ] Follow the teacher's latest instruction for each student's PDF, repository link and final tag/release submission.

## Evidence table to complete from actual work

| Evidence | Required record | Current state |
|---|---|---|
| Bootstrap | CI run and commit | Linked above; scaffold only |
| Backend | PR, tests, persistence evidence | Awaiting A |
| Client/integration | PR, exact command, real HTTP results | Awaiting B |
| Performance | Dataset, raw before/after results, interpretation | Awaiting A |
| Final release | Tag, SHA, artifact, checksum, downloaded-artifact test | Not released |
| Team process | Actual decisions, reviews and contribution links | Collect throughout development |
