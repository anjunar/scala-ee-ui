package com.anjunar.scalaee.ui.chart

import com.anjunar.scalaee.ui.chart.scale.{NumberLine, TimeLine}

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.time.{Instant, LocalDate, LocalDateTime}

class ChartValueSpec extends AnyFlatSpec with Matchers {

  private enum Region { case North, South }

  /** The place of a value, back to the value, and its text. */
  private def trip[V](values: V*)(using axis: ChartValue[V]): Seq[String] =
    values.map { value =>
      axis.at(axis.position(value)) shouldBe value
      axis.label(value)
    }

  "The type of a value" should "decide what its axis is" in {
    summon[ChartValue[String]].line shouldBe null
    summon[ChartValue[Boolean]].line shouldBe null
    summon[ChartValue[Region]].line shouldBe null
    summon[ChartValue[Int]].line shouldBe a[NumberLine]
    summon[ChartValue[BigDecimal]].line shouldBe a[NumberLine]
    summon[ChartValue[BigInt]].line shouldBe a[NumberLine]
    summon[ChartValue[LocalDate]].line shouldBe a[TimeLine]
    summon[ChartValue[LocalDateTime]].line shouldBe a[TimeLine]
    summon[ChartValue[Instant]].line shouldBe a[TimeLine]
  }

  "A value" should "have a place, a way back from it and a text" in {
    summon[ChartValue[Region]].label(Region.South) shouldBe "South"
    trip(1, -20) shouldBe Seq("1", "-20")
    trip(1L << 40) shouldBe Seq("1099511627776")
    trip(1.0, 0.25) shouldBe Seq("1", "0.25")
    trip(1.5f) shouldBe Seq("1.5")
    trip(BigDecimal("12.34")) shouldBe Seq("12.34")
    trip(BigInt(99)) shouldBe Seq("99")
    trip(LocalDate.of(2027, 1, 1), LocalDate.of(1969, 12, 31)) shouldBe Seq("2027-01-01", "1969-12-31")
    trip(LocalDateTime.of(2027, 1, 1, 9, 30), LocalDateTime.of(1969, 12, 31, 23, 59, 58)) shouldBe
      Seq("2027-01-01 09:30", "1969-12-31 23:59:58")
    trip(Instant.ofEpochMilli(-1), Instant.parse("2027-01-01T12:00:00Z")) shouldBe
      Seq("1969-12-31 23:59:59.999", "2027-01-01 12:00")
  }

  it should "be told for a type of one's own" in {
    final case class Celsius(degrees: Double)
    given ChartValue[Celsius] = ChartValue.number(_.degrees, Celsius(_))
    trip(Celsius(20.5)) shouldBe Seq("20.5")
  }

  "A number of a series" should "be any number, and may be missing" in {
    def number[V](value: V)(using axis: ChartNumber[V]): Double = axis.toDouble(value)
    number(3) shouldBe 3.0
    number(BigDecimal("0.5")) shouldBe 0.5
    number(Option(2L)) shouldBe 2.0
    number(Option.empty[Double]).isNaN shouldBe true
    number(Double.PositiveInfinity).isNaN shouldBe true
  }

  "The palette" should "begin anew after its last colour" in {
    ChartPalette.color(8) shouldBe ChartPalette.color(0)
    ChartPalette.colors.distinct.length shouldBe 8
  }
}
