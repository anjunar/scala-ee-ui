package com.anjunar.scalaee.ui.html
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer

final class Footer extends ElementComponent {
  val tagName = "footer"
}

object Footer {
  def footer(body: Footer ?=> Unit = {})(using AbstractComponent): Footer =
    DslLayer.child(new Footer()) {
      body
    }
}
