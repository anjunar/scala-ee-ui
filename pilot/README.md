# UI3's pilot: JCommander on scala-ee-ui-javafx

Phase UI3's acceptance (docs/ARCHITECTURE.md 19.2, 22.1) is JCommander's suites and its native image on this port.
JCommander's checkout (`C:\Users\Patrick\IdeaProjects\jcommander`) is only read; the pilot runs on two copies here.

| Folder | What |
|---|---|
| `jcommander-baseline/` | The checkout's working tree of 2026-12-07 (commit `e9c8bdb` with the owner's uncommitted changes of that day), unchanged, on scala-jfx 0.1.0-SNAPSHOT. The baseline of B-UI6's JCommander rows |
| `jcommander/` | The same tree, ported to scala-ee-ui 1.0.0-SNAPSHOT and scala-ee-property 1.0.0-SNAPSHOT |
| `jcommander.patch` | `diff -ruN jcommander-baseline jcommander`, sources only (23 files): what the port changes |

The two copies are not in the repository (`.gitignore`): they are another repository's sources. Since the baseline is a
working tree and not a commit, it cannot be had back from git alone; to make both again from the checkout as it is, in
PowerShell in this folder:

```powershell
robocopy ..\..\jcommander jcommander-baseline /E /XD target .git .bsp .sbt .idea .metals .bloop
robocopy ..\..\jcommander jcommander /E /XD target .git .bsp .sbt .idea .metals .bloop
```

and in Git Bash: `cd jcommander && patch -p1 < ../jcommander.patch`. A checkout that has moved on since may need the
patch's hunks by hand.

## Building and checking

The port needs this repository's modules in `~/.ivy2/local`: `sbt --server publishLocal` in the repository's root.
Then, in each copy:

```powershell
sbt --server "Test/testFull"         # 127 passed, 1 canceled (the symlink test), on both
sbt --server "cdiValidate"           # 103 beans, 0 errors, on both
$env:CMAKE = "C:\Users\Patrick\IdeaProjects\jcommander\target\native-tools\cmake-3.31.6-windows-x86_64\bin\cmake.exe"
sbt --server "nativeImageSmoke"      # target\native\JCommander.exe; "smoke test passed"
```

The native library is built with cmake from the checkout's own tool folder; `CMAKE` must be set in the shell that
starts the sbt server, and a restarted server needs it again. A run of the application needs `--config` with a file
in a temp folder, so that the owner's own config is not touched; `bench/b-ui6.ps1` does that.

# UI8's pilot: scalajs-ember on scala-ee-ui

Phase UI8's ember step (docs/ui8/plan.md, step 6; Q-U5) is scalajs-ember's suites on this port, with scalajs-ui 1.1.7's
editor (`scala/scalajs-ui-editor`) moved into ember as the module `scalajs-ember-control`. The checkout
(`C:\Users\Patrick\IdeaProjects\scala-ee\scala-ee-ui-ember`, the repository `anjunar/scala-ee-ui-ember`, called `scalajs-ember` until 2026-12-15) is only read; the pilot runs on two copies here.

| Folder | What |
|---|---|
| `ember-baseline/` | ember 1.0.4, commit `85a0b74`, from `git archive`, unchanged, on scalajs-ui 1.x |
| `ember/` | The same tree ported to scala-ee-ui 1.0.0 (the release; 1.0.0-SNAPSHOT until A-U4), version 2.0.0-SNAPSHOT, with `ember-control/` |
| `ember.patch` | `diff -ruN ember-baseline ember`, sources and the build's `project/` files: what the port changes, `ember-control/` as new files |

Since A-U4 (2026-12-08) the port is also a commit in the checkout: the local branch `2.0` of `scalajs-ember`
(`9d1e627`, on `85a0b74`), made from `ember/` with a temporary index, `material.ttf` included; the checkout's `master`
and working tree are untouched, and nothing is pushed.

To make both again, in Git Bash in this folder:

```sh
mkdir ember-baseline ember
git -C ../../scala-ee-ui-ember -c core.autocrlf=false archive 85a0b74 | tar -x -C ember-baseline
git -C ../../scala-ee-ui-ember -c core.autocrlf=false archive 85a0b74 | tar -x -C ember
cd ember && patch -p1 < ../ember.patch
```

The patch does not carry two things that are not sources: the browser harness's icon font
(`ember-integration/browser/material.ttf`, the site's `site/src/main/webapp/src/material.ttf`) and the framework's
component CSS in `ember-integration/browser/node_modules/@anjunar/scalajs-ui` (this repository's
`node_modules/@anjunar/scalajs-ui`, 1.1.7, the package the harness's `package.json` now names). Copy both; the other
`node_modules` are the checkout's.

## How the port was made

1. The rule set: `sbt --server "scalafix --no-cache ScalaEeUi"` over the copy, with `scala-ee-ui-rules` in
   `scalafixDependencies` and Scala 3.9.0, sbt 2.1.2 in the build. 62 files changed by the rule, 153 reports.
2. By hand: what the reports and the compiler named (docs/ui8/report.md counts it).
3. `ember-control/`: 1.1.7's editor sources, `ui/editor` moved to `ember/editor/control` and its package clause
   changed, then the rule, then by hand onto the forms of 2.0 (`FieldControl`, `checks`, `messages`).

## Building and checking

The port needs Scala EE UI 1.0.0 and `scala-ee-ui-rules` 1.0.0 in `~/.ivy2/local` (or from Central once released;
`-Dember.scalaEeUi.version=` picks another), and Scala EE Reflection's plug-in 1.0.1 (the control's suites describe
their form model). In `ember/`:

```powershell
sbt --server test                       # every module's suite; 1,390 on the baseline, 79 suites on the port
sbt --server "scalajs-ember-integration/fullLinkJS; scalajs-ember-profile-text/fullLinkJS; scalajs-ember-profile-markdown/fullLinkJS; scalajs-ember-profile-standard/fullLinkJS; scalajs-ember-integration/editorMetadata"
cd ember-integration/browser
$env:EMBER_FIREFOX_CHANNEL = "moz-firefox"; npm run verify
```

`sbt --server publishLocal` in `ember/` publishes 2.0.0-SNAPSHOT, which this repository's site reads for its editor
page (`emberV` in `build.sbt`). The version is not 1.0.4 on purpose: a copy published under the release's version would
shadow the release in `~/.ivy2/local` for every build on this machine.

# UI8's pilot and A-U4: the application's frontends

Phase UI8's pilot in the application (docs/ui8/plan.md, step 7; ARCHITECTURE 22.1) is anjunar-stack's shared frontend
(`platform/frontend`) and one feature's, media (`features/media/frontend`), on this port, with their suites as the
acceptance. The checkout (`C:\Users\Patrick\IdeaProjects\anjunar-stack`) is only read; the pilot runs on two copies here.
Since the stack plan's A-U4 (2026-12-08, `docs/evidence/E-UI18-ember-and-stack-editor.md`) the copy also has every
feature frontend that uses the editor ported, onto UI 1.0.0 and ember 2.0: blog, content, mail, offerings, profile,
schedule, shop and support, and user and newsletter, which blog and newsletter depend on.

| Folder | What |
|---|---|
| `anjunar-stack-baseline/` | anjunar-stack, commit `7ea314cd`, from `git archive`, unchanged, on scalajs-ui 1.1.7 |
| `anjunar-stack/` | The same tree; its build, the platform and media frontends (UI8) and ten feature frontends (A-U4) ported to scala-ee-ui 1.0.0 |
| `anjunar-stack.patch` | `diff -ruN` of the build files and the ported frontends' `build.sbt` and `src` against the baseline: what the port changes |

The copies keep the repository's name: the build refers to itself as `../anjunar-stack` (`build-support`). To make
both again, in Git Bash in this folder:

```sh
mkdir anjunar-stack-baseline anjunar-stack
git -C ../../anjunar-stack -c core.autocrlf=false archive 7ea314cd | tar -x -C anjunar-stack-baseline
git -C ../../anjunar-stack -c core.autocrlf=false archive 7ea314cd | tar -x -C anjunar-stack
cd anjunar-stack && patch -p1 < ../anjunar-stack.patch
```

In the patch a person's name, address and phone number are replaced by invented ones; `patch` refuses that one hunk of
`ProfileSectionsSpec.scala`.

Only these frontends are ported: the other features' frontends and the application's still name scalajs-ui 1.x, so
build and test only the ported ones in the copy.

## How the port was made

1. The build: sbt 2.1.2, Scala.js 1.23.0, sbt-scalafix, Scala EE Reflection's plug-in (`ReflectionScope.Annotated`)
   on each ported frontend; `build-support/Dependencies.scala` names this repository's modules (1.0.0),
   scalajs-ember-control 2.0.0-SNAPSHOT for the editor (ember's branch `2.0`), the family's mapper
   (`scala-ee-json-mapper`) for scalajs-ui-json and, for suites that render on the server, `scala-ee-ui-ssr`. The rule
   set is `scala-ee-ui-rules` 1.1.0-SNAPSHOT, this repository's `master`, which has the five rewrites A-U4 added.
2. The rule set: `sbt --server "platform-frontend/scalafix --no-cache ScalaEeUi; platform-frontend/Test/scalafix
   --no-cache ScalaEeUi; media-frontend/scalafix --no-cache ScalaEeUi; media-frontend/Test/scalafix --no-cache
   ScalaEeUi"`, and the same for each feature frontend.
3. By hand: what the reports and the compiler named (docs/ui8/report.md counts it for UI8, E-UI18 lists it for A-U4).

## Building and checking

The port needs this repository's modules 1.0.0, scalajs-ember-control 2.0.0-SNAPSHOT, the family's mapper and
Reflection's plug-in 1.0.1 in `~/.ivy2/local`. In `anjunar-stack/`:

```powershell
sbt --server "media-frontend/testFull; platform-frontend/testFull"
sbt --server "content-frontend/testFull; support-frontend/Test/compile; mail-frontend/testFull; profile-frontend/testFull; shop-frontend/testFull; offerings-frontend/testFull; schedule-frontend/testFull; user-frontend/testFull; blog-frontend/testFull; newsletter-frontend/testFull"
```

The platform's suite has 8 tests, the media's 2; the ten feature frontends have 130 (support has none); all pass. ApplicationStateSpec's first test reads a service root whose
modules this client does not know: the client's one mapper, `HttpJson.mapper`, reads an unknown or missing `@type` as
the declared class, as scalajs-ui-json did, with JSON Mapper's `UnknownType.Declared` (XR-UI11, json-mapper 926e8fe).
