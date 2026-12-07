// B-UI6's baseline (docs/ARCHITECTURE.md 17.2): javafx-bench's program on scala-jfx 0.1.0-SNAPSHOT as published to
// ~/.ivy2/local, unchanged. The source is written by ../../bench/b-ui6.pl from javafx-bench's; do not edit it here.

lazy val root = project
  .in(file("."))
  .settings(
    name         := "b-ui6-baseline",
    scalaVersion := "3.9.0",
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-jfx-controls" % "0.1.0-SNAPSHOT",
      ("org.openjfx" % "javafx-base"     % "25.0.5.1").classifier("win"),
      ("org.openjfx" % "javafx-graphics" % "25.0.5.1").classifier("win"),
      ("org.openjfx" % "javafx-controls" % "25.0.5.1").classifier("win")
    ),
    publish / skip      := true,
    Compile / mainClass := Some("com.anjunar.scala.jfx.bench.FxBench")
  )

lazy val benchClasspath = taskKey[File]("Writes the run's class path to target/bench.cp, for bench/b-ui6.ps1")

benchClasspath := Def.uncached {
  val conv = fileConverter.value
  val cp   = (Runtime / fullClasspath).value.map(e => conv.toPath(e.data).toFile)
  val file = target.value / "bench.cp"
  IO.write(file, cp.mkString(java.io.File.pathSeparator))
  file
}
