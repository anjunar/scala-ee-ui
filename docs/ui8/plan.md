# Phase UI8: working plan

| | |
|---|---|
| Status | In progress, 2026-12-07. A working note, not a report; `docs/ui8/report.md` will be the report. Where the work stands at the handover: `status.md` |
| Order | the coordinator, after UI5: "Bitte mit UI8 weitermachen. Android und iOS sind laut Architektur für 1.0 nur experimentell, UI6 und UI7 kommen also danach." Under the owner's standing order to drive scala-ee-ui forward. Local commits and `publishLocal` without asking; nothing is pushed, nothing is published to Central, no repository of a sibling or of the application is changed |
| Content (22.1) | The rule set and the guides (19.1); the editor's return through ember; the documentation site with the landing page; one feature of the application as the pilot. This is 2.0's U6 and U7. Then 1.0 |
| Exit (22.1) | The pilot's diff; G1 to G10; the publication after the family's, signed and uploaded by the owner |

## Where the work stands

* **The rule set.** 2.0's `ScalajsUi2` (2.0, 14.2) was never written; scalajs-ui carries one unrelated Scalafix rule
  (`tools/scalafix/ShortenQualifiedNames.scala`) and no Scalafix in its build. 19.1 adds the cursor's rows and the
  packages. Scalafix 0.14.9 and its sbt 2 plug-in are in the machine's cache (JSON Mapper uses them); its test kit is
  not.
* **The documentation site** is 1.1.7's demo, `scala/scalajs-ui-demo` in scalajs-ui: 6,574 lines in 65 files, 63
  prerendered pages, with i18n, the router, the viewport, the controls, the forms and the editor's page. UI2 ported
  one page of it as a fixture and compared 47 markup states (B-UI3). The landing page is `npm/scalajs-ui-landing`, about
  1,400 lines of JavaScript, CSS and HTML written against the facade that ended with 1.x (2.0, Q-U17 **[D]**).
* **The editor** is `scala/scalajs-ui-editor` in scalajs-ui, 4,273 lines; it moves to scalajs-ember (Q-U5 **[D]**),
  whose 1.0.4 is compiled against scalajs-ui 1.x's core. In ember 57 files of nine modules import `ui.*` (`ember-ui`,
  `-toolbar`, `-integration`, `-standard`, `-forms`, `-browser`, `-browser-support`, `-code-highlighting`, `-demo`).
* **The application** is `anjunar/anjunar-stack`: 785 files import `ui.*`.
* **G7** asks for four view modules of the sample; there is the web view. Android and iOS are experimental rows after
  1.0 (the coordinator, from 22.2), so 1.0's G7 is the web view and a JavaFX view.

## Decisions (each goes into the report)

* **D1. The rule set first, proven on the demo.** The site is made by running the rule set over a copy of the demo;
  what the rules leave is done by hand and counted. That is G2's measure ("a page of the scalajs-ui demo ports with
  mechanical changes only", 3.1) on the whole demo, and the rule set gets a real consumer before the application.
* **D2. Syntactic Scalafix rules.** The rules run as `file:` rules through sbt-scalafix 0.14.9, as JSON Mapper runs its
  own; Scalafix's semantic rules need SemanticDB of the consumer's compile on 1.x, which a Scala 3 build gives only in
  part. What needs a type (a list's `+=`, `dispose()` on a handle) is reported with its location, the by-hand column of
  2.0's table. The rules are tested by a check of this build that applies them to fixtures and compares the result
  with expected files.
* **D3. The site is a module of this repository**, `site/`, rendered on Node.js and hydrated, with its own server and
  Playwright suite: every route rendered by the server, hydrated without a structural change, and its markup compared
  with 1.1.7's where 2.0 changes nothing (B-UI3).
  *As built:* `site/test`, run from `site/` with `npx playwright test` after `sbt --server siteJS/fastLinkJS`. The
  routes are AppRoutes.scala's, in the default locale, `/en` and `/de`. The project `server` checks the status, the
  routed page's markup against U0's prerendered 1.1.7 pages (`u0/results/markup-117/ssr`) and the starter's downloads;
  Chromium and Firefox check the hydration with a mutation observer, the console, and the landing page. "Without a
  structural change" holds on 16 of the 21 routes; four change what 1.1.7 changes too, the landing page what its table
  needs, each with its reason in `site/test/site.mjs`: a route that waits for its data is rendered anew by the router
  when the data arrives (`/table`, `/data-grid`, `/rendering`, 1.1.7's router), and a virtualized control drops its
  pager for crawlers and renders the rows of the real window (`/virtual-list`, and the landing page's table, which keeps
  the server's rows and cells). Where the markup differs from 1.1.7's on purpose, `intended` names the place.
* **D4. The landing page is a page of the site**, written in Scala with the browser's DSL (Q-U17 **[D]**): its designs,
  English and German, the live example and the starters; the JavaScript version stays in scalajs-ui, which is only
  read.
* **D5. Ember and the application are pilots on copies**, as JCommander was in UI3: a working copy under `pilot/`
  (ignored by git), the change as a patch in `pilot/`, their own suites as the acceptance. Their repositories move on
  their owner's word.
* **D6. The sample gets a JavaFX view** (`sample/javafx`) for G7, beside the web view, using the shared module
  unchanged.
* **D7. 1.0 is prepared, not published.** The publishing settings of the family (POM, signing, staging, as
  `docs/release.md` of the siblings describes), checked with `publishLocal`; the upload is the owner's, after the
  family's.

## Steps

1. The rule set in `rules/` with fixtures and `rulesCheck`.
2. The site: the demo copied through the rules, finished by hand, rendered and hydrated; its Playwright suite; the count
   of what was mechanical.
3. The landing page in Scala as a page of the site.
4. The guides in `docs/guide/`: getting started, the concepts, migrating from scalajs-ui 1.1.x and from scala-jfx.
5. The sample's JavaFX view.
6. Ember on a copy, its suites, the editor's page back in the site.
7. The application's pilot feature on a copy, its diff.
8. G1 to G10 checked; 1.0 prepared; report, architecture, memory.
