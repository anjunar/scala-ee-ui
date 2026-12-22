package com.anjunar.scalaee.ui.router

import com.anjunar.scalaee.ui.component.AbstractComponent

import scala.annotation.StaticAnnotation
import scala.concurrent.Future
import scala.util.control.NonFatal

/** What a page's method answers: the component, once its data is there. The method's body has the [[RouteContext]]:
  * `summon[RouteContext].locale`.
  */
type Page = RouteContext ?=> Future[AbstractComponent]

/** The address of a page, on its method in a [[PageContract]].
  *
  * @param path
  *   `/posts/:slug/edit`: `:slug` is the method's parameter `slug`, one segment; `*path` at the end is a `String`
  *   parameter for the rest of the path. It is written as it reads, not encoded. The method's other parameters are the
  *   query's.
  * @param status
  *   200, or the 4xx or 5xx that an error page stands for (see [[RouterConfig.onFailure]])
  * @param inside
  *   the name of the page in whose `routerOutlet()` this one stands; its path begins with that page's
  */
final class At(path: String, status: Int = 200, inside: String = "") extends StaticAnnotation

/** The pages of an application as a contract, like the trait of a REST service: every page is a method, its parameters
  * are what its address carries, and one implementation makes the pages.
  *
  * {{{
  * trait Pages:
  *   @At("/")                       def posts(search: Search = Search()): Page
  *   @At("/posts/:slug")            def post(slug: String): Page
  *   @At("/not-found", status = 404) def notFound: Page
  *
  * object Pages extends PageContract[Pages]
  *
  * routerLink(Pages(_.post(slug))) { text("Read on") {} }   // a link
  * new Router(Pages.routes(new BlogPages(api)), url)        // the router's table, from an implementation
  * }}}
  *
  * The compiler then knows every page and what it takes. A link to a page that is not there, a value that is missing or
  * of another type, a page without an implementation, two pages at one address: none of them compiles. An address whose
  * values cannot be read (`/posts/abc` where a number stands) is not the page's, and the router answers "not found".
  *
  * The compiler writes the addresses and the routes out; nothing is read at run time. It writes the routes where the
  * companion is declared, `object Pages extends PageContract[Pages]`, and a mistake in the contract is reported there.
  */
abstract class PageContract[C](using table: PageTable[C]) {

  /** The address of the page that `page` calls: `Pages(_.post(slug))`. The page's method is not run. A parameter left
    * to its default stays out of the address.
    */
  inline def apply(inline page: C => Page): PageAddress =
    ${ PageMacro.address[C]('page) }

  /** The routes of all pages of the contract. Their order is by their paths, so that a word comes before a parameter,
    * and does not depend on the order of the methods.
    */
  def routes(pages: C): Seq[Route] =
    table.routes(pages)
}

/** The routes of the contract `C`, from an implementation. The compiler writes one for every [[PageContract]], beside
  * the contract: a build that compiles only what a change concerns would not write a table elsewhere again when the
  * contract gets a page.
  */
final class PageTable[C](private[router] val routes: C => Seq[Route])

object PageTable {
  inline given written[C]: PageTable[C] =
    ${ PageMacro.table[C] }
}

/** What the code of a [[PageTable]] calls. */
object PageContract {

  /** A parameter of a page, from the path or from the query. */
  sealed abstract class Parameter[T] {
    private[router] def constraint: Option[(String, String => Boolean)]
    private[router] def isReadable(query: QueryParams): Boolean
    private[router] def read(context: RouteContext): Option[T]
  }

  def inPath[T](name: String, value: PathValue[T]): Parameter[T] =
    new InPath(name, value)

  /** The rest of the path, under the router's name for it. */
  def restOfPath: Parameter[String] =
    new InPath("*", summon[PathValue[String]])

  def inQuery[T](name: String, value: QueryValue[T], default: Option[() => T]): Parameter[T] =
    new InQuery(name, value, default)

  def route(path: String, status: Int, children: Seq[Route], parameters: Parameter[?]*)(
      call: (RouteContext, IndexedSeq[Any]) => Future[AbstractComponent]
  ): Route =
    Route(
      path = path,
      load = new Load(parameters, call),
      constraints = parameters.flatMap(_.constraint).toMap,
      children = children,
      status = status
    )

  /** Whether the pages of `matches` can read `query`. The router asks before it loads one: an address that a page
    * cannot read is no address of the application, as one whose path fits no route.
    */
  private[router] def areReadable(matches: List[RouteMatch], query: QueryParams): Boolean =
    matches.forall(_.route.load match {
      case load: Load => load.isReadable(query)
      case _          => true
    })

  private final class Load(
      parameters: Seq[Parameter[?]],
      call: (RouteContext, IndexedSeq[Any]) => Future[AbstractComponent]
  ) extends (RouteContext => Future[AbstractComponent]) {

    def isReadable(query: QueryParams): Boolean =
      parameters.forall(_.isReadable(query))

    def apply(context: RouteContext): Future[AbstractComponent] =
      call(
        context,
        parameters.iterator
          .map(parameter =>
            parameter.read(context).getOrElse {
              // Only a route that the application rebuilt with another path or without its constraints comes here.
              throw new IllegalArgumentException(s"The address '${context.url}' lacks a value of the page's.")
            }
          )
          .toVector
      )
  }

  private final class InPath[T](name: String, value: PathValue[T]) extends Parameter[T] {
    private[router] def constraint: Option[(String, String => Boolean)] =
      Some(name -> (value.read(_).nonEmpty))

    private[router] def isReadable(query: QueryParams): Boolean =
      true

    private[router] def read(context: RouteContext): Option[T] =
      context.pathParams.get(name).flatMap(value.read)
  }

  private final class InQuery[T](name: String, value: QueryValue[T], default: Option[() => T]) extends Parameter[T] {
    private[router] def constraint: Option[(String, String => Boolean)] = None

    private[router] def isReadable(query: QueryParams): Boolean =
      try QueryValue.readOr(value, name, query, default).nonEmpty
      catch {
        // The application's own failure: the load meets it again and hands it to `onFailure`.
        case NonFatal(_) => true
      }

    private[router] def read(context: RouteContext): Option[T] =
      QueryValue.readOr(value, name, context.queryParams, default)
  }
}
