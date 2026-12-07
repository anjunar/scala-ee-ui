package u0.pages

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.statement.foreach
import com.anjunar.scalaee.ui.u0.dom.*
import org.scalajs.dom

/** P0's content, part of every page: a counter and a list on Scala EE Property. */
object CounterList:
  def apply()(using AbstractComponent): Unit =
    val count = Property(0)
    val items = ListProperty[String]()
    div {
      classes("counter")
      button { classes("increment"); text("+"); onClick(count.modify(_ + 1)) }
      span { classes("count"); text(count.map(_.toString)) }
    }
    div {
      classes("list")
      button { classes("add"); text("Add"); onClick(items.add(s"Item ${items.size + 1}")) }
      button { classes("remove"); text("Remove first"); onClick(if items.size > 0 then items.removeAt(0)) }
      button { classes("reverse"); text("Reverse"); onClick(items.setAll(items.snapshot.reverse)) }
      ul { foreach(items)(item => li { text(item) }) }
    }

/** Where a page is mounted. */
object App:
  def container: dom.Element = dom.document.getElementById("app")
