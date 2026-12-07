package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

class Section extends ElementComponent {
  val tagName = "section"
}

object Section {
  def section(body: Section ?=> Unit = {})(using AbstractComponent): Section =
    DslLayer.child(new Section()) {
      body
    }
}
