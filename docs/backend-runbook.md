# Backend runbook

Use a full JDK 17 with `javac`. Run the commands from the repository root. The checked-in Wrapper uses Gradle 8.14. Run the build and start the server in a terminal, then use a second terminal for health and client calls.

## macOS and Linux

On macOS with JDK 17 installed, run `export JAVA_HOME="$(/usr/libexec/java_home -v 17)"`. On Linux set `JAVA_HOME` to the installed JDK 17 directory, for example `export JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64`. Then run the following commands.

```sh
export PATH="$JAVA_HOME/bin:$PATH"
java -version
javac -version
./gradlew clean build :server:installDist :client:installDist

export READING_LIST_HOST=127.0.0.1
export READING_LIST_PORT=8000
export READING_LIST_DB="$PWD/data/reading-list.db"
./server/build/install/server/bin/server
```

The development entry point is `./gradlew :server:run`. To check the installed server locally, open a second terminal in the repository root.

```sh
curl -fsS http://127.0.0.1:8000/health
./client/build/install/client/bin/client --server http://127.0.0.1:8000 stats
```

## Windows PowerShell

```powershell
$env:JAVA_HOME = 'C:\Path\To\jdk-17'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
java -version
javac -version
.\gradlew.bat clean build :server:installDist :client:installDist

$env:READING_LIST_HOST = '127.0.0.1'
$env:READING_LIST_PORT = '8000'
$env:READING_LIST_DB = Join-Path (Get-Location).Path 'data\reading-list.db'
& .\server\build\install\server\bin\server.bat
```

The development entry point is `.\gradlew.bat :server:run`. In a second PowerShell terminal at the repository root, set `JAVA_HOME` to the same JDK if needed, then run the checks.

```powershell
curl.exe -fsS http://127.0.0.1:8000/health
& .\client\build\install\client\bin\client.bat --server http://127.0.0.1:8000 stats
```

Health should return HTTP `200` and `{"status":"ok"}`. It confirms the server is responding. `stats` also exercises a database query. Keep each installed distribution's `bin` and `lib` directories together.

## Configuration and restarts

| Variable | Default when unset | Behavior |
| --- | --- | --- |
| `READING_LIST_HOST` | `0.0.0.0` | HTTP bind address. Use `127.0.0.1` for local integration. Point the client to a reachable address, such as `http://127.0.0.1:8000` for a same-machine run. |
| `READING_LIST_PORT` | `8000` | Valid values are whole numbers from `1` to `65535`. An invalid value prevents startup. Update the health URL and the CLI's `--server` together when changing the port. |
| `READING_LIST_DB` | `data/reading-list.db` | File path. The server resolves relative paths against its working directory, creates the parent directory if needed, and initializes the schema. |

From the repository root the default file is `<repo>/data/reading-list.db`. `:server:run` explicitly uses that directory. The installed launcher uses the terminal's working directory, so set an absolute database path when launching from elsewhere. For integration, set `READING_LIST_DB` to a separate temporary database file so test records stay isolated.

To stop a foreground server, press Ctrl+C in the server terminal. If the Windows batch launcher asks whether to terminate the batch job, confirm. To restart, wait for the old process to exit, run the same launch command with the same database path, and check `/health` again. The same SQLite file retains existing books and the ID sequence. Use a fresh directory when you intentionally need an empty test database.

## Integration with Member B

Member B owns the automated suite that pairs the production CLI with the production server. Use both installed launchers and a temporary database, wait for `/health`, and provide the CLI with the actual loopback URL.

For a handoff case, record the commit, exact CLI command, stdout, stderr and exit code, and the expected status or state. Reduce the case to the corresponding HTTP request in the [v1.0 contract](api.md) and compare its response and stored state with the CLI result. Confirm any backend change with a focused regression in the server tests.

| Scenario | Expected result |
| --- | --- |
| Set `read` to 30 on a 120-page book and PATCH only `pages` to 20 plus a new title | `400 VALIDATION_ERROR`. A following GET returns the original page count, progress, and title. |
| PATCH both `pages` and `read` to 20 | `200` with `finished`. Omitted fields retain their values. Explicit `null` clears `planned` or `rating`. |
| Restart the server, then delete a book and create another | The same database returns the saved book after restart. DELETE returns an empty `204`, a later GET of that ID returns `404 NOT_FOUND`, and the new ID is greater. |
| Send malformed input or request a missing record | API v1.0 returns structured `400` or `404` responses. The CLI exits `2`. A backend failure returns generic `500 INTERNAL_ERROR`, which the CLI maps to exit `3`. The existing server suite injects storage failure in a disposable database. |
| Query recommendations with finished books, equal priorities, equal dates and an undated book | Results exclude finished books and sort by priority descending, date ascending with undated books last within a priority, then ID ascending. |
