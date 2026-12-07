package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

/** The document element.
  *
  * Its attributes -- `lang`, `dir` -- are not set here but through
  * [[DocumentHead.htmlAttribute]], because the locale is known further down the
  * tree than the document element is composed.
  */
class Html extends ElementComponent {
  val tagName = "html"
}

object Html {
  def html(body: Html ?=> Unit = {})(using AbstractComponent): Html =
    DslLayer.child(new Html()) {
      body
    }
}
