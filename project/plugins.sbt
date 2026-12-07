// Scala EE UI (docs/ARCHITECTURE.md 5.4): the plug-in versions the family builds its project matrices with on sbt 2.1.
addSbtPlugin("org.scala-js"     % "sbt-scalajs"      % "1.23.0")
addSbtPlugin("org.scala-native" % "sbt-scala-native" % "0.5.13")
// The sample application's shared module (22.4) is described by Scala EE Reflection's published plug-in, read only from
// ~/.ivy2/local, so that Scala EE Validation can validate its form. It is enabled on that module only.
addSbtPlugin("com.anjunar" % "sbt-scala-ee-reflection" % "1.0.0")
// UI5: the container's plug-in (it enables Reflection's) for scala-ee-ui-cdi, scala-ee-ui-rest and the modules that declare
// beans; the sample's test application assembles the deployment. Read only from ~/.ivy2/local.
addSbtPlugin("com.anjunar" % "sbt-scala-ee-cdi" % "1.0.0-SNAPSHOT")
// UI8: the rule set (rules/, ScalaEeUi) runs through Scalafix's sbt plug-in, as JSON Mapper runs its own rule.
addSbtPlugin("ch.epfl.scala" % "sbt-scalafix" % "0.14.9")
