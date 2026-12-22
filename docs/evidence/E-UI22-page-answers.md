# E-UI22 — 1.2: the answers a page was rendered from travel with it

Kind: experiment and build, 2026-12-22. ARCHITECTURE 12.8. The request: the owner's roadmap of 2026-12-22, phase 2, "a template
with a database, a form and server rendering". Its pages are rendered from REST calls, and the browser made each again.

Setup: Linux, 4 processors, OpenJDK 25.0.5, Node.js 26.15.1, Chrome 159, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0.

## 1. The suites

`rest/src/test/scala/.../PageAnswersSpec.scala`, 7 tests on both platforms, with an engine of the client's SPI that counts
what goes out: the calls of a page answered without a request, each answer once, a second call to the same address on the
wire; nothing answered after `finish()`; a refusal repeated with its document; text with `</script>`, `<!--` and characters
beyond ASCII in the document; what is kept (JSON, text, an empty answer, six headers) and what is not (a POST, bytes, a
stream of events); the address that the other request filters leave; answers that cannot be read. `PageAnswersInPageSpec`,
Node.js only: the element is read once and leaves the document.

`rest`: 16 tests on the JVM, 17 on Node.js. `scripts/verify-compatibility.sh --use-published` passes against 1.0.0, 1.1.0
and 1.1.1.

## 2. An application

The template's application (`scala-ee.g8`): a server on the JVM renders a list of tasks from an SQLite database and a form
for one, from `GET /api/tasks` and `GET /api/tasks/{id}`. The browser's program as `bundle` writes it, 0.43 MB Brotli.

| Opened directly | GETs of the browser | with the element taken out of the document |
|---|---:|---:|
| the list | 0 | 1 |
| the form of a task | 0 | 1 |
| a task that is not there | 0 | not measured |

A walk by clicks (list, form, save, list, delete, back) makes one GET per page it opens, always with the current data. No
hydration failed; the development build would have said so.

When the form answers a click, 20 tasks, a connection of 10 Mbit/s and 100 ms, 7 runs each, median (least to most):

| | with answers | without |
|---|---:|---:|
| the list | 1009 ms (845 to 1681) | 1106 ms (1046 to 1129) |
| the form of a task | 954 ms (892 to 1041) | 1074 ms (969 to 1130) |

One round trip less, as expected. The machine compiled something else meanwhile, hence the spread.

## 3. Not covered

Firefox and WebKit. The blog, which has a cache of its own for this (`InitialPageData`) and could drop it. A page with
answers so large that its document gets slow: nothing limits them.
