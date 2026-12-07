package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{AttributeDsl, ElementComponent}
import com.anjunar.scalaee.ui.html.AttributeDsl.id
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only. The moves 2.0 adds to 1.1.7's (`test/moves.spec.mjs`): a row of a list moves as one step of
  * the list's change, and a keyed reorder moves its rows in one go; both keep the row's nodes, its focus and the
  * selection inside it, which the host reads once per move (UI2, D7).
  */
@JSExportTopLevel("moveFixtures")
object MoveFixtures {
  private final class Root(body: AbstractComponent ?=> Unit) extends ElementComponent {
    val tagName                  = "div"
    override def compose(): Unit = DslLayer.render(this)(body)
  }

  private var root: AbstractComponent     = null
  private var items: ListProperty[String] = null
  private var keys: Property[Seq[String]] = null

  /** A row that can hold the focus and a caret: an editable item with its value as id and text. */
  private def row(value: String)(using AbstractComponent): Unit =
    li {
      id = value
      summon[AttributeDsl].setAttribute("contenteditable", "true")
      text(value) {}
    }

  @JSExport def mountList(container: dom.Element, values: js.Array[String]): Unit = {
    keys = null
    items = ListProperty.from(values.toSeq)
    root = UiBrowser.render(container)(new Root({ ul { foreach(items)(value => row(value)) } }))
  }

  @JSExport def move(from: Int, to: Int): Unit = items.move(from, to)

  @JSExport def mountKeyed(container: dom.Element, values: js.Array[String]): Unit = {
    items = null
    keys = Property(values.toSeq)
    root = UiBrowser.render(container)(new Root({ ul { foreach(keys, identity[String])(value => row(value.get)) } }))
  }

  @JSExport def reorder(values: js.Array[String]): Unit = keys.set(values.toSeq)

  @JSExport def order(): js.Array[String] =
    if (items != null) items.snapshot.toJSArray else keys.get.toJSArray
}
