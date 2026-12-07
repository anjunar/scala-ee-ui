package com.anjunar.scalaee.ui.bench

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.browser.UiBrowser
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.Span.span
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.statement.foreach
import org.scalajs.dom

import scala.scalajs.js
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** B-UI4 in a browser (UI2): U0's programs (u0/bench/programs/Programs.scala, B-U2a and B-U2b), the same calls on the
  * 2.0 core, so that U0's harness (u0/bench/tools/browser.mjs, label 20) times them as it timed 1.1.7's. Only the API's
  * shape differs: the root is mounted into a render root, the list is Scala EE Property's, a row moves with
  * `ListProperty.move` instead of 1.1.7's removal and insertion, and keyed rows are the keyed `foreach` over a holder of
  * the sequence.
  */
@JSExportTopLevel("bench")
object Programs {
  @JSExport val leafRows  = 5000  // a span and its text: 10,000 components, 10,000 DOM nodes
  @JSExport val boundRows = 1000
  @JSExport val listRows  = 10000

  private final class Root(body: AbstractComponent ?=> Unit) extends ElementComponent {
    val tagName                  = "div"
    override def compose(): Unit = DslLayer.render(this)(body)
  }

  private var root: AbstractComponent = null

  private def mount(container: dom.Element, body: AbstractComponent ?=> Unit): AbstractComponent =
    UiBrowser.render(container)(new Root(body))

  @JSExport def core: String = "2.0"

  @JSExport def unmountRoot(): Unit = {
    if (root != null) Runtime.unmount(root)
    root = null
  }

  // B-U2a: mount of 10,000 components.
  @JSExport def mountLeaves(container: dom.Element): Unit =
    root = mount(
      container, {
        var i = 0
        while (i < leafRows) {
          span { text(i.toString) {} }
          i += 1
        }
      }
    )

  // B-U2a: update of 1,000 bound texts, each bound to a holder of its own.
  private var values: js.Array[Property[String]] = null

  @JSExport def mountTexts(container: dom.Element): Unit = {
    values = js.Array()
    var i = 0
    while (i < boundRows) { values.push(Property(s"v$i")); i += 1 }
    root = mount(container, { values.foreach(value => span { text(value) {} }) })
  }

  @JSExport def updateTexts(round: Int): Unit = {
    var i = 0
    while (i < values.length) { values(i).set(s"$round:$i"); i += 1 }
  }

  // B-U2b: a rendered list of 10,000 rows; insert, remove and move.
  private var items: ListProperty[String] = null

  @JSExport def mountRows(container: dom.Element): Unit = {
    items = ListProperty.from((0 until listRows).map(_.toString))
    root = mount(container, { ul { foreach(items) { value => li { text(value) {} } } } })
  }

  @JSExport def rowCount(): Int = items.size

  @JSExport def insertFront(n: Int): Unit  = repeat(n)(items.insert(0, "f"))
  @JSExport def insertMiddle(n: Int): Unit = repeat(n)(items.insert(items.size / 2, "m"))
  @JSExport def removeFront(n: Int): Unit  = repeat(n)(items.removeAt(0))
  @JSExport def removeMiddle(n: Int): Unit = repeat(n) { val _ = items.removeAt(items.size / 2) }
  @JSExport def moveToFront(n: Int): Unit  = repeat(n)(items.move(items.size / 2, 0))

  // B-U2b, keyed: 10,000 keyed rows; one row moves from the middle to the front per step.
  private var keys: Property[Seq[String]] = null

  @JSExport def mountKeyed(container: dom.Element): Unit = {
    keys = Property(Vector.tabulate(listRows)(_.toString))
    // Directly in the root, as 1.1.7's keyed children were.
    root = mount(container, { foreach(keys, identity[String])(value => li { text(value) {} }) })
  }

  @JSExport def moveKeyedToFront(n: Int): Unit = repeat(n) {
    val current = keys.get
    val middle  = current.length / 2
    keys.set(current(middle) +: current.patch(middle, Nil, 1))
  }

  private inline def repeat(n: Int)(inline body: Unit): Unit = {
    var i = 0
    while (i < n) { body; i += 1 }
  }
}
