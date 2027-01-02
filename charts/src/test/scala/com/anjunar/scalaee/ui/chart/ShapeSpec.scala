package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.data.{BarLayout, Extent, Thinning}
import com.anjunar.scalaee.ui.chart.scale.BandScale
import com.anjunar.scalaee.ui.chart.shape.{LinePath, LinePoints}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.util.Random

class ShapeSpec extends AnyFlatSpec with Matchers {

  "A smooth line" should "stay between each two of its points" in {
    val random = new Random(42)
    for (_ <- 1 to 200) {
      val count = 2 + random.nextInt(30)
      val xs    = Array.fill(count)(0.01 + random.nextDouble()).scanLeft(0.0)(_ + _).tail
      val ys    = Array.fill(count)(random.nextDouble())
      val scale = xs.last
      val path  = LinePath.line(LinePoints(xs.map(_ / scale), ys, new Array(count)), Curve.Smooth)
      // Each C has two control points and its end: a curve is inside what its four points span.
      val curves = path.split('C').tail.map(_.split(' ').map(_.toDouble))
      curves.length shouldBe count - 1
      for (i <- curves.indices) {
        val low  = Math.min(1 - ys(i), 1 - ys(i + 1)) * 1000 - 0.051
        val high = Math.max(1 - ys(i), 1 - ys(i + 1)) * 1000 + 0.051
        for (y <- Seq(curves(i)(1), curves(i)(3), curves(i)(5))) y should (be >= low and be <= high)
      }
    }
  }

  it should "be straight where its places do not grow" in {
    LinePath.line(LinePoints(Array(0.5, 0.5, 0.2), Array(0, 0.5, 1), new Array(3)), Curve.Smooth) shouldBe "M500 1000L500 500L200 0"
  }

  "A line" should "begin anew behind a gap, and show a point between two gaps" in {
    val points = LinePoints(Array(0, 0.2, 0.6, 1), Array(0, 0.5, 1, 1), Array(false, false, true, true))
    LinePath.line(points, Curve.Linear) shouldBe "M0 1000L200 500M600 0h0M1000 0h0"
    LinePath.line(LinePoints(Array(), Array(), Array()), Curve.Linear) shouldBe ""
  }

  "Thinning" should "keep the first and the last point and as many as it may" in {
    val random = new Random(7)
    for (count <- Seq(3, 10, 999, 5000); target <- Seq(3, 4, 100, 1000)) {
      val xs     = Array.tabulate(count)(_.toDouble)
      val chosen = Thinning.largestTriangles(xs, Array.fill(count)(random.nextDouble()), target)
      chosen.length shouldBe Math.min(count, target)
      (chosen.head, chosen.last) shouldBe (0, count - 1)
      chosen.sliding(2).forall(pair => pair(0) < pair(1)) shouldBe true
    }
  }

  it should "keep a peak" in {
    val ys = new Array[Double](10000)
    ys(4567) = 1
    Thinning.largestTriangles(Array.tabulate(10000)(_.toDouble), ys, 100) should contain(4567)
  }

  "Bars" should "lie next to each other inside their band, in its middle" in {
    for (series <- 1 to 4) {
      val bars = BarLayout(BandScale(5), 0.2, series)
      for (band <- 0 until 5) {
        val left  = bars.start(band, 0)
        val right = bars.start(band, series - 1) + bars.width
        (left + right) / 2 shouldBe (band + 0.5) / 5 +- 1e-12
        left should be >= band / 5.0 + 0.02 - 1e-12
        for (of <- 1 until series) bars.start(band, of) should be > bars.start(band, of - 1) + bars.width
      }
    }
    BarLayout(BandScale(12), 0.2, 1).width shouldBe 0.8 / 12 +- 1e-12
  }

  "The extent of values" should "leave out what is no number" in {
    Extent.of(Array(3, Double.NaN, -1)) shouldBe Some(Extent(-1, 3))
    Extent.of(Array(Double.NaN)) shouldBe None
  }
}
