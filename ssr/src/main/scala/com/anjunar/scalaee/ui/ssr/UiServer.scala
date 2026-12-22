package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.browser.{
  AsyncRenderContext,
  Engine,
  HostElement,
  HydrationSession,
  NodeParent,
  RenderRoot,
  UiBrowser
}
import com.anjunar.scalaee.ui.component.{AbstractComponent, HostNode, Runtime, UiEnvironment}
import com.anjunar.scalaee.ui.i18n.I18nRuntime

import scala.concurrent.duration.DurationInt
import scala.concurrent.{ExecutionContext, Future, Promise}

/** A server render (1.x `SsrCursor`): every node is a string node, created in a nameless host so that a component
  * reconciled away at the very top of the tree is removed from the output the way it would be under a real element.
  * Server output always carries the anchors: hydration needs them to find a virtual component's range again.
  */
final class SsrRoot(val asyncContext: Option[AsyncRenderContext] = None) extends AbstractComponent with RenderRoot {
  private val container = new SsrHostElement("")

  private[ui] def nodeParent: NodeParent                     = container
  def isBrowser: Boolean                                     = false
  private[ui] def hydrationSession: HydrationSession | Null  = null
  override private[ui] def createHostNode(): HostNode | Null = container

  /** What the tree inserted into the root, without the nameless host's own tags. */
  def collectHtml(): String = container.renderChildrenHtml()
}

/** Rendering a tree to HTML on the server (12.1, 1.x `Runtime.renderToString`). */
object UiServer {

  val DefaultSsrTimeoutMs: Int = 10_000

  /** The environment of a server render: Node.js's event loop, as the browser's. On the JVM each call answers the
    * environment of one tree, whose turns are its UI thread (12.5): a page's own futures continue in them if the page is
    * given `environment.executionContext`, which is right on Node.js as well.
    */
  def environment(i18n: I18nRuntime = I18nRuntime.Identity): UiEnvironment =
    UiBrowser.environment(i18n)

  /** Renders `component` synchronously and disposes it. Futures it starts are not waited for. */
  def renderToString(environment: UiEnvironment = UiServer.environment())(component: AbstractComponent): String = {
    environment.dispatcher.turn {
      val root    = new SsrRoot()
      val mounted = Runtime.mountRoot(component, root, environment)
      try renderMountedRoot(mounted, root)
      finally mounted.dispose()
    }
  }

  /** Asynchronously renders an SSR tree, failing and disposing it when the deadline expires.
    *
    * Since 1.1 every task of the tree, every continuation of its futures included, runs in Node.js's async context of
    * the turn that calls this, where Node.js offers it (12.3, 12.6): a host that keeps the page's request in an
    * `AsyncLocalStorage` finds it in each of the page's calls, also after a value that other renders waited for.
    */
  def renderToStringAsync(
      environment: UiEnvironment = UiServer.environment(),
      timeoutMs: Int = DefaultSsrTimeoutMs
  )(component: AbstractComponent)(using ec: ExecutionContext): Future[String] = {
    require(timeoutMs > 0, "SSR timeout must be greater than zero")

    val async = new AsyncRenderContext()
    val root  = new SsrRoot(Some(async))
    val tree  = AsyncContext.within(environment)

    val mounted =
      try Runtime.mountRoot(component, root, tree)
      catch {
        case error: Throwable =>
          async.cancel()
          return Future.failed(error)
      }

    val timeout = Promise[Unit]()
    val timer   = Engine.after(timeoutMs.millis) {
      timeout.tryFailure(new SsrTimeoutException(timeoutMs))
    }

    Future
      .firstCompletedOf(Seq(async.drain(), timeout.future))
      .transform { result =>
        timer.close()
        if (result.isFailure) async.cancel()

        try result.map(_ => renderMountedRoot(mounted, root))
        finally mounted.dispose()
      }(using Engine.continuing(mounted, ec))
  }

  private def renderMountedRoot(component: AbstractComponent, root: SsrRoot): String =
    component._host match {
      case host: HostElement => host.renderHtml()
      // A virtual or text root has no element of its own; the nameless root holds whatever it inserted.
      case _ => root.collectHtml()
    }
}
