# Release and artifact operation

## Build locally

Use JDK 17 and run `./gradlew clean build :server:distZip :client:distZip`.
The ZIP files under each module's `build/distributions/` include launchers and a `lib/` directory containing the executable application JAR and dependencies.
Unzip each distribution into a separate clean directory. Run `bin/server` or `bin/client` (Windows: the matching `.bat` launcher). Alternatively run `java -jar lib/server-0.1.0-SNAPSHOT.jar` or `java -jar lib/client-0.1.0-SNAPSHOT.jar` from its distribution directory. Keep the other JAR files in `lib/`; the manifest Class-Path depends on them.
Start the server with the database configuration in [docs/api.md](api.md), then point the client launcher at that server. For a functional smoke test, create a fictional book, retrieve it by ID, restart the server using the same database path, and retrieve it again.

## Pipeline and final release

The Release packaging workflow supports a manual packaging-only run after it is merged. A pushed `v*` tag additionally publishes a GitHub Release, with both distributions, SHA256SUMS.txt and notes generated from Git history. A failed build/test/analysis blocks publication. Tagged commits must be ancestors of main.

Before a real final tag, merge all reviewed feature PRs, finish integration/performance evidence, set an agreed non-SNAPSHOT Gradle project version in a reviewed PR and verify downloaded artifacts. Replace the example SNAPSHOT artifact names above with that version. Do not tag the current scaffold as a final submission. No tag or Release was created during setup.

After publishing, check the run and download both ZIP files and SHA256SUMS.txt. On macOS use `shasum -a 256 -c SHA256SUMS.txt` in the download directory. Test actual backend/client functionality from the extracted distribution; a green package job alone is not final acceptance.
