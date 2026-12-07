package com.anjunar.scalaee.ui.forms

import com.anjunar.scalaee.ui.i18n.I18n
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.time.LocalDate

class ConverterSpec extends AnyFlatSpec with Matchers {

  private def text(message: String) = Left(I18n.literal(message))

  "The text converters" should "read what they show, around blanks" in {
    summon[Converter[Int, String]].toControl(42) shouldBe "42"
    summon[Converter[Int, String]].toModel(" 42 ") shouldBe Right(42)
    summon[Converter[Long, String]].toModel("9000000000") shouldBe Right(9000000000L)
    summon[Converter[Double, String]].toModel("2.5") shouldBe Right(2.5)
    summon[Converter[BigDecimal, String]].toModel("1.10") shouldBe Right(BigDecimal("1.10"))
    summon[Converter[LocalDate, String]].toControl(LocalDate.of(1815, 12, 10)) shouldBe "1815-12-10"
    summon[Converter[LocalDate, String]].toModel("1815-12-10") shouldBe Right(LocalDate.of(1815, 12, 10))
  }

  they should "answer a message, not throw, for text that is no value" in {
    summon[Converter[Int, String]].toModel("forty") shouldBe text("Enter a whole number")
    summon[Converter[Int, String]].toModel("") shouldBe text("Enter a whole number")
    summon[Converter[Double, String]].toModel("2,5,0") shouldBe text("Enter a number")
    summon[Converter[LocalDate, String]].toModel("10.12.1815") shouldBe text("Enter a date")
  }

  "The option converter" should "read empty text as no value" in {
    val optional = summon[Converter[Option[Int], String]]
    optional.toModel("  ") shouldBe Right(None)
    optional.toModel("7") shouldBe Right(Some(7))
    optional.toModel("seven") shouldBe text("Enter a whole number")
    optional.toControl(None) shouldBe ""
    optional.toControl(Some(7)) shouldBe "7"
  }

  "A holder of the control's own type" should "get the identity, which the form pairs directly" in {
    Converter.isIdentity(summon[Converter[String, String]]) shouldBe true
    Converter.isIdentity(summon[Converter[Int, String]]) shouldBe false
  }
}
