// Spike S2 of phase UI0 (docs/ARCHITECTURE.md 22.1, A-UI2, A-UI5, B-UI1). Throwaway code.
//
// kernel/       scala-jfx's kernel (component, runtime, statements, context, text, DSL base), moved onto Scala EE
//               Property and freed of every JavaFX type; built for the JVM, Scala.js and Scala Native
// conformance/  a headless backend that records native operations, the kernel's scenarios, and a mount benchmark;
//               the same program on all three platforms, its log compared with golden/kernel.log
//
// Scala EE Property: the JVM and Scala.js rows from ~/.ivy2/local (1.0.0-SNAPSHOT). Its Scala Native rows are not
// published (Q-P14, Q-P57; XR-UI1), so the Native row compiles Property's core sources from the neighbouring folder,
// read-only.
//
// Check: `s2Check` links and runs the program on the JVM, on Node.js and as a Scala Native binary, and compares each
// log with golden/kernel.log. `s2Bench` runs the benchmark on all three.

import scala.sys.process.*

lazy val scalaV    = "3.9.0"
lazy val propertyV = "1.0.0-SNAPSHOT"

ThisBuild / organization := "com.anjunar"
ThisBuild / scalaVersion := scalaV
ThisBuild / scalacOptions ++= Seq("-deprecation", "-feature", "-unchecked")

lazy val propertySources = file("../../../scala-ee-property/core/src/main/scala").getCanonicalFile

lazy val withProperty = Seq(libraryDependencies += "com.anjunar" %% "scala-ee-property" % propertyV)
lazy val nativeSettings = Seq(
  Compile / unmanagedSourceDirectories += propertySources,
  publish / skip := true
)

lazy val kernel = projectMatrix
  .in(file("kernel"))
  .withId("kernel")
  .settings(name := "s2-kernel")
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = withProperty)
  .jsPlatform(scalaVersions = Seq(scalaV), settings = withProperty)
  .nativePlatform(scalaVersions = Seq(scalaV), settings = nativeSettings)

lazy val conformance = projectMatrix
  .in(file("conformance"))
  .withId("conformance")
  .dependsOn(kernel)
  .settings(
    name                := "s2-conformance",
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scalaee.ui.conformance.Main")
  )
  .jvmPlatform(scalaVersions = Seq(scalaV), settings = Seq(run / fork := true, platformSources("scala-jvm")))
  .jsPlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(scalaJSUseMainModuleInitializer := true, platformSources("scala-js"))
  )
  .nativePlatform(
    scalaVersions = Seq(scalaV),
    settings = Seq(
      platformSources("scala-native"),
      // The benchmark needs an optimised binary; Scala Native's default is debug.
      nativeConfig ~= (_.withMode(scala.scalanative.build.Mode.releaseFast))
    )
  )

def platformSources(dir: String) =
  Compile / unmanagedSourceDirectories += (ThisBuild / baseDirectory).value / "conformance" / "src" / "main" / dir

lazy val conformanceJVM    = conformance.jvm(scalaV)
lazy val conformanceJS     = conformance.js(scalaV)
lazy val conformanceNative = conformance.native(scalaV)

lazy val s2Check = taskKey[Unit]("Runs the conformance program on the JVM, Node.js and Scala Native; compares with golden/kernel.log")
lazy val s2Bench = taskKey[Unit]("Runs the mount benchmark on the JVM, Node.js and Scala Native")

def runAll(args: Seq[String], cp: Seq[java.io.File], js: java.io.File, native: java.io.File, log: Logger): Seq[(String, String)] = {
  val sep     = java.io.File.pathSeparator
  val javaBin = sys.props("java.home") + "/bin/java"
  def capture(name: String, cmd: Seq[String]): (String, String) = {
    val out  = new StringBuilder
    val code = Process(cmd).!(ProcessLogger(l => out.append(l).append('\n'), l => log.warn(s"[$name] $l")))
    if (code != 0) sys.error(s"$name exited with $code")
    name -> out.toString
  }
  Seq(
    capture("jvm", Seq(javaBin, "-Xss4m", "-cp", cp.mkString(sep), "com.anjunar.scalaee.ui.conformance.Main") ++ args),
    capture("node", Seq("node", js.getAbsolutePath) ++ args),
    capture("native", Seq(native.getAbsolutePath) ++ args)
  )
}

lazy val root = project
  .in(file("."))
  .aggregate((kernel.projectRefs ++ conformance.projectRefs)*)
  .settings(
    publish / skip := true,
    s2Check := Def.uncached {
      val conv   = fileConverter.value
      val cp     = (conformanceJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _      = (conformanceJS / Compile / fastLinkJS).value
      val jsDir  = (conformanceJS / Compile / fastLinkJS / scalaJSLinkerOutputDirectory).value
      val native = conv.toPath((conformanceNative / Compile / nativeLink).value).toFile
      val log    = streams.value.log
      val golden = (ThisBuild / baseDirectory).value / "golden" / "kernel.log"
      val outDir = (ThisBuild / baseDirectory).value / "target" / "s2"
      IO.createDirectory(outDir)
      val results = runAll(Nil, cp, jsDir / "main.js", native, log)
      results.foreach { case (name, text) => IO.write(outDir / s"kernel-$name.log", text) }
      if (!golden.exists()) {
        IO.write(golden, results.head._2)
        log.warn(s"golden file written from the JVM run: $golden")
      }
      val expected = IO.read(golden)
      val failed = results.filter { case (name, text) =>
        val same = text == expected
        log.info(s"$name: ${if (same) "identical to golden" else "DIFFERS from golden"} (${text.linesIterator.size} lines)")
        !same
      }
      val unmet = results.flatMap { case (name, text) => text.linesIterator.filter(_.contains("FAIL")).map(l => s"$name: $l") }
      unmet.foreach(l => log.error(l))
      if (failed.nonEmpty || unmet.nonEmpty) sys.error("s2Check failed")
    },
    s2Bench := Def.uncached {
      val conv   = fileConverter.value
      val cp     = (conformanceJVM / Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
      val _      = (conformanceJS / Compile / fullLinkJS).value
      val jsDir  = (conformanceJS / Compile / fullLinkJS / scalaJSLinkerOutputDirectory).value
      val native = conv.toPath((conformanceNative / Compile / nativeLink).value).toFile
      val log    = streams.value.log
      val outDir = (ThisBuild / baseDirectory).value / "target" / "s2"
      IO.createDirectory(outDir)
      runAll(Seq("bench"), cp, jsDir / "main.js", native, log).foreach { case (name, text) =>
        IO.write(outDir / s"bench-$name.log", text)
        log.info(s"== $name\n$text")
      }
    }
  )
