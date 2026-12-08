# E-UI18 — 1.1, A-U4: scalajs-ember 2.0 on Scala EE UI 1.0, and the stack's editor code against it

Kind: port, 2026-12-08. ARCHITECTURE 19.3, 19.1. The request: A-U4 of the Anjunar stack plan
(`IdeaProjects/ANJUNAR-STACK-PLAN.md`, approved by the owner on 2026-12-08): "`scalajs-ember` 2.0 released after UI 1.0;
the stack's editor code (528 imports) compiled against it". The audit (`IdeaProjects/ANJUNAR-STACK-AUDIT.md` 6.8) had
found that a released `scalajs-ember-control` can only follow UI 1.0.

Setup: Windows 11, Oracle GraalVM 25 (JDK 25.0.4.1), sbt 2.1.2, Scala 3.9.0, Scala.js 1.23.0, Node.js for the Scala.js
suites; Scala EE UI 1.0.0, its rules 1.0.0 for ember and 1.1.0-SNAPSHOT (this repository's `master`) for the stack,
Scala EE Reflection's plug-in 1.0.1, the family's mapper 1.0.0, all from `~/.ivy2/local`. Both ports run on git-ignored
copies under `pilot/`; `pilot/ember.patch` and `pilot/anjunar-stack.patch` hold what they change, `pilot/README.md` says
how to make the copies again.

## 1. scalajs-ember 2.0

ember 1.0.4 (`85a0b74`) ported onto the released UI 1.0.0, version 2.0.0-SNAPSHOT, with scalajs-ui 1.1.7's editor moved
into ember as the module `scalajs-ember-control` (package `ember.editor.control`), as 2.0 decided (Q-U5).

* **Suites.** Every module's suite passes (79 suites); the browser suite passes 939 of 939 on Chromium, Firefox and
  WebKit.
* **A flaky test, inherited from 1.1.7.** `editor-control-mobile.spec.mjs` failed now and then on WebKit: WebKit may
  deliver `selectionchange` after a focus move has cleared the selection, so the test read the model before it imported
  the selection. The test now waits until the selection is imported.
* **Where it is.** The port is the local branch `2.0` of the `scalajs-ember` checkout (`9d1e627`, on `85a0b74`), made
  from the copy with a temporary index. Nothing is pushed; the checkout's `master` is untouched. The release is the
  owner's.

## 2. The stack's editor code

The pilot's copy of anjunar-stack (`7ea314cd`, the tree UI8's pilot ported the platform and media frontends of) imports
`ui.editor` in eight feature frontends: blog, content, mail, offerings, profile, schedule, shop and support; 69 files, 139
import lines, 528 imported names, the audit's figure. User and newsletter were ported too, since blog and newsletter
depend on user.

How, per frontend: (1) the build: Reflection's plug-in with `ReflectionScope.Annotated`; `build-support/Dependencies.scala`
names UI 1.0.0, ember-control 2.0.0-SNAPSHOT and, for tests that render on the server, `scala-ee-ui-ssr`; (2) the rule
set `ScalaEeUi` over main and test sources; (3) what the compiler then named: scripted where a pattern repeated (scratch
scripts, not kept), by hand otherwise; (4) the suite.

| Frontend | Scala files | Tests |
|---|---:|---:|
| platform (UI8; `HttpJson` and `JsonLd` changed here) | 39 | 8 |
| media (UI8, unchanged) | 11 | 2 |
| content | 123 | 22 |
| support | 15 | none; compiles |
| mail | 12 | 8 |
| profile | 39 | 5 |
| shop | 28 | 18 |
| offerings | 40 | 8 |
| schedule | 65 | 9 |
| user | 91 | 33 |
| blog | 56 | 6 |
| newsletter | 22 | 21 |

Every frontend compiles, main and tests, and every suite passes after the last change: 130 tests of the ten features,
the platform's 8 and the media's 2. The patch has 512 files, about 7,200 lines added and 7,000 removed, most of them imports
and package names.

### 2.1 Five gaps of the rule, closed

Porting real code found five places where the rule set left work it can do without types. Each is fixed in
`rules/`, with a case in its fixtures; `rulesCheck` reports all nine cases as expected.

1. A field function inside a form with `standalone = true` (or `true` in second place) is not bound to the model, so
   it keeps its name instead of becoming a path.
2. `form.validate()` answers whether the form is valid now: `.isEmpty` becomes `validate()`, `.nonEmpty` becomes
   `!validate()`.
3. `observeWithoutInitial(f)` with `f` an expression became `onChange((_, value) => f(value))`; where `f` used a name
   `value` (`value.value.set`, a row's value) the parameter shadowed it. The parameter now takes a name `f` does not use.
4. `val cursor = summon[Cursor]` that nothing reads, as code expanded from an inline DSL function has it, goes.
5. 1.x's `Pattern(regex, message)` is Validation's `Pattern(regexp, flags, message, groups)`: `regex =` becomes
   `regexp =`, and a message in second place is named `message =`, since that place holds the flags now.

### 2.2 What stayed by hand

The guide's list (`docs/guide/migrating-from-scalajs-ui.md`, section 5) names each of these; the new ones are added.

* **`ListProperty`'s collection operations** go through `snapshot` (`toSeq`, `mkString`, `indexWhere`, iterating a
  buffer as a page is built); `++=` is `addAll`, `remove(i)` is `removeAt(i)`, also on `RemoteListProperty`.
* **`flatMap` on a holder** is `computed`; 1.x's `foreach(holder)(row)`, which rendered every row again on each
  change, is `dynamic(holder) { rows => rows.foreach(row) }`.
* **Every class a document is read into or written from is described.** The written roots were the ones the suites
  found last: the user frontend's seven security requests. Three wrappers marked `@reflect` but `private[frontend]`
  were not described at run time; public, they are (F-UI18-2).
* **JSON-LD's `@type`** is the mapper's type key. The platform now has `JsonLd.mapper`, a mapper whose type key is
  moved aside (`typeKey`); the search metadata of profile, offerings, schedule and blog is written with it.
* **1.x sent what changed.** scalajs-ui-json wrote only the properties a person had changed (`isDirty`, with
  `setDefault` as the baseline); the family's mapper writes the whole document, as the owner's form of a save wants.
  The suites showed one place where that matters: a visitor's booking request, which must not carry a status, a note,
  a version or a guest count of zero. It is written under a view of the visitor's fields with `Inclusion.NonEmpty`, and
  `HttpJson.requestMapped` takes a view and write options for it (F-UI18-3). The `setDefault` calls went.
* **A `BigDecimal`** is a JSON number whose lexeme keeps every digit, no longer a string; `JsJson.toJs` turns it into a
  JavaScript number, so `199.90` reaches the server as `199.9`, the same value.
* **Smaller ones.** `Input.errors` is `messages`; a test app's `I18nRuntime.provide` is the render's environment,
  `UiServer.environment(runtime)`; a spec that read with `JsonMapper.permitAll` reads with the client's
  `HttpJson.mapper`, which reads an unknown or missing type as the declared class, as the application does.

## 3. Findings

* **F-UI18-1, for the release.** ember's browser harness names `@anjunar/scalajs-ui` 1.1.7 in its `package.json`, which
  is not on npm (the latest there is 1.1.5), and its `package-lock.json` lacks it, so `npm ci` fails on a fresh checkout
  of the branch `2.0`; the copy here has the package from this machine. This repository's site uses the same CSS.
  Either 1.1.7's package is published, or Scala EE UI ships the components' CSS itself. The owner's step.
* **F-UI18-2, for Scala EE Reflection.** A class marked `@reflect` and declared `private[frontend]` compiled without a
  message and was not described at run time; the mapper then reported it as not described. Reflection should describe
  it or say at compile time why not.
* **F-UI18-3, for the move.** Wherever a page relied on 1.x sending only what a person touched, the whole document now
  goes to the server, which stores defaults it used to leave alone. The booking request is fixed here; the move should
  check each public form in the same way.
* **F-UI18-4.** The stack names ember-control 2.0.0-SNAPSHOT until ember 2.0 is released.

## 4. What this does not show

The stack's pages in a browser: only the Scala.js suites ran, on Node.js. The application's own frontend and the
frontends without editor code are not ported; nothing on the server changed. The newer tree in
`IdeaProjects/_stack/anjunar-stack` was not used.
