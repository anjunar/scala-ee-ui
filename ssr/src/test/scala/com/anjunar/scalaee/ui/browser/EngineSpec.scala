package com.anjunar.scalaee.ui.browser

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

/** What the modules ask of their engine (12.5): the same answers on Node.js, where JavaScript gives them, and on the JVM.
  */
class EngineSpec extends AnyFlatSpec with Matchers {

  "A number" should "be written as JavaScript writes it" in {
    val expected = Seq(
      0.0                     -> "0",
      -0.0                    -> "0",
      100.0                   -> "100",
      -12.5                   -> "-12.5",
      0.1 + 0.2               -> "0.30000000000000004",
      1.0 / 3                 -> "0.3333333333333333",
      1234567.0               -> "1234567",
      12345678901.0           -> "12345678901",
      123456789012345680.0    -> "123456789012345680",
      1e20                    -> "100000000000000000000",
      1e21                    -> "1e+21",
      1.5e300                 -> "1.5e+300",
      0.000001                -> "0.000001",
      0.00000123              -> "0.00000123",
      1e-7                    -> "1e-7",
      1.25e-9                 -> "1.25e-9",
      2.2250738585072014e-308 -> "2.2250738585072014e-308",
      Double.MaxValue         -> "1.7976931348623157e+308",
      Double.NaN              -> "NaN",
      Double.PositiveInfinity -> "Infinity"
    )
    expected.map((value, _) => Engine.number(value)) shouldBe expected.map(_._2)
    expected.map((value, _) => Engine.text(value)) shouldBe expected.map(_._2)
    Engine.text(0.1f) shouldBe "0.10000000149011612"
    Engine.text(7) shouldBe "7"
    Engine.text("seven") shouldBe "seven"
    Css.px(100) shouldBe "100px"
  }

  "A part of a URL" should "be encoded and decoded as by encodeURIComponent" in {
    val expected = Seq(
      ""                -> "",
      "plain-_.!~*'()9" -> "plain-_.!~*'()9",
      "a b&c=d/e?f#g+h" -> "a%20b%26c%3Dd%2Fe%3Ff%23g%2Bh",
      "Grüße, 東京 🎉"     -> "Gr%C3%BC%C3%9Fe%2C%20%E6%9D%B1%E4%BA%AC%20%F0%9F%8E%89",
      "100%"            -> "100%25"
    )
    expected.foreach { (decoded, encoded) =>
      UriComponent.encode(decoded) shouldBe encoded
      UriComponent.decode(encoded) shouldBe decoded
    }
    UriComponent.decode("a+b%c3%bc ü") shouldBe "a+bü ü"
    Seq("%", "%4", "%zz", "100% sure", "%ff", "%c3").foreach { malformed =>
      withClue(malformed) { an[Exception] should be thrownBy UriComponent.decode(malformed) }
    }
  }

  "JSON" should "be read as maps, vectors and values" in {
    val json = """ {"a": [1, -2.5e1, true, false, null, "x\n\u00fc\"\\\/"], "b": {}, "c": [], "d": {"e": "🎉"}} """
    val read = Engine.parseJson(json).asInstanceOf[Map[String, Any]]

    read.keys.toSeq shouldBe Seq("a", "b", "c", "d")
    read("a") shouldBe Vector(1.0, -25.0, true, false, null, "x\nü\"\\/")
    read("b") shouldBe Map.empty
    read("c") shouldBe Vector.empty
    read("d") shouldBe Map("e" -> "🎉")
    Engine.parseJson("\"text\"") shouldBe "text"
  }

  it should "be read in a time that grows with its length" in {
    val numbers = (0 until 200000).toVector
    val before  = System.nanoTime()
    Engine.parseJson(numbers.mkString("[", ",", "]")).asInstanceOf[Seq[Any]].size shouldBe numbers.size
    // A copy of the rest for each number took 16 seconds.
    (System.nanoTime() - before) / 1000000 should be < 10000L
  }

  it should "refuse what is not JSON" in {
    Seq("", "{", "[1,]", "{\"a\" 1}", "{a: 1}", "[1] 2", "01", "\"open", "\"\\x\"", "tru", "\"a\nb\"").foreach { malformed =>
      withClue(malformed) { an[Exception] should be thrownBy Engine.parseJson(malformed) }
    }
  }
}
