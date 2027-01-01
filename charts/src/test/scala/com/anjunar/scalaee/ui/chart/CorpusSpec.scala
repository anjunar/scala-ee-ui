package com.anjunar.scalaee.ui.chart

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

class CorpusSpec extends AnyFlatSpec with Matchers {

  "Every text of the corpus" should "be the expected one" in {
    val wrong = Corpus.all.filter(c => c.actual != c.expected)
    withClue(wrong.map(c => s"${c.name}\n  is       ${c.actual}\n  expected ${c.expected}").mkString("\n", "\n", "\n")) {
      wrong shouldBe empty
    }
    Corpus.all.length should be > 200
  }
}
