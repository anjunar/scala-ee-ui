package ui.core.dsl

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.dsl.StyleDsl.*
import ui.core.render.SsrCursor
import ui.core.state.Property
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

private abstract class StyleRoot extends AbstractComponent {
  override val tagName: String = "main"

  protected def content(using AbstractComponent): Unit

  override def compose(): Unit =
    DslLayer.render(this) {
      content
    }
}
