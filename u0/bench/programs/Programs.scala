package u0

import org.scalajs.dom
import u0.Compat.*
import ui.core.component.AbstractComponent
import ui.core.layout.Li.li
import ui.core.layout.Span.span
import ui.core.layout.TextComponent.text
import ui.core.layout.Ul.ul
import ui.core.state.{ListProperty, Property}
import ui.core.statement.Foreach.foreach

import scala.scalajs.js
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** B-U2a and B-U2b (scalajs-ui 2.0, section 16) in a browser. Each export does one thing; the harness
  * (tools/browser.mjs) times the call and forces a layout afterwards, so the same harness measures any core.
  */
@JSExportTopLevel("bench")
object Programs {
  @JSExport val leafRows  = 5000  // a span and its text: 10,000 components, 10,000 DOM nodes
  @JSExport val boundRows = 1000
  @JSExport val listRows  = 10000

  private var root: AbstractComponent = null

  @JSExport def core: String = Compat.name

  @JSExport def unmountRoot(): Unit = {
    if (root != null) unmount(root)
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
    val initial = js.Array[String]()
    var i       = 0
    while (i < listRows) { initial.push(i.toString); i += 1 }
    items = ListProperty(initial)
    root = mount(container, { ul { foreach(items) { value => li { text(value) {} } } } })
  }

  @JSExport def rowCount(): Int = items.length

  @JSExport def insertFront(n: Int): Unit = repeat(n)(items.insert(0, "f"))
  @JSExport def insertMiddle(n: Int): Unit = repeat(n)(items.insert(items.length / 2, "m"))
  @JSExport def removeFront(n: Int): Unit = repeat(n)(items.remove(0))
  @JSExport def removeMiddle(n: Int): Unit = repeat(n)(items.remove(items.length / 2))
  @JSExport def moveToFront(n: Int): Unit = repeat(n)(move(items, items.length / 2, 0))

  // B-U2b, keyed: 10,000 keyed rows; one row moves from the middle to the front per step.
  private var keyed: Keyed       = null
  private var keys: Vector[String] = Vector.empty

  @JSExport def mountKeyed(container: dom.Element): Unit = {
    keys = Vector.tabulate(listRows)(_.toString)
    root = mount(container, { keyed = keyedRows(keys) })
  }

  @JSExport def moveKeyedToFront(n: Int): Unit = repeat(n) {
    val middle = keys.length / 2
    keys = keys(middle) +: keys.patch(middle, Nil, 1)
    keyed.setItems(keys)
  }

  private inline def repeat(n: Int)(inline body: Unit): Unit = {
    var i = 0
    while (i < n) { body; i += 1 }
  }
}
