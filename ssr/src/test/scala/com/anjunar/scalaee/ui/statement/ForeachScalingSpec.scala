package com.anjunar.scalaee.ui.statement

import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import com.anjunar.scalaee.property.ListProperty
import com.anjunar.scalaee.ui.browser.testkit.UiSuite
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** Scaling behavior of [[Foreach]].
  *
  * Basis for CHANGE.md P4-2. Its first step explicitly required measuring first -- rightly so: the
  * suspected causes (`domOffset`, `domNodeCount`, `physicalHosts`) were wrong. Nobody called the
  * first two, and construction did not depend on them. Measurement located the quadratic time in
  * the linear search for the insertion marker in `SsrHostElement.insertBefore`.
  *
  * The measurement does not test an absolute time, but the curve's shape: four times as many
  * elements must not cost sixteen times as much time. Absolute thresholds are meaningless on
  * different hardware.
  */
class ForeachScalingSpec extends AnyFlatSpec with UiSuite with Matchers {

  "Foreach" should "build a large list in roughly linear time" in {
    // Warm up once so JIT cost does not affect the first measurement.
    buildMillis(500)

    // The best of a few: on the JVM other suites run beside this one.
    val small = Seq.fill(5)(buildMillis(1250)).min
    val large = Seq.fill(5)(buildMillis(5000)).min

    val factor = large / math.max(small, 0.01)

    info(f"Aufbau  1250 Elemente: $small%.1f ms")
    info(f"Aufbau  5000 Elemente: $large%.1f ms")
    info(f"Faktor bei vierfacher Menge: $factor%.1f (linear waere ~4, quadratisch ~16)")

    factor should be < 8.0
  }

  it should "insert into the middle of a large list without walking the whole subtree" in {
    val items = ListProperty.from((0 until 2000).map(index => s"Item $index"))
    val root  = Ssr.mountRoot(new ScalingRoot(items), new SsrRoot())

    val startedAt = System.nanoTime()
    (0 until 200).foreach(step => items.insert(1000 + step, s"eingefuegt $step"))
    val elapsed = (System.nanoTime() - startedAt) / 1000000.0

    info(f"200 Einfuegungen in die Mitte von 2000: $elapsed%.1f ms")

    items.size shouldBe 2200
    elapsed should be < 4000.0
  }

  private def buildMillis(count: Int): Double = {
    val items = ListProperty.from((0 until count).map(index => s"Item $index"))

    val startedAt = System.nanoTime()
    Ssr.mountRoot(new ScalingRoot(items), new SsrRoot())
    (System.nanoTime() - startedAt) / 1000000.0
  }
}
