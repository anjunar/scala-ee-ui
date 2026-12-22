package com.anjunar.scalaee.ui.markup

import com.anjunar.scalaee.ui.browser.{AsyncRenderContext, HostElement, RenderRoot}
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.html.HeadEntry
import com.anjunar.scalaee.ui.markup.Compat.{Block, Document, Root}
import com.anjunar.scalaee.ui.remote.{Player, RemoteTree}
import com.anjunar.scalaee.ui.ssr.{SsrHostElement, SsrRoot, UiServer}

import scala.concurrent.{ExecutionContext, Future}

/** A tree of the corpus on a backend, and its markup. */
abstract class Screen(val root: AbstractComponent & RenderRoot) {
  val environment: UiEnvironment = UiServer.environment()
  def collectHtml(): String
}

/** A backend that the corpus is shown on. */
trait Stage {
  def open(async: Option[AsyncRenderContext] = None): Screen

  /** Mounts a root and returns the screen that shows it and the root component. */
  final def ssr(body: Block): (Screen, Root) = {
    val screen = open()
    (screen, Runtime.mountRoot(new Root(body), screen.root, screen.environment))
  }

  final def renderAsync(body: Block)(using ExecutionContext): Future[String] = render(new Root(body))

  final def renderDocumentAsync(entries: Seq[HeadEntry])(content: Block)(using ExecutionContext): Future[String] =
    render(new Document(entries, content))

  /** The markup once everything that `component` waits for has come. */
  protected def render(component: => AbstractComponent)(using ExecutionContext): Future[String] = {
    val async  = new AsyncRenderContext()
    val screen = open(Some(async))
    val _      = screen.environment.dispatcher.turn(Runtime.mountRoot(component, screen.root, screen.environment))
    async.drain().map(_ => screen.environment.dispatcher.turn(screen.collectHtml()))
  }
}

/** A server render, which B-UI3 compares with 1.1.7's. */
object ServerStage extends Stage {
  def open(async: Option[AsyncRenderContext]): Screen = {
    val tree = new SsrRoot(async)
    new Screen(tree) { def collectHtml(): String = tree.collectHtml() }
  }

  override protected def render(component: => AbstractComponent)(using ExecutionContext): Future[String] =
    UiServer.renderToStringAsync()(component)
}

/** A page on a server and the browser that shows it (ARCHITECTURE 16.2): the tree goes into the mirror, and whoever reads
  * the markup reads what the player made of the batches.
  *
  * @param container
  *   an empty element of the backend whose nodes the player makes
  */
final class PlayedStage(anchors: Boolean, container: () => HostElement, read: HostElement => String) extends Stage {
  def open(async: Option[AsyncRenderContext]): Screen = {
    val tree    = new RemoteTree((error, where) => throw new IllegalStateException(where, error), anchors, async)
    val element = container()
    val player  = new Player(element, (_, _, _, _) => ())
    new Screen(tree.root) {
      def collectHtml(): String = {
        val batch = tree.batch()
        if (batch != null) { val _ = player.play(batch.nn) }
        read(element)
      }
    }
  }
}

object PlayedStage {

  /** On the string backend's nodes, with the comments that a server render has. */
  def onStrings: PlayedStage =
    new PlayedStage(true, () => new SsrHostElement("div"), element => element.asInstanceOf[SsrHostElement].renderChildrenHtml())
}
