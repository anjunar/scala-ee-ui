package s1compare

import ui.core.component.{AbstractComponent, Runtime}
import ui.core.document.{DocumentHead, HeadEntry}
import ui.core.dsl.DslLayer
import ui.core.layout.{Body, Head, Html, TextComponent}
import ui.core.render.{Cursor, SsrCursor}

import scala.concurrent.{ExecutionContext, Future}

/** 1.1.7's side of the comparison: its core as released, compiled from the scalajs-ui checkout. */
object Compat {
  val name = "original"

  type Block = AbstractComponent ?=> Cursor ?=> Unit

  final class Root(body: Block) extends AbstractComponent {
    val tagName = "main"
    override def compose(cursor: Cursor): Unit = DslLayer.render(this, cursor)(body)
  }

  /** An element with one text child, composed by the component itself. */
  final class Element(val tagName: String, value: String) extends AbstractComponent {
    val text                                   = new TextComponent(value)
    override def compose(cursor: Cursor): Unit = Runtime.mount(text, cursor, Some(this))
  }

  /** Mounts a root into a server render; returns the render's target and the root. */
  def ssr(body: Block): (SsrCursor, Root) = {
    val cursor = new SsrCursor()
    (cursor, Runtime.mount(new Root(body), cursor))
  }

  /** Mounts a component below `parent` after `parent` has composed. */
  def mountLater[C <: AbstractComponent](component: C, parent: AbstractComponent): C =
    Runtime.mount(component, Runtime.contentCursor(parent), Some(parent))

  def renderAsync(body: Block)(using ExecutionContext): Future[String] =
    Runtime.renderToStringAsync(cursor => Runtime.mount(new Root(body), cursor))

  /** A whole document as 1.x's demo composes it (AppDocument): the head entries are bound after the body. */
  final class Document(entries: Seq[HeadEntry], content: Block) extends Html {
    private val documentHead = new DocumentHead

    override def compose(cursor: Cursor): Unit = {
      DocumentHead.provide(documentHead)(using this)
      documentHead.htmlAttribute("lang", "en")
      DslLayer.render(this, cursor) {
        Head.head {}
        Body.body { content }
      }
    }

    override def afterCompose(cursor: Cursor): Unit = documentHead.bind(entries*)(using this)
  }

  def renderDocumentAsync(entries: Seq[HeadEntry])(content: Block)(using ExecutionContext): Future[String] =
    Runtime.renderToStringAsync(cursor => Runtime.mount(new Document(entries, content), cursor))
}
