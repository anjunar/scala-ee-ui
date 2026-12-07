package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Body extends ElementComponent {

  val tagName = "body"

}

object Body {
  def body(content: Body ?=> Unit = {})(using AbstractComponent): Body =
    DslLayer.child(new Body()) {
      content
    }
}
