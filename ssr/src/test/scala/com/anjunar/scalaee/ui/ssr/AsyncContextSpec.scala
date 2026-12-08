package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.TextComponent.text
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{ExecutionContext, Future, Promise}
import scala.scalajs.concurrent.JSExecutionContext
import scala.scalajs.js

/** 12.3 and 12.6, the stack plan's A-U2 (E-UI17): every task of a server render runs in Node.js's async context of the
  * turn that started it, also the continuation of a future that another render's turn completed. The host's
  * `AsyncLocalStorage` stands for the Anjunar stack's, which keeps a page's request there.
  */
class AsyncContextSpec extends AsyncFlatSpec with Matchers {

  // The event loop, as the renders' own continuations: the suite's serial context would not see them.
  override implicit def executionContext: ExecutionContext = JSExecutionContext.queue

  private val storage =
    js.Dynamic.newInstance(js.Dynamic.global.process.getBuiltinModule("node:async_hooks").AsyncLocalStorage)()

  private def within[T](request: String)(body: => T): T =
    storage.run(request, (() => body): js.Function0[T]).asInstanceOf[T]

  private def request(): String = {
    val current = storage.getStore()
    if (js.isUndefined(current)) "none" else current.asInstanceOf[String]
  }

  /** A page that shows the request its continuation runs in, once a value every page waits for has come. */
  private final class Page(shared: Future[String]) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit = {
      given ExecutionContext = environment.executionContext
      DslLayer.render(this) {
        fetch(() => shared.map(value => s"$value for ${request()}"))(line => text(line) {})(error => throw error)
      }
    }
  }

  "AsyncContext" should "find Node.js's async context" in {
    AsyncContext.capture() should not be empty
  }

  "A future's continuation on the plain environment" should "start in the context of the turn that completed it" in {
    val shared = Promise[String]()
    val seen   = within("ann")(shared.future.map(_ => request())(using UiServer.environment().executionContext))
    within("completer")(shared.success("loaded"))
    seen.map(_ shouldBe "completer")
  }

  "A server render" should "run each continuation in the async context of the turn that started it" in {
    val shared = Promise[String]()
    val pages  = Seq("ann", "bob", "cem").map(user => within(user)(UiServer.renderToStringAsync()(new Page(shared.future))))
    within("completer")(shared.success("settings"))
    Future.sequence(pages).map { html =>
      html shouldBe Seq("ann", "bob", "cem").map(user =>
        s"<main><!--ui:FetchComponent:start-->settings for $user<!--ui:FetchComponent:end--></main>"
      )
    }
  }

  it should "keep the context of each render when the value came in one of them" in {
    val shared = Promise[String]()
    val pages  = Seq("ann", "bob").map(user => within(user)(UiServer.renderToStringAsync()(new Page(shared.future))))
    within("ann")(shared.success("settings"))
    Future.sequence(pages).map(_.map(_.contains("settings for ann"))).map(_ shouldBe Seq(true, false))
  }
}
