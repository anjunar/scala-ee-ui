// Scala EE UI (docs/ARCHITECTURE.md). Phase UI1: the neutral core and its test kit; phase UI2: the browser (22.1).
//
// core/         scala-ee-ui-core: the kernel (components, runtime, hosts, slots, detached children, cells), the DSL's
//               base, the statements, Context, TextValue and i18n, the dispatcher's and the error handler's interfaces,
//               the root's environment (5.1). Depends on Scala EE Property and on nothing else (5.3)
// testkit/      scala-ee-ui-testkit: the headless backend that records native operations, the manual dispatcher with
//               virtual time, the probe (18.3) and the conformance scenarios of 18.2
// conformance/  the Tier-0 program: the scenarios on the headless backend, the same program on the JVM, Node.js and
//               Scala Native, its log compared with conformance/golden/tier0.log (18.1); and the benchmark of B-UI1
// sample/       the sample application's shared module (22.4): the task board's model, view model, validated form and
//               REST interface; it names no type of Scala EE UI (5.3). sample-check renders it on the headless backend
//               and validates its form
// sample/server the sample's server in memory (sample-server, 1.1, A-U6): the resource class that implements the shared
//               trait, on JAX-RS's test kit, for sample-check and the JavaFX suite
// browser/      scala-ee-ui-browser (UI2): scalajs-ui 1.1.7's browser module on the core: DOM nodes and hosts, hydration,
//               the HTML elements and their DSL, the document head, Rendering, fetch, the mutation guard (12, 19.1)
// ssr/          scala-ee-ui-ssr: the string nodes and the server render, renderToString(Async), the server's head sink
// remote/       scala-ee-ui-remote (1.3): Remote's backend (16.2): the mirror of a page that runs on the server, the
//               recorder that writes its batches, the player that shows them in a browser, and a page's turns on the JVM.
//               No module a page is made of knows it (B-UI10)
// remote-testkit  scala-ee-ui-remote-testkit (1.3): a browser's window without a browser, which shows a page of a
//               server's and in which a test does what a user does (16.9). JVM
// remote-suites the forms' suites once more on Remote's backend, with the browser's part played (16.3)
// browser-webauthn  scala-ee-ui-browser-webauthn: 1.1.7's WebAuthn module, the passkey ceremony and its JSON
// browser-router    scala-ee-ui-browser-router: 1.1.7's router, its links and outlets, on the browser module
// browser-viewport  scala-ee-ui-browser-viewport: 1.1.7's viewport, its windows, overlays and notifications
// browser-controls  scala-ee-ui-browser-controls: 1.1.7's controls (tabs, carousel, calendar, tables, data grid, virtual
//                   lists) and the neutral part of its remote lists (control.data)
// forms/       scala-ee-ui-forms (UI4): the neutral form session, JVM and Scala.js: controls' state, binding by typed path
//               and by name, converters, checks, live validation's messages, the server's violations (11.3)
// browser-forms     scala-ee-ui-browser-forms: 1.1.7's form controls on scala-ee-ui-forms, the typed selectors (UI4)
// browser-testkit   scala-ee-ui-browser-testkit: test nodes and a test root for the browser modules' suites on Node.js
// markup/       B-UI3: S1's corpus on this kernel, its markup compared with 1.1.7's (markup/golden/markup-1.1.7.txt)
// sample/web    the sample's web view (sample-web), rendered on Node.js and hydrated in a browser
// sample/javafx the sample's JavaFX view (sample-javafx, UI8 D6): the same board in JavaFX's DSL, its suite on the FX thread
// browser-tests the test application of the Playwright suite in npm/browser-tests: 1.1.7's core fixture, the moves,
//               the sample, a page of the demo, the router's and the forms' hydrations, the statements' late mounts
//               (fastLinkJS into target/browser-tests)
// browser-bench B-UI4 and B-U5: U0's browser programs and its form on this kernel, linked into
//               u0/bench/target/browser-20 for u0/bench/tools/browser.mjs (label 20)
// browser-conformance  Tier 1 (18.1): the test kit's scenarios on the string, DOM and hydrating backends and on a page
//               that a player shows, a probe each
//
// Scala EE Property: the JVM and Scala.js rows from Maven Central. Its Scala Native rows are not
// published (Property's Q-P14, Q-P57; XR-UI1), so this build's Native rows compile Property's core sources from the
// neighbouring repository, read only, and are not published either. They exist to run Tier 0 on Scala Native.
//
// Checks (from PowerShell: sbt --server "..."; Scala Native needs LLVM, $env:LLVM_BIN = 'C:/Program Files/LLVM/bin'):
//   tier0Check   links and runs the conformance program on the JVM, on Node.js and as a Scala Native binary and compares
//                each log with conformance/golden/tier0.log; fails on a difference or on a line with FAIL
//   kernelBench  B-UI1: the benchmark on the three platforms (Scala.js fullLinkJS, Scala Native release-fast)
//   scanCheck    5.3, 18.4: the core's and the test kit's class files reference no type outside scala, java.lang,
//                java.util, java.math, Scala EE Property and Scala EE UI, and none of Remote (B-UI10); the core's JVM
//                row depends on Property alone; the sample's shared module names no type of Scala EE UI; no module a
//                page is made of knows Remote or holds a reactive value in an object (12.5)
//   sampleCheck  22.4: the sample's check program on the JVM and on Node.js
//   markupCheck  B-UI3: the corpus's markup on this kernel against markup/golden/markup-1.1.7.txt, on Node.js and the
//                JVM, whose markup has to be the same; then the same trees recorded and played (16.2)
//   markupBench  A-UI4: S1's server-render benchmark on this kernel, on Node.js and the JVM
//   tier1Check   Tier 1 for the browser's string backend, and for a page on a server that its player shows on string nodes,
//                on Node.js and the JVM; fails on a line with FAIL
//   rulesCheck   UI8: the rule set ScalaEeUi over its fixtures, compared with the expected files
//   siteCheck    UI8: the site's Scala suite and link, its starter linked, its JavaFX snippet compiled; then site/test
// The API check (18, docs/compatibility.md), from Git Bash: scripts/verify-compatibility.sh, MiMa and TASTy-MiMa of the
// published libraries against project/compatibility-baselines.txt.
// The Playwright suite, with Tier 1 for the DOM and the hydrating backend: browser-testsJS/fastLinkJS, then in
// npm/browser-tests
//   node ..\..\node_modules\@playwright\test\cli.js test
// in Chromium, Firefox and WebKit (Firefox through $env:EMBER_FIREFOX_CHANNEL = 'moz-firefox'; WebKit is Playwright's
// own build, `npx playwright install webkit`).

import com.jsuereth.sbtpgp.PgpKeys.gpgCommand
import org.scalajs.linker.interface.{ESVersion, ModuleKind}

import scala.sys.process.*

lazy val scalaV      = "3.9.0"
lazy val familyV     = "1.1.0"
lazy val scalafixV   = "0.14.9"
lazy val reflectionV = "1.1.0" // UI8, XR-UI10: ADR-030 of Reflection
// 1.1, A-U6 of the stack plan: JAX-RS 1.1's deferred calls of a service's trait (its A-RS10), and the JSON mapper's 1.1,
// which JAX-RS 1.1 builds on (its XR-RS3).
lazy val jaxRsV      = "1.1.0"
lazy val mapperV     = "1.1.0"
// UI8: the site's editor page is scalajs-ember's editor control (Q-U5), from ember's port on Scala EE UI. The site is not
// published, so this is the one place this build reads a library built on it.
lazy val emberV      = sys.props.getOrElse("site.ember.version", "2.0.0")

ThisBuild / organization  := "com.anjunar"
ThisBuild / scalaVersion  := scalaV
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")
ThisBuild / versionScheme := Some("early-semver")
ThisBuild / licenses      := List(License.MIT)
ThisBuild / homepage      := Some(uri("https://github.com/anjunar/scala-ee-ui"))
ThisBuild / organizationName     := "Anjunar"
ThisBuild / organizationHomepage := Some(uri("https://github.com/anjunar"))
// UI8, D7: the metadata of the published POMs (docs/release.md), as the family's other members have it: the repository's
// address on GitHub, its author, the licence. The project is MIT, the owner's choice for every member of the family; what
// is carried over from scalajs-ui and scala-jfx is the owner's own work under the same licence. No e-mail address is
// published.
ThisBuild / description := "Scala EE UI: one component kernel for the browser (server-side rendering and hydration) and JavaFX, on Scala EE Property, for Scala 3 on the JVM and Scala.js."
ThisBuild / scmInfo     := Some(ScmInfo(uri("https://github.com/anjunar/scala-ee-ui"), "scm:git:https://github.com/anjunar/scala-ee-ui.git"))
ThisBuild / developers  := List(Developer("anjunar", "Patrick Bittner", "", uri("https://github.com/anjunar")))
// Maven Central as in the family: a release's `publishSigned` (`publishAllSigned` below) stages into target/sona-staging,
// and scripts/publish-central.ps1 zips that bundle and uploads it through the Central Portal API with the owner's
// credentials. Nothing here runs without the owner (docs/release.md).
ThisBuild / pomIncludeRepository := { _ => false }
ThisBuild / publishMavenStyle    := true
ThisBuild / publishTo := {
  if (isSnapshot.value) Some("central-snapshots" at "https://central.sonatype.com/repository/maven-snapshots/")
  else localStaging.value
}
// Signing with the owner's GnuPG: GPG_COMMAND, else the Windows default installation, else gpg on the PATH.
Global / gpgCommand := {
  val windowsDefault = file("C:/Program Files/GnuPG/bin/gpg.exe")
  sys.env.get("GPG_COMMAND")
    .orElse(if (windowsDefault.exists()) Some(windowsDefault.getAbsolutePath) else None)
    .getOrElse("gpg")
}

// Reflection's api and runtime have to be of one release on every class path (its check F1), and the plug-in is
// reflectionV (project/plugins.sbt). On a JVM row it puts its runtime on the run-time class path only, so the family's
// 1.0.0 artifacts (Validation, JAX-RS's api, the annotations) left runtime 1.0.0 on the compile class path beside api
// reflectionV, and the check refused the sample's JVM row. The runtime and the api did not change in XR-UI10.
ThisBuild / dependencyOverrides ++= Seq(
  "com.anjunar" %% "scala-ee-reflection-api"     % reflectionV,
  "com.anjunar" %% "scala-ee-reflection-runtime" % reflectionV
)

/** Property's core sources, for the Scala Native rows only (XR-UI1). Read only. */
lazy val propertySources = file("../scala-ee-property/core/src/main/scala").getCanonicalFile

lazy val withProperty = Seq(libraryDependencies += "com.anjunar" %% "scala-ee-property" % familyV)
lazy val nativeRow = Seq(
  publish / skip := true,
  // The benchmark needs an optimised binary; Scala Native links in debug mode by default (S2, F7).
  nativeConfig ~= (_.withMode(scala.scalanative.build.Mode.releaseFast))
)

// The API check of the family (18; docs/compatibility.md): from 1.0.0 on, every release stays binary (MiMa) and TASTy
// (TASTy-MiMa) compatible with each published version of project/compatibility-baselines.txt until a major release, as in
// Scala EE Reflection, CDI and Validation. Until 1.0.0 is published, scripts/verify-compatibility.sh publishes the baseline
// from a commit into a scratch Ivy home. Checked are the published libraries: the JVM rows with both tools, the Scala.js
// rows with TASTy-MiMa. The rule set `rules` is not: an application names it in its Scalafix configuration and compiles
// nothing against it. The Scala Native rows are not published.

def compatibilityBaselines(root: File): Seq[String] =
  IO.readLines(root / "project" / "compatibility-baselines.txt").map(_.trim).filter(l => l.nonEmpty && !l.startsWith("#"))

// Not API: the code Reflection generates into a described module, its metadata classes (`C$$Reflection`) and its module
// class (`com.anjunar.scalaee.reflection.generated.<module>.Module`): Reflection's ABI, not this build's API (its 5.4).
// `private[ui]` members are private to the artifacts for TASTy-MiMa, and MiMa reads their Scala visibility: modules call
// each other's, so the artifacts of one release go together (docs/compatibility.md).
val generatedCode = Seq("*$$Reflection*", "com.anjunar.scalaee.reflection.generated.*")

/** MiMa and TASTy-MiMa of a JVM row against every baseline. */
lazy val jvmCompatibility: Seq[Setting[?]] = TastyMima.settings ++ Seq(
  mimaPreviousArtifacts := compatibilityBaselines((ThisBuild / baseDirectory).value)
    .map(v => organization.value % (moduleName.value + "_" + scalaBinaryVersion.value) % v).toSet,
  // MiMa compares the JAR, what is published, as TASTy-MiMa does: Reflection's pass writes its generated classes into a
  // class directory of its own, which MiMa's default, `Compile / classDirectory`, does not hold (Scala EE CDI's E-C52).
  mimaCurrentClassfiles := Def.uncached(fileConverter.value.toPath((Compile / packageBin).value).toFile),
  mimaBinaryIssueFilters ++= generatedCode.map(com.typesafe.tools.mima.core.ProblemFilters.exclude[com.typesafe.tools.mima.core.Problem](_)),
  TastyMima.tastyMiMaPreviousArtifacts := compatibilityBaselines((ThisBuild / baseDirectory).value)
    .map(v => organization.value % (moduleName.value + "_" + scalaBinaryVersion.value) % v).toSet,
  TastyMima.tastyMiMaProblemFilters          := generatedCode,
  TastyMima.tastyMiMaArtifactPrivatePackages := Seq("com.anjunar.scalaee.ui")
)

/** The same for the JVM rows of the browser's modules, which 1.2 published first (12.5): they have no earlier version. */
lazy val browserJvmCompatibility: Seq[Setting[?]] = jvmCompatibility ++ Seq(
  mimaPreviousArtifacts              ~= (_.filterNot(isBefore12)),
  TastyMima.tastyMiMaPreviousArtifacts ~= (_.filterNot(isBefore12))
)
def isBefore12(module: ModuleID): Boolean = module.revision.startsWith("1.0.") || module.revision.startsWith("1.1.")

/** What 1.3 publishes first, `scala-ee-ui-remote`: both of its rows have no earlier version. */
def isBefore13(module: ModuleID): Boolean = isBefore12(module) || module.revision.startsWith("1.2.")
lazy val since13: Seq[Setting[?]] = Seq(TastyMima.tastyMiMaPreviousArtifacts ~= (_.filterNot(isBefore13)))

/** TASTy-MiMa of a Scala.js row: the TASTy of the published `<name>_sjs1_3`. */
lazy val jsCompatibility: Seq[Setting[?]] = TastyMima.settings ++ Seq(
  TastyMima.tastyMiMaPreviousArtifacts := compatibilityBaselines((ThisBuild / baseDirectory).value)
    .map(v => organization.value % (moduleName.value + "_sjs1_" + scalaBinaryVersion.value) % v).toSet,
  TastyMima.tastyMiMaProblemFilters          := generatedCode,
  TastyMima.tastyMiMaArtifactPrivatePackages := Seq("com.anjunar.scalaee.ui")
)

/** The TASTy files of Reflection's generated metadata classes kept in the JAR of a described library, as Scala EE CDI
  * keeps them (its RR-35): Reflection's plugin leaves them out, but the generated class files keep their TASTy attribute,
  * and MiMa, which reads the TASTy a class file names, fails on a JAR without it. Only the JVM rows have such class files;
  * nothing of them reaches a Scala.js bundle.
  */
lazy val keepGeneratedTasty: Seq[Setting[?]] = Seq(
  Compile / packageBin / mappings := Def.uncached {
    val c     = fileConverter.value
    val kept  = (Compile / packageBin / mappings).value
    val paths = kept.map(_._2).toSet
    val tasty = kept.collect {
      case (file, path) if path.endsWith("$$Reflection.class") =>
        val cls = c.toPath(file)
        (cls.resolveSibling(cls.getFileName.toString.stripSuffix(".class") + ".tasty"), path.stripSuffix(".class") + ".tasty")
    }.collect { case (file, path) if java.nio.file.Files.exists(file) && !paths(path) => (c.toVirtualFile(file): HashedVirtualFileRef, path) }
    kept ++ tasty
  }
)

lazy val core = projectMatrix
  .in(file("core"))
  .withId("core")
  .settings(name := "scala-ee-ui-core")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility ++ withProperty)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ withProperty)
  .nativePlatform(scalaVersions = Seq(scalaV), settings = nativeRow :+ (Compile / unmanagedSourceDirectories += propertySources))

lazy val testkit = projectMatrix
  .in(file("testkit"))
  .withId("testkit")
  .dependsOn(core)
  .settings(name := "scala-ee-ui-testkit")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility)
  .nativePlatform(scalaVersions = Seq(scalaV), settings = nativeRow)

def platformSources(project: String, dir: String) =
  Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / project / "src" / "main" / dir

/** A suite that needs a JavaScript engine is in `src/test/scala-js`, one for the JVM in `scala-jvm`. */
def platformTests(project: String, dir: String) =
  Test / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / project / "src" / "test" / dir

lazy val conformance = projectMatrix
  .in(file("conformance"))
  .withId("conformance")
  .dependsOn(testkit)
  .settings(
    name                := "scala-ee-ui-conformance",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.conformance.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(platformSources("conformance", "scala-jvm")))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(scalaJSUseMainModuleInitializer := true, platformSources("conformance", "scala-js"))
  )
  .nativePlatform(scalaVersions = Seq(scalaV), settings = nativeRow :+ platformSources("conformance", "scala-native"))

lazy val sample = projectMatrix
  .in(file("sample/shared"))
  .withId("sample")
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name           := "scala-ee-ui-sample",
    publish / skip := true,
    // Reflection describes every class of the module (its default scope, All): Validation reads the form's constraints,
    // JAX-RS's client the trait's shape. TaskSync calls the trait through the client's deferred calls (1.1, A-U6).
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-property"      % familyV,
      "com.anjunar" %% "scala-ee-validation"    % familyV,
      "com.anjunar" %% "scala-ee-jax-rs-client" % jaxRsV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

// The sample's server in memory (1.1, A-U6): `MemoryTaskApi` implements the shared trait as a resource class would, and
// `TaskServer` puts it on JAX-RS's test kit, whose client sends in the same process, the same on the JVM and on Node.js.
lazy val sampleServer = projectMatrix
  .in(file("sample/server"))
  .withId("sample-server")
  .dependsOn(sample)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name           := "scala-ee-ui-sample-server",
    publish / skip := true,
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-jax-rs-testkit"     % jaxRsV,
      "com.anjunar" %% "scala-ee-jax-rs-json-mapper" % jaxRsV,
      "com.anjunar" %% "scala-ee-json-mapper"        % mapperV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

lazy val sampleProgram = projectMatrix
  .in(file("sample/check"))
  .withId("sample-check")
  .dependsOn(sample, sampleServer, testkit)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name                := "scala-ee-ui-sample-check",
    publish / skip      := true,
    reflectionScope     := ReflectionScope.Annotated,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.sample.check.Main"),
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-ee-validation-property" % familyV,
      // The client, its JSON layer and the mapper: the check makes the REST interface's deferred calls.
      "com.anjunar" %% "scala-ee-jax-rs-json-mapper" % jaxRsV
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

// Phase UI2: the browser (12.1). scalajs-ui 1.1.7's core without its kernel, on the core above; the string backend is
// its own module (5.1). Since 1.2 they have a JVM row, on which a server renders pages (12.5): the same sources, with the
// engine they run on in `scala-js` and `scala-jvm`.
lazy val scalajsDomV = "2.8.1"

// The browser's types on the JVM: the facades of scalajs-dom and `js.*` are ordinary class files in the Scala.js
// artifacts, so an event handler compiles for the server as well, which never calls it. Neither artifact comes with what
// it needs to be linked, which is nothing for a JVM.
lazy val scalajsLibraryV = "1.23.0"
lazy val browserTypes = Seq(
  libraryDependencies ++= Seq(
    "org.scala-js" % "scalajs-dom_sjs1_3"   % scalajsDomV,
    "org.scala-js" % "scalajs-library_2.13" % scalajsLibraryV
  ).map(_.excludeAll(ExclusionRule("org.scala-lang"), ExclusionRule("org.scala-js")))
)

/** The JVM row of a browser module. */
lazy val browserJvm: Seq[Setting[?]] = browserJvmCompatibility ++ browserTypes

lazy val browser = projectMatrix
  .in(file("browser"))
  .withId("browser")
  .dependsOn(core)
  .settings(name := "scala-ee-ui-browser")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm :+ platformSources("browser", "scala-jvm"))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ Seq(
      libraryDependencies += "org.scala-js" %% "scalajs-dom" % scalajsDomV,
      platformSources("browser", "scala-js")
    )
  )

// 1.1.7's unit suites of its core, carried over onto this kernel (MS5), run here on Node.js: they render with the
// string backend, as they did with 1.x's SsrCursor. The remote lists' suites go with the lists to scala-ee-ui-rest
// (UI5), the holders' suites are Scala EE Property's.
lazy val scalatestV = "3.2.19"

lazy val ssr = projectMatrix
  .in(file("ssr"))
  .withId("ssr")
  .dependsOn(browser, testkit % Test, browserTestkit % "test->compile;test->test")
  .settings(name := "scala-ee-ui-ssr")
  .jvmPlatform(
    scalaVersions = Seq(scalaV),
    settings = browserJvm ++ browserModule ++ Seq(platformSources("ssr", "scala-jvm"), platformTests("ssr", "scala-jvm"))
  )
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ browserModule ++ Seq(platformSources("ssr", "scala-js"), platformTests("ssr", "scala-js"))
  )

// The breadth of UI2 (22.1): scalajs-ui 1.1.7's other modules, carried over (19) as scala-ee-ui-browser-*, each with
// its suites. WebAuthn needs nothing of the UI, as in 1.x: the browser's ceremony and its JSON, on scalajs-dom alone.
lazy val browserWebAuthn = projectMatrix
  .in(file("browser-webauthn"))
  .withId("browser-webauthn")
  .settings(name := "scala-ee-ui-browser-webauthn")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm) // for handlers that name it; nothing of it runs there
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ browserModule ++ Seq(
      libraryDependencies += "org.scala-js" %% "scalajs-dom" % scalajsDomV,
      platformTests("browser-webauthn", "scala-js")
    )
  )

// 1.1.7's router, viewport and controls on the browser module. The suites render on Node.js with the string backend or
// with test nodes of their own, as 1.x's did with its test cursors.
lazy val browserModule = Seq(libraryDependencies += "org.scalatest" %% "scalatest" % scalatestV % Test)

// Browser nodes without a DOM for those suites (`TestRoot`, `TestElement`): 1.x's test cursors' nodes, without the cursor.
// Published: a library's suites need it as well, since a render root of its own cannot be written outside `ui` (UI8).
lazy val browserTestkit = projectMatrix
  .in(file("browser-testkit"))
  .withId("browser-testkit")
  .dependsOn(browser)
  .settings(name := "scala-ee-ui-browser-testkit")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm ++ browserModule)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ browserModule)

lazy val browserRouter = projectMatrix
  .in(file("browser-router"))
  .withId("browser-router")
  .dependsOn(browser, ssr % Test, browserTestkit % "test->compile;test->test")
  .settings(
    name := "scala-ee-ui-browser-router",
    // The macros of the page contracts (12.7) are checked where the suites use them.
    Test / scalacOptions += "-Xcheck-macros"
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm ++ browserModule)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ browserModule :+ platformTests("browser-router", "scala-js"))

lazy val browserViewport = projectMatrix
  .in(file("browser-viewport"))
  .withId("browser-viewport")
  .dependsOn(browser, ssr % Test, browserTestkit % "test->compile;test->test")
  .settings(name := "scala-ee-ui-browser-viewport")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm ++ browserModule)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ browserModule :+ platformTests("browser-viewport", "scala-js"))

// 1.1.7's controls, with the neutral part of its remote lists (control.data, D11); the REST loader is UI5's. As in 1.x
// it knows no router: a crawlable collection reads the path from the context the router provides. The calendar works
// with java.time in the browser as well.
lazy val scalaJavaTimeV = "2.6.0"

lazy val browserControls = projectMatrix
  .in(file("browser-controls"))
  .withId("browser-controls")
  .dependsOn(browser, browserViewport, ssr % Test, browserTestkit % "test->compile;test->test")
  .settings(name := "scala-ee-ui-browser-controls")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm ++ browserModule :+ platformSources("browser-controls", "scala-jvm"))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ browserModule ++ Seq(
      libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % scalaJavaTimeV,
      platformSources("browser-controls", "scala-js"),
      platformTests("browser-controls", "scala-js")
    )
  )

// Remote's backend (16.2): the fourth of the browser's node abstraction, and the player that shows what it recorded. Its
// suites play on the string backend's nodes, on Node.js and on the JVM, whose row carries a page's turns.
lazy val remote = projectMatrix
  .in(file("remote"))
  .withId("remote")
  .dependsOn(browser, ssr % Test, browserControls % Test, browserForms % Test, browserRouter % Test)
  .settings(name := "scala-ee-ui-remote")
  .jvmPlatform(
    scalaVersions = Seq(scalaV),
    settings = browserJvm ++ since13 ++ browserModule ++ Seq(
      mimaPreviousArtifacts ~= (_.filterNot(isBefore13)),
      platformSources("remote", "scala-jvm"),
      platformTests("remote", "scala-jvm")
    )
  )
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ since13 ++ browserModule :+ platformSources("remote", "scala-js")
  )

// A window for a page's tests (16.9): it stands in for LivePageView where there is no browser. A page on a server is
// the JVM's, and so is this.
lazy val remoteTestkit = projectMatrix
  .in(file("remote-testkit"))
  .withId("remote-testkit")
  .dependsOn(remote, browserControls % Test, browserForms % Test, browserRouter % Test)
  .settings(name := "scala-ee-ui-remote-testkit")
  .jvmPlatform(
    scalaVersions = Seq(scalaV),
    settings = browserJvm ++ since13 ++ browserModule :+ (mimaPreviousArtifacts ~= (_.filterNot(isBefore13)))
  )

// The neutral form session (5.1, 11.3; UI4): what 2.0's sections 7 and 8 decided, below the platforms. Reflection's
// plug-in describes the classes marked @reflect (the suites' models) and, on Scala.js, lists the described modules of
// the linked test program.
lazy val forms = projectMatrix
  .in(file("forms"))
  .withId("forms")
  .dependsOn(core, testkit % Test)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(keepGeneratedTasty)
  .settings(
    name            := "scala-ee-ui-forms",
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies ++= Seq(
      "com.anjunar"   %% "scala-ee-property-path"       % familyV,
      "com.anjunar"   %% "scala-ee-property-resolution" % familyV,
      "com.anjunar"   %% "scala-ee-validation"          % familyV,
      "com.anjunar"   %% "scala-ee-validation-property" % familyV,
      "org.scalatest" %% "scalatest"                    % scalatestV % Test
    )
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility ++ Seq(platformSources("forms", "scala-jvm")))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ Seq(
      platformSources("forms", "scala-js"),
      libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % scalaJavaTimeV
    )
  )


// UI5 (11.2, 11.4): the container in the tree and the calls of a component, below the platforms (5.1). Both declare
// beans, so the container's plug-in describes them; the application module assembles the deployment (2.0, 10.2).
lazy val cdi = projectMatrix
  .in(file("cdi"))
  .withId("cdi")
  .dependsOn(core, forms, testkit % Test)
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(keepGeneratedTasty)
  .settings(
    name                          := "scala-ee-ui-cdi",
    reflectionScope               := ReflectionScope.Annotated,
    ReflectTest / reflectionScope := ReflectionScope.Annotated,
    libraryDependencies ++= Seq(
      "com.anjunar"   %% "scala-ee-validation-cdi"      % familyV,
      "com.anjunar"   %% "scala-ee-validation-property" % familyV,
      "org.scalatest" %% "scalatest"                    % scalatestV % Test
    ),
    // The suites start containers: the container's runtime on the test class path, which Scala.js links.
    libraryDependencies += "com.anjunar" %% "scala-ee-cdi-runtime" % familyV % Test
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ Seq(
    Test / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "cdi" / "src" / "test" / "scala-js",
    libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % scalaJavaTimeV))

lazy val rest = projectMatrix
  .in(file("rest"))
  .withId("rest")
  .dependsOn(core, forms, cdi, testkit % Test)
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(keepGeneratedTasty)
  .settings(
    name                          := "scala-ee-ui-rest",
    reflectionScope               := ReflectionScope.Annotated,
    ReflectTest / reflectionScope := ReflectionScope.Annotated,
    libraryDependencies ++= Seq(
      "com.anjunar"   %% "scala-ee-jax-rs-client"      % jaxRsV,
      "com.anjunar"   %% "scala-ee-jax-rs-json-mapper" % jaxRsV,
      "com.anjunar"   %% "scala-ee-json-mapper"        % mapperV,
      "org.scalatest" %% "scalatest"                   % scalatestV % Test
    ),
    libraryDependencies += "com.anjunar" %% "scala-ee-cdi-runtime" % familyV % Test
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility ++ Seq(platformSources("rest", "scala-jvm"), platformTests("rest", "scala-jvm")))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = jsCompatibility ++ Seq(
    platformSources("rest", "scala-js"),
    platformTests("rest", "scala-js"),
    libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % scalaJavaTimeV))

lazy val browserForms = projectMatrix
  .in(file("browser-forms"))
  .withId("browser-forms")
  .dependsOn(forms, browser, browserControls, browserViewport, ssr % Test, browserTestkit % "test->compile;test->test")
  // The suites' models are marked @reflect; on Scala.js the plug-in lists the described modules of the test program.
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(name := "scala-ee-ui-browser-forms", reflectionScope := ReflectionScope.Annotated)
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserJvm ++ browserModule ++ Seq(platformSources("browser-forms", "scala-jvm"), platformTests("browser-forms", "scala-jvm")))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = jsCompatibility ++ browserModule ++ Seq(platformSources("browser-forms", "scala-js"), platformTests("browser-forms", "scala-js"))
  )

// The suites of the browser's modules once more, with the page on a server (16.3): the forms' since UI's 1.3. Apart from
// `remote`, because their models need Reflection's plug-in, which the published module does without.
lazy val remoteSuites = projectMatrix
  .in(file("remote-suites"))
  .withId("remote-suites")
  .dependsOn(remote % "test->test", browserForms % "test->test")
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(name := "scala-ee-ui-remote-suites", publish / skip := true, reflectionScope := ReflectionScope.Annotated)
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = browserModule)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = browserModule)

// B-UI3 for the statements: S1's corpus on this kernel, its markup compared with 1.1.7's (markup/golden).
lazy val markup = projectMatrix
  .in(file("markup"))
  .withId("markup")
  .dependsOn(ssr, remote)
  .settings(
    name                := "scala-ee-ui-markup",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.markup.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(platformSources("markup", "scala-jvm")))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true, platformSources("markup", "scala-js")))

// The sample's web view (22.4): the task board in the browser's DSL, rendered by the server and hydrated (the slice).
lazy val sampleWeb = projectMatrix
  .in(file("sample/web"))
  .withId("sample-web")
  .dependsOn(sample, browser, cdi, rest)
  // UI5: the data page's beans; the container's plug-in enables Reflection's.
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(
    name            := "scala-ee-ui-sample-web",
    publish / skip  := true,
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies += "com.anjunar" %% "scala-ee-validation-property" % familyV
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV))

// Tier 1 for the browser (18.1, 18.3): the test kit's portable scenarios on the string, DOM and hydrating backends through
// a probe each. `tier1Check` runs the string backend on Node.js and the JVM; the Playwright suite runs the other two. A
// page on a server and the browser that shows it (16.2) are two more, on string nodes and on the DOM.
lazy val browserConformance = projectMatrix
  .in(file("browser-conformance"))
  .withId("browser-conformance")
  .dependsOn(ssr, testkit, remote)
  .settings(
    name                := "scala-ee-ui-browser-conformance",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.browser.conformance.Tier1Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .jsPlatform(scalaVersions = Seq(scalaV), settings = Seq(scalaJSUseMainModuleInitializer := true))

// The Playwright suite's test application (npm/browser-tests): 1.1.7's core fixture on this kernel and the sample's
// slice, linked as an ES module into target/browser-tests. npm/browser-tests/server.mjs serves it and renders the
// sample's page with it on Node.js. It carries Tier 1 for the DOM and the hydrating backend (`tier1`).
lazy val browserTests = projectMatrix
  .in(file("browser-tests"))
  .withId("browser-tests")
  .dependsOn(ssr, sampleWeb, browserConformance, browserRouter, browserForms, markup)
  // The application module: Reflection gathers the descriptors of its dependencies here (the sample's form), and since
  // UI5 it assembles the container's deployment (the data page's beans), with the container's runtime on the class path
  // that Scala.js links.
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(
    name            := "scala-ee-ui-browser-tests",
    publish / skip  := true,
    reflectionScope := ReflectionScope.Annotated,
    // The CDI plug-in puts the container's runtime in Compile on Scala.js, which links Compile's class path (XR-UI9,
    // met by CDI on 2026-12-07; docs/ui5/report.md F2).
    cdiApplication  := true
  )
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(
      scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule)),
      Compile / fastLinkJS / scalaJSLinkerOutputDirectory := (ThisBuild / baseDirectory).value / "target" / "browser-tests",
      Compile / fullLinkJS / scalaJSLinkerOutputDirectory := (ThisBuild / baseDirectory).value / "target" / "browser-tests"
    )
  )

// --- UI3: scala-jfx on the core (13, 19.2). JVM only; OpenJFX 25 LTS at compile time (Q-UI11). ---

lazy val openJfxV = "25.0.5.1"

lazy val openJfxPlatform: String = {
  val os   = sys.props("os.name").toLowerCase(java.util.Locale.ROOT)
  val arch = sys.props("os.arch")
  val arm  = arch == "aarch64" || arch == "arm64"
  if (os.startsWith("windows")) if (arm) "win-aarch64" else "win"
  else if (os.startsWith("mac")) if (arm) "mac-aarch64" else "mac"
  else if (os.startsWith("linux")) if (arm) "linux-aarch64" else "linux"
  else sys.error(s"Unsupported OpenJFX platform: $os ($arch)")
}

/** The OpenJFX modules, platform-neutral for the POM and with this machine's native classes to run; `platformNeutralPom`
  * keeps the latter out of the POM.
  */
def openJfx(modules: String*): Seq[ModuleID] =
  modules.flatMap(m => Seq("org.openjfx" % m % openJfxV, ("org.openjfx" % m % openJfxV).classifier(openJfxPlatform)))

/** Leaves this machine's OpenJFX classes out of the POM: 1.0.0 named them, so that an application on Linux or macOS got
  * the JARs of Windows as well. The modules without a classifier stay; OpenJFX's own POMs choose the platform's.
  */
lazy val platformNeutralPom = pomPostProcess := { (node: scala.xml.Node) =>
  new scala.xml.transform.RuleTransformer(new scala.xml.transform.RewriteRule {
    override def transform(n: scala.xml.Node): Seq[scala.xml.Node] = n match {
      case e: scala.xml.Elem
          if e.label == "dependency" && (e \ "groupId").text == "org.openjfx" && (e \ "classifier").text == openJfxPlatform =>
        Nil
      case other => other
    }
  }).transform(node).head
}

/** scala-jfx's test settings: a forked JVM with JavaFX's native access and the header bar's preview (its 3.8). */
lazy val javafxModule = Seq(
  platformNeutralPom,
  libraryDependencies += "org.scalatest" %% "scalatest" % scalatestV % Test,
  Test / fork              := true,
  Test / parallelExecution := false,
  Test / javaOptions ++= Seq(
    "--enable-native-access=ALL-UNNAMED",
    "-Djavafx.enablePreview=true",
    "-Djavafx.suppressPreviewWarning=true"
  )
)

lazy val javafx = projectMatrix
  .in(file("javafx"))
  .withId("javafx")
  .dependsOn(core, testkit % Test)
  .settings(name := "scala-ee-ui-javafx")
  .jvmPlatform(
    scalaVersions = Seq(scalaV),
    settings = jvmCompatibility ++ javafxModule ++ Seq(
      libraryDependencies += "com.anjunar" %% "scala-ee-property-javafx" % familyV,
      libraryDependencies ++= openJfx("javafx-base", "javafx-graphics")
    )
  )

lazy val javafxControls = projectMatrix
  .in(file("javafx-controls"))
  .withId("javafx-controls")
  .dependsOn(javafx % "compile->compile;test->test")
  .settings(name := "scala-ee-ui-javafx-controls")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility ++ javafxModule ++ Seq(libraryDependencies ++= openJfx("javafx-controls")))

lazy val javafxRichtext = projectMatrix
  .in(file("javafx-richtext"))
  .withId("javafx-richtext")
  .dependsOn(javafxControls % "compile->compile;test->test")
  .settings(name := "scala-ee-ui-javafx-richtext")
  .jvmPlatform(
    scalaVersions = Seq(scalaV),
    settings = jvmCompatibility ++ javafxModule ++ Seq(libraryDependencies ++= openJfx("jfx-incubator-input", "jfx-incubator-richtext"))
  )

lazy val javafxTerminal = projectMatrix
  .in(file("javafx-terminal"))
  .withId("javafx-terminal")
  .dependsOn(javafxControls % "compile->compile;test->test")
  .settings(name := "scala-ee-ui-javafx-terminal")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = jvmCompatibility ++ javafxModule)

// The sample's JavaFX view (22.4, G7; UI8 D6): the shared module unchanged, bound by JavaFX's DSL. `sample-javafx/run`
// opens it; its suite drives it on the FX thread, locally and through TaskSync against a server in memory.
lazy val sampleJavafx = projectMatrix
  .in(file("sample/javafx"))
  .withId("sample-javafx")
  .dependsOn(sample, sampleServer % Test, javafxControls % "compile->compile;test->test")
  .settings(
    name                := "scala-ee-ui-sample-javafx",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.sample.javafx.Main"),
    run / fork          := true,
    run / javaOptions += "--enable-native-access=ALL-UNNAMED",
    libraryDependencies += "com.anjunar" %% "scala-ee-validation-property" % familyV
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = javafxModule)

// B-UI6: the JavaFX budgets (17.2), the program of spikes/b-ui6-baseline on this port. Run through `bench/b-ui6.ps1`.
lazy val javafxBench = projectMatrix
  .in(file("javafx-bench"))
  .withId("javafx-bench")
  .dependsOn(javafxControls)
  .settings(name := "scala-ee-ui-javafx-bench", publish / skip := true)
  .jvmPlatform(scalaVersions = Seq(scalaV))
  .settings(benchClasspath := Def.uncached {
    val conv = fileConverter.value
    val cp   = (Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
    val file = (ThisBuild / baseDirectory).value / "target" / "b-ui6" / "port.cp"
    IO.write(file, cp.mkString(java.io.File.pathSeparator))
    file
  })

lazy val coreJVM          = core.jvm(scalaV)
lazy val testkitJVM        = testkit.jvm(scalaV)
lazy val conformanceJVM    = conformance.jvm(scalaV)
lazy val conformanceJS     = conformance.js(scalaV)
lazy val conformanceNative = conformance.native(scalaV)
lazy val sampleJVM         = sample.jvm(scalaV)
lazy val sampleCheckJVM    = sampleProgram.jvm(scalaV)
lazy val sampleCheckJS     = sampleProgram.js(scalaV)
// B-UI4 in a browser: U0's programs on this core, linked where U0's harness (u0/bench/tools/browser.mjs, label 20) reads them,
// with the ES version 1.1.7's build and U0's bench link with (ES2021).
lazy val browserBench = projectMatrix
  .in(file("browser-bench"))
  .withId("browser-bench")
  .dependsOn(browser, browserForms)
  // B-U5's model is described for its form: the program is an application module.
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(name := "scala-ee-ui-browser-bench", publish / skip := true, reflectionScope := ReflectionScope.Annotated)
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(
      scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule).withESFeatures(_.withESVersion(ESVersion.ES2021))),
      Compile / fullLinkJS / scalaJSLinkerOutputDirectory :=
        (ThisBuild / baseDirectory).value / "u0" / "bench" / "target" / "browser-20"
    )
  )

// B-U1b on the product kernel (UI8, step 8): U0's plain page and its form page with validator and mapper
// (u0/family/pages), written in the browser's DSL, linked as U0 links them (ES modules, ES2021, fullLinkJS) into
// u0/family/target/pages/ui8-<id>, where U0's tools/sizes.mjs minifies and measures them.
def sizePage(id: String): Seq[Setting[?]] = Seq(
  name           := s"scala-ee-ui-size-$id",
  publish / skip := true,
  Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "browser-bench" / "pages" / "shared" / "src" / "main" / "scala",
  scalaJSUseMainModuleInitializer := true,
  scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule).withESFeatures(_.withESVersion(ESVersion.ES2021))),
  Compile / fullLinkJS / scalaJSLinkerOutputDirectory :=
    (ThisBuild / baseDirectory).value / "u0" / "family" / "target" / "pages" / s"ui8-$id"
)

lazy val sizePlain = projectMatrix
  .in(file("browser-bench/pages/plain"))
  .withId("size-plain")
  .dependsOn(browser)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = sizePage("plain"))

lazy val sizeMapper = projectMatrix
  .in(file("browser-bench/pages/mapper"))
  .withId("size-mapper")
  .dependsOn(browserForms)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = sizePage("mapper") :+ (libraryDependencies += "com.anjunar" %% "scala-ee-json-mapper" % familyV)
  )

// B-R1: what a browser loads for a page that runs on a server (16.2), measured minified and with gzip.
lazy val sizePlayer = projectMatrix
  .in(file("browser-bench/pages/player"))
  .withId("size-player")
  .dependsOn(remote)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = sizePage("player"))

// UI8: the documentation site (22.1, 19.3): 1.1.7's demo, moved here through the rule set (rules/) and finished by hand
// (docs/ui8/report.md). Rendered on Node.js and hydrated; site/server, site/tools and site/vite.config.js are the
// demo's own, read from scalajs-ui 1.1.7 (bd67654) and adapted.
lazy val site = projectMatrix
  .in(file("site"))
  .withId("site")
  .dependsOn(browser, ssr, browserRouter, browserViewport, browserControls, browserForms, browserWebAuthn)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(
    name            := "scala-ee-ui-site",
    publish / skip  := true,
    reflectionScope := ReflectionScope.Annotated,
    libraryDependencies += "com.anjunar" %% "scalajs-ember-control" % emberV,
    // site/site.config.json is the one source of the deployment path and the site's metadata (the demo's generator).
    Compile / sourceGenerators += Def.task {
      SiteConfigGenerator(
        (ThisBuild / baseDirectory).value / "site" / "site.config.json",
        (ThisBuild / baseDirectory).value / "target" / "site-config.override.json",
        (Compile / sourceManaged).value,
        streams.value.log
      )
    }.taskValue,
    // The landing page (D4) shows the starter in site/starter and the JavaFX snippet, and runs the starter's Counter as
    // its live example: the generator gives the page their text and fails when the starter names other versions.
    Compile / sourceGenerators += Def.task {
      val root = (ThisBuild / baseDirectory).value
      LandingSourcesGenerator(
        root / "site" / "starter",
        root / "site" / "snippets" / "javafx",
        LandingSourcesGenerator.Versions(
          // what a reader can fetch: a release names itself, a snapshot the last release
          release = if (version.value.endsWith("-SNAPSHOT")) compatibilityBaselines(root).last else version.value,
          scala = scalaV,
          scalaJs = """"sbt-scalajs"\s*%\s*"([^"]+)"""".r
            .findFirstMatchIn(IO.read(root / "project" / "plugins.sbt"))
            .map(_.group(1))
            .getOrElse(sys.error("project/plugins.sbt names no sbt-scalajs")),
          sbt = sbtVersion.value
        ),
        (Compile / sourceManaged).value
      )
    }.taskValue,
    Compile / unmanagedSources += (ThisBuild / baseDirectory).value / "site" / "starter" / "src" / "main" / "scala" / "example" / "Counter.scala"
  )
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    // The demo's linker configuration (scalajs-ui 1.1.7's commonJsSettings): ES modules, ES2021, whose regular
    // expressions the editor's Markdown codec needs (`(?m)` is ES2018 to Scala.js; under the default ES2015 the editor
    // shows the linker's message in place of its view), and source maps relative to the folder each link writes, so
    // that the published map names no path of the machine that built it.
    settings = browserModule ++ Seq(
      scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule).withESFeatures(_.withESVersion(ESVersion.ES2021))),
      Compile / fastLinkJS / scalaJSLinkerOutputDirectory := (ThisBuild / baseDirectory).value / "site" / "target" / "vite" / "fastopt",
      Compile / fullLinkJS / scalaJSLinkerOutputDirectory := (ThisBuild / baseDirectory).value / "site" / "target" / "vite" / "fullopt",
      Compile / fastLinkJS / scalaJSLinkerConfig := (Compile / fastLinkJS / scalaJSLinkerConfig).value
        .withRelativizeSourceMapBase(Some((Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value.toURI)),
      Compile / fullLinkJS / scalaJSLinkerConfig := (Compile / fullLinkJS / scalaJSLinkerConfig).value
        .withRelativizeSourceMapBase(Some((Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value.toURI))
    )
  )

lazy val siteJS = site.js(scalaV)

// The landing page's starter (site/starter), built as a reader builds it, against this build's modules. Its base is not
// site/starter, so that sbt does not load the starter's own build.sbt into this build.
lazy val siteStarter = projectMatrix
  .in(file("site/starter-check"))
  .withId("site-starter")
  .dependsOn(browser)
  .settings(
    publish / skip                       := true,
    Compile / unmanagedSourceDirectories := Seq((ThisBuild / baseDirectory).value / "site" / "starter" / "src" / "main" / "scala"),
    Test / unmanagedSourceDirectories    := Nil
  )
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(scalaJSUseMainModuleInitializer := true, scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule)))
  )

// The landing page's JavaFX counter, compiled beside the starter so that the page shows code that compiles.
lazy val siteSnippets = projectMatrix
  .in(file("site/snippets/javafx"))
  .withId("site-snippets")
  .dependsOn(javafxControls)
  .settings(publish / skip := true)
  .jvmPlatform(scalaVersions = Seq(scalaV))

lazy val siteStarterJS   = siteStarter.js(scalaV)
lazy val siteSnippetsJVM = siteSnippets.jvm(scalaV)

// UI8: the rule set of 19.1 (scalajs-ui 2.0's ScalajsUi2 with this document's rows) as one Scalafix rule, ScalaEeUi.
// Scala 2.13, as Scalafix's rules are; published as scala-ee-ui-rules for an application's scalafixDependencies.
lazy val rules = project
  .in(file("rules"))
  .settings(
    name         := "scala-ee-ui-rules",
    scalaVersion := "2.13.18",
    libraryDependencies += "ch.epfl.scala" %% "scalafix-core" % scalafixV
  )

// rulesCheck's fixtures: rules/fixtures/cases/<case>/input.scala is copied into this project's sources, the rule runs over
// them as a file: rule, and the result is compared with expected.scala. The sources are 1.1.7's, so this project is never
// compiled; the rule is syntactic and needs no compile.
lazy val rulesFixtures = project
  .in(file("rules/fixtures"))
  .settings(
    scalaVersion                         := scalaV,
    publish / skip                       := true,
    Compile / unmanagedSourceDirectories := Seq(baseDirectory.value / "work"),
    Test / unmanagedSourceDirectories    := Nil
  )

lazy val markupJS              = markup.js(scalaV)
lazy val markupJVM             = markup.jvm(scalaV)
lazy val browserConformanceJS  = browserConformance.js(scalaV)
lazy val browserConformanceJVM = browserConformance.jvm(scalaV)

lazy val tier0Check  = taskKey[Unit]("Tier 0 on the JVM, Node.js and Scala Native, compared with conformance/golden/tier0.log")
lazy val kernelBench = taskKey[Unit]("B-UI1: the kernel's benchmark on the JVM, Node.js and Scala Native")
lazy val scanCheck   = taskKey[Unit]("5.3, 18.4: the class-file scan of the core and the test kit, and the core's dependencies")
lazy val sampleCheck  = taskKey[Unit]("22.4: the sample's check program on the JVM and Node.js")
lazy val markupCheck  = taskKey[Unit]("B-UI3 for the statements and a whole document: S1's corpus on this kernel, compared with 1.1.7's markup")
lazy val markupBench  = taskKey[Unit]("A-UI4 on Node.js: S1's server-render benchmark on this kernel")
lazy val benchClasspath = taskKey[File]("B-UI6: writes the bench's class path to target/b-ui6/port.cp, for bench/b-ui6.ps1")
lazy val tier1Check   = taskKey[Unit]("Tier 1 for the browser's string backend on Node.js and the JVM (18.1); the DOM and the hydrating backend run in the Playwright suite")
lazy val rulesPrepare = taskKey[Unit]("rulesCheck, step 1: the fixtures' inputs copied into rules/fixtures/work")
lazy val rulesCompare = taskKey[Unit]("rulesCheck, step 3: the rewritten fixtures compared with their expected files")
lazy val rulesCheck   = taskKey[Unit]("UI8: the rule set ScalaEeUi over its fixtures, compared with the expected files")
lazy val siteCheck    = taskKey[Unit]("UI8: the site's Scala suite and link, the starter linked as a reader builds it, the JavaFX snippet compiled; site/test is the Playwright suite")

/** The modules a page is made of, on the JVM: what a server runs for many visitors at once (12.5). */
lazy val serverModules = Seq(core, forms, cdi, rest, browser, ssr, browserRouter, browserViewport, browserControls, browserForms)
  .map(_.jvm(scalaV))

/** The entries of a corpus run, `scenario|step` with its markup, in order; a textarea's markup spans lines. */
def markupEntries(text: String): Seq[(String, String)] = {
  val from = text.indexOf("CMP|")
  if (from < 0) Nil
  else
    text.substring(from).split("\nCMP\\|").toSeq.map(_.stripPrefix("CMP|").stripSuffix("\n")).filter(_.nonEmpty).map {
      entry =>
        val parts = entry.split("\\|", 3)
        if (parts.length < 3) (entry, "") else (s"${parts(0)}|${parts(1)}", parts(2))
    }
}

/** Where 2.0's markup differs from 1.1.7's on purpose, with the reason; every other state must be identical. */
lazy val markupDeviations: Map[String, String] = Map(
  "stranger|add c" ->
    "F8: 1.1.7 put the new row's nodes after a component mounted behind the Foreach's back and the row before it; the positions come from the children list, as in S1",
  "stranger|add c, children" ->
    "the same order; the core's row class is Foreach's Row, 1.x's was ForeachItem (its anchors keep that name, D2)",
  "document|async" ->
    "JSON-LD's `<` is its Unicode escape, where 1.1.7 wrote `<\\/` for `</` only (the security review's UI-1)"
)

/** The states whose markup the player cannot have on string nodes. In a browser all are the same (markup.spec.mjs). */
lazy val playedDeviations: Map[String, String] = Map(
  "document|async" ->
    "the player writes a script's text as a text node, which a browser shows as it is and the string backend escapes"
)

/** Runs `main` with `args` on each platform and returns its output per platform; a non-zero exit fails. */
def runOn(
    platforms: Seq[(String, Seq[String])],
    log: Logger
): Seq[(String, String)] =
  platforms.map { case (name, cmd) =>
    val out  = new StringBuilder
    val code = Process(cmd).!(ProcessLogger(l => out.append(l).append('\n'), l => log.warn(s"[$name] $l")))
    if (code != 0) sys.error(s"$name exited with $code")
    name -> out.toString
  }

def jvmCommand(cp: Seq[java.io.File], main: String, args: Seq[String]): Seq[String] =
  Seq(sys.props("java.home") + "/bin/java", "-Xss4m", "-cp", cp.mkString(java.io.File.pathSeparator), main) ++ args

// UI8, D7: the published artifacts (docs/release.md), for the JVM and Scala.js where a module has both rows. The Scala
// Native rows are not published (XR-UI1); samples, programs, benchmarks and the site are not either.
lazy val publishedProjects = Seq(
  "core", "coreJS", "testkit", "testkitJS", "forms", "formsJS", "cdi", "cdiJS", "rest", "restJS",
  "browser", "browserJS", "ssr", "ssrJS", "browser-webauthn", "browser-webauthnJS", "browser-router", "browser-routerJS",
  "browser-viewport", "browser-viewportJS", "browser-controls", "browser-controlsJS", "browser-forms", "browser-formsJS",
  "browser-testkit", "browser-testkitJS", "remote", "remoteJS", "remote-testkit",
  "javafx", "javafx-controls", "javafx-richtext", "javafx-terminal",
  "rules"
)

lazy val root = project
  .in(file("."))
  .aggregate(
    (core.projectRefs ++ testkit.projectRefs ++ conformance.projectRefs ++ sample.projectRefs ++ sampleProgram.projectRefs ++
      browser.projectRefs ++ ssr.projectRefs ++ markup.projectRefs ++ sampleWeb.projectRefs ++ browserTests.projectRefs ++
      browserBench.projectRefs ++ sizePlain.projectRefs ++ sizeMapper.projectRefs ++ sizePlayer.projectRefs ++ browserConformance.projectRefs ++ browserWebAuthn.projectRefs ++
      browserRouter.projectRefs ++ browserViewport.projectRefs ++ browserControls.projectRefs ++ forms.projectRefs ++
      browserForms.projectRefs ++ browserTestkit.projectRefs ++ remote.projectRefs ++ remoteTestkit.projectRefs ++ remoteSuites.projectRefs ++ cdi.projectRefs ++ rest.projectRefs ++
      javafx.projectRefs ++ javafxControls.projectRefs ++ javafxRichtext.projectRefs ++ javafxTerminal.projectRefs ++ javafxBench.projectRefs ++
      sampleJavafx.projectRefs ++ site.projectRefs ++ siteStarter.projectRefs ++ siteSnippets.projectRefs :+ (rules: ProjectReference))*
  )
  .settings(
    name           := "scala-ee-ui",
    publish / skip := true,
    addCommandAlias("publishAllLocal", publishedProjects.map(_ + "/publishLocal").mkString(";", ";", "")),
    addCommandAlias("publishAllSigned", publishedProjects.map(_ + "/publishSigned").mkString(";", ";", "")),
    tier0Check := Def.uncached {
      val conv   = fileConverter.value
      val cp     = (conformanceJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _      = (conformanceJS / Compile / fastLinkJS).value
      val jsDir  = (conformanceJS / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val native = conv.toPath((conformanceNative / Compile / nativeLink).value).toFile
      val log    = streams.value.log
      val base   = (ThisBuild / baseDirectory).value
      val golden = base / "conformance" / "golden" / "tier0.log"
      val outDir = base / "target" / "tier0"
      IO.createDirectory(outDir)
      val main = "com.anjunar.scalaee.ui.conformance.Main"
      val results = runOn(
        Seq(
          "jvm"    -> jvmCommand(cp, main, Nil),
          "node"   -> Seq("node", (jsDir / "main.js").getAbsolutePath),
          "native" -> Seq(native.getAbsolutePath)
        ),
        log
      )
      results.foreach { case (name, text) => IO.write(outDir / s"tier0-$name.log", text) }
      if (!golden.exists()) {
        IO.write(golden, results.head._2)
        log.warn(s"golden file written from the JVM run: $golden; read it before trusting it")
      }
      val expected = IO.read(golden)
      val differing = results.filter { case (name, text) =>
        val same = text == expected
        log.info(s"$name: ${if (same) "identical to golden" else "DIFFERS from golden"} (${text.linesIterator.size} lines)")
        !same
      }
      val failed = results.flatMap { case (name, text) => text.linesIterator.filter(_.contains("FAIL")).map(l => s"$name: $l") }
      failed.foreach(l => log.error(l))
      if (differing.nonEmpty || failed.nonEmpty) sys.error("tier0Check failed")
    },
    kernelBench := Def.uncached {
      val conv   = fileConverter.value
      val cp     = (conformanceJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _      = (conformanceJS / Compile / fullLinkJS).value
      val jsDir  = (conformanceJS / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      val native = conv.toPath((conformanceNative / Compile / nativeLink).value).toFile
      val log    = streams.value.log
      val outDir = (ThisBuild / baseDirectory).value / "target" / "bench"
      IO.createDirectory(outDir)
      val main = "com.anjunar.scalaee.ui.conformance.Main"
      runOn(
        Seq(
          "jvm"    -> jvmCommand(cp, main, Seq("bench")),
          "node"   -> Seq("node", (jsDir / "main.js").getAbsolutePath, "bench"),
          "native" -> Seq(native.getAbsolutePath, "bench")
        ),
        log
      ).foreach { case (name, text) =>
        IO.write(outDir / s"bench-$name.log", text)
        log.info(s"== $name\n$text")
      }
    },
    scanCheck := Def.uncached {
      val conv = fileConverter.value
      val log  = streams.value.log
      val coreClasses    = (coreJVM / Compile / classDirectory).value
      val testkitClasses = (testkitJVM / Compile / classDirectory).value
      val _              = (testkitJVM / Compile / compile).value
      val sampleClasses  = (sampleJVM / Compile / classDirectory).value
      val _              = (sampleJVM / Compile / compile).value
      val serverJars     = serverModules.map(_ / Compile / packageBin).join.value.map(jar => conv.toPath(jar).toFile)
      val coreDeps = (coreJVM / Compile / externalDependencyClasspath).value
        .map(e => conv.toPath(e.data).getFileName.toString)
      val problems = Scans.neutral("scala-ee-ui-core", coreClasses, log) ++
        Scans.neutral("scala-ee-ui-testkit", testkitClasses, log) ++
        Scans.dependencies("scala-ee-ui-core", coreDeps, Seq("scala3-library_3", "scala-library", "scala-ee-property_3"), log) ++
        Scans.viewModel("scala-ee-ui-sample", sampleClasses, "com/anjunar/scalaee/ui/sample/", log) ++
        serverJars.flatMap(jar => Scans.server(jar.getName, jar, log))
      problems.foreach(p => log.error(p))
      if (problems.nonEmpty) sys.error("scanCheck failed")
    },
    sampleCheck := Def.uncached {
      val conv  = fileConverter.value
      val cp    = (sampleCheckJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _     = (sampleCheckJS / Compile / fastLinkJS).value
      val jsDir = (sampleCheckJS / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val log   = streams.value.log
      val outDir = (ThisBuild / baseDirectory).value / "target" / "sample"
      IO.createDirectory(outDir)
      val results = runOn(
        Seq(
          "jvm"  -> jvmCommand(cp, "com.anjunar.scalaee.ui.sample.check.Main", Nil),
          "node" -> Seq("node", (jsDir / "main.js").getAbsolutePath)
        ),
        log
      )
      results.foreach { case (name, text) =>
        IO.write(outDir / s"sample-$name.log", text)
        log.info(s"== $name\n$text")
      }
      val failed = results.flatMap { case (name, text) => text.linesIterator.filter(_.contains("FAIL")).map(l => s"$name: $l") }
      failed.foreach(l => log.error(l))
      if (results.map(_._2).distinct.size != 1) log.error("the JVM's and Node.js's logs differ")
      if (failed.nonEmpty || results.map(_._2).distinct.size != 1) sys.error("sampleCheck failed")
    },
    rulesPrepare := Def.uncached {
      val base  = (ThisBuild / baseDirectory).value / "rules" / "fixtures"
      val work  = base / "work"
      IO.delete(work)
      (base / "cases").listFiles().filter(_.isDirectory).foreach { c =>
        IO.copyFile(c / "input.scala", work / s"${c.getName}.scala")
      }
    },
    rulesCompare := Def.uncached {
      val base = (ThisBuild / baseDirectory).value / "rules" / "fixtures"
      val log  = streams.value.log
      val differing = (base / "cases").listFiles().filter(_.isDirectory).sortBy(_.getName).filter { c =>
        val actual   = IO.read(base / "work" / s"${c.getName}.scala").replace("\r\n", "\n")
        val expected = IO.read(c / "expected.scala").replace("\r\n", "\n")
        val same     = actual == expected
        log.info(s"${c.getName}: ${if (same) "as expected" else "DIFFERS"}")
        if (!same) log.error(s"== ${c.getName}, rewritten:\n$actual")
        !same
      }
      if (differing.nonEmpty) sys.error(s"rulesCheck failed: ${differing.map(_.getName).mkString(", ")}")
    },
    rulesCheck := Def.uncached(
      Def
        .sequential(
          rulesPrepare,
          (rulesFixtures / Compile / scalafix).toTask(" file:rules/src/main/scala/com/anjunar/scalaee/ui/rules/ScalaEeUi.scala"),
          rulesCompare
        )
        .value
    ),
    // What the landing page shows has to build: the starter (site/starter) and the JavaFX snippet. The Playwright suite in
    // site/test needs the site linked and a browser; it runs from site/ after this check (docs/ui8/plan.md, D3).
    siteCheck := Def.uncached(
      Def
        .sequential(
          (siteJS / Test / test).toTask(""),
          siteJS / Compile / fastLinkJS,
          siteStarterJS / Compile / fastLinkJS,
          siteSnippetsJVM / Compile / compile
        )
        .value
    ),
    markupCheck := Def.uncached {
      val _      = (markupJS / Compile / fastLinkJS).value
      val jsDir  = (markupJS / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val conv   = fileConverter.value
      val cp     = (markupJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val log    = streams.value.log
      val base   = (ThisBuild / baseDirectory).value
      val outDir = base / "target" / "markup"
      IO.createDirectory(outDir)
      val expected = markupEntries(IO.read(base / "markup" / "golden" / "markup-1.1.7.txt"))
      val runs     = runOn(
        Seq(
          "node" -> Seq("node", (jsDir / "main.js").getAbsolutePath),
          "jvm"  -> jvmCommand(cp, "com.anjunar.scalaee.ui.markup.Main", Nil)
        ),
        log
      )
      // The same trees in a page on a server, as the player shows them (16.2).
      val played   = runOn(
        Seq(
          "node" -> Seq("node", (jsDir / "main.js").getAbsolutePath, "played"),
          "jvm"  -> jvmCommand(cp, "com.anjunar.scalaee.ui.markup.Main", Seq("played"))
        ),
        log
      )
      var problems = 0
      runs.foreach { case (platform, text) =>
        IO.write(outDir / s"markup-2.0-$platform.txt", text)
        val actual = markupEntries(text).toMap
        var same   = 0
        expected.foreach { case (key, markup) =>
          actual.get(key) match {
            case Some(found) if found == markup => same += 1
            case Some(found) if markupDeviations.contains(key) =>
              log.info(s"$platform, $key: differs as intended (${markupDeviations(key)})\n  1.1.7: $markup\n  2.0:   $found")
            case Some(found) =>
              problems += 1
              log.error(s"$platform, $key: DIFFERS\n  1.1.7: $markup\n  2.0:   $found")
            case None =>
              problems += 1
              log.error(s"$platform, $key: MISSING")
          }
        }
        val extra = markupEntries(text).map(_._1).filterNot(expected.map(_._1).toSet)
        extra.foreach { key => problems += 1; log.error(s"$platform, $key: not in 1.1.7's run: ${actual(key)}") }
        log.info(s"B-UI3 (statements, document) on $platform: $same of ${expected.size} states identical to 1.1.7, ${markupDeviations.size} intended")
      }
      if (runs.map(_._2).distinct.size != 1) { problems += 1; log.error("the markup of Node.js and of the JVM differs") }
      played.foreach { case (platform, text) =>
        IO.write(outDir / s"markup-played-$platform.txt", text)
        val here   = markupEntries(text)
        val local  = markupEntries(runs.toMap.apply(platform))
        var differ = 0
        if (here.map(_._1) != local.map(_._1)) { differ += 1; log.error(s"played on $platform: other states than the server render's") }
        here.zip(local).foreach { case ((key, markup), (_, server)) =>
          if (markup != server && !playedDeviations.contains(key)) {
            differ += 1
            log.error(s"played on $platform, $key: DIFFERS\n  server: $server\n  played: $markup")
          }
        }
        problems += differ
        if (differ == 0) log.info(s"Remote on $platform: ${here.size - 1 - playedDeviations.size} of ${local.size - 1} states, recorded and played, identical to the server render, ${playedDeviations.size} intended")
      }
      if (played.map(_._2).distinct.size != 1) { problems += 1; log.error("the played markup of Node.js and of the JVM differs") }
      if (problems > 0) sys.error("markupCheck failed")
    },
    tier1Check := Def.uncached {
      val _      = (browserConformanceJS / Compile / fastLinkJS).value
      val jsDir  = (browserConformanceJS / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val conv   = fileConverter.value
      val cp     = (browserConformanceJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val log    = streams.value.log
      val outDir = (ThisBuild / baseDirectory).value / "target" / "tier1"
      IO.createDirectory(outDir)
      val runs = runOn(
        Seq(
          "string"     -> Seq("node", (jsDir / "main.js").getAbsolutePath),
          "string-jvm" -> jvmCommand(cp, "com.anjunar.scalaee.ui.browser.conformance.Tier1Main", Nil)
        ),
        log
      )
      runs.foreach { case (name, text) =>
        IO.write(outDir / s"tier1-$name.log", text)
        text.linesIterator.filter(_.contains("FAIL")).foreach(l => log.error(s"$name: $l"))
        text.linesIterator.filter(l => l.startsWith("# Tier 1") || l.endsWith(" failed")).grouped(2).foreach { l =>
          log.info(s"$name: ${l.mkString(", ")} (log in target/tier1)")
        }
      }
      // One log for each of the two backends.
      if (runs.exists { case (_, text) => text.contains("FAIL") || text.split(" checks, 0 failed", -1).length != 3 }) sys.error("tier1Check failed")
      if (runs.map(_._2).distinct.size != 1) sys.error("tier1Check failed: the logs of Node.js and of the JVM differ")
    },
    markupBench := Def.uncached {
      val _     = (markupJS / Compile / fullLinkJS).value
      val jsDir = (markupJS / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      val conv  = fileConverter.value
      val cp    = (markupJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val log   = streams.value.log
      runOn(
        Seq(
          "node" -> Seq("node", (jsDir / "main.js").getAbsolutePath, "bench"),
          "jvm"  -> jvmCommand(cp, "com.anjunar.scalaee.ui.markup.Main", Seq("bench"))
        ),
        log
      ).foreach { case (platform, text) =>
        text.linesIterator.filter(_.startsWith("BENCH|")).foreach(l => log.info(s"$platform: $l"))
      }
    }
  )
