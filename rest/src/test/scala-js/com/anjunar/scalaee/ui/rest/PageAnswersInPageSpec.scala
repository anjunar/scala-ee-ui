package com.anjunar.scalaee.ui.rest

import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.scalajs.js

/** The browser's end of [[PageAnswers]], on a document that is no more than the one call it needs. */
class PageAnswersInPageSpec extends AnyFlatSpec with Matchers {

  "The answers in a page" should "be taken out of the document once" in {
    val global = js.Dynamic.global.globalThis
    var removed = 0
    val element: js.Dynamic = js.Dynamic.literal(
      textContent = """[["/notes",204,{},null]]""",
      remove = (() => removed += 1): js.Function0[Unit]
    )
    global.document = js.Dynamic.literal(
      getElementById = ((id: String) => if (id == PageAnswers.ElementId && removed == 0) element else null): js.Function1[String, js.Dynamic]
    )
    global.location = js.Dynamic.literal(origin = "https://notes.example")
    try {
      PageAnswers.inPage().isEmpty shouldBe false
      removed shouldBe 1
      PageAnswers.inPage().isEmpty shouldBe true
    } finally {
      js.special.delete(global, "document")
      js.special.delete(global, "location")
    }
  }
}
