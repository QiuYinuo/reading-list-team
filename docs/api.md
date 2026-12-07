# Contract v1.0 — team baseline
A (rukasa060417) drafts shared DTOs and examples; B (Gaoyuan109) reviews. No claim that B has already approved changes. Preserve this baseline unless a reviewed PR changes both documentation and tests.

Default server port 8000. CLI configurable --server URL default http://localhost:8000. DTO module shared must not depend on server or database.

| Method/path | Success |
|---|---|
| GET /health | 200 {"status":"ok"} |
| POST /books | title,author,pages;201 full Book, defaults below |
| GET /books | optional q(title/author),status;200 Book array, empty [] |
| GET /books/{id} | 200 Book;404 absent |
| PATCH /books/{id} | 200 updated Book;404 absent |
| DELETE /books/{id} | 204 no body;404 absent |
| GET /recommendations?limit=3 | 200 unfinished Book array;default limit 1, positive integer |
| GET /statistics | 200 integers books,finished,readPages,totalPages |

Book: positive server-assigned id (never reused), nonblank title/author, positive pages, read default 0 in 0..pages, priority default 3 in 1..5, planned valid YYYY-MM-DD or null, rating 1..5 or null, derived status unread/reading/finished. read = 0 is unread, read=pages finished, otherwise reading.

PATCH accepts title,author,pages,read,priority,planned,rating. Omitted means unchanged; explicit null only clears planned/rating. Unknown fields, null for other fields or id/status updates return 400. Validate before atomic update. Recommendation: priority descending, planned date ascending, undated last, ID ascending; exclude finished.

Error JSON {"code":"VALIDATION_ERROR","message":"Read pages must not exceed total pages."}; malformed input 400, missing 404, internal 500 without stack traces. Client handles non-JSON errors and 204 safely. CLI exits 0 success, 2 invalid input/business error, 3 network/timeout/server failure; errors stderr,results stdout; help independent of server.
