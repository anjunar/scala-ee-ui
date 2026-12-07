package s1compare

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.document.{DocumentHead, HeadEntry}
import ui.core.dsl.DslLayer
import ui.core.layout.{Body, Head, Html, TextComponent}
import ui.core.render.SsrCursor

import scala.concurrent.{ExecutionContext, Future}

/** S1's side of the comparison: the core without a cursor in any signature. */
object Compat {
  val name = "s1"

  type Block = AbstractComponent ?=> Unit

  final class Root(body: Block) extends AbstractComponent {
    val tagName = "main"
    override def compose(): Unit = DslLayer.render(this)(body)
  }

  /** An element with one text child, composed by the component itself. */
  final class Element(val tagName: String, value: String) extends AbstractComponent {
    val text                     = new TextComponent(value)
    override def compose(): Unit = Runtime.mount(text, this)
  }

  /** Mounts a root into a server render; returns the render's target and the root. */
  def ssr(body: Block): (SsrCursor, Root) = {
    val cursor = new SsrCursor()
    (cursor, Runtime.mountRoot(new Root(body), cursor))
  }

  /** Mounts a component below `parent` after `parent` has composed. */
  def mountLater[C <: AbstractComponent](component: C, parent: AbstractComponent): C =
    Runtime.mount(component, parent)

  def renderAsync(body: Block)(using ExecutionContext): Future[String] =
    Runtime.renderToStringAsync(new Root(body))

  /** A whole document as 1.x's demo composes it (AppDocument): the head entries are bound after the body. */
  final class Document(entries: Seq[HeadEntry], content: Block) extends Html {
    private val documentHead = new DocumentHead

    override def compose(): Unit = {
      DocumentHead.provide(documentHead)(using this)
      documentHead.htmlAttribute("lang", "en")
      DslLayer.render(this) {
        Head.head {}
        Body.body { content }
      }
    }

    override def afterCompose(): Unit = documentHead.bind(entries*)(using this)
  }

  def renderDocumentAsync(entries: Seq[HeadEntry])(content: Block)(using ExecutionContext): Future[String] =
    Runtime.renderToStringAsync(new Document(entries, content))
}
