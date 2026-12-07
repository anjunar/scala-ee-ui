package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

class Body extends AbstractComponent {

  val tagName = "body"

}

object Body {
  def body(content: Body ?=> Unit = {})(using AbstractComponent): Body =
    DslLayer.child(new Body()) {
      content
    }
}
