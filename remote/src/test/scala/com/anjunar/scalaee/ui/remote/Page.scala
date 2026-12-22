package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent

/** A page of a suite: a `main` with `body`. */
final class Page(body: AbstractComponent ?=> Unit) extends ElementComponent {
  val tagName                  = "main"
  override def compose(): Unit = DslLayer.render(this)(body)
}
