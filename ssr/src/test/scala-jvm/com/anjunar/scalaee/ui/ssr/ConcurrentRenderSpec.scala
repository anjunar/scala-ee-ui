package com.anjunar.scalaee.ui.ssr

import com.anjunar.scalaee.property.{ListProperty, Property}
import com.anjunar.scalaee.ui.dsl.DslLayer
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.html.FetchComponent.fetch
import com.anjunar.scalaee.ui.html.Heading.heading
import com.anjunar.scalaee.ui.html.Li.li
import com.anjunar.scalaee.ui.html.TextComponent.text
import com.anjunar.scalaee.ui.html.Ul.ul
import com.anjunar.scalaee.ui.statement.{foreach, when}
import org.scalatest.flatspec.AnyFlatSpec
import org.scalatest.matchers.should.Matchers

import java.util.concurrent.ThreadLocalRandom
import scala.concurrent.duration.DurationInt
import scala.concurrent.{Await, ExecutionContext, Future, Promise, blocking}

/** A server on the JVM renders many pages at once, each on whichever thread its data arrives (12.5). */
class ConcurrentRenderSpec extends AnyFlatSpec with Matchers {

  /** A page with nested loads: its data comes from other threads, in no order. */
  private final class Page(id: Int, load: String => Future[String])(using ExecutionContext) extends ElementComponent {
    val tagName = "main"

    override def compose(): Unit = {
      val rows  = ListProperty.from((1 to 20).map(row => s"$id/$row"))
      val title = Property(s"Page $id")
      val ready = Property(false)
      DslLayer.render(this) {
        heading(1) { text(title) {} }
        ul {
          foreach(rows) { row =>
            li {
              fetch(() => load(row))(value => text(value) {})(error => text(error.getMessage) {})
            }
          }
        }
        fetch(() => load(s"$id/last")) { value =>
          title.set(s"Page $id is ready")
          ready.set(true)
          rows.insert(0, s"$id/0")
          fetch(() => load(s"$value/inner"))(inner => text(inner) {})(error => text(error.getMessage) {})
        }(error => text(error.getMessage) {})
        when(ready) { text(s"ready $id") {} }
      }
    }
  }

  private def render(id: Int, load: String => Future[String])(using ExecutionContext): Future[String] =
    UiServer.renderToStringAsync(timeoutMs = 30000)(new Page(id, load))

  "Pages rendered at once" should "each be what it is when it is rendered alone" in {
    given ExecutionContext = ExecutionContext.global

    val alone = (1 to 200).map(id => Await.result(render(id, key => Future.successful(s"<$key>")), 30.seconds))

    def slowly(key: String): Future[String] = Future {
      blocking(Thread.sleep(ThreadLocalRandom.current().nextLong(3)))
      s"<$key>"
    }
    val together = Await.result(Future.traverse((1 to 200).toVector)(id => render(id, slowly)), 60.seconds)

    alone(6) should (include("Page 7 is ready") and include("&lt;7/0&gt;") and include("&lt;&lt;7/last&gt;/inner&gt;"))
    together shouldBe alone
  }

  it should "not wait for each other when they wait for the same values" in {
    given ExecutionContext = ExecutionContext.parasitic

    // A context that runs its work at once: a value completes in a turn of one page and continues the others from there.
    val shared   = (1 to 20).map(row => row -> Promise[String]()).toMap
    val rendered = (1 to 50).map { id =>
      render(id, key => key.split('/').last.toIntOption.flatMap(shared.get).fold(Future.successful(key))(_.future))
    }
    val threads = shared.values.toVector.map(promise => Thread.startVirtualThread(() => promise.success("shared")))
    threads.foreach(_.join())

    val pages = Await.result(Future.sequence(rendered), 30.seconds)
    pages.foreach(html => "shared".r.findAllIn(html).size shouldBe 20)
  }
}
