package com.anjunar.scalaee.ui.javafx.conformance

import com.anjunar.scalaee.ui.javafx.testsupport.FxTestRuntime.runOnFxAndWait
import com.anjunar.scalaee.ui.testkit.conformance.{Conformance, Scenarios}
import org.scalatest.flatspec.AnyFlatSpec

import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Paths}

/** Tier 1 for JavaFX (18.1): the portable scenarios on the module's components, on the FX thread. The log, a line per
  * scenario and per check, goes to `target/tier1-javafx.log` of the build.
  */
class Tier1Spec extends AnyFlatSpec {

  "The portable scenarios" should "pass on JavaFX" in {
    val (log, failures) = runOnFxAndWait(120L) {
      val out = new StringBuilder
      val c   = new Conformance(FxProbe, line => out.append(line).append('\n'))
      c.line("# Tier 1, backend javafx")
      Scenarios.run(c)
      c.line(s"== ${c.checks} checks, ${c.failures} failed")
      (out.result(), c.failures)
    }
    // sbt runs the suite in the project matrix's own directory: the log goes to the build's target.
    val start = Paths.get("").toAbsolutePath
    val build = Iterator.iterate(start)(_.getParent).takeWhile(_ != null).find(p => Files.exists(p.resolve("build.sbt"))).getOrElse(start)
    val file  = build.resolve("target").resolve("tier1-javafx.log")
    Files.createDirectories(file.getParent)
    Files.writeString(file, log, StandardCharsets.UTF_8)
    assert(failures == 0, log.linesIterator.filter(l => l.startsWith("==") || l.contains("FAIL")).mkString("\n"))
  }
}
