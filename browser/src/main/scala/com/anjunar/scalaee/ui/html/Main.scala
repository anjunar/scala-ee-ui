package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Main extends ElementComponent {
  val tagName = "main"
}

object Main {
  def main(body: Main ?=> Unit = {})(using AbstractComponent): Main =
    DslLayer.child(new Main()) {
      body
    }
}
