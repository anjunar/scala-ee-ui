package com.anjunar.scalaee.ui.html

import com.anjunar.scalaee.ui.browser.testkit.UiAsyncSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.ssr.{Ssr, SsrRoot}
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.{Future, Promise}

class FetchComponentSpec extends AsyncFlatSpec with UiAsyncSuite with Matchers {

  "FetchComponent" should "load and render without an AsyncRenderContext" in {
    val rendered = Promise[Unit]()
    val cursor   = new SsrRoot()
    val root     = Ssr.mountRoot(
      new FetchRoot(
        () => Future.successful("loaded"),
        value => {
          text(value) {}
          rendered.success(())
        },
        error => throw error
      ),
      cursor
    )

    rendered.future.map { _ =>
      val html = cursor.collectHtml()
      Runtime.unmount(root)

      html shouldBe
        "<main><!--ui:FetchComponent:start-->loaded<!--ui:FetchComponent:end--></main>"
    }
  }

  it should "render a failed load through its failure renderer" in {
    Ssr
      .renderAsync {
          new FetchRoot(
            () => Future.failed(new IllegalStateException("load failed")),
            value => text(value) {},
            error => text(s"Could not load: ${error.getMessage}") {}
          )
      }
      .map { html =>
        html shouldBe
          "<main><!--ui:FetchComponent:start-->Could not load: load failed<!--ui:FetchComponent:end--></main>"
      }
  }

  it should "render a synchronously thrown load error through its failure renderer" in {
    Ssr
      .renderAsync {
          new FetchRoot(
            () => throw new IllegalArgumentException("invalid request"),
            value => text(value) {},
            error => text(s"Could not load: ${error.getMessage}") {}
          )
      }
      .map { html =>
        html shouldBe
          "<main><!--ui:FetchComponent:start-->Could not load: invalid request<!--ui:FetchComponent:end--></main>"
      }
  }

  private final class FetchRoot(
      load: () => Future[String],
      renderLoaded: String => AbstractComponent ?=> Unit,
      renderFailed: Throwable => AbstractComponent ?=> Unit
  ) extends ElementComponent {
    val tagName: String = "main"

    override def compose(): Unit =
      DslLayer.render(this) {
        fetch(load)(renderLoaded)(renderFailed)
      }
  }
}
