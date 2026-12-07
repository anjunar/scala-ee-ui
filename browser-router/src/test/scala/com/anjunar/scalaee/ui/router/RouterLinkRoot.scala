package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent

private abstract class RouterLinkRoot(handler: RouterLinkHandler) extends ElementComponent {
  val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit = {
    RouterLinkHandler.provide(handler)(using this)
    DslLayer.render(this) {
      content
    }
  }
}
