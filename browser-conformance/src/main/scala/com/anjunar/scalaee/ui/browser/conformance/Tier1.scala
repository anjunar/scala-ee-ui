package com.anjunar.scalaee.ui.browser.conformance

import com.anjunar.scalaee.ui.remote.conformance.{PlayedDomProbe, PlayedStringProbe}
import com.anjunar.scalaee.ui.ssr.conformance.StringProbe
import com.anjunar.scalaee.ui.testkit.conformance.{Conformance, Scenarios}

import scala.scalajs.js.annotation.JSExportTopLevel

/** Tier 1 for the browser (18.1): the portable scenarios on one of its backends, as a log with a line per scenario and
  * per check and a last line with the counts. `tier1Check` runs the string backend on Node.js and on the JVM; the Playwright suite runs
  * the DOM and the hydrating backend in Chromium and Firefox. A page on a server runs them in both, once the player has
  * put it on the nodes there.
  */
object Tier1:
  def probe(backend: String): BrowserProbe = backend match
    case "string"        => StringProbe
    case "dom"           => DomProbe
    case "hydrating"     => HydratingProbe
    case "played-string" => PlayedStringProbe
    case "played-dom"    => PlayedDomProbe
    case other           => throw new IllegalArgumentException(s"No browser backend '$other'.")

  @JSExportTopLevel("tier1")
  def run(backend: String): String =
    val out = new StringBuilder
    val c   = new Conformance(probe(backend), line => out.append(line).append('\n'))
    c.line(s"# Tier 1, backend $backend")
    Scenarios.run(c)
    c.line(s"== ${c.checks} checks, ${c.failures} failed")
    out.result()

/** The string backend on Node.js and on the JVM, first a server render's tree, then what a player makes of a page's. */
object Tier1Main:
  def main(args: Array[String]): Unit = Seq("string", "played-string").foreach(backend => print(Tier1.run(backend)))
