// Spike S2, the baseline of B-UI1 (docs/ARCHITECTURE.md 17.2): scala-jfx's kernel, as published to ~/.ivy2/local
// (0.1.0-SNAPSHOT, no source of scala-jfx-core is newer than the jar), unchanged, on a headless container that costs
// what the container of ../s2-kernel costs. The benchmark is the same as s2-kernel's `Bench`. Throwaway code.

lazy val root = project
  .in(file("."))
  .settings(
    name         := "s2-baseline",
    scalaVersion := "3.9.0",
    libraryDependencies ++= Seq(
      "com.anjunar" %% "scala-jfx-core" % "0.1.0-SNAPSHOT",
      ("org.openjfx" % "javafx-base"     % "25.0.5.1").classifier("win"),
      ("org.openjfx" % "javafx-graphics" % "25.0.5.1").classifier("win")
    ),
    publish / skip      := true,
    run / fork          := true,
    run / javaOptions   += "-Xss4m",
    Compile / mainClass := Some("com.anjunar.scala.jfx.core.component.BaselineBench")
  )
