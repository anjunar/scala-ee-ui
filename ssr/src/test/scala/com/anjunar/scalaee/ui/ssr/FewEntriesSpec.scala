package com.anjunar.scalaee.ui.ssr

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.collection.mutable
import scala.util.Random

class FewEntriesSpec extends AnyFlatSpec with Matchers {

  "A map of few entries" should "be what a LinkedHashMap is, in its order" in {
    val random = new Random(7)
    for (_ <- 1 to 200) {
      val few    = new FewEntries[Int]
      val linked = mutable.LinkedHashMap.empty[String, Int]
      for (step <- 1 to 40) {
        val name = s"n${random.nextInt(8)}"
        random.nextInt(3) match {
          case 0 => few.remove(name) shouldBe linked.remove(name)
          case _ =>
            few(name) = step
            linked(name) = step
        }
        few.toVector shouldBe linked.toVector
        few.size shouldBe linked.size
        few.isEmpty shouldBe linked.isEmpty
        few.get(name) shouldBe linked.get(name)
        few.contains(name) shouldBe linked.contains(name)
      }
    }
  }
}
