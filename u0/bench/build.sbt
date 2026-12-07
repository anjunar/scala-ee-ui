// U0 of scala-ee-ui (docs/ARCHITECTURE.md 22.5; scalajs-ui 2.0, sections 16 and 19.1). Throwaway code.
//
// The browser programs of the baselines B-U2a, B-U2b and B-U5, compiled against scalajs-ui 1.1.7 as released. The
// modules of 1.1.7 are compiled from the exact copy in ../scalajs-ui-1.1.7 (git archive of commit bd67654); this
// build only reads them. `programs/` is the part a later run against 2.0 reuses unchanged; `browser-117/` holds what
// is 1.1.7's own (the block type, the root, the form with 1.1.7's validators).

import org.scalajs.linker.interface.{ESVersion, ModuleKind}

scalaVersion := "3.3.8"
exportJars   := false

lazy val commonJs = Seq(
  publish / skip          := true,
  Compile / doc / sources := Seq.empty,
  scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule).withESFeatures(_.withESVersion(ESVersion.ES2021)))
)

def module117(id: String, directory: String) = Project(id = id, base = file(s"modules/$id"))
  .enablePlugins(ScalaJSPlugin)
  .settings(commonJs)
  .settings(
    Compile / unmanagedSourceDirectories := Seq(
      (LocalRootProject / baseDirectory).value / ".." / "scalajs-ui-1.1.7" / "scala" / directory / "src" / "main" /
        "scala-3"
    ),
    libraryDependencies += "org.scala-js" %% "scalajs-dom" % "2.8.1"
  )

lazy val core117     = module117("core-117", "scalajs-ui-core")
  .settings(libraryDependencies += "com.anjunar" %% "scala-reflect" % "1.1.5")
lazy val viewport117 = module117("viewport-117", "scalajs-ui-viewport").dependsOn(core117)
lazy val controls117 = module117("controls-117", "scalajs-ui-controls")
  .dependsOn(core117, viewport117)
  .settings(libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % "2.6.0")
lazy val forms117    = module117("forms-117", "scalajs-ui-forms")
  .dependsOn(core117, controls117, viewport117)
  .settings(libraryDependencies += "io.github.cquiroz" %% "scala-java-time" % "2.6.0")

lazy val browser117 = Project(id = "browser-117", base = file("browser-117"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(core117, forms117)
  .settings(commonJs)
  .settings(
    Compile / unmanagedSourceDirectories += (LocalRootProject / baseDirectory).value / "programs",
    Compile / fullLinkJS / scalaJSLinkerOutputDirectory :=
      (LocalRootProject / baseDirectory).value / "target" / "browser-117"
  )

/** B-U1b like for like (U0's second part): the family's P0 and P1 pages (u0/family) written on 1.1.7, linked into
  * target/pages-117/<id> and minified and measured by u0/family/tools/sizes.mjs as the family's pages are.
  */
def page117(id: String) = Project(id = s"page-117-$id", base = file(s"pages-117/$id"))
  .enablePlugins(ScalaJSPlugin)
  .settings(commonJs)
  .settings(
    Compile / unmanagedSourceDirectories ++= Seq(id, "shared").map(d => (LocalRootProject / baseDirectory).value / "pages-117" / d),
    scalaJSUseMainModuleInitializer := true,
    Compile / mainClass := Some("u0.pages117.Main"),
    Compile / fullLinkJS / scalaJSLinkerOutputDirectory :=
      (LocalRootProject / baseDirectory).value / "target" / "pages-117" / id
  )

lazy val page117Plain = page117("plain").dependsOn(core117)
lazy val page117Form  = page117("form").dependsOn(core117, forms117)

lazy val root = Project(id = "u0-bench", base = file("."))
  .aggregate(browser117)
  .settings(publish / skip := true)
