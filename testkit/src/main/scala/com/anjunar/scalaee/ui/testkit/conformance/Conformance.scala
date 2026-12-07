package com.anjunar.scalaee.ui.testkit.conformance

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.testkit.{BackendProbe, ProbeDsl, RootOptions}

import scala.collection.mutable

/** Runs the conformance scenarios (18.1, 18.2) on a backend's probe and writes their log: a line per scenario, a line
  * per check, and whatever the backend writes about its native operations. The log of Tier 0 is a golden file and the
  * same on every platform.
  */
final class Conformance(val probe: BackendProbe, out: String => Unit):
  var failures = 0
  var checks   = 0

  def line(text: String): Unit = out(text)

  def check(condition: Boolean, what: String): Unit =
    checks += 1
    if condition then line(s"  ok   $what")
    else
      failures += 1
      line(s"  FAIL $what")

  def attempt(body: => Any): Throwable | Null =
    try
      body
      null
    catch case e: Throwable => e

  def describe(e: Throwable | Null): String =
    if e == null then "nothing" else s"${e.getClass.getName}: ${e.getMessage}"

  def group(title: String): Unit = line(s"# $title")

  def scenario(name: String, options: RootOptions = RootOptions())(body: ProbeDsl ?=> Unit): Unit =
    probe.reset()
    line(s"== $name")
    try probe.run(options)(body)
    catch
      case e: Throwable =>
        failures += 1
        line(s"  FAIL unexpected ${describe(e)}")

  /** For scenarios that need no probe: the same reset and failure handling. */
  def plain(name: String)(body: => Unit): Unit =
    probe.reset()
    line(s"== $name")
    try body
    catch
      case e: Throwable =>
        failures += 1
        line(s"  FAIL unexpected ${describe(e)}")

// Components the scenarios use. They are top-level classes, so that their names are the same on every platform.

/** A virtual component that records its hooks. */
final class Traced(name: String, events: mutable.Buffer[String], body: AbstractComponent ?=> Unit)
    extends AbstractCustomComponent:
  override def compose(): Unit =
    events += s"compose $name: bound $isBound, parent ${parent.fold("-")(_.getClass.getSimpleName)}"
    body(using this)
  override def afterCompose(): Unit        = events += s"afterCompose $name"
  override protected def onDispose(): Unit = events += s"dispose $name"

/** A virtual component whose release fails. */
final class FailingDispose extends AbstractCustomComponent:
  override protected def onDispose(): Unit = throw new IllegalStateException("cleanup")

/** A virtual component whose composition builds `body` and then fails. */
final class FailingCompose(body: AbstractComponent ?=> Unit) extends AbstractCustomComponent:
  override def compose(): Unit =
    body(using this)
    throw new IllegalStateException("compose")

/** A virtual component that holds subscriptions. */
final class Holder extends AbstractCustomComponent:
  def ownedCount: Int = ownedSubscriptions
