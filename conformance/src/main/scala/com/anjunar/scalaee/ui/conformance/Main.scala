package com.anjunar.scalaee.ui.conformance

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.testkit.ManualDispatcher
import com.anjunar.scalaee.ui.testkit.conformance.{Conformance, HeadlessScenarios, Scenarios}
import com.anjunar.scalaee.ui.testkit.headless.*

/** Tier 0 (ARCHITECTURE 18.1): the scenarios of 18.2 on the headless backend, with every native operation in the log.
  * The log is the same on the JVM, Node.js and Scala Native, and `tier0Check` compares it with `golden/tier0.log`.
  * With the argument `bench` it measures B-UI1 instead (17.2).
  */
object Main:
  def main(args: Array[String]): Unit =
    if Platform.args(args).headOption.contains("bench") then Bench.run()
    else
      Headless.sink = op => println(s"    $op")
      val c = new Conformance(HeadlessProbe, println)
      Scenarios.run(c)
      HeadlessScenarios.run(c)
      Headless.sink = _ => ()
      println(s"== ${c.checks} checks, ${c.failures} failed")

/** B-UI1 (17.2): the kernel alone on the headless backend. Mount and unmount of 10,000 components as time per
  * component, median of 20 runs after 20 warm-up runs; on the JVM also allocation per component and the retained size,
  * with and without the native nodes. The same measures as S2's benchmark, so that the numbers compare.
  */
object Bench:
  private val n = 10000

  private def env() = new UiEnvironment(new ManualDispatcher, new RecordingErrors)

  private def tree(): Box =
    DslLayer.root(new Box, new Screen, env()) {
      var i = 0
      while i < n do
        leaf("x")
        i += 1
    }

  private def leaves(): (Long, Long) =
    val t0   = System.nanoTime()
    val root = tree()
    val t1   = System.nanoTime()
    Runtime.unmount(root)
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)

  /** Leaves bound to one holder each: the cost of a binding (one listener record) on mount and of a write. */
  private def bound(): (Long, Long, Long) =
    val holders = Array.tabulate(n)(i => Property("x"))
    val t0      = System.nanoTime()
    val root = DslLayer.root(new Box, new Screen, env()) {
      var i = 0
      while i < n do
        leaf(holders(i))
        i += 1
    }
    val t1 = System.nanoTime()
    var i  = 0
    while i < n do
      holders(i).set("y")
      i += 1
    val t2 = System.nanoTime()
    Runtime.unmount(root)
    val t3 = System.nanoTime()
    (t1 - t0, t2 - t1, t3 - t2)

  private def rows(): (Long, Long, Long) =
    val list = ListProperty.from(0 until n)
    val t0   = System.nanoTime()
    val root = DslLayer.root(new Box, new Screen, env()) { foreach(list)(_ => leaf("x")) }
    val t1   = System.nanoTime()
    list.sortInPlace()(using Ordering.Int.reverse)
    val t2 = System.nanoTime()
    Runtime.unmount(root)
    val t3 = System.nanoTime()
    (t1 - t0, t2 - t1, t3 - t2)

  private def median(xs: Seq[Long]): Long = xs.sorted.apply(xs.length / 2)

  /** Bytes allocated per component by mount and by unmount (JVM only). */
  private def allocation(): (Long, Long) =
    val a0   = Platform.allocatedBytes()
    val root = tree()
    val a1   = Platform.allocatedBytes()
    Runtime.unmount(root)
    val a2 = Platform.allocatedBytes()
    if a0 < 0 then (-1L, -1L) else ((a1 - a0) / n, (a2 - a1) / n)

  /** Heap retained per mounted component, nodes included, after collecting (JVM only, rough). */
  private def retained(): Long =
    val before = Platform.usedHeapAfterGc()
    val root   = tree()
    val after  = Platform.usedHeapAfterGc()
    Runtime.unmount(root)
    if before < 0 then -1L else (after - before) / n

  /** Heap retained per native node alone, linked into one parent as the tree's are (JVM only, rough). */
  private def nodesOnly(): Long =
    val before = Platform.usedHeapAfterGc()
    val parent = new HNode("box", 0)
    var i      = 0
    while i < n do
      val node = new HNode("leaf", i + 1)
      node.text = "x"
      parent.append(node)
      i += 1
    val after = Platform.usedHeapAfterGc()
    if before < 0 || parent.first == null then -1L else (after - before) / n

  private def show(value: Long): String = if value < 0 then "-" else value.toString

  def run(): Unit =
    Headless.quiet = true
    // S2's measures first, warmed up as S2 warmed them up, so that the numbers compare; the bound leaves after them.
    for _ <- 1 to 20 do
      leaves()
      rows()
    val l = (1 to 20).map(_ => leaves())
    val r = (1 to 20).map(_ => rows())
    for _ <- 1 to 20 do bound()
    val b = (1 to 20).map(_ => bound())
    val a = (1 to 5).map(_ => allocation()).last
    val withNodes = retained()
    val nodes     = nodesOnly()
    println(s"leaves: mount ${median(l.map(_._1)) / n} ns, unmount ${median(l.map(_._2)) / n} ns per component ($n)")
    println(
      s"bound leaves: mount ${median(b.map(_._1)) / n} ns, write ${median(b.map(_._2)) / n} ns, " +
        s"unmount ${median(b.map(_._3)) / n} ns per component ($n)"
    )
    println(
      s"foreach: mount ${median(r.map(_._1)) / n} ns, reverse ${median(r.map(_._2)) / n} ns, " +
        s"unmount ${median(r.map(_._3)) / n} ns per row ($n)"
    )
    println(s"leaves: mount allocates ${show(a._1)} B, unmount ${show(a._2)} B per component; retains ${show(withNodes)} B")
    println(
      s"leaves: a native node alone retains ${show(nodes)} B; the kernel's part ${if withNodes < 0 || nodes < 0 then "-" else (withNodes - nodes).toString} B"
    )
