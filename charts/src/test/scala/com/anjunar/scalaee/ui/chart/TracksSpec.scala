package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.format.Tracks
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class TracksSpec extends AnyFlatSpec, Matchers:
  "Tracks" should "end at the places of an axis' texts" in {
    Tracks.to(Vector(0, 0.25, 0.5, 0.75, 1)) shouldBe "0fr repeat(4,250fr) 0fr"
    Tracks.to(Vector(0.1, 0.4)) shouldBe "100fr 300fr 600fr"
    Tracks.to(Vector.empty) shouldBe "1000fr"
  }

  they should "be as long together as the whole, however they are rounded" in {
    val thirds = Tracks.to(Vector.tabulate(31)(_ / 30.0))
    val sizes  = """repeat\((\d+),([\d.]+)fr\)|([\d.]+)fr""".r.findAllMatchIn(thirds).map { found =>
      if found.group(1) != null then found.group(1).toInt * found.group(2).toDouble else found.group(3).toDouble
    }
    sizes.sum shouldBe 1000.0 +- 1e-6
  }

  they should "end in the middle of bands" in {
    Tracks.toBands(12, 1) shouldBe "1fr repeat(11,2fr) 1fr"
    Tracks.toBands(1, 1) shouldBe "1fr 1fr"
    Tracks.toBands(2, 1) shouldBe "1fr 2fr 1fr"
    // Every second of six: the first, the third and the fifth, whose middles are at 1, 5 and 9 of 12.
    Tracks.toBands(6, 2) shouldBe "1fr repeat(2,4fr) 3fr"
    Tracks.toBands(5, 4) shouldBe "1fr 8fr 1fr"
  }

  they should "lie between the edges of places" in {
    Tracks.between(Array(0, 0.2, 0.5, 1)) shouldBe "200fr 300fr 500fr"
  }
