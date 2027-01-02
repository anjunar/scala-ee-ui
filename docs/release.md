# Releasing Scala EE UI

For the owner: the steps that publish a release to Maven Central. They follow the family's other members
(`docs/release.md` in Scala EE Validation, Property and CDI). Nothing in the build publishes by itself, and nothing here
runs without the owner's credentials and key. No session signs, uploads, tags or pushes (UI8, D7).

The owner's plan (2026-12-05): the Scala EE family is published to Maven Central **together, once every member is at
1.0**. Until then the siblings come from the local Ivy repository.

## 1. What 1.0 contains

What phases UI1 to UI5 and UI8 built (`CHANGELOG.md`, ARCHITECTURE 22.1). Android and iOS (UI6, UI7) are not part of
1.0.

## 2. What the build has

| Item | Where |
|---|---|
| One version for every published artifact: a snapshot between releases; a release commit sets the release version and is tagged `v<version>`, the commit after it the next snapshot | `version.sbt` |
| The published artifacts: `scala-ee-ui-core`, `-testkit`, `-forms`, `-cdi`, `-rest` for the JVM and Scala.js; `-browser`, `-ssr`, `-browser-webauthn`, `-browser-router`, `-browser-viewport`, `-browser-controls`, `-browser-forms`, `-browser-testkit` for Scala.js and, since 1.2, for the JVM; since 2.1 `-charts` and `-browser-charts` for both; `-javafx`, `-javafx-controls`, `-javafx-richtext`, `-javafx-terminal` for the JVM; `scala-ee-ui-rules`, the Scalafix rule set (Scala 2.13, as Scalafix needs) | `publishedProjects` in `build.sbt` |
| What is not published | The Scala Native rows of the core and the test kit (Property publishes no Native rows, XR-UI1); the sample, the conformance programs, the benchmarks, the B-U1b pages, the test application and the documentation site | `publish / skip` in `build.sbt` |
| One command for all of them | `publishAllLocal` (into the local Ivy repository) and `publishAllSigned` (signed, into `target/sona-staging`) |
| POM metadata: description, home page, SCM (`https://github.com/anjunar/scala-ee-ui`), developer (`anjunar`, no e-mail address), `versionScheme := "early-semver"`, no repositories | `build.sbt`, `ThisBuild / ...` |
| The licence: MIT, the owner's choice for every member of the family; what is carried over from scalajs-ui and scala-jfx is the owner's own work under the same licence | `LICENSE`, `ThisBuild / licenses` |
| Signing: `sbt-pgp` 2.4.0 with the GnuPG of `GPG_COMMAND`, else `C:/Program Files/GnuPG/bin/gpg.exe`, else `gpg` | `project/plugins.sbt`, `build.sbt` |
| Staging: `publishTo` is sbt's `localStaging` (`target/sona-staging`) for releases, Central's snapshot repository for snapshots | `build.sbt` |
| The upload: zips `target/sona-staging`, uploads it to the Central Portal API, waits for its state; refuses snapshots and a checkout other than the clean tag `v<version>` | `scripts/publish-central.ps1`, ported from Validation |
| The API check of the family (ARCHITECTURE 18): the compatibility baselines (1.0.0) and their check, MiMa and TASTy-MiMa of the published libraries (2026-12-08) | `project/compatibility-baselines.txt`, `scripts/verify-compatibility.sh`, [compatibility.md](compatibility.md) |

What the owner already has for the family serves here as well: the verified namespace `com.anjunar` in the Central
Portal, the Portal user token (`SONATYPE_CENTRAL_USERNAME` and `SONATYPE_CENTRAL_PASSWORD`, or
`~/.sbt/sonatype_central_credentials`; never committed) and the GPG key.

## 3. Before the release

1. Every sibling this build names on Maven Central at 1.0: Reflection, Property, Validation, CDI, the JSON Mapper and
   JAX-RS (its api, client and mapper module), published by the owner with the rest of the family; `familyV` and
   `reflectionV` in `build.sbt` and the plug-ins in `project/plugins.sbt` set to the released versions instead of the
   snapshots. Reflection's fix after its tag (`0f3c37d`, ADR-030, XR-UI10), which the site and the sample need,
   is released as Reflection 1.0.1 together with 1.0.0 (decided by the owner on 2026-12-08), and every member of the
   family moves to 1.0.1 at once, so that no application mixes two Reflection releases. This build names
   `1.0.1-SNAPSHOT` since UI8; **on 2026-12-08 the whole family moved to it** (Reflection `510ca35` in the local Ivy
   repository, every sibling republished on it), and the checks of item 2 ran against the republished siblings: every
   suite with `testFull`, the sbt checks and `npm/browser-tests` (123 of 123 in Chromium, Firefox and WebKit) passed;
   `site/test` passed 341 of 344, the three B-UI3 comparisons of the calendar page failing on the date alone (1.1.7's
   pages in `u0/results/markup-117/ssr` were rendered on 2026-12-07 and mark that day as today, the site marks the
   day it runs). Left for the release: `reflectionV` and the Reflection plug-in drop `-SNAPSHOT` once Reflection's
   release commit sets 1.0.1.
2. The checks green, as `docs/ui8/report.md` section 2 lists them: every suite with `testFull`, `tier0Check`,
   `tier1Check`, `scanCheck`, `sampleCheck`, `markupCheck`, `rulesCheck`, `siteCheck`, both Playwright suites.
3. The repository's line endings: decided by the owner on 2026-12-07 (`docs/ui8/report.md`, F13), `.gitattributes`
   with `* text=auto eol=lf` as in Scala EE CDI (`96649a9`). Both Playwright suites run in Chromium, Firefox and WebKit
   since the same day (F14).
4. `scripts/verify-compatibility.sh` green (against the last commit: "no released baseline yet").

## 4. Releasing 1.0.0

**The release commit**, on `master`, when the owner asks for it:

1. `version.sbt`: `ThisBuild / version := "1.0.0"`; `CHANGELOG.md`'s heading `1.0.0` with the date.
2. Commit as "Release 1.0.0" and tag that commit `v1.0.0` (annotated). From then on the compatibility check builds its
   baseline from this tag.
3. The next commit sets `version.sbt` to the next snapshot (`1.0.1-SNAPSHOT` or `1.1.0-SNAPSHOT`).

**Publishing** (the owner), from PowerShell and a clean checkout of the tag:

```powershell
git checkout v1.0.0
```

```powershell
$env:LLVM_BIN='C:/Program Files/LLVM/bin'; sbt --server -batch "clean; publishAllSigned"
```

Inspect `target/sona-staging` (every artifact with `.jar`, `-sources.jar`, `-javadoc.jar`, `.pom` and an `.asc` per
file; the POM with the licence, SCM and developer), then

```powershell
pwsh -File scripts/publish-central.ps1 -SkipPublishSigned -PublishingType USER_MANAGED
```

and publish the deployment in the Portal's web interface. Central may stay in PUBLISHING longer than the script polls;
a timeout is not a failed release, so check the deployment's state and never upload twice.

## 5. Later releases

* Patch or minor: the same steps; `scripts/verify-compatibility.sh` must pass against every baseline, or the release is
  a major one ([compatibility.md](compatibility.md)). Once published, its version is added to
  `project/compatibility-baselines.txt`.
* Major: the list in `project/compatibility-baselines.txt` is replaced with the new major's first release once it is
  published.
* `CHANGELOG.md` gets a section per release before the tag.

## 1.1.0, released on 2026-12-13

The twelve members of the family were published together, on the owner's word: in a release clone the branch `1.1.x`,
the release commit and the tag `v1.1.0`, the signed bundle from that tag, the upload as `USER_MANAGED`, and the Portal's
release of each member after the ones it depends on. Every sibling and plug-in is named at 1.1.0. `1.1.x` goes on as
1.1.1-SNAPSHOT and `master` as 1.2.0-SNAPSHOT, both on the siblings' releases from Maven Central; `project/compatibility-baselines.txt` lists 1.1.0 from here on.

## 1.1.1, released on 2026-12-18

This member alone, on the owner's order, for JCommander: `FxRuntime.applicationIcons`. It is an addition, which
[compatibility.md](compatibility.md) gives to a minor release; it was proposed to the owner and released as 1.1.1, and it stays binary and TASTy
compatible with 1.0.0 and 1.1.0. The release commit and the tag `v1.1.1` are on `1.1.x`, which goes on as
1.1.2-SNAPSHOT; the bundle was uploaded from that tag as `AUTOMATIC`. `project/compatibility-baselines.txt` lists 1.1.1
from here on.

## 1.2.0, released on 2026-12-23

This member and `sbt-scala-ee-dev` 1.2.0, on the owner's order, for Scala EE Remote 0.9.0, which builds on the new module
`scala-ee-ui-remote`. It is built against the siblings' 1.1.0 and Scala EE Servlet 1.1.1. The release commit and the tag `v1.2.0` are on
`master`, which goes on as 1.3.0-SNAPSHOT; `1.2.x` begins at the tag, as 1.2.1-SNAPSHOT. The bundle was uploaded from the tag as
`USER_MANAGED` and published once Central had validated it. `project/compatibility-baselines.txt` lists 1.2.0 from here on.

## 1.3.0, released on 2026-12-23

This member alone, on the owner's order, for Scala EE Remote 0.10.0, which has a backend of its own and needs the two openings of
1.3 (ARCHITECTURE 16.11). It is built against the siblings' 1.1.0. `scala-ee-ui-remote` and `scala-ee-ui-remote-testkit` are published no
more. The release commit and the tag `v1.3.0` came to `master` with a pull request; `master` goes on as 1.4.0-SNAPSHOT, and `1.3.x` begins
at the tag once a fix needs it. The bundle was uploaded from the tag as `USER_MANAGED` and published once Central had validated it.
`project/compatibility-baselines.txt` lists 1.3.0 from here on.

## 1.4.0, released on 2026-12-24

This member, on the owner's order, for the sites of the Anjunar stack in one language: `RouterConfig.localeInPath` (ARCHITECTURE 12.7). Only
`scala-ee-ui-browser-router` has new code. It is built against the siblings' 1.1.0. The release commit came to `master` with a pull request and
was tagged `v1.4.0` after the merge; `master` goes on as 1.5.0-SNAPSHOT, and `1.4.x` begins at the tag once a fix needs it. The bundle was
uploaded from the tag as `USER_MANAGED` and published once Central had validated it. Scala EE Remote 0.10.1 is built with it.
`project/compatibility-baselines.txt` lists 1.4.0 from here on.

## 1.5.0, released on 2026-12-26

This member, on the owner's order, for Scala EE Remote 0.11.0: a form keeps nothing of a control that it has refused, and a server render says
which islands the page listens to (`data-ui-hears`, ARCHITECTURE 16.8). `scala-ee-ui-browser-forms`, `-forms` and `-ssr` have new code. It is
built against the siblings' 1.1.0. The release commit came to `master` with the pull request of the changes and was tagged `v1.5.0` after the
merge; `master` goes on as 1.6.0-SNAPSHOT, and `1.5.x` begins at the tag once a fix needs it. Before the upload Ember 3.9 and the docs library
ran unchanged against it. The bundle was uploaded from the tag as `USER_MANAGED` and published once Central had validated it.
`project/compatibility-baselines.txt` lists 1.5.0 from here on.

## 2.1.0, released on 2027-01-02

This member, on the owner's order, for the charts of Scala EE Remote 2.1.0 and the Anjunar stack: `scala-ee-ui-charts` and
`scala-ee-ui-browser-charts` are new, and SVG's elements are components of `scala-ee-ui-browser` (ARCHITECTURE 12.1, 12.10). It is built against
the siblings' 2.0.0. The release commit came to `master` with a pull request and was tagged `v2.1.0` after the merge; `master` goes on as
2.2.0-SNAPSHOT, and `2.1.x` begins at the tag once a fix needs it. The bundle was uploaded from the tag as `USER_MANAGED` and published once
Central had validated it. `project/compatibility-baselines.txt` lists 2.1.0 from here on.
