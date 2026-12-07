# Phase UI8: around it, and the release

| | |
|---|---|
| Status | Done, 2026-12-07, up to the publication. Product code, not a spike. Committed locally; nothing is pushed, tagged, signed or published |
| Exit (ARCHITECTURE 22.1) | The pilot's diff; G1 to G10; the publication after the family's, signed and uploaded by the owner |
| Code | `rules/` (the rule set `ScalaEeUi`, its fixtures and `rulesCheck`), `site/` (the documentation site and the landing page), `docs/guide/` (the guides), `sample/javafx/` (the sample's JavaFX view), `browser-bench/pages/` (the B-U1b pages on the product), `core/` and `browser/` (R4's tag-name check), the release setup (`build.sbt`, `project/plugins.sbt`, `LICENSE`, `CHANGELOG.md`, `README.md`, `docs/release.md`, `scripts/publish-central.ps1`); the pilots as patches in `pilot/` |
| Working notes | `plan.md` (the decisions D1 to D7 in full), `pilot-notes.md` (step 7, findings F1 to F10, the rule's fixes R1 to R4), `status.md` (the handover note of step 8, F11 to F13) |
| Answer | The exit holds as far as a session can take it. The rule set migrates 1.1.7's demo into the documentation site and ember and one feature of the application onto 2.0, and what it leaves is counted (G2); the site renders all its routes on the server and hydrates them, with 1.1.7's markup where nothing was meant to change; ember's editor is back in the site through ember; the application's pilot passes its suites after one requirement on the JSON mapper was met (XR-UI11). G1 to G10 hold for 1.0's platforms, the browser and the desktop, with the numbers of section 2; B-U1b on the product is +244.4 KiB gzip against the owner's ceiling of 477. 1.0 is prepared as the family's members are (D7): POM, licence, signing, staging, one command, the procedure in `docs/release.md`; `publishAllLocal` publishes the 23 artifacts. Two things are the owner's and left open: the repository's line endings (F13) and WebKit for Playwright (section 6) |

## 1. What was built

| Part | Size | What it is |
|---|---|---|
| The rule set `ScalaEeUi` (`rules/`) | 1,240 lines in 1 file; 9 fixture cases (`boot`, `cursor`, `editor`, `forms`, `imports`, `json`, `shadow`, `state`, `statements`) | Syntactic Scalafix rules for scalajs-ui 1.1.x sources (D2): packages and imports, the cursor's rows of 19.1, the statements' members, lists, `Disposable`, the boot through `UiBrowser` and `UiServer`, the mapper's calls. What needs a type is reported at its place as `ScalaEeUi.byHand`, with the section that says what to do. Published as `scala-ee-ui-rules` (Scala 2.13, as Scalafix needs) |
| The documentation site (`site/`) | 66 files, 7,356 lines of Scala | 1.1.7's demo copied through the rule set and finished by hand (D1, D3), with the router, the viewport, the controls, the forms, i18n in English and German and the editor's page through ember; rendered on Node.js by its own server and hydrated; `siteCheck` and a Playwright suite |
| The landing page | a page of the site | Written in Scala with the browser's DSL (D4, Q-U17 **[D]**): its designs in English and German, the live example, the starters. The JavaScript version stays in scalajs-ui |
| The guides (`docs/guide/`) | 5 files | Getting started, the concepts, migrating from scalajs-ui 1.1.x (with what the rule set does and what it leaves), migrating from scala-jfx |
| The sample's JavaFX view (`sample/javafx/`) | 357 lines | The task board's view on JavaFX over the shared module, unchanged (D6, G7) |
| The B-U1b pages (`browser-bench/pages/`) | 3 source sets, 2 projects | U0's form page and its plain counterpart, now on the product's modules: `size-plain` and `size-mapper`, linked with `fullLinkJS` into `u0/family/target/pages/ui8-*`, measured by U0's `sizes.mjs` |
| The kernel | a few lines | `ElementComponent.elementName` refuses an empty tag name where a node is made or claimed (R4, F10); `ElementNameSpec` in `ssr` |
| The release setup | `build.sbt`, `project/plugins.sbt`, 5 files new | D7, section 4 |

The pilots are working copies under `pilot/` that git ignores (D5); their changes are the patches:

| Pilot | Patch | Its acceptance |
|---|---|---|
| Ember (scalajs-ember, the editor's home, Q-U5 **[D]**) | `pilot/ember.patch`: 116 files, -492 +4,916 lines; `ember-control` is a new module | `sbt testFull` 79 suites, 1,426 tests, 0 failed; its browser suite 626 of 626 in Chromium and Firefox; `publishLocal` 2.0.0-SNAPSHOT, which the site's editor page uses |
| The application (`anjunar-stack`, platform-frontend and media-frontend) | `pilot/anjunar-stack.patch`: 45 files, -315 +345 lines | Both frontends compile; platform-frontend 8 of 8 tests, media-frontend 2 of 2 |
| JCommander (UI3's pilot, retested) | `pilot/jcommander.patch` | Section 2 |

## 2. G1 to G10

Every check below was run on 2026-12-07 after the last change to the kernel (R4), on the committed sources of this
phase.

| Goal (section 3) | Measure | Result |
|---|---|---|
| G1. One kernel for all backends | The conformance suite on each backend; no backend holds tree, lifecycle or control flow | **Holds.** Tier 0: one log of 1,072 lines on the JVM, Node.js and Scala Native, identical to the golden file. Tier 1: the string backend 99 checks, 0 failed; the DOM and hydrating backends in Chromium and Firefox in the Playwright suite (below); JavaFX as UI3 ran it (114 checks), its module suites green. `scanCheck` passes |
| G2. The DSL reads as scalajs-ui's | 8.4's examples; a page of the demo ports with mechanical changes only (19.1) | **Holds, on the whole demo and two real code bases.** The demo, 64 files and 6,257 lines, went through the rule set: its first pass changed 64 files (+450 -497), the improved rule 6 more (±6), by hand up to the compile 11 files (+71 -239, mostly the boot and the editor's page held back until ember). The application's pilot: by hand after the rule 20 files, -71 +77, every one a place the rule reports (types it cannot see, F6 to F9). Ember: 116 files, most of it the new `ember-control`. Section 3 has the counts |
| G3. Native on every platform | A backend makes only its toolkit's objects; the rest through an escape hatch | **Holds** as UI2 and UI3 showed; nothing of UI8 adds a backend |
| G4. One state system | No holder type but Property's in a public API | **Holds.** `scanCheck`; the rule set turns 1.x's holders into Property's and reports `flatMap` on a holder, which Property does not have, as `computed` (F6) |
| G5. Targeted updates | B-UI2's counts | **Holds**: B-UI2's rows are exact checks of Tier 0 |
| G6. Deterministic release | B-UI9 | **Holds** on the headless backend: Tier 0's release scenarios (B-UI9) pass unchanged. Android and iOS, where B-UI9 has rows of its own, are not part of 1.0 |
| G7. Shared models | The shared module compiles for the JVM, Scala.js and Scala Native and is used unchanged by four view modules | **Holds for 1.0's platforms**: `sample/shared` is unchanged since UI1 and used by the web view (`sampleCheck` 21 checks on the JVM and Node.js; the data page in Playwright) and the JavaFX view (`sample-javafx`, 5 tests; `docs/ui8/sample-javafx.png`). Android and iOS are experimental rows after 1.0 (22.2), so two of the four view modules are UI6's and UI7's. The shared module has no Scala Native row while Validation, JAX-RS and the mapper have none (22.4) |
| G8. What worked keeps working | The ported suites; B-UI3; JCommander runs | **Holds.** Every suite of section 5 passes; `markupCheck` 47 of 49 states identical to 1.1.7, 2 intended (B-UI3); the site's routes against 1.1.7's prerendered pages (D3); ember's 1,426 tests and the application's suites on the port. JCommander on the port, retested: `Test/testFull` 127 passed, 1 canceled (as in UI3), 0 failed; `cdiValidate` 103 beans, 0 errors, at the application level; its native image built and its smoke test passed (below) |
| G9. Not slower | B-UI1 to B-UI8 | **Holds** where measured: B-UI1 (UI1, 0.92), B-UI4 (UI2), B-UI5 with B-U5 (UI4, after XR-UI8) and B-U1b (below), B-UI6 (UI3, every row at most 1.05). UI8 changed the kernel by one check where a node is made; B-UI4 and B-UI6 were not run again for it. B-UI7 and B-UI8's time are Android's and iOS's |
| G10. Remote possible, costs nothing | The kernel's suite on a JVM without a toolkit; no Remote code | **Holds**: the core's and the test kit's suites and Tier 0 run on the JVM headless; the scan finds no type of Remote (B-UI10) |

**B-U1b on the product** (B-UI5). U0 measured the family's form page on S2's kernel (238.5 KiB gzip with Validation and
the mapper). UI8 measures the same page, its models (`SiteSettings`, `Address`, `Link`) and its form with an input, a
sub-form and an array form, on the product's modules (`browser-forms`, the mapper's `permitAll` merge and write), against
a page with the same counter and list and no form. Both linked with `fullLinkJS`, ES2021, as ES modules; measured by
U0's `u0/family/tools/sizes.mjs` (Vite's minifier, then gzip):

| Page | gzip |
|---|---|
| `ui8-plain` | 86.5 KiB |
| `ui8-mapper` | 330.9 KiB |
| **The form page adds** | **+244.4 KiB** (U0: +238.5); ceiling 477 KiB (Q-U11 **[D]**): **met** |

Without the minifier the difference is +381.4 KiB gzip; with brotli after the minifier +184.2 KiB.

**JCommander's native image.** `nativeImageSmoke` on the port builds the native image and passes its smoke test: two entries listed, a copy through the native engine (Windows).

## 3. What the rule set did, counted

| Code base | Mechanical (the rule set) | By hand afterwards |
|---|---|---|
| 1.1.7's demo into `site/` | `fd6858a` the copy, verbatim: 64 files, 6,257 lines. `15c07fd` the rule set, no hand edit: 64 files, +450 -497. `a25ade5` the improved rule set applied again: 6 files, ±6 | `5ffdd7c` up to the compile: 11 files, +71 -239 (the boot through `UiBrowser` and `UiServer`, the root's i18n runtime, `flatMap` as `computed`, lists, forms; the editor's page out until ember). From the copy to this commit, with the landing page, the site's server and tests and the brand: 66 files, +1,735 -636 |
| The application's pilot feature | the rule set, R1 to R4 fixed on the way (each with a fixture) | 20 files, -71 +77: the mapper's `@reflect` (F3, F9), element typing of helpers (F8), `flatMap` to `computed` (F6), `Disposable` lambdas (F7) |
| Ember | the rule set over 57 files of nine modules (877ab84) | the rest of the 116 files of the patch, chiefly the new `ember-control` |

What remained by hand is what 2.0's table (2.0, 14.2) puts in its by-hand column and what D2 expects of syntactic
rules: places that need a type. The rule names each of them with its location and the section that says what to do.

## 4. Decisions

All seven of the plan are built as written there; in short:

| | Decision |
|---|---|
| D1 | The rule set first, proven on the demo: the site is the demo run through the rules, the rest done by hand and counted (section 3) |
| D2 | Syntactic Scalafix rules, run as `file:` rules through sbt-scalafix 0.14.9; what needs a type is reported, not guessed. Tested by `rulesCheck` on fixtures with expected files |
| D3 | The site is a module of this repository with its own server and Playwright suite. "Without a structural change" holds on 16 of the 21 routes; the others change what 1.1.7 changes, each with its reason in `site/test/site.mjs` |
| D4 | The landing page is a page of the site, in Scala with the browser's DSL |
| D5 | Ember and the application are pilots on copies under `pilot/`, their change a patch, their suites the acceptance. Their repositories move on their owner's word |
| D6 | The sample gets a JavaFX view over the unchanged shared module |
| D7 | 1.0 is prepared, not published: the family's publishing settings, checked with `publishLocal`; the upload is the owner's, after the family's |

**1.0 as prepared (D7).** `build.sbt` has the POM's metadata (description, home page, SCM, developer without an e-mail
address, MIT, `early-semver`, no repositories), `publishTo` (`localStaging` for a release, Central's snapshots for a
snapshot), sbt-pgp 2.4.0 with the GnuPG of `GPG_COMMAND` or the Windows default, the list `publishedProjects` and the
aliases `publishAllLocal` and `publishAllSigned`. `LICENSE` (MIT), `CHANGELOG.md` (1.0.0, unreleased, its modules by
phase), `README.md` (the modules, the build) and `docs/release.md` (the procedure, as Validation's) are new;
`scripts/publish-central.ps1` is Validation's with this project's names. `publishAllLocal` published the 23 artifacts
into the local Ivy repository; their POMs carry the description, the SCM, the developer, the licence and the version
scheme. Nothing was signed, staged, tagged or uploaded. `docs/release.md`, section 3, lists what has to hold first:
the siblings on Central at 1.0, the builds' snapshot versions replaced, Reflection's fix of XR-UI10 in the version used,
the checks green, and the line endings decided (F13).

## 5. Findings

The findings of steps 1 to 7 are in `pilot-notes.md` (F1 to F10, R1 to R4) and `status.md` (F11 to F13); in short:

| | Finding | Where it went |
|---|---|---|
| F1 | `ui.json` had no counterpart in the guide or the rule | the guide's section 5, the rule's `json` case |
| F2 | 1.1.7's mapper read an unknown `@type` as the declared class; the family refused it, and the service root of the application depends on it | XR-UI11, built in the JSON mapper on the owner's word (926e8fe): `InputRules.unknownType`, `UnknownType.Declared` |
| F3 | A property named `@type` is a `BindingException` in the family | the pilot drops it; the guide says so |
| F4 | Two concrete classes in a hierarchy make a position polymorphic | the guide |
| F5 | The family writes empty and absent values as `null` where the old frontend wrote them out | the guide; the server of the application accepts both |
| F6 | `flatMap` on a holder: Property has none | the rule reports it, `computed` takes its place |
| F7 | A lambda returned where `Disposable` is declared | R3, fixed in the rule |
| F8 | Element methods on helpers typed `AbstractComponent` | reported by the rule; by hand |
| F9 | 1.x derived a JSON schema at any call site; the family describes `@reflect` roots | the rule's `json` case, the guide |
| F10 | 1.1.7's virtual component became an element with an empty tag | R4 in the rule; the kernel refuses an empty tag name |
| F11 | Scala.js 1.23.0's incremental linker in a long-lived sbt server wrote a corrupt source map | `sbt --server shutdown` before linking the site; not reported upstream |
| F12 | The site needs ES2018 or later (`(?m)` in ember's Markdown codec) | the site links ES2021; the migration guide, section 1 |
| F13 | Without a `.gitattributes` a Windows checkout renders the site's multi-line literals with CRLF | **open, the owner's** (section 6) |
| R1 to R4 | Rule fixes found by the application's pilot | each in the rule with its fixture |

New in step 8:

* **F14. The Playwright configuration of the browser tests names WebKit.** `npm/browser-tests` runs with
  `--project=chromium --project=firefox`, as before; ember's suite failed 312 tests at WebKit's launch. WebKit is not
  installed on this machine (section 6).
* **F15. The release needed nothing new.** `publishAllLocal` needed nothing beyond the family's settings; Scaladoc
  needs the 4 GB of `.jvmopts`, which the build has since step 7.

## 6. Open, for the owner

* **The repository's line endings (F13).** The family's answer is CDI's `.gitattributes` with `* text=auto eol=lf`.
  With it a Windows checkout renders the site like this one; without it the site's `/editor` page differs from 1.1.7's
  by 13 carriage returns, which `site/test/site.mjs` tolerates as `intended`. Adding it normalises the files of the
  working tree on the next checkout, so it is a decision for the owner and not done here.
* **WebKit for Playwright.** Installing it is a download (`npx playwright install webkit`). Until then both suites run
  in Chromium and Firefox.
* **The publication.** As `docs/release.md` says: after the family's, signed and uploaded by the owner.

## 7. The suites

Every suite with `Test/testFull`, one project after the other, after the last change to the kernel; 0 failed in each:

| Suite | Suites | Tests | Was (UI5) |
|---|---|---|---|
| `forms`, `formsJS` | 2 and 2 | 10 and 10 | the same |
| `cdi`, `cdiJS` | 1 and 2 | 5 and 6 | the same |
| `rest`, `restJS` | 1 and 1 | 5 and 5 | the same |
| `ssrJS` | 20 | 104 | 19, 102 |
| `browser-routerJS` | 9 | 46 | 43 |
| `browser-viewportJS` | 3 | 19 | 18 |
| `browser-controlsJS` | 21 | 181 | 180 |
| `browser-formsJS` | 8 | 48 | the same |
| `browser-webauthnJS` | 4 | 16 | the same |
| `javafx` | 10 | 43 | the same |
| `javafx-controls`, `-richtext`, `-terminal` | 11, 1, 2 | 27, 2, 5 | as UI3 |
| `sample-javafx` | 1 | 5 | new |
| `siteJS` | 1 | 18 | new |
| `testkitNative` | | 100 | |

| Check | Result |
|---|---|
| `tier0Check` | JVM, Node.js, Scala Native: identical to the golden file (1,072 lines) |
| `tier1Check` | the string backend, 99 checks, 0 failed |
| `scanCheck`, `markupCheck` | pass; B-UI3 47 of 49 states identical, 2 intended |
| `sampleCheck` | 21 checks on the JVM and Node.js, 0 failed |
| `rulesCheck` | 9 of 9 fixtures as expected |
| `siteCheck` | passes (18 tests of the server render) |
| `npm/browser-tests`, Playwright | 82 of 82 in Chromium and Firefox |
| `site/test`, Playwright | 273 of 273 in Chromium and Firefox |
| `publishAllLocal` | 23 artifacts |
| JCommander on the port | `Test/testFull` 127 passed, 1 canceled; `cdiValidate` 103 beans, 0 errors; `nativeImageSmoke` passed |

## 8. How to repeat

From PowerShell in the repository, with the family's artifacts in `~/.ivy2/local` (JSON mapper at `926e8fe` or later,
Reflection 1.0.1-SNAPSHOT with `0f3c37d`):

```powershell
sbt --server "Test/testFull"
```

```powershell
$env:LLVM_BIN='C:/Program Files/LLVM/bin'; sbt --server "tier0Check; tier1Check; scanCheck; sampleCheck; markupCheck; rulesCheck; siteCheck"
```

```powershell
sbt --server shutdown; sbt --server "browser-testsJS/fastLinkJS; siteJS/fastLinkJS"
```

```powershell
cd npm/browser-tests; $env:EMBER_FIREFOX_CHANNEL='moz-firefox'; node ..\..\node_modules\@playwright\test\cli.js test --project=chromium --project=firefox --reporter=line
```

```powershell
cd site; $env:EMBER_FIREFOX_CHANNEL='moz-firefox'; npx playwright test
```

B-U1b:

```powershell
sbt --server "size-plainJS/fullLinkJS; size-mapperJS/fullLinkJS"; cd u0/family; node tools/sizes.mjs ui8-plain ui8-mapper --base ui8-plain
```

The pilots are rebuilt as `pilot/README.md` says; JCommander from `pilot/jcommander` with `CMAKE` set to the CMake of
JCommander's `target/native-tools`, then `sbt --server "Test/testFull; cdiValidate; nativeImageSmoke"`.

## 9. Next

With UI8 MS8 is reached as far as a session goes: Scala EE UI 1.0 is built, checked and prepared. It is published with
the family, by the owner. UI6 and UI7, the Android and iOS rows, wait for S3 and S4 (22.2).
