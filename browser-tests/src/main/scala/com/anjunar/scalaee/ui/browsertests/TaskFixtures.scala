package com.anjunar.scalaee.ui.browsertests

import com.anjunar.scalaee.cdi.se.{SeContainer, SeContainerInitializer}
import com.anjunar.scalaee.ui.browser.{EventLoopDispatcher, UiBrowser}
import com.anjunar.scalaee.ui.cdi.{Cdi, RenderScopes, RootScope}
import com.anjunar.scalaee.ui.rest.RenderRequest
import com.anjunar.scalaee.ui.sample.web.{TaskPage, TaskSession}
import com.anjunar.scalaee.ui.ssr.UiServer
import org.scalajs.dom

import scala.concurrent.ExecutionContext
import scala.scalajs.js
import scala.scalajs.js.JSConverters.*
import scala.scalajs.js.annotation.{JSExport, JSExportTopLevel}

// UI5's exit (22.1): the sample's data page, whose services are beans, rendered by the server on Node.js for the
// request's user (npm/browser-tests/server.mjs calls `taskServer`), hydrated in the browser (`taskClient`), and calling
// the server through the JAX-RS client on both sides (test/tasks.spec.mjs).

@JSExportTopLevel("taskServer")
object TaskServer {
  // Made on the first request, where no request is active, as a server makes them at start-up (D2).
  private var container: SeContainer  = null
  private var scopes: RenderScopes    = null

  /** The page's content for the request from `origin` with `cookie`: a render scope of its own, its request filled in
    * the first turn, the render awaited, the request ended.
    */
  @JSExport def render(origin: String, cookie: String): js.Promise[String] = {
    if (container == null) {
      container = SeContainerInitializer().initialize()
      scopes = new RenderScopes(container)
    }
    val scope       = scopes.begin()
    val environment = scope.environment(UiServer.environment())
    given ExecutionContext = environment.executionContext
    scope
      .run {
        container.select[RenderRequest].get.begin(origin, if (cookie.isEmpty) Nil else Seq("cookie" -> cookie))
        val page = new TaskPage
        Cdi.provide(container)(using page)
        UiServer.renderToStringAsync(environment)(page)
      }
      .andThen(_ => scope.close())
      .toJSPromise
  }
}

@JSExportTopLevel("taskClient")
object TaskClient {
  private given ExecutionContext = EventLoopDispatcher.executionContext

  private var container: SeContainer = null

  /** Hydrates the server's markup in `root`: the page is one request (D2); the promise completes with the hydration,
    * which waits for the page's call as the server's render did.
    */
  @JSExport def hydrate(root: dom.Element): js.Promise[Unit] = {
    container = SeContainerInitializer().initialize()
    val _    = RootScope.page(container)
    val page = new TaskPage
    Cdi.provide(container)(using page)
    UiBrowser.hydrate(root)(page).complete().toJSPromise
  }

  /** The board as the page's request-scoped bean holds it. */
  @JSExport def model(): js.Array[String] =
    container
      .select[TaskSession]
      .get
      .board
      .tasks
      .snapshot
      .map(task => s"${task.id} ${task.title.get}${if (task.done.get) " (done)" else ""}")
      .toJSArray
}
