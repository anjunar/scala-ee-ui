package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.browser.{BrowserMarkers, ComposesLate, Engine, Rendering}
import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer

import scala.concurrent.{ExecutionContext, Future}
import scala.util.{Failure, Success, Try}

/** Content that composes when a future completes (12.3). The render waits for it: a server render before it
  * serializes, a hydration before it completes; its late composition claims the server's nodes while the hydration is
  * open, through its anchors' stream, as 1.x's captured cursor did.
  */
class FetchComponent[A](
    load: () => Future[A]
)(
    renderLoaded: A => AbstractComponent ?=> Unit
)(
    renderFailed: Throwable => AbstractComponent ?=> Unit
)(
    ec: ExecutionContext
) extends AbstractCustomComponent
    with ComposesLate {

  override def compose(): Unit = {
    val rendering =
      Future
        .fromTry(Try(load()))
        .flatten
        .transform { result =>
          Try {
            if (isBound) {
              try
                result match {
                  case Success(value) => renderLoaded(value)(using this)
                  case Failure(error) => renderFailed(error)(using this)
                }
              finally BrowserMarkers.finishClaims(this)
            }
          }
        }(using Engine.continuing(this, ec))

    Rendering.asyncContext(using this) match {
      case Some(async) => async.add(rendering)
      case None        => rendering.failed.foreach(ec.reportFailure)(using ec)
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
