// Scala EE UI (docs/ARCHITECTURE.md 5.4): the plug-in versions the family builds its project matrices with on sbt 2.1.
addSbtPlugin("org.scala-js"     % "sbt-scalajs"      % "1.23.0")
addSbtPlugin("org.scala-native" % "sbt-scala-native" % "0.5.13")
// The sample application's shared module (22.4) is described by Scala EE Reflection's published plug-in, read only from
// ~/.ivy2/local, so that Scala EE Validation can validate its form. It is enabled on that module only.
// UI8: 1.0.1-SNAPSHOT for ADR-030 there (XR-UI10): a Scala.js module is read under -scalajs, so the site, which calls
// js.JSON.stringify, can be described.
addSbtPlugin("com.anjunar" % "sbt-scala-ee-reflection" % "1.0.1-SNAPSHOT")
// UI5: the container's plug-in (it enables Reflection's) for scala-ee-ui-cdi, scala-ee-ui-rest and the modules that declare
// beans; the sample's test application assembles the deployment. Read only from ~/.ivy2/local.
addSbtPlugin("com.anjunar" % "sbt-scala-ee-cdi" % "1.0.0-SNAPSHOT")
// UI8: the rule set (rules/, ScalaEeUi) runs through Scalafix's sbt plug-in, as JSON Mapper runs its own rule.
addSbtPlugin("ch.epfl.scala" % "sbt-scalafix" % "0.14.9")
// UI8, D7: signing for Maven Central (docs/release.md), as in the family's other members. The key stays with the owner;
// nothing in this build signs or publishes on its own.
addSbtPlugin("com.github.sbt" % "sbt-pgp" % "2.4.0")
// The family's API check from 1.0 on (docs/compatibility.md), as in Scala EE Reflection, CDI and Validation: MiMa's plugin,
// and TASTy-MiMa through its interface (project/TastyMima.scala; sbt-tasty-mima exists for sbt 1 only).
addSbtPlugin("com.typesafe" % "sbt-mima-plugin" % "1.2.1")
libraryDependencies += "ch.epfl.scala" % "tasty-mima-interface" % "1.4.1"
