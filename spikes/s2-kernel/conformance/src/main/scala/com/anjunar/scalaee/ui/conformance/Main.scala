package com.anjunar.scalaee.ui.conformance

import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.component.{Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.statement.foreach

object Main:
  def main(args: Array[String]): Unit =
    if Platform.args(args).headOption.contains("bench") then Bench.run()
    else
      Scenarios.all()
      println(s"== ${Scenarios.checks} checks, ${Scenarios.failures} failed")

/** B-UI1's first numbers (17.2): mount and unmount of 10,000 components on the headless backend, time per component.
  * Median of 20 runs after 20 warm-up runs. Allocation and retained size are measured on the JVM separately.
  */
object Bench:
  private val n = 10000

  private def env() = new UiEnvironment(new HeadlessDispatcher, LoggingErrors)

  private def leaves(): (Long, Long) =
    val t0   = System.nanoTime()
    val root = DslLayer.root(new Box, new Screen, env()) {
      var i = 0
      while i < n do
        leaf("x")
        i += 1
    }
    val t1 = System.nanoTime()
    Runtime.unmount(root)
    val t2 = System.nanoTime()
    (t1 - t0, t2 - t1)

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

  private def tree(): Box =
    DslLayer.root(new Box, new Screen, env()) {
      var i = 0
      while i < n do
        leaf("x")
        i += 1
    }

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

  private def show(value: Long): String = if value < 0 then "-" else value.toString

  def run(): Unit =
    Headless.quiet = true
    for _ <- 1 to 20 do
      leaves()
      rows()
    val l = (1 to 20).map(_ => leaves())
    val r = (1 to 20).map(_ => rows())
    val a = (1 to 5).map(_ => allocation()).last
    println(s"leaves: mount ${median(l.map(_._1)) / n} ns, unmount ${median(l.map(_._2)) / n} ns per component ($n)")
    println(
      s"foreach: mount ${median(r.map(_._1)) / n} ns, reverse ${median(r.map(_._2)) / n} ns, " +
        s"unmount ${median(r.map(_._3)) / n} ns per row ($n)"
    )
    println(s"leaves: mount allocates ${show(a._1)} B, unmount ${show(a._2)} B per component; retains ${show(retained())} B")
