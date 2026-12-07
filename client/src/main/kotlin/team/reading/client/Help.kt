package team.reading.client

val HELP = """
    Reading List CLI (API v1.0)
    Usage: client [--server URL] COMMAND [ID] [OPTIONS]
    --server may appear anywhere (default: http://localhost:8000).

    add --title TEXT --author TEXT --pages N
    list [--status unread|reading|finished]
    show ID
    edit ID [--title TEXT] [--author TEXT] [--pages N] [--read N]
            [--priority 1..5] [--planned YYYY-MM-DD | --clear-planned]
            [--rating 1..5 | --clear-rating]
    remove ID
    progress ID --read N                 Absolute pages read, not an increment
    rate ID (--rating 1..5 | --clear-rating)
    search --query TEXT [--status unread|reading|finished]
    next [--limit N]
    stats
    help                                No server connection needed

    Quote values containing spaces. Use standalone --help for local help.
    Value options consume the next argument, including a literal --help value.
    Omitted edit fields stay unchanged; clear flags send explicit JSON null.
    Results: stdout. Errors: stderr. Exit codes: 0 success, 2 input/business
    error, 3 network/timeout/server or response failure. Request timeout: 10s.
""".trimIndent()
