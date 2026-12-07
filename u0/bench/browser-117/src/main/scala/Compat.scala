package u0

import org.scalajs.dom
import ui.core.component.{AbstractComponent, Runtime}
import ui.core.dsl.DslLayer
import ui.core.layout.TextComponent
import ui.core.render.{Cursor, DomCursor}
import ui.core.state.ListProperty
import ui.core.statement.KeyedChildren
import ui.core.statement.KeyedChildren.keyedChildren

/** What differs between scalajs-ui 1.1.7 and a later core: the block type, how a root is mounted, how a row moves,
  * how keyed rows are written. `programs/` uses nothing else of the API's shape.
  */
object Compat {
  val name = "1.1.7"

  type Block = AbstractComponent ?=> Cursor ?=> Unit

  final class Root(body: Block) extends AbstractComponent {
    val tagName = "div"
    override def compose(cursor: Cursor): Unit = DslLayer.render(this, cursor)(body)
  }

  def mount(container: dom.Element, body: Block): AbstractComponent =
    Runtime.mount(new Root(body), DomCursor.root(container))

  def unmount(root: AbstractComponent): Unit = Runtime.unmount(root)

  /** 1.1.7's list has no move: a row moves by being removed and inserted, so its component is rebuilt. */
  def move[V](items: ListProperty[V], from: Int, to: Int): Unit = {
    val value = items.remove(from)
    items.insert(to, value)
  }

  /** An element with one text child, composed by the component itself. */
  final class Element(val tagName: String, value: String) extends AbstractComponent {
    val text                                   = new TextComponent(value)
    override def compose(cursor: Cursor): Unit = Runtime.mount(text, cursor, Some(this))
  }

  trait Keyed {
    def setItems(values: Seq[String]): Unit
  }

  /** Keyed rows: a row whose key stays keeps its component, and a reorder moves nodes. */
  def keyedRows(values: Seq[String])(using AbstractComponent, Cursor): Keyed = {
    val group: KeyedChildren[String, String, Element] =
      keyedChildren(values)(identity)(value => new Element("li", value))((element, value) => element.text.setText(value))
    new Keyed {
      def setItems(values: Seq[String]): Unit = group.setItems(values)
    }
  }
}
