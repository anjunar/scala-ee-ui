package b.pages

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Button.button
import com.anjunar.scalaee.ui.html.ClassDsl.*
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.EventDsl.onClick
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom

/** B-U1b on the product kernel (UI8): P0's content of U0's pages (u0/family/pages/shared), a counter and a list, in the
  * browser's DSL. Part of both pages, so the delta between them is what the form page adds.
  */
object CounterList {
  def apply()(using AbstractComponent): Unit = {
    val count = Property(0)
    val items = ListProperty[String]()
    div {
      classes = "counter"
      button("+") { classes = "increment"; onClick(_ => count.set(count.get + 1)) }
      span { classes = "count"; text(count.map(_.toString)) {} }
    }
    div {
      classes = "list"
      button("Add") { classes = "add"; onClick(_ => items.add(s"Item ${items.size + 1}")) }
      button("Remove first") { classes = "remove"; onClick(_ => if (items.size > 0) { val _ = items.removeAt(0) }) }
      button("Reverse") { classes = "reverse"; onClick(_ => items.setAll(items.snapshot.reverse)) }
      ul { foreach(items)(item => li { text(item) {} }) }
    }
  }
}

/** A page's root: a div whose content is the block. */
final class PageRoot(body: AbstractComponent ?=> Unit) extends ElementComponent {
  val tagName                  = "div"
  override def compose(): Unit = DslLayer.render(this)(body)
}

object App {
  def container: dom.Element = dom.document.getElementById("app")
}
