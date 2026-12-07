package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.dsl.DslLayer.render
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers
private final class ViewportRoot(body: AbstractComponent ?=> Unit)
    extends ElementComponent {
  val tagName = "div"

  override def compose(): Unit =
    render(this)(body)
}
