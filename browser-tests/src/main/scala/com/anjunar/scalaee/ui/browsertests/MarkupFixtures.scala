package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, DomHostElement, DomRoot, EventLoopDispatcher, HostElement}
import com.anjunar.scalaee.ui.markup.{Corpus, PlayedStage, Screen, Stage}
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.ExecutionContext
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only. The corpus of `markupCheck` on the DOM: rendered by a client, and by a page on a server whose
  * batches the player plays into the DOM (ARCHITECTURE 16.2, test/markup.spec.mjs).
  */
@JSExportTopLevel("markupFixtures")
object MarkupFixtures {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  private def container(): dom.Element = dom.document.createElement("div")

  private def rendered(anchors: Boolean): Stage = new Stage {
    def open(async: Option[AsyncRenderContext]): Screen = {
      val element = container()
      new Screen(new DomRoot(element, async)) { def collectHtml(): String = read(element, anchors) }
    }
  }

  private def played(anchors: Boolean): Stage =
    new PlayedStage(anchors, () => new DomHostElement(container()), host => read(host.underlying.asInstanceOf[dom.Node], anchors))

  /** Every state of the corpus on both, as `scenario|step|content`. The player needs no comment of a virtual component:
    * without `anchors` it gets none, and the client's are left out.
    */
  @JSExport def run(anchors: Boolean): js.Promise[js.Dictionary[js.Array[String]]] = {
    def lines(stage: Stage) = {
      val out    = mutable.ArrayBuffer.empty[String]
      val corpus = new Corpus(stage, line => { val _ = out += line })
      corpus.sync()
      corpus.async().map(_ => out.toJSArray)
    }
    val both = for {
      client <- lines(rendered(anchors))
      remote <- lines(played(anchors))
    } yield js.Dictionary("rendered" -> client, "played" -> remote)
    both.toJSPromise
  }

  /** The nodes one by one, where `innerHTML` would show two texts as one; attributes by name, as their order says
    * nothing.
    */
  private def read(node: dom.Node, anchors: Boolean): String = {
    val children = (0 until node.childNodes.length).map(node.childNodes(_)).map {
      case text: dom.Text       => s"\"${text.data}\""
      case comment: dom.Comment => if (anchors || !comment.data.startsWith("ui:")) s"<!--${comment.data}-->" else ""
      case element: dom.Element =>
        val attributes = (0 until element.attributes.length).map(element.attributes(_)).map(a => s" ${a.name}=\"${a.value}\"").sorted.mkString
        val value      = element match {
          case area: dom.HTMLTextAreaElement => s"[${area.value}]"
          case _                             => ""
        }
        s"<${element.tagName.toLowerCase}$attributes>$value${read(element, anchors)}</>"
      case other => other.nodeName
    }
    children.mkString
  }
}
