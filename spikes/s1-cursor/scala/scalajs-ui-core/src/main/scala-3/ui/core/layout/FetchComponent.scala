package ui.core.layout

import ui.core.component.{AbstractComponent, Rendering, Runtime}
import ui.core.dsl.DslLayer

import scala.concurrent.{ExecutionContext, Future}
import scala.util.Try

class FetchComponent[A](
    load: () => Future[A]
)(
    renderLoaded: A => AbstractComponent ?=> Unit
)(
    renderFailed: Throwable => AbstractComponent ?=> Unit
)(
    ec: ExecutionContext
) extends AbstractComponent {

  override val tagName: String = ""

  override def compose(): Unit = {
    // S1: the cursor of the initial composition, captured as 1.x captured it in its
    // DynamicMountPoint. It is the component's own content cursor: for a virtual host, the range's
    // cursor, otherwise the cursor it was composed with.
    val initialCursor = Runtime.cursorFor(this)

    val rendering =
      Future
        .fromTry(Try(load()))
        .flatten
        .transform { result =>
          Try {
            if (isBound) {
              // The late render continues the initial composition: during hydration it claims the
              // server's nodes, exactly once. Anything mounted afterwards goes before the end anchor.
              Runtime.composing[Unit](this, initialCursor) {
                given AbstractComponent = this
                result.fold(renderFailed, renderLoaded)
              }
            }
          }
        }(ec)

    Rendering.asyncContext(using this) match {
      case Some(async) => async.add(rendering)
      case None        => rendering.failed.foreach(ec.reportFailure)(ec)
    }
  }
}

object FetchComponent {

  def fetch[A](
      load: () => Future[A]
  )(
      renderLoaded: A => AbstractComponent ?=> Unit
  )(
      renderFailed: Throwable => AbstractComponent ?=> Unit
  )(using
      parent: AbstractComponent,
      ec: ExecutionContext
  ): FetchComponent[A] =
    DslLayer.child(new FetchComponent(load)(renderLoaded)(renderFailed)(ec)) {}
}
