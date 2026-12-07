package ui.core.layout

import ui.core.component.AbstractComponent
import ui.core.dsl.DslLayer

final class Main extends AbstractComponent {
  val tagName = "main"
}

object Main {
  def main(body: Main ?=> Unit = {})(using AbstractComponent): Main =
    DslLayer.child(new Main()) {
      body
    }
}
