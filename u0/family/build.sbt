// U0, the family side (scalajs-ui 2.0, 19.1; docs/ARCHITECTURE.md 22.5). Throwaway code.
//
// A Scala.js-only build of plain Projects, as 2.0's build is (A-U1), on sbt 2.1.2 and Scala 3.9.0, consuming the family
// from ~/.ivy2/local. The JSON layer and the mapper are not published there: they are compiled from the sources of the
// neighbouring repository, read only, as Scala EE JAX-RS's build does.
//
// kernel            spike S2's kernel (../../spikes/s2-kernel/kernel), compiled from there, unchanged
// dom               a DOM backend for it and a DSL in the shape of scalajs-ui's
// forms             Form[M] with typed selectors over Scala EE Property's paths and resolver (2.0, 7.2)
// forms-validation  live validation for those forms (Scala EE Validation's LiveValidation)
// models            the form's models, described by Reflection's plugin
// pages/*           the browser programs whose bundles are measured: plain (counter and list), form, validation,
//                   mapper, cdi (the container with ten beans)
// checks/*          selectors (A-U2), cdi-jsonly (A-U6), interleave (A-U4, A-U5, on Node.js)

import org.scalajs.linker.interface.{ESVersion, ModuleKind}

lazy val scalaV      = "3.9.0"
lazy val reflectionV = "1.0.0"
lazy val familyV     = "1.0.0-SNAPSHOT"

scalaVersion := scalaV
scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")
exportJars := false

/** Source folders of the workspace (the folder that holds scala-ee-ui and its siblings), read only. */
def fromWorkspace(paths: String*): Setting[?] =
  Compile / unmanagedSourceDirectories := paths.map(p => (ThisBuild / baseDirectory).value.getParentFile.getParentFile.getParentFile / p)

lazy val common = Seq(
  publish / skip          := true,
  Compile / doc / sources := Seq.empty
)

/** The browser programs: ES modules, ES2021, as U0's programs against 1.1.7 were linked. */
lazy val browser = Seq(
  scalaJSUseMainModuleInitializer := true,
  scalaJSLinkerConfig ~= (_.withModuleKind(ModuleKind.ESModule).withESFeatures(_.withESVersion(ESVersion.ES2021)))
)

def family(names: String*): Setting[?] =
  libraryDependencies ++= names.map(n => "com.anjunar" %% n % familyV)

// --------------------------------------------------------------------------------------------------------- libraries

lazy val kernel = Project("kernel", file("kernel"))
  .enablePlugins(ScalaJSPlugin)
  .settings(common, family("scala-ee-property"))
  .settings(fromWorkspace("scala-ee-ui/spikes/s2-kernel/kernel/src/main/scala"))

lazy val dom = Project("dom", file("dom"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(kernel)
  .settings(common, libraryDependencies += "org.scala-js" %% "scalajs-dom" % "2.8.1")

lazy val forms = Project("forms", file("forms"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(dom)
  .settings(common, family("scala-ee-property-path", "scala-ee-property-resolution"))
  .settings(libraryDependencies += "com.anjunar" %% "scala-ee-reflection-api" % reflectionV)

lazy val formsValidation = Project("forms-validation", file("forms-validation"))
  .enablePlugins(ScalaJSPlugin)
  .dependsOn(forms)
  .settings(common, family("scala-ee-validation", "scala-ee-validation-property"))

lazy val models = Project("models", file("models"))
  .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
  .settings(common, family("scala-ee-property", "scala-ee-validation"))

/** The same classes without constraints, for the decomposition of B-U1b. */
lazy val modelsPlain = Project("models-plain", file("models-plain"))
  .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
  .settings(common, family("scala-ee-property"))

lazy val json = Project("json", file("target/siblings/json"))
  .enablePlugins(ScalaJSPlugin)
  .settings(common)
  .settings(fromWorkspace("scala-ee-json-mapper/json/src/main/scala", "scala-ee-json-mapper/json/src/main/scalajs"))

lazy val mapper = Project("mapper", file("target/siblings/mapper"))
  .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
  .dependsOn(json)
  .settings(common, family("scala-ee-property", "scala-ee-property-path", "scala-ee-property-resolution"))
  .settings(reflectionScope := ReflectionScope.Annotated, fromWorkspace("scala-ee-json-mapper/mapper/src/main/scala"))

// ---------------------------------------------------------------------------------------------------------- programs

def page(id: String, dirs: String*) = Project(s"page-$id", file(s"pages/$id"))
  .enablePlugins(ScalaJSPlugin)
  .settings(common, browser)
  .settings(
    Compile / unmanagedSourceDirectories ++= (id +: "shared" +: dirs).map(d => (ThisBuild / baseDirectory).value / "pages" / d),
    Compile / mainClass := Some("u0.pages.Main"),
    Compile / fullLinkJS / scalaJSLinkerOutputDirectory := (ThisBuild / baseDirectory).value / "target" / "pages" / id
  )

/** P0: a counter and a list, no form: the page the others are measured against. */
lazy val pagePlain = page("plain").dependsOn(dom)

/** P1: P0 and a form with typed selectors (Reflection's plugin, the resolver, paths). */
lazy val pageForm = page("form", "form-shared")
  .dependsOn(forms, models)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)

/** P1 over the models without constraints: what the constraints add to P1. */
lazy val pageFormPlain = page("form-plain", "form-shared")
  .dependsOn(forms, modelsPlain)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)

/** P0 and Reflection's registry with one descriptor read; P0 and the resolver with one path: P1's shares. */
lazy val pageReflect = page("reflect")
  .dependsOn(dom, modelsPlain)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)

lazy val pageResolve = page("resolve")
  .dependsOn(dom, modelsPlain)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated, family("scala-ee-property-path", "scala-ee-property-resolution"))

/** P2: P1 with live validation. */
lazy val pageValidation = page("validation", "form-shared")
  .dependsOn(formsValidation, models)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)

/** P3: P2 with the mapper, which writes the model and merges a document into it. */
lazy val pageMapper = page("mapper", "form-shared")
  .dependsOn(formsValidation, models, mapper)
  .enablePlugins(ScalaEeReflectionPlugin)
  .settings(reflectionScope := ReflectionScope.Annotated)

/** P4: P0 with the CDI container and ten beans (B-U4). */
lazy val pageCdi = page("cdi")
  .dependsOn(dom)
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(
    reflectionScope := ReflectionScope.Annotated,
    cdiApplication  := true,
    // The container on the compile class path, which Scala.js links (as Scala EE Servlet's S0 found).
    libraryDependencies ~= (_.map(m => if (m.name == "scala-ee-cdi-runtime") m.withConfigurations(None) else m))
  )

/** P4 with one bean: the container's own share of B-U4. */
lazy val pageCdiOne = page("cdi-one")
  .dependsOn(dom)
  .enablePlugins(ScalaEeCdiPlugin)
  .settings(
    reflectionScope := ReflectionScope.Annotated,
    cdiApplication  := true,
    libraryDependencies ~= (_.map(m => if (m.name == "scala-ee-cdi-runtime") m.withConfigurations(None) else m))
  )

/** A-U2: selectors whose model type comes from the form in scope; the negative cases printed on Node.js. */
lazy val checkSelectors = Project("check-selectors", file("checks/selectors"))
  .enablePlugins(ScalaJSPlugin, ScalaEeReflectionPlugin)
  .dependsOn(forms, models)
  .settings(common)
  .settings(
    Compile / unmanagedSourceDirectories += baseDirectory.value / "u0",
    reflectionScope                 := ReflectionScope.Annotated,
    scalaJSUseMainModuleInitializer := true,
    Compile / mainClass             := Some("u0.checks.Selectors")
  )

/** A-U6: a deployment whose beans reach scalajs-ui 1.1.7 and scalajs-dom, libraries without a JVM artifact. */
lazy val checkCdiJsOnly = Project("check-cdi-jsonly", file("checks/cdi-jsonly"))
  .enablePlugins(ScalaJSPlugin, ScalaEeCdiPlugin)
  .settings(common)
  .settings(
    Compile / unmanagedSourceDirectories += baseDirectory.value / "u0",
    libraryDependencies += "com.anjunar" %% "scalajs-ui-core" % "1.1.7",
    reflectionScope := ReflectionScope.Annotated,
    cdiApplication  := true,
    libraryDependencies ~= (_.map(m => if (m.name == "scala-ee-cdi-runtime") m.withConfigurations(None) else m))
  )

/** The same deployment, with the class files the validator lacked added to its class path (an experiment, not a fix):
  * scalajs-dom's JAR and the Scala.js library's, which CdiPlatforms leaves out as the platform's own.
  */
lazy val checkCdiJsOnlyCompleted = Project("check-cdi-jsonly-completed", file("checks/cdi-jsonly-completed"))
  .enablePlugins(ScalaJSPlugin, ScalaEeCdiPlugin)
  .settings(common)
  .settings(
    Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "checks" / "cdi-jsonly" / "u0",
    libraryDependencies += "com.anjunar" %% "scalajs-ui-core" % "1.1.7",
    reflectionScope := ReflectionScope.Annotated,
    cdiApplication  := true,
    libraryDependencies ~= (_.map(m => if (m.name == "scala-ee-cdi-runtime") m.withConfigurations(None) else m)),
    cdiRuntimeClasspath ++= (Runtime / externalDependencyClasspath).value
      .map(_.data)
      .filter(f => f.id.contains("scalajs-dom_sjs1") || f.id.contains("scalajs-library_2.13"))
  )

/** A-U4 and A-U5: server renders interleaved on Node.js, each with its own root, environment and request context. */
lazy val checkInterleave = Project("check-interleave", file("checks/interleave"))
  .enablePlugins(ScalaJSPlugin, ScalaEeCdiPlugin)
  .dependsOn(kernel)
  .settings(common)
  .settings(
    Compile / unmanagedSourceDirectories += baseDirectory.value / "u0",
    reflectionScope                 := ReflectionScope.Annotated,
    cdiApplication                  := true,
    libraryDependencies ~= (_.map(m => if (m.name == "scala-ee-cdi-runtime") m.withConfigurations(None) else m)),
    scalaJSUseMainModuleInitializer := true,
    Compile / mainClass             := Some("u0.checks.Interleave")
  )

lazy val root = Project("u0-family", file("."))
  .aggregate(pagePlain, pageForm, pageValidation, pageMapper, pageCdi)
  .settings(common)
