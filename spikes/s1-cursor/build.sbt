// Spike S1 of phase UI0 (docs/ARCHITECTURE.md 7.6, 7.7, 22.1, A-UI1, A-UI3, A-UI4). Throwaway code.
//
// A copy of scalajs-ui 1.1.7's core (commit bd67654) and of its browser test application, with the build settings of
// scalajs-ui that concern them. The original repository is never changed. The question: can the `Cursor` parameter go
// from every signature, with the cursor obtained from the component in scope, while the core's suites and the
// Playwright tests of the core, among them the hydration tests, stay green?

import org.scalajs.linker.interface.{ESVersion, ModuleKind}

version      := "1.1.7-s1"
organization := "com.anjunar"
scalaVersion := "3.3.8"
exportJars   := false

lazy val commonJsSettings = Seq(
  scalaJSLinkerConfig := scalaJSLinkerConfig.value
    .withModuleKind(ModuleKind.ESModule)
    .withESFeatures(_.withESVersion(ESVersion.ES2021))
    .withSourceMap(true),
  Compile / fastLinkJS / scalaJSLinkerConfig :=
    (Compile / fastOptJS / scalaJSLinkerConfig).value
      .withRelativizeSourceMapBase(Some((Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value.toURI)),
  Compile / fullLinkJS / scalaJSLinkerConfig :=
    (Compile / fullOptJS / scalaJSLinkerConfig).value
      .withRelativizeSourceMapBase(Some((Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value.toURI))
)

lazy val uiCore = Project(id = "scalajs-ui-core", base = file("scala/scalajs-ui-core"))
  .enablePlugins(ScalaJSPlugin)
  .settings(
    name                                 := "scalajs-ui-core",
    publish / skip                       := true,
    Compile / doc / sources              := Seq.empty,
    libraryDependencies += "org.scala-js"  %% "scalajs-dom"   % "2.8.1",
    libraryDependencies += "org.scalatest" %% "scalatest"     % "3.2.19" % Test,
    libraryDependencies += "com.anjunar"   %% "scala-reflect" % "1.1.5"
  )
  .settings(commonJsSettings)

lazy val uiCoreBrowserTests =
  Project(id = "scalajs-ui-core-browser-tests", base = file("scala/scalajs-ui-core-browser-tests"))
    .enablePlugins(ScalaJSPlugin)
    .dependsOn(uiCore)
    .settings(commonJsSettings)
    .settings(
      publish / skip                                      := true,
      Compile / fullLinkJS / scalaJSLinkerOutputDirectory :=
        (LocalRootProject / baseDirectory).value / "target" / "core-browser-tests"
    )

lazy val root = Project(id = "s1-root", base = file("."))
  .aggregate(uiCore, uiCoreBrowserTests)
  .settings(publish / skip := true)

// A-UI3 and A-UI4: one corpus (compare/corpus) compiled against 1.1.7's core as released and against S1's.
// `original-core` reads the sources of the scalajs-ui checkout (commit bd67654) and never writes there.
lazy val originalCore = Project(id = "original-core", base = file("compare/original-core"))
  .enablePlugins(ScalaJSPlugin)
  .settings(
    publish / skip                       := true,
    Compile / doc / sources              := Seq.empty,
    Compile / unmanagedSourceDirectories := Seq(
      (LocalRootProject / baseDirectory).value / ".." / ".." / ".." / "scalajs-ui" / "scala" / "scalajs-ui-core" / "src" /
        "main" / "scala-3"
    ),
    libraryDependencies += "org.scala-js" %% "scalajs-dom"   % "2.8.1",
    libraryDependencies += "com.anjunar"  %% "scala-reflect" % "1.1.5"
  )

def compareProject(id: String, core: Project) = Project(id = id, base = file(s"compare/$id"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(core)
  .settings(
    publish / skip                       := true,
    scalaJSUseMainModuleInitializer      := true,
    scalaJSStage                         := FullOptStage,
    Compile / unmanagedSourceDirectories += (LocalRootProject / baseDirectory).value / "compare" / "corpus"
  )

lazy val compareOriginal = compareProject("compare-original", originalCore)
lazy val compareS1       = compareProject("compare-s1", uiCore)
