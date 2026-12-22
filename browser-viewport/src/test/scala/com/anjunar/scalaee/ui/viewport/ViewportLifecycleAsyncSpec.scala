package com.anjunar.scalaee.ui.viewport

import com.anjunar.scalaee.ui.browser.testkit.UiAsyncSuite
import com.anjunar.scalaee.ui.component.{AbstractComponent, Runtime}
import com.anjunar.scalaee.ui.html.ElementComponent
import com.anjunar.scalaee.ui.ssr.{SsrRoot, UiServer}
import com.anjunar.scalaee.ui.viewport.Viewport.viewport
import org.scalatest.flatspec.AsyncFlatSpec
import org.scalatest.matchers.should.Matchers

import scala.concurrent.duration.DurationInt
import scala.concurrent.{Future, Promise}

/** The part of the window lifecycle that waits for the fade-out timer: what a close scheduled, and
  * what a re-add in the meantime does to it.
  */
class ViewportLifecycleAsyncSpec extends AsyncFlatSpec with UiAsyncSuite with Matchers {

  "A closed window" should "come back visible when it is added again after its removal" in {
    val fixture = mountViewport()
    val conf    = Viewport.WindowConf("Inspector") {}

    fixture.viewport.addWindow(conf)
    fixture.viewport.closeWindow(conf)

    afterFadeOut().map { _ =>
      fixture.viewport.windows.snapshot shouldBe empty

      fixture.viewport.addWindow(conf)

      conf.visible.get shouldBe true
      fixture.viewport.windows.snapshot shouldBe Seq(conf)

      Runtime.unmount(fixture.root)
      succeed
    }
  }

  it should "survive the scheduled removal when it is added again during the fade-out" in {
    val fixture = mountViewport()
    val conf    = Viewport.WindowConf("Inspector") {}

    fixture.viewport.addWindow(conf)
    fixture.viewport.closeWindow(conf)
    fixture.viewport.addWindow(conf)

    afterFadeOut().map { _ =>
      fixture.viewport.windows.snapshot shouldBe Seq(conf)
      conf.visible.get shouldBe true

      Runtime.unmount(fixture.root)
      succeed
    }
  }

  private def afterFadeOut(): Future[Unit] = {
    val done = Promise[Unit]()
    val _    = dispatcher.schedule((Viewport.windowFadeOutMs + 50).millis)(done.success(()))
    done.future
  }

  private def mountViewport(): Fixture = {
    var mounted: Viewport = null
    val root              = Runtime.mountRoot(
      new ViewportRoot({ mounted = viewport {} }),
      new SsrRoot(),
      UiServer.environment()
    )
    Fixture(root, mounted)
  }

  private final case class Fixture(root: AbstractComponent, viewport: Viewport)
}
