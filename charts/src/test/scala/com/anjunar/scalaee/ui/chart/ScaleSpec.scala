package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.format.TimeFormat
import com.anjunar.scalaee.ui.chart.scale.{LinearScale, NumberTicks, TimeTicks}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class ScaleSpec extends AnyFlatSpec with Matchers {

  private def bounds(min: Double, max: Double): (Double, Double) = {
    val (scale, _) = NumberTicks.around(min, max, 5)
    (scale.min, scale.max)
  }

  "A scale of numbers" should "end at round numbers around the values" in {
    bounds(0, 190) shouldBe (0.0, 200.0)
    bounds(-3, 17) shouldBe (-5.0, 20.0)
  }

  it should "give values that are all the same some room" in {
    bounds(5, 5) shouldBe (4.4, 5.6)
    bounds(-100, -100) shouldBe (-110.0, -90.0)
    bounds(0, 0) shouldBe (0.0, 1.0)
  }

  it should "keep an end that is fixed, and put no tick outside" in {
    val (scale, ticks) = NumberTicks.around(3, 97, 5, isMinFixed = true, isMaxFixed = true)
    (scale.min, scale.max) shouldBe (3.0, 97.0)
    ticks.values shouldBe Vector(20.0, 40.0, 60.0, 80.0)
    NumberTicks.around(50, 50, 5, isMinFixed = true)._1.min shouldBe 50.0
  }

  it should "have no tick between whole numbers that is none" in {
    NumberTicks.around(0, 3, 5, isWhole = true)._2.values shouldBe Vector(0.0, 1.0, 2.0, 3.0)
    NumberTicks.around(0, 190, 5, isWhole = true)._2.values shouldBe Vector(0.0, 50.0, 100.0, 150.0, 200.0)
  }

  it should "have ticks for every pair of bounds there is, about as many as asked for" in {
    val bounds = Vector(-Double.MaxValue, -1e300, -1e15, -12345.6, -1, -1e-9, 0, 1e-300, 1e-12, 0.1, 1, 7, 99.9, 1e9, 1e22, 1e300, Double.MaxValue)
    for (min <- bounds; max <- bounds if min < max; count <- 1 to 12) withClue(s"$min to $max, $count ticks: ") {
      val (scale, ticks) = NumberTicks.around(min, max, count)
      ticks.values.length should (be >= 2 and be <= 2 * count + 3)
      ticks.values.sliding(2).forall(pair => pair(0) < pair(1)) shouldBe true
      ticks.values.foreach(value => scale.at(value) should (be >= -1e-9 and be <= 1 + 1e-9))
      ticks.values.map(ticks.label).distinct.length shouldBe ticks.values.length
      NumberTicks.between(LinearScale(scale.min, scale.max), count, isWhole = false).values.length should be <= 2 * count + 3
    }
  }

  "A scale" should "say where a value is, outside too, or the nearer end" in {
    val scale = LinearScale(10, 20)
    Seq(10, 15, 20, 25, 0).map(scale.at(_)) shouldBe Seq(0.0, 0.5, 1.0, 1.5, -1.0)
    Seq(25, 0).map(scale.within(_)) shouldBe Seq(1.0, 0.0)
  }

  "Ticks of time" should "be about as many as asked for, from seconds to centuries" in {
    val start = TimeFormat.daysTo(2024, 2) * TimeFormat.Day + 12345678
    for (power <- 0 to 42; count <- 2 to 10) {
      val length = 1000 * Math.pow(2, power)
      withClue(s"$length ms, $count ticks: ") {
        val ticks = TimeTicks.between(LinearScale(start, start + length), count, isWhole = false)
        ticks.values.length should (be >= count / 3 and be <= 2 * count + 3)
        ticks.values.foreach(value => value should (be >= start and be <= start + length))
        ticks.values.sliding(2).forall(pair => pair.length < 2 || pair(0) < pair(1)) shouldBe true
      }
    }
  }

  "The calendar" should "know each day of 800 years" in {
    var days = TimeFormat.daysTo(1600, 1)
    days shouldBe -135140.0
    for (year <- 1600 until 2400; month <- 1 to 12) {
      val isLeap = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
      val length = if (month == 2) (if (isLeap) 29 else 28) else if (Set(4, 6, 9, 11)(month)) 30 else 31
      TimeFormat.daysTo(year, month) shouldBe days
      TimeFormat.date(days) shouldBe TimeFormat.Date(year, month, 1)
      TimeFormat.date(days + length - 1) shouldBe TimeFormat.Date(year, month, length)
      days += length
    }
  }
}
