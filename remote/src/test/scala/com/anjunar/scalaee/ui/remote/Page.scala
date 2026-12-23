package com.anjunar.scalaee.ui.remote

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent

/** A page of a suite: a `main` with `body`. */
final class Page(body: AbstractComponent ?=> Unit) extends ElementComponent {
  val tagName                  = "main"
  override def compose(): Unit = DslLayer.render(this)(body)
}

/** Any element, for what no component makes. */
final class Tag(val tagName: String)(body: Tag ?=> Unit) extends ElementComponent {
  override def compose(): Unit = DslLayer.render(this)(body(using this))
}

object Tag {
  def tag(name: String)(body: Tag ?=> Unit)(using AbstractComponent): Tag = DslLayer.child(new Tag(name)(body)) {}
}
