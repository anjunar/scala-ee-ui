# E-UI21 — 1.2: pages as a contract

Kind: experiment and build, 2026-12-22. ARCHITECTURE 12.7. The request: the owner's roadmap of 2026-12-22, phase 2, "typed
routes and links", done when a dead link is a compile error.

Setup: Linux, 4 processors, OpenJDK 25.0.5, Node.js 26.15.1, Chrome 159, sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0.

## 1. The suites

`browser-router/src/test/scala/.../PageContractSpec.scala`, 18 tests: a shop's contract of 14 pages with segments, the rest
of a path, single, optional and repeated query parameters, an enum, a derived case class, types with givens in the
contract's companion, pages inside another, error pages; the addresses, the pages rendered from them, and 8 addresses whose
values cannot be read, each answered as an address without a route. `PageContractRefusalSpec`, 8 tests: 30 pieces of code
that must not compile, each with the message the author sees.

| | JVM | Node.js |
|---|---:|---:|
| `browser-router` | 65, 2 left out | 72 |

The suites compile under `-Xcheck-macros`. The Playwright suite passes in Chromium (41 tests); not run in Firefox and
WebKit. `scripts/verify-compatibility.sh --use-published` passes against 1.0.0, 1.1.0 and 1.1.1.

## 2. A build that compiles only what a change concerns

A project of 19 files: the contract, its implementation, a link, the table (`Pages.routes(pages)`) and `main` in files of
their own, 14 more without a relation to them, so that sbt does not compile everything at once. After each change of the
contract `run` printed the link's address and the table's paths.

| Change of the contract | Table written at the call of `routes` | Table written beside the contract |
|---|---|---|
| a page's path | link and table right | link and table right |
| a parameter's type | the link does not compile | not repeated |
| a new page | **the table lacks it** | the table has it |

The table's file names no page, so nothing told sbt to compile it again for a page more. An application whose
implementation calls `routes` in its own file would not have seen it, one that calls it elsewhere would have answered 404.
The table therefore is a given of `PageContract`'s constructor, which the compiler writes in the contract's own file.

## 3. The blog

`scala-ee-blog-projekt`, on UI 1.2.0-SNAPSHOT: 18 pages in one trait, every link, navigation, canonical address and error
page through it, no path as text left in the frontend outside the trait.

* **The pages are the same.** 28 public addresses (lists, posts in both languages, searches with good and bad values, error
  pages), from the server on Node.js and on the JVM, against the blog before the change: status and body byte for byte.
* **The editorial pages in Chrome**, signed in: every link of 21 pages compared with the blog before, then a walk by clicks
  through search, paging, preview, editor and back, without a new document. Two things differ, both on purpose: the paging
  links leave out what is at its default (`?offset=20` for `?offset=20&limit=20&sort=title`), and
  `/editorial/posts/123` shows "not found", where the browser had shown an empty page.
* **A page removed.** Without `account` in the trait the compiler names the seven places that link to it, in six files. With
  `preview(id: Long)` for `preview(id: UUID)` it names the three links that give a `UUID`.
* **Found on the way.** The list's row has its id as text, which the old link took as it was; `Pages(_.preview(row.id))` did
  not compile until it was read as a `UUID`.

Not covered: the paths that the blog's server knows by itself (which pages it renders, the links in its emails). Its Node.js
row does not have the frontend on its class path.
