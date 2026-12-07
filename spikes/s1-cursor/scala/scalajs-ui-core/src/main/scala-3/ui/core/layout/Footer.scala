package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Footer extends AbstractComponent {
  val tagName = "footer"
}

object Footer {
  def footer(body: Footer ?=> Unit = {})(using AbstractComponent): Footer =
    DslLayer.child(new Footer()) {
      body
    }
}
