// U0, the family side: the plugins the family builds with on sbt 2.1, from the local Ivy repository until the family is
// on Maven Central. Read only: nothing in this build publishes.
addSbtPlugin("org.scala-js" % "sbt-scalajs"             % "1.23.0")
addSbtPlugin("com.anjunar"  % "sbt-scala-ee-reflection" % "1.0.0")
addSbtPlugin("com.anjunar"  % "sbt-scala-ee-cdi"        % "1.0.0-SNAPSHOT")
