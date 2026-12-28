package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.ui.browser.{EventLoopDispatcher, UiBrowser}
import com.anjunar.scalaee.ui.component.AbstractComponent
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.Div
import com.anjunar.scalaee.ui.html.Div.div
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.i18n.{I18nConfig, I18nLocale, I18nResolver, I18nRuntime, MessageCatalog}
import com.anjunar.scalaee.ui.router.RouterLink.routerLink
import com.anjunar.scalaee.ui.router.{Route, Router, RouterConfig}
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalajs.dom

import scala.collection.mutable
import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

/** Test application only. 1.1.7's `AsyncHydrationSpec` of the router (test/router.spec.mjs): it asked a test cursor
  * whether the router claimed or adopted the server's range of a route. Without a cursor the question is put to a real
  * hydration: the server's markup is rendered here with the string backend and put into the page, the page keeps the
  * server's nodes, and after the hydration it reads which of them stayed.
  */
@JSExportTopLevel("routerFixtures")
object RouterFixtures {
  // The router completes loaders synchronously, as 1.x's suite did with its parasitic context.
  private given ExecutionContext = ExecutionContext.parasitic

  private def page(label: String): AbstractComponent = Route.component { text(label) {} }

  private var pending: Promise[AbstractComponent]   = null
  private var router: Router                         = null
  private var hydration: UiBrowser.Hydration[Router] = null
  private val events                                 = mutable.ArrayBuffer.empty[String]

  /** The routes of a scenario: `/` with one loader, or `/parent/child` with a resolved parent and a child loader. */
  private def routes(nested: Boolean, load: () => Future[AbstractComponent]): Seq[Route] =
    if (!nested) Seq(Route.view("/")(_ => load()))
    else
      Seq(
        Route.view("/parent", children = Seq(Route.view("child")(_ => load()))) { _ =>
          Future.successful(Route.component {
            text("parent") {}
            Router.routerOutlet()
          })
        }
      )

  private def path(nested: Boolean): String = if (nested) "/parent/child" else "/"

  /** Renders the scenario on the server with `serverText` as the route's content and puts the markup into `target`. */
  @JSExport def serve(target: dom.Element, serverText: String, nested: Boolean): Unit =
    target.innerHTML =
      UiServer.renderToString()(new Router(routes(nested, () => Future.successful(page(serverText))), path(nested)))

  /** Hydrates the server's markup in `target` with a router whose loader is `client`: `pending`, `resolved` (the
    * server's text at once) or `failed` (a loader that fails at once).
    */
  @JSExport def hydrate(target: dom.Element, client: String, serverText: String, nested: Boolean): Unit = {
    events.clear()
    pending = Promise[AbstractComponent]()
    val load: () => Future[AbstractComponent] = client match {
      case "pending"  => () => pending.future
      case "resolved" => () => Future.successful(page(serverText))
      case "failed"   => () => Future.failed(new RuntimeException("Laden fehlgeschlagen"))
      case other      => throw new IllegalArgumentException(other)
    }
    router = new Router(routes(nested, load), path(nested))
    router.onPageLoad(_ => events += "load")
    router.onPageResolved(_ => events += s"resolved: ${target.textContent}")
    hydration = UiBrowser.hydrate(target)(router)(using EventLoopDispatcher.executionContext)
  }

  @JSExport def resolve(label: String): Unit = pending.success(page(label))

  @JSExport def fail(message: String): Unit = pending.failure(new RuntimeException(message))

  /** Completes the hydration: every server node must have been claimed or adopted. */
  @JSExport def complete(): js.Promise[Unit] =
    hydration.complete()(using EventLoopDispatcher.executionContext).toJSPromise

  @JSExport def loading(): Boolean = router.loading.get

  @JSExport def log(): js.Array[String] = events.toJSArray

  @JSExport def unmount(): Unit = hydration.abandon()

  /** A list and an item of it, on the window's own history. */
  @JSExport def open(target: dom.Element, address: String): Unit = {
    val pages = Seq("/list", "/item").map(path => Route.view(path)(context => Future.successful(page(s"$path as ${context.url}"))))
    router = new Router(pages, address)
    val _ = UiBrowser.render(target)(router)
  }

  /** The same pages for a site in German alone, whose addresses name the language or do not, below a link to each. */
  @JSExport def openInGerman(target: dom.Element, address: String, localeInPath: Boolean): Unit = {
    val german = I18nLocale("de")
    val paths  = Seq("/list", "/item")
    router = new Router(
      paths.map(path => Route.view(path)(context => Future.successful(page(s"$path as ${context.url}")))),
      address,
      RouterConfig(basePath = "", localeInPath = localeInPath)
    )
    val languages = I18nConfig(I18nResolver(MessageCatalog.empty), Seq(german), german)
    val _ = UiBrowser.render(target, UiBrowser.environment(I18nRuntime.managed(languages))) {
      new Div {
        override def compose(): Unit = {
          Router.provide(router)(using this)
          DslLayer.render(this) {
            paths.foreach(path => routerLink(path) { text(s"to $path") {} })
            div { DslLayer.child(router) {} }
          }
        }
      }
    }
  }

  @JSExport def go(path: String): Unit = router.navigate(path)

  @JSExport def leave(path: String): Unit = router.back(path)
}
