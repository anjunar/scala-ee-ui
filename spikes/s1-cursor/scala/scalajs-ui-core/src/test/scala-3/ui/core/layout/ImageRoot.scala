package ui.core.layout

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.dsl.DslLayer
import ui.core.layout.Image.*
import ui.core.render.SsrCursor
import ui.core.state.Property
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class ImageRoot extends AbstractComponent {
  override val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
