package com.anjunar.scalaee.ui.markup

import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.{Body, DocumentHead, ElementComponent, Head, HeadEntry, Html, TextComponent}
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}

import scala.concurrent.{ExecutionContext, Future}

/** The 2.0 side of S1's comparison: what differs between the kernels, so that the corpus reads as S1's. */
object Compat {
  val name = "2.0"

  type Block = AbstractComponent ?=> Unit

  final class Root(body: Block) extends ElementComponent {
    val tagName                  = "main"
    override def compose(): Unit = DslLayer.render(this)(body)
  }

  /** An element with one text child, composed by the component itself. */
  final class Element(val tagName: String, value: String) extends ElementComponent {
    val text                     = new TextComponent(value)
    override def compose(): Unit = { val _ = Runtime.mount(text, this) }
  }

  /** Mounts a root into a server render; returns the render's root host and the root component. */
  def ssr(body: Block): (SsrRoot, Root) = {
    val root = new SsrRoot()
    (root, Runtime.mountRoot(new Root(body), root, UiServer.environment()))
  }

  /** Runs `body` below `parent` after `parent` has composed. */
  def mountLater(parent: Root)(body: Block): Unit =
    DslLayer.renderInto(parent)(body)

  def renderAsync(body: Block)(using ExecutionContext): Future[String] =
    UiServer.renderToStringAsync()(new Root(body))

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
    UiServer.renderToStringAsync()(new Document(entries, content))
}
