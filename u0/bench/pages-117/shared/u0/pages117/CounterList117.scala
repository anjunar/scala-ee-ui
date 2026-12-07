package u0.pages117

import org.scalajs.dom
import ui.core.component.{AbstractComponent, Runtime}
import ui.core.dsl.ClassDsl.classes_=
import ui.core.dsl.DslLayer
import ui.core.dsl.EventDsl.onClick
import ui.core.layout.Button.button
import ui.core.layout.Div.div
import ui.core.layout.Li.li
import ui.core.layout.Span.span
import ui.core.layout.TextComponent.text
import ui.core.layout.Ul.ul
import ui.core.render.{Cursor, DomCursor}
import ui.core.state.{ListProperty, Property}
import ui.core.statement.Foreach.foreach

// B-U1b like for like (U0's second part): the family's pages of u0/family written on scalajs-ui 1.1.7, so that both
// sides are linked, minified and measured alike. This is P0's content: a counter and a list.

object CounterList117 {
  def apply()(using AbstractComponent, Cursor): Unit = {
    val count = Property(0)
    val items = ListProperty[String]()
    div {
      classes_=("counter")
      button("+") { classes_=("increment"); onClick(_ => count.set(count.get + 1)) }
      span { classes_=("count"); text(count.map(_.toString)) {} }
    }
    div {
      classes_=("list")
      button("Add") { classes_=("add"); onClick(_ => items += s"Item ${items.length + 1}") }
      button("Remove first") { classes_=("remove"); onClick(_ => if (items.length > 0) items.remove(0)) }
      button("Reverse") { classes_=("reverse"); onClick(_ => items.setAll(items.get.toSeq.reverse)) }
      ul { foreach(items)(item => li { text(item) {} }) }
    }
  }
}

/** 1.1.7's root, as the bench's Compat mounts it. */
final class Root117(body: AbstractComponent ?=> Cursor ?=> Unit) extends AbstractComponent {
  val tagName = "div"
  override def compose(cursor: Cursor): Unit = DslLayer.render(this, cursor)(body)
}

object App117 {
  def mount(body: AbstractComponent ?=> Cursor ?=> Unit): AbstractComponent =
    Runtime.mount(new Root117(body), DomCursor.root(dom.document.getElementById("app")))
}
