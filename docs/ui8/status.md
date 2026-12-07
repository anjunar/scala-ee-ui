# UI8: where the work stands

**Superseded by `report.md`** (step 8 done, 2026-12-07). Kept as the handover note it was.

A handover note, 2026-12-07, 21:50 local. The plan is `plan.md` (decisions D1 to D7, steps 1 to 8); the working notes
of step 7 are `pilot-notes.md` (findings F1 to F10, R1 to R4). `report.md` does not exist yet.

## Done

| Step | State |
|---|---|
| 1. The rule set | `rules/`, `rulesCheck` 9 of 9 fixtures as expected (cases `editor` and `json` are new). R1 to R4 below are fixed in the rule, each with its fixture; `rules/publishLocal` done |
| 2. to 5. Site, landing page, guides, JavaFX view | Committed before (877ab84 and earlier) |
| 6. Ember on a copy, the editor's page | `pilot/ember` (ignored by git), its diff `pilot/ember.patch` (116 files, -492 +4916; ember-control is new). `sbt testFull`: 79 suites, 1,426 tests, 0 failed; `publishLocal` 2.0.0-SNAPSHOT. Browser suite: 626 of 626 in Chromium and Firefox. The editor's page is back in the site (`site/src/main/scala/app/pages/EditorPage.scala`) |
| The site's suite | `siteCheck` green (18 Scala tests). Playwright: the whole suite gave 266 of 273; the 7 failures (6 on /editor, 1 a Firefox launch timeout) were fixed or passed on the rerun of those tests, 14 of 14 |
| 7. The application's pilot | `pilot/anjunar-stack` (ignored), its diff `pilot/anjunar-stack.patch` (45 files, -315 +345). Both frontends compile. platform-frontend 8 of 8 tests, media-frontend 2 of 2, after XR-UI11 (below). By hand after the rule: 20 files, -71 +77 |
| Kernel | `ElementComponent.elementName` refuses an empty tag name where a node is made or claimed (R4, F10); `ssr` ElementNameSpec, ssrJS 20 suites, 104 tests |
| Build | `.jvmopts` with 4 GB, as JSON Mapper and JAX-RS have: Scaladoc ran out of memory in `publishLocal` |

## Findings since `pilot-notes.md`

* **F11, the source map.** Vite's SSR transform crashed on `site/target/vite/fastopt/main.js.map`: 104,304 segments
  named a source index beyond the map's 1,146 sources. The map came from an sbt server that had linked the site
  incrementally many times; a fresh server (`sbt --server shutdown`) linked the same IR to an identical `main.js` and a
  clean map. So the Scala.js 1.23.0 incremental linker in a long-lived server can write a corrupt source map, the same
  family as the stale linker after a new trait implementor. Not reported upstream yet. After many incremental links,
  shut the server down before linking the site.
* **F12, the ES version.** The site linked with Scala.js's default, ES2015; ember-control's Markdown codec uses `(?m)`,
  which Scala.js supports from ES2018, so the editor showed the linker's message in place of its view. The site now
  links as 1.1.7's demo did: ES2021, source maps relative to the output folder (`build.sbt`, `site`). The migration
  guide says it in section 1.
* **F13, line endings.** 1.1.7's editor markup (B-UI3) was rendered from U0's Windows checkout of 1.1.7 with CRLF
  sources; the demo's Markdown is a multi-line literal and carried 13 carriage returns (389 characters, the site 376).
  `site/test/site.mjs` reads 1.1.7's page with LF for /editor (`intended`). The repository has no `.gitattributes`, so a
  Windows checkout of scala-ee-ui would render the same CRLF. The family's answer is CDI's `* text=auto eol=lf`; not yet
  applied, a decision for step 8.
* **/editor's hydration** adds the editor's rich surface and ribbon to the server's textarea, as 1.1.7's hydrated
  markup shows (one article, 24 ribbon groups): a `settling` entry with that reason.
* **WebKit** is not installed for Playwright (ember's suite: 312 failures at launch). Installing it is a download and
  needs the owner's OK.

## XR-UI11, done

The owner said yes at 21:29 local ("ja mach das so =)"), which this note first missed. Built in scala-ee-json-mapper,
commit 926e8fe, published locally: `InputRules.unknownType`, `UnknownType.Refuse` in both presets or `Declared`,
which reads an object with an unknown or missing type key as a concrete declared class and notes it (its draft 0.13,
6.7, 9.2, 16.6; `docs/xr-ui11/report.md` there: seven tests red then green on the JVM and Scala.js, the conformance
program identical on all four targets, every suite and check passing, ReadBench's B-J2 held at 0.85 and 0.83). The
pilot's client has one mapper, `HttpJson.mapper`, with that rule (ApplicationState, HttpJson and MediaFrontend use it):
platform-frontend 8 of 8, media-frontend 2 of 2. The migration guide, section 5, says how a client sets it.

## Open

* **Step 8:** G1 to G10 with the kernel change (every suite with `testFull`, `npm/browser-tests`, the tier checks, the
  B-U1b ceiling of 477 KiB), JCommander retested, 1.0 prepared (D7), `report.md` on the model of `../ui5/report.md`,
  the architecture's draft 0.11, the memory note.
* The `.gitattributes` decision (F13).

## How to repeat

```powershell
sbt --server "rulesCheck"
sbt --server "siteCheck"
sbt --server "siteJS/fastLinkJS"
```

From `site/`, with Firefox from the machine: `$env:EMBER_FIREFOX_CHANNEL='moz-firefox'; npx playwright test`. The
pilots are rebuilt as `pilot/README.md` says.
