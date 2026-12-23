package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.{AbstractComponent, AbstractCustomComponent}
import com.anjunar.scalaee.ui.dsl.DslLayer

import scala.concurrent.Future

/** @param status
  *   HTTP status this route represents. `200` for ordinary pages; an error page declares its own so
  *   that the status lives next to the page expressing it rather than being derived somewhere in
  *   the router. See [[Route.error]].
  */
final case class Route(
    path: String,
    load: RouteContext => Future[AbstractComponent],
    constraints: Map[String, String => Boolean] = Map.empty,
    children: Seq[Route] = Nil,
    status: Int = 200
)

object Route {

  final class BlockComponent(
      renderBlock: AbstractComponent ?=> Unit
  ) extends AbstractCustomComponent {

    override def compose(): Unit = {
      DslLayer.render(this) {
        renderBlock(using this)
      }
    }
  }

  def route(
      path: String,
      constraints: Map[String, String => Boolean] = Map.empty,
      children: Seq[Route] = Nil,
      status: Int = 200
  )(load: RouteContext => Future[AbstractComponent]): Route =
    Route(
      path = path,
      load = load,
      constraints = constraints,
      children = children,
      status = status
    )

  def view(
      path: String,
      constraints: Map[String, String => Boolean] = Map.empty,
      children: Seq[Route] = Nil
  )(load: RouteContext => Future[AbstractComponent]): Route =
    route(path, constraints, children)(load)

  /** A page that lasts while the address changes only in what `path` leaves open, a parameter, what `*` stands for or the
    * query: the router loads it once and keeps it, with its state, from `/shop/4` to `/shop/7?sort=name` on
    * `/shop/ *`. It gets the first address in its [[RouteContext]] and sees the later ones in `UrlScope.changes`, or in
    * [[Router.state]].
    *
    * It is for a page that has addresses of its own below its route, and would be built anew for each of them otherwise.
    * What is around it, the pages of the routes that hold this one, has to be the same, down to their parameters, and so
    * has the language.
    */
  def lasting(
      path: String,
      constraints: Map[String, String => Boolean] = Map.empty
  )(load: RouteContext => Future[AbstractComponent]): Route =
    route(path, constraints)(new Lasting(load))

  /** The loader of a page that lasts: a mark at the function, since a route is a case class with the fields it has. */
  private[router] final class Lasting(load: RouteContext => Future[AbstractComponent])
      extends (RouteContext => Future[AbstractComponent]) {
    override def apply(context: RouteContext): Future[AbstractComponent] = load(context)
  }

  /** A page the router forwards to when a request fails -- see [[RouterConfig.onFailure]].
    *
    * It is an ordinary route in every other respect: addressable, prerenderable, free to load data
    * and to nest. `status` is required because a page that answers a missing route with `200` is
    * the failure this whole mechanism exists to prevent.
    */
  def error(
      path: String,
      status: Int,
      children: Seq[Route] = Nil
  )(load: RouteContext => Future[AbstractComponent]): Route = {
    require(
      status >= 400 && status <= 599,
      s"An error route needs a 4xx or 5xx status, got $status for '$path'."
    )

    route(path, Map.empty, children, status)(load)
  }

  def component(render: AbstractComponent ?=> Unit): AbstractComponent =
    new BlockComponent(render)
}
